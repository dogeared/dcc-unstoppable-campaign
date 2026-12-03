# ---- build stage -------------------------------------------------------------
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build

COPY pom.xml .

# Maven Central answers 429 Too Many Requests often enough from shared CI runner
# IPs to break a release, so resolve dependencies with backoff and keep the local
# repository in a cache mount. The wagon retry handler covers transient 5xx and
# connection resets; the loop covers 429, which wagon does not retry.
RUN --mount=type=cache,target=/root/.m2 \
    for attempt in 1 2 3 4 5; do \
        if mvn -B -q -DskipTests \
            -Dmaven.wagon.http.retryHandler.count=5 \
            dependency:go-offline; then \
            break; \
        fi; \
        if [ "$attempt" = "5" ]; then exit 1; fi; \
        echo "Maven dependency resolution failed (attempt $attempt/5); retrying in $((attempt * 10))s"; \
        sleep $((attempt * 10)); \
    done

COPY src ./src

RUN --mount=type=cache,target=/root/.m2 \
    for attempt in 1 2 3 4 5; do \
        if mvn -B -Pproduction -DskipTests \
            -Dmaven.wagon.http.retryHandler.count=5 package; then \
            break; \
        fi; \
        if [ "$attempt" = "5" ]; then exit 1; fi; \
        echo "Maven build failed (attempt $attempt/5); retrying in $((attempt * 10))s"; \
        sleep $((attempt * 10)); \
    done

# ---- runtime stage -----------------------------------------------------------
FROM eclipse-temurin:21-jre

RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/* \
    && useradd --system --create-home --uid 1001 app

WORKDIR /app
COPY --from=build --chown=app:app /build/target/unstoppable-*.jar /app/app.jar

USER app
EXPOSE 8080

ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar /app/app.jar"]
