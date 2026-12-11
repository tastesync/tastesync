<script setup>
import AppLogo from '@/components/common/AppLogo.vue'

/**
 * 로그인·회원가입 화면의 틀 (화면 명세서 v3 S01). 회색 바탕, 로고만 있는 상단 바, 가운데 흰 카드.
 * 카드 위에 안내 배너를 띄우려면 banner 슬롯을 쓴다. (S01-b 로그인 만료)
 */
</script>

<template>
  <div class="auth-layout">
    <header class="bar"><AppLogo /></header>
    <main class="center">
      <slot name="banner" />
      <section class="auth-card">
        <slot />
      </section>
    </main>
  </div>
</template>

<style scoped>
.auth-layout {
  display: flex;
  flex-direction: column;
  min-height: 100vh;
  background: var(--surface-soft);
}
.bar {
  display: flex;
  align-items: center;
  height: 72px;
  padding: 0 40px;
}
.center {
  display: flex;
  flex: 1;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 20px;
  padding: 24px 16px 72px;
}
.auth-card {
  display: flex;
  flex-direction: column;
  gap: 20px;
  width: 100%;
  max-width: 440px;
  padding: 40px;
  border-radius: 28px;
  background: var(--surface);
}
</style>
