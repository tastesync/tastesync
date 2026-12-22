<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import * as aiPlanApi from '@/api/aiPlan'
import { getTags } from '@/api/attraction'
import * as tripApi from '@/api/trip'
import PlanCompareCard from '@/components/aiplan/PlanCompareCard.vue'
import ConflictNotice from '@/components/common/ConflictNotice.vue'
import ModalDialog from '@/components/common/ModalDialog.vue'
import ValidationIssueList from '@/components/validation/ValidationIssueList.vue'
import { fromStartQuery } from '@/utils/aiPlanStart'
import { formatMonthDay } from '@/utils/format'

/**
 * S05 AI 대안 · 방장 확정 (F08, F11). 경로 /trips/:tripId/days/:dayId/ai-plans, 방장만 들어온다.
 * 들어오면 여행 상세로 제목·일차·날짜를 읽고 바로 대안 2개를 요청한다.
 * 주소 쿼리에 출발지(start, lat, lng)가 있으면 함께 보낸다. 새로고침·다시 만들기도 같은 출발지로 요청한다.
 * 출발지 근처에 장소가 모자라 서버가 출발지 없이 골랐으면(startApplied=false) 안내 문장을 보인다.
 *
 * 화면 상태 (화면명세서 v3 S05)
 * - a 비교: 대안 2개를 나란히 놓고 하나를 골라 "A안으로 N일차 확정". "↻ 다시 만들기"는 대안을 다시 요청한다(하루 한도 1회).
 * - b 대기: "일정을 만들고 있어요 · 최대 30초"
 * - c 실패: 504 I003(다시 시도), 429 I005·422 I006(여행 작업으로)
 * - d 적용 거절: 422 I004 면 응답 body 의 검진 결과를 장소·시각과 함께 보여 준다.
 * - 확정 성공: 여행 작업 화면(S03)으로 돌아간다. S03 이 들어오면서 상세를 다시 불러온다 (PDF F11).
 * - 409 T007: http.js 의 충돌 이벤트로 공통 배너(ConflictNotice)가 뜬다. [새로고침]은 대안을 다시 요청한다 (6일차 안건 P3).
 * - 502 I001·I002 등 그 밖의 오류: 공통 배너 "문제가 생겼어요. 잠시 후 다시 시도해주세요" (안건 P4)
 */
const route = useRoute()
const router = useRouter()
const tripId = route.params.tripId
const dayId = Number(route.params.dayId)
const workspacePath = `/trips/${tripId}`
const start = fromStartQuery(route.query)

const COMMON_ERROR = '문제가 생겼어요. 잠시 후 다시 시도해주세요'
const FAIL_CARDS = {
  I003: { text: 'AI 응답이 늦어요, 다시 시도해주세요', retry: true },
  I005: { text: '오늘 요청 횟수(20회)를 다 썼어요', retry: false },
  I006: { text: '추천할 장소가 부족해요', retry: false },
}
const PLAN_LABELS = ['A안', 'B안']

const trip = ref(null)
const day = computed(() => trip.value?.days.find((candidate) => candidate.dayId === dayId) ?? null)
const tagLabels = ref({})

/** loading(S05-b) | ready(S05-a) | failed(S05-c) | empty(대안 없음, 배너만) */
const phase = ref('loading')
const plans = ref([])
const baseVersion = ref(null)
/** 마지막 응답에서 출발지를 썼는지 */
const startApplied = ref(false)
const selectedIndex = ref(0)
const failCard = ref(null)
const banner = ref('')
const applying = ref(false)
/** 적용 거절(S05-d): { validation, items } */
const rejected = ref(null)

const selectedPlan = computed(() => plans.value[selectedIndex.value] ?? null)
const busy = computed(() => phase.value === 'loading' || applying.value)

function bannerText(failure) {
  return !failure.status || failure.status >= 500 ? COMMON_ERROR : failure.msg
}

