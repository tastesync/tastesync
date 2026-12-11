<script setup>
import { watch } from 'vue'
import { RouterView, useRoute } from 'vue-router'

import AppHeader from '@/components/common/AppHeader.vue'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const route = useRoute()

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
  <!-- 자기 상단 바가 있는 화면(여행방 만들기 등)은 meta.ownHeader 로 공통 헤더를 숨긴다. -->
  <AppHeader v-if="!route.meta.ownHeader" />
  <RouterView />
</template>
