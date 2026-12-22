<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import * as preferenceApi from '@/api/preference'
import * as scheduleApi from '@/api/schedule'
import * as tripApi from '@/api/trip'
import AppLogo from '@/components/common/AppLogo.vue'
import ConflictNotice from '@/components/common/ConflictNotice.vue'
import StartPointDialog from '@/components/aiplan/StartPointDialog.vue'
import ModalDialog from '@/components/common/ModalDialog.vue'
import AttractionSearchPanel from '@/components/trip/AttractionSearchPanel.vue'
import ItemFormDialog from '@/components/trip/ItemFormDialog.vue'
import TripMap from '@/components/trip/TripMap.vue'
import ValidationBadge from '@/components/validation/ValidationBadge.vue'
import { useAuthStore } from '@/stores/auth'
import { loadLastStart, saveLastStart, toStartQuery } from '@/utils/aiPlanStart'
import { dayColor, hasCoords } from '@/utils/dayColors'
import { takeDraft } from '@/utils/draft'
import {
  formatDuration,
  formatItemMeta,
  formatMonthDay,
  formatMonthDayDot,
  formatPeriodShort,
  formatTravel,
  formatWon,
  isDeparture,
  objectParticle,
  sumTravel,
} from '@/utils/format'

/**
 * S03 여행 작업 화면 (화면 명세서 v3 S03-a~j). 편집할 때마다 바로 저장하고, 전체 "저장" 버튼은 없다.
 * - 일정 탭: 일차 칩, 그 일차의 항목 목록(끌어서 순서 변경), 관광지 검색·상세(AttractionSearchPanel), 고른 일차 지도.
 * - 지도 탭: 일차별 색 범례와 고른 일차 목록, 전체 일차 지도. (F05, 서버 호출 없음)
 * - 일정 편집 응답의 version 으로 바꿔 보관하고, 응답에 온 일차만 바꿔 그린다.
 * - version 충돌(T007)은 ConflictNotice 배너가 띄운다. 창의 입력값은 지우지 않는다.
 * - 로그인이 만료돼 저장하지 못한 값(utils/draft.js)이 있으면 다시 로그인한 뒤 그 창을 다시 열어 채운다.
 * - 검진(F09): 일차마다 응답의 validation 으로 칩 표시(✓/!), "통과"·"문제 N건"(B 의 ValidationBadge), 항목별 이유를 그린다.
 *   issues[].itemOrder 는 항목의 sortOrder 와 같고, null 이면 하루 전체 문제라 목록 위에 따로 보여 준다.
 *
 * B 담당과 맞물린 곳 (연동 후 채운다)
 * - 관광지 검색의 관심 분야 칩: 검색 API 에 관심 분야 조건이 생기면 유형 선택 대신 넣는다.
 * - "이 날 AI 대안 받기"(방장만): 출발지 창(StartPointDialog)에서 출발지를 고르거나 건너뛴 뒤
 *   B 의 S05 화면 /trips/:tripId/days/:dayId/ai-plans 로 간다. 출발지는 주소 쿼리(start, lat, lng)로 넘긴다.
 *
 * 관심 분야 (F07, B 의 GET /preferences)
 * - 내 관심 분야가 비어 있으면 상단에 안내 배너를 띄워 S04-d 로 보낸다. 동행자는 이 화면으로 먼저 들어오므로 꼭 보여야 한다.
 * - 상단 바에 "관심 분야 n/m명"을 보여 주고, 누르면 참여자 화면(모든 사람의 태그)으로 간다.
 * - 방장에게는 AI 버튼 옆에 아직 고르지 않은 사람을 알린다. 고르지 않은 사람은 AI 후보 점수에서 빠진다.
 * - 관심 분야는 표시만 하므로 못 읽어도 일정 화면은 그대로 쓴다.
 */
const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const trip = ref(null)
const loadError = ref('')
const tab = ref('schedule')
const selectedDayId = ref(null)

const isOwner = computed(() => trip.value?.myRole === 'OWNER')
const selectedDay = computed(() => trip.value?.days.find((day) => day.dayId === selectedDayId.value) ?? null)
const headerMeta = computed(() => {
  if (!trip.value) return ''
  const parts = [trip.value.sidoName, formatPeriodShort(trip.value.startDate, trip.value.endDate)]
  if (trip.value.budget != null) parts.push(`1인 예산 ${formatWon(trip.value.budget)}원`)
  return parts.join(' · ')
})
const AVATAR_COLORS = ['var(--accent-coral)', 'var(--accent-green)', 'var(--accent-blue)']
const avatars = computed(() => trip.value?.members.slice(0, 3) ?? [])
const moreMembers = computed(() => Math.max(0, (trip.value?.members.length ?? 0) - 3))

// ---------- 관심 분야 입력 현황 (F07) ----------
/** [{ mno, name, interestTags, submitted }]. 못 읽었으면 null 이라 배너와 현황을 그리지 않는다. */
const preferences = ref(null)
const submittedCount = computed(() => preferences.value?.filter((member) => member.submitted).length ?? 0)
const pendingMembers = computed(() => preferences.value?.filter((member) => !member.submitted) ?? [])
const myPreferenceMissing = computed(() =>
  Boolean(auth.member) && pendingMembers.value.some((member) => member.mno === auth.member.mno),
)
/** 방장에게 보여 줄 "아직 안 고른 사람" 이름 (나 빼고). */
const pendingOthers = computed(() =>
  pendingMembers.value.filter((member) => member.mno !== auth.member?.mno).map((member) => member.name),
)

