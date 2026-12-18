import http from '@/api/http'

/**
 * F08 AI 대안, F11 방장 확정 (B 담당 API). S05 AI 대안 화면이 쓴다.
 * 함수 이름은 백엔드 AiPlanController 메서드와 같다. 둘 다 방장만 부를 수 있다(아니면 403 A004).
 */

/**
 * 그 일차의 하루 일정 대안 2개. 저장하지 않는다. AI 응답을 기다리므로 최대 30초 걸린다.
 * 성공하면 { baseVersion, plans: [{ title, reason, items, totalCost, hasUnknownCost, validation, itemTags }] }
 * - items: [{ sortOrder, attractionNo, placeName, address, latitude, longitude, visitTime('HH:mm'), stayMinutes, cost }]
 * - itemTags: { 관광지 번호: ['SEA', ...] }
 * 실패: 504 I003(시간 초과), 429 I005(하루 한도), 422 I006(후보 부족), 502 I001·I002(AI 오류)
 */
export function create(tripId, dayId) {
  return http.post(`/trips/${tripId}/days/${dayId}/ai-plans`)
}

/**
 * 고른 대안으로 그 일차를 바꾼다. 장소 정보는 서버가 DB 에서 다시 채우므로 번호·시각·체류 시간만 보낸다.
 * expectedVersion 은 대안 응답의 baseVersion 이다. 성공하면 { version, days }
 * 실패: 422 I004(검진 ERROR, body 에 검진 결과), 409 T007(그사이 일정이 바뀜)
 */
export function apply(tripId, dayId, items, expectedVersion) {
  return http.post(`/trips/${tripId}/days/${dayId}/apply`, {
    expectedVersion,
    items: items.map(({ attractionNo, visitTime, stayMinutes }) => ({ attractionNo, visitTime, stayMinutes })),
  })
}
