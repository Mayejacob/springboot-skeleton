# Spring Boot Skeleton — Implementation Plan

## 1. Objective

Build a reusable, production-ready Java REST API starter that reduces project setup time while remaining straightforward to understand, maintain and extend. Inspired by the FastAPI skeleton at https://github.com/Mayejacob/fastapi-skeleton, but designed around Spring Boot conventions rather than copying Python architecture.

Repository name: `springboot-skeleton`.

## 2. Architecture and principles

Use a single Maven application with **package-by-layer architecture**. Controllers, services, repositories, entities and DTOs are shared top-level packages. Group DTOs by subject only when useful. Introduce feature modules or additional Maven modules only when actual project complexity warrants them.

- Controllers handle HTTP input, validation and response status.
- Services own business rules, authorization checks and transaction boundaries.
- Repositories handle persistence and queries.
- Entities represent database state; DTOs define public API contracts.
- Mappers convert entities into DTOs.
- Configuration defines Spring beans and typed settings.
- Infrastructure adapters isolate external systems where interchangeable implementations are useful.
- Use constructor injection, explicit dependencies and composition.
- Avoid generic CRUD controllers/services, interfaces for every service, unnecessary domain/application/adapter layers and circular dependencies.

Request flow: HTTP → security filters → controller (validated DTO) → service → repository → database. The service maps results to response DTOs; the controller returns the appropriate HTTP response. Exceptions are translated centrally.

## 3. Technology choices

| Area | Proposed default |
|---|---|
| Java | Java 21 LTS baseline; Java 25 LTS optional |
| Framework | Spring Boot 4.x, Spring MVC |
| Build | Maven and Maven Wrapper |
| Database | PostgreSQL, Spring Data JPA, Hibernate, HikariCP |
| Migrations | Flyway SQL migrations |
| Security | Spring Security, JWT resource server support, RSA signing |
| Validation | Jakarta Bean Validation |
| DTOs | Java records; MapStruct where mapping is repetitive |
| Cache | Spring Cache, Caffeine; optional Redis |
| Rate limiting | Bucket4j, local or distributed backend |
| Email | Spring Mail, Thymeleaf, Mailpit for development |
| Jobs | Spring scheduling, bounded async execution; optional JobRunr |
| Storage | Local filesystem; optional AWS SDK S3-compatible adapter |
| HTTP integrations | Spring RestClient; optional Resilience4j |
| Documentation |  OpenAPI SpringDoc|
| Observability | Actuator, Micrometer, SLF4J, Logback |
| Tests | JUnit Jupiter, Mockito, MockMvc, Testcontainers, ArchUnit |
| Quality | Spotless, JaCoCo, dependency scanning |
| Deployment | Docker with coolify |

Pin mutually compatible stable versions during implementation. Use Spring Boot dependency management; verify third-party starter compatibility before selecting exact versions. Java 21 is a conservative portability default, not a mandatory requirement.

## 4. Repository structure