async function loadPreferences() {
  try {
    preferences.value = await preferenceApi.getAll(route.params.tripId)
  } catch {
    preferences.value = null
  }
}

async function loadTrip() {
  loadError.value = ''
  try {
    trip.value = await tripApi.getDetail(route.params.tripId)
    // 고른 일차가 그대로 있으면 유지하고, 없으면 첫 일차를 고른다.
    if (!trip.value.days.some((day) => day.dayId === selectedDayId.value)) {
      selectedDayId.value = trip.value.days[0]?.dayId ?? null
    }
  } catch (failure) {
    loadError.value = failure.msg
    return
  }
  await loadPreferences()
}

// ---------- 알림 (화면 아래 가운데, 3초 뒤 사라짐) ----------
const toast = reactive({ text: '', ok: true })
let toastTimer = null
function showToast(text, ok = true) {
  toast.text = text
  toast.ok = ok
  clearTimeout(toastTimer)
  toastTimer = setTimeout(() => (toast.text = ''), 3000)
}

/** 저장 실패 문구. T007 은 배너가, 401 은 http.js 가 로그인 화면으로 보내므로 창에는 적지 않는다. */
function failureMessage(failure) {
  if (failure.resCode === 'T007' || failure.status === 401) return ''
  if (failure.resCode === 'C001' && Array.isArray(failure.body)) return '입력한 값을 다시 확인해주세요'
  return failure.msg
}

/** 일정 편집 응답(ScheduleChangeResponse)을 반영한다. 바뀐 일차만 바꿔 넣는다. */
function applyChange(result) {
  trip.value.version = result.version
  result.days.forEach((changed) => {
    const index = trip.value.days.findIndex((day) => day.dayId === changed.dayId)
    if (index >= 0) trip.value.days[index] = changed
  })
}

// ---------- 항목 추가·수정·삭제 ----------
const itemDialog = reactive({ open: false, mode: 'create', dayId: null, item: null, initial: null, saving: false, error: '' })

function openCreate(initial = null, dayId = selectedDayId.value) {
  Object.assign(itemDialog, { open: true, mode: 'create', dayId, item: null, initial, saving: false, error: '' })
}
function openEdit(item, initial = null) {
  Object.assign(itemDialog, { open: true, mode: 'edit', dayId: item.dayId, item, initial, saving: false, error: '' })
}
function closeItemDialog() {
  itemDialog.open = false
}

async function submitItem({ dayId, fields }) {
  itemDialog.saving = true
  itemDialog.error = ''
  try {
    const version = trip.value.version
    const result =
      itemDialog.mode === 'create'
        ? await scheduleApi.create(trip.value.tripId, dayId, fields, version)
        : await scheduleApi.update(trip.value.tripId, itemDialog.item.itemId, { ...fields, dayId }, version)
    applyChange(result)
    selectedDayId.value = dayId
    itemDialog.open = false
    showToast(itemDialog.mode === 'create' ? '일정에 추가했어요' : '저장됐어요')
  } catch (failure) {
    itemDialog.error = failureMessage(failure)
  } finally {
    itemDialog.saving = false
  }
}

// ---------- 관광지 검색에서 추가 ----------
const addingNo = ref(null)

/**
 * 고른 일차 마지막에 관광지 항목을 넣는다. 장소명·주소·좌표도 함께 보낸다.
 * (PR #10 이 들어오면 서버가 관광지 값으로 덮어쓰고, 체류·비용이 비면 관광지 기본값을 쓴다.)
 */
async function addAttraction({ attraction, stayMinutes, cost }) {
  if (!selectedDay.value || addingNo.value != null) return
  addingNo.value = attraction.attractionNo
  try {
    const fields = {
      attractionNo: attraction.attractionNo,
      placeName: attraction.title,
      address: attraction.address || null,
      latitude: attraction.latitude,
      longitude: attraction.longitude,
      stayMinutes: stayMinutes ?? null,
      cost: cost ?? null,
    }
    applyChange(await scheduleApi.create(trip.value.tripId, selectedDay.value.dayId, fields, trip.value.version))
    showToast(`${selectedDay.value.dayNo}일차에 추가했어요`)
  } catch (failure) {
    const message = failureMessage(failure)
    if (message) showToast(message, false)
  } finally {
    addingNo.value = null
  }
}

async function deleteItem() {
  if (!window.confirm(`'${itemDialog.item.placeName}'${objectParticle(itemDialog.item.placeName)} 일정에서 뺄까요?`)) return
  itemDialog.saving = true
  itemDialog.error = ''
  try {
    applyChange(await scheduleApi.deleteItem(trip.value.tripId, itemDialog.item.itemId, trip.value.version))
    itemDialog.open = false
    showToast('일정에서 뺐어요')
  } catch (failure) {
    itemDialog.error = failureMessage(failure)
  } finally {
    itemDialog.saving = false
  }
}

