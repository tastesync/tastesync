<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'

import * as attractionApi from '@/api/attraction'
import * as inviteApi from '@/api/invite'
import * as preferenceApi from '@/api/preference'
import * as tripApi from '@/api/trip'
import ModalDialog from '@/components/common/ModalDialog.vue'
import PreferencePanel from '@/components/preference/PreferencePanel.vue'
import { useAuthStore } from '@/stores/auth'
import { formatPeriodShort } from '@/utils/format'
import { formatRemaining } from '@/utils/inviteCode'
import { MAX_MEMBERS, ROLE_LABELS } from '@/utils/tripPolicy'

/**
 * S04 참여자 화면 (화면 명세서 v4). /trips/:tripId/members
 * - 참여자 목록과 관심 분야 입력 여부. 선호는 B 의 GET /preferences 로 읽는다.
 * - 관심 분야 고르기(S04-d): ?edit=preference 가 붙으면 목록 대신 B 의 PreferencePanel 을 보여 준다.
 *   저장하면 목록으로 돌아와 내 줄만 바꿔 그린다.
 * - 초대 코드: 참여자 모두 보고 복사할 수 있다. 새 코드 발급은 방장만(S04-b 확인 창).
 *   만료된 코드는 "만료됨"으로 보여 준다(S04-c). 남은 시간은 1분마다 다시 계산한다.
 * - 초대·참여는 version 을 바꾸지 않으므로 여기서는 version 을 다루지 않는다.
 */
const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const tripId = computed(() => Number(route.params.tripId))

const trip = ref(null)
const preferences = ref([])
const tagLabels = ref({})
const loadError = ref('')

const now = ref(new Date())
let timer = null

const confirmOpen = ref(false)
const issuing = ref(false)
const issueError = ref('')
const toast = ref('')
let toastTimer = null

const AVATAR_COLORS = ['var(--accent-coral)', 'var(--accent-green)', 'var(--accent-blue)']

const membersPath = computed(() => `/trips/${tripId.value}/members`)
const editing = computed(() => route.query.edit === 'preference')

const isOwner = computed(() => trip.value?.myRole === 'OWNER')
const invite = computed(() => trip.value?.invite ?? null)
const inviteExpired = computed(
  () => Boolean(invite.value) && (invite.value.expired || new Date(invite.value.expiresAt) <= now.value),
)
const remaining = computed(() => (invite.value ? formatRemaining(invite.value.expiresAt, now.value) : ''))
const emptySeats = computed(() => Math.max(0, MAX_MEMBERS - (trip.value?.members.length ?? 0)))
const headerMeta = computed(() =>
  trip.value ? `${trip.value.sidoName} · ${formatPeriodShort(trip.value.startDate, trip.value.endDate)}` : '',
)

/** 참여자마다 관심 분야를 붙인다. 이름은 겹칠 수 있어 회원 번호로 맞춘다. */
const rows = computed(() => {
  if (!trip.value) return []
  const byMno = new Map(preferences.value.map((preference) => [preference.mno, preference]))
  return trip.value.members.map((member, index) => {
    const preference = byMno.get(member.mno)
    return {
      ...member,
      color: AVATAR_COLORS[index % AVATAR_COLORS.length],
      submitted: preference?.submitted ?? false,
      tags: (preference?.interestTags ?? []).map((code) => tagLabels.value[code] ?? code),
    }
  })
})

const mySubmitted = computed(() => rows.value.some((row) => row.mno === auth.member?.mno && row.submitted))

onMounted(async () => {
  timer = setInterval(() => (now.value = new Date()), 60_000)
  await load()
})
onBeforeUnmount(() => {
  clearInterval(timer)
  clearTimeout(toastTimer)
})

async function load() {
  loadError.value = ''
  try {
    trip.value = await tripApi.getDetail(tripId.value)
    now.value = new Date()
  } catch (failure) {
    if (failure.status !== 401) loadError.value = failure.msg
    return
  }
  // 관심 분야는 표시만 하므로, 못 읽어도 참여자와 초대 코드는 보여 준다.
  const [prefs, tags] = await Promise.allSettled([preferenceApi.getAll(tripId.value), attractionApi.getTags()])
  preferences.value = prefs.status === 'fulfilled' ? prefs.value : []
  if (tags.status === 'fulfilled') {
    tagLabels.value = Object.fromEntries(tags.value.map((tag) => [tag.code, tag.label]))
  }
}

function onPreferenceSaved(mine) {
  preferences.value = [...preferences.value.filter((preference) => preference.mno !== mine.mno), mine]
  router.replace(membersPath.value)
  showToast('관심 분야를 저장했어요')
}

function showToast(message) {
  toast.value = message
  clearTimeout(toastTimer)
  toastTimer = setTimeout(() => (toast.value = ''), 3000)
}

async function copyCode() {
  try {
    await navigator.clipboard.writeText(invite.value.code)
    showToast('코드를 복사했어요')
  } catch {
    showToast('복사하지 못했어요. 코드를 직접 알려주세요')
  }
}

