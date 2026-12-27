# Task Tracker Backend

![CI](https://github.com/Ajay9760/Task-Tracker/actions/workflows/ci.yml/badge.svg)

A Spring Boot REST API for team task management: users register, form teams, and
create, assign, search and track tasks. Secured with stateless JWT authentication.

**Stack:** Java 21 · Spring Boot 3.5 · Spring Security · Spring Data JPA/Hibernate · PostgreSQL ·
JUnit 5 · Mockito · H2 (tests) · Docker · GitHub Actions

## Features

- Registration and login with BCrypt-hashed passwords and JWT access tokens
- Teams with members; tasks belong to a team and are only visible to its members
- Task create / update / assign / status change / delete with ownership rules
  (creator, team owner or assignee, depending on the action)
- Paginated task listing with status filter and case-insensitive title/description search
- Comments on tasks
- Bean-validated request DTOs and a global exception handler that maps errors to
  400 / 403 / 404 / 409 responses

## Run it

```bash
cp .env.example .env        # then set DB_PASSWORD and JWT_SECRET (32+ chars)
docker compose up --build   # API on http://localhost:8080, Postgres included
```

Without Docker, run Postgres yourself and export the same variables:

| Variable      | Purpose                              | Default                                      |
|---------------|--------------------------------------|----------------------------------------------|
| `DB_URL`      | JDBC URL                             | `jdbc:postgresql://localhost:5432/tasktracker` |
| `DB_USERNAME` | DB user                              | `postgres`                                   |
| `DB_PASSWORD` | DB password                          | none (required)                              |
| `JWT_SECRET`  | HMAC signing key, 32+ characters     | none (required)                              |

```bash
./mvnw spring-boot:run
```

## API

All routes except `/api/v1/auth/**` and `/health` need `Authorization: Bearer <token>`.

| Method | Path | Notes |
|--------|------|-------|
| POST | `/api/v1/auth/register`, `/api/v1/auth/login` | returns user + JWT |
| POST | `/api/v1/teams` | creator becomes a member |
| POST | `/api/v1/teams/{teamId}/members` | add a member |
| GET | `/api/v1/teams/{teamId}/tasks` | tasks of a team |
| POST / GET | `/api/v1/teams/tasks/{taskId}/comments` | add / list comments |
| POST | `/api/v1/tasks` | team members only |
| GET | `/api/v1/tasks?status=&search=&page=0&size=20` | paginated, only tasks from your teams; `size` capped at 100 |
| GET / PUT / DELETE | `/api/v1/tasks/{taskId}` | membership / ownership enforced |
| PATCH | `/api/v1/tasks/{taskId}/assign`, `/status` | acting user always comes from the JWT |

Paged responses look like `{ "content": [...], "page": 0, "size": 20, "totalElements": 42, "totalPages": 3 }`.

## Tests

```bash
./mvnw verify
```

The suite runs against in-memory H2 (no external services): Mockito unit tests for the
auth and task services (including permission failures), `@DataJpaTest` tests for the
paginated and team-scoped queries, and `@WebMvcTest` tests for request validation, status
codes and the rule that the acting user comes from the token, never the request body.
GitHub Actions runs `mvn verify` on every push and pull request.

## Design notes

- **Acting user comes from the JWT.** Early versions accepted a `currentUserId` field in the
  request body for assign/status calls, which let any logged-in user impersonate another.
  Controllers now read the user from the `Authentication` object only.
- **Team-scoped reads.** Task queries filter by the caller's team membership in JPQL, so
  pagination counts and results never include other teams' tasks.
- **No secrets in the repo.** Database password and JWT key are read from the environment.

## Known gaps

- Adding a team member does not yet check that the caller owns the team.
- Team task and comment listing are not yet scoped to team membership.
- `Attachment` exists as an entity only; there is no upload endpoint.
- No refresh tokens or role model beyond team ownership.
