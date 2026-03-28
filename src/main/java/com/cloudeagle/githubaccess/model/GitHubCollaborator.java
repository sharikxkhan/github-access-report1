package com.cloudeagle.githubaccess.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Represents a GitHub collaborator returned from the
 * GET /repos/{org}/{repo}/collaborators API.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class GitHubCollaborator {

    private String login;

    @JsonProperty("html_url")
    private String htmlUrl;

    /**
     * Permissions object from GitHub API response.
     * e.g. { "admin": false, "maintain": false, "push": true, "triage": false, "pull": true }
     */
    private Permissions permissions;

    @JsonProperty("role_name")
    private String roleName;

    public String getLogin() { return login; }
    public void setLogin(String login) { this.login = login; }

    public String getHtmlUrl() { return htmlUrl; }
    public void setHtmlUrl(String htmlUrl) { this.htmlUrl = htmlUrl; }

    public Permissions getPermissions() { return permissions; }
    public void setPermissions(Permissions permissions) { this.permissions = permissions; }

    public String getRoleName() { return roleName; }
    public void setRoleName(String roleName) { this.roleName = roleName; }

    /**
     * Derives the highest-level permission from the permissions object.
     */
    public String resolvedPermission() {
        if (permissions == null) return "read";
        if (permissions.isAdmin())    return "admin";
        if (permissions.isMaintain()) return "maintain";
        if (permissions.isPush())     return "write";
        if (permissions.isTriage())   return "triage";
        return "read";
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Permissions {
        private boolean admin;
        private boolean maintain;
        private boolean push;
        private boolean triage;
        private boolean pull;

        public boolean isAdmin()    { return admin; }
        public void setAdmin(boolean admin) { this.admin = admin; }

        public boolean isMaintain() { return maintain; }
        public void setMaintain(boolean maintain) { this.maintain = maintain; }

        public boolean isPush()     { return push; }
        public void setPush(boolean push) { this.push = push; }

        public boolean isTriage()   { return triage; }
        public void setTriage(boolean triage) { this.triage = triage; }

        public boolean isPull()     { return pull; }
        public void setPull(boolean pull) { this.pull = pull; }
    }
}