async function loadTrip() {
  try {
    trip.value = await tripApi.getDetail(tripId)
  } catch (failure) {
    banner.value = bannerText(failure)
    phase.value = 'empty'
    return false
  }
  // 방장이 아니거나 이 여행의 일차가 아니면 여행 작업 화면으로 돌려보낸다. (서버도 A004·T002 로 막는다)
  if (trip.value.myRole !== 'OWNER' || !day.value) {
    router.replace(workspacePath)
    return false
  }
  return true
}

let requesting = false

async function requestPlans() {
  if (requesting || applying.value) return
  requesting = true
  phase.value = 'loading'
  failCard.value = null
  banner.value = ''
  try {
    const response = await aiPlanApi.create(tripId, dayId, start)
    plans.value = response.plans
    baseVersion.value = response.baseVersion
    startApplied.value = response.startApplied
    selectedIndex.value = 0
    phase.value = 'ready'
  } catch (failure) {
    if (FAIL_CARDS[failure.resCode]) {
      failCard.value = { ...FAIL_CARDS[failure.resCode], code: failure.resCode }
      phase.value = 'failed'
      return
    }
    banner.value = bannerText(failure)
    // 이전 대안이 있으면 그대로 두고 배너만 띄운다.
    phase.value = plans.value.length ? 'ready' : 'empty'
  } finally {
    requesting = false
  }
}

async function applyPlan() {
  const plan = selectedPlan.value
  if (!plan || busy.value) return
  applying.value = true
  banner.value = ''
  try {
    // 서버가 출발지를 쓰지 않고 고른 대안이면 출발지를 일정에 넣지 않는다
    await aiPlanApi.apply(tripId, dayId, plan.items, baseVersion.value, startApplied.value ? start : null)
    router.push(workspacePath)
  } catch (failure) {
    if (failure.resCode === 'I004') {
      rejected.value = { validation: failure.body ?? { issues: [] }, items: plan.items }
    } else if (failure.resCode !== 'T007') {
      // T007 은 ConflictNotice 가 안내한다.
      banner.value = bannerText(failure)
    }
  } finally {
    applying.value = false
  }
}

const rejectedIssues = computed(() =>
  (rejected.value?.validation.issues ?? []).filter((issue) => issue.severity === 'ERROR'),
)
const rejectedTitle = computed(() => {
  const rules = new Set(rejectedIssues.value.map((issue) => issue.ruleCode))
  if (rules.size === 1 && rules.has('TIME_OVERLAP')) return '시간이 겹치는 일정이 있어 적용할 수 없어요'
  if (rules.size === 1 && rules.has('TRAVEL_TOO_SHORT')) return '이동 시간이 부족한 일정이 있어 적용할 수 없어요'
  return '검진 문제가 있어 적용할 수 없어요'
})

onMounted(async () => {
  getTags()
    .then((tags) => {
      tagLabels.value = Object.fromEntries(tags.map((tag) => [tag.code, tag.label]))
    })
    .catch(() => {
      // 표시 이름을 못 받으면 태그 코드를 그대로 보여 준다.
    })
  if (await loadTrip()) await requestPlans()
})
</script>