// ---------- 끌어서 순서 변경 ----------
const dragItems = ref(null) // 끄는 동안 보여줄 순서. 놓으면 서버에 보낸다.
const dragIndex = ref(-1)
const listItems = computed(() => dragItems.value ?? selectedDay.value?.items ?? [])

function onDragStart(index, event) {
  dragItems.value = [...selectedDay.value.items]
  dragIndex.value = index
  event.dataTransfer.effectAllowed = 'move'
}
function onDragOver(index) {
  if (dragIndex.value < 0 || index === dragIndex.value) return
  const items = [...dragItems.value]
  const [moved] = items.splice(dragIndex.value, 1)
  items.splice(index, 0, moved)
  dragItems.value = items
  dragIndex.value = index
}
async function onDragEnd() {
  const items = dragItems.value
  dragIndex.value = -1
  if (!items) return
  const before = selectedDay.value.items.map((item) => item.itemId)
  const after = items.map((item) => item.itemId)
  if (before.every((itemId, index) => itemId === after[index])) {
    dragItems.value = null
    return
  }
  try {
    applyChange(await scheduleApi.changeOrder(trip.value.tripId, selectedDayId.value, after, trip.value.version))
    showToast('순서를 바꿨어요')
  } catch (failure) {
    const message = failureMessage(failure)
    if (message) showToast(message, false)
  } finally {
    dragItems.value = null
  }
}

// ---------- AI 대안 출발지 (방장만) ----------
const startDialog = reactive({ open: false, initial: null })

function openStartDialog() {
  startDialog.initial = loadLastStart(trip.value.tripId)
  startDialog.open = true
}

/** 출발지(없으면 null)를 받아 S05 로 간다. 고른 출발지는 다음 일차를 위해 기억한다. */
function submitStart(start) {
  startDialog.open = false
  if (start) saveLastStart(trip.value.tripId, start)
  router.push({
    path: `/trips/${trip.value.tripId}/days/${selectedDay.value.dayId}/ai-plans`,
    query: toStartQuery(start),
  })
}

// ---------- 여행 정보 수정·삭제 (방장만) ----------
const menuOpen = ref(false)
const menuRoot = ref(null)

// 메뉴 밖을 누르면 닫는다.
function closeMenuOnOutside(event) {
  if (menuRoot.value && !menuRoot.value.contains(event.target)) menuOpen.value = false
}
onMounted(() => document.addEventListener('click', closeMenuOnOutside))
onBeforeUnmount(() => {
  document.removeEventListener('click', closeMenuOnOutside)
  clearTimeout(toastTimer)
})
const tripDialog = reactive({ open: false, title: '', budget: '', saving: false, error: '' })
const deleteDialog = reactive({ open: false, saving: false, error: '' })

function openTripEdit(initial = null) {
  menuOpen.value = false
  Object.assign(tripDialog, {
    open: true,
    title: initial?.title ?? trip.value.title,
    budget: initial?.budget ?? trip.value.budget ?? '',
    saving: false,
    error: '',
  })
}

async function submitTripEdit() {
  tripDialog.saving = true
  tripDialog.error = ''
  try {
    const result = await tripApi.update(trip.value.tripId, {
      title: tripDialog.title.trim(),
      budget: tripDialog.budget === '' ? null : Number(tripDialog.budget),
      expectedVersion: trip.value.version,
    })
    Object.assign(trip.value, { title: result.title, budget: result.budget, version: result.version })
    tripDialog.open = false
    showToast('저장됐어요')
  } catch (failure) {
    tripDialog.error = failureMessage(failure)
  } finally {
    tripDialog.saving = false
  }
}

function openDelete() {
  menuOpen.value = false
  Object.assign(deleteDialog, { open: true, saving: false, error: '' })
}

async function confirmDelete() {
  deleteDialog.saving = true
  deleteDialog.error = ''
  try {
    await tripApi.deleteTrip(trip.value.tripId, trip.value.version)
    router.push('/trips')
  } catch (failure) {
    deleteDialog.error = failureMessage(failure)
    deleteDialog.saving = false
  }
}

// ---------- 충돌 후 다시 불러오기, 만료 후 값 복원 ----------
async function reloadLatest() {
  dragItems.value = null
  await loadTrip()
  showToast('최신 일정을 불러왔어요')
}

/** 로그인 만료로 보관한 요청을 보고, 같은 창을 다시 열어 값을 채운다. 보낼 때는 지금 version 을 쓴다. */
function restoreDraft(draft) {
  const { method, url, body } = draft
  const values = { ...(body ?? {}) }
  delete values.expectedVersion

  const createMatch = method === 'post' && url.match(/^\/trips\/\d+\/days\/(\d+)\/items$/)
  const updateMatch = method === 'put' && url.match(/^\/trips\/\d+\/items\/(\d+)$/)
  if (createMatch) {
    const dayId = Number(createMatch[1])
    selectedDayId.value = dayId
    openCreate({ ...values, dayId }, dayId)
  } else if (updateMatch) {
    const item = trip.value.days.flatMap((day) => day.items).find((it) => it.itemId === Number(updateMatch[1]))
    if (!item) {
      showToast('보관한 항목이 지워져서 다시 채우지 못했어요', false)
      return
    }
    selectedDayId.value = item.dayId
    openEdit(item, { ...values, dayId: values.dayId ?? item.dayId })
  } else if (method === 'put' && /^\/trips\/\d+$/.test(url) && isOwner.value) {
    openTripEdit(values)
  } else {
    showToast('로그인이 만료되기 전의 작업을 다시 해주세요', false)
    return
  }
  showToast('작성 중이던 내용을 다시 채웠어요. 확인하고 저장해주세요')
}

