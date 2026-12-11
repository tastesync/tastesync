<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'

import * as tripApi from '@/api/trip'
import { formatMonthDay, formatPeriod, formatWon } from '@/utils/format'
import { ROLE_LABELS } from '@/utils/tripPolicy'

/**
 * S03 여행 작업 화면의 임시판 (F03). 여행 정보, 참여자, 일차 목록과 방장의 정보 수정·삭제만 있다.
 * 일정 편집(F04), 지도(F05), 검진 배지는 5일차에 이 화면을 다시 만들며 붙인다.
 */
const route = useRoute()
const router = useRouter()

const trip = ref(null)
const errorMsg = ref('')
const conflict = ref(false)

const editing = ref(false)
const editForm = reactive({ title: '', budget: '' })
const saving = ref(false)

const isOwner = computed(() => trip.value?.myRole === 'OWNER')

async function loadTrip() {
  errorMsg.value = ''
  conflict.value = false
  try {
    trip.value = await tripApi.getDetail(route.params.tripId)
  } catch (failure) {
    errorMsg.value = failure.msg
  }
}

function clickEdit() {
  editForm.title = trip.value.title
  editForm.budget = trip.value.budget ?? ''
  editing.value = true
}

/** version 충돌(T007)이면 입력값은 그대로 두고 최신 정보 다시 불러오기를 안내한다. */
function handleSaveFailure(failure) {
  if (failure.resCode === 'T007') {
    conflict.value = true
  } else {
    errorMsg.value = failure.msg
  }
}

async function submitEdit() {
  errorMsg.value = ''
  saving.value = true
  try {
    const result = await tripApi.update(trip.value.tripId, {
      title: editForm.title.trim(),
      budget: editForm.budget === '' ? null : Number(editForm.budget),
      expectedVersion: trip.value.version,
    })
    Object.assign(trip.value, { title: result.title, budget: result.budget, version: result.version })
    editing.value = false
  } catch (failure) {
    handleSaveFailure(failure)
  } finally {
    saving.value = false
  }
}

async function clickDelete() {
  if (!window.confirm(`'${trip.value.title}' 여행을 지울까요? 일정과 참여자 정보가 모두 지워집니다.`)) return
  try {
    await tripApi.deleteTrip(trip.value.tripId, trip.value.version)
    router.push('/trips')
  } catch (failure) {
    handleSaveFailure(failure)
  }
}

onMounted(loadTrip)
</script>

<template>
  <main class="workspace">
    <RouterLink to="/trips" class="back">‹ 내 여행</RouterLink>

    <p v-if="errorMsg" class="error" role="alert">{{ errorMsg }}</p>
    <p v-if="conflict" class="conflict" role="alert">
      다른 참여자가 먼저 수정했어요.
      <button type="button" @click="loadTrip">최신 일정 다시 불러오기</button>
    </p>

    <template v-if="trip">
      <section class="info">
        <form v-if="editing" class="edit" @submit.prevent="submitEdit">
          <input v-model="editForm.title" required maxlength="50" aria-label="여행방 이름" />
          <input v-model="editForm.budget" type="number" min="0" step="1000" placeholder="예산 (1인 기준)" />
          <button type="submit" :disabled="saving">저장</button>
          <button type="button" @click="editing = false">취소</button>
        </form>
        <template v-else>
          <h1>{{ trip.title }}</h1>
          <p class="meta">
            {{ trip.sidoName }} · {{ formatPeriod(trip.startDate, trip.endDate) }}
            <template v-if="trip.budget != null"> · 1인 {{ formatWon(trip.budget) }}원</template>
          </p>
          <div v-if="isOwner" class="owner-actions">
            <button type="button" @click="clickEdit">정보 수정</button>
            <button type="button" class="danger" @click="clickDelete">여행 삭제</button>
          </div>
        </template>
      </section>

      <section>
        <h2>참여자 {{ trip.members.length }}명</h2>
        <ul class="members">
          <li v-for="member in trip.members" :key="member.mno">
            {{ member.name }} <span class="role">{{ ROLE_LABELS[member.role] }}</span>
          </li>
        </ul>
      </section>

      <section>
        <h2>일정</h2>
        <ol class="days">
          <li v-for="day in trip.days" :key="day.dayId">
            <strong>{{ day.dayNo }}일차</strong> · {{ formatMonthDay(day.date) }}
            <span class="meta">
              장소 {{ day.items.length }}곳 · 1인 {{ formatWon(day.totalCost) }}원<template v-if="day.hasUnknownCost"> + 미정</template>
            </span>
          </li>
        </ol>
        <p class="meta">일정 편집은 준비 중이에요.</p>
      </section>
    </template>
  </main>
</template>

<style scoped>
.workspace {
  max-width: 720px;
  margin: 40px auto;
  padding: 0 16px;
}
.back {
  color: #666;
  text-decoration: none;
}
.meta {
  color: #666;
}
.error {
  color: #c62828;
}
.conflict {
  padding: 8px 12px;
  border-radius: 8px;
  background: #fff7e6;
}
.edit,
.owner-actions {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
  margin: 16px 0;
}
.danger {
  color: #c62828;
}
.members,
.days {
  padding-left: 20px;
}
.days li {
  display: flex;
  gap: 8px;
  margin-bottom: 6px;
}
.role {
  font-size: 0.8em;
  color: #888;
}
</style>
