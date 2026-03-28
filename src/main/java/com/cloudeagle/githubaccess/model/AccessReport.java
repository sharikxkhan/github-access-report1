package com.cloudeagle.githubaccess.model;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Final API response returned to the caller.
 * Maps each user to the list of repositories they can access.
 */
public class AccessReport {

    private String organization;
    private int totalRepositories;
    private int totalUsers;
    private Instant generatedAt;

    /**
     * Key   = GitHub username
     * Value = List of repositories that user has access to
     */
    private Map<String, List<RepoAccess>> userAccessMap;

    public AccessReport() {}

    public AccessReport(String organization,
                        int totalRepositories,
                        int totalUsers,
                        Map<String, List<RepoAccess>> userAccessMap) {
        this.organization      = organization;
        this.totalRepositories = totalRepositories;
        this.totalUsers        = totalUsers;
        this.userAccessMap     = userAccessMap;
        this.generatedAt       = Instant.now();
    }

    public String getOrganization()    { return organization; }
    public int getTotalRepositories()  { return totalRepositories; }
    public int getTotalUsers()         { return totalUsers; }
    public Instant getGeneratedAt()    { return generatedAt; }
    public Map<String, List<RepoAccess>> getUserAccessMap() { return userAccessMap; }

    // ── Inner class ──────────────────────────────────────────────────────────

    /**
     * Represents a single repository entry in a user's access list.
     */
    public static class RepoAccess {
        private String repoName;
        private String fullName;
        private boolean isPrivate;
        private String permission;   // admin | maintain | write | triage | read

        public RepoAccess() {}

        public RepoAccess(String repoName, String fullName,
                          boolean isPrivate, String permission) {
            this.repoName   = repoName;
            this.fullName   = fullName;
            this.isPrivate  = isPrivate;
            this.permission = permission;
        }

        public String getRepoName()  { return repoName; }
        public String getFullName()  { return fullName; }
        public boolean isPrivate()   { return isPrivate; }
        public String getPermission(){ return permission; }
    }
}
