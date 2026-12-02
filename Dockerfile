# ============================================================
# CARTNOVA ORDER SERVICE - MULTI-STAGE DOCKER BUILD
# Java 17 + Maven
# ============================================================

# Stage 1: Build application
FROM maven:3.9-eclipse-temurin-17 AS build

WORKDIR /app

# Download dependencies first for better layer caching
COPY pom.xml .

RUN mvn -B dependency:go-offline

# Copy application source
COPY src ./src

# Compile, test and package
RUN mvn -B clean verify


# Stage 2: Runtime image
FROM eclipse-temurin:17-jre

WORKDIR /app

# Create non-root user with the same UID/GID as Kubernetes
RUN groupadd --system --gid 10001 spring \
    && useradd --system \
       --uid 10001 \
       --gid 10001 \
       --home-dir /app \
       spring

# Copy executable JAR with correct ownership
COPY --from=build --chown=10001:10001 \
    /app/target/order-service-1.0.0.jar app.jar

# Run as non-root user
USER 10001:10001

EXPOSE 8081

ENTRYPOINT ["java", "-jar", "app.jar"]
