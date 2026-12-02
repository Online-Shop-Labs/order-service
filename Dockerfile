
# ==========================================================
# CARTNOVA ORDER SERVICE - MULTI-STAGE DOCKER BUILD
# ==========================================================

# Stage 1: Build and test
FROM maven:3.9-eclipse-temurin-17 AS build

WORKDIR /app

# Copy Maven configuration first for dependency caching
COPY pom.xml .

# Download dependencies
RUN mvn -B dependency:go-offline

# Copy application source and tests
COPY src ./src

# Run tests and package application
RUN mvn -B clean verify

# Stage 2: Runtime
FROM eclipse-temurin:17-jre

WORKDIR /app

# Create a non-root application user
RUN groupadd --system spring \
    && useradd --system --gid spring --home-dir /app spring

# Copy packaged JAR from build stage
COPY --from=build /app/target/order-service-1.0.0.jar app.jar

# Set permissions
RUN chown spring:spring /app/app.jar

USER spring:spring

EXPOSE 8081

# Container health check
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
    CMD ["java", "-cp", "app.jar", "org.springframework.boot.loader.launch.PropertiesLauncher"] || exit 1

ENTRYPOINT ["java", "-jar", "app.jar"]
