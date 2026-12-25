# syntax=docker/dockerfile:1
#
# Backend accounting — Spring Boot 3.4.5 / Java 21 (pom.xml <java.version>21</java.version>).
#
# Multi-stage: stage `build` có Maven + JDK để đóng jar, stage runtime chỉ có JRE nên image
# nhẹ và không mang theo compiler/source. Build bằng `docker compose build be` ở root repo.
#
# Quality gate (spotless/checkstyle/spotbugs/pmd/jacoco) KHÔNG chạy ở đây: image build chỉ có
# nhiệm vụ ra artifact. Gate chạy ở CI + máy dev qua `./mvnw verify` (README BE) — nếu để trong
# image build thì mỗi lần deploy phải chờ lint lại, và fail lint sẽ chặn deploy vì lý do không
# liên quan tới runtime.

# ---------- Stage 1: build jar ----------
FROM maven:3.9.16-eclipse-temurin-21 AS build
WORKDIR /build

# Copy pom trước để layer tải dependency được cache lại khi chỉ có src thay đổi.
# maven-settings.xml: tải thư viện qua mirror, tránh Maven Central chặn 429 trên hosting dùng chung IP.
COPY pom.xml maven-settings.xml ./
# Cache mount /root/.m2: dependency giữ giữa các lần build (BuildKit), không phình vào image.
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -q -s maven-settings.xml dependency:go-offline -DskipTests

COPY src ./src
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -q -s maven-settings.xml package \
        -DskipTests \
        -Dspotless.check.skip=true \
        -Dcheckstyle.skip=true \
        -Dspotbugs.skip=true \
        -Dpmd.skip=true \
        -Dcpd.skip=true \
        -Djacoco.skip=true \
 && cp target/*.jar /build/app.jar

# ---------- Stage 2: runtime ----------
# Temurin JRE trên Debian (jammy) thay vì Alpine: POI (xlsx) chạy trên
# glibc là đường đã được test kỹ, tiết kiệm vài chục MB không đáng để đổi lấy rủi ro musl.
FROM eclipse-temurin:21-jre-jammy AS runtime

# curl cho HEALTHCHECK bên dưới (image jammy-jre không có sẵn).
RUN apt-get update \
 && apt-get install -y --no-install-recommends curl \
 && rm -rf /var/lib/apt/lists/*

# Chạy bằng user thường, không phải root (§0.3 hardening).
RUN useradd --system --create-home --uid 10001 app
WORKDIR /app

COPY --from=build /build/app.jar ./app.jar

# logback-spring.xml ghi RollingFileAppender vào logs/accounting.log ở profile default/local →
# thư mục phải tồn tại và thuộc user app, nếu không app crash khi khởi tạo appender.
RUN mkdir -p /app/logs && chown -R app:app /app
USER app

EXPOSE 8080

# MaxRAMPercentage: JVM tự lấy 75% RAM của container (mem_limit ở compose) thay vì đoán theo
# RAM host — không set thì JVM heap có thể vượt limit và bị OOMKill.
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+UseG1GC -Duser.timezone=UTC"

# Actuator /actuator/health là endpoint mặc định Spring Boot expose (application.yml chưa mở
# thêm endpoint nào khác). start-period 90s: Flyway validate 116 migration trên DB đã có data
# mất một lúc, healthcheck không được coi đó là fail.
HEALTHCHECK --interval=15s --timeout=5s --start-period=90s --retries=10 \
    CMD curl -fsS http://localhost:8080/actuator/health || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
