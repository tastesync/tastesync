<script setup>
import { reactive, ref } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'

import AuthLayout from '@/components/common/AuthLayout.vue'
import { hasDraft } from '@/utils/draft'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()

const form = reactive({ email: '', password: '' })
const errorMsg = ref('')
const submitting = ref(false)
/** 만료로 저장이 실패해 편집 값을 보관했는지. (http.js 가 보관한다) */
const draftSaved = hasDraft()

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

/** A005 는 화면 명세서 v4 문구로 바꿔 보여준다. */
function toMessage(failure) {
  return failure.resCode === 'A005' ? '이메일 또는 비밀번호가 맞지 않아요' : failure.msg
}

async function submitLogin() {
  errorMsg.value = ''
  submitting.value = true
  try {
    await auth.login({ email: form.email.trim(), password: form.password })
    router.push(nextPath())
  } catch (failure) {
    errorMsg.value = failure.resCode === 'C001' ? '이메일과 비밀번호를 입력해주세요' : toMessage(failure)
  } finally {
    form.password = ''
    submitting.value = false
  }
}
</script>

<template>
  <!-- S01-a 로그인, S01-b 로그인 만료 안내 (화면 명세서 v4) -->
  <AuthLayout>
    <template v-if="route.query.expired" #banner>
      <p class="expired" role="status">
        <span class="mark">!</span>로그인이 만료됐어요.
        {{ draftSaved ? '작성 중이던 내용은 보관했어요' : '다시 로그인해주세요' }}
      </p>
    </template>
    <template v-else-if="route.query.withdrawn" #banner>
      <p class="expired" role="status"><span class="mark">✓</span>탈퇴가 완료됐어요. 그동안 이용해주셔서 고마워요</p>
    </template>

    <h1 class="title">다시 만나서 반가워요</h1>
    <p v-if="route.query.signedUp" class="ok-msg">가입했어요. 로그인해주세요</p>

    <form class="form" @submit.prevent="submitLogin">
      <label class="field">
        <span class="field-label">이메일</span>
        <input
          v-model="form.email"
          class="field-input"
          type="email"
          autocomplete="email"
          required
          maxlength="100"
          placeholder="이메일"
        />
      </label>
      <label class="field">
        <span class="field-label">비밀번호</span>
        <input
          v-model="form.password"
          class="field-input"
          type="password"
          autocomplete="current-password"
          required
          placeholder="비밀번호"
        />
      </label>
      <p v-if="errorMsg" class="error-msg" role="alert">{{ errorMsg }}</p>
      <button type="submit" class="btn btn-primary submit" :disabled="submitting">로그인</button>
    </form>

    <p class="switch">처음이신가요? <RouterLink to="/signup">회원가입</RouterLink></p>
  </AuthLayout>
</template>

<style scoped>
.title {
  margin: 0;
  font-size: 28px;
  font-weight: 800;
  letter-spacing: -0.04em;
}
.form {
  display: flex;
  flex-direction: column;
  gap: 20px;
}
.submit {
  height: 56px;
  font-size: 16px;
}
.switch {
  margin: 0;
  font-size: 14px;
  color: var(--text-sub);
  text-align: center;
}
.switch a {
  color: var(--ink);
  font-weight: 700;
}
.expired {
  display: flex;
  align-items: center;
  gap: 12px;
  width: 100%;
  max-width: 440px;
  margin: 0;
  padding: 16px 20px;
  border-radius: 18px;
  background: var(--ink);
  color: #fff;
  font-size: 15px;
  font-weight: 600;
  line-height: 1.5;
}
.expired .mark {
  display: flex;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
  width: 24px;
  height: 24px;
  border-radius: 50%;
  background: #fff;
  color: var(--ink);
  font-size: 13px;
  font-weight: 800;
}
</style>
