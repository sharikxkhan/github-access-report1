package com.cloudeagle.githubaccess.controller;

import com.cloudeagle.githubaccess.model.AccessReport;
import com.cloudeagle.githubaccess.service.GitHubService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.HttpClientErrorException;

/**
 * REST controller exposing the GitHub organization access report API.
 */
@RestController
@RequestMapping("/api")
public class AccessReportController {

    private static final Logger log = LoggerFactory.getLogger(AccessReportController.class);

    private final GitHubService gitHubService;

    public AccessReportController(GitHubService gitHubService) {
        this.gitHubService = gitHubService;
    }

    /**
     * GET /api/report/{org}
     *
     * Returns a JSON report showing which users have access to which
     * repositories within the given GitHub organization.
     *
     * @param org GitHub organization login (e.g. "spring-projects")
     * @return AccessReport JSON
     *
     * Example:
     *   curl http://localhost:8080/api/report/my-org
     */
    @GetMapping("/report/{org}")
    public ResponseEntity<?> getAccessReport(@PathVariable String org) {
        log.info("Received access report request for org: {}", org);

        try {
            AccessReport report = gitHubService.generateReport(org);
            return ResponseEntity.ok(report);

        } catch (HttpClientErrorException.Unauthorized e) {
            log.error("GitHub authentication failed: {}", e.getMessage());
            return ResponseEntity.status(401)
                    .body(errorResponse("GitHub authentication failed. " +
                            "Check your GITHUB_TOKEN environment variable."));

        } catch (HttpClientErrorException.NotFound e) {
            log.error("Organization not found: {}", org);
            return ResponseEntity.status(404)
                    .body(errorResponse("Organization '" + org + "' not found on GitHub."));

        } catch (HttpClientErrorException.Forbidden e) {
            log.error("Forbidden access for org: {}", org);
            return ResponseEntity.status(403)
                    .body(errorResponse("Insufficient permissions to access org: " + org));

        } catch (Exception e) {
            log.error("Unexpected error generating report for org {}: {}", org, e.getMessage(), e);
            return ResponseEntity.status(500)
                    .body(errorResponse("Internal server error: " + e.getMessage()));
        }
    }

    /**
     * GET /api/health
     * Simple health check endpoint.
     */
    @GetMapping("/health")
    public ResponseEntity<String> health() {
        return ResponseEntity.ok("GitHub Access Report Service is running.");
    }

    // ── Helper ────────────────────────────────────────────────────────────────

    private java.util.Map<String, String> errorResponse(String message) {
        return java.util.Map.of("error", message);
    }
}
