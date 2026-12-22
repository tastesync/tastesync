/**
 * AI 대안 출발지 (F08). 서버에 저장하지 않으므로 화면 사이에서는 주소 쿼리로 넘기고,
 * 여행마다 마지막으로 고른 출발지를 localStorage 에 기억해 다음 일차에 미리 채운다.
 * 출발지는 { name, address, latitude, longitude } 이다. (서버에는 name·latitude·longitude 만 보낸다)
 */
const keyOf = (tripId) => `tastesync:ai-start:${tripId}`

/** 그 여행에서 마지막으로 고른 출발지. 없거나 읽을 수 없으면 null. */
export function loadLastStart(tripId) {
  try {
    const start = JSON.parse(localStorage.getItem(keyOf(tripId)))
    return isStart(start) ? start : null
  } catch {
    return null
  }
}

export function saveLastStart(tripId, start) {
  try {
    localStorage.setItem(keyOf(tripId), JSON.stringify(start))
  } catch {
    // 저장 공간이 막힌 브라우저. 다음에 다시 고르면 된다.
  }
}

/** S05 주소 쿼리로 바꾼다. 출발지가 없으면 빈 객체. */
export function toStartQuery(start) {
  if (!start) return {}
  return { start: start.name, lat: String(start.latitude), lng: String(start.longitude) }
}

/** S05 주소 쿼리에서 출발지를 꺼낸다. 값이 빠졌거나 숫자가 아니면 null (출발지 없이 요청한다). */
export function fromStartQuery(query) {
  const start = {
    name: typeof query.start === 'string' ? query.start.trim().slice(0, 50) : '',
    latitude: Number(query.lat),
    longitude: Number(query.lng),
  }
  return isStart(start) ? start : null
}

function isStart(start) {
  return (
    !!start &&
    typeof start.name === 'string' &&
    start.name.trim() !== '' &&
    Number.isFinite(start.latitude) &&
    Number.isFinite(start.longitude)
  )
}
