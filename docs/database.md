# PostgreSQL

Flyway applies versioned SQL on startup. Hibernate validates the result with Open Session in View disabled. Keep applied SQL immutable. Add a new migration for each change. Use make migrate for a standalone dev migration, and make seed to install roles and permissions. Seeding is explicit and repeatable. The seed command refuses to promote an existing ordinary account by matching email.

For an initial administrator provide ADMIN_EMAIL and ADMIN_PASSWORD through the process environment when seeding. Clear them afterward. An existing administrator password is never overwritten.

Before deployment create a restricted backup using PostgreSQL client settings (PGHOST, PGUSER, PGDATABASE and a protected password file).

```sh
pg_dump -Fc -f backup.dump "$PGDATABASE"
createdb skeleton_restore
pg_restore --exit-on-error --no-owner -d skeleton_restore backup.dump
```

Store encrypted backups outside the server, restrict access and rehearse recovery. Check row counts, flyway_schema_history and application readiness against an isolated restore. Stop writes before switching the application to restored data. Invalidate sessions after recovery. For a failed upgrade inspect migration state and correct it using a new forward migration. Avoid resetting production volumes.
