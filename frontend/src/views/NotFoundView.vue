<script setup>
import { RouterLink } from 'vue-router'
</script>

<!-- 없는 경로 (화면 명세서 v3 공통 상태 · 404 페이지) -->
<template>
  <main class="not-found">
    <section class="box">
      <p class="code">404</p>
      <p class="title">찾는 페이지가 없어요</p>
      <RouterLink to="/trips" class="btn btn-primary btn-lg">내 여행으로</RouterLink>
    </section>
  </main>
</template>

<style scoped>
.not-found {
  max-width: 720px;
  margin: 64px auto;
  padding: 0 24px;
}
.box {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 16px;
  min-height: 420px;
  padding: 48px;
  border-radius: var(--radius-card);
  background: var(--surface-soft);
  text-align: center;
}
.code {
  margin: 0;
  font-size: 72px;
  font-weight: 800;
  letter-spacing: -0.04em;
  line-height: 1;
}
.title {
  margin: 0 0 8px;
  font-size: 22px;
  font-weight: 800;
  letter-spacing: -0.03em;
}
</style>
