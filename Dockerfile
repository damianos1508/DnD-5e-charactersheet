# The whole app in one image: Spring Boot serves the API and the built frontend (ADR 17).
# Build: docker build -t charsheet .

FROM node:24-alpine AS frontend
WORKDIR /frontend
COPY frontend/package.json frontend/package-lock.json ./
RUN --mount=type=cache,target=/root/.npm npm ci
COPY frontend/ ./
RUN npm run build

FROM maven:3.9-eclipse-temurin-21 AS backend
WORKDIR /backend
COPY backend/ ./
COPY --from=frontend /frontend/build app/src/main/resources/static
# The CI has run the tests already; they need Docker, which a build has not.
RUN --mount=type=cache,target=/root/.m2 mvn --batch-mode --no-transfer-progress package -DskipTests

FROM eclipse-temurin:21-jre-alpine
# Fixes Alpine has published since the base image was built.
RUN apk upgrade --no-cache
WORKDIR /app
COPY --from=backend /backend/app/target/charsheet-app-*.jar app.jar
USER nobody
# Which addresses of the computer reach the container is up to the ports in the Compose files.
ENV SERVER_ADDRESS=0.0.0.0
EXPOSE 8081
ENTRYPOINT ["java", "-jar", "app.jar"]
