import http from '@/api/http'

/** F03 여행 관리. 함수 이름은 백엔드 TripController 메서드와 같다. */

/** 만든 회원이 방장이 된다. 성공하면 { tripId } */
export function create({ title, startDate, endDate, sidoCode, budget }) {
  return http.post('/trips', { title, startDate, endDate, sidoCode, budget })
}

/** 만든 여행과 참여한 여행, 최신순 */
export function getMyTrips() {
  return http.get('/trips')
}

/** 참여자만. version, 내 역할, 참여자, 일차별 일정 */
export function getDetail(tripId) {
  return http.get(`/trips/${tripId}`)
}

/** 방장만. 제목·예산만 바꾼다. 성공하면 새 version 이 들어 있다. version 이 다르면 409 T007 */
export function update(tripId, { title, budget, expectedVersion }) {
  return http.put(`/trips/${tripId}`, { title, budget, expectedVersion })
}

/** 방장만. JS 에서 delete 는 함수 이름으로 못 써서 Controller 도 deleteTrip 으로 맞췄다. */
export function deleteTrip(tripId, expectedVersion) {
  return http.delete(`/trips/${tripId}`, { params: { expectedVersion } })
}
