.PHONY: infra-up infra-down dev build test verify
infra-up:
	docker compose up -d --wait
infra-down:
	docker compose down
dev:
	./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
build:
	./mvnw -DskipTests package
test:
	./mvnw test
verify:
	./mvnw verify
.PHONY: format format-check
format:
	./mvnw spotless:apply
format-check:
	./mvnw spotless:check

.PHONY: setup resource migrate seed worker
setup:
	./scripts/setup.sh $(ARGS)
resource:
	./scripts/generate-resource.sh "$(NAME)"
migrate seed:
	LOG_FILE_ENABLED=false ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev -Dspring-boot.run.arguments="--app.command=$@ --spring.main.web-application-type=none"
worker:
	LOG_PATH="$${WORKER_LOG_PATH:-./logs/worker}" JOBS_ENABLED=true JOB_WORKER_ENABLED=true ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev -Dspring-boot.run.arguments="--spring.main.web-application-type=none"
