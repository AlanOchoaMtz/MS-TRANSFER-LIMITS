# syntax=docker/dockerfile:1
# Build stage: compiles with the Maven Wrapper (also runs the Google format check).
FROM eclipse-temurin:25-jdk AS build
WORKDIR /workspace
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
COPY src/ src/
RUN --mount=type=cache,target=/root/.m2 sh mvnw -B -q -DskipTests package

# Runtime stage: JRE only, non-root.
FROM eclipse-temurin:25-jre
WORKDIR /app
COPY --from=build /workspace/target/ms-transfer-limits-*.jar app.jar
USER 10001
EXPOSE 8080
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"
# The image has no curl/wget: query /actuator/health through bash's /dev/tcp.
HEALTHCHECK --interval=10s --timeout=3s --start-period=40s --retries=3 \
  CMD bash -c 'exec 3<>/dev/tcp/localhost/8080 \
    && printf "GET /actuator/health HTTP/1.0\r\n\r\n" >&3 && grep -q "\"UP\"" <&3'
ENTRYPOINT ["java", "-jar", "app.jar"]