<template>
  <div class="ai-plan">
    <ConflictNotice @reload="requestPlans" />

    <div v-if="banner" class="error-banner" role="alert">
      <span class="mark" aria-hidden="true">!</span>
      <span class="text">{{ banner }}</span>
      <button type="button" class="close" aria-label="닫기" @click="banner = ''">×</button>
    </div>

    <header class="topbar">
      <div class="title-area">
        <RouterLink :to="workspacePath" class="back" aria-label="여행 작업으로">‹</RouterLink>
        <h1 v-if="trip">{{ trip.title }}</h1>
        <span v-if="day" class="day-pill">{{ day.dayNo }}일차 · {{ formatMonthDay(day.date) }}</span>
        <span v-if="start" class="start-pill">출발 · {{ start.name }}</span>
      </div>
      <button v-if="phase !== 'loading'" type="button" class="btn btn-secondary remake" :disabled="busy" @click="requestPlans">
        ↻ 다시 만들기
      </button>
    </header>

    <main class="content">
      <!-- S05-b 대기 -->
      <template v-if="phase === 'loading'">
        <div class="waiting">
          <div class="dots" aria-hidden="true">
            <span style="background: var(--accent-coral)" />
            <span style="background: var(--accent-green)" />
            <span style="background: var(--accent-blue)" />
          </div>
          <p role="status">일정을 만들고 있어요 · 최대 30초</p>
        </div>
        <div class="grid">
          <div v-for="n in 2" :key="n" class="skeleton">
            <span class="line title" />
            <span v-for="m in 4" :key="m" class="line" />
          </div>
        </div>
      </template>

      <!-- S05-c 실패 -->
      <div v-else-if="phase === 'failed'" class="fail-card">
        <span class="mark" aria-hidden="true">!</span>
        <p>{{ failCard.text }}</p>
        <button v-if="failCard.retry" type="button" class="btn btn-primary" @click="requestPlans">다시 시도</button>
        <RouterLink v-else :to="workspacePath" class="btn btn-secondary">여행 작업으로</RouterLink>
      </div>

      <!-- S05-a 비교 -->
      <template v-else-if="phase === 'ready' && day">
        <div class="intro">
          <h2>{{ day.dayNo }}일차 일정을 두 가지로 준비했어요</h2>
          <p>방장이 하나를 고르면 여행 작업 화면에 반영돼요</p>
          <p v-if="start && !startApplied" class="start-note">
            {{ start.name }} 근처에 추천할 장소가 적어 출발지와 상관없이 골랐어요
          </p>
        </div>
        <div class="grid" role="radiogroup" aria-label="AI 대안">
          <PlanCompareCard
            v-for="(plan, index) in plans"
            :key="index"
            :plan="plan"
            :label="PLAN_LABELS[index] ?? `${index + 1}안`"
            :selected="index === selectedIndex"
            :tag-labels="tagLabels"
            :start-name="startApplied ? start?.name : ''"
            @select="selectedIndex = index"
          />
        </div>
        <div class="actions">
          <button type="button" class="btn btn-primary btn-lg" :disabled="busy || !selectedPlan" @click="applyPlan">
            {{ applying ? '적용하는 중…' : `${PLAN_LABELS[selectedIndex] ?? ''}으로 ${day.dayNo}일차 확정` }}
          </button>
        </div>
      </template>
    </main>

    <!-- S05-d 적용 거절 -->
    <ModalDialog v-if="rejected" :width="520" @close="rejected = null">
      <div class="rejected">
        <span class="mark" aria-hidden="true">!</span>
        <h2>{{ rejectedTitle }}</h2>
        <ValidationIssueList :issues="rejectedIssues" :items="rejected.items" />
      </div>
      <template #actions>
        <button type="button" class="btn btn-primary btn-lg confirm" @click="rejected = null">확인</button>
      </template>
    </ModalDialog>
  </div>
</template>

