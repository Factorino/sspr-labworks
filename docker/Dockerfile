# --- Lab 1.5 Docker image ----------------------------------------------------
#
# Builds, tests, and packages the Variant 10 matrix application into a single
# runnable image with cached Maven dependencies for offline CI test runs.
#
# Related files
#   - pom.xml defines dependencies, Java 21 target, and JAR main class.
#   - Jenkinsfile executes `mvn -B -o test` inside this image.

FROM maven:3.9.9-eclipse-temurin-21-alpine

WORKDIR /app

# --- Dependencies layer ------------------------------------------------------
# Pre-download Maven dependencies and plugins so offline test runs succeed.

COPY pom.xml .
RUN mvn -B dependency:go-offline

# --- Build and CLI wrapper ---------------------------------------------------

COPY src ./src
RUN mvn -B test package \
    && printf '#!/bin/sh\nexec java -jar /app/target/sspr-1.0.0.jar "$@"\n' > /usr/local/bin/matrix-app \
    && chmod +x /usr/local/bin/matrix-app

CMD ["matrix-app"]
