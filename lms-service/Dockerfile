# syntax=docker/dockerfile:1

# Stage 1: build the jar. The tests run in CI, because they need a database.
FROM maven:3.9.11-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
COPY src src
RUN --mount=type=cache,target=/root/.m2 mvn -B -ntp package -DskipTests

# Stage 2: only a Java runtime and the jar, run by a user without root rights.
FROM eclipse-temurin:21-jre-noble
RUN useradd --system --no-create-home app
WORKDIR /app
COPY --from=build /build/target/*.jar app.jar
USER app
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=70", "-jar", "app.jar"]
