
# Stage 1: Build application
FROM maven:3.9-eclipse-temurin-25 AS build

WORKDIR /app

# Copy Maven configuration
COPY pom.xml .

# Download dependencies
RUN mvn -q -B dependency:go-offline

# Copy source code
COPY src ./src

# Build application
RUN mvn -q -B clean package -DskipTests

# Stage 2: Run application
FROM eclipse-temurin:25-jre

WORKDIR /app

COPY --from=build /app/target/*.jar app.jar

ENV JAVA_TOOL_OPTIONS="-Xmx350m"

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "app.jar"]
