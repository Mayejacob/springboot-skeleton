# Run the production image on a Docker VPS

[README](../README.md) · [Coolify deployment](deployment.md) · [Configuration](configuration.md)

Use this guide for a Linux server with Docker Engine, Bash, a host-based HTTPS reverse proxy and a provisioned PostgreSQL database. For local development use [Make and Compose](development.md) instead. The examples use a private Docker network named `api-private` and bind the API to loopback. Run the commands from the same Bash session unless noted.

## Build the image

From a checkout of the release revision, choose a unique tag for each release. If building elsewhere, transfer the image through your authorized registry and pull the same tag on the server.

```bash
image=spring-boot-skeleton:release-1
docker build -t "$image" .
docker image inspect "$image" --format '{{.Config.User}}'
```

Expect `10001:10001`. To verify the image against disposable services, use `SMOKE_IMAGE="$image" python3 scripts/smoke.py` on the build machine.

## Prepare the network, keys and settings

Create the network once if you do not already have a suitable network. If PostgreSQL is another container, attach it to this network and use its container name or network alias as DB_HOST. For a managed database, use its private DNS name. Confirm the database is reachable and the application user has migration privileges.

```bash
docker network create api-private
docker volume create api-uploads
```

Create a private directory outside the checkout. Generate or securely transfer the [environment-specific signing keys](deployment.md#3-mount-signing-keys-and-persistent-data). Use the following layout.

```text
/srv/example-api/
├── production.env
└── keys/
    ├── private.pem
    └── public.pem
```

Copy the [production variable example](deployment.md#4-set-runtime-variables) into `production.env`, replace all example values, and restrict the file to the deploying account. Use literal KEY=value entries without shell quotes or variable expansion. The Docker CLI reads the file on the host. The Java process reads the two key files at their container paths. Grant UID 10001 read access to both files. Keep private keys out of the image.

Set reusable Docker arguments in Bash. Recreate this array after opening a new shell.

```bash
config=/srv/example-api
runtime=(
  --network api-private
  --env-file "$config/production.env"
  --mount "type=bind,src=$config/keys/private.pem,dst=/run/secrets/api/private.pem,readonly"
  --mount "type=bind,src=$config/keys/public.pem,dst=/run/secrets/api/public.pem,readonly"
)
```

## Seed the database

Run the initial seed before opening traffic. This command starts the image's Java entry point, migrates PostgreSQL, installs roles and exits. It does not start a second HTTP server.

```bash
docker run --rm --no-healthcheck "${runtime[@]}" \
  -e LOG_FILE_ENABLED=false -e JOB_WORKER_ENABLED=false -e CLEANUP_CRON=- \
  "$image" --app.command=seed --spring.main.web-application-type=none
```

To create a verified administrator, optionally repeat the seed with temporary environment variables. Use an unused email address and the [administrator password rules](development.md#create-an-administrator).

```bash
(
  read -r -p 'Administrator email: ' ADMIN_EMAIL
  read -r -s -p 'Administrator password: ' ADMIN_PASSWORD
  printf '\n'
  export ADMIN_EMAIL ADMIN_PASSWORD
  docker run --rm --no-healthcheck "${runtime[@]}" \
    -e LOG_FILE_ENABLED=false -e JOB_WORKER_ENABLED=false -e CLEANUP_CRON=- \
    -e ADMIN_EMAIL -e ADMIN_PASSWORD \
    "$image" --app.command=seed --spring.main.web-application-type=none
)
```

## Start the API

Set REGISTRATION_ENABLED in the runtime file according to your registration policy. The example uses structured console logging and a named volume for local uploads. To store daily files too, add a separate writable volume at `/app/logs` and set LOG_FILE_ENABLED=true.

```bash
docker run -d --name example-api --restart unless-stopped \
  "${runtime[@]}" -p 127.0.0.1:8080:8080 \
  --mount type=volume,src=api-uploads,dst=/app/uploads \
  --log-driver local "$image"
docker logs --tail 100 example-api
docker inspect --format '{{.State.Health.Status}}' example-api
curl -fsS http://127.0.0.1:8080/actuator/health/readiness
```

Allow startup to finish. Expect a healthy container and an UP response. Point the host reverse proxy to `http://127.0.0.1:8080`, configure HTTPS and repeat the [external checks](deployment.md#6-verify-the-deployment). For a containerized proxy, attach it to the same private network and route to `http://example-api:8080` instead of the proxy container's loopback address.

## Optional worker

For a separate durable notification worker set JOBS_ENABLED=true and JOB_WORKER_ENABLED=false in the API environment file before launching the API. Run the worker with the same image and runtime array. It needs no public port. Its HTTP server and image HTTP probe are both disabled.

```bash
docker run -d --name example-worker --restart unless-stopped --no-healthcheck \
  "${runtime[@]}" --log-driver local \
  -e JOBS_ENABLED=true -e JOB_WORKER_ENABLED=true -e LOG_FILE_ENABLED=false \
  "$image" --spring.main.web-application-type=none
docker logs --tail 100 example-worker
```

## Update or roll back

1. Back up the [database](database.md), runtime settings, keys and persistent files. Keep the previous image tag available. Build or pull the new tag before stopping the current service.
2. For a single-host replacement, schedule a maintenance window. Stop the worker if present and the API with `docker stop --time 45 example-api` and the equivalent worker command.
3. Keep the stopped container for rollback with `docker rename example-api example-api-previous`. Use an available name. Do the same for an existing worker.
4. Set `image` to the new tag and repeat the start commands. Verify readiness, logs and authenticated access. Recreating the containers also applies changes to the runtime environment file.
5. If rollback is needed and the schema remains compatible, stop and rename the failed container, restore the previous container's name and start it. Do not run old and new workers concurrently during a rollback. If the schema changed incompatibly, follow the [database recovery guide](database.md) before resuming writes.
