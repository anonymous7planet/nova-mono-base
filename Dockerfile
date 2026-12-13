# syntax=docker/dockerfile:1
# ─────────────────────────────────────────────────────────────
# 빌드:  docker build -t nova-mono-base .
# 실행:  docker compose --profile app up -d   (compose.yml 참고)
# ─────────────────────────────────────────────────────────────

# 1단계: 빌드 (JDK)
FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace

# 의존성 먼저 받기 → 소스만 바뀌면 이 단계는 캐시 재사용
COPY gradlew settings.gradle.kts build.gradle.kts ./
COPY gradle gradle
# Maven Central 이 가끔 429(요청 과다)를 돌려줘서 3번까지 다시 시도
RUN chmod +x gradlew \
 && for i in 1 2 3; do ./gradlew dependencies --no-daemon -q > /dev/null && exit 0; echo "retry $i"; sleep $((i * 15)); done; exit 1

COPY src src
RUN ./gradlew bootJar --no-daemon -q \
 && java -Djarmode=tools -jar build/libs/*.jar extract --layers --launcher --destination extracted

# 2단계: 실행 (JRE 만, 이미지 크기 최소화)
FROM eclipse-temurin:21-jre
WORKDIR /app

# root 가 아닌 전용 사용자로 실행 (보안)
RUN groupadd --system app && useradd --system --gid app --home /app app \
 && mkdir -p /app/logs /app/uploads && chown app:app /app/logs /app/uploads

# 자주 안 바뀌는 레이어부터 복사 → 배포 시 바뀐 레이어만 전송
COPY --from=build /workspace/extracted/dependencies/ ./
COPY --from=build /workspace/extracted/spring-boot-loader/ ./
COPY --from=build /workspace/extracted/snapshot-dependencies/ ./
COPY --from=build /workspace/extracted/application/ ./

ENV TZ=Asia/Seoul \
    LOG_PATH=/app/logs \
    FILE_STORAGE_PATH=/app/uploads \
    SPRING_PROFILES_ACTIVE=prod \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"

USER app
# 8080: API, 8081: 관리용(헬스 체크·지표, prod 프로필) — 8081 은 외부에 공개하지 말 것
EXPOSE 8080 8081
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
