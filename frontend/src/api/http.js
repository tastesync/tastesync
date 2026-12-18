import axios from 'axios'

import router from '@/router'
import { useAuthStore } from '@/stores/auth'
import { isDraftable, saveDraft } from '@/utils/draft'

/**
 * 서버 호출은 이 인스턴스만 쓴다. (기능별 api/{범위}.js 가 import 해서 쓴다)
 * - 성공: 응답 본문의 data.body 를 그대로 돌려준다.
 * - 실패: { status, resCode, msg, body } 형태로 reject 한다.
 * - 401(A001~A003): 토큰을 지우고 로그인 화면으로 보낸다. 토큰이 있었으면(만료) expired=1 을 붙여
 *   로그인 화면이 만료 배너(S01-b)를 띄운다. 만료로 여행 편집이나 게시글 저장이 실패했으면 보내려던 값을
 *   sessionStorage 에 보관한다(utils/draft.js). 로그인 실패(A005)는 화면이 직접 안내한다.
 * - 409(T007): CONFLICT_EVENT 를 보낸다. ConflictNotice 가 받아 "최신 일정 다시 불러오기" 를 띄운다.
 * - 그 밖의 코드(M001, T008 등)는 그대로 넘겨 화면이 안내한다.
 */
export const CONFLICT_EVENT = 'tastesync:version-conflict'

const SESSION_EXPIRED_CODES = ['A001', 'A002', 'A003']

const http = axios.create({
  baseURL: '/api',
  timeout: 40_000, // AI 대안 응답 대기(30초)보다 길게
})

http.interceptors.request.use((config) => {
  const auth = useAuthStore()
  if (auth.accessToken) {
    config.headers.Authorization = `Bearer ${auth.accessToken}`
  }
  return config
})

http.interceptors.response.use(
  (response) => response.data?.data?.body,
  (error) => {
    const status = error.response?.status
    const payload = error.response?.data
    const failure = {
      status,
      resCode: payload?.resCode ?? 'C999',
      msg: payload?.data?.msg ?? '서버에 연결하지 못했습니다.',
      body: payload?.data?.body ?? null,
    }

    if (status === 401 && SESSION_EXPIRED_CODES.includes(failure.resCode)) {
      const auth = useAuthStore()
      const hadToken = Boolean(auth.accessToken)
      auth.clear()
      const current = router.currentRoute.value
      if (hadToken && isDraftable(error.config)) {
        saveDraft({
          routePath: current.fullPath,
          method: error.config.method,
          url: error.config.url,
          body: parseBody(error.config.data),
        })
      }
      if (current.path !== '/login') {
        const query = { redirect: current.fullPath }
        if (hadToken) query.expired = '1'
        router.push({ path: '/login', query })
      }
    } else if (status === 409 && failure.resCode === 'T007') {
      window.dispatchEvent(new CustomEvent(CONFLICT_EVENT, { detail: failure }))
    }

    return Promise.reject(failure)
  },
)

/** axios 가 보낸 본문(JSON 문자열)을 객체로 되돌려 보관한다. 폼(게시글)은 파일을 빼고 글자 값만 남긴다. */
function parseBody(data) {
  if (data instanceof FormData) {
    return Object.fromEntries([...data.entries()].filter(([, value]) => typeof value === 'string'))
  }
  if (typeof data !== 'string') return data ?? null
  try {
    return JSON.parse(data)
  } catch {
    return null
  }
}

export default http
