# TaskBoard

[![CI](https://github.com/MassimilianoPellegrino/taskboard-spring-react/actions/workflows/ci.yml/badge.svg)](https://github.com/MassimilianoPellegrino/taskboard-spring-react/actions/workflows/ci.yml)
[![License: MIT](https://img.shields.io/badge/license-MIT-lightgrey)](LICENSE)

A small full-stack task manager: users register, log in, create projects and keep the tasks of each project.
Every user sees only their own data.

![Tasks of a project](docs/screenshots/tasks.jpg)

| Log in | Projects |
| --- | --- |
| ![Login page](docs/screenshots/login.jpg) | ![Projects page](docs/screenshots/projects.jpg) |

## Stack

| Part | Technologies |
| --- | --- |
| Backend | Java 21, Spring Boot 4.2 (Web MVC, Data JPA, Validation, Security as OAuth2 resource server), Flyway, PostgreSQL 17 |
| Frontend | React 19, TypeScript, Vite 8, React Router, React Bootstrap |
| API docs | springdoc-openapi (OpenAPI 3, Swagger UI), development profile only |
| Tests | JUnit 6, Mockito, AssertJ, MockMvc, Testcontainers (backend); Vitest (frontend) |
| Run | Docker Compose: PostgreSQL, Spring Boot, nginx |

## Run everything with Docker

Requirements: Docker Desktop.

1. Create the secrets file from the example, then put real values in it:

   ```powershell
   Copy-Item .env.example .env
   ```

   `JWT_SECRET` must be the Base64 of 32 random bytes: `.env.example` shows how to generate one.
   Without `.env`, compose stops at once and says which variable is missing.

2. Build and start:

   ```powershell
   docker compose up --build
   ```

3. Open <http://localhost:8080> and register a user.

`docker compose down` stops everything and keeps the data; `docker compose down -v` deletes the data too.

```
browser ──► nginx :8080 ──► /          the React files (dist/)
                       └──► /api/...   Spring Boot :8080 ──► PostgreSQL :5432
```

Only nginx is published, and only on `localhost`. Spring Boot and PostgreSQL are reachable only inside the compose network.
For the browser everything comes from one origin, so there is no CORS.

## Develop

Requirements: JDK 21, Node.js 22.12 or newer (LTS recommended), Docker (for the database and the tests).

**Database** (from the root folder, with the `.env` file described above):

```powershell
docker compose -f compose.yaml -f compose.dev.yaml up -d db
```

It starts only PostgreSQL, on `localhost:5432`. The data is the same as in the full Docker stack.

**Backend** (from `backend/`), with the `dev` profile:

```powershell
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"
```

- API on <http://localhost:8080/api>, Swagger UI on <http://localhost:8080/swagger-ui.html>.
- It reads the secrets from `../.env`. The compose stack also uses port 8080: run one or the other.

**Frontend** (from `frontend/`):

```powershell
npm install
npm run dev
```

Open <http://localhost:5173>. Vite forwards `/api` to the backend on port 8080, as nginx does in Docker.

**Tests**:

```powershell
.\mvnw.cmd test
```
(from `backend/`; it starts its own PostgreSQL with Testcontainers, Docker must be running)

```powershell
npm test
```
(from `frontend/`; the Docker build of the frontend runs it too)

## How authentication works

- **Login** returns a short-lived **access token** (JWT, HS256, 15 minutes) in the JSON body.
  The frontend keeps it **in memory only**, never in `localStorage`, where an XSS could read it.
  It sends the token as `Authorization: Bearer ...` with every request.
- The **refresh token** (7 days) travels in a cookie: `HttpOnly` (JavaScript cannot read it), `Secure`,
  `SameSite=Strict`, `Path=/api/auth`. The database stores only its SHA-256 hash.
- **Refresh with rotation**: every refresh returns a new refresh token, and the old one stops working.
  If an old token is used again, someone has a copy, so the whole family of tokens is revoked.
- **Single-flight refresh**: when several requests get `401` together, the frontend refreshes once
  and they all wait for that one refresh. Two refreshes with the same cookie would look like a stolen token.
- **Session restore**: after a page reload the access token is gone, so the app refreshes at startup with the cookie.
- **CSRF**: the browser sends cookies by itself, so the two endpoints that the cookie authenticates
  (`/api/auth/refresh`, `/api/auth/logout`) also need the `X-XSRF-TOKEN` header, copied from the `XSRF-TOKEN` cookie.
  Another site can make the browser send our cookies, but it cannot read them, so it cannot write the header.
  This adds a second defense to `SameSite=Strict`. The other endpoints use the `Authorization` header, which the browser never adds by itself.
- **Ownership**: every query filters by the owner. Another user's project answers `404`, not `403`,
  so its existence is not revealed.

The `Secure` cookie needs HTTPS. Browsers make an exception for `http://localhost`.
To open the app from other computers over plain HTTP (never in production), publish the port as `"8080:80"`
in `compose.yaml` and set `TASKBOARD_REFRESHCOOKIE_SECURE=false` in `.env`.

## Project structure

```
backend/          Spring Boot API: auth/, project/, task/, user/, admin/, security/, error/
                  src/main/resources/db/migration: the Flyway migrations
frontend/         React app: src/api (the only code that calls the backend), src/auth, src/pages
compose.yaml      the whole stack
compose.dev.yaml  publishes the database port, for development
.env.example      the variables to put in .env (which is not in git)
```

## Known limitations

- **No limit on login attempts.** A public deployment would need rate limiting on `/api/auth/login`.
- **Two tabs can end the session.** Each tab refreshes on its own: if two do it at the same moment, they send the
  same refresh token, it looks stolen, and the user has to log in again.
- **Expired refresh tokens stay in the database.** They no longer work, but nothing deletes the old rows.
- **Projects and tasks cannot be renamed**, and a completed task cannot be reopened.
- **The first admin is made by hand**, with an `UPDATE` in the database.

## License

[MIT](LICENSE)
