-- =====================================================================
-- 분류-태그 대응표 초안 (F14, 담당 B, 2일차)
-- 관광공사 국문 관광정보(KorService2) 분류체계 코드(lclsSystm1~3) → 관심 분야 태그(InterestTag 이름)
--
-- 상태: 초안. 대분류(1단계) 기준. A 검토 전.
--   - 대분류 코드는 lclsSystmCode2 응답으로 아직 확인하지 못했다 (TOUR_API_KEY 미수령).
--     키를 받으면 lclsSystmCode2(lclsSystmListYn=Y) 응답과 대조해 코드를 확정한다.
--   - InterestTag 이름은 설계 산출물 그림 3-20(enum)과 같다.
--     NATURE(자연), SEA(바다), HISTORY(역사·전통), CULTURE_ART(문화·예술), RESTAURANT(맛집),
--     CAFE(카페), SHOPPING(쇼핑), LEPORTS(체험·레포츠), NIGHT_VIEW(야경)
--   - 동기화는 3단계 → 2단계 → 1단계 순으로 처음 맞는 코드 하나를 쓴다.
--     바다·카페·야경은 대분류만으로 구분되지 않으므로, 2·3단계 코드를 확인한 뒤 행을 더한다.
--   - 숙박(AC), 추천코스(C01), 축제/공연/행사(EV)는 태그를 붙이지 않는다(AI 후보 제외). 행을 넣지 않는다.
--
-- schema.sql 다음에 실행한다. 다시 실행해도 같은 결과가 되도록 REPLACE를 쓴다.
-- =====================================================================
SET NAMES utf8mb4;
USE `tastesync`;

REPLACE INTO `interest_tag_mappings` (`lcls_code`, `interest_tag`) VALUES
  ('NA', 'NATURE'),      -- 자연관광
  ('HS', 'HISTORY'),     -- 역사관광
  ('VE', 'CULTURE_ART'), -- 문화관광
  ('FD', 'RESTAURANT'),  -- 음식
  ('SH', 'SHOPPING'),    -- 쇼핑
  ('EX', 'LEPORTS'),     -- 체험관광
  ('LS', 'LEPORTS');     -- 레저스포츠

-- 2·3단계 추가 후보 (코드 확인 후 위 목록에 더한다)
--   SEA        : 자연관광(NA) 중 해수욕장·해안·섬 계열 2/3단계 코드
--   CAFE       : 음식(FD) 중 카페·찻집 계열 2/3단계 코드
--   NIGHT_VIEW : 해당 분류가 없으면 대응표에 넣지 않는다. 시범 데이터의 이름 규칙(MANUAL)으로만 채운다
