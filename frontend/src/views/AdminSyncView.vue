<script setup>
import { computed, onMounted, ref } from 'vue'

import { getSidos } from '@/api/attraction'
import * as syncApi from '@/api/attractionSync'
import { useAuthStore } from '@/stores/auth'

/**
 * S09 관리자 · 관광지 동기화 (F14). 경로 /admin/attraction-syncs, ADMIN 만 (라우터 가드 + 서버 /api/admin/**).
 * 공통 헤더 없이 관리자용 검정 상단 바를 쓴다. 다른 화면에서 들어오는 메뉴는 두지 않는다 (화면명세서 "별도 진입").
 *
 * - 시도를 고르고 실행한다. "전체 다시 받기"는 fullSync (마지막 성공 이후가 아니라 처음부터).
 * - 실행을 누르면 버튼이 "실행 중…"이 되고, 잠시 뒤 기록을 다시 읽어 "● 실행 중" 행을 보여 준다 (S09-a).
 * - 409 G004 "이미 같은 시도를 동기화하고 있어요", 502 G003 "관광공사 API 응답이 없어요" 배너 (S09-b).
 *   실패 원인은 기록의 errorMessage 로 행 아래에 보여 준다 (명세 F14 "화면이 실패 원인과 기록을 보여준다").
 */
const auth = useAuthStore()

const BANNERS = {
  G004: '이미 같은 시도를 동기화하고 있어요',
  G003: '관광공사 API 응답이 없어요',
}
const STATUS_LABELS = { RUNNING: '● 실행 중', SUCCESS: '✓ 완료', FAILED: '! 실패' }
/** 시범 지역 제주를 먼저 고른다. */
const DEFAULT_SIDO = 39

const sidos = ref([])
const sidoCode = ref(DEFAULT_SIDO)
const fullSync = ref(false)
const running = ref(false)
const logs = ref([])
const banner = ref(null)
const lastResult = ref(null)

const sidoNames = computed(() => Object.fromEntries(sidos.value.map((sido) => [sido.sidoCode, sido.sidoName])))

async function loadLogs() {
  try {
    logs.value = await syncApi.getLogs(20)
  } catch (failure) {
    banner.value = { text: failure.msg, code: failure.status }
  }
}

async function run() {
  if (running.value) return
  running.value = true
  banner.value = null
  lastResult.value = null
  // 실행 중인 행이 보이도록 기록을 한 번 더 읽는다.
  const peek = setTimeout(loadLogs, 800)
  try {
    lastResult.value = await syncApi.sync(sidoCode.value, fullSync.value)
  } catch (failure) {
    banner.value = { text: BANNERS[failure.resCode] ?? failure.msg, code: failure.status }
  } finally {
    clearTimeout(peek)
    running.value = false
    await loadLogs()
  }
}

/** '2026-12-10T14:02:31' → '2026.12.10 14:02' */
function formatTime(value) {
  if (!value) return ''
  const [date, time] = value.split('T')
  return `${date.replaceAll('-', '.')} ${time.slice(0, 5)}`
}

function count(log, value) {
  return log.status === 'RUNNING' ? '—' : value.toLocaleString('ko-KR')
}

onMounted(async () => {
  try {
    sidos.value = await getSidos()
  } catch (failure) {
    banner.value = { text: failure.msg, code: failure.status }
  }
  await loadLogs()
})
</script>

<template>
  <div class="admin">
    <header class="topbar">
      <div class="brand">
        <RouterLink to="/" class="logo" aria-label="취향합 첫 화면">합</RouterLink>
        <span class="name">취향합</span>
        <span class="role">관리자</span>
      </div>
      <span class="email">{{ auth.member?.email }}</span>
    </header>

    <main class="content">
      <h1>관광지 데이터 동기화</h1>

      <div v-if="banner" class="banner" role="alert">
        <span class="mark" aria-hidden="true">!</span>
        <span class="text">{{ banner.text }}</span>
        <span v-if="banner.code" class="code">{{ banner.code }}</span>
        <button type="button" class="close" aria-label="닫기" @click="banner = null">×</button>
      </div>

      <form class="panel" @submit.prevent="run">
        <label class="field">
          <span class="field-label">시도</span>
          <select v-model.number="sidoCode" :disabled="running">
            <option v-for="sido in sidos" :key="sido.sidoCode" :value="sido.sidoCode">{{ sido.sidoName }}</option>
          </select>
        </label>
        <label class="check">
          <input v-model="fullSync" type="checkbox" :disabled="running" />
          전체 다시 받기
        </label>
        <button type="submit" class="btn btn-primary run" :disabled="running || !sidos.length">
          {{ running ? '실행 중…' : '실행' }}
        </button>
      </form>

      <p v-if="lastResult" class="result" role="status">
        {{ sidoNames[lastResult.sidoCode] ?? lastResult.sidoCode }} 동기화를 마쳤어요 · 받은 변경
        {{ lastResult.fetchedCount.toLocaleString('ko-KR') }}건 중 추가 {{ lastResult.insertedCount }} · 갱신
        {{ lastResult.updatedCount }} · 건너뜀 {{ lastResult.skippedCount }}
      </p>

      <div class="table" role="table" aria-label="최근 동기화 기록">
        <div class="row head" role="row">
          <span role="columnheader">실행 시각</span>
          <span role="columnheader">시도</span>
          <span role="columnheader">추가</span>
          <span role="columnheader">갱신</span>
          <span role="columnheader">건너뜀</span>
          <span role="columnheader">상태</span>
        </div>
        <div v-for="log in logs" :key="log.syncId" class="row" role="row">
          <span role="cell">
            {{ formatTime(log.startedAt) }}
            <small v-if="log.requestedBy == null">자동</small>
          </span>
          <span role="cell">{{ sidoNames[log.sidoCode] ?? log.sidoCode }}</span>
          <span role="cell">{{ count(log, log.insertedCount) }}</span>
          <span role="cell">{{ count(log, log.updatedCount) }}</span>
          <span role="cell">{{ count(log, log.skippedCount) }}</span>
          <span role="cell" class="status" :class="log.status.toLowerCase()">{{ STATUS_LABELS[log.status] }}</span>
          <span v-if="log.status === 'FAILED' && log.errorMessage" class="error" role="cell">{{ log.errorMessage }}</span>
        </div>
        <p v-if="!logs.length" class="empty">아직 동기화 기록이 없어요</p>
      </div>
    </main>
  </div>
