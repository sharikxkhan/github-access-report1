package com.cloudeagle.githubaccess.client;

import com.cloudeagle.githubaccess.config.GitHubProperties;
import com.cloudeagle.githubaccess.model.GitHubCollaborator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Low-level GitHub API client.
 *
 * Responsibilities:
 *  - Build authenticated HTTP headers (Bearer token)
 *  - Handle pagination transparently for all list endpoints
 *  - Map raw JSON responses to model objects
 */
@Component
public class GitHubClient {

    private static final Logger log = LoggerFactory.getLogger(GitHubClient.class);

    private final RestTemplate restTemplate;
    private final GitHubProperties props;

    public GitHubClient(RestTemplate restTemplate, GitHubProperties props) {
        this.restTemplate = restTemplate;
        this.props        = props;
    }

    // ── Public API ────────────────────────────────────────────────────────────

    /**
     * Fetches ALL repositories for an organization, handling pagination.
     *
     * @param org GitHub organization login (e.g. "spring-projects")
     * @return list of raw GitHub repo maps
     */
    public List<java.util.Map> getOrganizationRepos(String org) {
        String url = props.getApiBaseUrl()
                + "/orgs/{org}/repos?type=all&per_page={perPage}&page={page}";
        return fetchAllPages(url, java.util.Map.class, org, props.getPerPage());
    }

    /**
     * Fetches ALL collaborators for a given repository, handling pagination.
     * Uses "outside" affiliation to capture all users (member + outside collaborators).
     *
     * @param org      GitHub organization login
     * @param repoName repository name
     * @return list of collaborators with permission info
     */
    public List<GitHubCollaborator> getRepoCollaborators(String org, String repoName) {
        String url = props.getApiBaseUrl()
                + "/repos/{org}/{repo}/collaborators?affiliation=all&per_page={perPage}&page={page}";

        try {
            return fetchAllPages(url, GitHubCollaborator.class, org, repoName, props.getPerPage());
        } catch (HttpClientErrorException.Forbidden e) {
            // Token lacks collaborator read access for this repo — skip gracefully
            log.warn("Insufficient permissions to list collaborators for {}/{}", org, repoName);
            return Collections.emptyList();
        } catch (HttpClientErrorException.NotFound e) {
            log.warn("Repository not found: {}/{}", org, repoName);
            return Collections.emptyList();
        }
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    /**
     * Generic paginated fetcher.
     * Keeps calling the API incrementing page until an empty response is received.
     *
     * @param urlTemplate URL with {page} and {perPage} placeholders (plus any extras)
     * @param clazz       element type of the array returned by GitHub
     * @param extraArgs   positional URI variables BEFORE perPage (org, repo, etc.)
     */
    @SuppressWarnings("unchecked")
    private <T> List<T> fetchAllPages(String urlTemplate, Class<T> clazz, Object... extraArgs) {
        List<T> result = new ArrayList<>();
        int page = 1;

        while (true) {
            // Build the final args array: extraArgs + perPage + page
            Object[] uriVars = buildUriVars(extraArgs, props.getPerPage(), page);

            ResponseEntity<T[]> response;
            try {
                T[] arrayType = (T[]) java.lang.reflect.Array.newInstance(clazz, 0);
                response = restTemplate.exchange(
                        urlTemplate,
                        HttpMethod.GET,
                        new HttpEntity<>(buildHeaders()),
                        (Class<T[]>) arrayType.getClass(),
                        uriVars
                );
            } catch (HttpClientErrorException e) {
                log.error("GitHub API error [{}]: {}", e.getStatusCode(), e.getMessage());
                throw e;
            }

            T[] body = response.getBody();
            if (body == null || body.length == 0) break;

            result.addAll(Arrays.asList(body));

            // If we got fewer items than the page size, we've hit the last page
            if (body.length < props.getPerPage()) break;

            page++;
        }

        return result;
    }

    /**
     * Builds authenticated HTTP headers for GitHub API v3.
     * Uses Bearer token (fine-grained PAT or classic PAT).
     */
    private HttpHeaders buildHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.set("Authorization", "Bearer " + props.getToken());
        headers.set("Accept", "application/vnd.github+json");
        headers.set("X-GitHub-Api-Version", "2022-11-28");
        return headers;
    }

    /**
     * Merges extraArgs with perPage and page into a single varargs array
     * for RestTemplate URI variable substitution.
     */
    private Object[] buildUriVars(Object[] extraArgs, int perPage, int page) {
        Object[] vars = new Object[extraArgs.length + 2];
        System.arraycopy(extraArgs, 0, vars, 0, extraArgs.length);
        vars[extraArgs.length]     = perPage;
        vars[extraArgs.length + 1] = page;
        return vars;
    }
}
