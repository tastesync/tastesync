import http from '@/api/http'

/**
 * F07 동행자 선호 (B 담당 API). S04 참여자 화면의 관심 분야 패널이 쓴다.
 * 함수 이름은 백엔드 PreferenceController 메서드와 같다. 태그 목록은 api/attraction.js 의 getTags 를 쓴다.
 * 관심 분야 저장은 version 을 올리지 않는다.
 */

/** 참여자 전원 [{ mno, name, interestTags: ['SEA', ...], submitted }]. 참여자만 (아니면 403 A004) */
export function getAll(tripId) {
  return http.get(`/trips/${tripId}/preferences`)
}

/** 내 관심 분야 1~3개. 목록에 없는 태그·4개 이상은 400 C001. 성공하면 { mno, name, interestTags, submitted } */
export function saveMine(tripId, interestTags) {
  return http.put(`/trips/${tripId}/preferences/me`, { interestTags })
}
