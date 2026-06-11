# ===================================================================
# Backend Dockerfile — Multi-stage build
# ===================================================================
# Stage 1: Build the JAR with Maven
# Stage 2: Run the JAR with a minimal JRE
#
# Why multi-stage?
#   - Build stage includes Maven + full JDK (~500MB)
#   - Runtime stage uses only slim JRE (~200MB)
#   - Final image is much smaller and more secure
# ===================================================================

# --- Stage 1: Build ---
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
# Download dependencies first (cached if pom.xml unchanged)
RUN mvn dependency:go-offline -B
COPY src ./src
RUN mvn package -DskipTests -B

# --- Stage 2: Runtime ---
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar

# Run as non-root user (security best practice)
RUN addgroup -S appgroup && adduser -S appuser -G appgroup
USER appuser

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
