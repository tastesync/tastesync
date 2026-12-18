import http from '@/api/http'

/**
 * F07 동행자 선호 (B 담당 API). 함수 이름은 백엔드 PreferenceController 메서드와 같다.
 * 지금은 S04 참여자 화면이 입력 여부를 보여 주는 데만 쓴다(getAll). 관심 분야 고르기(S04-d)는 B 가 붙인다.
 */

/** 참여자 전원의 관심 분야. [{ name, interestTags, submitted }] */
export function getAll(tripId) {
  return http.get(`/trips/${tripId}/preferences`)
}
