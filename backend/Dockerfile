# The backend image, in two stages.
# 1. "build": a full JDK with Maven compiles the code and packages the jar.
# 2. the final image: only a JRE and the jar. No source code, no Maven, no JDK: smaller and safer.

FROM eclipse-temurin:21-jdk AS build
WORKDIR /app

# First only what defines the dependencies: as long as pom.xml does not change,
# Docker reuses this layer from its cache and does not download the dependencies again.
COPY mvnw pom.xml ./
COPY .mvn .mvn
RUN chmod +x mvnw && ./mvnw -q dependency:go-offline

# Then the code, which changes often: only from here on the build runs again.
COPY src src
# The tests run outside Docker (mvnw test), where Testcontainers can start its database.
RUN ./mvnw -q package -DskipTests

FROM eclipse-temurin:21-jre
WORKDIR /app

# Not as root: if someone took control of the app, they would not be root in the container.
RUN useradd --system --uid 1001 spring
USER spring

COPY --from=build /app/target/*.jar app.jar

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
