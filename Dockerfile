FROM eclipse-temurin:21-jdk-alpine AS build

WORKDIR /workspace
COPY gradle ./gradle
COPY gradlew settings.gradle.kts build.gradle.kts gradle.properties ./
COPY src ./src

RUN chmod +x ./gradlew && ./gradlew --no-daemon clean installDist

FROM eclipse-temurin:21-jre-alpine

WORKDIR /app
COPY --from=build /workspace/build/install/ktor-matrix/ /app/

ENV MIN_PORT=18080
ENV JAVA_TOOL_OPTIONS="-Djava.net.preferIPv4Stack=true -Djava.net.preferIPv6Addresses=false"

EXPOSE 18080

CMD ["sh", "-c", "JAVA_OPTS=\"-Dktor.deployment.port=${MIN_PORT:-18080} ${JAVA_OPTS:-}\" exec /app/bin/ktor-matrix"]
