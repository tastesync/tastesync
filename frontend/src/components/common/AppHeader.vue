<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'

import AppLogo from '@/components/common/AppLogo.vue'
import { useAuthStore } from '@/stores/auth'

/**
 * 모든 화면 위에 붙는 공통 헤더 (화면 명세서 v3 S02-a, S06-a).
 * 왼쪽: 로고, 내 여행·게시판 메뉴. 오른쪽: 이름을 누르면 내 정보·로그아웃 메뉴가 열린다.
 * 로그아웃은 서버 호출이 실패해도 토큰을 지운다. (stores/auth.js 의 logout)
 */
const auth = useAuthStore()
const route = useRoute()
const router = useRouter()

const menuOpen = ref(false)
const menuRoot = ref(null)

const initial = computed(() => auth.member?.name?.charAt(0) ?? '')
const isActive = (prefix) => route.path.startsWith(prefix)

async function clickLogout() {
  menuOpen.value = false
  await auth.logout().catch(() => {})
  router.push('/login')
}

// 메뉴 밖을 누르거나 다른 화면으로 가면 메뉴를 닫는다.
function closeOnOutside(event) {
  if (menuRoot.value && !menuRoot.value.contains(event.target)) menuOpen.value = false
}
watch(() => route.fullPath, () => (menuOpen.value = false))
onMounted(() => document.addEventListener('click', closeOnOutside))
onBeforeUnmount(() => document.removeEventListener('click', closeOnOutside))
</script>

<template>
  <header class="app-header">
    <div class="left">
      <AppLogo />
      <nav v-if="auth.isLoggedIn" class="menu">
        <RouterLink to="/trips" :class="{ active: isActive('/trips') }">내 여행</RouterLink>
        <!-- 게시판(S07)은 F13 에서 만든다. 그 전에는 404 화면이 보인다. -->
        <RouterLink to="/posts" :class="{ active: isActive('/posts') }">게시판</RouterLink>
      </nav>
    </div>

    <div v-if="auth.isLoggedIn" ref="menuRoot" class="account">
      <button
        type="button"
        class="account-button"
        :class="{ open: menuOpen }"
        :aria-expanded="menuOpen"
        @click="menuOpen = !menuOpen"
      >
        <span class="avatar">{{ initial }}</span>
        <span v-if="auth.member">{{ auth.member.name }}</span>
        <span v-if="menuOpen" aria-hidden="true">▾</span>
      </button>
      <div v-if="menuOpen" class="dropdown" role="menu">
        <RouterLink to="/me" role="menuitem" :class="{ current: isActive('/me') }">내 정보</RouterLink>
        <button type="button" role="menuitem" @click="clickLogout">로그아웃</button>
      </div>
    </div>
    <nav v-else class="menu">
      <RouterLink to="/login" :class="{ active: isActive('/login') }">로그인</RouterLink>
      <RouterLink to="/signup" :class="{ active: isActive('/signup') }">회원가입</RouterLink>
    </nav>
  </header>
</template>

<style scoped>
.app-header {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: 72px;
  padding: 0 40px;
  border-bottom: 1px solid var(--line);
}
.left {
  display: flex;
  align-items: center;
  gap: 40px;
}
.menu {
  display: flex;
  gap: 24px;
  font-size: 15px;
  font-weight: 600;
}
.menu a {
  color: var(--text-muted);
  text-decoration: none;
}
.menu a.active {
  color: var(--ink);
}
.account-button {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 0 12px 0 0;
  border: none;
  border-radius: var(--radius-pill);
  background: none;
  font-size: 14px;
  font-weight: 600;
  cursor: pointer;
}
.account-button.open {
  padding: 4px 14px 4px 4px;
  background: var(--surface-soft-2);
}
.avatar {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  border-radius: 50%;
  background: var(--accent-blue);
  color: #fff;
  font-size: 14px;
  font-weight: 700;
}
.account-button.open .avatar {
  width: 32px;
  height: 32px;
  font-size: 13px;
}
.dropdown {
  position: absolute;
  top: 66px;
  right: 40px;
  z-index: 10;
  display: flex;
  flex-direction: column;
  width: 180px;
  padding: 8px;
  border-radius: 16px;
  background: var(--surface);
  box-shadow: rgba(0, 0, 0, 0.15) 0 12px 32px;
}
.dropdown a,
.dropdown button {
  padding: 12px 14px;
  border: none;
  border-radius: 10px;
  background: none;
  font-size: 14px;
  font-weight: 600;
  text-align: left;
  text-decoration: none;
  cursor: pointer;
}
.dropdown a:hover,
.dropdown button:hover,
.dropdown .current {
  background: var(--surface-soft);
  font-weight: 700;
}
</style>
