-- =====================================================================
-- 시범 지역(제주, sido_code 39) 데이터 (F02, 담당 B, 2일차)
-- 제주 관광지 전부에 관심 분야 태그, 기본 체류 시간, 1인 추정 비용을 채운다.
--
-- 실행 순서: schema.sql → 관광지 옮기기(data-attractions.sql) → data-tag-mappings.sql → 이 파일
-- 다시 실행해도 같은 결과가 되도록 먼저 제주 행의 시범 값을 비운다.
--
-- 규칙 (명세서 F02)
--   1. 체류 시간·비용: 관광지 90분·0원, 문화시설 90분·5,000원, 레포츠 120분·30,000원,
--      쇼핑 60분·0원, 음식점 60분·15,000원, 카페 50분·7,000원
--   2. 숙박(32)·축제공연행사(15)·여행코스(25)는 태그·체류 시간·비용을 넣지 않는다 (AI 후보 제외)
--   3. 태그: 관광공사 분류 코드(lcls_systm1~3)가 있으면 대응표로 기본 태그를 정하고,
--      없으면 유형과 이름 키워드 규칙으로 정한다. 이름 키워드로 태그를 더 붙인다 (최대 3개)
--   4. tag_source = 'MANUAL' 로 넣어 F14 동기화가 덮어쓰지 않게 한다
--
-- 카페는 덤프에 따로 유형이 없어 음식점(39) 중 이름 키워드로 가린다.
-- =====================================================================
SET NAMES utf8mb4;
USE `tastesync`;

-- ---------------------------------------------------------------------
-- 0. 관광공사 분류 코드 (자동 생성 구간)
--    TOUR_API_KEY 를 받은 뒤 `python3 .specify/tourapi/tourapi.py jeju-lcls` 로 채운다.
--    비어 있으면 3단계의 이름 규칙만으로 태그를 정한다.
-- ---------------------------------------------------------------------
-- >>> AUTO-GENERATED: jeju-lcls BEGIN
-- (아직 생성하지 않음)
-- <<< AUTO-GENERATED: jeju-lcls END

-- ---------------------------------------------------------------------
-- 1. 제주 시범 값 초기화
-- ---------------------------------------------------------------------
UPDATE `attractions`
   SET `interest_tags` = NULL, `tag_source` = NULL, `default_stay_minutes` = NULL, `estimated_cost` = NULL
 WHERE `sido_code` = 39;

-- ---------------------------------------------------------------------
-- 2. 유형별 체류 시간·비용
-- ---------------------------------------------------------------------
UPDATE `attractions`
   SET `default_stay_minutes` = CASE `content_type_id`
         WHEN 12 THEN 90 WHEN 14 THEN 90 WHEN 28 THEN 120 WHEN 38 THEN 60 WHEN 39 THEN 60 END,
       `estimated_cost` = CASE `content_type_id`
         WHEN 12 THEN 0 WHEN 14 THEN 5000 WHEN 28 THEN 30000 WHEN 38 THEN 0 WHEN 39 THEN 15000 END
 WHERE `sido_code` = 39 AND `content_type_id` IN (12, 14, 28, 38, 39);

-- 카페 (음식점 중 이름 키워드)
UPDATE `attractions`
   SET `default_stay_minutes` = 50, `estimated_cost` = 7000, `interest_tags` = 'CAFE'
 WHERE `sido_code` = 39 AND `content_type_id` = 39
   AND `title` REGEXP '카페|까페|커피|cafe|coffee|베이커리|제과|빵|찻집|다방|티하우스|티룸|디저트|브런치';

-- ---------------------------------------------------------------------
-- 3. 기본 태그
-- ---------------------------------------------------------------------
-- 3-1. 분류 코드가 있으면 대응표에서 3단계 → 2단계 → 1단계 순으로 처음 맞는 태그
UPDATE `attractions` a
   SET a.`interest_tags` = COALESCE(
         (SELECT m.`interest_tag` FROM `interest_tag_mappings` m WHERE m.`lcls_code` = a.`lcls_systm3`),
         (SELECT m.`interest_tag` FROM `interest_tag_mappings` m WHERE m.`lcls_code` = a.`lcls_systm2`),
         (SELECT m.`interest_tag` FROM `interest_tag_mappings` m WHERE m.`lcls_code` = a.`lcls_systm1`))
 WHERE a.`sido_code` = 39 AND a.`content_type_id` IN (12, 14, 28, 38, 39) AND a.`interest_tags` IS NULL;

-- 3-2. 분류 코드로 정하지 못한 관광지(12): 이름 키워드, 없으면 자연
UPDATE `attractions`
   SET `interest_tags` = CASE
         WHEN `title` REGEXP '해수욕장|해변|해안|바다|포구|등대|해녀|섬|우도|마라도|가파도|비양도|차귀도' THEN 'SEA'
         WHEN `title` REGEXP '유적|유허|사적|성지|향교|읍성|진성|봉수|연대|4[.·]3|민속|역사|고택|생가|추사|관덕정|삼성혈|항몽|절터|사지|사찰|사$' THEN 'HISTORY'
         WHEN `title` REGEXP '미술관|박물관|갤러리|뮤지엄|아트|예술|공연|극장|전시|문화' THEN 'CULTURE_ART'
         WHEN `title` REGEXP '체험|승마|레일바이크|카트|짚라인|미로|테마파크' THEN 'LEPORTS'
         WHEN `title` REGEXP '야경|야시장|야간|별빛|불빛|천문대|별자리' THEN 'NIGHT_VIEW'
         WHEN `title` REGEXP '시장|아울렛|면세|쇼핑|오일장' THEN 'SHOPPING'
         ELSE 'NATURE' END
 WHERE `sido_code` = 39 AND `content_type_id` = 12 AND `interest_tags` IS NULL;

