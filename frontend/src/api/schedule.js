import http from '@/api/http'

/**
 * F04 일정 편집. 함수 이름은 백엔드 ScheduleController 메서드와 같다.
 * 모두 화면이 보관한 expectedVersion 을 보내고, 성공하면 { version, days } 를 받는다.
 * days 는 바뀐 일차만 들어 있다(다른 일차로 옮기면 2개). version 이 다르면 409 T007.
 *
 * item: { attractionNo, kakaoPlaceId, placeName, address, latitude, longitude, visitTime('HH:mm'), stayMinutes, cost, memo }
 */

/** 그 일차의 마지막 순서로 넣는다. */
export function create(tripId, dayId, item, expectedVersion) {
  return http.post(`/trips/${tripId}/days/${dayId}/items`, { ...item, expectedVersion })
}

/** 모든 값을 바꾼다. dayId 가 다른 일차면 그 일차 마지막으로 옮긴다. */
export function update(tripId, itemId, item, expectedVersion) {
  return http.put(`/trips/${tripId}/items/${itemId}`, { ...item, expectedVersion })
}

/** JS 에서 delete 는 함수 이름으로 못 써서 Controller 도 deleteItem 으로 맞췄다. */
export function deleteItem(tripId, itemId, expectedVersion) {
  return http.delete(`/trips/${tripId}/items/${itemId}`, { params: { expectedVersion } })
}

/** 그 일차의 모든 항목 번호를 새 순서대로 보낸다. */
export function changeOrder(tripId, dayId, itemIds, expectedVersion) {
  return http.patch(`/trips/${tripId}/days/${dayId}/items/order`, { itemIds, expectedVersion })
}
