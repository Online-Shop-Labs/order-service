
# ==========================================================
# CARTNOVA ORDER SERVICE - MULTI-STAGE DOCKER BUILD
# ==========================================================

# Stage 1: Build and test
FROM maven:3.9-eclipse-temurin-17 AS build

WORKDIR /app

COPY pom.xml .
RUN mvn -B dependency:go-offline

COPY src ./src
RUN mvn -B clean verify

# Stage 2: Runtime
FROM eclipse-temurin:17-jre

WORKDIR /app

RUN groupadd --system spring \
    && useradd --system --gid spring --home-dir /app spring

COPY --from=build /app/target/order-service-1.0.0.jar app.jar

RUN chown spring:spring /app/app.jar

USER spring:spring

EXPOSE 8081

ENTRYPOINT ["java", "-jar", "app.jar"]
