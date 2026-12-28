FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace
COPY .mvn .mvn
COPY mvnw pom.xml ./
COPY erp-simulator/pom.xml erp-simulator/
RUN ./mvnw -B -ntp -pl erp-simulator dependency:go-offline
COPY erp-simulator/src erp-simulator/src
RUN ./mvnw -B -ntp -pl erp-simulator package -DskipTests

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S app && adduser -S app -G app
COPY --from=build /workspace/erp-simulator/target/erp-simulator.jar app.jar
USER app
EXPOSE 8081
HEALTHCHECK --interval=5s --timeout=3s --start-period=30s --retries=5 \
  CMD wget -q -O /dev/null http://localhost:8081/actuator/health || exit 1
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