onMounted(async () => {
  await loadTrip()
  if (!trip.value) return
  const draft = takeDraft(route.fullPath)
  if (draft) {
    await nextTick()
    restoreDraft(draft)
  }
})

// ---------- 표시 도우미 ----------
/** 장소 수. 출발지는 세지 않는다. */
const dayPlaceCount = computed(() => (selectedDay.value?.items ?? []).filter((item) => !isDeparture(item)).length)
const dayStayMinutes = computed(() =>
  (selectedDay.value?.items ?? []).reduce((sum, item) => sum + (item.stayMinutes ?? 0), 0),
)
/** 앞 장소에서 오는 자동차 이동 시간 (서버 travelMinutes, items 와 같은 순서). 끄는 중에는 순서가 달라 보이지 않는다. */
const travelOf = (index) =>
  dragItems.value ? null : (selectedDay.value?.travelMinutes?.[index] ?? null)
const dayTravelMinutes = computed(() => sumTravel(selectedDay.value?.travelMinutes))
const unknownCostCount = computed(
  () => (selectedDay.value?.items ?? []).filter((item) => item.cost == null).length,
)

// ---------- 검진(F09) ----------
const issuesOf = (day) => day?.validation?.issues ?? []
/** 검진 상태 → 표시 종류. pass(✓), warning·error(!) */
const STATUS_KIND = { PASS: 'pass', HAS_WARNINGS: 'warning', HAS_ERRORS: 'error' }
/** 일차 칩 표시: 항목이 없는 날은 표시하지 않는다. */
const dayMark = (day) => (day.items.length ? (STATUS_KIND[day.validation?.status] ?? null) : null)
const dayIssues = computed(() => issuesOf(selectedDay.value).filter((issue) => issue.itemOrder == null))
/** sortOrder → 그 항목의 문제 목록. 끌어서 옮기는 중에도 저장된 순서 기준으로 찾는다. */
const issuesByOrder = computed(() => {
  const map = new Map()
  for (const issue of issuesOf(selectedDay.value)) {
    if (issue.itemOrder == null) continue
    map.set(issue.itemOrder, [...(map.get(issue.itemOrder) ?? []), issue])
  }
  return map
})
</script>

