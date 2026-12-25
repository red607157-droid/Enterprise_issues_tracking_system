# Enterprise Issues Tracking System (EITS)

A Jira-style issue tracker. It has a REST API built with Spring Boot and PostgreSQL, a small single-page web UI, and a Docker Compose setup that runs everything behind Nginx with HTTPS.

## Features

- **Authentication:** register, login, refresh and logout using JWT access tokens (15 minutes) and rotating refresh tokens.
- **Projects and members:** each project has its own members, and each member has a role in that project.
- **Issues:** create, update and delete issues with priority, assignee and labels. Status changes follow a fixed workflow.
- **Comments and attachments:** comment on issues and upload files (JPEG, PNG, WebP, PDF or plain text, up to 10 MB).
- **Activity log:** an audit trail of key actions per issue and per project.
- **Notifications:** in-app notifications when an issue is assigned, when its status changes and when a comment is added.
- **Search and filtering:** filter issues by project, status, assignee, label and priority, with paging and sorting (maximum page size 100).
- **Dashboard endpoints:** issues by status, issues by assignee and burndown data.

### Roles and workflow

Roles are set per project: `ADMIN`, `PROJECT_MANAGER`, `DEVELOPER` and `REPORTER`. The project creator becomes its `ADMIN`. Only an admin can grant or remove the `ADMIN` role.

Issue statuses move only along these paths:

```
OPEN ⇄ IN_PROGRESS ⇄ IN_REVIEW → DONE → OPEN
```

Priorities are `LOW`, `MEDIUM`, `HIGH` and `CRITICAL`.

## Tech stack

| Area | Technology |
|---|---|
| Language and framework | Java 21, Spring Boot 4.1 (Web MVC, Data JPA, Security, Validation) |
| Database | PostgreSQL 18, schema managed by Flyway (`V1__init.sql`) |
| Auth | JWT (jjwt 0.12), BCrypt password hashing through Spring Security |
| Files | Local disk storage, file type detected with Apache Tika |
| Tests | JUnit 5, Mockito, Spring test slices, Testcontainers, JaCoCo |
| Delivery | Docker (multi-stage build), Docker Compose, Nginx, Jenkins |

## API overview

All endpoints except the ones marked public need `Authorization: Bearer <access token>`.

| Area | Endpoints |
|---|---|
| Auth (public) | `POST /auth/register`, `/auth/login`, `/auth/refresh`, `/auth/logout` |
| Projects | `POST /projects`, `GET /projects`, `GET/PUT/DELETE /projects/{id}` |
| Members | `POST /projects/{id}/users`, `GET/PUT/DELETE /projects/{id}/users/{userId}` |
| Issues | `POST /issues`, `GET/PUT/DELETE /issues/{id}`, `GET /projects/{projectId}/issues` |
| Labels | `POST /labels`, `GET/PUT/DELETE /labels/{id}`, `GET /projects/{projectId}/labels` |
| Issue labels | `GET /issues/{issueId}/labels`, `POST/DELETE /issues/{issueId}/labels/{labelId}` |
| Comments | `POST /comments`, `GET/PUT/DELETE /comments/{id}`, `GET /issues/{issueId}/comments` |
| Attachments | `POST/GET /issues/{issueId}/attachments`, `GET/DELETE /attachments/{id}`, `GET /attachments/{id}/content` |
| Activity | `GET /issues/{issueId}/activity`, `GET /projects/{projectId}/activity` |
| Notifications | `GET /notifications`, `GET /notifications/unread-count`, `PATCH /notifications/{id}/read`, `POST /notifications/read-all` |
| Dashboard | `GET /projects/{projectId}/dashboard/issues-by-status`, `/issues-by-assignee`, `/burndown` |

The web UI is served at `/`. It is a single page that uses `#/` routes.

## Getting started with Docker

You need Docker with Compose.

1. Create your environment file and set both values. The JWT secret must be at least 32 characters.

   ```bash
   cp .env.example .env
   ```

