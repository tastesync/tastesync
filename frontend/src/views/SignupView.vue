<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { RouterLink, useRouter } from 'vue-router'

import * as authApi from '@/api/auth'

const router = useRouter()

const form = reactive({ email: '', password: '', passwordConfirm: '', name: '' })
/** 중복 확인을 통과한 이메일. 이메일을 고치면 다시 확인해야 한다. */
const checkedEmail = ref('')
const emailMsg = ref('')
const errorMsg = ref('')
const submitting = ref(false)

const normalizedEmail = computed(() => form.email.trim().toLowerCase())
const passwordMismatch = computed(
  () => form.passwordConfirm.length > 0 && form.password !== form.passwordConfirm,
)

watch(normalizedEmail, (email) => {
  if (email !== checkedEmail.value) {
    checkedEmail.value = ''
    emailMsg.value = ''
  }
})

async function clickCheckEmail() {
  emailMsg.value = ''
  if (!normalizedEmail.value) return
  try {
    const result = await authApi.isEmailAvailable(normalizedEmail.value)
    checkedEmail.value = result.available ? result.email : ''
    emailMsg.value = result.available
      ? '사용할 수 있는 이메일입니다.'
      : '이미 사용 중인 이메일입니다.'
  } catch (failure) {
    emailMsg.value = failure.resCode === 'C001' ? '이메일 형식이 올바르지 않습니다.' : failure.msg
  }
}

async function submitSignup() {
  errorMsg.value = ''
  if (passwordMismatch.value) {
    errorMsg.value = '비밀번호 확인이 일치하지 않습니다.'
    return
  }
  submitting.value = true
  try {
    await authApi.create({
      email: normalizedEmail.value,
      password: form.password,
      name: form.name.trim(),
    })
    router.push({ path: '/login', query: { signedUp: '1' } })
  } catch (failure) {
    if (failure.resCode === 'C001' && Array.isArray(failure.body)) {
      errorMsg.value = failure.body.map((e) => `${e.field}: ${e.reason}`).join(', ')
    } else {
      errorMsg.value = failure.msg
    }
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <main class="auth-page">
    <h1>회원가입</h1>
    <form class="auth-card" @submit.prevent="submitSignup">
      <label>
        이메일
        <span class="row">
          <input v-model="form.email" type="email" autocomplete="email" required maxlength="100" />
          <button type="button" @click="clickCheckEmail">중복 확인</button>
        </span>
      </label>
      <p v-if="emailMsg" :class="checkedEmail ? 'notice' : 'error'">{{ emailMsg }}</p>
      <label>
        비밀번호 (8~64자)
        <input
          v-model="form.password"
          type="password"
          autocomplete="new-password"
          required
          minlength="8"
          maxlength="64"
        />
      </label>
      <label>
        비밀번호 확인
        <input
          v-model="form.passwordConfirm"
          type="password"
          autocomplete="new-password"
          required
        />
      </label>
      <p v-if="passwordMismatch" class="error">비밀번호 확인이 일치하지 않습니다.</p>
      <label>
        이름 (20자 이내)
        <input v-model="form.name" type="text" autocomplete="nickname" required maxlength="20" />
      </label>
      <p v-if="errorMsg" class="error" role="alert">{{ errorMsg }}</p>
      <button type="submit" :disabled="submitting || !checkedEmail">가입하기</button>
      <p v-if="!checkedEmail" class="sub">이메일 중복 확인을 먼저 해 주세요.</p>
      <p class="sub">이미 계정이 있나요? <RouterLink to="/login">로그인</RouterLink></p>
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
.row {
  display: flex;
  gap: 8px;
}
.row input {
  flex: 1;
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