<template>
  <div class="workspace">
    <ConflictNotice @reload="reloadLatest" />

    <header class="topbar">
      <div class="title-area">
        <AppLogo compact />
        <span class="divider" />
        <div v-if="trip">
          <p class="meta">{{ headerMeta }}</p>
          <h1>{{ trip.title }}</h1>
        </div>
      </div>

      <div v-if="trip" class="tools">
        <div class="tabs" role="tablist">
          <button
            type="button"
            role="tab"
            :aria-selected="tab === 'schedule'"
            :class="{ active: tab === 'schedule' }"
            @click="tab = 'schedule'"
          >
            일정
          </button>
          <button type="button" role="tab" :aria-selected="tab === 'map'" :class="{ active: tab === 'map' }" @click="tab = 'map'">
            지도
          </button>
        </div>
        <RouterLink
          v-if="preferences"
          :to="`/trips/${trip.tripId}/members`"
          class="pref-status"
          :class="{ done: submittedCount === preferences.length }"
          :title="'관심 분야를 고른 사람 · 누르면 일행별 태그를 볼 수 있어요'"
        >
          관심 분야 {{ submittedCount }}/{{ preferences.length }}명
        </RouterLink>
        <RouterLink
          :to="`/trips/${trip.tripId}/members`"
          class="avatars"
          :title="trip.members.map((member) => member.name).join(', ')"
          :aria-label="`참여자 ${trip.members.length}명 · 초대 코드 보기`"
        >
          <span
            v-for="(member, index) in avatars"
            :key="member.mno"
            class="avatar"
            :style="{ background: AVATAR_COLORS[index % AVATAR_COLORS.length] }"
          >
            {{ member.name.charAt(0) }}
          </span>
          <span v-if="moreMembers" class="avatar more">+{{ moreMembers }}</span>
        </RouterLink>
        <div v-if="isOwner" ref="menuRoot" class="menu-root">
          <button type="button" class="more-button" aria-label="여행 메뉴" :aria-expanded="menuOpen" @click="menuOpen = !menuOpen">
            ⋯
          </button>
          <div v-if="menuOpen" class="dropdown" role="menu">
            <button type="button" role="menuitem" @click="openTripEdit()">여행 정보 수정</button>
            <button type="button" role="menuitem" @click="openDelete">여행 삭제</button>
          </div>
        </div>
      </div>
    </header>

    <p v-if="loadError" class="load-error error-msg" role="alert">{{ loadError }}</p>

    <div v-if="trip && myPreferenceMissing" class="pref-banner" role="status">
      <span>아직 내 관심 분야를 고르지 않았어요. 골라야 AI 대안에 내 취향이 반영돼요.</span>
      <RouterLink :to="{ path: `/trips/${trip.tripId}/members`, query: { edit: 'preference' } }" class="btn btn-primary">
        관심 분야 고르기
      </RouterLink>
    </div>

    <!-- 일정 탭 (S03-a·b) -->
    <main v-if="trip && tab === 'schedule'" class="schedule-grid">
      <section class="day-panel">
        <div class="day-chips">
          <button
            v-for="day in trip.days"
            :key="day.dayId"
            type="button"
            class="chip"
            :class="{ active: day.dayId === selectedDayId }"
            @click="selectedDayId = day.dayId"
          >
            {{ day.dayNo }}일차<template v-if="day.dayId === selectedDayId"> · {{ formatMonthDayDot(day.date) }}</template>
            <span
              v-if="dayMark(day)"
              class="chip-mark"
              :class="dayMark(day)"
              :title="dayMark(day) === 'pass' ? '검진 통과' : '검진 문제 있음'"
            ><span aria-hidden="true">{{ dayMark(day) === 'pass' ? '✓' : '!' }}</span><span class="sr-only">{{
              dayMark(day) === 'pass' ? '검진 통과' : '검진 문제 있음'
            }}</span></span>
          </button>
        </div>

        <template v-if="selectedDay">
          <div class="day-summary">
            <span>{{ formatMonthDay(selectedDay.date) }} · 장소 {{ dayPlaceCount }}곳</span>
            <span class="summary-right">
              <ValidationBadge :validation="selectedDay.validation" compact />
              <span v-if="dayStayMinutes">하루 {{ formatDuration(dayStayMinutes) }}</span>
              <span v-if="dayTravelMinutes">이동 {{ formatDuration(dayTravelMinutes) }}</span>
            </span>
          </div>
          <ul v-if="dayIssues.length" class="day-issues">
            <li v-for="issue in dayIssues" :key="issue.ruleCode" :class="issue.severity === 'ERROR' ? 'error' : 'warning'">
              ! {{ issue.message }}
            </li>
          </ul>

          <ol v-if="listItems.length" class="items">
            <li
              v-for="(item, index) in listItems"
              :key="item.itemId"
              class="item"
              :class="{ dragging: index === dragIndex }"
              draggable="true"
              @dragstart="onDragStart(index, $event)"
              @dragover.prevent="onDragOver(index)"
              @drop.prevent
              @dragend="onDragEnd"
            >
              <span class="handle" aria-hidden="true">⋮⋮</span>
              <span class="num">{{ index + 1 }}</span>
              <div class="item-body">
                <span v-if="formatTravel(travelOf(index))" class="item-travel">{{
                  formatTravel(travelOf(index))
                }}</span>
                <strong>
                  {{ item.placeName }}
                  <span v-if="!hasCoords(item)" class="tag">지도에 표시되지 않아요</span>
                </strong>
                <span class="item-meta">{{ formatItemMeta(item) }}</span>
                <p v-if="item.memo" class="memo">{{ item.memo }}</p>
                <p
                  v-for="issue in issuesByOrder.get(item.sortOrder) ?? []"
                  :key="issue.ruleCode"
                  class="item-issue"
                  :class="issue.severity === 'ERROR' ? 'error' : 'warning'"
                >
                  ! {{ issue.message }}
                </p>
              </div>
              <button type="button" class="item-more" :aria-label="`${item.placeName} 수정`" @click="openEdit(item)">⋯</button>
            </li>
          </ol>
          <div v-else class="empty">
            <span class="empty-mark" />
            <strong>이 날은 아직 일정이 없어요</strong>
            <p>관광지를 찾아 추가하거나<br />직접 추가해보세요</p>
          </div>

          <footer class="day-footer">
            <div class="cost">
              <span>이 날 비용 합계 <b>{{ formatWon(selectedDay.totalCost) }}원</b> · 1인 기준</span>
              <span v-if="unknownCostCount" class="pill">비용 미입력 {{ unknownCostCount }}곳</span>
            </div>
            <div class="footer-actions">
              <button type="button" class="btn btn-secondary" @click="openCreate()">+ 직접 추가</button>
              <button
                v-if="isOwner"
                type="button"
                class="btn btn-primary ai"
                @click="openStartDialog"
              >
                이 날 AI 대안 받기
              </button>
            </div>
            <p v-if="isOwner && pendingOthers.length" class="pref-pending">
              {{ pendingOthers.join(', ') }}님은 아직 관심 분야를 고르지 않아 AI 대안에 반영되지 않아요
            </p>
          </footer>
        </template>
      </section>

      <AttractionSearchPanel
        :sido-code="trip.sidoCode"
        :sido-name="trip.sidoName"
        :day="selectedDay"
        :adding-no="addingNo"
        @add="addAttraction"
      />

      <section class="map-panel">
        <TripMap :days="trip.days" :selected-day-id="selectedDayId" mode="day" />
      </section>
    </main>

    <!-- 지도 탭 (S03-i·j) -->
    <main v-else-if="trip && tab === 'map'" class="map-grid">
      <section class="legend-panel">
        <div class="legend">
          <p class="legend-title">일차별 색</p>
          <div class="legend-chips">
            <button
              v-for="day in trip.days"
              :key="day.dayId"
              type="button"
              class="chip"
              :class="{ active: day.dayId === selectedDayId, none: day.items.length === 0 }"
              @click="selectedDayId = day.dayId"
            >
              <i class="dot" :style="{ background: day.items.length ? dayColor(day.dayNo) : 'transparent' }" />
              {{ day.dayNo }}일차<template v-if="day.items.length === 0"> · 없음</template>
            </button>
          </div>
        </div>
        <ol v-if="selectedDay?.items.length" class="map-items">
          <li v-for="item in selectedDay.items" :key="item.itemId">
            <span class="num" :style="{ background: dayColor(selectedDay.dayNo) }">{{ item.sortOrder }}</span>
            <div class="item-body">
              <strong>
                {{ item.placeName }}
                <span v-if="!hasCoords(item)" class="tag">지도에 표시되지 않아요</span>
              </strong>
              <span class="item-meta">{{ formatItemMeta(item) }}</span>
            </div>
          </li>
        </ol>
        <p v-else class="map-empty">이 날은 아직 일정이 없어요</p>
        <div v-if="isOwner" class="share">
          <RouterLink :to="{ path: '/posts/new', query: { tripId: trip.tripId } }" class="btn btn-primary">게시판에 공유</RouterLink>
          <span>방장에게만 보여요</span>
        </div>
      </section>
      <section class="map-panel">
        <TripMap :days="trip.days" :selected-day-id="selectedDayId" mode="all" />
      </section>
    </main>

    <ItemFormDialog
      v-if="itemDialog.open"
      :mode="itemDialog.mode"
      :days="trip.days"
      :day-id="itemDialog.dayId"
      :item="itemDialog.item"
      :initial="itemDialog.initial"
      :saving="itemDialog.saving"
      :error-msg="itemDialog.error"
      @submit="submitItem"
      @delete="deleteItem"
      @close="closeItemDialog"
    />

    <StartPointDialog
      v-if="startDialog.open"
      :day-label="`${selectedDay.dayNo}일차`"
      :initial="startDialog.initial"
      @submit="submitStart"
      @close="startDialog.open = false"
    />

    <!-- S03-g 여행 정보 수정 -->
    <ModalDialog v-if="tripDialog.open" title="여행 정보 수정" :busy="tripDialog.saving" @close="tripDialog.open = false">
      <form id="trip-form" class="trip-form" @submit.prevent="submitTripEdit">
        <label class="field">
          <span class="field-label">제목</span>
          <input v-model="tripDialog.title" class="field-input" required maxlength="50" />
        </label>
        <label class="field">
          <span class="field-label">예산 <span class="optional">(1인 기준)</span></span>
          <input v-model="tripDialog.budget" class="field-input" type="number" min="0" step="1" placeholder="비워두면 예산 없음" />
        </label>
        <div class="readonly">
          <div><span>지역 · 읽기 전용</span><b>{{ trip.sidoName }}</b></div>
          <div><span>기간 · 읽기 전용</span><b>{{ formatPeriodShort(trip.startDate, trip.endDate) }}</b></div>
        </div>
        <p v-if="tripDialog.error" class="error-msg" role="alert">{{ tripDialog.error }}</p>
      </form>
      <template #actions>
        <button type="submit" form="trip-form" class="btn btn-primary" :disabled="tripDialog.saving">저장</button>
      </template>
    </ModalDialog>

    <!-- S03-h 여행 삭제 확인 -->
    <ModalDialog v-if="deleteDialog.open" :busy="deleteDialog.saving" :width="420" @close="deleteDialog.open = false">
      <div class="confirm">
        <h2>‘{{ trip.title }}’{{ objectParticle(trip.title) }} 삭제할까요?</h2>
        <p>일차, 일정, 참여자가 함께 지워져요. 게시글에 공유한 일정은 남아요.</p>
        <p v-if="deleteDialog.error" class="error-msg" role="alert">{{ deleteDialog.error }}</p>
      </div>
      <template #actions>
        <button type="button" class="btn btn-secondary" :disabled="deleteDialog.saving" @click="deleteDialog.open = false">
          취소
        </button>
        <button type="button" class="btn btn-primary" :disabled="deleteDialog.saving" @click="confirmDelete">삭제</button>
      </template>
    </ModalDialog>

    <p v-if="toast.text" class="toast" :class="{ fail: !toast.ok }" role="status">{{ toast.text }}</p>
  </div>
