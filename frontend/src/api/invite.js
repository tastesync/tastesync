import http from '@/api/http'

/** F06 초대·참여. 함수 이름은 백엔드 InviteController 메서드와 같다. 초대·참여는 version 을 바꾸지 않는다. */

/** 방장만. 새 8자 코드(24시간). 이전 코드는 바로 못 쓴다. 성공하면 { code, expiresAt, expired } */
export function issue(tripId) {
  return http.post(`/trips/${tripId}/invites`)
}

/**
 * 코드로 참여. 성공하면 { tripId, role, joinedAt, alreadyJoined } (이미 참여했으면 alreadyJoined: true)
 * 실패: 400 T006(없거나 만료·형식 오류), 409 T008(정원 초과)
 */
export function join(code) {
  return http.post('/trips/join', { code })
}
