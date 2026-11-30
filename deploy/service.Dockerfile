# Builds one Spring Boot service. Usage: docker build -f deploy/service.Dockerfile --build-arg MODULE=claims-core .
FROM eclipse-temurin:25-jdk-noble AS build
ARG MODULE
WORKDIR /src
COPY mvnw pom.xml ./
COPY .mvn .mvn
COPY claims-core/pom.xml claims-core/pom.xml
COPY insights/pom.xml insights/pom.xml
# Download dependencies once, so code changes rebuild quickly.
RUN chmod +x mvnw && ./mvnw -B -q -pl ${MODULE} -am dependency:go-offline
COPY claims-core/src claims-core/src
COPY insights/src insights/src
RUN ./mvnw -B -q -o -DskipTests -pl ${MODULE} -am package && cp ${MODULE}/target/${MODULE}-*.jar /app.jar

FROM eclipse-temurin:25-jre-noble
# Never run as root.
RUN useradd --system --uid 10001 app
USER app
COPY --from=build /app.jar /app.jar
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app.jar"]