</template>

<style scoped>
.workspace {
  display: flex;
  flex-direction: column;
  height: 100vh;
}

/* 상단 바 */
.topbar {
  display: flex;
  flex-shrink: 0;
  align-items: center;
  justify-content: space-between;
  height: 64px;
  padding: 0 28px;
  border-bottom: 1px solid var(--line);
}
.title-area {
  display: flex;
  align-items: center;
  gap: 14px;
  min-width: 0;
}
.divider {
  width: 1px;
  height: 24px;
  background: #e2e1dc;
}
.title-area .meta {
  margin: 0;
  font-size: 12px;
  font-weight: 600;
  color: var(--text-sub);
}
.title-area h1 {
  margin: 0;
  overflow: hidden;
  font-size: 16px;
  font-weight: 700;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.tools {
  display: flex;
  align-items: center;
  gap: 12px;
}
.tabs {
  display: flex;
  padding: 4px;
  border-radius: var(--radius-pill);
  background: var(--surface-soft-2);
}
.tabs button {
  padding: 7px 16px;
  border: none;
  border-radius: var(--radius-pill);
  background: none;
  font-size: 13px;
  font-weight: 600;
  color: var(--text-sub);
  cursor: pointer;
}
.tabs button.active {
  background: var(--surface);
  font-weight: 700;
  color: var(--ink);
}
.avatars {
  display: flex;
  text-decoration: none;
}
/* 관심 분야 입력 현황 (F07) */
.pref-status {
  padding: 6px 12px;
  font-size: 12px;
  font-weight: 700;
  color: var(--validation-warning);
  text-decoration: none;
  white-space: nowrap;
  background: var(--validation-warning-soft);
  border-radius: var(--radius-pill);
}
.pref-status.done {
  color: var(--validation-pass);
  background: var(--validation-pass-soft);
}
.pref-banner {
  display: flex;
  flex-shrink: 0;
  gap: 16px;
  align-items: center;
  justify-content: space-between;
  padding: 10px 28px;
  font-size: 14px;
  font-weight: 600;
  color: var(--text-strong);
  background: var(--validation-warning-soft);
  border-bottom: 1px solid var(--line);
}
.pref-banner .btn {
  flex-shrink: 0;
  height: 36px;
  padding: 0 16px;
  font-size: 13px;
}
.pref-pending {
  margin: 0;
  font-size: 12px;
  color: var(--validation-warning);
}
.avatar {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 30px;
  height: 30px;
  border: 2px solid var(--surface);
  border-radius: 50%;
  color: #fff;
  font-size: 12px;
  font-weight: 700;
}
.avatar + .avatar {
  margin-left: -8px;
}
.avatar.more {
  background: var(--surface-soft-2);
  color: var(--text-label);
}
.menu-root {
  position: relative;
}
.more-button {
  width: 36px;
  height: 36px;
  border: none;
  border-radius: 50%;
  background: var(--surface-soft-2);
  font-weight: 800;
  cursor: pointer;
}
.dropdown {
  position: absolute;
  top: 44px;
  right: 0;
  z-index: 20;
  display: flex;
  flex-direction: column;
  width: 170px;
  padding: 8px;
  border-radius: 16px;
  background: var(--surface);
  box-shadow: rgba(0, 0, 0, 0.15) 0 12px 32px;
}
.dropdown button {
  padding: 12px 14px;
  border: none;
  border-radius: 10px;
  background: none;
  font-size: 14px;
  font-weight: 600;
  text-align: left;
  cursor: pointer;
}
.dropdown button:hover {
  background: var(--surface-soft);
}
.load-error {
  margin: 24px 28px;
}

/* 일정 탭: 일정 440 / 검색 340 / 지도 */
.schedule-grid,
.map-grid {
  display: grid;
  flex: 1;
  min-height: 0;
}
.schedule-grid {
  grid-template-columns: 440px 340px 1fr;
}
.map-grid {
  grid-template-columns: 400px 1fr;
}
.day-panel,
.legend-panel {
  display: flex;
  flex-direction: column;
  min-height: 0;
  border-right: 1px solid var(--line);
}
.day-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  padding: 16px 20px 0;
}
.chip {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 8px 12px;
  border: none;
  border-radius: var(--radius-pill);
  background: var(--surface-soft-2);
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
}
.chip.active {
  background: var(--ink);
  color: #fff;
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
.chip-mark {
  font-size: 12px;
  font-weight: 800;
}
.chip-mark.pass {
  color: var(--validation-pass);
}
.chip-mark.warning {
  color: var(--validation-warning);
}
.chip-mark.error {
  color: var(--validation-error);
}
.day-summary {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 14px 20px;
  border-bottom: 1px solid var(--line);
  font-size: 12px;
  color: var(--text-sub);
}
.summary-right {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}
.day-issues {
  margin: 0;
  padding: 10px 20px;
  border-bottom: 1px solid var(--line);
  list-style: none;
  font-size: 12px;
  font-weight: 600;
}
.item-issue {
  margin: 6px 0 0;
  padding: 6px 10px;
  border-radius: 10px;
  font-size: 12px;
  font-weight: 600;
}
.day-issues .error,
.item-issue.error {
  color: var(--validation-error);
}
.day-issues .warning,
.item-issue.warning {
  color: var(--validation-warning);
}
.item-issue.error {
  background: var(--validation-error-soft);
}
.item-issue.warning {
  background: var(--validation-warning-soft);
}
.items,
.map-items {
  flex: 1;
  margin: 0;
  padding: 4px 20px;
  overflow-y: auto;
  list-style: none;
}
.item {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 10px 0;
  background: var(--surface);
  cursor: grab;
}
.item.dragging {
  opacity: 0.4;
}
.handle {
  padding-top: 3px;
  font-size: 14px;
  letter-spacing: -2px;
  color: var(--line-dashed);
}
.num {
  display: flex;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
  width: 24px;
  height: 24px;
  border-radius: 50%;
  background: var(--ink);
  color: #fff;
  font-size: 12px;
  font-weight: 700;
}
.item-body {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-width: 0;
}
.item-body strong {
  font-size: 15px;
}
.item-meta {
  margin-top: 2px;
  font-size: 13px;
  color: var(--text-sub);
}
.item-travel {
  margin-bottom: 2px;
  font-size: 12px;
  font-weight: 600;
  color: var(--text-sub);
}
.tag {
  margin-left: 6px;
  padding: 2px 8px;
  border-radius: var(--radius-pill);
  background: var(--surface-soft-2);
  font-size: 11px;
  font-weight: 700;
  color: var(--text-label);
  white-space: nowrap;
}
.memo {
  margin: 6px 0 0;
  padding: 6px 10px;
  border-radius: 8px;
  background: var(--surface-soft);
  font-size: 13px;
  color: var(--text-label);
}
.item-more {
  border: none;
  background: none;
  font-size: 16px;
  color: var(--text-muted);
  cursor: pointer;
}
.empty {
  display: flex;
  flex: 1;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 14px;
  padding: 0 40px;
  text-align: center;
}
.empty-mark {
  width: 56px;
  height: 56px;
  border: 2px dashed var(--line-dashed);
  border-radius: 50%;
}
.empty strong {
  font-size: 20px;
  font-weight: 800;
  letter-spacing: -0.03em;
}
.empty p {
  margin: 0;
  font-size: 14px;
  line-height: 1.6;
  color: var(--text-sub);
}
.day-footer {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 14px 20px;
  border-top: 1px solid var(--line);
}
.cost {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 13px;
  color: var(--text-sub);
}
.cost b {
  color: var(--ink);
}
.pill {
  padding: 3px 8px;
  border-radius: var(--radius-pill);
  background: var(--surface-soft-2);
  font-weight: 700;
  color: var(--ink);
}
.footer-actions {
  display: flex;
  gap: 8px;
}
.footer-actions .btn {
  flex: 1;
  height: 44px;
  font-size: 14px;
}
.footer-actions .ai {
  flex: 1.4;
}

.map-panel {
  position: relative;
  min-height: 0;
}

/* 지도 탭: 범례·목록 400 / 지도 */
.legend {
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 18px 24px;
  border-bottom: 1px solid var(--line);
}
.legend-title {
  margin: 0;
  font-size: 13px;
  font-weight: 600;
  color: var(--text-sub);
}
.legend-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}
.legend-chips .chip {
  padding: 7px 12px;
}
.legend-chips .chip.none:not(.active) {
  color: var(--text-placeholder);
}
.dot {
  width: 10px;
  height: 10px;
  border: 1px solid var(--surface);
  border-radius: 50%;
}
.chip.none .dot {
  border: 2px dashed var(--line-dashed);
}
.map-items {
  padding: 6px 24px;
}
.map-items li {
  display: flex;
  gap: 14px;
  padding: 13px 0;
  border-bottom: 1px solid var(--line);
}
.share {
  display: flex;
  flex: none;
  flex-direction: column;
  gap: 6px;
  margin-top: auto;
  padding: 18px 24px;
  border-top: 1px solid var(--line);
  font-size: 12px;
  color: var(--text-muted);
  text-align: center;
}
.map-empty {
  margin: 24px;
  font-size: 14px;
  color: var(--text-muted);
}

