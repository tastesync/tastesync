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

export function login({ email, password }) {
  return http.post('/auth/login', { email, password })
}

export function logout() {
  return http.post('/auth/logout')
}
