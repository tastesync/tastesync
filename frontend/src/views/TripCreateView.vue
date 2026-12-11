<script setup>
import { computed, reactive, ref } from 'vue'
import { RouterLink, useRouter } from 'vue-router'

import * as tripApi from '@/api/trip'
import { countDays } from '@/utils/format'
import { MAX_TRIP_DAYS, REGIONS } from '@/utils/tripPolicy'

/**
 * 여행방 만들기 (화면 명세서 02). 만든 회원이 방장이 되고, 만든 뒤 여행 작업 화면으로 간다.
 * 기간과 여행지는 만든 뒤 바꿀 수 없다. 예산은 선택이고 1인 기준이다.
 */
const router = useRouter()

const form = reactive({ title: '', startDate: '', endDate: '', sidoCode: 39, budget: '' })
const errorMsg = ref('')
const submitting = ref(false)

const dayCount = computed(() => {
  if (!form.startDate || !form.endDate || form.startDate > form.endDate) return 0
  return countDays(form.startDate, form.endDate)
})

const periodLabel = computed(() => {
  if (!form.startDate || !form.endDate) return ''
  if (form.startDate > form.endDate) return '종료일이 시작일보다 빨라요'
  const days = dayCount.value
  return days === 1 ? '당일치기' : `${days - 1}박 ${days}일`
})

const tooLong = computed(() => dayCount.value > MAX_TRIP_DAYS)

function toMessage(failure) {
  if (failure.resCode === 'C001' && Array.isArray(failure.body)) {
    return failure.body.map((e) => `${e.field}: ${e.reason}`).join(', ')
  }
  if (failure.resCode === 'C001') return `여행 기간은 최대 ${MAX_TRIP_DAYS}일이에요.`
  return failure.msg
}

async function submitTrip() {
  errorMsg.value = ''
  submitting.value = true
  try {
    const { tripId } = await tripApi.create({
      title: form.title.trim(),
      startDate: form.startDate,
      endDate: form.endDate,
      sidoCode: form.sidoCode,
      budget: form.budget === '' ? null : Number(form.budget),
    })
    router.push(`/trips/${tripId}`)
  } catch (failure) {
    errorMsg.value = toMessage(failure)
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <main class="trip-create">
    <RouterLink to="/trips" class="back">‹ 새 여행방</RouterLink>
    <h1>어디로 떠나볼까요?</h1>

    <form class="form" @submit.prevent="submitTrip">
      <label>
        여행방 이름
        <input v-model="form.title" required maxlength="50" placeholder="우리끼리 제주 한 바퀴" />
      </label>

      <fieldset>
        <legend>여행지</legend>
        <div class="regions">
          <label v-for="region in REGIONS" :key="region.name" class="region" :class="{ disabled: !region.ready }">
            <input
              v-model="form.sidoCode"
              type="radio"
              name="sido"
              :value="region.sidoCode"
              :disabled="!region.ready"
            />
            {{ region.name }}<template v-if="!region.ready"> · 준비 중</template>
          </label>
        </div>
      </fieldset>

      <fieldset>
        <legend>여행 기간 <span class="hint">최대 {{ MAX_TRIP_DAYS }}일</span></legend>
        <div class="period">
          <input v-model="form.startDate" type="date" required aria-label="시작일" />
          <span>~</span>
          <input v-model="form.endDate" type="date" required :min="form.startDate" aria-label="종료일" />
          <span class="hint" :class="{ error: tooLong }">{{ periodLabel }}</span>
        </div>
        <p v-if="tooLong" class="error">여행 기간은 최대 {{ MAX_TRIP_DAYS }}일이에요.</p>
      </fieldset>

      <label>
        예산 (선택 · 1인 기준)
        <span class="budget">
          <input v-model="form.budget" type="number" min="0" step="1000" placeholder="400000" />
          원
        </span>
      </label>

      <p v-if="errorMsg" class="error" role="alert">{{ errorMsg }}</p>
      <button type="submit" :disabled="submitting || tooLong || form.startDate > form.endDate">
        여행방 만들기
      </button>
    </form>
  </main>
</template>

<style scoped>
.trip-create {
  max-width: 520px;
  margin: 40px auto;
  padding: 0 16px;
}
.back {
  color: #666;
  text-decoration: none;
}
.form {
  display: flex;
  flex-direction: column;
  gap: 20px;
}
label {
  display: flex;
  flex-direction: column;
  gap: 4px;
}
fieldset {
  border: none;
  padding: 0;
  margin: 0;
}
legend {
  margin-bottom: 4px;
}
.regions,
.period {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.region {
  flex-direction: row;
  align-items: center;
  padding: 6px 12px;
  border: 1px solid #e0e0e0;
  border-radius: 999px;
}
.region.disabled {
  color: #aaa;
}
.budget {
  display: flex;
  align-items: center;
  gap: 8px;
}
.hint {
  color: #888;
  font-size: 0.9em;
}
.error {
  color: #c62828;
}
</style>
