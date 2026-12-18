/** 초대 코드 표시·입력 도우미 (F06). 실제 검사는 서버가 한다. */

export const INVITE_CODE_LENGTH = 8

/** 입력값을 서버 형식(영문 대문자·숫자)으로 정리한다. 다른 글자는 버린다. */
export function normalizeInviteCode(value) {
  return value.toUpperCase().replace(/[^A-Z0-9]/g, '').slice(0, INVITE_CODE_LENGTH)
}

/** 만료까지 남은 시간. '23시간 12분 남음', 1분 미만은 '1분 안에 만료돼요'. 지났으면 '' */
export function formatRemaining(expiresAt, now = new Date()) {
  const minutes = Math.floor((new Date(expiresAt).getTime() - now.getTime()) / 60000)
  if (Number.isNaN(minutes) || new Date(expiresAt) <= now) return ''
  if (minutes < 1) return '1분 안에 만료돼요'
  const hours = Math.floor(minutes / 60)
  const rest = minutes % 60
  if (hours === 0) return `${rest}분 남음`
  return `${hours}시간 ${rest}분 남음`
}
