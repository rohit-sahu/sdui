# O1: backend image. Unverified until the docker workflow is green.
FROM eclipse-temurin:21-jdk AS build
WORKDIR /src
COPY .mvn .mvn
COPY mvnw pom.xml ./
# go-offline is only a layer-cache optimisation, so a failure here must not stop the build.
RUN chmod +x mvnw && (./mvnw -q -B dependency:go-offline || true)
COPY src ./src
RUN ./mvnw -q -B -DskipTests package

FROM eclipse-temurin:21-jre
RUN useradd --system --uid 1001 --home-dir /app sdui
WORKDIR /app
COPY --from=build /src/target/sdui-backend-0.1.0.jar app.jar
RUN mkdir -p /data/uploads && chown -R sdui /data /app
USER sdui
ENV SDUI_UPLOADS_DIR=/data/uploads JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
