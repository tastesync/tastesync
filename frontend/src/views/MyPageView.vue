<script setup>
import { computed, reactive, ref, watch } from 'vue'

import * as authApi from '@/api/auth'
import { useAuthStore } from '@/stores/auth'

/**
 * S06 내 정보. 이메일은 읽기 전용, 이름 수정과 비밀번호 변경을 따로 저장한다.
 * 비밀번호를 바꿔도 지금 토큰은 그대로 쓴다. (로그아웃하지 않는다)
 */
const auth = useAuthStore()

const nameForm = reactive({ name: '' })
const nameMsg = ref('')
const nameError = ref('')
const savingName = ref(false)

const passwordForm = reactive({ currentPassword: '', newPassword: '', newPasswordConfirm: '' })
const passwordMsg = ref('')
const passwordError = ref('')
const savingPassword = ref(false)

const passwordMismatch = computed(
  () =>
    passwordForm.newPasswordConfirm.length > 0 &&
    passwordForm.newPassword !== passwordForm.newPasswordConfirm,
)

// 새로고침 직후에는 회원 정보가 늦게 도착하므로, 도착하면 이름 칸을 채운다.
watch(
  () => auth.member?.name,
  (name) => {
    if (name) nameForm.name = name
  },
  { immediate: true },
)

function toMessage(failure) {
  if (failure.resCode === 'C001' && Array.isArray(failure.body)) {
    return failure.body.map((e) => `${e.field}: ${e.reason}`).join(', ')
  }
  return failure.msg
}

async function submitName() {
  nameMsg.value = ''
  nameError.value = ''
  savingName.value = true
  try {
    await auth.updateMe({ name: nameForm.name.trim() })
    nameMsg.value = '이름을 바꿨습니다.'
  } catch (failure) {
    nameError.value = toMessage(failure)
  } finally {
    savingName.value = false
  }
}

async function submitPassword() {
  passwordMsg.value = ''
  passwordError.value = ''
  if (passwordMismatch.value) {
    passwordError.value = '새 비밀번호 확인이 일치하지 않습니다.'
    return
  }
  savingPassword.value = true
  try {
    await authApi.changePassword({
      currentPassword: passwordForm.currentPassword,
      newPassword: passwordForm.newPassword,
    })
    passwordMsg.value = '비밀번호를 바꿨습니다. 다음 로그인부터 새 비밀번호를 쓰세요.'
    passwordForm.newPassword = ''
    passwordForm.newPasswordConfirm = ''
  } catch (failure) {
    passwordError.value = toMessage(failure)
  } finally {
    passwordForm.currentPassword = ''
    savingPassword.value = false
  }
}
</script>

<template>
  <main class="my-page">
    <h1>내 정보</h1>

    <section class="card">
      <h2>기본 정보</h2>
      <label>
        이메일
        <input :value="auth.member?.email ?? ''" type="email" readonly />
      </label>
      <form class="form" @submit.prevent="submitName">
        <label>
          이름 (20자 이내)
          <input
            v-model="nameForm.name"
            type="text"
            autocomplete="nickname"
            required
            maxlength="20"
          />
        </label>
        <p v-if="nameMsg" class="notice">{{ nameMsg }}</p>
        <p v-if="nameError" class="error" role="alert">{{ nameError }}</p>
        <button type="submit" :disabled="savingName">이름 저장</button>
      </form>
    </section>

    <section class="card">
      <h2>비밀번호 변경</h2>
      <form class="form" @submit.prevent="submitPassword">
        <label>
          현재 비밀번호
          <input
            v-model="passwordForm.currentPassword"
            type="password"
            autocomplete="current-password"
            required
          />
        </label>
        <label>
          새 비밀번호 (8~64자)
          <input
            v-model="passwordForm.newPassword"
            type="password"
            autocomplete="new-password"
            required
            minlength="8"
            maxlength="64"
          />
        </label>
        <label>
          새 비밀번호 확인
          <input
            v-model="passwordForm.newPasswordConfirm"
            type="password"
            autocomplete="new-password"
            required
          />
        </label>
        <p v-if="passwordMismatch" class="error">새 비밀번호 확인이 일치하지 않습니다.</p>
        <p v-if="passwordMsg" class="notice">{{ passwordMsg }}</p>
        <p v-if="passwordError" class="error" role="alert">{{ passwordError }}</p>
        <button type="submit" :disabled="savingPassword">비밀번호 변경</button>
      </form>
    </section>
  </main>
</template>

<style scoped>
.my-page {
  max-width: 420px;
  margin: 48px auto;
  padding: 0 16px;
}
.card {
  margin-bottom: 32px;
}
.form,
.card {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
label {
  display: flex;
  flex-direction: column;
  gap: 4px;
}
input[readonly] {
  background: #f5f5f5;
}
.error {
  color: #c62828;
}
.notice {
  color: #2e7d32;
}
</style>
