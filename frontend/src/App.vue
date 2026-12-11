<script setup>
import { watch } from 'vue'
import { RouterView } from 'vue-router'

import AppHeader from '@/components/common/AppHeader.vue'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()

// 새로고침하면 토큰(localStorage)만 남고 회원 정보는 사라진다. 토큰이 있으면 내 정보를 다시 불러온다.
// 토큰이 만료됐으면 http.js 가 401 을 받아 토큰을 지우고 로그인 화면으로 보낸다.
watch(
  () => auth.isLoggedIn,
  (loggedIn) => {
    if (loggedIn && !auth.member) auth.loadMe().catch(() => {})
  },
  { immediate: true },
)
</script>

<template>
  <AppHeader />
  <RouterView />
</template>
