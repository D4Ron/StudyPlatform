FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build

# Copy the POMs first so dependency resolution is cached independently of source
# changes: editing a Java file then costs a recompile, not a full re-download.
COPY pom.xml .
COPY core-platform/pom.xml core-platform/
COPY app/pom.xml app/
RUN mvn -B -q dependency:go-offline

COPY core-platform/src core-platform/src
COPY app/src app/src
RUN mvn -B clean package -DskipTests

FROM eclipse-temurin:17-jre-alpine
WORKDIR /app

# Only the `app` module produces an executable jar; core-platform is a plain library
# packaged inside it. `finalName` in app/pom.xml keeps this path stable.
COPY --from=build /build/app/target/study-platform.jar app.jar

EXPOSE 8080
ENTRYPOINT ["java", "-Xms256m", "-Xmx512m", "-jar", "app.jar"]