/* 창 */
.trip-form {
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.readonly {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
}
.readonly div {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 14px 16px;
  border-radius: var(--radius-field);
  background: var(--surface-soft);
  font-size: 15px;
}
.readonly span {
  font-size: 12px;
  font-weight: 600;
  color: var(--text-muted);
}
.confirm h2 {
  margin: 0 0 8px;
  font-size: 20px;
  font-weight: 800;
  letter-spacing: -0.03em;
}
.confirm p {
  margin: 0 0 8px;
  font-size: 14px;
  line-height: 1.6;
  color: var(--text-sub);
}

/* 알림 */
.toast {
  position: fixed;
  bottom: 28px;
  left: 50%;
  z-index: 70;
  margin: 0;
  padding: 12px 20px;
  border-radius: var(--radius-pill);
  background: var(--ink);
  color: #fff;
  font-size: 14px;
  font-weight: 600;
  transform: translateX(-50%);
}
.toast::before {
  content: '✓ ';
}
.toast.fail::before {
  content: '! ';
}

/* 좁은 화면: 위에서 아래로 쌓는다 */
@media (max-width: 1100px) {
  .workspace {
    height: auto;
    min-height: 100vh;
  }
  .schedule-grid,
  .map-grid {
    grid-template-columns: 1fr;
  }
  .day-panel,
  .legend-panel {
    border-right: none;
    border-bottom: 1px solid var(--line);
  }
  .map-panel {
    height: 420px;
  }
}
</style>
