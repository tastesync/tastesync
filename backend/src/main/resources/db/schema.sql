-- =====================================================================
-- 취향합 - 동행 취향 기반 여행 일정 추천
-- DB 스키마 v1.1 (MySQL 8.0.16 이상, utf8mb4, KST)
-- 기준: 설계 산출물 v2.0, 구현·운영 산출물 v1.1 7장
-- 새 DB에 처음 한 번 실행한다. DROP 문은 넣지 않는다.
-- v1.1: attractions에 content_id(INT NULL, UNIQUE), first_image1, overview 반영
-- 이름: DB는 tastesync 로 통일했다 (문서의 chwihyanghap 대신)
-- 관광지 데이터: 덤프(SSAFY_TRIP_Dump.sql)에서 구군 코드가 빈 54건(제주 12건)은 적재하지 않는다.
-- =====================================================================
SET NAMES utf8mb4;
SET time_zone = '+09:00';
CREATE DATABASE IF NOT EXISTS `tastesync` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE `tastesync`;

-- [수정] 회원 · 담당 A
CREATE TABLE `members` (
  `mno` BIGINT NOT NULL AUTO_INCREMENT COMMENT '회원 번호',
  `email` VARCHAR(100) NOT NULL COMMENT '로그인 아이디',
  `password_hash` VARCHAR(60) NOT NULL COMMENT 'BCrypt 해시',
  `name` VARCHAR(20) NOT NULL COMMENT '표시 이름',
  `role` VARCHAR(10) NOT NULL DEFAULT 'USER' COMMENT '전역 권한',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '가입 시각 (KST)',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정 시각',
  PRIMARY KEY (`mno`),
  UNIQUE KEY `uk_members_email` (`email`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='회원';

-- [유지] 시도 · 담당 B
CREATE TABLE `sidos` (
  `sido_code` INT NOT NULL COMMENT '시도 코드',
  `sido_name` VARCHAR(30) NOT NULL COMMENT '시도 이름',
  PRIMARY KEY (`sido_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='시도';

-- [유지] 구군 · 담당 B
CREATE TABLE `guguns` (
  `sido_code` INT NOT NULL COMMENT '시도 코드',
  `gugun_code` INT NOT NULL COMMENT '구군 코드',
  `gugun_name` VARCHAR(30) NOT NULL COMMENT '구군 이름',
  PRIMARY KEY (`sido_code`, `gugun_code`),
  CONSTRAINT `fk_guguns_sidos` FOREIGN KEY (`sido_code`) REFERENCES `sidos` (`sido_code`) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='구군';

-- [유지] 관광지 유형 · 담당 B
CREATE TABLE `content_types` (
  `content_type_id` INT NOT NULL COMMENT '유형 코드',
  `content_type_name` VARCHAR(45) NOT NULL COMMENT '유형 이름',
  PRIMARY KEY (`content_type_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='관광지 유형';

-- [수정] 관광지 · 담당 B
CREATE TABLE `attractions` (
  `attraction_no` BIGINT NOT NULL COMMENT '관광지 번호 (기존 컬럼)',
  `content_id` INT NULL COMMENT '관광공사 API 콘텐츠 ID (연동 키)',
  `title` VARCHAR(100) NOT NULL COMMENT '이름',
  `content_type_id` INT NOT NULL COMMENT '유형',
  `sido_code` INT NOT NULL COMMENT '시도',
  `gugun_code` INT NOT NULL COMMENT '구군',
  `address` VARCHAR(200) COMMENT '주소',
  `latitude` DECIMAL(20,17) COMMENT '위도',
  `longitude` DECIMAL(20,17) COMMENT '경도',
  `first_image1` VARCHAR(255) NULL COMMENT '대표 이미지 URL',
  `overview` TEXT NULL COMMENT '관광지 소개',
  `interest_tags` VARCHAR(100) COMMENT '추가. 쉼표 구분 태그. 시범 지역만',
  `default_stay_minutes` INT COMMENT '추가. 기본 체류 시간(분)',
  `estimated_cost` INT COMMENT '추가. 1인 추정 비용(원)',
  PRIMARY KEY (`attraction_no`),
  UNIQUE KEY `uk_attractions_content_id` (`content_id`),
  KEY `idx_attractions_region` (`sido_code`, `gugun_code`, `content_type_id`),
  KEY `idx_attractions_title` (`title`),
  CONSTRAINT `fk_attractions_content_types` FOREIGN KEY (`content_type_id`) REFERENCES `content_types` (`content_type_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_attractions_guguns` FOREIGN KEY (`sido_code`, `gugun_code`) REFERENCES `guguns` (`sido_code`, `gugun_code`) ON DELETE RESTRICT,
  CONSTRAINT `ck_attractions_1` CHECK (default_stay_minutes IS NULL OR default_stay_minutes > 0),
  CONSTRAINT `ck_attractions_2` CHECK (estimated_cost IS NULL OR estimated_cost >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='관광지';

-- [수정] 여행 · 담당 A
CREATE TABLE `trips` (
  `trip_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '여행 번호',
  `mno` BIGINT NOT NULL COMMENT '만든 회원 (방장)',
  `title` VARCHAR(50) NOT NULL COMMENT '제목',
  `start_date` DATE NOT NULL COMMENT '시작일',
  `end_date` DATE NOT NULL COMMENT '종료일',
  `sido_code` INT NOT NULL COMMENT '여행 지역',
  `budget` INT COMMENT '예산(원)',
  `version` BIGINT NOT NULL DEFAULT 0 COMMENT '추가. 일정 version',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '생성 시각',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정 시각',
  PRIMARY KEY (`trip_id`),
  CONSTRAINT `fk_trips_members` FOREIGN KEY (`mno`) REFERENCES `members` (`mno`) ON DELETE RESTRICT,
  CONSTRAINT `fk_trips_sidos` FOREIGN KEY (`sido_code`) REFERENCES `sidos` (`sido_code`) ON DELETE RESTRICT,
  CONSTRAINT `ck_trips_1` CHECK (start_date <= end_date),
  CONSTRAINT `ck_trips_2` CHECK (budget IS NULL OR budget >= 0),
  CONSTRAINT `ck_trips_3` CHECK (version >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='여행';

-- [유지] 여행 일차 · 담당 A
CREATE TABLE `trip_days` (
  `day_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '일차 번호',
  `trip_id` BIGINT NOT NULL COMMENT '여행',
  `day_no` INT NOT NULL COMMENT '1부터 시작',
  `date` DATE NOT NULL COMMENT '날짜',
  PRIMARY KEY (`day_id`),
  UNIQUE KEY `uk_trip_days_no` (`trip_id`, `day_no`),
  CONSTRAINT `fk_trip_days_trips` FOREIGN KEY (`trip_id`) REFERENCES `trips` (`trip_id`) ON DELETE CASCADE,
  CONSTRAINT `ck_trip_days_1` CHECK (day_no >= 1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='여행 일차';

-- [수정] 일정 항목 · 담당 A
CREATE TABLE `trip_items` (
  `item_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '항목 번호',
  `day_id` BIGINT NOT NULL COMMENT '일차',
  `attraction_no` BIGINT COMMENT '관광지. 카카오 장소면 NULL',
  `kakao_place_id` VARCHAR(20) COMMENT '카카오 장소 ID',
  `place_name` VARCHAR(100) NOT NULL COMMENT '장소명',
  `address` VARCHAR(200) COMMENT '주소',
  `latitude` DECIMAL(20,17) COMMENT '위도',
  `longitude` DECIMAL(20,17) COMMENT '경도',
  `visit_time` TIME COMMENT '방문 시각',
  `stay_minutes` INT COMMENT '추가. 체류 시간(분)',
  `cost` INT COMMENT '비용(원). NULL이면 미상',
  `memo` VARCHAR(500) COMMENT '메모 (비공개)',
  `sort_order` INT NOT NULL COMMENT '일차 안 순서, 1부터',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`item_id`),
  KEY `idx_trip_items_day_order` (`day_id`, `sort_order`),
  CONSTRAINT `fk_trip_items_trip_days` FOREIGN KEY (`day_id`) REFERENCES `trip_days` (`day_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_trip_items_attractions` FOREIGN KEY (`attraction_no`) REFERENCES `attractions` (`attraction_no`) ON DELETE SET NULL,
  CONSTRAINT `ck_trip_items_1` CHECK (stay_minutes IS NULL OR stay_minutes > 0),
  CONSTRAINT `ck_trip_items_2` CHECK (cost IS NULL OR cost >= 0),
  CONSTRAINT `ck_trip_items_3` CHECK (sort_order >= 1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='일정 항목';

-- [신규] 여행 참여자 · 담당 A
CREATE TABLE `trip_members` (
  `trip_id` BIGINT NOT NULL COMMENT '여행',
  `mno` BIGINT NOT NULL COMMENT '회원',
  `role` VARCHAR(10) NOT NULL COMMENT 'OWNER 또는 MEMBER',
  `joined_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '참여 시각',
  PRIMARY KEY (`trip_id`, `mno`),
  KEY `idx_trip_members_mno` (`mno`),
  CONSTRAINT `fk_trip_members_trips` FOREIGN KEY (`trip_id`) REFERENCES `trips` (`trip_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_trip_members_members` FOREIGN KEY (`mno`) REFERENCES `members` (`mno`) ON DELETE RESTRICT,
  CONSTRAINT `ck_trip_members_1` CHECK (role IN ('OWNER', 'MEMBER'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='여행 참여자';

-- [신규] 초대 코드 · 담당 A
CREATE TABLE `trip_invites` (
  `invite_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '초대 번호',
  `trip_id` BIGINT NOT NULL COMMENT '여행',
  `code` CHAR(8) NOT NULL COMMENT '영문 대문자·숫자 8자',
  `expires_at` DATETIME NOT NULL COMMENT '만료 시각 (발급 + 24시간)',
  `created_by` BIGINT NOT NULL COMMENT '발급한 방장',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '발급 시각',
  PRIMARY KEY (`invite_id`),
  UNIQUE KEY `uk_trip_invites_code` (`code`),
  CONSTRAINT `fk_trip_invites_trips` FOREIGN KEY (`trip_id`) REFERENCES `trips` (`trip_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_trip_invites_members` FOREIGN KEY (`created_by`) REFERENCES `members` (`mno`) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='초대 코드';

-- [신규] 동행자 선호 · 담당 B
CREATE TABLE `trip_preferences` (
  `trip_id` BIGINT NOT NULL COMMENT '여행',
  `mno` BIGINT NOT NULL COMMENT '회원',
  `interest_tags` VARCHAR(100) NOT NULL COMMENT '쉼표 구분 태그 1~3개',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '저장 시각',
  PRIMARY KEY (`trip_id`, `mno`),
  CONSTRAINT `fk_trip_preferences_trip_members` FOREIGN KEY (`trip_id`, `mno`) REFERENCES `trip_members` (`trip_id`, `mno`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='동행자 선호';

-- [수정] 게시글 · 담당 A
CREATE TABLE `posts` (
  `post_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '게시글 번호',
  `mno` BIGINT NOT NULL COMMENT '작성자',
  `title` VARCHAR(100) NOT NULL COMMENT '제목',
  `content` TEXT NOT NULL COMMENT '본문',
  `image_path` VARCHAR(255) COMMENT '사진 상대 경로 1장',
  `trip_snapshot` JSON COMMENT '공개용 일정 스냅샷',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '작성 시각',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '수정 시각',
  `deleted_at` DATETIME COMMENT '삭제 시각. NULL이면 공개',
  PRIMARY KEY (`post_id`),
  KEY `idx_posts_list` (`deleted_at`, `created_at`),
  KEY `idx_posts_title` (`title`),
  CONSTRAINT `fk_posts_members` FOREIGN KEY (`mno`) REFERENCES `members` (`mno`) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='게시글';
