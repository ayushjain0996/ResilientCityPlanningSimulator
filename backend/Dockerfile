# Backend image: builds the runnable jar with Maven, then runs it on a plain Java runtime.
# Build context: the backend/ folder. Tests are not run here: they need Docker themselves (Testcontainers),
# and CI already runs them.

FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /workspace
COPY . .
RUN --mount=type=cache,target=/root/.m2 mvn -B -q package -DskipTests

FROM eclipse-temurin:25-jre
WORKDIR /app
RUN useradd --system --no-create-home backend
COPY --from=build /workspace/application/target/application-0.0.1-SNAPSHOT.jar app.jar
USER backend
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
