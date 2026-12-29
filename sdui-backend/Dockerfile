# syntax=docker/dockerfile:1
# Backend image, three stages. Unverified until the docker workflow is green.

# Stage 1: build the jar. The Maven repository is a build cache, so dependencies are not downloaded again on every build.
FROM eclipse-temurin:21-jdk AS build
WORKDIR /src
COPY .mvn .mvn
COPY mvnw pom.xml ./
COPY src ./src
RUN --mount=type=cache,target=/root/.m2 chmod +x mvnw && ./mvnw -q -B -DskipTests package

# Stage 2: runtime. JRE only, no build tools, non-root user, curl only for the health check.
FROM eclipse-temurin:21-jre AS runtime
RUN apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/* \
 && useradd --system --uid 1001 --home-dir /app sdui
WORKDIR /app
COPY --from=build /src/target/sdui-backend-*.jar app.jar
RUN mkdir -p /data/uploads && chown -R sdui /data /app
USER sdui
ENV SDUI_UPLOADS_DIR=/data/uploads JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"
EXPOSE 8080
HEALTHCHECK --interval=15s --timeout=3s --start-period=90s --retries=5 \
  CMD curl -fsS http://127.0.0.1:8080/actuator/health || exit 1
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
