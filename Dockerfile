# Stage 1: build the website
FROM node:22-alpine AS website
WORKDIR /app
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci --no-fund --no-audit
COPY frontend ./
RUN npm run build

# Stage 2: build the jar, with the website inside it
FROM eclipse-temurin:17-jdk AS build
WORKDIR /app

# Dependencies are downloaded in their own layer, so code changes rebuild quickly.
COPY backend/gradlew backend/settings.gradle backend/build.gradle ./
COPY backend/gradle ./gradle
RUN ./gradlew dependencies --configuration runtimeClasspath --no-daemon -q

COPY backend/src ./src
COPY --from=website /app/dist ./src/main/resources/static
RUN ./gradlew bootJar --no-daemon -q

# Stage 3: run it with a smaller image and a non-root user
FROM eclipse-temurin:17-jre
WORKDIR /app
RUN useradd --system tomato
COPY --from=build /app/build/libs/app.jar app.jar
USER tomato
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
