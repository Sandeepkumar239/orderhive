# syntax=docker/dockerfile:1.6
FROM eclipse-temurin:17-jre-alpine AS runtime

ENV JAVA_TOOL_OPTIONS="-Xmx160m -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -XX:MaxRAMPercentage=75"

RUN addgroup -S app && adduser -S app -G app
USER app
WORKDIR /app

COPY --chown=app:app target/notification-service.jar app.jar

EXPOSE 8085
HEALTHCHECK --interval=15s --timeout=3s --start-period=30s --retries=4 \
  CMD wget -qO- http://localhost:8085/actuator/health/liveness | grep -q UP || exit 1

ENTRYPOINT ["java","-jar","app.jar"]
