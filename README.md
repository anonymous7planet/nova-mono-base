# nova-mono-base

모놀리식 프로젝트를 시작할 때 복사해서 쓰는 **기본 프로젝트**입니다.

| 항목 | 내용 |
|---|---|
| 언어 / 프레임워크 | Java 21 / Spring Boot 4.2 |
| 빌드 | Gradle (Kotlin DSL) + Wrapper |
| DB | 로컬: H2(MySQL 모드) / dev·prod: MySQL |
| DB 이력 관리 | Flyway (`src/main/resources/db/migration`) |
| API 문서 | Swagger UI (springdoc) |
| 보안 | Spring Security + JWT RS256 (OAuth2 Resource Server 표준), JWKS 공개키, Refresh Token Rotation |

## 1. 실행

```bash
# Windows
gradlew.bat bootRun
# macOS / Linux
./gradlew bootRun
```

프로필을 지정하지 않으면 `local`(H2)로 실행됩니다.

| 주소 | 설명 |
|---|---|
| http://localhost:8080/swagger-ui.html | API 문서 |
| http://localhost:8080/h2-console | H2 콘솔 (JDBC URL: `jdbc:h2:mem:nova`, 사용자 `sa`) |
| http://localhost:8080/actuator/health | 헬스 체크 |

### MySQL 로 실행 (dev)

1. `.env.example` → `.env` 복사 후 비밀번호 입력
2. `docker compose up -d`
3. 환경변수 `DB_PASSWORD` 등을 설정하고 `--spring.profiles.active=dev` 로 실행

### 모니터링 (Prometheus)

> 비유: 계기판. 요청 수·응답 시간·메모리 같은 숫자를 주기적으로 모아 그래프로 본다.

| 주소 | 설명 |
|---|---|
| http://localhost:8080/actuator/prometheus | 지표 (JVM, HTTP 요청 수·응답 시간, DB 커넥션 풀 등) |
| http://localhost:9090 | Prometheus 화면 (`docker compose --profile app --profile monitoring up -d --build`) |
| http://localhost:3001 | **Grafana 대시보드** (아이디 `admin`, 비밀번호 `GRAFANA_ADMIN_PASSWORD`, 기본 `admin`) → Nova 폴더 → "Nova 서비스 개요" |

- 모든 지표에 `application="nova-mono-base"` 태그가 붙어 여러 서비스를 구분할 수 있습니다. (대시보드 위쪽 "서비스" 선택)
- 대시보드 내용: 초당 요청 수, 5xx 에러 비율, 응답 시간 p95, API 별 요청·응답 시간, ERROR 로그 수, JVM 메모리, CPU, DB 커넥션 풀, 스레드
- 대시보드는 `monitoring/grafana/dashboards/*.json` 에 넣으면 자동으로 불러옵니다. 화면에서 고친 뒤 JSON 으로 내보내 저장하세요.
- **운영(prod)은 관리용 포트 8081 로 분리**됩니다 (`MANAGEMENT_PORT`). 8081 은 외부에 열지 말고 내부망에서만 접근하세요.

### Docker 로 실행

```bash
# MySQL + 앱 함께 (dev 프로필)
docker compose --profile app up -d --build
# 이미지만 빌드
docker build -t nova-mono-base .
```

- 이미지는 2단계 빌드(JDK 로 빌드 → JRE 로 실행), root 가 아닌 `app` 사용자로 실행됩니다.
- 기본 프로필은 `prod` 입니다. `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_PRIVATE_KEY_LOCATION`, `JWT_PUBLIC_KEY_LOCATION`, `APP_CORS_ALLOWED_ORIGINS` 를 환경변수로 넣어 주세요.
- 헬스 체크: `/actuator/health/liveness`(살아 있나), `/actuator/health/readiness`(요청 받을 준비 됐나)

## 2. 패키지 구조

