# Builds one Spring Boot service. Usage: docker build -f deploy/service.Dockerfile --build-arg MODULE=claims-core .
# The Maven image already contains the build tool, so nothing has to download it during the build.
FROM maven:3.10.2-eclipse-temurin-25 AS build
ARG MODULE
WORKDIR /src
COPY pom.xml ./
COPY claims-core/pom.xml claims-core/pom.xml
COPY insights/pom.xml insights/pom.xml
# Download dependencies once, so code changes rebuild quickly. They are kept in /deps, which no image layer drops.
RUN mvn -B -q -Dmaven.repo.local=/deps -pl ${MODULE} -am dependency:go-offline
COPY claims-core/src claims-core/src
COPY insights/src insights/src
RUN mvn -B -q -o -Dmaven.repo.local=/deps -DskipTests -pl ${MODULE} -am package && cp ${MODULE}/target/${MODULE}-*.jar /app.jar

FROM eclipse-temurin:25-jre-noble
# Never run as root.
RUN useradd --system --uid 10001 app
USER app
COPY --from=build /app.jar /app.jar
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app.jar"]
