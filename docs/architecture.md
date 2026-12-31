# Request flow

Spring Security validates bearer JWTs before Spring MVC binds request records. Controllers delegate to transactional services. User and role repositories use JPA. Token and audit repositories use parameterized JDBC inside the same transactions for explicit locks and single-use updates. Entities stay inside the service boundary. ArchUnit guards package cycles, web-to-repository access and entity dependencies.

All routes use /api/v1. Success responses have success, message and data. HTTP 204 has no body. Failures use application/problem+json with code and requestId. Invalid fields appear under errors. Send X-Request-ID with up to 64 letters, digits, underscores, dots or hyphens. Otherwise the server generates one. The filter logs the route pattern, method, status and duration. Never log authorization headers, request bodies, credentials or reset links.

GET /api/v1/users accepts page (zero-based), perPage (1–100, default 20), sort (createdAt, email, firstName, lastName), direction (ASC or DESC), status and search. Results include items, page, perPage, totalItems, totalPages, hasNext and hasPrevious.

Inject a fresh RestClient.Builder for each external provider. Defaults are 3 seconds to connect and 10 seconds to read. Upstream HTTP errors map to UPSTREAM_ERROR. Mutations have no application retry. Verify webhook signatures against the raw body with the provider SDK, check timestamp freshness and enforce a unique provider event ID in the same transaction as the state change.

StorageService accepts JPEG and PNG up to MAX_FILE_SIZE and 16 million pixels. It checks image decoding before streaming to the configured store. Opaque file UUIDs are scoped to the authenticated principal. Close download streams. Local files stay outside web roots. S3 supports 5-minute signed GET URLs. Treat issued URLs as credentials. No public storage or arbitrary mail endpoint is exposed.
