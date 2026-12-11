/**
 * 여행 정책 수치. 서버 application.yml 의 trip.policy 와 같은 값을 쓴다. 서버 값을 바꾸면 여기도 바꾼다.
 * 화면 안내용이고, 실제 검사는 서버가 한다.
 */
export const MAX_MEMBERS = 6
export const MAX_TRIP_DAYS = 10

/** 여행지. 시범 지역 제주만 고를 수 있다. (화면 명세서 02 · 여행방 만들기) */
export const REGIONS = [
  { sidoCode: 39, name: '제주', ready: true },
  { sidoCode: null, name: '부산', ready: false },
  { sidoCode: null, name: '강릉', ready: false },
]

export const ROLE_LABELS = { OWNER: '방장', MEMBER: '동행자' }
