# 취향합(tastesync) 개발 컨벤션

## 목차

- [취향합(tastesync) 개발 컨벤션](#취향합tastesync-개발-컨벤션)
  - [목차](#목차)
  - [1. Git](#1-git)
    - [브랜치](#브랜치)
    - [커밋 메시지](#커밋-메시지)
    - [Pull Request](#pull-request)
    - [커밋 금지](#커밋-금지)
  - [2. 클래스명](#2-클래스명)
  - [3. 함수명](#3-함수명)
  - [4. 변수명](#4-변수명)
  - [5. DB · API · JSON](#5-db--api--json)
  - [6. 패키지 구조](#6-패키지-구조)
  - [7. 예외 처리](#7-예외-처리)
  - [8. 프론트엔드](#8-프론트엔드)

---

## 1. Git

### 브랜치

- `main`에는 항상 실행되는 코드만 둔다. 직접 push하지 않고 PR로 합친다.
- `develop` 브랜치는 두지 않는다.
- 형식은 `타입/기능ID-설명`이다. 설명은 영어 소문자와 하이픈으로 쓴다. 기능 ID가 없는 작업은 ID를 뺀다.

```text
feat/F01-login
feat/F08-ai-plan
fix/F12-version-conflict
chore/docker-compose
```

### 커밋 메시지

```text
타입(범위): 한 일
```

| 타입 | 용도 | 예시 |
|---|---|---|
| `feat` | 기능 추가 | `feat(auth): 로그인 API 구현` |
| `fix` | 버그 수정 | `fix(schedule): 순서 변경 시 누락 ID 거절` |
| `refactor` | 동작 변화 없는 구조 개선 | `refactor(plan): 후보 선정 로직 분리` |
| `test` | 테스트 추가·수정 | `test(validation): 시간 경계 테스트 추가` |
| `docs` | 문서 | `docs: 설계 산출물 v2.3 반영` |
| `style` | 포맷팅 | `style: import 정리` |
| `chore` | 빌드, 설정, DB 마이그레이션 | `chore(db): trip_members 테이블 추가` |

| 담당 | 범위 |
|---|---|
| A | `auth`, `trip`, `schedule`, `invite`, `post` |
| B | `attraction`, `preference`, `plan`, `validation`, `sync` |
| 공통 | `common`, `db` |
| 프론트 | 백엔드와 같은 범위를 쓰고 앞에 `front-`를 붙인다 (`front-trip`, `front-plan`) |

- 제목은 50자 이내로 쓰고 마침표를 붙이지 않는다.
- 커밋 하나에는 한 가지 일만 담는다.

### Pull Request

- 제목은 `[F01] 로그인 API 구현`처럼 쓴다.
- 상대가 1회 리뷰한 뒤 Squash merge하고 브랜치를 지운다.
- 다음 클래스는 A와 B가 함께 쓰므로 바꾸기 전에 상대에게 알린다.
  - A 제공: `ScheduleItem`, `TripAccessService`, `TripVersionService`, `ScheduleService.replaceDay`
  - B 제공: `AttractionService.getReference`, `ValidationService.validateDay`

PR 본문 양식:

```markdown
## 변경 내용
-

## 테스트 결과
-

## 상대 담당에 미치는 영향
- 없음 / (공용 클래스, API, DB 변경 내용)
```

### 커밋 금지

`.env`, JWT 비밀키, AI API 키, DB 비밀번호는 커밋하지 않는다. 필요한 변수 이름만 `.env.example`에 적는다.

---

## 2. 클래스명

PascalCase를 쓴다. 약어도 첫 글자만 대문자로 쓴다. (`JwtTokenProvider`, `AiGateway`, `TripDao`)

| 종류 | 규칙 | 예시 |
|---|---|---|
| Controller | `기능 + Controller` | `TripController` |
| Service 인터페이스 | `기능 + Service` | `TripService` |
| Service 구현 | `Basic + 인터페이스명` | `BasicTripService` |
| DAO | `대상 + Dao` | `TripItemDao` |
| Mapper XML | `대상 + Mapper.xml` | `TripItemMapper.xml` |
| 테이블 DTO | 테이블명의 단수형, 접미사 없음 | `trip_items` → `TripItem` |
| 요청 DTO | `대상 + 동작 + Request` | `TripCreateRequest` |
| 응답 DTO | `대상 + 범위 + Response` | `TripSummaryResponse`, `TripDetailResponse` |
| 검진 규칙 | `규칙 + Rule` | `TimeOverlapRule` |
| 응답 조립 | `대상 + Assembler` | `DayResponseAssembler`, `TripSnapshotAssembler` |
| 설정값 | `대상 + Properties` | `AiProperties`, `TripPolicyProperties` |
| 외부 연동 | `대상 + Gateway`, 구현은 앞에 구분어 | `AiGateway`, `ExternalAiGateway`, `FakeAiGateway` |
| DAO 조회 결과 | `대상 + Row` (테이블 DTO가 아닌 조인 결과) | `PostDetailRow`, `MemberPreferenceRow` |
| AI 송수신 객체 | 보내는 것은 `Ai + 대상 + Input`, 받는 것은 `Ai + 대상 + Result`. `Request`·`Response`는 쓰지 않는다 | `AiPlanInput`, `AiPlanResult` |
| enum | 단수 명사, 값은 UPPER_SNAKE_CASE | `TripRole.OWNER` |
| 테스트 | `대상 클래스 + Test` | `BasicTripServiceTest` |
| Vue 화면 | `이름 + View` | `LoginView.vue` |
| Vue 화면 일부 | 역할을 나타내는 PascalCase 이름 | `PreferencePanel.vue`, `DayTabs.vue`, `PostCard.vue` |

- 동작이 하나뿐인 요청 DTO는 동작을 생략한다. (`LoginRequest`, `PreferenceRequest`)
- 인터페이스가 필요 없는 내부 서비스는 `Basic`을 붙이지 않는다. (`TripAccessService`, `TripVersionService`)
- `Request`·`Response` 접미사는 HTTP 요청·응답 본문 DTO에만 쓴다.

---

## 3. 함수명

camelCase를 쓰고 동사로 시작한다. 같은 동작도 계층마다 정해진 동사를 쓴다.

| 동작 | Controller · Service | DAO |
|---|---|---|
| 단건 조회 | `getDetail`, `getMe` | `findById`, `findByEmail` |
| 목록 조회 | `getMyTrips`, `getPosts` | `findByTripId`, `findPage` |
| 생성 | `create`, `addItem` | `insert`, `insertAll` |
| 수정 | `update`, `updateItem` | `update`, `updateOrder` |
| 삭제 | `delete`, `deleteItem` | `delete`, `softDelete` |
| 존재 확인 | `isEmailAvailable` | `existsByEmail` |
| 개수 | - | `count` |
| 잠금 조회 | - | `lockById` |

- **`require~`**: 권한이나 소속이 맞지 않으면 예외를 던진다. (`requireOwner`)
- **`validate~`, `check~`, `verify~`**: 값이나 규칙을 검사한다. (`validateDay`)
- **업무 동작**: CRUD로 바꾸지 않고 그대로 쓴다. (`join`, `issue`, `apply`)
- **DAO 변경 메서드**: 영향받은 행 수를 `int`로 반환한다.
- **Vue 이벤트**: 사용자 행동으로 짓는다. (`submitLogin`, `clickApply`)
- **테스트**: `메서드_상황_결과`로 쓴다.

```java
@Test
void updateItem_oldVersion_throwsConflict() { }
```

---

## 4. 변수명

| 대상 | 규칙 | 예시 |
|---|---|---|
| 변수 · 필드 | camelCase 명사 | `visitTime`, `placeName` |
| 식별자 | `대상 + Id`, 타입은 `Long` | `tripId`, `itemId` |
| 기존 식별자 | 기존 이름 유지 | `mno`, `attractionNo` |
| 목록 | 복수형, `List` 접미사 없음 | `items`, `days` |
| boolean | 필드에 `is`를 붙이지 않음 | `available`, `submitted`, `hasTrip` |
| 사건 시각 | `~At`, 타입은 `LocalDateTime` (KST) | `createdAt`, `expiresAt` |
| 날짜 | `~Date` | `startDate` |
| 현지 시각 | `~Time` | `visitTime` |
| 단위가 있는 수 | 단위를 이름에 포함 | `stayMinutes`, `timeoutSeconds` |
| 상수 | UPPER_SNAKE_CASE | `MAX_PAGE_SIZE` |

여행 version은 쓰임에 따라 이름을 구분한다.

| 이름 | 의미 |
|---|---|
| `version` | 여행의 현재 version |
| `expectedVersion` | 클라이언트가 저장 요청에 담는 version |
| `baseVersion` | AI 대안을 만들 때 기준이 된 version |

좌표, 체류 시간, 비용처럼 값이 없을 수 있는 필드에는 primitive 타입을 쓰지 않는다.

---

## 5. DB · API · JSON

| 대상 | 규칙 | 예시 |
|---|---|---|
| 테이블 | snake_case 복수형 | `trip_members` |
| 컬럼 | snake_case | `joined_at` |
| API 경로 | 소문자 복수 명사, 하이픈 | `/api/content-types` |
| 업무 동작 경로 | 마지막에 동사 | `/api/trips/{tripId}/days/{dayId}/apply` |
| 경로 변수 | camelCase | `{tripId}` |
| JSON 필드 | camelCase | `expectedVersion` |

MyBatis의 snake_case 자동 변환을 켠다.

```yaml
mybatis:
  configuration:
    map-underscore-to-camel-case: true
```

오류 코드는 기존 `ResCode` 체계(영문 1자와 숫자 3자, 예: `T007`)를 이어 쓴다. 새 코드는 설계 산출물 3.4절에 먼저 추가한다.

SQL 값은 `#{}`로만 바인딩하고 `${}`는 쓰지 않는다.

---

## 6. 패키지 구조

저장소는 하나로 쓰고 `backend/`(Spring Boot), `frontend/`(Vue), `docs/`(산출물), `scripts/`(운영 스크립트)로 나눈다. 백엔드는 구현·운영 산출물 2.2절의 계층 구조를 따른다. 기본 패키지는 `com.ssafy.tastesync`다.

```text
backend/src/main/java/com/ssafy/tastesync/
├─ TastesyncApplication.java
├─ config/            SecurityConfig, *Properties, LocalUploadConfig 등 설정
├─ security/          JwtTokenProvider, JwtAuthenticationFilter, SecurityErrorHandler, LoginMember
├─ common/            ApiResponse, PageResponse, ResCode, BusinessException, GlobalExceptionHandler
├─ restcontroller/    *Controller
└─ model/
   ├─ dto/            테이블 DTO, DAO 조회 결과(*Row)
   │  ├─ enums/       enum (TripRole, InterestTag …)
   │  ├─ request/     *Request (HTTP 요청 본문)
   │  └─ response/    *Response, 공유 값 객체 (ScheduleItem, ValidationResult …)
   ├─ dao/            *Dao (MyBatis @Mapper)
   └─ service/        Service 인터페이스, Basic 구현, Assembler, TripAccessService 등
      ├─ ai/          AiGateway, ExternalAiGateway, FakeAiGateway, CandidateSelector, AiCallLimiter
      │  └─ dto/      AI 송수신 객체
      ├─ route/       자동차 길찾기와 방문 순서 (RouteGateway, KakaoRouteGateway, FakeRouteGateway, TravelTimes, RoutePlanner, RouteOptimizer)
      ├─ validation/  *Rule, ValidationService (DB 접근 없음)
      ├─ file/        FileStorage, LocalFileStorage
      ├─ sync/        관광지 동기화 (AttractionSyncService, AttractionSyncWriter, TagClassifier, AttractionSyncScheduler)
      └─ tourapi/     관광공사 API 호출 (TourApiClient, KtoTourApiClient, FakeTourApiClient)

backend/src/main/resources/
├─ application.yml, application-local.yml, application-prod.yml
├─ mapper/            *Mapper.xml (DAO와 1:1)
└─ db/                schema.sql (테이블과 데이터 전체), ERD.mwb, ERD.png
```

패키지 사이의 호출 방향은 다음을 지킨다. 어기는 import는 코드 리뷰에서 거절한다.

| 패키지 | 호출할 수 있는 대상 | 호출하면 안 되는 대상 |
|---|---|---|
| `restcontroller` | `model/service`의 인터페이스, dto | dao, `Basic*Service` 구현 클래스 |
| `model/service` | dao, 다른 기능의 Service 인터페이스, `service/ai`·`file`·`validation`·`route` | restcontroller |
| `service/validation` | dto (`ScheduleItem`, `ValidationResult` 등), `service/route`의 `TravelTimes` | dao, 다른 Service (DB 접근 금지) |
| `service/route` | dto, `config`의 `RouteProperties`·`ValidationProperties` | dao, 다른 Service |
| `service/ai` | `service/ai/dto`, `config.AiProperties` | dao (`CandidateSelector`만 읽기 허용) |
| `service/sync` | dao, `service/tourapi` | 다른 기능의 Service |
| `service/tourapi` | dto, `config.TourApiProperties` | dao, 업무 Service |
| `model/dao` | dto | service, restcontroller |
| `security`, `common` | dto, config | 업무 Service, dao |

- A·B 공용 클래스(`ScheduleItem`, `ValidationResult` 등)는 `model/dto/response`에 두고, 바꾸기 전에 상대에게 알린다.

---

## 7. 예외 처리

- 실패는 `throw new BusinessException(ResCode.T007)`처럼 `ResCode`로만 던진다. 추가 정보가 필요하면 `detail`에 담는다.
- Controller와 Service에서 try-catch로 실패 응답을 직접 만들지 않는다. `GlobalExceptionHandler`가 `ResCode`의 HTTP 상태와 `data.msg`로 응답한다.
- 외부 라이브러리 예외는 발생한 곳에서 잡아 `BusinessException`으로 바꾼다. (AI 시간 초과 → `ExternalAiGateway`에서 `I003`)
- 요청 값 형식 검사는 `@Valid`로 하고, 실패하면 `C001`이다.
- 예상하지 못한 예외는 잡지 않고 그대로 두어 `C999`로 응답되게 한다.

---

## 8. 프론트엔드

```text
frontend/src/
├─ main.js, App.vue
├─ api/             http.js, {범위}.js (auth, trip, schedule, invite, post, attraction, preference, aiPlan, attractionSync)
├─ router/          index.js (경로와 로그인 가드)
├─ stores/          {대상}.js (auth)
├─ views/           *View.vue (라우터에 연결되는 화면 S01~S09, S09는 관리자 관광지 동기화)
├─ components/      {범위}/ 아래에 화면 일부 (common, trip, post, preference, validation, aiplan)
├─ composables/     재사용 로직 (useKakaoMap.js)
└─ utils/           형식 변환, 화면 공통 값, 임시 보관 (format.js, tripPolicy.js, draft.js 등)
```

- 서버 호출은 `api/{범위}.js`에만 둔다. 함수 이름은 백엔드 Controller 메서드와 같게 쓴다. (`api/trip.js`의 `getDetail(tripId)`)
- axios 인스턴스는 `api/http.js` 하나만 쓴다. 토큰 헤더, 401(로그인 화면 이동), 409 T007(`ConflictNotice`로 최신 일정 다시 불러오기 안내) 처리는 이 파일의 인터셉터에서만 한다. A005, M001, T008처럼 화면이 직접 안내하는 코드는 그대로 넘긴다.
- 다른 담당의 컴포넌트를 화면에 넣을 때는 props와 이벤트 이름을 먼저 정한다.
- Pinia store 이름은 `use + 대상 + Store`로 쓴다. (`useAuthStore`)
- 컴포넌트 이름은 PascalCase, props와 변수는 camelCase로 쓴다.
