# Run and develop the API

[Back to the README](../README.md) · [Configuration](configuration.md) · [Coolify](deployment.md) · [Docker on a VPS](docker.md)

Use the project root as your working directory. It contains `pom.xml`, `Makefile`, the Maven Wrapper and `compose.yaml`. Install JDK 21, Docker with Compose v2, Python 3.10+, OpenSSL and Make. Start Docker before running the infrastructure or tests. A global Maven installation is optional.

## First run

For an unchanged template, accept the defaults in `make setup`. To skip prompts, substitute `make setup ARGS=--non-interactive` for that first command.

```sh
make setup
make infra-up
docker compose ps
make seed
make dev
```

PostgreSQL should be healthy and Mailpit should be running. The seed process applies all pending Flyway migrations, installs the roles and permissions, and exits. The dev process stays running. In a second terminal check readiness and open the [API home page](http://localhost:8080/).

```sh
curl -fsS http://localhost:8080/actuator/health/readiness
```

Expect HTTP 200 and a status of UP. Follow the [registration and login walkthrough](../README.md#try-the-api) to exercise email verification without a frontend.

### Customize a fresh template

Use this **instead of** the first setup command if you want different Maven coordinates and a new base package.

```sh
./scripts/setup.sh --non-interactive --name "Shop API" --group org.example \
  --artifact shop-api --package org.example.shop --integrations none
```

Setup changes source and test package paths, Maven identifiers and application settings. It writes `.env` and generates `.keys/private.pem` and `.keys/public.pem`. Keep those local. Setup refuses to overwrite an existing environment or key directory. To use defaults without running setup, follow the [manual setup instructions](../README.md#2-initialize-once).

The integration option accepts `none` or a comma-separated selection of `redis,s3,jobs`. It preselects runtime settings in `.env`. Configure the chosen services [before starting](configuration.md#runtime-integrations).

### Create an administrator

This is optional. Run the following in Bash with the database running. Enter a new, unused email address and a password of at least 12 characters and at most 72 UTF-8 bytes. The password prompt hides input.

```bash
(
  read -r -p 'Administrator email: ' ADMIN_EMAIL
  read -r -s -p 'Administrator password: ' ADMIN_PASSWORD
  printf '\n'
  export ADMIN_EMAIL ADMIN_PASSWORD
  make seed
)
```

The subshell clears both variables when it exits. Sign in at `POST /api/v1/auth/login` with the supplied credentials. The seeder creates a verified SUPER_ADMIN. Repeating it preserves an existing administrator's password and refuses to promote an existing ordinary account. See [roles and permissions](authentication.md).

## Daily workflow

1. Start dependencies with `make infra-up`. For an existing checkout with populated data, skip setup and seeding.
2. Run `make dev` or launch from your IDE. Stop with Ctrl+C before switching between launch methods or restarting after a configuration change.
3. Check the API terminal, `logs/application.log` and `logs/error.log`. Use the `X-Request-ID` response header to trace a request. See [log retention](configuration.md#logging).
4. Run `make format` and `make verify` before sharing changes.
5. Stop the API and any workers with Ctrl+C. Run `make infra-down` to stop the default services. PostgreSQL data remains in the named volume. For optional Compose services use `docker compose --profile '*' down`. Avoid `down -v` when you want to keep data.

## Make reference

Type `make` followed by the target name. Use `make -n seed` to print the underlying command without running it. The [Makefile](../Makefile) defines these targets.

| Command | What runs | Expected result |
|---|---|---|
| `make setup` | Interactive Python setup via the shell wrapper | Project settings, local keys and environment file |
| `make infra-up` | `docker compose up -d --wait` | PostgreSQL and Mailpit running in the background |
| `make infra-down` | `docker compose down` | Default services stopped, data retained |
| `make migrate` | Spring Boot dev profile with the migrate command | Applies pending SQL and exits |
| `make seed` | Spring Boot dev profile with the seed command | Migrates, seeds and exits |
| `make dev` | Spring Boot dev profile | HTTP API in the foreground |
| `make worker` | JobRunr worker with HTTP disabled | Foreground worker using the same database |
| `make build` | `./mvnw -DskipTests package` | Executable JAR in `target/` |
| `make test` | `./mvnw test` | Runs tests, including Testcontainers |
| `make verify` | `./mvnw verify` | Tests, architecture, coverage and formatting gates |
| `make format` | `./mvnw spotless:apply` | Rewrites Java files and removes unused imports |
| `make format-check` | `./mvnw spotless:check` | Reports formatting issues without editing files |
| `make resource NAME=product` | Resource generator and formatter | New layered resource, test and migration |

## Run without Make

### macOS or Linux

These commands reproduce the default first run. Skip setup on subsequent starts. The migrate command is shown separately for maintenance. Seed already performs migration.

```sh
./scripts/setup.sh --non-interactive
docker compose up -d --wait
LOG_FILE_ENABLED=false ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev \
  -Dspring-boot.run.arguments="--app.command=seed --spring.main.web-application-type=none"
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

```sh
LOG_FILE_ENABLED=false ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev \
  -Dspring-boot.run.arguments="--app.command=migrate --spring.main.web-application-type=none"
```

### Windows PowerShell

Install the same tools with Python available as `python`. Use the PowerShell setup script and Windows Maven Wrapper. Run the setup line once.

```powershell
.\scripts\setup.ps1 --non-interactive
docker compose up -d --wait
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev" "-Dspring-boot.run.arguments=--app.command=seed --spring.main.web-application-type=none --app.logging.enabled=false"
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"
```

Stop the API with Ctrl+C. Use `.\mvnw.cmd verify` to run checks, `python scripts/resource.py product` to generate a resource, and `docker compose down` to stop services.

### IntelliJ IDEA

Open the root `pom.xml` as a Maven project and set the project SDK and Maven runner JDK to 21. After setup, import Maven changes and start the database and seeders. Run `SkeletonApplication.main` with the active profile `dev` and working directory set to the project root. If using a plain Application run configuration, add `--spring.profiles.active=dev` to program arguments. Run `./mvnw process-resources` to populate the Maven build version and bundled Postman collection if the IDE has not copied them.

### Packaged JAR

With the database running and port 8080 free, start a clean build from the project root.

```sh
./mvnw clean package -DskipTests
java -jar target/*.jar --spring.profiles.active=dev
```

The wildcard requires one JAR. On PowerShell, use `java -jar (Get-ChildItem target/*.jar).FullName --spring.profiles.active=dev`. Only the dev profile imports the local `.env` file. For production use the [deployment guide](deployment.md).

## Generate and run a resource

Stop the API, keep PostgreSQL running and choose a lowercase singular resource name.

```sh
make resource NAME=product
make verify
make migrate
make dev
```

Check the new `/api/v1/products` routes in Swagger UI. Log in as SUPER_ADMIN, authorize with the access token and send `POST /api/v1/products` with `{"name":"Tea"}`. Check the created record using `GET /api/v1/products?page=0&perPage=10`.

The generator appends an s to the name and refuses existing files. Review pluralization, permissions, database constraints and validation. Use `python3 scripts/resource.py product --no-migration` only when supplying your own matching schema and permission.

## Run a separate worker

Set `JOBS_ENABLED=true` and `JOB_WORKER_ENABLED=false` in the API's `.env`, restart the API, and in a second terminal run `make worker`. For a container worker use `docker compose --profile worker up -d --build worker` instead. Keep the database and SMTP settings consistent. See [email and jobs](jobs.md) for delivery semantics.

## Verify changes

```sh
make format-check
make verify
docker build -t spring-boot-skeleton:local .
python3 scripts/smoke.py
```

Verification uses isolated PostgreSQL, Redis and RustFS containers plus a JobRunr worker. Docker must be running even if your local API uses only PostgreSQL. Inspect `target/surefire-reports/` and `target/site/jacoco/index.html`. The smoke test creates temporary containers and checks seeding, health, email verification, login, profile access and logging. [CI](../.github/workflows/ci.yml) also verifies a generated application and scans dependencies and the image. It does not deploy automatically.

## Troubleshooting

| Symptom | Check or fix |
|---|---|
| Wrapper permission denied | On macOS or Linux run `chmod +x mvnw scripts/*.sh`. |
| Java release error | Check `./mvnw -version`, `JAVA_HOME` and the IDE Maven runner. |
| Docker connection error | Start the daemon and check `docker info` and `docker compose ps`. |
| Port in use | Edit `SERVER_PORT` or `DB_PORT` in `.env`. Recreate the database service with `make infra-up` if its mapped port changed. Mailpit's published ports are in `compose.yaml`. |
| PostgreSQL rejects credentials | Compare `.env` with the credentials used when the volume was first initialized. Changing `.env` alone does not update a database user's password. |
| Missing signing keys | Check the working directory, dev profile and key paths. Generate keys only for a new environment. Restore existing keys from secure storage for an existing deployment. |
| Registration fails on a new database | Run `make seed` and verify that the USER role exists. |
| Email link opens an unavailable frontend | Copy the fragment token from Mailpit and use the [verification request](../README.md#try-the-api). |
| HTTP 401, 403 or 429 | Check verification and token expiry, then role permissions. For 429, wait for the number of seconds in `Retry-After`. |
