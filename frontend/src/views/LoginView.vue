<script setup>
import { reactive, ref } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'

import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()

const form = reactive({ email: '', password: '' })
const errorMsg = ref('')
const submitting = ref(false)

/** 로그인 뒤 갈 곳. 앱 안의 경로(/로 시작, //는 제외)만 받고, 없으면 홈으로 간다. */
function nextPath() {
  const redirect = route.query.redirect
  const valid =
    typeof redirect === 'string' &&
    redirect.startsWith('/') &&
    !redirect.startsWith('//') &&
    !redirect.startsWith('/login')
  return valid ? redirect : '/'
}

async function submitLogin() {
  errorMsg.value = ''
  submitting.value = true
  try {
    await auth.login({ email: form.email.trim(), password: form.password })
    router.push(nextPath())
  } catch (failure) {
    errorMsg.value = failure.resCode === 'C001' ? '이메일과 비밀번호를 입력하세요.' : failure.msg
  } finally {
    form.password = ''
    submitting.value = false
  }
}
</script>

<template>
  <main class="auth-page">
    <h1>로그인</h1>

    <form class="auth-card" @submit.prevent="submitLogin">
      <p v-if="route.query.signedUp" class="notice">가입했습니다. 로그인하세요.</p>
      <label>
        이메일
        <input v-model="form.email" type="email" autocomplete="email" required maxlength="100" />
      </label>
      <label>
        비밀번호
        <input v-model="form.password" type="password" autocomplete="current-password" required />
      </label>
      <p v-if="errorMsg" class="error" role="alert">{{ errorMsg }}</p>
      <button type="submit" :disabled="submitting">로그인</button>
      <p class="sub">계정이 없나요? <RouterLink to="/signup">회원가입</RouterLink></p>
    </form>
  </main>
</template>

<style scoped>
.auth-page {
  max-width: 360px;
  margin: 64px auto;
  padding: 0 16px;
}
.auth-card {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
label {
  display: flex;
  flex-direction: column;
  gap: 4px;
}
.error {
  color: #c62828;
}
.notice {
  color: #2e7d32;
}
.sub {
  font-size: 0.9em;
}
</style>
