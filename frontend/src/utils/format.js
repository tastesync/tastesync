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

/** 오늘(브라우저 기준) 날짜 'YYYY-MM-DD' */
export function today() {
  const now = new Date()
  const pad = (n) => String(n).padStart(2, '0')
  return `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`
}

/** 500000 → '500,000' */
export function formatWon(amount) {
  return amount == null ? '' : amount.toLocaleString('ko-KR')
}
