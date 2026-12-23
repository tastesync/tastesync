<script setup>
import { nextTick, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'

import * as tripApi from '@/api/trip'
import ModalDialog from '@/components/common/ModalDialog.vue'
import { useAuthStore } from '@/stores/auth'
import { formatMonthDayDot } from '@/utils/format'

/**
 * S06-b 탈퇴 확인 · S06-c 방장 여행 안내 (화면 명세서 v4). 내 정보(S06)에서 연다.
 * 방장인 여행이 있으면(M004) 같은 창이 안내로 바뀐다. 탈퇴하면 토큰을 지우고 로그인 화면으로 간다.
 */
const emit = defineEmits(['close'])
const router = useRouter()
const auth = useAuthStore()

const password = ref('')
const errorMsg = ref('')
const submitting = ref(false)
const blocked = ref(false)
const ownedTrips = ref([])
const input = ref(null)

onMounted(focusInput)

async function focusInput() {
  await nextTick()
  input.value?.focus()
}

async function submitWithdraw() {
  if (!password.value || submitting.value) return
  submitting.value = true
  errorMsg.value = ''
  try {
    await auth.withdraw({ password: password.value })
    router.replace({ path: '/login', query: { withdrawn: '1' } })
  } catch (failure) {
    if (failure.status === 401) return // http.js 가 로그인 화면으로 보낸다.
    if (failure.resCode === 'M004') {
      await showOwnedTrips()
      return
    }
    errorMsg.value = failure.resCode === 'M003' ? '비밀번호가 맞지 않아요' : failure.msg
  } finally {
    password.value = ''
    submitting.value = false
    if (errorMsg.value) focusInput()
  }
}

/** 목록을 못 읽어도 안내는 보여준다. */
async function showOwnedTrips() {
  const trips = await tripApi.getMyTrips().catch(() => [])
  ownedTrips.value = trips.filter((trip) => trip.myRole === 'OWNER')
  blocked.value = true
}
</script>

<template>
  <ModalDialog v-if="blocked" title="방장인 여행을 먼저 삭제해주세요" :width="440" @close="emit('close')">
    <p class="error-msg" role="alert">방장인 여행이 있으면 탈퇴할 수 없어요</p>
    <ul v-if="ownedTrips.length" class="trips">
      <li v-for="trip in ownedTrips" :key="trip.tripId">
        <b>{{ trip.title }}</b>
        <span> · {{ formatMonthDayDot(trip.startDate) }} ~ {{ formatMonthDayDot(trip.endDate) }}</span>
      </li>
    </ul>
    <template #actions>
      <button type="button" class="btn btn-secondary" @click="emit('close')">닫기</button>
      <button type="button" class="btn btn-primary" @click="router.push('/trips')">내 여행으로</button>
    </template>
  </ModalDialog>

  <ModalDialog v-else title="정말 탈퇴할까요?" :width="440" :busy="submitting" @close="emit('close')">
    <p class="text">
      내가 쓴 글과 사진은 모두 삭제되고, 참여 중인 여행에서도 나가게 돼요. 함께 짠 일정은 여행에 그대로 남아요.
    </p>
    <p class="text">되돌릴 수 없어요. 확인을 위해 비밀번호를 입력해주세요.</p>
    <form class="form" @submit.prevent="submitWithdraw">
      <input
        ref="input"
        v-model="password"
        class="field-input sm"
        type="password"
        autocomplete="current-password"
        aria-label="비밀번호"
        placeholder="비밀번호"
        :disabled="submitting"
        :aria-invalid="Boolean(errorMsg)"
      />
      <p v-if="errorMsg" class="error-msg" role="alert">{{ errorMsg }}</p>
    </form>
    <template #actions>
      <button type="button" class="btn btn-secondary" :disabled="submitting" @click="emit('close')">취소</button>
      <button type="button" class="btn btn-primary" :disabled="!password || submitting" @click="submitWithdraw">
        {{ submitting ? '탈퇴하는 중…' : '탈퇴' }}
      </button>
    </template>
  </ModalDialog>
</template>

<style scoped>
.text {
  margin: 0;
  font-size: 15px;
  line-height: 1.6;
}
.form {
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.trips {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin: 0;
  padding: 0;
  list-style: none;
}
.trips li {
  padding: 12px 16px;
  border-radius: 14px;
  background: var(--surface-soft);
  font-size: 14px;
  overflow-wrap: anywhere;
}
.trips span {
  color: var(--text-sub);
}
</style>