```text
springboot-skeleton/
├── .github/
│   ├── workflows/ci.yml
│   └── dependabot.yml
├── .mvn/wrapper/
├── docs/
│   ├── architecture.md
│   ├── authentication.md
│   ├── configuration.md
│   ├── database.md
│   ├── jobs.md
│   ├── deployment.md
│   └── development.md
├── scripts/
│   ├── setup.sh
│   ├── setup.ps1
│   ├── generate-keys.sh
│   └── generate-resource.sh
├── src/
│   ├── main/
│   │   ├── java/com/mayeconcept/skeleton/
│   │   │   ├── SkeletonApplication.java
│   │   │   ├── controller/
│   │   │   │   ├── AuthController.java
│   │   │   │   ├── UserController.java
│   │   │   │   └── RoleController.java
│   │   │   ├── service/
│   │   │   │   ├── AuthService.java
│   │   │   │   ├── UserService.java
│   │   │   │   ├── RoleService.java
│   │   │   │   ├── TokenService.java
│   │   │   │   ├── PasswordResetService.java
│   │   │   │   └── EmailVerificationService.java
│   │   │   ├── repository/
│   │   │   │   ├── UserRepository.java
│   │   │   │   ├── RoleRepository.java
│   │   │   │   ├── PermissionRepository.java
│   │   │   │   ├── RefreshTokenRepository.java
│   │   │   │   └── VerificationTokenRepository.java
│   │   │   ├── entity/
│   │   │   │   ├── User.java
│   │   │   │   ├── Role.java
│   │   │   │   ├── Permission.java
│   │   │   │   ├── RefreshToken.java
│   │   │   │   └── VerificationToken.java
│   │   │   ├── dto/
│   │   │   │   ├── request/
│   │   │   │   │   ├── LoginRequest.java
│   │   │   │   ├── response/
│   │   │   │   │   ├── UserResponse.java
│   │   │   ├── mapper/
│   │   │   │   ├── UserMapper.java
│   │   │   │   └── RoleMapper.java
│   │   │   ├── enums/
│   │   │   │   ├── UserStatus.java
│   │   │   │   └── TokenPurpose.java
│   │   │   ├── common/
│   │   │   │   ├── response/
│   │   │   │   │   ├── ApiResponse.java
│   │   │   │   │   └── PageData.java
│   │   │   │   ├── persistence/
│   │   │   │   │   └── BaseEntity.java
│   │   │   │   └── exception/
│   │   │   │       ├── GlobalExceptionHandler.java
│   │   │   │       └── Problem.java
│   │   │   ├── config/
│   │   │   │   ├── SecurityConfig.java
│   │   │   │   ├── WebConfig.java
│   │   │   │   ├── OpenApiConfig.java
│   │   │   │   ├── CacheConfig.java
│   │   │   │   ├── AsyncConfig.java
│   │   │   │   ├── JpaConfig.java
│   │   │   │   ├── HttpClientConfig.java
│   │   │   │   └── properties/
│   │   │   ├── security/
│   │   │   │   ├── JwtTokenService.java
│   │   │   │   ├── CustomUserDetailsService.java
│   │   │   │   ├── AuthenticatedUser.java
│   │   │   │   ├── JwtAuthenticationConverter.java
│   │   │   │   ├── AuthenticationEntryPointImpl.java
│   │   │   │   └── AccessDeniedHandlerImpl.java
│   │   │   ├── filter/
│   │   │   │   ├── RequestIdFilter.java
│   │   │   │   ├── RequestLoggingFilter.java
│   │   │   │   └── RateLimitFilter.java
│   │   │   ├── specification/
│   │   │   │   └── UserSpecification.java
│   │   │   ├── validation/
│   │   │   ├── infrastructure/
│   │   │   │   ├── mail/
│   │   │   │   ├── storage/
│   │   │   │   ├── ratelimit/
│   │   │   │   └── http/
│   │   │   ├── job/
│   │   │   │   ├── EmailJob.java
│   │   │   │   └── TokenCleanupJob.java
│   │   │   ├── event/
│   │   │   ├── seeder/
│   │   │   │   ├── DatabaseSeeder.java
│   │   │   │   ├── SeederRunner.java
│   │   │   │   ├── RoleSeeder.java
│   │   │   │   └── AdminUserSeeder.java
│   │   │   └── util/
│   │   └── resources/
│   │       ├── db/migration/
│   │       ├── templates/emails/
│   │       ├── application.properties
│   │       ├── application-dev.properties
│   │       ├── application-test.properties
│   │       ├── application-staging.properties
│   │       ├── application-prod.properties
│   │       └── logback-spring.xml
│   └── test/
│       ├── java/com/mayeconcept/skeleton/
│       │   ├── controller/
│       │   ├── service/
│       │   ├── repository/
│       │   ├── integration/
│       │   ├── architecture/
│       │   └── support/
│       └── resources/
├── .env.example
├── .gitignore
├── .dockerignore
├── .editorconfig
├── Dockerfile
├── Makefile
├── mvnw
├── mvnw.cmd
├── pom.xml
├── README.md
└── LICENSE
```

This is a target structure, not a requirement to create empty packages. Add files as their functionality is implemented. Keep business services in `service/`; use `infrastructure/` only for external technical adapters. Do not duplicate the same responsibility in both packages.

## 5. Example resource implementation

```java
@RestController
@RequestMapping("/api/v1/users")
public class UserController {
    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('users:read')")
    public ResponseEntity<ApiResponse<UserResponse>> findById(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success(userService.findById(id)));
    }
}
```

```java
@Service
@Transactional(readOnly = true)
public class UserService {
    private final UserRepository userRepository;
    private final UserMapper userMapper;

    public UserService(UserRepository userRepository, UserMapper userMapper) {
        this.userRepository = userRepository;
        this.userMapper = userMapper;
    }

    public UserResponse findById(UUID id) {
        var user = userRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return userMapper.toResponse(user);
    }
}
```

