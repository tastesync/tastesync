<script setup>
import { RouterLink, useRouter } from 'vue-router'

import { useAuthStore } from '@/stores/auth'

/**
 * 모든 화면 위에 붙는 공통 헤더. 로그인 상태에 따라 메뉴를 바꾼다.
 * 로그아웃은 서버 호출이 실패해도 토큰을 지운다. (stores/auth.js 의 logout)
 */
const auth = useAuthStore()
const router = useRouter()

async function clickLogout() {
  await auth.logout().catch(() => {})
  router.push('/login')
}
</script>

<template>
  <header class="app-header">
    <RouterLink to="/" class="logo">취향합</RouterLink>
    <nav>
      <template v-if="auth.isLoggedIn">
        <RouterLink to="/trips">내 여행</RouterLink>
        <RouterLink v-if="auth.member" to="/me" class="name">{{ auth.member.name }}님</RouterLink>
        <button type="button" @click="clickLogout">로그아웃</button>
      </template>
      <template v-else>
        <RouterLink to="/login">로그인</RouterLink>
        <RouterLink to="/signup">회원가입</RouterLink>
      </template>
    </nav>
  </header>
</template>

<style scoped>
.app-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 12px 24px;
  border-bottom: 1px solid #e0e0e0;
}
.logo {
  font-weight: 700;
  text-decoration: none;
  color: inherit;
}
nav {
  display: flex;
  align-items: center;
  gap: 12px;
}
</style>
