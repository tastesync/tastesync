-- =====================================================================
-- 관광지 옮기기: 제공 덤프(ssafy_trip) → tastesync (F02, 담당 B, 2일차)
--
-- 전제: 같은 MySQL 서버에 다음 두 DB가 있다.
--   ssafy_trip : SSAFY_TRIP_Schema.sql 과 SSAFY_TRIP_Dump.sql 을 실행한 원본
--   tastesync  : schema.sql 로 만든 새 DB
-- 실행 순서: schema.sql → 이 파일 → data-tag-mappings.sql → data-pilot.sql
--
-- 규칙 (명세서 F02·데이터, 구현·운영 산출물 7.6)
--   - 원본 키를 그대로 쓴다: attractions.no → attraction_no
--   - contenttypes 39 의 이름이 '관광지'로 잘못 되어 있어 '음식점'으로 고친다
--   - 구군 코드가 빈 54건(제주 12건)은 넣지 않는다 → 전체 50,861건, 제주 2,323건
--   - 빈 문자열(대표 이미지, 소개, 주소)과 0 좌표는 NULL 로 넣는다
--   - addr1 + ' ' + addr2 를 address 로 합친다
--   - first_image2, map_level, tel, homepage 는 이번 범위에서 쓰지 않아 옮기지 않는다
--
-- 다시 실행해도 된다. 같은 키가 있으면 원본 컬럼만 갱신하고, 시범 값(태그·체류 시간·비용)과
-- 분류 코드·동기화 컬럼은 건드리지 않는다.
-- =====================================================================
SET NAMES utf8mb4;
USE `tastesync`;

-- 1. 시도
INSERT INTO `sidos` (`sido_code`, `sido_name`)
SELECT s.`sido_code`, s.`sido_name`
  FROM `ssafy_trip`.`sidos` s
    ON DUPLICATE KEY UPDATE `sido_name` = VALUES(`sido_name`);

-- 2. 구군
INSERT INTO `guguns` (`sido_code`, `gugun_code`, `gugun_name`)
SELECT g.`sido_code`, g.`gugun_code`, g.`gugun_name`
  FROM `ssafy_trip`.`guguns` g
    ON DUPLICATE KEY UPDATE `gugun_name` = VALUES(`gugun_name`);

-- 3. 관광지 유형 (39 이름 고침)
INSERT INTO `content_types` (`content_type_id`, `content_type_name`)
SELECT c.`content_type_id`,
       CASE WHEN c.`content_type_id` = 39 THEN '음식점' ELSE c.`content_type_name` END
  FROM `ssafy_trip`.`contenttypes` c
    ON DUPLICATE KEY UPDATE `content_type_name` = VALUES(`content_type_name`);

-- 4. 관광지
INSERT INTO `attractions`
       (`attraction_no`, `content_id`, `title`, `content_type_id`, `sido_code`, `gugun_code`,
        `address`, `latitude`, `longitude`, `first_image1`, `overview`)
SELECT a.`no`,
       a.`content_id`,
       TRIM(a.`title`),
       a.`content_type_id`,
       a.`area_code`,
       a.`si_gun_gu_code`,
       NULLIF(CONCAT_WS(' ', NULLIF(TRIM(a.`addr1`), ''), NULLIF(TRIM(a.`addr2`), '')), ''),
       NULLIF(a.`latitude`, 0),
       NULLIF(a.`longitude`, 0),
       NULLIF(TRIM(a.`first_image1`), ''),
       NULLIF(TRIM(a.`overview`), '')
  FROM `ssafy_trip`.`attractions` a
 WHERE a.`si_gun_gu_code` IS NOT NULL
    ON DUPLICATE KEY UPDATE
       `content_id` = VALUES(`content_id`), `title` = VALUES(`title`),
       `content_type_id` = VALUES(`content_type_id`), `sido_code` = VALUES(`sido_code`),
       `gugun_code` = VALUES(`gugun_code`), `address` = VALUES(`address`),
       `latitude` = VALUES(`latitude`), `longitude` = VALUES(`longitude`),
       `first_image1` = VALUES(`first_image1`), `overview` = VALUES(`overview`);

-- 확인 (기대: 시도 17, 구군 234, 유형 8, 관광지 50,861, 제주 2,323)
-- SELECT (SELECT COUNT(*) FROM sidos) AS sidos, (SELECT COUNT(*) FROM guguns) AS guguns,
--        (SELECT COUNT(*) FROM content_types) AS content_types,
--        (SELECT COUNT(*) FROM attractions) AS attractions,
--        (SELECT COUNT(*) FROM attractions WHERE sido_code = 39) AS jeju;
