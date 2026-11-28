# Multi-stage Dockerfile for LEARNKNOW Microservices
FROM maven:3.9.9-eclipse-temurin-21-alpine AS builder
WORKDIR /workspace

ARG SERVICE_NAME
COPY pom.xml .
COPY common-lib/pom.xml common-lib/pom.xml
COPY eureka-server/pom.xml eureka-server/pom.xml
COPY api-gateway/pom.xml api-gateway/pom.xml
COPY auth-service/pom.xml auth-service/pom.xml
COPY course-service/pom.xml course-service/pom.xml
COPY access-service/pom.xml access-service/pom.xml
COPY assignment-service/pom.xml assignment-service/pom.xml
COPY usage-service/pom.xml usage-service/pom.xml
COPY ai-service/pom.xml ai-service/pom.xml
COPY certificate-service/pom.xml certificate-service/pom.xml

COPY common-lib/src common-lib/src
COPY ${SERVICE_NAME}/src ${SERVICE_NAME}/src

RUN mvn -pl ${SERVICE_NAME} -am clean package -DskipTests -B

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN apk add --no-cache curl
ARG SERVICE_NAME
COPY --from=builder /workspace/${SERVICE_NAME}/target/*.jar app.jar

EXPOSE 8080
ENTRYPOINT ["java", "-XX:+UseContainerSupport", "-XX:MaxRAMPercentage=75.0", "-jar", "/app/app.jar"]
