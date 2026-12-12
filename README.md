# nova-mono-base

모놀리식 프로젝트를 시작할 때 복사해서 쓰는 **기본 프로젝트**입니다.

| 항목 | 내용 |
|---|---|
| 언어 / 프레임워크 | Java 21 / Spring Boot 4.2 |
| 빌드 | Gradle (Kotlin DSL) + Wrapper |
| DB | 로컬: H2(MySQL 모드) / dev·prod: MySQL |
| DB 이력 관리 | Flyway (`src/main/resources/db/migration`) |
| API 문서 | Swagger UI (springdoc) |
| 보안 | Spring Security 기본 틀 (STATELESS, 401/403 공통 응답) |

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

## 2. 패키지 구조

```
com.nova.base
├─ global                      # 모든 도메인이 함께 쓰는 공통 영역
│  ├─ common
│  │  ├─ response              # ApiResponse(공통 응답), ErrorResponse, PageResponse
│  │  ├─ request               # PageRequestDto(페이징), SearchRequestDto(페이징+검색어)
│  │  ├─ entity                # BaseTimeEntity(생성·수정일시 자동)
│  │  └─ code                  # CommonCode(공통코드 enum 규약), 자동 등록·조회 API
│  ├─ exception                # ErrorCode, BusinessException 과 하위 예외, GlobalExceptionHandler
│  ├─ security                 # SecurityConfig, 401/403 응답 처리
│  ├─ filter                   # TraceIdFilter(요청 추적 번호 + 접근 로그)
│  ├─ config                   # JPA, Swagger, CORS 설정
│  └─ util                     # DateTimeUtils, MaskingUtils
└─ domain
   └─ member                   # CRUD 예시 도메인 (새 도메인을 만들 때 이 구조를 복사)
      ├─ controller / service / repository / entity / dto
      ├─ type                  # 도메인 공통코드 enum (Gender, MemberStatus)
      └─ exception             # 도메인 에러 코드 (MemberErrorCode)
```

## 3. 공통 규칙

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

### 공통코드 (enum)
- `CommonCode` 를 구현한 enum 을 만들면 **자동으로** `/api/v1/common-codes` 에 나타납니다.
- API 요청/응답은 enum 이름(`MALE`), DB 에는 code(`M`) 로 저장합니다. (`AbstractCommonCodeConverter`)

### 로그 추적 (traceId)
- 모든 요청에 추적 번호가 붙어 로그(`[traceId]`)와 응답 헤더 `X-Trace-Id` 에 나옵니다.
- 에러 응답의 `traceId` 로 서버 로그를 바로 찾을 수 있습니다.

## 4. 테스트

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
| `MemberServiceTest` | 단위 테스트 (Mockito, DB 없음) |
| `MemberControllerTest` | 통합 테스트 (H2 + MockMvc) |
| `GlobalExceptionHandlerTest` | 예외 → 공통 응답 변환 |
| `SecurityConfigTest` | 접근 허용/차단, CORS |
| `PageRequestDtoTest`, `CommonCodeTest`, `TraceIdFilterTest`, `*UtilsTest` | 공통 기능 단위 테스트 |

## 5. 새 프로젝트로 가져다 쓰기

1. 이 저장소를 복사
2. `settings.gradle.kts` 의 `rootProject.name`, `build.gradle.kts` 의 `group` 변경
3. 패키지 `com.nova.base` 이름 변경 (IntelliJ: 패키지 우클릭 → Refactor → Rename)
4. `domain/member` 를 참고해 도메인 추가 (필요 없으면 삭제 + Flyway SQL 정리)
5. 인증 추가 시 `SecurityConfig` 의 `PUBLIC_URLS` 에서 `/api/v1/**` 제거