```java
public interface UserRepository extends JpaRepository<User, UUID>,
        JpaSpecificationExecutor<User> {
    Optional<User> findByEmail(String email);
    boolean existsByEmail(String email);
}
```

```java
public record UserResponse(UUID id, String email, String firstName,
                           String lastName, UserStatus status, Instant createdAt) {}
```

These snippets illustrate the intended conventions; they are not a complete compiled application. Use explicit types in public contracts and `var` for readable local inference. Prefer records over arbitrary maps for structured API data. Use BigDecimal for monetary amounts, UTC Instant for timestamps, LocalDate for date-only values and Optional for appropriate return values.

## 6. API foundation

- Version routes under `/api/v1`.
- Implement `ApiResponse<T>` as a typed success envelope with `success`, `message` and `data`.
- Provide `PageData<T>` with items, page, perPage, totalItems, totalPages, hasNext and hasPrevious. Document a consistent page numbering convention (zero-based by default, matching Spring Data).
- Use RFC 9457 ProblemDetail for errors, including stable error codes, request ID and field validation errors.
- Centralize exception handling with `@RestControllerAdvice`; align Spring Security 401/403 handlers with the same error format.
- Use proper HTTP status codes, including 201, 204, 400, 401, 403, 404, 409, 429 and 500. Do not attach a body to 204 responses.
- Validate requests with `@Valid`; enforce business invariants in services and database constraints.
- Support bounded pagination, allowlisted sort fields, filtering and search through JPA Specifications.
- Never return JPA entities directly or expose stack traces and sensitive fields.

Example success:

```json
{"success":true,"message":"User retrieved","data":{"id":"9e4cc6c0-6bb1-4f24-bab5-17d9a15925d8","email":"user@example.com"}}
```



## 7. Authentication, authorization and security

Implement registration, login, refresh, logout, logout-all, email verification/resend, password reset, password change, profile management, account suspension and admin user management.

| Method | Endpoint |
|---|---|
| POST | /api/v1/auth/register |
| POST | /api/v1/auth/login |
| POST | /api/v1/auth/refresh |
| POST | /api/v1/auth/logout |
| POST | /api/v1/auth/verify-email |
| POST | /api/v1/auth/resend-verification |
| POST | /api/v1/auth/forgot-password |
| POST | /api/v1/auth/reset-password |
| GET, PATCH | /api/v1/users/me |
| PUT | /api/v1/users/me/password |
| GET | /api/v1/users |
| GET | /api/v1/users/{id} |
| PATCH | /api/v1/users/{id}/status |
| GET, POST | /api/v1/roles |
| PATCH, DELETE | /api/v1/roles/{id} |
| PUT | /api/v1/users/{id}/roles |

use uuid as the main id not int
Security requirements:

- Spring Security authenticates JWTs using its built-in resource server support. Validate signature, issuer, audience and expiry.
- Use RS256 signing keys generated per project and stored outside source control.
- Access tokens: 8 hours; opaque refresh tokens: 30 days, stored as hashes, rotated atomically with reuse detection and session-family revocation.
- Password hashing: Spring PasswordEncoder using BCrypt or Argon2 with calibrated parameters.
- Reset and verification tokens: cryptographically random, hashed, purpose-bound, expiring and single-use. Suggested expiry: 15 minutes and 24 hours respectively.
- Default roles: SUPER_ADMIN, ADMIN, USER. Granular authorities such as `users:read`, `users:update`, `roles:manage`.
- Enable method security and enforce object-level access checks; prevent privilege escalation.
- Logout revokes refresh sessions; access tokens remain valid until expiry unless a revocation/version check is configured. Define immediate suspension behavior explicitly.
- Configurable registration and email verification; verification-required deployments must have working email delivery.
- Generic password reset responses to prevent account enumeration.
- CORS allowlist; CSRF policy appropriate to token transport (cookie-based authentication requires CSRF protection).
- HTTPS in production, secure headers, secret redaction and authentication audit events.
- Rate limit sensitive routes; trust forwarded IP headers only from configured proxies.
- No hardcoded production credentials or default administrator passwords.

## 8. Database and migrations

