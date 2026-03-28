package com.cloudeagle.githubaccess.service;

import com.cloudeagle.githubaccess.client.GitHubClient;
import com.cloudeagle.githubaccess.model.AccessReport;
import com.cloudeagle.githubaccess.model.AccessReport.RepoAccess;
import com.cloudeagle.githubaccess.model.GitHubCollaborator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.*;
import java.util.stream.Collectors;

/**
 * Core service that orchestrates GitHub data fetching and
 * builds the user → repositories access report.
 *
 * Scale strategy:
 *   - Fetch all repos first (sequential, paginated).
 *   - Fire collaborator requests for ALL repos in parallel using CompletableFuture.
 *   - Aggregate results into a user-keyed map.
 *
 * This avoids the O(repos) sequential bottleneck when orgs have 100+ repos.
 */
@Service
public class GitHubService {

    private static final Logger log = LoggerFactory.getLogger(GitHubService.class);

    private final GitHubClient gitHubClient;
    private final ExecutorService executorService;

    public GitHubService(GitHubClient gitHubClient, ExecutorService executorService) {
        this.gitHubClient    = gitHubClient;
        this.executorService = executorService;
    }

    /**
     * Generates the full access report for a GitHub organization.
     *
     * @param org GitHub organization login
     * @return AccessReport with user → repo mapping
     */
    public AccessReport generateReport(String org) {
        log.info("Starting access report for organization: {}", org);

        // Step 1: Fetch all repos (paginated, sequential)
        List<Map> repos = gitHubClient.getOrganizationRepos(org);
        log.info("Fetched {} repositories for org: {}", repos.size(), org);

        // Step 2: For each repo, fetch collaborators IN PARALLEL
        Map<String, List<GitHubCollaborator>> repoCollaboratorsMap =
                fetchCollaboratorsInParallel(org, repos);

        // Step 3: Aggregate into user → [repos] map
        Map<String, List<RepoAccess>> userAccessMap =
                buildUserAccessMap(repos, repoCollaboratorsMap);

        log.info("Report complete. Total users with access: {}", userAccessMap.size());

        return new AccessReport(org, repos.size(), userAccessMap.size(), userAccessMap);
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    /**
     * Fires one CompletableFuture per repository to fetch its collaborators,
     * then collects all results. This dramatically reduces total latency
     * compared to sequential fetching (e.g. 100 repos × 300ms = 30s → ~300ms parallel).
     */
    private Map<String, List<GitHubCollaborator>> fetchCollaboratorsInParallel(
            String org, List<Map> repos) {

        // Create one future per repo
        List<CompletableFuture<RepoCollaboratorResult>> futures = repos.stream()
                .map(repo -> {
                    String repoName = (String) repo.get("name");
                    return CompletableFuture.supplyAsync(
                            () -> {
                                List<GitHubCollaborator> collaborators =
                                        gitHubClient.getRepoCollaborators(org, repoName);
                                log.debug("Fetched {} collaborators for repo: {}",
                                        collaborators.size(), repoName);
                                return new RepoCollaboratorResult(repoName, collaborators);
                            },
                            executorService
                    ).exceptionally(ex -> {
                        log.error("Failed to fetch collaborators for {}: {}", repoName, ex.getMessage());
                        return new RepoCollaboratorResult(repoName, Collections.emptyList());
                    });
                })
                .collect(Collectors.toList());

        // Wait for all futures to complete
        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();

        // Collect results
        Map<String, List<GitHubCollaborator>> result = new LinkedHashMap<>();
        for (CompletableFuture<RepoCollaboratorResult> future : futures) {
            RepoCollaboratorResult rcr = future.join();
            result.put(rcr.repoName, rcr.collaborators);
        }
        return result;
    }

    /**
     * Inverts the repo → [users] map into user → [repos] map.
     * Result is sorted alphabetically by username for readability.
     */
    private Map<String, List<RepoAccess>> buildUserAccessMap(
            List<Map> repos,
            Map<String, List<GitHubCollaborator>> repoCollaboratorsMap) {

        // username → list of RepoAccess entries
        Map<String, List<RepoAccess>> userAccessMap = new HashMap<>();

        for (Map repo : repos) {
            String repoName  = (String) repo.get("name");
            String fullName  = (String) repo.get("full_name");
            boolean isPrivate = Boolean.TRUE.equals(repo.get("private"));

            List<GitHubCollaborator> collaborators =
                    repoCollaboratorsMap.getOrDefault(repoName, Collections.emptyList());

            for (GitHubCollaborator collaborator : collaborators) {
                String username   = collaborator.getLogin();
                String permission = collaborator.resolvedPermission();

                userAccessMap
                        .computeIfAbsent(username, k -> new ArrayList<>())
                        .add(new RepoAccess(repoName, fullName, isPrivate, permission));
            }
        }

        // Sort by username and sort each user's repo list alphabetically
        Map<String, List<RepoAccess>> sorted = new TreeMap<>(userAccessMap);
        sorted.forEach((user, repoList) ->
                repoList.sort(Comparator.comparing(RepoAccess::getRepoName)));

        return sorted;
    }

    // ── Helper record ─────────────────────────────────────────────────────────

    private static class RepoCollaboratorResult {
        final String repoName;
        final List<GitHubCollaborator> collaborators;

        RepoCollaboratorResult(String repoName, List<GitHubCollaborator> collaborators) {
            this.repoName      = repoName;
            this.collaborators = collaborators;
        }
    }
}
