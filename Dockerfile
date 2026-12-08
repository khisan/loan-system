# Build stage
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app

COPY gradlew settings.gradle build.gradle ./
COPY gradle ./gradle
RUN chmod +x ./gradlew
# Cache dependencies
RUN ./gradlew --no-daemon dependencies || true

COPY src ./src
RUN ./gradlew --no-daemon clean bootJar -x test

# Run stage
FROM eclipse-temurin:21-jre
WORKDIR /app

# Run as non-root user
RUN useradd -r -s /bin/false appuser
COPY --from=build /app/build/libs/*.jar /app/app.jar
RUN chown appuser:appuser /app/app.jar
USER appuser

ENV SPRING_PROFILES_ACTIVE=prod
EXPOSE 8080
ENTRYPOINT ["java","-jar","/app/app.jar"]