-- 3-3. 나머지 유형은 유형 기본 태그
UPDATE `attractions`
   SET `interest_tags` = CASE `content_type_id`
         WHEN 14 THEN 'CULTURE_ART' WHEN 28 THEN 'LEPORTS' WHEN 38 THEN 'SHOPPING' WHEN 39 THEN 'RESTAURANT' END
 WHERE `sido_code` = 39 AND `content_type_id` IN (14, 28, 38, 39) AND `interest_tags` IS NULL;

-- 문화시설 중 역사 성격이 뚜렷한 곳
UPDATE `attractions`
   SET `interest_tags` = 'HISTORY'
 WHERE `sido_code` = 39 AND `content_type_id` = 14 AND `interest_tags` = 'CULTURE_ART'
   AND `title` REGEXP '4[.·]3|역사|민속|기념관|유적|향교|추사|항몽';

-- ---------------------------------------------------------------------
-- 4. 이름 키워드로 태그 더하기 (음식점·카페 제외, 최대 3개, 중복 없음)
--    조건 공통: 아직 그 태그가 없고, 쉼표가 2개 미만(태그 2개 이하)
-- ---------------------------------------------------------------------
UPDATE `attractions` SET `interest_tags` = CONCAT(`interest_tags`, ',SEA')
 WHERE `sido_code` = 39 AND `content_type_id` IN (12, 14, 28, 38) AND `interest_tags` IS NOT NULL
   AND NOT FIND_IN_SET('SEA', `interest_tags`)
   AND CHAR_LENGTH(`interest_tags`) - CHAR_LENGTH(REPLACE(`interest_tags`, ',', '')) < 2
   AND `title` REGEXP '해수욕장|해변|해안|바다|포구|등대|해녀|섬|우도|마라도|가파도|비양도|차귀도|요트|서핑|스노클|다이빙|스쿠버|잠수함|카약|해중|수중';

UPDATE `attractions` SET `interest_tags` = CONCAT(`interest_tags`, ',NIGHT_VIEW')
 WHERE `sido_code` = 39 AND `content_type_id` IN (12, 14, 28, 38) AND `interest_tags` IS NOT NULL
   AND NOT FIND_IN_SET('NIGHT_VIEW', `interest_tags`)
   AND CHAR_LENGTH(`interest_tags`) - CHAR_LENGTH(REPLACE(`interest_tags`, ',', '')) < 2
   AND `title` REGEXP '야경|야시장|야간|별빛|불빛|천문대|별자리|전망대|루프탑';

UPDATE `attractions` SET `interest_tags` = CONCAT(`interest_tags`, ',HISTORY')
 WHERE `sido_code` = 39 AND `content_type_id` IN (12, 14) AND `interest_tags` IS NOT NULL
   AND NOT FIND_IN_SET('HISTORY', `interest_tags`)
   AND CHAR_LENGTH(`interest_tags`) - CHAR_LENGTH(REPLACE(`interest_tags`, ',', '')) < 2
   AND `title` REGEXP '유적|유허|사적|성지|향교|읍성|진성|봉수|4[.·]3|민속|역사|고택|생가|추사|관덕정|삼성혈|항몽|절터';

UPDATE `attractions` SET `interest_tags` = CONCAT(`interest_tags`, ',LEPORTS')
 WHERE `sido_code` = 39 AND `content_type_id` IN (12, 14) AND `interest_tags` IS NOT NULL
   AND NOT FIND_IN_SET('LEPORTS', `interest_tags`)
   AND CHAR_LENGTH(`interest_tags`) - CHAR_LENGTH(REPLACE(`interest_tags`, ',', '')) < 2
   AND `title` REGEXP '체험|승마|레일바이크|카트|짚라인|미로|테마파크';

UPDATE `attractions` SET `interest_tags` = CONCAT(`interest_tags`, ',NATURE')
 WHERE `sido_code` = 39 AND `content_type_id` IN (12, 28) AND `interest_tags` IS NOT NULL
   AND NOT FIND_IN_SET('NATURE', `interest_tags`)
   AND CHAR_LENGTH(`interest_tags`) - CHAR_LENGTH(REPLACE(`interest_tags`, ',', '')) < 2
   AND `title` REGEXP '오름|숲|폭포|계곡|휴양림|곶자왈|수목원|습지|정원|동굴|굴$|산$|봉$';

UPDATE `attractions` SET `interest_tags` = CONCAT(`interest_tags`, ',SHOPPING')
 WHERE `sido_code` = 39 AND `content_type_id` = 12 AND `interest_tags` IS NOT NULL
   AND NOT FIND_IN_SET('SHOPPING', `interest_tags`)
   AND CHAR_LENGTH(`interest_tags`) - CHAR_LENGTH(REPLACE(`interest_tags`, ',', '')) < 2
   AND `title` REGEXP '시장|아울렛|면세|쇼핑|오일장';

-- ---------------------------------------------------------------------
-- 5. 손 입력 표시
-- ---------------------------------------------------------------------
UPDATE `attractions` SET `tag_source` = 'MANUAL'
 WHERE `sido_code` = 39 AND `interest_tags` IS NOT NULL;

-- ---------------------------------------------------------------------
-- 확인 (기대: 제주 2,323건. 유형 12·14·28·38·39 는 태그·체류 시간·비용이 모두 있고,
--       15·25·32 는 모두 NULL)
-- ---------------------------------------------------------------------
-- SELECT content_type_id, COUNT(*) AS total, COUNT(interest_tags) AS tagged,
--        COUNT(default_stay_minutes) AS with_stay, COUNT(estimated_cost) AS with_cost
--   FROM attractions WHERE sido_code = 39 GROUP BY content_type_id;
