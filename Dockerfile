# Use an official Maven image with Java 25 to build the application
FROM maven:3.9-eclipse-temurin-25 AS build

# Set the working directory in the container
WORKDIR /app

# Copy the pom.xml file and download dependencies
COPY pom.xml .
RUN mvn -B dependency:go-offline

# Copy the source code into the container
COPY src ./src

# Build the Spring Boot application
RUN mvn -B clean package -DskipTests

# Use an official lightweight Java 25 runtime image
FROM eclipse-temurin:25-jre

# Set the working directory in the container
WORKDIR /app

# Copy the built JAR file from the build stage
COPY --from=build /app/target/moneymanager-0.0.1-SNAPSHOT.jar app.jar

# Expose the application port
EXPOSE 8080

# Run the Spring Boot application
ENTRYPOINT ["java", "-jar", "app.jar"]