</template>

<style scoped>
.admin {
  min-height: 100vh;
  background: var(--surface);
}
.topbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: 72px;
  padding: 0 40px;
  background: var(--ink);
  color: #fff;
}
.brand {
  display: flex;
  align-items: center;
  gap: 12px;
}
.logo {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  border-radius: 10px;
  background: #fff;
  color: var(--ink);
  font-size: 16px;
  font-weight: 800;
  text-decoration: none;
}
.name {
  font-size: 20px;
  font-weight: 800;
  letter-spacing: -0.04em;
}
.role {
  padding: 4px 10px;
  border-radius: var(--radius-pill);
  background: #fff;
  color: var(--ink);
  font-size: 12px;
  font-weight: 800;
}
.email {
  font-size: 14px;
  color: #c9c8c2;
}
.content {
  display: flex;
  flex-direction: column;
  gap: 28px;
  max-width: 1280px;
  margin: 0 auto;
  padding: 40px 96px;
}
h1 {
  margin: 0;
  font-size: 28px;
  font-weight: 800;
  letter-spacing: -0.04em;
}
.banner {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 18px 22px;
  border-radius: 18px;
  background: var(--ink);
  color: #fff;
}
.banner .mark {
  display: flex;
  flex: none;
  align-items: center;
  justify-content: center;
  width: 26px;
  height: 26px;
  border-radius: 50%;
  background: #fff;
  color: var(--ink);
  font-weight: 800;
}
.banner .text {
  flex: 1;
  font-size: 16px;
  font-weight: 700;
}
.banner .code {
  font-family: ui-monospace, Menlo, monospace;
  font-size: 12px;
  color: #b9b8b3;
}
.banner .close {
  border: none;
  background: none;
  color: #fff;
  font-size: 18px;
  cursor: pointer;
}
.panel {
  display: flex;
  align-items: flex-end;
  gap: 16px;
  padding: 24px;
  border-radius: var(--radius-card);
  background: var(--surface-soft);
}
.field {
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.field-label {
  font-size: 13px;
  font-weight: 600;
  color: var(--text-label);
}
select {
  width: 240px;
  height: 48px;
  padding: 0 14px;
  border: none;
  border-radius: 12px;
  background: var(--surface);
  font-size: 15px;
}
.check {
  display: flex;
  align-items: center;
  gap: 8px;
  height: 48px;
  font-size: 15px;
  font-weight: 600;
  cursor: pointer;
}
.check input {
  width: 20px;
  height: 20px;
  accent-color: var(--ink);
}
.run {
  margin-left: auto;
}
.result {
  margin: -12px 0 0;
  font-size: 14px;
  color: var(--text-sub);
}
.table {
  display: flex;
  flex-direction: column;
}
.row {
  display: grid;
  grid-template-columns: 1.4fr 1.2fr 0.7fr 0.7fr 0.7fr 0.8fr;
  align-items: center;
  padding: 16px;
  border-bottom: 1px solid var(--line);
  font-size: 15px;
}
.row.head {
  padding: 12px 16px;
  border-bottom-color: var(--stripe-2);
  font-size: 13px;
  font-weight: 700;
  color: var(--text-sub);
}
.row small {
  margin-left: 6px;
  font-size: 12px;
  color: var(--text-muted);
}
.status {
  font-weight: 700;
}
.status.failed {
  color: var(--validation-error);
}
.error {
  grid-column: 1 / -1;
  margin-top: 6px;
  font-size: 13px;
  color: var(--text-sub);
}
.empty {
  padding: 24px 16px;
  margin: 0;
  color: var(--text-muted);
}
</style>
