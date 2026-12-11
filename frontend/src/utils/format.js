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
