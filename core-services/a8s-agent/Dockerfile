FROM eclipse-temurin:21-jre-alpine
RUN apk add --no-cache helm
WORKDIR /app
COPY build/libs/a8s-agent-0.0.1-SNAPSHOT.jar app.jar
ENTRYPOINT ["java", "-XX:+UseContainerSupport", "-XX:MaxRAMPercentage=75.0", "-Dio.grpc.netty.shaded.io.netty.handler.ssl.noOpenSsl=true", "-jar", "app.jar"]
