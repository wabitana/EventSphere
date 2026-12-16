# syntax=docker/dockerfile:1

FROM maven:3.10.0-eclipse-temurin-27 AS build
WORKDIR /workspace

COPY pom.xml ./
RUN mvn -B dependency:go-offline

COPY src src
RUN mvn -B package -DskipTests

FROM eclipse-temurin:21-jre-alpine AS runtime
WORKDIR /app

RUN addgroup -S eventsphere && adduser -S eventsphere -G eventsphere
COPY --from=build /workspace/target/*.jar app.jar
RUN chown eventsphere:eventsphere app.jar

USER eventsphere
EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=5s --start-period=45s --retries=3 \
  CMD wget -qO- http://127.0.0.1:8080/actuator/health || exit 1

ENTRYPOINT ["java", "-XX:+UseContainerSupport", "-XX:MaxRAMPercentage=75.0", "-jar", "/app/app.jar"]
