# Configuration

Shared settings live in application.properties. The dev profile imports the optional .env file from the working directory. Test uses Testcontainers. Staging and prod use structured logging and require external key files. Do not copy a development .env into an image.

| Variables | Meaning |
|---|---|
| APP_NAME, SERVER_PORT, SPRING_PROFILES_ACTIVE | Display name, HTTP port and profile |
| GITHUB_URL | Optional landing page link in the form https://github.com/owner/repository |
| DB_HOST, DB_PORT, DB_NAME, DB_USERNAME, DB_PASSWORD, DB_POOL_SIZE | PostgreSQL and Hikari pool (10 by default) |
| JWT_PRIVATE_KEY_PATH, JWT_PUBLIC_KEY_PATH | PKCS#8 RSA private and X.509 public PEM paths |
| JWT_ISSUER, JWT_AUDIENCE, JWT_ACCESS_TOKEN_MINUTES, JWT_REFRESH_TOKEN_DAYS | Set unique values per environment |
| REGISTRATION_ENABLED, EMAIL_VERIFICATION_REQUIRED, FRONTEND_URL | Registration policy and trusted frontend origin |
| CORS_ALLOWED_ORIGINS, SWAGGER_ENABLED | Comma-separated allowlist and documentation switch |
| MAIL_ENABLED, MAIL_FROM, MAIL_HOST, MAIL_PORT, MAIL_AUTH, MAIL_USERNAME, MAIL_PASSWORD, MAIL_TLS | SMTP. STARTTLS required outside dev by default |
| CACHE_TYPE, CACHE_TTL_SECONDS | none, caffeine or redis. Role listing TTL defaults to 300 seconds |
| RATE_LIMIT_ENABLED, RATE_LIMIT_BACKEND | local or redis. Use redis across multiple replicas |
| RATE_GENERAL, RATE_LOGIN, RATE_REGISTER, RATE_RECOVERY | 120, 5, 5 per minute and 3 per 15 minutes. Bucket4j refills continuously |
| REDIS_HOST, REDIS_PORT, REDIS_PASSWORD | Private Redis server for cache and limits |
| STORAGE_DRIVER, STORAGE_PATH, MAX_FILE_SIZE | local or s3, ./uploads, 10MB |
| S3_BUCKET, S3_REGION, S3_ENDPOINT | Private bucket, signing region and optional custom endpoint. SDK default credential chain |
| JOBS_ENABLED, JOB_WORKER_ENABLED, CLEANUP_CRON | Durable scheduling, worker execution and UTC cleanup |
| ADMIN_EMAIL, ADMIN_PASSWORD | Only used by the explicit seed command |

For plain local operation use PostgreSQL and Mailpit. To disable email also set EMAIL_VERIFICATION_REQUIRED=false. Password reset needs mail delivery. Swagger defaults on in dev and off elsewhere. Only actuator health is exposed. Metrics are collected in process.

## Logging

[Logback](../src/main/resources/logback-spring.xml) keeps console output readable in development and uses structured ECS JSON in staging and production. The [file appenders](../src/main/resources/rolling-files.xml) write UTF-8 text with UTC timestamps and request IDs. The test profile disables file output.

| Setting | Default | Purpose |
|---|---|---|
| `LOG_LEVEL` | `INFO` | Root level for the console and application log |
| `LOG_FILE_ENABLED` | `true` | Set to `false` to disable both file appenders |
| `LOG_PATH` | `./logs` | Directory relative to the process working directory, or an absolute path |
| `LOG_MAX_HISTORY` | `14` | Days of compressed archives to retain |
| `LOG_MAX_FILE_SIZE` | `10MB` | Size threshold for an additional rollover within a day |
| `LOG_TOTAL_SIZE_CAP` | `1GB` | Maximum combined archive size for each appender |

The active files are `application.log` and `error.log`. ERROR events appear in both. An HTTP 4xx response alone does not generate an ERROR event. The first event in each stream after midnight UTC rolls the previous day's file. Within a day the archive index increments from zero. Logback cleans archives on startup and rollover. The size caps exclude active files and console logs. Budget for both archive sets, active files and temporary compression space.

Avoid sharing a log path across JVMs. `make worker` uses `./logs/worker` by default. Override it with `WORKER_LOG_PATH` in the shell. The one-off `make migrate` and `make seed` commands use console output only. Keep logs private and avoid verbose debugging in production.

## Landing page

The public page at `/` uses the application name and Maven build version. Its status indicator checks `/actuator/health/readiness` every 30 seconds while the tab is visible. The health link opens `/actuator/health`.

Set `SWAGGER_ENABLED=true` to make Swagger UI, the OpenAPI schema and the bundled Postman collection public. With the default production settings those links are hidden and `/postman.json` returns 404. The collection uses a local base URL by default. Change its `baseUrl` variable after importing it for another environment.

## Runtime integrations

One JAR includes Redis, S3 and JobRunr. Edit .env for dev or set runtime variables in Coolify, then restart the application. The default configuration uses Caffeine, local rate limits and local files. JobRunr is disabled.

Setup accepts --integrations redis,s3,jobs to prefill .env. Redis selects both the cache and rate limiter. You can enable either independently. S3 requires a bucket, region and credentials. Jobs enables both the scheduler and worker locally. For a separate worker set JOB_WORKER_ENABLED=false on the API and true on the worker, with JOBS_ENABLED=true on both.

Run docker compose --profile redis up -d to start Redis. For RustFS use --profile rustfs. Alternatively set MINIO_IMAGE to an accessible MinIO image and use --profile minio. Choose one backend and create a private bucket, set S3_ENDPOINT=http://localhost:9000 and S3_REGION=us-east-1 and export AWS_ACCESS_KEY_ID and AWS_SECRET_ACCESS_KEY for the SDK. The local S3 user is localdev and its development password comes from DB_PASSWORD. RabbitMQ is an optional Compose service for project extensions. The application does not require a message broker.

Use dedicated Redis per environment. Neither credentials nor JWTs are cached. Authorization bypasses the role listing cache. Rate limiting uses the direct IP by default. Behind a trusted reverse proxy set FORWARD_HEADERS_STRATEGY=native and TRUSTED_PROXY_REGEX to a narrow Java regex for only the proxy addresses. Strip untrusted forwarded headers at ingress and keep the application port private.