<style scoped>
.ai-plan {
  min-height: 100vh;
  background: var(--surface);
}
.topbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  height: 72px;
  padding: 0 40px;
  border-bottom: 1px solid var(--line);
}
.title-area {
  display: flex;
  align-items: center;
  gap: 16px;
  min-width: 0;
}
.back {
  font-size: 22px;
  color: var(--text-label);
  text-decoration: none;
}
.title-area h1 {
  margin: 0;
  overflow: hidden;
  font-size: 17px;
  font-weight: 700;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.day-pill {
  flex: none;
  padding: 6px 12px;
  border-radius: var(--radius-pill);
  background: var(--ink);
  color: #fff;
  font-size: 13px;
  font-weight: 700;
}
.start-pill {
  flex: none;
  max-width: 220px;
  padding: 6px 12px;
  overflow: hidden;
  border-radius: var(--radius-pill);
  background: var(--surface-soft-2);
  font-size: 13px;
  font-weight: 700;
  white-space: nowrap;
  text-overflow: ellipsis;
}
.intro .start-note {
  margin-top: 6px;
  font-size: 14px;
  font-weight: 700;
  color: var(--ink);
}
.remake {
  height: 40px;
  padding: 0 18px;
  font-size: 14px;
  font-weight: 600;
}
.content {
  display: flex;
  flex-direction: column;
  gap: 22px;
  max-width: 1280px;
  margin: 0 auto;
  padding: 32px 64px 48px;
}
.intro h2 {
  margin: 0;
  font-size: 30px;
  font-weight: 800;
  letter-spacing: -0.04em;
}
.intro p {
  margin: 6px 0 0;
  font-size: 16px;
  color: var(--text-sub);
}
.grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 24px;
  align-items: start;
}
.actions {
  display: flex;
  justify-content: flex-end;
}
.waiting {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 14px;
  padding-top: 20px;
}
.waiting p {
  margin: 0;
  font-size: 26px;
  font-weight: 800;
  letter-spacing: -0.04em;
}
.dots {
  display: flex;
}
.dots span {
  width: 28px;
  height: 28px;
  border-radius: 50%;
  animation: bounce 1.2s ease-in-out infinite;
}
.dots span + span {
  margin-left: -8px;
}
.dots span:nth-child(2) {
  animation-delay: 0.15s;
}
.dots span:nth-child(3) {
  animation-delay: 0.3s;
}
@keyframes bounce {
  0%,
  100% {
    transform: translateY(0);
  }
  50% {
    transform: translateY(-6px);
  }
}
.skeleton {
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding: 24px;
  border-radius: var(--radius-card);
  background: var(--surface-soft);
}
.skeleton .line {
  height: 44px;
  border-radius: 12px;
  background: var(--stripe-1);
}
.skeleton .line.title {
  width: 180px;
  height: 22px;
  border-radius: 8px;
  background: var(--stripe-2);
}
.fail-card {
  display: flex;
  flex-direction: column;
  gap: 14px;
  width: min(400px, 100%);
  margin: 40px auto 0;
  padding: 28px;
  border-radius: var(--radius-card);
  background: var(--surface-soft);
}
.fail-card p {
  margin: 0;
  font-size: 19px;
  font-weight: 800;
  line-height: 1.4;
  letter-spacing: -0.03em;
}
.mark {
  display: flex;
  flex: none;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  border-radius: 50%;
  background: var(--ink);
  color: #fff;
  font-weight: 800;
}
.error-banner {
  position: fixed;
  top: 16px;
  left: 50%;
  z-index: 60;
  display: flex;
  align-items: center;
  gap: 14px;
  width: min(560px, calc(100vw - 32px));
  padding: 16px 18px;
  border-radius: 18px;
  background: var(--surface-soft);
  box-shadow: rgba(0, 0, 0, 0.12) 0 8px 24px;
  transform: translateX(-50%);
}
.error-banner .mark {
  width: 24px;
  height: 24px;
  font-size: 13px;
}
.error-banner .text {
  flex: 1;
  font-size: 15px;
  font-weight: 700;
}
.error-banner .close {
  border: none;
  background: none;
  font-size: 18px;
  color: var(--text-sub);
  cursor: pointer;
}
.rejected {
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.rejected h2 {
  margin: 0;
  font-size: 22px;
  font-weight: 800;
  line-height: 1.35;
  letter-spacing: -0.03em;
}
.confirm {
  width: 100%;
}
@media (max-width: 860px) {
  .topbar {
    padding: 0 20px;
  }
  .content {
    padding: 24px 20px 40px;
  }
  .grid {
    grid-template-columns: 1fr;
  }
}
</style>
