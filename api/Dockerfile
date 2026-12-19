# Build
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN ./mvnw -q dependency:go-offline
COPY src src
RUN ./mvnw -q -DskipTests package && cp target/api-*.jar /app.jar

# Runtime
FROM eclipse-temurin:21-jre
RUN useradd --system --uid 10001 bikinho && mkdir -p /dados/arquivos && chown -R bikinho /dados
USER bikinho
COPY --from=build /app.jar /app/app.jar
EXPOSE 8081
HEALTHCHECK --interval=15s --timeout=3s --start-period=40s CMD wget -qO- http://localhost:8081/actuator/health || exit 1
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
