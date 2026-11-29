FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY build/libs/a8s-agent-0.0.1-SNAPSHOT.jar app.jar
ENTRYPOINT ["java", "-XX:+UseContainerSupport", "-XX:MaxRAMPercentage=75.0", "-jar", "app.jar"]
