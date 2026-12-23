# 취향합 (tastesync)

**취향합 — 동행 취향 기반 여행 일정 추천 서비스**

동행자들의 관심 분야를 모아 AI가 하루 일정 대안 2개를 만들고, 서버가 검진한 뒤 방장이 하나를 골라 확정합니다.

| 폴더 | 내용 |
|---|---|
| `backend/` | Spring Boot 4.1 · Java 21 · MyBatis · MySQL 8 · JWT |
| `frontend/` | Vue 3 · Vite · Pinia · Vue Router · axios |
| `docs/` | 분석·설계·구현운영 산출물, 화면 명세서 (ERD는 `backend/src/main/resources/db/`) |
| `scripts/` | 운영 스크립트 (백업, 복구, 배포) |

- 시범 지역: 제주
- 기준 문서: 분석 산출물 v1.3, 설계 산출물 v2.3, 구현·운영 산출물 v1.4, 화면 명세서 v4, `CONVENTION.md`

## 준비물

- JDK 21, Node.js 24, MySQL 8.0

## 처음 한 번

```bash
cp .env.example .env          # DB_USERNAME, DB_PASSWORD, JWT_SECRET(32바이트 이상) 채우기
mysql -u root -p --default-character-set=utf8mb4 < backend/src/main/resources/db/schema.sql
```

`schema.sql` 하나로 tastesync DB의 테이블 14개와 관광지·지역·태그·제주 시범 데이터까지 만듭니다. 구군 코드가 비어 있는 관광지 54건은 넣지 않습니다.

> **주의:** `schema.sql`은 `ssafy_trip`과 `tastesync`의 기존 테이블을 지우고 다시 만듭니다. 회원·여행·게시글도 지워지므로 운영 DB에서 실행하지 않습니다.

## 백엔드 실행 (local 프로필)

```bash
cd backend
./mvnw spring-boot:run
```

- 서버: http://localhost:8080
- Swagger: http://localhost:8080/swagger-ui.html
- 헬스 체크: http://localhost:8080/actuator/health
- 테스트: `./mvnw test`
- `AI_API_KEY`를 비워 두면 FakeAiGateway를 씁니다.
- `KAKAO_REST_API_KEY`를 비워 두면 이동 시간을 직선거리로 추정합니다.
- `TOUR_API_KEY`를 비워 두면 FakeTourApiClient를 씁니다. 관광공사 API를 호출하지 않습니다.

## 프론트엔드 실행

```bash
cd frontend
cp .env.example .env.local    # VITE_KAKAO_MAP_KEY 채우기
npm install
npm run dev
```

- 화면: http://localhost:5173 (`/api`, `/uploads`는 8080으로 프록시)
- 검사: `npm run lint`, `npm run format`, `npm run build`

## 운영 배포

서버 1대에서 Docker Compose로 web(nginx), app(Spring), db(MySQL) 컨테이너를 띄웁니다. 자세한 절차는 구현·운영 산출물 6장을 따릅니다.

```bash
docker compose build
docker compose up -d
```

## 공통 규칙

- 응답 형식: `{ result, resCode, data: { msg, body } }` — 성공은 200, 실패는 `ResCode`의 HTTP 상태
- 실패는 `throw new BusinessException(ResCode.T007)` 로만 던집니다.
- 인증: `Authorization: Bearer <token>`, 컨트롤러에서 `@AuthenticationPrincipal LoginMember`
- 시각은 모두 KST(Asia/Seoul)로 저장하고 응답합니다.
- `.env`, JWT 비밀키, AI 키, DB 비밀번호는 커밋하지 않습니다.
