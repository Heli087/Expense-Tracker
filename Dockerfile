
# Stage 1: Build the Java application
FROM maven:3.9-eclipse-temurin-17 AS build

WORKDIR /app

COPY pom.xml .
COPY src ./src

RUN mvn clean package -DskipTests

# Stage 2: Run the application using Tomcat
FROM tomcat:10.1-jdk17-temurin

RUN rm -rf /usr/local/tomcat/webapps/*

COPY --from=build /app/target/ExpenseTracker.war /usr/local/tomcat/webapps/ROOT.war

ENV JAVA_OPTS="-XX:MaxRAMPercentage=60"
EXPOSE 8080
