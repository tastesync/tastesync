<script setup>
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
</script>

<!-- F03 전까지 쓰는 임시 홈. 내 여행(S02)이 생기면 라우터에서 / 를 /trips 로 돌리고 이 파일은 지운다. -->
<template>
  <main class="home">
    <h1>취향합</h1>
    <p v-if="auth.member">{{ auth.member.name }}님, 환영합니다.</p>
    <p class="sub">내 여행 화면은 준비 중입니다.</p>
  </main>
</template>

<style scoped>
.home {
  max-width: 720px;
  margin: 64px auto;
  padding: 0 16px;
}
.sub {
  color: #666;
}
</style>
