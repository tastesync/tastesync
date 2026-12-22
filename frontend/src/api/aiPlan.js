import http from '@/api/http'

/**
 * F08 AI 대안, F11 방장 확정 (B 담당 API). S05 AI 대안 화면이 쓴다.
 * 함수 이름은 백엔드 AiPlanController 메서드와 같다. 둘 다 방장만 부를 수 있다(아니면 403 A004).
 */

/** AI 대안 대기 시간. 서버는 AI 를 최대 30초 기다리고 형식 오류면 한 번 더 부르므로 최대 약 60초 걸린다. */
const AI_PLAN_TIMEOUT_MS = 70_000

/**
 * 그 일차의 하루 일정 대안 2개. 저장하지 않는다. AI 응답을 기다리므로 최대 약 60초 걸린다.
 * start({ name, latitude, longitude })를 주면 그 근처에서 고르고, 첫 장소까지 이동 시간을 travelMinutes[0] 에 넣는다.
 * 성공하면 { baseVersion, startApplied, plans: [{ title, reason, items, totalCost, hasUnknownCost, validation,
 *   itemTags, travelMinutes }] }
 * - startApplied: 출발지 근처에서 골랐으면 true. 근처에 장소가 모자라 출발지 없이 골랐거나 start 가 없으면 false
 * - items: [{ sortOrder, attractionNo, placeName, address, latitude, longitude, visitTime('HH:mm'), stayMinutes, cost }]
 * - itemTags: { 관광지 번호: ['SEA', ...] }
 * 실패: 400 C001(출발지 값 오류), 504 I003(시간 초과), 429 I005(하루 한도), 422 I006(후보 부족), 502 I001·I002(AI 오류)
 */
export function create(tripId, dayId, start = null) {
  return http.post(`/trips/${tripId}/days/${dayId}/ai-plans`, start ? { start } : undefined, {
    timeout: AI_PLAN_TIMEOUT_MS,
  })
}

/**
 * 고른 대안으로 그 일차를 바꾼다. 장소 정보는 서버가 DB 에서 다시 채우므로 번호·시각·체류 시간만 보낸다.
 * start({ name, latitude, longitude })를 주면 그날 첫 항목(출발지)으로 함께 저장한다.
 * expectedVersion 은 대안 응답의 baseVersion 이다. 성공하면 { version, days }
 * 실패: 422 I004(검진 ERROR, body 에 검진 결과), 409 T007(그사이 일정이 바뀜)
 */
export function apply(tripId, dayId, items, expectedVersion, start = null) {
  return http.post(`/trips/${tripId}/days/${dayId}/apply`, {
    expectedVersion,
    items: items.map(({ attractionNo, visitTime, stayMinutes }) => ({ attractionNo, visitTime, stayMinutes })),
    start,
  })
}
