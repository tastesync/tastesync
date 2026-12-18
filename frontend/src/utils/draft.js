/**
 * 로그인이 만료된 채 저장하다 401 이 나면, 보내려던 편집 값을 sessionStorage 에 잠시 보관한다. (노션 공통 규칙 · 인증)
 * - http.js 가 saveDraft 로 넣고, 다시 로그인한 뒤 그 화면(S03, S08)이 takeDraft 로 꺼내 입력칸을 채운다.
 * - 여행 편집(/trips/...)과 게시글 작성·수정(/posts...) 요청만 보관한다. 비밀번호가 담길 수 있는 회원·인증 요청은 보관하지 않는다.
 * - 게시글의 사진 파일은 보관할 수 없어 글자 값만 남는다. 화면(S08)이 다시 골라달라고 안내한다.
 * - 한 번에 하나만 둔다. 탭을 닫으면 sessionStorage 와 함께 사라진다.
 */
const KEY = 'tastesync:draft'

/** 보관 대상인지. 여행은 조회(GET)가 아닌 요청, 게시글은 입력값이 있는 작성·수정만. */
export function isDraftable(config) {
  const method = (config?.method ?? 'get').toLowerCase()
  const url = typeof config?.url === 'string' ? config.url : ''
  if (url.startsWith('/posts')) return method === 'post' || method === 'put'
  return method !== 'get' && url.startsWith('/trips')
}

/** routePath: 돌아올 화면 경로. method·url·body 는 보내려던 요청 그대로. */
export function saveDraft({ routePath, method, url, body }) {
  try {
    const draft = { routePath, method, url, body, savedAt: new Date().toISOString() }
    sessionStorage.setItem(KEY, JSON.stringify(draft))
    return true
  } catch {
    return false // 저장 공간이 없거나 막힌 브라우저. 보관하지 못했어도 로그인 이동은 그대로 한다.
  }
}

export function hasDraft() {
  return sessionStorage.getItem(KEY) !== null
}

/** routePath 화면의 보관 값을 꺼내고 지운다. 다른 화면 것이면 그대로 두고 null. */
export function takeDraft(routePath) {
  const raw = sessionStorage.getItem(KEY)
  if (!raw) return null
  try {
    const draft = JSON.parse(raw)
    if (draft.routePath !== routePath) return null
    sessionStorage.removeItem(KEY)
    return draft
  } catch {
    sessionStorage.removeItem(KEY)
    return null
  }
}