/** 코드가 없으면 바로 발급하고, 있으면 확인 창(S04-b)을 거친다. */
function requestIssue() {
  issueError.value = ''
  if (invite.value && !inviteExpired.value) {
    confirmOpen.value = true
  } else {
    issueCode()
  }
}

async function issueCode() {
  issuing.value = true
  issueError.value = ''
  try {
    const issued = await inviteApi.issue(tripId.value)
    trip.value = { ...trip.value, invite: issued }
    now.value = new Date()
    confirmOpen.value = false
    showToast('새 코드를 발급했어요')
  } catch (failure) {
    if (failure.status === 401) return
    issueError.value = failure.resCode === 'A004' ? '새 코드는 방장만 발급할 수 있어요' : failure.msg
  } finally {
    issuing.value = false
  }
}
</script>

<template>
  <div class="members-page">
    <header class="bar">
      <RouterLink
        :to="editing ? membersPath : `/trips/${tripId}`"
        class="back"
        :aria-label="editing ? '참여자 화면으로' : '여행 작업 화면으로'"
      >‹</RouterLink>
      <div v-if="trip">
        <p v-if="!editing" class="bar-meta">{{ headerMeta }}</p>
        <h1 class="bar-title">{{ trip.title }}</h1>
      </div>
    </header>

    <p v-if="loadError" class="error-msg load-error" role="alert">{{ loadError }}</p>

    <main v-else-if="trip && editing" class="preference-layout">
      <!-- 새로고침 직후에는 App.vue 가 회원 정보를 읽는 중이라, 내 번호를 안 뒤에 그린다. -->
      <PreferencePanel v-if="auth.member" :trip-id="tripId" :my-mno="auth.member.mno" @saved="onPreferenceSaved" />
    </main>

    <main v-else-if="trip" class="layout">
      <section class="people">
        <div class="people-head">
          <h2>함께하는 일행</h2>
          <p class="sub">{{ trip.members.length }}명 참여 중 · 정원 {{ MAX_MEMBERS }}명</p>
        </div>

        <ul class="member-list">
          <li v-for="member in rows" :key="member.mno" class="member">
            <span class="avatar" :style="{ background: member.color }">{{ member.name.charAt(0) }}</span>
            <div class="member-body">
              <strong>
                {{ member.name }}
                <span v-if="member.role === 'OWNER'" class="role">{{ ROLE_LABELS.OWNER }}</span>
              </strong>
              <span class="tags">{{ member.submitted ? member.tags.join(' · ') : '관심 분야를 아직 고르지 않았어요' }}</span>
            </div>
            <span class="status" :class="{ done: member.submitted }">
              {{ member.submitted ? '✓ 입력 완료' : '아직 입력 안 함' }}
            </span>
          </li>
          <li v-if="emptySeats" class="member empty-seat">
            <span class="avatar dashed" aria-hidden="true" />
            <div class="member-body">
              <strong>빈 자리 {{ emptySeats }}개</strong>
              <span class="tags">코드를 보내 일행을 불러주세요</span>
            </div>
          </li>
        </ul>

        <div class="page-actions">
          <RouterLink :to="{ path: membersPath, query: { edit: 'preference' } }" class="btn btn-secondary">
            {{ mySubmitted ? '내 관심 분야 수정' : '내 관심 분야 고르기' }}
          </RouterLink>
          <RouterLink :to="`/trips/${tripId}`" class="btn btn-primary">여행 작업 화면으로</RouterLink>
        </div>
      </section>

      <aside class="invite-card" aria-label="초대 코드">
        <div class="invite-head">
          <span class="invite-label">초대 코드</span>
          <span v-if="invite && inviteExpired" class="expired-pill">만료됨</span>
          <span v-else-if="invite" class="remaining">{{ remaining }}</span>
        </div>

        <template v-if="invite">
          <p class="code" :class="{ expired: inviteExpired }">{{ invite.code }}</p>
          <p v-if="inviteExpired" class="invite-note">
            발급 후 24시간이 지나 이 코드는 쓸 수 없어요.<template v-if="isOwner"> 새 코드를 발급해주세요.</template>
            <template v-else> 방장에게 새 코드를 부탁해주세요.</template>
          </p>
          <button type="button" class="btn btn-secondary wide" :disabled="inviteExpired" @click="copyCode">코드 복사</button>
        </template>
        <p v-else class="invite-note">
          아직 초대 코드가 없어요.<template v-if="!isOwner"> 방장에게 코드를 부탁해주세요.</template>
        </p>

        <template v-if="isOwner">
          <button type="button" class="btn btn-primary wide" :disabled="issuing" @click="requestIssue">
            {{ invite ? '새 코드 발급' : '초대 코드 발급' }}
          </button>
          <p v-if="issueError && !confirmOpen" class="error-msg" role="alert">{{ issueError }}</p>
        </template>
        <p v-else class="owner-only">새 코드 발급은 방장에게만 보여요</p>
      </aside>
    </main>

    <ModalDialog v-if="confirmOpen" title="새 초대 코드를 만들까요?" :busy="issuing" @close="confirmOpen = false">
      <p class="confirm-text">새 코드를 만들면 지금 코드는 바로 못 써요</p>
      <p class="code small">{{ invite?.code }}</p>
      <p v-if="issueError" class="error-msg" role="alert">{{ issueError }}</p>
      <template #actions>
        <button type="button" class="btn btn-secondary" :disabled="issuing" @click="confirmOpen = false">취소</button>
        <button type="button" class="btn btn-primary" :disabled="issuing" @click="issueCode">새 코드 발급</button>
      </template>
    </ModalDialog>

    <p v-if="toast" class="toast" role="status">{{ toast }}</p>
  </div>
