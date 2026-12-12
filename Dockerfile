# syntax=docker/dockerfile:1

# One image runs the whole app: the Spring Boot API also serves the built Angular app,
# so there is one service to deploy and no cross-origin setup.

# 1. Build the Angular app.
FROM node:22-slim AS web
WORKDIR /web
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build

# 2. Build the API jar, with the web app inside it.
FROM eclipse-temurin:21-jdk AS api
WORKDIR /api
COPY backend/.mvn .mvn
COPY backend/mvnw backend/pom.xml ./
RUN ./mvnw -B -q dependency:go-offline
COPY backend/src src
COPY --from=web /web/dist/agileflow-frontend/browser src/main/resources/static
# The timestamp ends up in /actuator/info, which is how a deploy is recognised as new.
RUN ./mvnw -B -q package -DskipTests -Dproject.build.outputTimestamp="$(date -u +%Y-%m-%dT%H:%M:%SZ)"

# 3. Run it as a normal user, with the JVM sized for a small container.
FROM eclipse-temurin:21-jre
RUN useradd --system --uid 10001 --no-create-home app
WORKDIR /app
COPY --from=api /api/target/agileflow-backend-0.0.1-SNAPSHOT.jar app.jar
USER app
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=65 -XX:+UseSerialGC"
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