Use PostgreSQL with Flyway and `spring.jpa.hibernate.ddl-auto=validate`. Disable Open Session in View. Configure HikariCP and transaction boundaries in services.

Initial migrations:

```text
V1__create_users.sql
V2__create_roles_and_permissions.sql
V3__create_user_roles_and_role_permissions.sql
V4__create_refresh_tokens.sql
V5__create_verification_tokens.sql
V6__create_audit_events.sql
```

Use UUID primary keys, normalized unique emails, foreign keys, appropriate indexes and database constraints. Implement JPA auditing for createdAt/updatedAt; use optimistic locking where concurrent writes matter. Soft deletion is optional and must have explicit query and uniqueness semantics.

Flyway runs on startup in development; production may use a separate migration step. Never edit an already-applied migration. Document backup, restore and forward-fix procedures.

Seeders implement a simple `DatabaseSeeder` contract with execution order and `seed()`. Make seeders idempotent. Seed roles and permissions, optional development data and an explicitly configured administrator. Run seeders via an explicit command/profile, not on every production startup.

## 9. Configuration and environment profiles

Use `@ConfigurationProperties` with validation for application-specific settings. Profiles: dev, test, staging, prod. Keep shared defaults in application.properties and override only environment differences.

```dotenv
APP_NAME=Spring Boot Skeleton
SPRING_PROFILES_ACTIVE=dev
SERVER_PORT=8080
DB_HOST=localhost
DB_PORT=5432
DB_NAME=skeleton
DB_USERNAME=postgres
DB_PASSWORD=
JWT_ISSUER=springboot-skeleton
JWT_AUDIENCE=skeleton-api
JWT_PRIVATE_KEY_PATH=
JWT_PUBLIC_KEY_PATH=
JWT_ACCESS_TOKEN_MINUTES=480
JWT_REFRESH_TOKEN_DAYS=30
REGISTRATION_ENABLED=true
EMAIL_VERIFICATION_REQUIRED=true
CACHE_TYPE=caffeine
CACHE_TTL_SECONDS=300
REDIS_HOST=localhost
REDIS_PORT=6379
REDIS_PASSWORD=
RATE_LIMIT_ENABLED=true
MAIL_ENABLED=true
MAIL_HOST=localhost
MAIL_PORT=1025
MAIL_USERNAME=
MAIL_PASSWORD=
MAIL_FROM=no-reply@example.com
STORAGE_DRIVER=local
STORAGE_PATH=./uploads
MAX_FILE_SIZE=10MB
S3_ENDPOINT=
S3_BUCKET=
S3_REGION=
JOBS_ENABLED=false
JOB_WORKER_ENABLED=false
JOB_DASHBOARD_ENABLED=false
SWAGGER_ENABLED=true
CORS_ALLOWED_ORIGINS=http://localhost:3000
LOG_LEVEL=INFO
```

Explicitly bind custom environment variables to Spring properties. Spring Boot does not automatically load arbitrary `.env` files; provide a safe launcher or Docker  configuration. Production startup must fail fast for missing required secrets or incompatible feature settings. Use cloud credential chains or secret injection for S3.

## 10. Caching and rate limiting

Use Spring Cache annotations rather than creating a generic cache wrapper without a need. Support none, Caffeine and Redis. Configure per-cache TTL, bounded local cache size, serialization and invalidation after successful writes. Never cache credentials or sensitive token data.

Use Bucket4j for configurable limits, returning HTTP 429 and Retry-After. Suggested defaults: general API 120/minute, login 5/minute, registration 5/minute, password reset and verification resend 3/15 minutes. Apply appropriate account and IP keys. Use Redis-backed distributed limits for multi-replica deployments; local limits are suitable only for single-instance use.

## 11. Email and storage

MailService uses a central sender with a shared Thymeleaf base layout and per-message templates. It should support plain text, HTML templates and attachments. Use Spring Mail with Thymeleaf templates for welcome, verification, password reset and password change notifications. Use Mailpit locally. Configure SMTP TLS, timeouts, sender identity and delivery failure handling. Durable jobs are recommended for important email delivery; avoid sending email inside an uncommitted database transaction.

StorageService should support upload, download, delete and signed URLs where applicable. Provide local and optional S3-compatible implementations (AWS S3, MinIO, Cloudflare R2). Validate file size and actual content type, generate safe object keys, prevent path traversal, enforce access controls and keep uploads private by default. Use streams or presigned transfers for large files.

