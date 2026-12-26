# syntax=docker/dockerfile:1
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY pom.xml .
COPY src ./src
# Tests run in CI; they need their own containers, which are not available during an image build.
RUN --mount=type=cache,target=/root/.m2 mvn -B -q -DskipTests package

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /src/target/*.jar app.jar
COPY --chmod=755 docker-entrypoint.sh /app/
USER 10001
EXPOSE 8080
ENTRYPOINT ["/app/docker-entrypoint.sh"]
