FROM eclipse-temurin:17-jdk-alpine AS build
WORKDIR /workspace
COPY gradlew settings.gradle.kts build.gradle.kts gradle.properties ./
COPY gradle ./gradle
COPY backend ./backend
RUN sed -i 's/\r$//' gradlew && chmod +x gradlew && ./gradlew :backend:installDist --no-daemon --max-workers=2

FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
RUN addgroup -S madaimmo && adduser -S madaimmo -G madaimmo \
    && mkdir -p /app/storage \
    && chown -R madaimmo:madaimmo /app
COPY --from=build --chown=madaimmo:madaimmo /workspace/backend/build/install/backend /app
USER madaimmo
ENV UPLOAD_DIR=/app/storage
EXPOSE 8080
ENTRYPOINT ["/app/bin/backend"]
