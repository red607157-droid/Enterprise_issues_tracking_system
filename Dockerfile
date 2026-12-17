FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q -DskipTests package

FROM eclipse-temurin:21-jre
RUN useradd --system --create-home appuser && mkdir -p /app-data/uploads && chown -R appuser:appuser /app-data
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
USER appuser
ENV STORAGE_PATH=/app-data/uploads
EXPOSE 8082
ENTRYPOINT ["java", "-jar", "app.jar"]