```
com.nova.base
├─ global                      # 모든 도메인이 함께 쓰는 공통 영역
│  ├─ common
│  │  ├─ response              # ApiResponse(공통 응답), ErrorResponse, PageResponse
│  │  ├─ request               # PageRequestDto(페이징), SearchRequestDto(페이징+검색어)
│  │  ├─ entity                # BaseTimeEntity(생성·수정일시), BaseEntity(+등록자·수정자)
│  │  └─ code                  # CommonCode(공통코드 enum 규약), 자동 등록·조회 API
│  ├─ exception                # ErrorCode, BusinessException 과 하위 예외, GlobalExceptionHandler
│  ├─ security                 # SecurityConfig, 401/403 응답 처리, SecurityUtils
│  │  └─ jwt                   # JwtConfig(발급·검증 설정), JwtTokenProvider(Access Token 발급)
│  ├─ filter                   # TraceIdFilter(요청 추적 번호 + 접근 로그)
│  ├─ config                   # JPA, Swagger, CORS 설정
│  └─ util                     # DateTimeUtils, MaskingUtils
└─ domain
   ├─ auth                     # 로그인·토큰 재발급·로그아웃, RefreshToken
   └─ member                   # CRUD 예시 도메인 (새 도메인을 만들 때 이 구조를 복사)
      ├─ controller / service / repository / entity / dto
      ├─ type                  # 도메인 공통코드 enum (Gender, MemberStatus)
      ├─ exception             # 도메인 에러 코드 (MemberErrorCode)
      └─ init                  # 시작 시 관리자 계정 생성 (ADMIN_EMAIL/ADMIN_PASSWORD)
```

### 환경변수

