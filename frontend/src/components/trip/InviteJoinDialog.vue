<script setup>
import { computed, nextTick, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'

import * as inviteApi from '@/api/invite'
import ModalDialog from '@/components/common/ModalDialog.vue'
import { useAuthStore } from '@/stores/auth'
import { INVITE_CODE_LENGTH, normalizeInviteCode } from '@/utils/inviteCode'
import { MAX_MEMBERS } from '@/utils/tripPolicy'

/**
 * S02-d 초대 코드 입장 · S02-e 오류 2종 (화면 명세서 v4). 내 여행(S02)에서 연다.
 * 처음 참여하면 관심 분야 고르기(S04-d)로, 이미 참여한 여행이면 그 여행의 작업 화면으로 간다.
 */
const emit = defineEmits(['close'])
const router = useRouter()
const auth = useAuthStore()

const code = ref('')
const errorMsg = ref('')
const joining = ref(false)
const input = ref(null)

const ready = computed(() => code.value.length === INVITE_CODE_LENGTH)
const myName = computed(() => auth.member?.name ?? '')

onMounted(async () => {
  await nextTick()
  input.value?.focus()
})

/** maxlength 는 두지 않는다. "JEJU-4K9X"처럼 붙여 넣으면 정리하기 전에 잘려서 마지막 글자를 잃는다. */
function onInput(event) {
  code.value = normalizeInviteCode(event.target.value)
  event.target.value = code.value
  errorMsg.value = ''
}

function toMessage(failure) {
  if (failure.resCode === 'T006') return '코드가 없거나 만료됐어요'
  if (failure.resCode === 'T008') return `정원(${MAX_MEMBERS}명)이 다 찼어요`
  return failure.msg
}

async function submit() {
  if (!ready.value || joining.value) return
  joining.value = true
  errorMsg.value = ''
  try {
    const { tripId, alreadyJoined } = await inviteApi.join(code.value)
    emit('close')
    // 처음 참여했으면 관심 분야부터 고르게 한다(S04-d). 이미 참여한 여행이면 작업 화면으로 간다.
    router.push(alreadyJoined ? `/trips/${tripId}` : `/trips/${tripId}/members?edit=preference`)
  } catch (failure) {
    if (failure.status === 401) return
    errorMsg.value = toMessage(failure)
  } finally {
    joining.value = false
  }
}
</script>

<template>
  <ModalDialog title="초대 코드를 입력해주세요" :busy="joining" @close="emit('close')">
    <form class="join" @submit.prevent="submit">
      <p class="hint">방장에게 받은 {{ INVITE_CODE_LENGTH }}자리 코드예요 · 발급 후 24시간 동안 쓸 수 있어요</p>
      <label class="code-label">
        <span class="sr-only">초대 코드</span>
        <input
          ref="input"
          class="code-input"
          aria-label="초대 코드"
          :class="{ invalid: errorMsg }"
          :value="code"
          inputmode="text"
          autocomplete="off"
          autocapitalize="characters"
          spellcheck="false"
          placeholder="JEJU4K9X"
          :aria-invalid="Boolean(errorMsg)"
          @input="onInput"
        />
      </label>
      <p v-if="errorMsg" class="error-msg" role="alert">{{ errorMsg }}</p>
      <p v-else-if="myName" class="as-me">
        <span class="avatar">{{ myName.charAt(0) }}</span>
        <span><b>{{ myName }}</b> (으)로 입장해요 · 회원 이름이 그대로 보여요</span>
      </p>
    </form>
    <template #actions>
      <button type="button" class="btn btn-secondary" :disabled="joining" @click="emit('close')">취소</button>
      <button type="button" class="btn btn-primary" :disabled="!ready || joining" @click="submit">
        {{ joining ? '들어가는 중…' : '입장하기' }}
      </button>
    </template>
  </ModalDialog>
</template>

<style scoped>
.join {
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.hint {
  margin: 0;
  font-size: 14px;
  color: var(--text-sub);
}
.code-input {
  width: 100%;
  height: 64px;
  padding: 0 16px;
  border: 2px solid transparent;
  border-radius: var(--radius-field);
  background: var(--surface-soft);
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  font-size: 28px;
  font-weight: 700;
  letter-spacing: 0.35em;
  text-align: center;
  outline: none;
}
.code-input::placeholder {
  color: var(--stripe-2);
}
.code-input:focus {
  border-color: var(--ink);
  background: var(--surface);
}
.code-input.invalid {
  border-color: var(--validation-error, var(--ink));
}
.as-me {
  display: flex;
  align-items: center;
  gap: 10px;
  margin: 0;
  font-size: 13px;
  color: var(--text-sub);
}
.avatar {
  display: inline-flex;
  flex: none;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  border-radius: 50%;
  background: var(--accent-coral);
  color: #fff;
  font-size: 12px;
  font-weight: 700;
}
.sr-only {
  position: absolute;
  width: 1px;
  height: 1px;
  overflow: hidden;
  clip: rect(0 0 0 0);
  white-space: nowrap;
}
</style>
