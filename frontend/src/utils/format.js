/**
 * 화면 표시용 형식 변환. 서버의 날짜는 KST 'YYYY-MM-DD' 문자열이므로 Date 로 바꾸지 않고 그대로 나눠 쓴다.
 * (new Date('2026-12-24') 는 UTC 자정으로 해석돼 시간대에 따라 하루가 밀릴 수 있다)
 */

function parts(date) {
  const [year, month, day] = date.split('-').map(Number)
  return { year, month, day }
}

/** '2026-12-24' → '12월 24일' */
export function formatMonthDay(date) {
  const { month, day } = parts(date)
  return `${month}월 ${day}일`
}

/** 시작일부터 종료일까지의 일수 (같은 날이면 1) */
export function countDays(startDate, endDate) {
  const toUtc = (date) => {
    const { year, month, day } = parts(date)
    return Date.UTC(year, month - 1, day)
  }
  return Math.round((toUtc(endDate) - toUtc(startDate)) / 86_400_000) + 1
}

/** '12월 24일 ~ 12월 26일 (3일)' */
export function formatPeriod(startDate, endDate) {
  return `${formatMonthDay(startDate)} ~ ${formatMonthDay(endDate)} (${countDays(startDate, endDate)}일)`
}

/** 같은 달이면 끝 날짜의 월을 뺀다. '3월 14일 ~ 17일', '12월 30일 ~ 1월 2일' */
export function formatPeriodShort(startDate, endDate) {
  const start = parts(startDate)
  const end = parts(endDate)
  const endLabel = start.year === end.year && start.month === end.month ? `${end.day}일` : formatMonthDay(endDate)
  return `${formatMonthDay(startDate)} ~ ${endLabel}`
}

/** 시작일·종료일이 1박 이상이면 'N박 M일', 같은 날이면 '당일치기' */
export function formatNights(startDate, endDate) {
  const days = countDays(startDate, endDate)
  return days === 1 ? '당일치기' : `${days - 1}박 ${days}일`
}

/** 400000 → '40만원', 425000 → '42.5만원', 5000 → '5,000원' */
export function formatManwon(amount) {
  if (amount == null) return ''
  if (amount < 10_000) return `${formatWon(amount)}원`
  const manwon = Math.round(amount / 1_000) / 10
  return `${manwon.toLocaleString('ko-KR')}만원`
}

/** 500000 → '500,000' */
export function formatWon(amount) {
  return amount == null ? '' : amount.toLocaleString('ko-KR')
}

/** '2026-03-15' → '3.15' */
export function formatMonthDayDot(date) {
  const { month, day } = parts(date)
  return `${month}.${day}`
}

/** '2026-03-15T10:30:00' → '2026.03.15' */
export function formatDateDot(dateTime) {
  return dateTime.slice(0, 10).replaceAll('-', '.')
}

/** 90 → '1시간 30분', 60 → '1시간', 50 → '50분' */
export function formatDuration(minutes) {
  if (minutes == null) return ''
  const hours = Math.floor(minutes / 60)
  const rest = minutes % 60
  if (hours === 0) return `${rest}분`
  return rest === 0 ? `${hours}시간` : `${hours}시간 ${rest}분`
}

/** 앞 장소에서 오는 자동차 이동 시간. 모르면(첫 항목, 좌표 없음) 빈 문자열. 예: '↓ 차로 25분' */
export function formatTravel(minutes) {
  if (minutes == null) return ''
  return minutes === 0 ? '↓ 바로 옆' : `↓ 차로 ${formatDuration(minutes)}`
}

/** 구간 이동 시간 합(분). 모르는 구간은 뺀다. */
export function sumTravel(travelMinutes) {
  return (travelMinutes ?? []).reduce((sum, minutes) => sum + (minutes ?? 0), 0)
}

/**
 * 그날 출발지(숙소, 공항)인지. AI 대안을 확정할 때 서버가 첫 항목으로 넣는다: 관광지가 아니고 시각만 있는 첫 항목.
 * 서버 검진(TimeMissingRule)과 같은 기준이다.
 */
export function isDeparture(item) {
  return item.sortOrder === 1 && item.attractionNo == null && !!item.visitTime && item.stayMinutes == null
}

/** 일정 항목 한 줄 요약. '09:30 · 1시간 30분 · 무료', 비용이 없으면 '비용 미입력' */
export function formatItemMeta(item) {
  if (isDeparture(item)) return `${item.visitTime} 출발`
  const cost = item.cost == null ? '비용 미입력' : item.cost === 0 ? '무료' : `${formatWon(item.cost)}원`
  return [item.visitTime ?? '시각 미정', item.stayMinutes != null ? formatDuration(item.stayMinutes) : null, cost]
    .filter(Boolean)
    .join(' · ')
}

/**
 * 받침에 맞는 목적격 조사. '성산일출봉' → '을', '카페' → '를'.
 * 한글로 끝나지 않으면(숫자, 영문, 괄호 등) '을(를)' 을 돌려준다.
 */
export function objectParticle(word) {
  const code = (word ?? '').charCodeAt(word.length - 1) - 0xac00
  if (Number.isNaN(code) || code < 0 || code > 11171) return '을(를)'
  return code % 28 === 0 ? '를' : '을'
}
