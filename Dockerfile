FROM eclipse-temurin:25-jdk-jammy AS build
WORKDIR /build
COPY .mvn .mvn
COPY --chmod=755 mvnw .
COPY pom.xml .
COPY docs/skeleton.postman_collection.json docs/
COPY src src
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -Dmaven.test.skip=true package

FROM eclipse-temurin:25-jre-jammy
RUN apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/*
WORKDIR /app
RUN mkdir -m 750 uploads logs && chown 10001:10001 uploads logs
COPY --from=build /build/target/*.jar app.jar
ENV SPRING_PROFILES_ACTIVE=prod SERVER_PORT=8080
USER 10001:10001
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 CMD curl -fsS "http://localhost:${SERVER_PORT}/actuator/health/readiness" || exit 1
ENTRYPOINT ["java","-jar","app.jar"]
