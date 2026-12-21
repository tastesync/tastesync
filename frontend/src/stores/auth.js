import { computed, ref } from 'vue'
import { defineStore } from 'pinia'

import * as authApi from '@/api/auth'

const TOKEN_KEY = 'accessToken'

/**
 * 로그인 상태. 토큰은 localStorage 에 둔다. 로그아웃은 clear() 로 토큰만 지운다. (서버 무효화 없음)
 */
export const useAuthStore = defineStore('auth', () => {
  const accessToken = ref(localStorage.getItem(TOKEN_KEY))
  const member = ref(null)

  const isLoggedIn = computed(() => Boolean(accessToken.value))

  function setLogin(token, loginMember) {
    accessToken.value = token
    member.value = loginMember
    localStorage.setItem(TOKEN_KEY, token)
  }

  function clear() {
    accessToken.value = null
    member.value = null
    localStorage.removeItem(TOKEN_KEY)
  }

  /** 새로고침 뒤처럼 토큰만 있고 회원 정보가 없을 때 부른다. 토큰이 만료됐으면 http.js 가 clear() 한다. */
  async function loadMe() {
    if (!accessToken.value) return null
    member.value = await authApi.getMe()
    return member.value
  }

  async function login(credentials) {
    const result = await authApi.login(credentials)
    setLogin(result.accessToken, result.member)
    return result.member
  }

  async function logout() {
    try {
      await authApi.logout()
    } finally {
      clear()
    }
  }

  /** 탈퇴에 성공했을 때만 토큰을 지운다. 실패하면(M003, M004) 로그인 상태를 그대로 둔다. */
  async function withdraw(form) {
    await authApi.withdraw(form)
    clear()
  }

  /** 이름을 바꾸고 헤더 등에 보이는 회원 정보도 함께 바꾼다. */
  async function updateMe(form) {
    member.value = await authApi.updateMe(form)
    return member.value
  }

  return { accessToken, member, isLoggedIn, setLogin, clear, loadMe, login, logout, withdraw, updateMe }
})
