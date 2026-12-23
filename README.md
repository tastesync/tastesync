# 취향합 (tastesync)

**동행자들의 취향을 모아 AI가 하루 일정 2개를 제안하고, 방장이 하나를 골라 확정하는 여행 일정 서비스**

| 항목 | 내용 |
|---|---|
| 기간 | 2026.12.10 ~ 2026.12.23 |
| 규모 | 기능 13개 · API 36개 · 테이블 14개 |
| 시범 지역 | 제주 |

> 여행 생성 → 초대 코드로 참여 → 관심 분야 입력 → **AI 대안 2개 생성 → 일정 검진 → 방장 확정** → 게시판 공유

[주요 기능](#주요-기능) · [화면](#화면) · [산출물](#산출물) · [데이터셋](#데이터셋) · [일정](#일정) · [실행 방법](#실행-방법)

## 주요 기능

| 구분 | 기능 | 내용 |
|---|---|---|
| **핵심** | AI 일정 추천 | 동행자 관심 분야로 후보를 고르고, AI가 장소를 고르면 서버가 순서와 시각을 배치 |
| **핵심** | 일정 검진 | 시간 겹침, 이동 시간 부족 등 규칙 4개로 검사. 오류가 있는 대안은 확정 불가 |
| **핵심** | 함께 편집 | 초대 코드로 최대 6명 참여. 동시에 수정하면 먼저 저장된 일정을 보호 |
| 기본 | 여행·일정 관리 | 여행 생성·수정·삭제, 관광지 검색, 일정 추가·순서 변경, 카카오맵 표시 |
| 기본 | 회원 | 가입, 로그인(JWT), 정보 수정, 탈퇴 |
| 기본 | 게시판 | 글과 사진, 여행 일정 공유 |
| 관리자 | 관광지 동기화 | 한국관광공사 API로 관광지 갱신, 매일 04시 자동 실행 |

## 화면

화면 명세서에서 고른 대표 화면입니다.

| 내 여행 | 여행 작업 |
|---|---|
| ![내 여행 목록](docs/images/screen-02-my-trips.png) | ![일정 편집과 관광지 검색](docs/images/screen-03-trip-workspace.png) |
| **일정 지도** | **AI 대안 비교** |
| ![일차별 지도](docs/images/screen-03-trip-map.png) | ![AI 대안 2개 비교](docs/images/screen-05-ai-plans.png) |
| **참여자·초대 코드** | **관심 분야 고르기** |
| ![참여자와 초대 코드](docs/images/screen-04-members.png) | ![관심 분야 고르기](docs/images/screen-04-preference.png) |
| **게시판** | **관광지 동기화(관리자)** |
| ![게시판 목록](docs/images/screen-07-posts.png) | ![관광지 동기화](docs/images/screen-09-admin-sync.png) |

## 산출물

| 산출물 | 위치 |
|---|---|
| 요구사항 정의서 | [docs/요구사항정의서.md](docs/요구사항정의서.md) |
| 유스케이스 | [다이어그램](docs/images/usecase.png) · [분석 산출물](docs/취향합_분석산출물.docx) |
| 클래스 다이어그램 | [도메인 클래스](docs/images/class-diagram.png) · [설계 산출물](docs/취향합_설계산출물.docx) |
| ERD | [이미지](backend/src/main/resources/db/ERD.png) · [Workbench 파일](backend/src/main/resources/db/ERD.mwb) |
| DB 스키마 | [schema.sql](backend/src/main/resources/db/schema.sql) |
| 화면 설계서 | [화면 명세서 v4](docs/취향합_화면명세서_v4.html) (내려받아 브라우저로 열기) |
| 구현·운영 | [구현·운영 산출물](docs/취향합_구현운영산출물.docx) |
| 소스 | [backend](backend) · [frontend](frontend) |

<details>
<summary><b>ERD 보기</b></summary>

![ERD](backend/src/main/resources/db/ERD.png)

</details>

<details>
<summary><b>클래스 다이어그램 보기</b></summary>

![도메인 클래스 다이어그램](docs/images/class-diagram.png)

</details>

<details>
<summary><b>유스케이스 다이어그램 보기</b></summary>

![유스케이스 다이어그램](docs/images/usecase.png)

</details>

## 데이터셋

| 데이터 | 출처 | 사용 |
|---|---|---|
| 관광지 50,861건 (제주 2,323건) | SSAFY 제공 `ssafy_trip` 덤프 | 관광지 검색, AI 추천 후보 |
| 관광지 분류·변경 정보 | 한국관광공사 국문 관광정보 서비스 (KorService2) | 관심 분야 태그 분류, 동기화 |

관광지 데이터는 `schema.sql`에 들어 있습니다. 구군 코드가 빈 54건은 뺐습니다.

## 일정

커밋 기록을 기준으로 정리했습니다.

| 작업 | 12/10~11 | 12/12~13 | 12/14~15 | 12/16~18 | 12/19~21 | 12/22~23 |
|---|:-:|:-:|:-:|:-:|:-:|:-:|
| 설계·DB | ■ | ■ | | | | |
| 회원 | ■ | | | | ■ | |
| 여행·일정 편집 | ■ | ■ | ■ | | | ■ |
| 관광지 조회·지도 | | | ■ | | | |
| 관심 분야·초대 | | | ■ | ■ | ■ | |
| AI 추천·검진·확정 | | | ■ | ■ | ■ | ■ |
| 게시판·동기화 | | | | ■ | | |
| 산출물 정리 | | | | | | ■ |

## 기술 스택과 담당

| 구분 | 기술 |
|---|---|
| 백엔드 | Java 21, Spring Boot 4.1, MyBatis, MySQL 8, JWT |
| 프론트엔드 | Vue 3, Vite, Pinia, Vue Router, axios |
| 외부 연동 | SSAFY GMS(AI), 카카오맵, 카카오모빌리티 길찾기, 한국관광공사 API |

| 팀원 | 담당 |
|---|---|
| [soyeong03](https://github.com/soyeong03) | 회원, 여행·일정 편집, 지도, 초대·참여, 버전 충돌, 게시판 |
| [lagocode](https://github.com/lagocode) | DB, 관광지 조회·동기화, 관심 분야, AI 대안, 일정 검진, 방장 확정 |

## 실행 방법

JDK 21, Node.js 24, MySQL 8.0이 필요합니다.

**1. 환경 변수와 DB**

```bash
cp .env.example .env    # DB_USERNAME, DB_PASSWORD, JWT_SECRET(32바이트 이상) 채우기
mysql -u root -p --default-character-set=utf8mb4 < backend/src/main/resources/db/schema.sql
```

> **주의:** `schema.sql`은 `ssafy_trip`과 `tastesync`의 기존 테이블을 지우고 다시 만듭니다. 회원·여행·게시글도 지워집니다.

**2. 백엔드** — http://localhost:8080 ([Swagger](http://localhost:8080/swagger-ui.html))

```bash
cd backend
./mvnw spring-boot:run
```

**3. 프론트엔드** — http://localhost:5173

```bash
cd frontend
cp .env.example .env.local    # VITE_KAKAO_MAP_KEY 채우기
npm install
npm run dev
```

외부 API 키가 없어도 실행됩니다. `.env`에서 아래 값을 빈칸으로 둡니다.

| 키 | 비워 두면 |
|---|---|
| `AI_API_KEY` | 정해진 예시 대안을 사용 |
| `KAKAO_REST_API_KEY` | 이동 시간을 직선거리로 추정 |
| `TOUR_API_KEY` | 가짜 응답을 사용 (`.env.example`에 적힌 `<Decoding 키>`는 지우기) |

테스트는 `backend`에서 `./mvnw test`, 배포는 구현·운영 산출물 6장, 코드 규칙은 [CONVENTION.md](CONVENTION.md)를 봅니다.

<details>
<summary><b>API 공통 규칙</b></summary>

- 응답: `{ result, resCode, data: { msg, body } }`. 성공은 200, 실패는 `ResCode`에 정한 HTTP 상태
- 인증: `Authorization: Bearer <token>`
- 시각: 모두 KST(Asia/Seoul)

</details>
