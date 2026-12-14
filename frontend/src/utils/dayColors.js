/**
 * 일차별 색 (F05 지도). 여행은 최대 10일이라 10가지 색을 둔다.
 * 지도 선(Polyline)에도 쓰므로 CSS 변수가 아니라 색 값을 그대로 둔다. 흰 글자가 읽히는 진한 색만 쓴다.
 */
const DAY_COLORS = [
  '#18181a', // 1일차: 화면 명세서의 검정
  '#e8590c',
  '#2b8a3e',
  '#1c7ed6',
  '#ae3ec9',
  '#c2255c',
  '#0c8599',
  '#b08800',
  '#5f3dc4',
  '#6b6a66',
]

/** dayNo 는 1부터 센다. */
export function dayColor(dayNo) {
  return DAY_COLORS[(dayNo - 1) % DAY_COLORS.length]
}

/** 좌표가 있는 항목인지. 좌표가 없으면 지도에 그리지 않는다. */
export function hasCoords(item) {
  return item.latitude != null && item.longitude != null
}

/** 지도에 그릴 항목이 하나도 없을 때 보여줄 중심. 시범 지역은 제주뿐이다. */
export const DEFAULT_CENTER = { latitude: 33.38, longitude: 126.55, level: 10 }
