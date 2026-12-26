# Stage 1: Build the Spring Boot application
FROM eclipse-temurin:21-jdk AS builder

WORKDIR /app

# Copy Maven Wrapper and project configuration
COPY .mvn .mvn
COPY mvnw pom.xml ./

# Fix Windows line endings and grant execution permission
RUN sed -i 's/\r$//' mvnw && chmod +x mvnw

# Download project dependencies
RUN ./mvnw -B dependency:go-offline

# Copy application source code
COPY src ./src

# Build executable Spring Boot JAR
RUN ./mvnw -B clean package -DskipTests


# Stage 2: Production runtime
FROM eclipse-temurin:21-jre

WORKDIR /app

# Create a non-root application user
RUN groupadd --system spring && \
    useradd --system --gid spring spring

# Copy executable JAR from build stage
COPY --from=builder --chown=spring:spring \
    /app/target/backend-0.0.1-SNAPSHOT.jar \
    /app/app.jar

USER spring:spring

EXPOSE 8080

# Container-aware JVM configuration
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=70.0 -XX:+ExitOnOutOfMemoryError"

ENTRYPOINT ["java", "-jar", "/app/app.jar"]