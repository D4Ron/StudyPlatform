FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build

# Copy the POMs first so dependency resolution is cached independently of source
# changes: editing a Java file then costs a recompile, not a full re-download.
COPY pom.xml .
COPY core-platform/pom.xml core-platform/
COPY ai-generation/pom.xml ai-generation/
COPY jobs/pom.xml jobs/
COPY notifications/pom.xml notifications/
COPY gamification/pom.xml gamification/
COPY content/pom.xml content/
COPY assessment/pom.xml assessment/
COPY groups/pom.xml groups/
COPY study/pom.xml study/
COPY tournaments/pom.xml tournaments/
COPY app/pom.xml app/
# Best effort: the modules depend on each other, and go-offline cannot resolve a
# sibling that has not been built yet. The real build below fetches whatever is left.
RUN mvn -B -q dependency:go-offline -DexcludeGroupIds=com.studyplatform || true

# Every module the parent POM lists must be here, or the reactor build fails. This
# listed two of eleven for a while, so no deploy of the modular code could build.
COPY core-platform/src core-platform/src
COPY ai-generation/src ai-generation/src
COPY jobs/src jobs/src
COPY notifications/src notifications/src
COPY gamification/src gamification/src
COPY content/src content/src
COPY assessment/src assessment/src
COPY groups/src groups/src
COPY study/src study/src
COPY tournaments/src tournaments/src
COPY app/src app/src
RUN mvn -B clean package -DskipTests

FROM eclipse-temurin:17-jre-alpine
WORKDIR /app

# Only the `app` module produces an executable jar; core-platform is a plain library
# packaged inside it. `finalName` in app/pom.xml keeps this path stable.
COPY --from=build /build/app/target/study-platform.jar app.jar

EXPOSE 8080
# Heap as a share of the container's memory, overridable per host with JAVA_OPTS.
# A fixed -Xmx512m left no room for anything else on a 512 MB instance.
ENV JAVA_OPTS="-XX:MaxRAMPercentage=70 -XX:+UseSerialGC"
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
