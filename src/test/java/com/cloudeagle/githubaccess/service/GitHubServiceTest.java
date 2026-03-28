package com.cloudeagle.githubaccess.service;

import com.cloudeagle.githubaccess.client.GitHubClient;
import com.cloudeagle.githubaccess.model.AccessReport;
import com.cloudeagle.githubaccess.model.GitHubCollaborator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.*;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GitHubServiceTest {

    @Mock
    private GitHubClient gitHubClient;

    private GitHubService gitHubService;

    @BeforeEach
    void setUp() {
        gitHubService = new GitHubService(gitHubClient,
                Executors.newFixedThreadPool(4));
    }

    @Test
    void generateReport_shouldReturnCorrectUserAccessMap() {
        // Arrange: 2 repos
        Map<String, Object> repo1 = new HashMap<>();
        repo1.put("name", "backend-service");
        repo1.put("full_name", "my-org/backend-service");
        repo1.put("private", true);

        Map<String, Object> repo2 = new HashMap<>();
        repo2.put("name", "frontend-app");
        repo2.put("full_name", "my-org/frontend-app");
        repo2.put("private", false);

        when(gitHubClient.getOrganizationRepos("my-org"))
                .thenReturn(List.of((Map) repo1, (Map) repo2));

        // Collaborator for repo1: alice (admin), bob (write)
        GitHubCollaborator alice = makeCollaborator("alice", true, false, true);
        GitHubCollaborator bob   = makeCollaborator("bob",   false, false, true);

        // Collaborator for repo2: alice (read), charlie (write)
        GitHubCollaborator aliceRead    = makeCollaborator("alice",   false, false, false);
        GitHubCollaborator charlieWrite = makeCollaborator("charlie", false, false, true);

        when(gitHubClient.getRepoCollaborators("my-org", "backend-service"))
                .thenReturn(List.of(alice, bob));
        when(gitHubClient.getRepoCollaborators("my-org", "frontend-app"))
                .thenReturn(List.of(aliceRead, charlieWrite));

        // Act
        AccessReport report = gitHubService.generateReport("my-org");

        // Assert
        assertThat(report.getOrganization()).isEqualTo("my-org");
        assertThat(report.getTotalRepositories()).isEqualTo(2);
        assertThat(report.getTotalUsers()).isEqualTo(3); // alice, bob, charlie

        Map<String, List<AccessReport.RepoAccess>> userMap = report.getUserAccessMap();
        assertThat(userMap).containsKeys("alice", "bob", "charlie");
        assertThat(userMap.get("alice")).hasSize(2);  // alice has access to both repos
        assertThat(userMap.get("bob")).hasSize(1);
        assertThat(userMap.get("charlie")).hasSize(1);
    }

    @Test
    void generateReport_emptyOrg_shouldReturnEmptyReport() {
        when(gitHubClient.getOrganizationRepos("empty-org"))
                .thenReturn(Collections.emptyList());

        AccessReport report = gitHubService.generateReport("empty-org");

        assertThat(report.getTotalRepositories()).isZero();
        assertThat(report.getTotalUsers()).isZero();
        assertThat(report.getUserAccessMap()).isEmpty();
    }

    // ── Helper ────────────────────────────────────────────────────────────────

    private GitHubCollaborator makeCollaborator(String login,
                                                boolean admin,
                                                boolean maintain,
                                                boolean push) {
        GitHubCollaborator c = new GitHubCollaborator();
        c.setLogin(login);

        GitHubCollaborator.Permissions p = new GitHubCollaborator.Permissions();
        p.setAdmin(admin);
        p.setMaintain(maintain);
        p.setPush(push);
        p.setPull(true);
        c.setPermissions(p);

        return c;
    }
}