## 12. Background processing and concurrency

| Requirement | Approach |
|---|---|
| Noncritical asynchronous work | @Async with configured executor |
| Simple periodic maintenance | @Scheduled |
| Durable background jobs | Optional JobRunr with persistent storage |
| Distributed messaging | Optional RabbitMQ extension |
| Large batch workloads | Optional Spring Batch extension |
| Concurrent blocking I/O | Virtual threads where appropriate |
| Internal notifications | Spring application events |

Include a token cleanup task and an example email job. Configure retries, backoff, idempotency, job failure inspection and graceful shutdown. Protect recurring tasks against duplicate execution across replicas. Keep the job dashboard disabled or authenticated in production. Support a separate worker process using the same application image. Use after-commit events or a transactional outbox when durable work must be coordinated with database changes. Bound access to downstream resources even when using virtual threads.

## 13. External integrations

Configure Spring RestClient with connection/read timeouts and reusable builder settings. Keep provider-specific clients separate. Translate upstream errors into meaningful application exceptions. Optional Resilience4j support for circuit breakers and safe retries. Do not automatically retry non-idempotent payment or mutation requests without idempotency protection. Document webhook signature verification and idempotency as patterns, not mandatory generic business modules.

## 14. Logging, observability and audit

- SLF4J and Logback; readable development logs and structured production logs.
- Request ID generation/validation, MDC correlation and response header propagation.
- Log HTTP method, route, status and duration without sensitive request bodies or tokens.
- Actuator health, readiness and liveness probes; Micrometer JVM, HTTP and database metrics.
- Optional Prometheus, Grafana and OpenTelemetry integrations.
- Restrict management endpoints; expose only necessary health information publicly.
- Persist security-sensitive audit events with actor, action, target, timestamp and request ID; define retention policy.

## 15. Documentation

Configure SpringDoc OpenAPI and Swagger UI, with bearer authentication, typed request/response schemas, pagination and common errors.  Include a Bruno or Postman collection, curl examples, architecture notes, configuration reference, migration instructions and deployment guide.

## 16. Testing and quality

Mirror the shared production packages in tests. Use unit tests for services, MockMvc for controllers, DataJpaTest for repositories, Spring Security Test for authorization, and Testcontainers for real PostgreSQL and optional Redis integration. Use WireMock for external HTTP clients.

Required tests: registration/login/refresh rotation and replay, token expiry, role and ownership enforcement, password reset, validation, pagination, migration from empty database, seeder idempotency, cache invalidation, rate limits, storage safety, disabled optional integrations and job retry behavior when enabled.

ArchUnit rules: controllers must not access repositories directly; repositories must not depend on services/controllers; entities must not depend on web DTOs; no circular package dependencies. Avoid artificial coverage targets that encourage low-value tests; establish meaningful coverage thresholds for critical code. Use Spotless, JaCoCo and Maven verify.

## 17. Docker, CI/CD and deployment

Use a multi-stage Dockerfile with a non-root Java runtime, health checks and graceful shutdown. Default local Compose services: PostgreSQL and Mailpit (when email is enabled). Optional profiles: Redis, MinIO, worker and RabbitMQ. Support local IDE execution and container execution. Do not publish database or management ports publicly in production.
Use the Dockerfile build pack for Coolify deployment.

GitHub Actions on pull requests: checkout, Java setup, Maven cache, formatting check, compile, unit/integration tests, architecture checks, coverage, dependency scan and Docker build. Publish versioned images only on authorized release workflows. Include Dependabot and container scanning. Document Coolify/VPS deployment, TLS termination, persistent volumes, backups and environment secrets.

## 18. Developer tooling

Provide interactive and noninteractive setup modes. Prompt for project name, group ID, artifact ID, base package and optional integrations. Rename source and test packages, Maven coordinates and application identifiers safely; generate local signing keys and environment settings. Validate configuration and refuse destructive overwrites. Keep generated secrets out of Git. A template should work without requiring the setup wizard if defaults are acceptable.

| Command | Purpose |
|---|---|
| make setup | Initialize a new project |
| make infra-up | Start development dependencies |
| make infra-down | Stop development dependencies |
| make dev | Run Spring Boot locally |
| make build | Build executable JAR |
| make test | Run tests |
| make verify | Run full quality checks |
| make format | Format Java source |
| make migrate | Apply migrations explicitly |
| make seed | Run seeders |
| make worker | Start optional job worker |
| make resource NAME=product | Generate a new resource |

