<script setup>
import { computed, reactive, ref, watch } from 'vue'

import * as authApi from '@/api/auth'
import WithdrawDialog from '@/components/common/WithdrawDialog.vue'
import { useAuthStore } from '@/stores/auth'

/**
 * S06-a 내 정보 (화면 명세서 v3). 이메일은 읽기 전용, 이름 수정과 비밀번호 변경을 따로 저장한다.
 * 비밀번호를 바꿔도 지금 토큰은 그대로 쓴다. (로그아웃하지 않는다)
 * 회원 탈퇴(S06-b·c)는 WithdrawDialog 가 맡는다. 관리자는 탈퇴할 수 없어 버튼 대신 안내를 보여준다.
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

const withdrawOpen = ref(false)
const isAdmin = computed(() => auth.member?.role === 'ADMIN')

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
    nameMsg.value = '이름을 바꿨어요'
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
    passwordError.value = '새 비밀번호 확인이 일치하지 않아요'
    return
  }
  savingPassword.value = true
  try {
    await authApi.changePassword({
      currentPassword: passwordForm.currentPassword,
      newPassword: passwordForm.newPassword,
    })
    passwordMsg.value = '비밀번호를 바꿨어요. 다음 로그인부터 새 비밀번호를 쓰세요'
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
    <h1 class="page-title">내 정보</h1>

    <div class="grid">
      <section class="card basic">
        <h2 class="card-title">기본 정보</h2>
        <div class="field">
          <span class="label muted">이메일 · 읽기 전용</span>
          <p class="readonly">{{ auth.member?.email ?? '' }}</p>
        </div>
        <form class="field" @submit.prevent="submitName">
          <label class="label" for="my-name">이름</label>
          <div class="inline">
            <input
              id="my-name"
              v-model="nameForm.name"
              class="field-input sm on-soft"
              type="text"
              autocomplete="nickname"
              required
              maxlength="20"
            />
            <button type="submit" class="btn btn-primary save" :disabled="savingName">저장</button>
          </div>
          <p v-if="nameMsg" class="ok-msg">{{ nameMsg }}</p>
          <p v-if="nameError" class="error-msg" role="alert">{{ nameError }}</p>
        </form>
      </section>

      <section class="card">
        <h2 class="card-title">비밀번호 변경</h2>
        <form class="password-form" @submit.prevent="submitPassword">
          <label class="field">
            <span class="label">현재 비밀번호</span>
            <input
              v-model="passwordForm.currentPassword"
              class="field-input sm on-soft"
              type="password"
              autocomplete="current-password"
              required
            />
            <p v-if="passwordError" class="error-msg" role="alert">{{ passwordError }}</p>
          </label>
          <label class="field">
            <span class="label">새 비밀번호</span>
            <input
              v-model="passwordForm.newPassword"
              class="field-input sm on-soft"
              type="password"
              autocomplete="new-password"
              required
              minlength="8"
              maxlength="64"
              placeholder="8~64자"
            />
          </label>
          <label class="field">
            <span class="label">새 비밀번호 확인</span>
            <input
              v-model="passwordForm.newPasswordConfirm"
              class="field-input sm on-soft"
              type="password"
              autocomplete="new-password"
              required
              placeholder="한 번 더 입력"
            />
            <p v-if="passwordMismatch" class="error-msg">새 비밀번호 확인이 일치하지 않아요</p>
          </label>
          <p v-if="passwordMsg" class="ok-msg">{{ passwordMsg }}</p>
          <button type="submit" class="btn btn-primary change" :disabled="savingPassword">비밀번호 변경</button>
        </form>
      </section>
    </div>

    <footer class="leave">
      <span v-if="isAdmin">관리자 계정은 탈퇴할 수 없어요</span>
      <template v-else>
        <span>더 이상 취향합을 쓰지 않으시나요?</span>
        <button type="button" class="leave-button" @click="withdrawOpen = true">회원 탈퇴</button>
      </template>
    </footer>

    <WithdrawDialog v-if="withdrawOpen" @close="withdrawOpen = false" />
  </main>
</template>

<style scoped>
.my-page {
  display: flex;
  flex-direction: column;
  gap: 28px;
  max-width: 1280px;
  min-height: calc(100vh - 72px);
  margin: 0 auto;
  padding: 44px 96px;
}
.grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 28px;
  align-items: start;
}
.card {
  display: flex;
  flex-direction: column;
  gap: 16px;
  padding: 28px;
  border-radius: var(--radius-card);
  background: var(--surface-soft);
}
.card-title {
  margin: 0;
  font-size: 17px;
  font-weight: 800;
}
.field {
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.label {
  font-size: 13px;
  font-weight: 600;
  color: var(--text-label);
}
.label.muted {
  color: var(--text-muted);
}
.readonly {
  display: flex;
  align-items: center;
  height: 48px;
  margin: 0;
  padding: 0 14px;
  border: 1px dashed var(--line-dashed);
  border-radius: 12px;
  font-size: 15px;
  color: var(--text-sub);
}
.inline {
  display: flex;
  gap: 8px;
}
.inline .field-input {
  flex: 1;
  min-width: 0;
}
.save {
  height: 48px;
  padding: 0 18px;
  font-size: 14px;
}
.password-form {
  display: flex;
  flex-direction: column;
  gap: 14px;
}
.change {
  height: 48px;
}
.error-msg,
.ok-msg {
  font-size: 13px;
}
.leave {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-top: auto;
  padding-top: 20px;
  border-top: 1px solid var(--line);
  font-size: 14px;
  color: var(--text-sub);
}
.leave-button {
  padding: 0;
  border: none;
  background: none;
  font-size: 14px;
  font-weight: 700;
  text-decoration: underline;
  cursor: pointer;
}
@media (max-width: 960px) {
  .my-page {
    padding: 32px 24px;
  }
  .grid {
    grid-template-columns: 1fr;
  }
}
</style>