</template>

<style scoped>
.bar {
  display: flex;
  align-items: center;
  gap: 16px;
  height: 72px;
  padding: 0 40px;
  border-bottom: 1px solid var(--line);
}
.back {
  font-size: 22px;
  color: var(--text-label);
  text-decoration: none;
}
.bar-meta {
  margin: 0;
  font-size: 12px;
  color: var(--text-sub);
}
.bar-title {
  margin: 0;
  font-size: 18px;
  font-weight: 800;
  letter-spacing: -0.02em;
}
.load-error {
  padding: 40px;
}
.layout {
  display: grid;
  grid-template-columns: 1fr 380px;
  gap: 40px;
  max-width: 1120px;
  margin: 0 auto;
  padding: 48px 40px;
}
.preference-layout {
  max-width: 1120px;
  margin: 0 auto;
  padding: 48px 40px;
}
.people-head h2 {
  margin: 0;
  font-size: 24px;
  font-weight: 800;
  letter-spacing: -0.03em;
}
.sub {
  margin: 6px 0 0;
  font-size: 14px;
  color: var(--text-sub);
}
.member-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
  margin: 24px 0 0;
  padding: 0;
  list-style: none;
}
.member {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 16px 18px;
  border-radius: 18px;
  background: var(--surface-soft);
}
.avatar {
  display: flex;
  flex: none;
  align-items: center;
  justify-content: center;
  width: 40px;
  height: 40px;
  border-radius: 50%;
  color: #fff;
  font-size: 15px;
  font-weight: 700;
}
.avatar.dashed {
  border: 2px dashed var(--line-dashed);
}
.member-body {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 3px;
  min-width: 0;
}
.member-body strong {
  font-size: 16px;
}
.role {
  margin-left: 6px;
  padding: 2px 8px;
  border-radius: var(--radius-pill);
  background: var(--ink);
  color: #fff;
  font-size: 11px;
  font-weight: 700;
  vertical-align: 2px;
}
.tags {
  font-size: 13px;
  color: var(--text-sub);
}
.status {
  flex: none;
  padding: 5px 10px;
  border-radius: var(--radius-pill);
  background: var(--surface);
  font-size: 12px;
  font-weight: 700;
  color: var(--text-muted);
}
.status.done {
  color: var(--ink);
}
.empty-seat {
  background: transparent;
  border: 1.5px dashed var(--line-dashed);
}
.page-actions {
  display: flex;
  gap: 10px;
  margin-top: 24px;
}
.invite-card {
  display: flex;
  flex-direction: column;
  gap: 14px;
  align-self: start;
  padding: 24px;
  border-radius: var(--radius-card);
  background: var(--surface-soft);
}
.invite-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.invite-label {
  font-size: 14px;
  font-weight: 700;
}
.remaining {
  font-size: 13px;
  color: var(--text-sub);
}
.expired-pill {
  padding: 3px 9px;
  border-radius: var(--radius-pill);
  background: var(--ink);
  color: #fff;
  font-size: 12px;
  font-weight: 700;
}
.code {
  margin: 0;
  padding: 18px 0;
  border-radius: 16px;
  background: var(--surface);
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  font-size: 30px;
  font-weight: 800;
  letter-spacing: 0.3em;
  text-align: center;
}
.code.expired {
  color: var(--text-placeholder);
  text-decoration: line-through;
}
.code.small {
  padding: 12px 0;
  background: var(--surface-soft);
  font-size: 22px;
}
.invite-note,
.confirm-text {
  margin: 0;
  font-size: 13px;
  line-height: 1.5;
  color: var(--text-sub);
}
.owner-only {
  margin: 0;
  font-size: 12px;
  text-align: center;
  color: var(--text-muted);
}
.wide {
  width: 100%;
}
.invite-card .btn-secondary {
  background: var(--surface);
}
.toast {
  position: fixed;
  bottom: 32px;
  left: 50%;
  margin: 0;
  padding: 12px 20px;
  border-radius: var(--radius-pill);
  background: var(--ink);
  color: #fff;
  font-size: 14px;
  font-weight: 600;
  transform: translateX(-50%);
}
@media (max-width: 900px) {
  .layout {
    grid-template-columns: 1fr;
    padding: 32px 20px;
  }
  .preference-layout {
    padding: 32px 20px;
  }
  .bar {
    padding: 0 20px;
  }
}
</style>
