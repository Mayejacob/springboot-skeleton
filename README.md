# Spring Boot Skeleton


## About the project

Spring Boot Skeleton is created to give developers a clean, well-organized starting point for building Java applications with Spring Boot. Authentication, validation, database migrations and automated tests are already in place, so you can focus on your first feature without repeating the same setup work on every project.

The project follows familiar Spring Boot conventions. Controllers handle HTTP requests, services hold business logic, and repositories manage database access. Shared code for API responses, pagination and error handling lives in one place. When you add a feature, you can follow the existing examples or generate a resource that fits the same structure.

Start with the defaults, make the project your own, and enable Redis, S3-compatible storage or background workers when you need them. Everything lives in a single Maven project.

[All guides](docs/README.md) · [Quick start](#quick-start) · [Make commands](#make-commands) · [Try the API](#try-the-api) · [Run without Make](docs/development.md#run-without-make) · [Coolify](docs/deployment.md) · [Docker on a VPS](docs/docker.md)

## Quick start

Run the commands below from the folder containing [pom.xml](pom.xml), [Makefile](Makefile) and [mvnw](mvnw). If you are starting a new project, work in a fresh copy of the template. Setup can rename your Java packages and Maven coordinates. Git initialization is up to you.

### 1. Check your tools

Use a **JDK 21**, Docker with Compose v2, Python 3.10+, OpenSSL and Make. The examples use a macOS or Linux shell. [Windows and IntelliJ instructions](docs/development.md#run-without-make) are available too. The Maven Wrapper downloads Maven and dependencies on the first run.

```sh
java -version
javac -version
docker info
docker compose version
python3 --version
openssl version
make --version
./mvnw -version
```

Start Docker Desktop or the Docker daemon if `docker info` cannot reach the server. Check that the wrapper reports Java 21 or a compatible newer JDK. Defaults use ports 5432 (PostgreSQL), 1025 (SMTP), 8025 (Mailpit) and 8080 (API).

### 2. Initialize once

For a first run with local defaults, use

```sh
make setup ARGS=--non-interactive
```

Alternatively, run `make setup` to choose your project name, Maven group and artifact, Java package and integrations. Select `none` for the simplest local setup. Both modes create `.env` with a random database password and a signing key pair in `.keys/`. Keep these files private. No external SMTP account, Redis server, S3 bucket or frontend is needed for the default walkthrough.

**Already configured?** Skip setup if you have `.env` and the keys. Setup refuses to overwrite them. For manual configuration, copy [`.env.example`](.env.example) to `.env`, set a unique alphanumeric `DB_PASSWORD`, and run `./scripts/generate-keys.sh` if you have no keys. Only the `dev` profile reads this local file.

### 3. Start the services and API

```sh
make infra-up
make seed
make dev
```

- `make infra-up` starts PostgreSQL and Mailpit in Docker. The API runs on your host. If you selected optional integrations, [configure them](#runtime-integrations) before seeding.
- `make seed` runs Flyway migrations, creates permissions and the `USER`, `ADMIN` and `SUPER_ADMIN` roles, then exits. Run it before registering users. A separate `make migrate` is unnecessary on first start.
- `make dev` starts Spring Boot in the foreground. Leave this terminal open.

No administrator is created by default. To create one, supply `ADMIN_EMAIL` and `ADMIN_PASSWORD` only for a seed run. You can do this later. See [create an administrator](docs/development.md#create-an-administrator).

### 4. Check the running app

In another terminal run

```sh
curl -fsS http://localhost:8080/actuator/health/readiness
```

Expect HTTP 200 and `{"status":"UP"}`. If startup fails, check `docker compose ps`, the API terminal and the [troubleshooting guide](docs/development.md#troubleshooting).

Open the [API landing page](http://localhost:8080/) to check readiness, copy the API base URL, open Swagger UI or download the Postman collection. The page displays `APP_NAME` and the Maven build version. Set `GITHUB_URL` to your repository's HTTPS URL to show a GitHub link.

| Local service | Address |
|---|---|
| API base | `http://localhost:8080/api/v1` |
| Swagger UI | [Explore the API](http://localhost:8080/swagger-ui.html) |
| OpenAPI | [Download the schema](http://localhost:8080/v3/api-docs) |
| Postman | [Download the collection](http://localhost:8080/postman.json) |
| Mailpit | [Read development emails](http://localhost:8025) |
| Actuator | [Readiness](http://localhost:8080/actuator/health/readiness) · [Liveness](http://localhost:8080/actuator/health/liveness) |

### 5. Stop and restart

Stop the API with Ctrl+C. Run `make infra-down` to stop the default containers and retain PostgreSQL data. On subsequent days, use just these two commands. Flyway applies pending migrations at startup.

```sh
make infra-up
make dev
```

## Make commands

Run `make <target>` from the repository root. For example, `make verify` runs all checks. The [development guide](docs/development.md) includes direct Maven equivalents and example workflows.

| Command | When to use it |
|---|---|
| `make setup` | Initialize a fresh template interactively |
| `make infra-up` | Start the local database and mail inbox |
| `make migrate` | Apply pending migrations and exit |
| `make seed` | Apply migrations and install roles, permissions and an optional administrator |
| `make dev` | Run the API using the dev profile |
| `make worker` | Run a separate JobRunr worker without an HTTP server |
| `make resource NAME=product` | Generate a CRUD resource, test and migration |
| `make format` | Format Java files in place with Spotless |
| `make format-check` | Check formatting without changing files |
| `make test` | Run the test suite with Docker available |
| `make verify` | Run tests, architecture checks, coverage and formatting checks |
| `make build` | Package the executable JAR without running tests |
| `make infra-down` | Stop the default local services and preserve database data |

To run the packaged JAR locally, keep the infrastructure running and stop any existing API on the same port. The wildcard assumes exactly one JAR in `target/`.

```sh
make build
java -jar target/*.jar --spring.profiles.active=dev
```

## Try the API

With the default setup running, open a second terminal and register a local test account.

```sh
api=http://localhost:8080/api/v1
curl -i "$api/auth/register" -H 'Content-Type: application/json' \
  -d '{"firstName":"Alex","lastName":"Lee","email":"alex@example.org","password":"local-example-only"}'
```

Open [Mailpit](http://localhost:8025) and copy the value after `#token=` in the verification link. The link targets a separate frontend. To verify directly against the API, replace the placeholder below with that value.

```sh
TOKEN='paste-verification-token-here'
curl -i "$api/auth/verify-email" -H 'Content-Type: application/json' -d "{\"token\":\"$TOKEN\"}"
curl "$api/auth/login" -H 'Content-Type: application/json' \
  -d '{"email":"alex@example.org","password":"local-example-only"}'
```

Verification returns HTTP 204 with an empty body. Copy `data.accessToken` from the login response to fetch your profile.

```sh
ACCESS='paste-access-token-here'
curl "$api/users/me" -H "Authorization: Bearer $ACCESS"
unset TOKEN ACCESS
```

The [Postman collection](docs/skeleton.postman_collection.json) covers account recovery, refresh, logout, profile updates and administration. See [authentication and roles](docs/authentication.md) for token rotation and permission rules.

## Project structure

The application uses shared packages by layer. The default package is `com.mayeconcept.skeleton`. Setup can rename it for your project.

```text
src/
├── main/
│   ├── java/com/mayeconcept/skeleton/
│   │   ├── SkeletonApplication.java
│   │   ├── common/
│   │   │   ├── exception/    ProblemDetail error handling
│   │   │   ├── persistence/  Audited UUID base entity
│   │   │   └── response/     ApiResponse<T> and PageData<T>
│   │   ├── config/           Spring beans, security, caching and Redis
│   │   ├── controller/       Authentication, user and role endpoints
│   │   ├── dto/              Request and response records
│   │   ├── entity/           JPA entities
│   │   ├── event/            Email events
│   │   ├── filter/           Request IDs, logging and rate limits
│   │   ├── infrastructure/   HTTP, mail, rate limiting and storage adapters
│   │   ├── job/              Email delivery, JobRunr and token cleanup
│   │   ├── mapper/           Entity-to-DTO mapping
│   │   ├── repository/       JPA repositories and JDBC queries
│   │   ├── seeder/           Roles, permissions and initial administrator
│   │   └── service/          Business rules and transactions
│   └── resources/
│       ├── application.properties
│       ├── application-{dev,test,staging,prod}.properties
│       ├── db/migration/     Versioned Flyway SQL
│       └── templates/emails/ Shared layout and individual email views
└── test/java/com/mayeconcept/skeleton/
    ├── architecture/         ArchUnit rules
    ├── config/               Logging and retention tests
    ├── infrastructure/       Adapter and email tests
    ├── integration/          Redis, S3-compatible storage and JobRunr tests
    ├── AccountFlowTest.java
    └── SkeletonApplicationTests.java
```

Paginated endpoints use zero-based `page` and `perPage` (default 20, range 1–100). For example, `GET /api/v1/users?page=0&perPage=10` returns the first ten users in `data.items`. The shared [PageData](src/main/java/com/mayeconcept/skeleton/common/response/PageData.java) record includes `perPage`, totals and navigation flags.

See [architecture and API conventions](docs/architecture.md) for the request flow, pagination, error responses and storage access rules.

## Runtime integrations

Shared defaults live in [application.properties](src/main/resources/application.properties). Only the `dev` profile imports the local `.env` file. For staging and production, inject runtime variables through the deployment platform. Setup's integration choices prefill `.env`. You can change them later without rebuilding.

| Capability | Local default | Enable an alternative | Implementation |
|---|---|---|---|
| Role cache | `CACHE_TYPE=caffeine` | `redis` or `none` | [CacheConfig](src/main/java/com/mayeconcept/skeleton/config/CacheConfig.java) · [RedisConfig](src/main/java/com/mayeconcept/skeleton/config/RedisConfig.java) |
| Rate limiting | `RATE_LIMIT_BACKEND=local` | `redis` for shared limits | [LocalBuckets](src/main/java/com/mayeconcept/skeleton/infrastructure/ratelimit/LocalBuckets.java) · [RedisConfig](src/main/java/com/mayeconcept/skeleton/config/RedisConfig.java) |
| Private storage | `STORAGE_DRIVER=local` | `s3` | [LocalStore](src/main/java/com/mayeconcept/skeleton/infrastructure/storage/LocalStore.java) · [S3Config](src/main/java/com/mayeconcept/skeleton/infrastructure/storage/S3Config.java) |
| Durable notifications | `JOBS_ENABLED=false` | `JOBS_ENABLED=true` | [DurableNotifications](src/main/java/com/mayeconcept/skeleton/job/DurableNotifications.java) |

### Redis

Start the optional Redis container from [compose.yaml](compose.yaml).

```sh
docker compose --profile redis up -d redis
```

To use Redis for both caching and rate limiting, edit these entries in `.env` and restart the API. You can switch either feature independently.

```dotenv
CACHE_TYPE=redis
RATE_LIMIT_BACKEND=redis
REDIS_HOST=localhost
REDIS_PORT=6379
REDIS_PASSWORD=
```

### S3-compatible storage

Set `STORAGE_DRIVER=s3`, `S3_BUCKET` and `S3_REGION`. Supply credentials through the AWS SDK credential chain. For a local S3-compatible server, start RustFS with `docker compose --profile rustfs up -d rustfs`, create a private bucket and set `S3_ENDPOINT=http://localhost:9000`. See the [configuration guide](docs/configuration.md#runtime-integrations) for local credentials and the MinIO option.

### Email and background jobs

[MailService](src/main/java/com/mayeconcept/skeleton/infrastructure/mail/MailService.java) sends plain text, HTML and attachments. Welcome, verification, reset and password-change messages share a [Thymeleaf layout](src/main/resources/templates/emails/base.html). The local setup delivers to Mailpit. To disable mail, set both `MAIL_ENABLED=false` and `EMAIL_VERIFICATION_REQUIRED=false`.

Set `JOBS_ENABLED=true` to queue welcome and password-change notifications in PostgreSQL. Set `JOB_WORKER_ENABLED=true` to run the worker inside the API process, or leave it false on the API and run `make worker` separately. Verification and reset links stay out of persistent jobs. See [email and workers](docs/jobs.md).

## Daily logs

The API writes to the console and to `logs/application.log`. It also copies ERROR events to `logs/error.log`. Logback compresses each file on the first write after midnight UTC or when it reaches 10 MB. Archives such as `application-2026-12-30.0.log.gz` are kept for up to 14 days, with a 1 GB archive limit per log stream.

```sh
tail -f logs/application.log
tail -f logs/error.log
```

Use the response's `X-Request-ID` to find the corresponding log entries. For console-only operation, set `LOG_FILE_ENABLED=false` and restart. See [logging settings](docs/configuration.md#logging) for retention, paths and worker logs.

## Formatting and tests

Spotless applies Google Java Format's AOSP style with four-space indentation and removes unused imports. The formatting commands work without Docker.

Keep Docker running for tests. Testcontainers starts isolated PostgreSQL, Redis and RustFS instances. The suite also exercises a JobRunr worker. You can leave the development Compose services stopped. After verification, open `target/site/jacoco/index.html` for coverage.

## Generate a resource

```sh
make resource NAME=product
make verify
```

The generator adds a controller, service, repository, entity, mapper, DTOs, a starter test and a Flyway migration. Restart the API to apply the migration, or run `make migrate` explicitly. The generated `/api/v1/products` routes require `products:manage`, granted to `SUPER_ADMIN`. Review the generated fields and permissions before shipping.

See [developer commands](docs/development.md) for setup options and Windows instructions. Stop the local API with Ctrl+C and run `make infra-down` to stop the default services while preserving PostgreSQL data.

## Deploy with Coolify

Select the Dockerfile build pack, use the repository root as the build context and select [Dockerfile](Dockerfile). The image runs as UID 10001 with the `prod` profile on port 8080. Configure private PostgreSQL access, mount the RSA keys, set the HTTPS frontend and SMTP settings, and run the seed command before opening registration. Use `/actuator/health/readiness` for the health check.

Follow the [Coolify deployment guide](docs/deployment.md) for runtime variables, volumes, TLS and seeding. For a server managed directly with Docker, follow the [VPS guide](docs/docker.md). To check the image locally with disposable PostgreSQL and Mailpit containers, run

```sh
docker build -t spring-boot-skeleton:local .
python3 scripts/smoke.py
```


## Documentation

| Guide | What it covers |
|---|---|
| [Running and developing](docs/development.md) | Setup, Make, Maven, IntelliJ, Windows and troubleshooting |
| [Configuration](docs/configuration.md) | Environment variables, optional integrations and log retention |
| [Authentication](docs/authentication.md) | Verification, passwords, JWT sessions and permissions |
| [Architecture](docs/architecture.md) | Request flow, response contracts and pagination |
| [Database](docs/database.md) | Migrations, seeding, backup and recovery |
| [Email and jobs](docs/jobs.md) | Templates, retries and workers |
| [Coolify](docs/deployment.md) | Dockerfile deployment and production checks |
| [Docker on a VPS](docs/docker.md) | Image, network, keys, containers and upgrades |

Created by **Mayejacob** · [GitHub](https://github.com/mayejacob) · [www.mayeconcept.com.ng](https://www.mayeconcept.com.ng)