The resource generator must follow the shared layer structure:

```text
controller/ProductController.java
service/ProductService.java
repository/ProductRepository.java
entity/Product.java
mapper/ProductMapper.java
dto/product/CreateProductRequest.java
dto/product/UpdateProductRequest.java
dto/product/ProductResponse.java
```

Generate starter tests in corresponding test packages and an optional migration template with a unique version. Never overwrite existing files silently. Generated CRUD is a starting point, not a universal business abstraction.

## 19. Scope and defaults

| Capability | Default |
|---|---|
| REST API, validation, errors, pagination | Core |
| PostgreSQL, JPA, Flyway, seeders | Core |
| Authentication, users, roles and permissions | Core |
| Request logging, health, tests, CI, Docker | Core |
| Caffeine cache, local rate limiting | Core, configurable |
| Email and local storage | Configurable, local defaults |
| Redis, S3, durable jobs | Optional integrations |
| RabbitMQ, Spring Batch, advanced telemetry | Optional extensions |
| OAuth providers, multi-tenancy, WebSockets, payments, Kafka | Future/project-specific |

Disabled integrations must not require running external services. Keep the base project lightweight; avoid adding dependencies merely to advertise features.

## 20. Implementation roadmap

### Phase 1 — Foundation
- [x] Initialize Maven Wrapper and Spring Boot application.
- [x] Establish shared package structure and coding conventions.
- [x] Configure profiles, PostgreSQL, Compose and Flyway.
- [x] Implement base entity, auditing and initial migration tests.

### Phase 2 — API infrastructure
- [x] Implement typed success and pagination responses.
- [x] Implement ProblemDetail errors and validation.
- [x] Add request correlation, logging, pagination and filtering.
- [x] Configure OpenAPI and health endpoints.

### Phase 3 — Authentication and users
- [x] Create user, role and permission entities and JDBC token repositories.
- [x] Implement JWT security, registration, login and refresh rotation.
- [x] Implement logout, verification, reset and password change.
- [x] Implement user administration, authorization and seeders.
- [x] Test security flows and negative cases.

### Phase 4 — Reusable infrastructure
- [x] Implement email templates and Mailpit integration.
- [x] Implement local storage and optional S3 adapter.
- [x] Configure Caffeine, optional Redis and rate limiting.
- [x] Configure external HTTP clients and timeouts.

### Phase 5 — Jobs and concurrency
- [x] Configure async execution and scheduling.
- [x] Implement token cleanup and email jobs.
- [x] Add optional durable JobRunr worker and retry/idempotency tests.

### Phase 6 — Production readiness
- [x] Complete integration, architecture and security tests.
- [x] Add Dockerfile, CI pipeline and dependency scanning.
- [x] Configure production logging, metrics and secure management endpoints.
- [x] Verify optional services can be disabled.

### Phase 7 — Developer experience
- [x] Implement setup and package renaming scripts.
- [x] Implement resource generator and Makefile commands.
- [x] Write README, guides and API collection.
- [x] Test a fresh generated project end to end.

## 21. Definition of done

A fresh clone can be configured, started and tested using documented commands. Migrations and seeders work on a clean database. Authentication and authorization pass positive and negative tests. API documentation matches actual behavior. A generated Product resource compiles in the shared layer structure. Optional integrations do not prevent startup when disabled. Production image runs as non-root and passes health checks. CI passes without committed secrets. Documentation explains configuration, deployment and extension points.

Expected workflow:

```bash
make setup
make infra-up
make seed
make dev
make resource NAME=product
make verify
```

## 22. References and implementation notes

- Existing inspiration: https://github.com/Mayejacob/fastapi-skeleton
- Spring Boot: https://docs.spring.io/spring-boot/reference/
- Spring Security: https://docs.spring.io/spring-security/reference/
- Spring Data JPA: https://docs.spring.io/spring-data/jpa/reference/
- RFC 9457: https://www.rfc-editor.org/rfc/rfc9457
- Testcontainers: https://java.testcontainers.org/

This document revises the previous blueprint to use shared layer packages instead of feature-specific controller/service/repository trees. The technology selections, security defaults and optional integrations are proposed design decisions. Exact dependency compatibility and implementation details must be verified when building. See README.md for the current implementation status.