| 이름 | 설명 | 필수 |
|---|---|---|
| `JWT_PRIVATE_KEY_LOCATION` | JWT 서명용 개인키 위치 (예: `file:./secrets/jwt-private.pem`) | prod 필수 (local 은 비우면 임시 키) |
| `JWT_PUBLIC_KEY_LOCATION` | JWT 검증용 공개키 위치 (예: `file:./secrets/jwt-public.pem`) | prod 필수 (개인키와 함께) |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD` | 시작 시 관리자 계정 생성 (이미 있으면 건너뜀) | 선택 |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | MySQL 접속 정보 | dev/prod |

IntelliJ: Run/Debug Configurations → `NovaBaseApplication` → **Environment variables** 에 입력

### JWT 키 만들기 (RS256)

Windows 는 **Git Bash** 에서 실행 (openssl 포함). 만든 파일은 `.gitignore` 로 커밋되지 않습니다.

```bash
mkdir -p secrets
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out secrets/jwt-private.pem   # 개인키 (절대 공유 금지)
openssl rsa -pubout -in secrets/jwt-private.pem -out secrets/jwt-public.pem                 # 공개키
```

### JWT 키 교체 (무중단)
> 💡 비유: 건물 열쇠 바꾸기. 새 열쇠를 먼저 경비실에 등록하고, 바꾼 뒤에도 옛 열쇠를 잠깐 인정하다가 회수해요.

- 서명은 **현재 키 1개**, 검증은 현재 키 + `JWT_ADDITIONAL_PUBLIC_KEY_LOCATIONS`(쉼표로 여러 개) 중 토큰의 `kid` 와 맞는 키
- JWKS(`/.well-known/jwks.json`)에도 모두 공개 → 다른 서비스도 자동으로 두 키를 인정

| 단계 | 서명 키 (`JWT_PRIVATE/PUBLIC_KEY_LOCATION`) | 추가 키 (`JWT_ADDITIONAL_PUBLIC_KEY_LOCATIONS`) | 언제 다음 단계로 |
|---|---|---|---|
| 0. 새 키 만들기 | 옛 키 | - | `jwt-private-2.pem`, `jwt-public-2.pem` 생성 |
| 1. 새 키 미리 등록 | 옛 키 | 새 공개키 | 모든 서버 배포 완료 + 다른 서비스 JWKS 캐시(1시간) 지남 |
| 2. 서명 키 교체 | **새 키** | 옛 공개키 | Access Token 유효시간(30분) 지남 |
| 3. 옛 키 제거 | 새 키 | - | 끝. 옛 개인키 파일 폐기 |

- 서버가 1대뿐이면 1단계는 건너뛰어도 됩니다.
- Refresh Token 은 DB 에 저장된 값이라 키 교체와 상관없이 계속 쓸 수 있습니다 (사용자 재로그인 불필요).

## 3. 인증 (JWT)

> 비유: **Access Token** = 짧게 쓰는 출입증(30분), **Refresh Token** = 출입증 재발급용 열쇠(14일, 한 번 쓰면 새 열쇠로 교체)

```
1. POST /api/v1/members        회원가입 (인증 불필요)
2. POST /api/v1/auth/login     → accessToken, refreshToken
3. 이후 요청 헤더              Authorization: Bearer {accessToken}
4. 만료되면 POST /api/v1/auth/refresh  {refreshToken} → 새 토큰 쌍 (기존 refreshToken 폐기)
5. POST /api/v1/auth/logout    {refreshToken} → 폐기
```

| 내 계정 API (로그인 필요) | 설명 |
|---|---|
| `GET /api/v1/auth/me` | 내 정보 |
| `PATCH /api/v1/auth/me/password` `{currentPassword, newPassword}` | 비밀번호 변경. 모든 기기의 Refresh Token 폐기 → 다시 로그인 |
| `DELETE /api/v1/auth/me` `{password}` | 회원 탈퇴 (비밀번호로 본인 확인) |

| URL | 권한 |
|---|---|
| `POST /api/v1/members`, `/auth/login`, `/auth/refresh`, `GET /api/v1/common-codes/**`, `/.well-known/jwks.json` | 누구나 |
| `/api/v1/auth/me/**`, `/auth/logout` | 로그인 |
| `/api/v1/members/**` (가입 제외) | ADMIN |

- 서명: **RS256** — 개인키(도장)로 서명, 공개키(대조표)로 검증. 공개키는 누구에게 줘도 안전
- 토큰 헤더 `kid` = 공개키 지문 (키 교체 시 어떤 키인지 구분)
- 토큰 검증 필터는 스프링 표준 `BearerTokenAuthenticationFilter` 를 사용 (직접 만든 필터 없음)
- JWT `sub` = 회원 **UUID** (내부 PK 는 노출하지 않음), `roles` = 권한
- Refresh Token 은 DB 에 **SHA-256 해시**만 저장
- Swagger: 오른쪽 위 **Authorize** 에 accessToken 입력
- **Access Token 즉시 무효화**: 토큰에 회원의 "토큰 버전"(`ver`)을 넣고, 요청마다 DB 의 버전과 비교
  - 비밀번호 변경·탈퇴·권한/상태 변경 시 버전이 올라가 **예전 토큰은 만료 전이라도 바로 401 C011**
  - 요청마다 회원 1건 조회 비용이 있음. 추가 검증 규칙은 `AccessTokenValidator` 를 구현한 빈으로 붙임
- **로그인 실패 잠금**: 연속 5번 틀리면 15분 잠금(423 A005). 성공하면 실패 횟수 초기화. 관리자는 `POST /api/v1/members/{uuid}/unlock` 으로 바로 해제
  - 설정: `app.auth.login-lock.max-attempts`, `app.auth.login-lock.lock-duration`

**비밀번호 찾기 (이메일 링크)**

| 단계 | API | 하는 일 |
|---|---|---|
| ① 메일 요청 | `POST /api/v1/auth/password-reset/request` `{email}` | 가입된 활성 회원이면 재설정 링크 메일 발송. **가입 여부와 상관없이 항상 200** (가입 여부 숨김) |
| ② 재설정 | `POST /api/v1/auth/password-reset/confirm` `{token, newPassword}` | 비밀번호 변경 + 로그인 잠금 해제 + 모든 기기 로그아웃 |

- 링크: `{app.auth.password-reset.url}?token=...`, 30분 유효, **1회용**. 새로 요청하면 이전 링크는 무효 (A008 무효 / A009 만료)
- 토큰은 DB 에 해시만 저장. 메일은 **DB 저장(커밋) 뒤에 비동기**로 발송 → 메일 서버가 느려도 응답이 늦지 않음
- 메일 발송: `spring.mail.host`(환경변수 `SPRING_MAIL_HOST` 등, `.env.example` 참고)가 있으면 SMTP,
  **없으면 실제로 보내지 않고 로그로 대체** (로컬에서는 로그에서 링크 확인, 운영은 `app.mail.log-body=false` 라 링크를 로그에 남기지 않음)
- 다른 발송 방식(SES 등)은 `EmailSender` 인터페이스를 구현한 빈을 추가

**다른 서비스(MSA)에서 이 토큰 검증하기** — 공개키 주소만 설정하면 끝

```yaml
spring:
  security:
    oauth2:
      resourceserver:
        jwt:
          jwk-set-uri: http://{이 서비스 주소}/.well-known/jwks.json
```

| 에러 코드 | 의미 |
|---|---|
| C005 / C011 | 토큰 없음 / 토큰 위조·만료 (401) |
| C006 | 권한 없음 (403) |
| A001 ~ A007 | 로그인 실패, Refresh Token 무효·만료, 비활성 회원, 로그인 잠금, 현재 비밀번호 불일치, 같은 비밀번호 |
| A008 / A009 | 비밀번호 재설정 링크 무효 / 만료 (400) |
| F001 ~ F007 | 빈 파일, 허용하지 않은 확장자, 잘못된 파일 이름, 파일 없음, 저장 오류, 본인 파일 아님, 내용·확장자 불일치 |
| C012 | 업로드 크기 초과 (413) |
| C013 | 요청 횟수 초과 (429) |

## 4. 공통 규칙

### 엔티티 / ID
- 회원 PK: 내부 `id`(BIGINT 자동 증가, 조인 전용) + 외부 `uuid`(API·토큰에 사용)
- `BaseEntity` 를 상속하면 `createdAt/updatedAt/createdBy/updatedBy` 자동 입력 (등록자 = 로그인 회원 UUID)
- **Soft Delete** (회원): 지우면 실제로 삭제하지 않고 `deleted_at` 에 시각만 기록 (Hibernate 표준 `@SoftDelete`)
  - 삭제된 행은 JPA 조회에서 자동으로 빠짐. **네이티브 SQL 은 `deleted_at IS NULL` 조건을 직접 넣어야 함**
  - 탈퇴 시 이메일·이름·비밀번호를 비식별화 → 같은 이메일로 재가입 가능
  - 삭제 후처리는 `MemberDeletedEvent` 리스너가 담당 (예: Refresh Token 삭제). 도메인끼리 직접 의존하지 않음
  - 다른 엔티티에 적용: 엔티티에 `@SoftDelete(strategy = SoftDeleteType.TIMESTAMP, columnName = "deleted_at")` + Flyway 로 컬럼 추가

### 변경 이력 (감사 로그, Hibernate Envers)
> 💡 비유: CCTV 녹화. 데이터가 바뀔 때마다 "누가, 언제, 무엇으로" 바꿨는지 자동으로 남아요.

- `@Audited` 엔티티가 바뀌면 **트랜잭션 1개당 리비전 1건**이 `audit_revision`(바꾼 사람·시각·traceId)에, 그 시점의 값이 `{테이블}_aud` 에 기록
- 적용: 회원(`member_aud`, 비밀번호·로그인 실패 기록은 `@NotAudited` 로 제외), 업로드 파일(`upload_file_aud`)
- 조회 API: `GET /api/v1/members/{uuid}/history` (ADMIN, 최근 100건, 탈퇴한 회원도 가능)
  - `type`: CREATE / UPDATE / DELETE, `changedBy`: 바꾼 회원 UUID(로그인 없이 바뀌면 null), `traceId` 로 그 요청의 로그 검색
- 탈퇴하면 **지난 이력의 이메일·이름도 익명화** (누가 상태·권한을 바꿨는지는 남음)
- 다른 엔티티에 적용
  1. 엔티티에 `@Audited` (남기지 않을 필드는 `@NotAudited`)
  2. Flyway 로 `{테이블}_aud` 생성: `id`, `rev`(→ audit_revision.id), `revtype TINYINT` + 기록할 컬럼들 (`V8__create_audit_tables.sql` 참고)
- ⚠️ 이력은 **커밋될 때** 기록됩니다. `@Transactional`(롤백) 테스트에서는 안 쌓이므로, 이력 테스트는 커밋 후 직접 정리 (`MemberHistoryIntegrationTest` 참고)
- ⚠️ 이력은 계속 쌓이므로 보관 기간 정책(예: 1년 지난 이력 삭제·별도 보관)을 정해 두세요


### 공통 응답
```json
// 성공
{ "success": true, "data": { ... } }
// 실패
{ "success": false, "error": { "code": "M001", "message": "회원을 찾을 수 없습니다.", "traceId": "6f7620a1c06d4bdd" } }
// 입력값 검증 실패
{ "success": false, "error": { "code": "C001", "message": "입력값이 올바르지 않습니다.", "traceId": "...",
  "fieldErrors": [ { "field": "email", "rejectedValue": "x", "reason": "이메일 형식이 올바르지 않습니다." } ] } }
```

### 사용자정의 예외
| 예외 | 기본 에러 코드 | HTTP |
|---|---|---|
| `BusinessException` | (지정한 ErrorCode) | ErrorCode 를 따름 |
| `InvalidValueException` | C001 | 400 |
| `UnauthorizedException` | C005 | 401 |
| `ForbiddenException` | C006 | 403 |
| `NotFoundException` | C007 | 404 |
| `DuplicateException` | C009 | 409 |

```java
throw new NotFoundException(MemberErrorCode.MEMBER_NOT_FOUND);   // 도메인 코드로 응답
throw new InvalidValueException(CommonErrorCode.INVALID_INPUT, "시작일이 종료일보다 늦습니다.");
```
새 도메인은 `ErrorCode` 를 구현한 enum(예: `OrderErrorCode`, 코드 접두사 `O`)을 만들어 씁니다.

### 공통 요청 (페이징 · 검색)
- 쿼리 파라미터: `?page=1&size=20&sort=createdAt,desc&keyword=홍`
- `page` 는 **1부터**, `size` 최대 100
- 도메인 검색 요청은 `SearchRequestDto` 를 상속 (예: `MemberSearchRequest`)

### 예약 작업 (@Scheduled)

| 작업 | 시각 (서울) | 하는 일 |
|---|---|---|
| `RefreshTokenCleanupJob` | 매일 04:00 (`app.auth.refresh-token-cleanup-cron`) | 만료된 Refresh Token · 비밀번호 재설정 토큰 삭제 |
| `OrphanFileCleanupJob` | 매일 04:30 (`app.file.orphan-cleanup-cron`) | DB 에 없는 고아 파일 삭제 (1일 지난 것만, `app.file.orphan-grace-period`) |

- 전체 끄기: `app.scheduling.enabled=false`
- 서버를 여러 대 띄우면 모든 서버에서 실행됩니다. 지금 작업은 여러 번 실행돼도 안전합니다.
  한 서버에서만 실행해야 하는 작업이 생기면 ShedLock 같은 분산 락을 추가하세요.

### 요청 횟수 제한 (Rate Limit)
> 💡 비유: 놀이기구 이용권. 1분마다 이용권이 다시 채워지고, 다 쓰면 잠시 기다려야 해요. (Bucket4j 토큰 버킷)

| 대상 | 기준 | 기본 한도 (`app.rate-limit.*`) |
|---|---|---|
| 일반 API (`/api/**`) | 로그인 회원은 회원별, 아니면 IP 별 | 1분에 100회 (`default-limit`) |
| 로그인·재발급·회원가입·비밀번호 재설정 (POST) | IP 별 | 1분에 10회 (`auth-limit`) |

- 넘으면 `429` + `C013`, `Retry-After`(몇 초 뒤 다시) 헤더. 남은 횟수는 `X-RateLimit-Remaining` 헤더
- `/actuator/**`, Swagger 등 `/api` 가 아닌 주소는 제한하지 않음
- 카운터는 **서버 메모리**에 있어요. 서버를 여러 대 띄우면 서버마다 따로 셉니다 → 합쳐서 세려면 Bucket4j Redis 연동으로 교체
- Nginx·로드밸런서 뒤에서 실행하면 모든 요청이 같은 IP 로 보여요 → `server.forward-headers-strategy: framework` 를 켜서 `X-Forwarded-For` 의 실제 IP 를 쓰세요 (프록시가 이 헤더를 덮어쓰는 환경에서만)
- 테스트에서는 꺼져 있어요 (`src/test/resources/config/application.yml`)

### 캐시 (Spring Cache + Caffeine)
> 💡 비유: 자주 찾는 책을 책상 위에 두기. 서고(DB)까지 가지 않고 바로 꺼내 써요.

- 표준 `@Cacheable`(꺼내 쓰기) / `@CacheEvict`(지우기) 사용. 저장소는 서버 메모리(Caffeine)
- 적용: 파일 정보 조회 `FileService.get` (업로드 후 안 바뀜, 삭제하면 캐시에서도 제거)
- 새 캐시 추가 방법
  1. `CacheNames` 에 이름 상수 추가
  2. `app.cache.specs.{이름}: maximumSize=...,expireAfterWrite=...,recordStats` (없으면 `app.cache.default-spec`)
  3. 메서드에 `@Cacheable(cacheNames = CacheNames.XXX, key = "#id")`, 바뀌는 곳에 `@CacheEvict`
- 지표: `cache_gets_total{result="hit|miss"}`, `cache_size` → Grafana "캐시 적중률" 패널
- ⚠️ 서버를 여러 대 띄우면 서버마다 따로 캐시합니다. 한 서버에서 지워도 다른 서버엔 만료 시간까지 남을 수 있어요
  → **안 바뀌거나 조금 늦게 반영돼도 되는 데이터만** 캐시하거나, `spring.cache.type=redis` 로 교체
- 같은 클래스 안에서 부르는 메서드에는 캐시가 적용되지 않습니다 (스프링 프록시 방식의 한계)

### 동적 쿼리 (QueryDSL)

> 비유: 조건 블록을 끼웠다 뺐다 하는 레고. 값이 들어온 조건만 where 절에 붙는다.

- 라이브러리: **OpenFeign QueryDSL** (원조 `com.querydsl` 은 Spring Boot 4 / Hibernate 7 을 지원하지 않아 관리되는 포크 사용, 패키지명은 동일)
- Q 클래스(`QMember` 등)는 빌드할 때 자동 생성 → `build/generated/sources/annotationProcessor`
  - IntelliJ 에서 `QMember` 를 못 찾으면 Gradle 새로고침 후 `./gradlew compileJava` 한 번 실행
- 작성 방법 (`domain/member/repository` 참고)
  1. `XxxRepositoryCustom` 인터페이스에 메서드 선언
  2. `XxxRepositoryCustomImpl` 에 `JPAQueryFactory` 로 구현 (이름 끝이 `Impl` 이어야 자동 연결)
  3. `XxxRepository extends JpaRepository<...>, XxxRepositoryCustom`
- 정렬은 `QuerydslSortUtils` 로 **허용한 필드만** 가능 (그 외는 400 C001)
- 예: `GET /api/v1/members?keyword=홍&status=ACTIVE&gender=MALE&sort=email,asc`

### SQL 로그 (P6Spy)

- 실행된 SQL 을 **`?` 대신 실제 값이 채워진 상태**로, 실행 시간과 함께 로그에 찍습니다.
  ```
  p6spy : [SQL] 2ms | statement
      select m1_0.id from member m1_0
      where m1_0.email='hong@nova.com' and m1_0.deleted_at is null
  ```
- **local · dev 에서만 켜짐.** prod 는 꺼져 있습니다 (개인정보·비밀번호 해시가 로그에 남을 수 있음)
- 켜고 끄기: `decorator.datasource.enabled: true/false`, 형식: `spy.properties`, `P6SpySqlFormatter`

### 파일 업로드

| API (로그인 필요) | 설명 |
|---|---|
| `POST /api/v1/files` (multipart, 필드명 `file`) | 업로드 → 파일 정보(uuid, 내려받기 주소) |
| `GET /api/v1/files/{uuid}/info` | 파일 정보 |
| `GET /api/v1/files/{uuid}` | 내려받기 (항상 다운로드로 처리, 한글 파일명 지원) |
| `DELETE /api/v1/files/{uuid}` | 삭제 (올린 본인 또는 ADMIN) |

- 저장: 이름을 UUID 로 바꿔 `uploads/yyyy/MM/dd/` 에 저장 (원래 이름은 DB 에만) → 덮어쓰기·경로 조작 방지
- 제한: 파일 1개 10MB, 요청 전체 20MB (넘으면 413 C012), 허용 확장자 `app.file.allowed-extensions`
- **실제 내용 검사** (Apache Tika): 파일 앞부분(매직 넘버)으로 형식을 판별해 확장자와 다르면 400 F007
  - 예: `virus.exe` 를 `photo.png` 로 이름만 바꾸면 거부. Tika 가 모르는 확장자(hwp 등)도 실행 파일·스크립트는 거부
- Content-Type 은 클라이언트가 보낸 값이 아니라 **검사한 형식으로** 정함
- DB 와 파일을 맞춤: DB 저장이 롤백되면 올린 파일도 삭제, 삭제는 DB 커밋 후 파일 삭제
- 저장소 선택: `FILE_STORAGE_TYPE` (`app.file.storage-type`)

| 값 | 저장 위치 | 설정 |
|---|---|---|
| `local` (기본) | 로컬 디스크 | `FILE_STORAGE_PATH` (기본 `./uploads`, Docker 는 `/app/uploads` 볼륨) |
| `s3` | AWS S3 / S3 호환 (MinIO 등) | `FILE_S3_BUCKET`(필수), `FILE_S3_REGION`(기본 서울), `FILE_S3_PREFIX`, S3 호환이면 `FILE_S3_ENDPOINT` + `FILE_S3_PATH_STYLE=true` |

- S3 접근 키는 **설정 파일에 넣지 않습니다**: `AWS_ACCESS_KEY_ID` / `AWS_SECRET_ACCESS_KEY` 환경변수 또는 서버의 IAM 역할(권장)
- S3 키 = `{prefix}yyyy/MM/dd/{uuid}.{확장자}`. DB 경로는 로컬과 같은 형식이라 저장소를 바꿔도 코드 변경 없음 (기존 파일은 직접 옮겨야 함)
- 다른 저장소: `FileStorage` 인터페이스 구현을 추가

### 공통코드 (enum)
- `CommonCode` 를 구현한 enum 을 만들면 **자동으로** `/api/v1/common-codes` 에 나타납니다.
- API 요청/응답은 enum 이름(`MALE`), DB 에는 code(`M`) 로 저장합니다. (`AbstractCommonCodeConverter`)

### 로그 추적 (traceId) · 분산 추적 (OpenTelemetry)
> 💡 비유: 택배 송장 번호. 요청 하나가 여러 서비스를 거쳐도 같은 번호(traceId)로 전체 경로를 따라갈 수 있어요.

- 모든 요청에 추적 번호가 붙어 로그(`[traceId,spanId]`)와 응답 헤더 `X-Trace-Id`, 에러 응답의 `traceId` 에 나옵니다.
- 표준 **OpenTelemetry** (`spring-boot-starter-opentelemetry`) 사용
  - 다른 서비스가 보낸 W3C `traceparent` 헤더를 자동으로 이어받고, `RestClient` 등으로 호출할 때도 자동으로 붙여 보냅니다 (스프링이 만든 `RestClient.Builder` 를 쓸 때)
  - 추적이 꺼져 있으면 `X-Trace-Id` 헤더를 이어받거나 새로 만듭니다
- **전송(수집 서버로 보내기)은 주소가 있을 때만**:

| 실행 방법 | 설정 |
|---|---|
| docker compose (`--profile app`) | 자동으로 Jaeger 에 전송 → **http://localhost:16686** 에서 확인 |
| IntelliJ | `docker compose --profile tracing up -d` 로 Jaeger 만 띄우고 환경변수 `MANAGEMENT_OPENTELEMETRY_TRACING_EXPORT_OTLP_ENDPOINT=http://localhost:4318/v1/traces` |
| 운영 | 같은 환경변수에 수집 서버(OTel Collector, Tempo, Jaeger 등) 주소 |

- ⚠️ 이 환경변수를 **빈 값**으로 두면 앱이 시작되지 않습니다. 안 쓸 때는 변수 자체를 지우세요.
- 기록 비율: `TRACING_SAMPLING_PROBABILITY` (로컬 1.0 = 전부, 운영 기본 0.1 = 10%)
- 지표는 Prometheus 로 모으므로 OTLP 지표 전송은 꺼 두었습니다 (`management.otlp.metrics.export.enabled=false`)
- `@Async` 작업에도 traceId 가 이어집니다 (`AsyncConfig`)

## 5. 테스트

```bash
./gradlew test
```

**IntelliJ 에서 실행**
1. `src/test/java` 폴더 우클릭 → **Run 'All Tests'** (전체)
2. 테스트 클래스/메서드 왼쪽의 ▶ 아이콘 클릭 (개별)
3. 단축키: 커서를 테스트 안에 두고 `Ctrl + Shift + F10`
4. 설정 확인: `Settings > Build, Execution, Deployment > Build Tools > Gradle` 의 *Run tests using* 이 `Gradle` 이면 위 명령과 동일하게 실행됩니다.

| 테스트 | 종류 |
|---|---|
| `MemberServiceTest`, `AuthServiceTest` | 단위 테스트 (Mockito, DB 없음) |
| `AuthControllerTest` | 인증 흐름 통합 테스트 (실제 JWT 발급·검증) |
| `JwtTokenProviderTest` | 토큰 만료·발급자·서명 검증 |
| `MemberControllerTest` | 통합 테스트 (H2 + MockMvc) |
| `MySqlIntegrationTest` | **실제 MySQL** 통합 테스트 (Testcontainers, Flyway SQL·제약조건 검증) |
| `GlobalExceptionHandlerTest` | 예외 → 공통 응답 변환 |
| `SecurityConfigTest` | 접근 허용/차단, CORS |
| `PageRequestDtoTest`, `CommonCodeTest`, `TraceIdFilterTest`, `*UtilsTest` | 공통 기능 단위 테스트 |
| `ArchitectureTest` | 패키지 구조 규칙 (ArchUnit) |

### 구조 규칙 (ArchUnit)

> 비유: 건물 설계 규칙 검사관. "컨트롤러가 DB 를 직접 만지면 안 된다" 같은 규칙을 테스트로 강제한다.

`ArchitectureTest` 가 검사하는 규칙 (어기면 `./gradlew build` 실패)

| 규칙 | 이유 |
|---|---|
| controller → service → repository 한 방향만 | 계층이 섞이면 수정 범위가 커짐 |
| 엔티티는 controller·dto·web 을 모름 | 엔티티를 순수하게 유지 |
| `global` 은 `domain` 을 모름 | global 을 다른 프로젝트에 그대로 가져다 쓰기 위해 |
| `member` 는 `auth`·`file` 을, `file` 은 다른 도메인을 모름 | 도메인 간 결합 방지 (필요하면 이벤트로 알림) |
| `@RestController` 는 `controller` 패키지, 이름은 `~Controller` | 위치·이름 통일 |
| `@Service`·Repository·`@Entity` 는 각각 `service`·`repository`·`entity` 패키지 | 위치 통일 |
| 필드 주입(`@Autowired` 필드) 금지, `System.out` 금지 | 생성자 주입·로거 사용 |

### 커버리지 (JaCoCo)

- 테스트를 실행하면 리포트가 `build/reports/jacoco/test/html/index.html` 에 만들어집니다. 브라우저로 열어 보세요.
- **라인 커버리지 80% 미만이면 `./gradlew build` 가 실패**합니다. 기준은 `build.gradle.kts` 의 `minimum` 에서 바꿉니다.
- CI 에서는 실행 결과 화면의 **Artifacts → reports** 에서 리포트를 내려받을 수 있습니다.

### 코드 서식 (Spotless)

| 명령 | 하는 일 |
|---|---|
| `./gradlew spotlessApply` | 서식을 자동으로 맞춤 (**커밋 전에 실행**) |
| `./gradlew spotlessCheck` | 서식만 검사 (`build` 에 포함, 어긋나면 실패) |

- 규칙: palantir-java-format (4칸 들여쓰기, 120자), 안 쓰는 import 제거, 줄 끝 공백 제거
- IntelliJ: 플러그인 **palantir-java-format** 을 설치하면 `Ctrl + Alt + L` 정렬이 같은 규칙으로 동작합니다.
  설치하지 않았다면 커밋 전에 Gradle 창 → `Tasks > spotless > spotlessApply` 를 더블클릭하세요.

### S3 테스트
- `S3FileStorageTest`: 가짜 S3Client 로 키 규칙·경로 검사 확인 (Docker 불필요)
- `S3FileStorageIntegrationTest`: S3 호환 가짜 서버(Adobe S3Mock)를 Docker 로 띄워 실제 저장·읽기·삭제 (Docker 없으면 건너뜀)

### 실제 MySQL 테스트 (Testcontainers)

- 테스트할 때 Docker 로 MySQL 8.4 를 잠깐 띄웠다가 끕니다. H2 에서는 안 보이는 MySQL 전용 오류를 잡습니다.
- **Docker Desktop 이 켜져 있어야** 실행됩니다. 꺼져 있으면 자동으로 건너뜁니다(`SKIPPED` 로 표시). CI 에서는 항상 실행됩니다.
- 새 통합 테스트에 쓰려면 `@Import(MySqlTestcontainersConfig.class)` + `@Testcontainers(disabledWithoutDocker = true)` 를 붙이면 됩니다.

### 라이브러리 자동 업데이트 (Dependabot)

- `.github/dependabot.yml`: 새 버전이 나오면 GitHub 가 **자동으로 PR** 을 만듭니다. CI 가 통과하면 확인 후 병합하세요.

| 대상 | 주기 | 비고 |
|---|---|---|
| Gradle 라이브러리 | 매주 월요일 09:00 | minor·patch 는 PR 하나로 묶음, major 는 따로 |
| GitHub Actions | 매월 | |
| Dockerfile·compose 이미지 | 매월 | **메이저 업데이트 제외** (Java 21·MySQL 8.4 LTS 유지) |

- 보안 취약점 PR 은 저장소 **Settings → Code security → Dependabot security updates** 를 켜야 합니다.

### 작업 규칙 (Git)

1. `main` 에 직접 커밋하지 않고 작업마다 브랜치 → PR
2. PR 을 열면 `.github/pull_request_template.md` 양식이 자동으로 채워집니다
3. CI(빌드·테스트·Docker) 통과 후 병합
4. 커밋 메시지: 첫 줄 `[Type] 한국어 요약`, 빈 줄, `- 변경 내용` 불릿 (Type: Feat · Fix · Refactor · Docs · Test · Chore)

## 6. 새 프로젝트로 가져다 쓰기

1. 이 저장소를 복사
2. `settings.gradle.kts` 의 `rootProject.name`, `build.gradle.kts` 의 `group` 변경
3. 패키지 `com.nova.base` 이름 변경 (IntelliJ: 패키지 우클릭 → Refactor → Rename)
4. `domain/member` 를 참고해 도메인 추가 (필요 없으면 삭제 + Flyway SQL 정리)
5. URL 권한은 `SecurityConfig` 의 `PUBLIC_*_URLS` 와 `authorizeHttpRequests` 에서 조정
