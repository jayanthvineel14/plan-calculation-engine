# syntax=docker/dockerfile:1

# ---- Build stage: compile and package the Spring Boot jar --------------------------------------
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /workspace

# Resolve dependencies in their own layer so source-only changes reuse the cache.
COPY pom.xml ./
RUN mvn -B -q dependency:go-offline

COPY src ./src
# Tests run in CI (mvn -B verify); the image build only packages the application.
RUN mvn -B -q -DskipTests package \
    && cp target/plan-calculation-engine-*.jar /workspace/app.jar

# ---- Runtime stage: JRE only, non-root -----------------------------------------------------------
FROM eclipse-temurin:17-jre

RUN groupadd --system --gid 10001 app \
    && useradd --system --uid 10001 --gid app --no-create-home --home-dir /nonexistent \
       --shell /usr/sbin/nologin app

WORKDIR /app
COPY --from=build /workspace/app.jar /app/app.jar
COPY --chmod=0755 docker/healthcheck.sh /app/healthcheck.sh

ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"

USER 10001:10001
EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 CMD ["/app/healthcheck.sh"]

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
