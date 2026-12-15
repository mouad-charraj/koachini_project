# syntax=docker/dockerfile:1.7
# One Dockerfile for every KOCHINI service:
#   docker build --build-arg SERVICE=nutrition-service -t kochini-nutrition-service .
# Stage 1 builds the chosen module with the Maven wrapper (tests run in CI, not here).
# Stage 2 runs it on a JRE as an unprivileged user, port 8080, with Spring Boot's layered jar
# so dependency layers are reused between releases.

ARG JDK_IMAGE=eclipse-temurin:21.0.13.1_2-jdk-alpine-3.22
ARG JRE_IMAGE=eclipse-temurin:21.0.13.1_2-jre-alpine-3.22

# ---------- build ----------
FROM ${JDK_IMAGE} AS build
ARG SERVICE
WORKDIR /src
COPY . .
RUN if [ -z "${SERVICE}" ] || [ ! -f "${SERVICE}/pom.xml" ]; then echo "Set --build-arg SERVICE=<module>" >&2; exit 1; fi
RUN --mount=type=cache,target=/root/.m2 \
    ./mvnw -B -q -pl "${SERVICE}" -am -DskipTests -Djacoco.skip=true package \
 && java -Djarmode=tools -jar "${SERVICE}/target/app.jar" extract --layers --launcher --destination /extracted

# ---------- runtime ----------
FROM ${JRE_IMAGE} AS runtime
ARG SERVICE
ARG APP_VERSION=dev
ARG VCS_REF=unknown
LABEL org.opencontainers.image.title="kochini-${SERVICE}" \
      org.opencontainers.image.description="KOCHINI ${SERVICE}" \
      org.opencontainers.image.version="${APP_VERSION}" \
      org.opencontainers.image.revision="${VCS_REF}"

RUN addgroup -S -g 10001 app && adduser -S -D -H -u 10001 -G app app
WORKDIR /app
COPY --from=build /extracted/dependencies/ ./
COPY --from=build /extracted/spring-boot-loader/ ./
COPY --from=build /extracted/snapshot-dependencies/ ./
COPY --from=build /extracted/application/ ./

# Container-aware memory, crash fast on OOM so the orchestrator restarts the container.
ENV PORT=8080 \
    APP_VERSION=${APP_VERSION} \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError -Djava.io.tmpdir=/tmp"

USER 10001
EXPOSE 8080
HEALTHCHECK --interval=15s --timeout=3s --start-period=60s --retries=5 \
  CMD wget -q -O /dev/null "http://127.0.0.1:${PORT}/actuator/health/readiness" || exit 1
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
