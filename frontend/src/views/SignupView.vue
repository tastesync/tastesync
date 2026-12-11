<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { RouterLink, useRouter } from 'vue-router'

import * as authApi from '@/api/auth'
import AuthLayout from '@/components/common/AuthLayout.vue'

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
      ? '사용할 수 있는 이메일이에요'
      : '이미 사용 중인 이메일이에요'
  } catch (failure) {
    emailMsg.value = failure.resCode === 'C001' ? '이메일 형식이 올바르지 않아요' : failure.msg
  }
}

async function submitSignup() {
  errorMsg.value = ''
  if (passwordMismatch.value) {
    errorMsg.value = '비밀번호 확인이 일치하지 않아요'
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
  <!-- S01-a 회원가입 (화면 명세서 v3). 비밀번호 확인 칸은 명세서에 없지만 오타를 막으려고 남겼다. -->
  <AuthLayout>
    <h1 class="title">회원가입</h1>

    <form class="form" @submit.prevent="submitSignup">
      <div class="field">
        <label class="field-label" for="signup-email">이메일</label>
        <div class="email-row">
          <input
            id="signup-email"
            v-model="form.email"
            class="field-input"
            type="email"
            autocomplete="email"
            required
            maxlength="100"
            placeholder="이메일"
          />
          <button type="button" class="check" @click="clickCheckEmail">중복 확인</button>
        </div>
        <p v-if="emailMsg" :class="checkedEmail ? 'ok-msg' : 'error-msg'">{{ emailMsg }}</p>
      </div>

      <label class="field">
        <span class="field-label">비밀번호</span>
        <input
          v-model="form.password"
          class="field-input"
          type="password"
          autocomplete="new-password"
          required
          minlength="8"
          maxlength="64"
          placeholder="8~64자"
        />
      </label>
      <label class="field">
        <span class="field-label">비밀번호 확인</span>
        <input
          v-model="form.passwordConfirm"
          class="field-input"
          type="password"
          autocomplete="new-password"
          required
          placeholder="한 번 더 입력"
        />
        <p v-if="passwordMismatch" class="error-msg">비밀번호 확인이 일치하지 않아요</p>
      </label>
      <label class="field">
        <span class="field-label">이름</span>
        <input
          v-model="form.name"
          class="field-input"
          type="text"
          autocomplete="nickname"
          required
          maxlength="20"
          placeholder="일행에게 보일 이름"
        />
      </label>

      <p v-if="errorMsg" class="error-msg" role="alert">{{ errorMsg }}</p>
      <button type="submit" class="btn btn-primary submit" :disabled="submitting || !checkedEmail">가입하기</button>
      <p class="note">
        {{ checkedEmail ? '가입이 끝나면 로그인 화면으로 이동해요' : '이메일 중복 확인을 먼저 해주세요' }}
      </p>
    </form>

    <p class="switch">이미 계정이 있나요? <RouterLink to="/login">로그인</RouterLink></p>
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
.email-row {
  display: flex;
  gap: 8px;
}
.email-row .field-input {
  flex: 1;
  min-width: 0;
}
.check {
  flex-shrink: 0;
  height: 52px;
  padding: 0 16px;
  border: none;
  border-radius: var(--radius-field);
  background: var(--ink);
  color: #fff;
  font-size: 14px;
  font-weight: 600;
  cursor: pointer;
}
.submit {
  height: 56px;
  font-size: 16px;
}
.note {
  margin: -8px 0 0;
  font-size: 13px;
  color: var(--text-sub);
  text-align: center;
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
</style>
