# Deploy the API on Coolify

[README](../README.md) · [Local development](development.md) · [Docker on a VPS](docker.md) · [Environment reference](configuration.md)

Use the repository's [Dockerfile](../Dockerfile) to build one Java 21 image. The image runs as UID and GID 10001, uses the prod profile and listens on port 8080. The development Compose file is for local services. Keep the production database, SMTP service and private keys separate.

## 1. Prepare and test a release

Run these commands in a checkout with Docker running. The smoke test creates its own disposable PostgreSQL and Mailpit containers.

```sh
make verify
docker build -t spring-boot-skeleton:local .
python3 scripts/smoke.py
```

Verify the target Git revision is available to Coolify. Include the Maven wrapper, `.mvn/`, `pom.xml`, `src/`, `docs/skeleton.postman_collection.json`, `.dockerignore` and `Dockerfile`. Keep local keys and `.env` out of the repository. The build does not require a prebuilt JAR.

Provision a private PostgreSQL database and user on a network reachable from the application. Record its internal hostname, port, database, username and password. Flyway needs permission to create and alter objects in the target schema. For an existing database, [back it up and test the restore](database.md) before deploying migrations.

## 2. Configure the application

Create an application from your Git repository and choose the branch or release revision. Set the following values using the [Coolify Dockerfile settings](https://coolify.io/docs/applications/builds/dockerfile).

| Setting | Value for this repository |
|---|---|
| Build method | Dockerfile |
| Base directory | `/` for the repository root |
| Dockerfile location | `/Dockerfile` |
| Ports Exposes | `8080` |
| Build and start overrides | Leave empty. The Dockerfile builds and starts the JAR |
| Domain | Your API hostname, for example `https://api.example.org` |
| Public port mappings | None required when using the Coolify proxy |

Point the hostname at the server and configure HTTPS. Keep the API private or restrict ingress until initial seeding is complete. The database, mail server and worker need no public domain.

## 3. Mount signing keys and persistent data

Create a different signing pair for each environment. On a trusted Linux host run the following once in a new private directory. If this deployment already exists, restore its keys instead of regenerating them.

```sh
umask 077
mkdir api-production-keys
cd api-production-keys
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:3072 -out private.pem
openssl pkey -in private.pem -pubout -out public.pem
```

Use [Coolify persistent storage](https://coolify.io/docs/applications/configuration/persistent-storage) to mount the files from the server. The paths in the right column are inside the container. Grant the runtime UID 10001 read access to the keys, with no public access. Use the same pair across replicas of the same environment.

| Purpose | Container path |
|---|---|
| PKCS#8 private key, read-only | `/run/secrets/api/private.pem` |
| X.509 public key, read-only | `/run/secrets/api/public.pem` |
| Persistent local uploads, writable | `/app/uploads` |
| Optional persistent daily logs, writable | `/app/logs` |

Use private S3-compatible storage when replicas must share uploads. Give each process its own log directory or use console-only logging. Without persistent storage files in a container disappear when it is replaced.

## 4. Set runtime variables

Enter these values in the application runtime environment. Replace every example hostname, address and secret placeholder. Keep production credentials out of build arguments. The prod profile does not load your development `.env`.

```dotenv
SPRING_PROFILES_ACTIVE=prod
APP_NAME=Example API
SERVER_PORT=8080
DB_HOST=postgres-internal-host
DB_PORT=5432
DB_NAME=example_api
DB_USERNAME=example_api
DB_PASSWORD=REPLACE_WITH_DATABASE_SECRET
JWT_PRIVATE_KEY_PATH=/run/secrets/api/private.pem
JWT_PUBLIC_KEY_PATH=/run/secrets/api/public.pem
JWT_ISSUER=example-api-production
JWT_AUDIENCE=example-api
FRONTEND_URL=https://app.example.org
CORS_ALLOWED_ORIGINS=https://app.example.org
REGISTRATION_ENABLED=false
EMAIL_VERIFICATION_REQUIRED=true
MAIL_ENABLED=true
MAIL_HOST=smtp.example.org
MAIL_PORT=587
MAIL_AUTH=true
MAIL_TLS=true
MAIL_USERNAME=REPLACE_WITH_SMTP_USER
MAIL_PASSWORD=REPLACE_WITH_SMTP_SECRET
MAIL_FROM=no-reply@example.org
SWAGGER_ENABLED=false
LOG_LEVEL=INFO
LOG_FILE_ENABLED=false
```

This first-deploy example keeps registration closed until the roles exist. Use a working STARTTLS SMTP service. The HTTPS frontend must handle the verification and password reset links. If intentionally running without email, disable both MAIL_ENABLED and EMAIL_VERIFICATION_REQUIRED. Users cannot recover passwords by email in that mode.

Coolify receives structured JSON console output. To also keep daily files, enable LOG_FILE_ENABLED and mount a writable volume at /app/logs. Configure console log retention separately. See [logging configuration](configuration.md#logging).

For multiple replicas, configure Redis for shared rate limits and caching. If the proxy forwards client IPs, trust only the actual ingress addresses. See [runtime integrations](configuration.md#runtime-integrations).

## 5. Deploy and seed

Deploy the application. Check the logs for successful Flyway migrations and application startup. The Dockerfile already checks readiness. A [Coolify dashboard health check](https://coolify.io/docs/applications/configuration/health-checks) overrides the image check. Leave the dashboard override off to keep the image check, or use matching settings.

| Probe setting | Value |
|---|---|
| Protocol, method and port | HTTP GET on internal port 8080 |
| Path | `/actuator/health/readiness` |
| Expected response | HTTP 200 |
| Start period | 60 seconds |
| Interval, timeout and retries | 30 seconds, 5 seconds, 3 retries |

Run the following once in the deployed API container's terminal. The new JVM inherits the production runtime settings and mounted keys. It exits after seeding. The existing API keeps running.

```sh
LOG_FILE_ENABLED=false JOB_WORKER_ENABLED=false CLEANUP_CRON=- \
  java -jar /app/app.jar --app.command=seed --spring.main.web-application-type=none
```

To create a SUPER_ADMIN, supply ADMIN_EMAIL and ADMIN_PASSWORD to that command via temporary secrets or use the [Bash prompt example](development.md#create-an-administrator) with the Java command above in place of `make seed`. The password must be at least 12 characters and at most 72 UTF-8 bytes. Never place it in a command line or a committed file. Verify the seed process exited successfully and remove temporary credentials. If memory is limited, run a one-off container using the same image, private network, key mounts and runtime settings as described in the [Docker guide](docker.md#seed-the-database).

Set REGISTRATION_ENABLED=true and redeploy only if public sign-up is intended. Keep Swagger disabled unless you want public API schemas and the Postman collection.

## 6. Verify the deployment

Replace the domain below. Run from a machine that can reach the deployment.

```sh
origin=https://api.example.org
curl -fsS "$origin/actuator/health/readiness"
curl -fsS "$origin/actuator/health/liveness"
curl -isS "$origin/api/v1/users/me"
curl -sS -o /dev/null -w '%{http_code}\n' "$origin/postman.json"
```

The probes should return UP. An unauthenticated profile request should return 401 with an X-Request-ID header. With the configuration above the Postman download should return 404. Open the landing page, check the displayed version and sign in with a test account. If registration is enabled, test actual email delivery and verification before inviting users.

## 7. Worker, updates and rollback

For a separate JobRunr worker, enable JOBS_ENABLED on both resources. Set JOB_WORKER_ENABLED=false on the API and true on the worker. Use the same image, PostgreSQL database, keys and SMTP settings. A worker with `SPRING_MAIN_WEB_APPLICATION_TYPE=none` needs the image HTTP health check disabled. Alternatively, leave HTTP enabled for a private readiness probe and do not assign a public domain. See [job operations](jobs.md).

Before updating, retain the previous revision and take a backup. Deploy the new revision, watch the migration logs and repeat the checks above. If the new app fails, redeploy the previous revision only if it supports the current database schema. Application rollback does not reverse Flyway migrations. Use a forward migration or the [restore procedure](database.md) when required.

| Symptom | First check |
|---|---|
| Build cannot find the wrapper or collection | Confirm the build context is the repository root and the required files are tracked. |
| Key error or permission denied | Check both container paths and access for UID 10001. |
| Database connection refused | Check the internal hostname, shared network and PostgreSQL credentials. Localhost refers to the API container. |
| Unhealthy or proxy error | Check the startup log, internal port, path, health override and start period. |
| Email startup failure | Check MAIL_FROM, MAIL_HOST, HTTPS frontend URL and verification settings. |
