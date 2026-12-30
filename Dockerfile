# ── Stage 1: Build Spring Boot Fat JAR (Java 21) ─────────────────────────────
FROM maven:3.9.9-eclipse-temurin-21 AS build

WORKDIR /app
COPY backend/pom.xml .
RUN mvn -B -q dependency:go-offline

COPY backend/src ./src
RUN mvn -B clean package -DskipTests

# ── Stage 2: Minimal Non-Root Production Runtime (Backend + Frontend UI) ─────
FROM eclipse-temurin:21-jre-alpine

WORKDIR /app
RUN addgroup -S library && adduser -S library -G library \
    && apk add --no-cache curl \
    && mkdir -p /app/logs && chown -R library:library /app

COPY --from=build /app/target/library-management-system-*.jar /app/app.jar
COPY frontend ./frontend

USER library:library

EXPOSE 10000

ENV SPRING_PROFILES_ACTIVE=prod
ENV JAVA_OPTS="-XX:+UseContainerSupport -XX:MaxRAMPercentage=60.0 -XX:MaxMetaspaceSize=128m"

HEALTHCHECK --interval=30s --timeout=5s --start-period=40s --retries=3 \
  CMD curl -fsS "http://localhost:${PORT:-10000}/actuator/health" || exit 1

CMD ["sh", "-c", "java $JAVA_OPTS -Dserver.port=${PORT:-10000} -jar /app/app.jar"]
