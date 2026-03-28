# GitHub Organization Access Report Service

A Spring Boot REST API that connects to GitHub and generates a structured report showing **which users have access to which repositories** within a given organization.

---

## Features

- Authenticates with GitHub using a Personal Access Token (PAT)
- Fetches all repositories of an organization (paginated)
- Fetches collaborators for every repository **in parallel** using `CompletableFuture`
- Returns a clean JSON report mapping each user to their accessible repositories and permission levels
- Handles pagination automatically (supports orgs with 100+ repos, 1000+ users)
- Proper error handling with meaningful HTTP status codes

---

## Tech Stack

- Java 17
- Spring Boot 3.2
- Spring Web (RestTemplate)
- Maven

---

## How to Run

### Prerequisites

- Java 17+
- Maven 3.8+
- A GitHub Personal Access Token (see below)

### 1. Clone the Repository

```bash
git clone https://github.com/<your-username>/github-access-report.git
cd github-access-report
```

### 2. Set the GitHub Token

Export your token as an environment variable:

```bash
export GITHUB_TOKEN=your_github_personal_access_token
```

### 3. Build and Run

```bash
mvn clean install
mvn spring-boot:run
```

The server starts at `http://localhost:8080`.

---

## Authentication Configuration

This service uses **GitHub Personal Access Token (PAT)** authentication via Bearer token.

### How to create a token

1. Go to GitHub → Settings → Developer Settings → Personal Access Tokens → **Fine-grained tokens**
2. Click "Generate new token"
3. Set the following permissions:
   - **Repository permissions** → `Metadata: Read` (required)
   - **Organization permissions** → `Members: Read` (to list collaborators)
4. Copy the token and set it as `GITHUB_TOKEN` environment variable

The token is picked up from:

```yaml
# application.yml
github:
  token: ${GITHUB_TOKEN}
```

> **Never hardcode your token in code or config files.**

---

## API Endpoint

### GET `/api/report/{org}`

Returns a JSON access report for the given GitHub organization.

**Example Request:**
```bash
curl http://localhost:8080/api/report/spring-projects
```

**Example Response:**
```json
{
  "organization": "spring-projects",
  "totalRepositories": 45,
  "totalUsers": 120,
  "generatedAt": "2026-03-27T10:30:00Z",
  "userAccessMap": {
    "alice": [
      {
        "repoName": "backend-service",
        "fullName": "spring-projects/backend-service",
        "private": true,
        "permission": "admin"
      },
      {
        "repoName": "frontend-app",
        "fullName": "spring-projects/frontend-app",
        "private": false,
        "permission": "write"
      }
    ],
    "bob": [
      {
        "repoName": "frontend-app",
        "fullName": "spring-projects/frontend-app",
        "private": false,
        "permission": "read"
      }
    ]
  }
}
```

### Permission Levels

| Value      | Meaning                        |
|------------|-------------------------------|
| `admin`    | Full admin access              |
| `maintain` | Can manage repo settings       |
| `write`    | Can push code                  |
| `triage`   | Can manage issues/PRs          |
| `read`     | Read-only access               |

### Other Endpoints

| Endpoint       | Method | Description          |
|----------------|--------|----------------------|
| `/api/health`  | GET    | Service health check |

### Error Responses

| Status | Cause                                    |
|--------|------------------------------------------|
| 401    | Invalid or missing GitHub token          |
| 403    | Token lacks required permissions         |
| 404    | Organization not found                   |
| 500    | Unexpected server error                  |

---

## Design Decisions & Assumptions

### Parallel Collaborator Fetching
Fetching collaborators sequentially for 100+ repos would be extremely slow (100 repos × ~300ms = 30s+). Instead, this service fires all collaborator API calls **in parallel** using `CompletableFuture` with a configurable thread pool (default: 20 threads), reducing total time to roughly 1-2 seconds.

### Pagination
GitHub API returns a maximum of 100 items per page. All list endpoints in this service automatically paginate until all data is retrieved.

### Affiliation: `all`
The collaborators endpoint is called with `affiliation=all` to capture both organization members and outside collaborators.

### Error Isolation
If a single repository's collaborator fetch fails (e.g. permission denied), the error is logged and that repo is skipped — the rest of the report is still returned.

### Token Scope
It is assumed the provided GitHub token has read access to the organization's repositories and member data.

---

## Configuration Reference

```yaml
github:
  token: ${GITHUB_TOKEN}      # Required — set via environment variable
  api-base-url: https://api.github.com
  per-page: 100               # Items per API page (max 100)
  thread-pool-size: 20        # Parallel threads for collaborator fetching
```

---

## Running Tests

```bash
mvn test
```

---

## Author

**Sharik Khan**  
Java Developer | Entry-Level  
sharikkhan7003@gmail.com
