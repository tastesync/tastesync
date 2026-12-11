import http from '@/api/http'

/** F01 회원 인증. 함수 이름은 백엔드 Controller 메서드와 같다. */

export function create({ email, password, name }) {
  return http.post('/members', { email, password, name })
}

export function isEmailAvailable(email) {
  return http.get('/members/check-email', { params: { email } })
}

export function getMe() {
  return http.get('/members/me')
}

/** 이름만 바꾼다. 바뀐 회원 정보를 돌려준다. */
export function updateMe({ name }) {
  return http.patch('/members/me', { name })
}

/** 현재 비밀번호가 틀리면 M003. 성공하면 null 을 돌려준다. */
export function changePassword({ currentPassword, newPassword }) {
  return http.put('/members/me/password', { currentPassword, newPassword })
}

export function login({ email, password }) {
  return http.post('/auth/login', { email, password })
}

export function logout() {
  return http.post('/auth/logout')
}
