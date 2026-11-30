# Developing batchbeam-worker

## Prerequisites

- Java 25
- Maven 3.9+
- Docker (for Testcontainers)
- batchbeam-api running and DB migrated

## GitHub Packages token

`batchbeam-common` is published to GitHub Packages, which needs a token even for public packages. Create a classic
personal access token with the `read:packages` scope (GitHub → Settings → Developer settings → Personal access
tokens), then build with the repo's `settings.xml`:

```bash
export GITHUB_TOKEN=<your token>
./mvnw -s settings.xml verify
```

## Environment variables

```bash
# PostgreSQL
PGHOST=
PGPORT=5432
PGDATABASE=railway
PGUSER=postgres
PGPASSWORD=

# Encryption — same key as API
ENCRYPTION_KEY=

# Unsubscribe — same secret as API
UNSUBSCRIBE_SECRET=
# Link in the email body (frontend confirm page) and List-Unsubscribe header (API, POSTed by Gmail/Yahoo)
FRONTEND_URL=http://localhost:3000
API_PUBLIC_URL=http://localhost:8080

# GitHub Packages (see above)
GITHUB_TOKEN=
```

## Running locally

```bash
./mvnw spring-boot:run
```

Worker starts polling for RESOLVING campaigns immediately. No HTTP server — background jobs only.

Note: Run batchbeam-api first so Flyway migrations have run and the schema exists. Worker has Flyway disabled.

## Running tests

```bash
./mvnw verify -Dgroups='!local'
```

## Architecture

See [ARCHITECTURE.md](https://github.com/batchbeam/.github/blob/main/ARCHITECTURE.md).

## Database schema

See [DATABASE.md](https://github.com/batchbeam/.github/blob/main/DATABASE.md).
