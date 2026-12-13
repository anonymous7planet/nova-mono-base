plugins {
    java
    id("org.springframework.boot") version "4.2.0"
    id("io.spring.dependency-management") version "1.1.7"
    jacoco                                               // 테스트 커버리지 측정
    id("com.diffplug.spotless") version "8.12.0"         // 코드 서식 자동 정렬
}

group = "com.nova"
version = "0.0.1-SNAPSHOT"
description = "Nova 모놀리식 기본 프로젝트"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

configurations {
    compileOnly {
        extendsFrom(configurations.annotationProcessor.get())
    }
}

repositories {
    mavenCentral()
}

val springdocVersion = "3.2.1"
val querydslVersion = "7.8.2"      // OpenFeign QueryDSL (원조 com.querydsl 은 Hibernate 7 미지원)
val querydslAptVersion = "7.8"     // Q 클래스 생성기 (7.8.2 는 jpa 모듈만 배포됨)

dependencies {
    // Web / Validation / Security / Actuator
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.springframework.boot:spring-boot-starter-security-oauth2-resource-server") // JWT 인증
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    runtimeOnly("io.micrometer:micrometer-registry-prometheus")                  // /actuator/prometheus 지표
    implementation("org.springframework.boot:spring-boot-starter-opentelemetry") // 분산 추적 (OpenTelemetry, OTLP 전송)

    // Data
    implementation("org.hibernate.orm:hibernate-envers")                          // 변경 이력(감사 로그) 자동 기록
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    implementation("org.flywaydb:flyway-mysql")
    implementation("org.springframework.boot:spring-boot-h2console")
    implementation("io.github.openfeign.querydsl:querydsl-jpa:$querydslVersion")   // 동적 쿼리
    annotationProcessor("io.github.openfeign.querydsl:querydsl-apt:$querydslAptVersion:jpa")
    annotationProcessor("jakarta.persistence:jakarta.persistence-api")
    implementation("com.github.gavlyukovskiy:p6spy-spring-boot-starter:2.1.0")
    implementation(platform("software.amazon.awssdk:bom:2.60.4"))
    implementation("software.amazon.awssdk:s3")                                     // S3 파일 저장소 (app.file.storage-type=s3)
    implementation("org.apache.tika:tika-core:4.3.0")                              // 파일 실제 형식 판별
    implementation("org.springframework.boot:spring-boot-starter-mail")             // 메일 발송 (SMTP)
    implementation("com.bucket4j:bucket4j_jdk17-core:8.23.0")                      // API 요청 횟수 제한
    implementation("org.springframework.boot:spring-boot-starter-cache")            // 캐시 (@Cacheable)
    implementation("com.github.ben-manes.caffeine:caffeine")                       // 메모리 캐시   // SQL 로그 (값 포함)
    runtimeOnly("com.h2database:h2")
    runtimeOnly("com.mysql:mysql-connector-j")

    // API 문서 (Swagger UI)
    implementation("org.springdoc:springdoc-openapi-starter-webmvc-ui:$springdocVersion")

    // Lombok
    compileOnly("org.projectlombok:lombok")
    annotationProcessor("org.projectlombok:lombok")
    testCompileOnly("org.projectlombok:lombok")
    testAnnotationProcessor("org.projectlombok:lombok")

    // Test
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    testImplementation("org.springframework.boot:spring-boot-starter-security-test")
    testImplementation("org.springframework.boot:spring-boot-starter-opentelemetry-test") // 테스트에서 추적 켜기
    testImplementation("org.springframework.boot:spring-boot-testcontainers")   // 실제 MySQL 통합 테스트
    testImplementation("org.testcontainers:testcontainers-junit-jupiter")
    testImplementation("org.testcontainers:testcontainers-mysql")
    testImplementation("com.tngtech.archunit:archunit-junit5:1.5.1")              // 패키지 구조 규칙 테스트
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
    options.compilerArgs.add("-parameters")
}

// 실행 가능한 bootJar 만 만들고, 필요 없는 plain jar 는 만들지 않음
tasks.jar {
    enabled = false
}

tasks.withType<Test> {
    useJUnitPlatform()
    testLogging {
        events("skipped", "failed")   // 건너뛴(Docker 없음) / 실패한 테스트를 콘솔에 표시
    }
    systemProperty("file.encoding", "UTF-8")
}

// ── 테스트 커버리지 (JaCoCo) ─────────────────────────────────
// 리포트: build/reports/jacoco/test/html/index.html
jacoco {
    toolVersion = "0.8.16"
}

val coverageExcludes = listOf(
    "**/NovaBaseApplication*",
    "**/entity/Q*",   // QueryDSL 이 자동 생성한 Q 클래스
)

tasks.test {
    finalizedBy(tasks.jacocoTestReport)
}

tasks.jacocoTestReport {
    dependsOn(tasks.test)
    reports {
        html.required = true
        xml.required = true
    }
    classDirectories.setFrom(files(classDirectories.files.map { fileTree(it) { exclude(coverageExcludes) } }))
}

tasks.jacocoTestCoverageVerification {
    dependsOn(tasks.test)
    classDirectories.setFrom(files(classDirectories.files.map { fileTree(it) { exclude(coverageExcludes) } }))
    violationRules {
        rule {
            limit {
                counter = "LINE"
                minimum = "0.80".toBigDecimal()   // 라인 커버리지 80% 미만이면 빌드 실패
            }
        }
    }
}

tasks.check {
    dependsOn(tasks.jacocoTestCoverageVerification)
}

// ── 코드 서식 (Spotless) ─────────────────────────────────────
// 검사: ./gradlew spotlessCheck   자동 정렬: ./gradlew spotlessApply
spotless {
    java {
        target("src/**/*.java")
        palantirJavaFormat("2.103.0")     // 4칸 들여쓰기, 120자 (IntelliJ 기본 스타일과 비슷)
        removeUnusedImports()
        trimTrailingWhitespace()
        endWithNewline()
    }
    kotlinGradle {
        target("*.gradle.kts")
        trimTrailingWhitespace()
        endWithNewline()
    }
    format("misc") {
        target("*.md", "*.yml", "*.yaml", ".gitignore", ".dockerignore", "src/**/*.yml", "src/**/*.sql", "src/**/*.xml")
        trimTrailingWhitespace()
        endWithNewline()
    }
}
