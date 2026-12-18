import http from '@/api/http'

/**
 * F02 관광지 조회 (B 담당 API). S03 관광지 검색 패널이 쓴다.
 * 함수 이름은 백엔드 Controller 메서드와 같다
 * (search·getDetail: AttractionController, getSidos·getContentTypes: RegionController, getTags: PreferenceController).
 */

/**
 * 시도는 필수다. keyword·contentTypeId 는 없으면 뺀다. 페이지는 1부터, size 는 최대 50.
 * 성공하면 { items: [{ attractionNo, title, address, latitude, longitude, firstImage1 }], page, size, totalCount }
 */
export function search({ sidoCode, keyword, contentTypeId, page = 1, size = 20 }) {
  return http.get('/attractions', {
    params: { sidoCode, keyword: keyword || undefined, contentTypeId: contentTypeId || undefined, page, size },
  })
}

/**
 * 없는 번호면 404 G001.
 * 성공하면 { attractionNo, title, address, latitude, longitude, firstImage1, overview,
 *           interestTags, defaultStayMinutes, estimatedCost } (체류·비용은 시범 지역 밖이면 null)
 */
export function getDetail(attractionNo) {
  return http.get(`/attractions/${attractionNo}`)
}

/** 시도 목록 [{ sidoCode, sidoName }]. S09 관리자 동기화가 쓴다. */
export function getSidos() {
  return http.get('/regions/sidos')
}

/** 관광지 유형 목록 [{ contentTypeId, contentTypeName }] */
export function getContentTypes() {
  return http.get('/content-types')
}

/** 관심 분야 9개 [{ code, label }] */
export function getTags() {
  return http.get('/interest-tags')
}
