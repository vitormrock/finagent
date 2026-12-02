# Stage 1: Build com Java 21 e Maven Wrapper
FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace

COPY mvnw pom.xml ./
COPY .mvn .mvn
RUN chmod +x mvnw && ./mvnw dependency:go-offline -B

COPY src src
RUN ./mvnw package -DskipTests

# Stage 2: Runtime enxuto para deploy (ex: Render Free Tier)
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

RUN addgroup -S finagent && adduser -S finagent -G finagent
COPY --from=build /workspace/target/*.jar app.jar

USER finagent
EXPOSE 8080

ENTRYPOINT ["java", "-Xmx384m", "-jar", "app.jar"]
