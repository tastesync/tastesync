import { computed, ref } from 'vue'
import { defineStore } from 'pinia'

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

  return { accessToken, member, isLoggedIn, setLogin, clear }
})