2. Create a self-signed certificate for `localhost`. The files are git-ignored.

   ```bash
   mkdir -p nginx/certs
   docker run --rm -v "$(pwd)/nginx/certs:/certs" alpine/openssl req -x509 -nodes -days 365 -newkey rsa:2048 \
     -keyout /certs/localhost.key -out /certs/localhost.crt \
     -subj "/CN=localhost" -addext "subjectAltName=DNS:localhost,IP:127.0.0.1"
   ```

   On Windows PowerShell, use `mkdir nginx\certs` and `${PWD}` in place of `$(pwd)`.

3. Build and start the stack.

   ```bash
   docker compose up -d --build
   ```

4. Open `https://localhost/`. Your browser will warn about the self-signed certificate. Accept it for local use.

Only Nginx publishes ports (80, which redirects to 443, and 443). The app and the database are reachable only inside the Compose network.

Useful commands:

```bash
docker compose logs -f app        # follow the app logs
docker compose down               # stop and remove containers, keep data
docker compose down -v            # also DELETE the database and uploads
```

## Running locally without Docker

You need Java 21 and a PostgreSQL database.

1. Start a PostgreSQL database. For example, publish port 5432 from a container, or use a local install.
2. Set the environment variables (see the table below). In IntelliJ, the shared run configuration in `.run/` reads them from `.env`.
3. Run the app:

   ```bash
   ./mvnw spring-boot:run
   ```

The app listens on `http://localhost:8082`. Flyway creates the schema on first start.

## Configuration

| Variable | Default | Purpose |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/enterprise_issues_tracking_system` | JDBC URL |
| `DB_USERNAME` | `postgres` | Database user |
| `DB_PASSWORD` | none, required | Database password |
| `JWT_SECRET` | none, required | Key used to sign tokens, at least 32 characters |
| `SERVER_PORT` | `8082` | HTTP port of the app |
| `STORAGE_PATH` | `./uploads` (`/app-data/uploads` in Docker) | Where attachments are saved |
| `DDL_AUTO` | `validate` | Hibernate schema mode |
| `SHOW_SQL` | `false` | Log SQL statements |

A scheduled job removes expired refresh tokens every day at 03:00. Change the time with `app.refresh-token.cleanup-cron`.

## Tests and CI

```bash
./mvnw verify
```

This runs the unit tests, the web and security tests and the repository tests, then writes a JaCoCo coverage report to `target/site/jacoco`.

The repository and application-context tests start a real PostgreSQL through Testcontainers, so **Docker must be running** when you run them. Without Docker, those test classes fail with "Could not find a valid Docker environment".

The `Jenkinsfile` builds and tests the project, publishes the JUnit and JaCoCo results, builds the Docker image, and polls the repository every 5 minutes. The Jenkins agent also needs a working Docker engine.

## Security notes

- Nginx limits `/auth/*` to 10 requests per minute per client address, with a short burst allowed, and answers `429` beyond that. This slows password guessing but is not a per-account lockout.
- Passwords are hashed with BCrypt, and the API is stateless: tokens travel in the `Authorization` header.
- Never commit `.env` or `nginx/certs/`. Both are in `.gitignore`.
- The certificate created above is for local use. For a real domain, use a certificate from a public authority such as Let's Encrypt.

## Backups

The database lives in the `pgdata` volume and the attachments in the `uploads` volume. Both are deleted by `docker compose down -v`.

```bash
# database (works while running)
docker compose exec db pg_dump -U eits -Fc -f /tmp/eits.dump eits
docker compose cp db:/tmp/eits.dump ./eits-backup.dump

# attachments
docker compose cp app:/app-data/uploads ./uploads-backup
```

Keep copies somewhere other than the same disk, and test a restore before you rely on a backup.

## Project layout

```
src/main/java/com/example/enterprise_issues_tracking_system
├── controller/   REST endpoints
├── service/      business rules
├── repository/   Spring Data JPA repositories and specifications
├── entity/       JPA entities and enums
├── dto/          request and response objects
├── mapper/       entity to DTO conversion
├── security/     JWT filter, token utilities, current-user lookup
├── event/        audit and notification listeners
├── exception/    custom exceptions and the global handler
└── config/       security and scheduling configuration
src/main/resources
├── db/migration/ Flyway migrations
└── static/       web UI (index.html, app.js, styles.css)
nginx/            reverse proxy configuration
```
