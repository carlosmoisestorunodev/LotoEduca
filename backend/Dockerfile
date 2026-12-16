# Stage 1: Build Spring Boot fat JAR (run from monorepo root: docker build -f backend/Dockerfile .)
FROM eclipse-temurin:21-jdk-alpine AS builder

WORKDIR /workspace/backend

COPY backend/gradlew ./
COPY backend/gradle/ ./gradle/
COPY backend/build.gradle* backend/settings.gradle* ./
COPY backend/src/ ./src/

RUN sed -i 's/\r$//' gradlew && \
    chmod +x gradlew && \
    ./gradlew bootJar --no-daemon -x test && \
    rm -f build/libs/*-plain.jar

# Stage 2: Lightweight non-root runtime optimized for Cloud Run (512 MiB, fast cold start)
FROM eclipse-temurin:21-jre-alpine

RUN addgroup -S appgroup && adduser -S appuser -G appgroup

WORKDIR /app

COPY --from=builder /workspace/backend/build/libs/*.jar /app/app.jar
COPY datasets/ /app/datasets/

RUN chown -R appuser:appgroup /app

USER appuser

ENV PORT=8080
ENV LOTOEDUCA_DATASETS_PATH=/app/datasets

EXPOSE 8080

ENTRYPOINT ["sh", "-c", "java -XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0 -XX:TieredStopAtLevel=1 -Dserver.port=${PORT} -jar /app/app.jar"]
