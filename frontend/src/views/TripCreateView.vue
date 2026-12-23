<script setup>
import { computed, reactive, ref } from 'vue'
import { RouterLink, useRouter } from 'vue-router'

import * as inviteApi from '@/api/invite'
import * as tripApi from '@/api/trip'
import { countDays, formatManwon, formatNights, formatPeriodShort } from '@/utils/format'
import { MAX_MEMBERS, MAX_TRIP_DAYS, REGIONS } from '@/utils/tripPolicy'

/**
 * S02-c 여행방 만들기 (화면 명세서 v4). 만든 회원이 방장이 된다.
 * 기간과 여행지는 만든 뒤 바꿀 수 없다. 예산은 선택이고 1인 기준이다.
 * 만든 뒤에는 여행 작업 화면(S03)으로 간다. F06 이 생기면 초대 코드를 받는 참여자 화면(S04)으로 바꾼다.
 */
const router = useRouter()

const form = reactive({ title: '', startDate: '', endDate: '', sidoCode: 39, budget: '' })
const errorMsg = ref('')
const submitting = ref(false)

const hasPeriod = computed(() => Boolean(form.startDate && form.endDate))
const reversed = computed(() => hasPeriod.value && form.startDate > form.endDate)
const tooLong = computed(
  () => hasPeriod.value && !reversed.value && countDays(form.startDate, form.endDate) > MAX_TRIP_DAYS,
)
const periodError = computed(() => {
  if (reversed.value) return '종료일이 시작일보다 빨라요'
  if (tooLong.value) return `여행 기간은 최대 ${MAX_TRIP_DAYS}일이에요`
  return ''
})
const nights = computed(() =>
  hasPeriod.value && !reversed.value ? formatNights(form.startDate, form.endDate) : '',
)

const regionName = computed(() => REGIONS.find((r) => r.sidoCode === form.sidoCode)?.name ?? '')
const budgetNumber = computed(() => (form.budget === '' ? null : Number(form.budget)))
const previewMeta = computed(() => {
  const parts = [regionName.value]
  if (hasPeriod.value && !reversed.value) parts.push(formatPeriodShort(form.startDate, form.endDate))
  if (budgetNumber.value != null) parts.push(`1인 ${formatManwon(budgetNumber.value)}`)
  return parts.join(' · ')
})

function toMessage(failure) {
  if (failure.resCode === 'C001' && Array.isArray(failure.body)) {
    return '입력한 값을 다시 확인해주세요'
  }
  if (failure.resCode === 'C001') return `여행 기간은 최대 ${MAX_TRIP_DAYS}일이에요`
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
      budget: budgetNumber.value,
    })
    // 만든 뒤 바로 초대 코드를 받아 참여자 화면(S04)에서 보여 준다. 발급이 실패해도 여행은 이미 만들어졌으니
    // 참여자 화면으로 가고, 거기서 다시 발급할 수 있다.
    await inviteApi.issue(tripId).catch(() => null)
    router.push(`/trips/${tripId}/members`)
  } catch (failure) {
    errorMsg.value = toMessage(failure)
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <header class="bar">
    <RouterLink to="/trips" class="back" aria-label="내 여행으로">‹</RouterLink>
    <span class="bar-title">새 여행방</span>
  </header>

  <form class="trip-create" @submit.prevent="submitTrip">
    <div class="fields">
      <h1 class="heading">어디로 떠나볼까요?</h1>

      <label class="field">
        <span class="field-label">여행방 이름</span>
        <input v-model="form.title" class="field-input" required maxlength="50" placeholder="우리끼리 제주 한 바퀴" />
      </label>

      <fieldset class="field">
        <legend class="field-label">여행지</legend>
        <div class="regions">
          <label
            v-for="region in REGIONS"
            :key="region.name"
            class="region"
            :class="{ selected: region.ready && form.sidoCode === region.sidoCode, disabled: !region.ready }"
          >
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

      <fieldset class="field">
        <legend class="field-label period-label">
          <span>여행 기간</span><span class="hint">최대 {{ MAX_TRIP_DAYS }}일</span>
        </legend>
        <div class="period">
          <input v-model="form.startDate" class="field-input" type="date" required aria-label="시작일" />
          <span class="tilde">~</span>
          <input
            v-model="form.endDate"
            class="field-input"
            type="date"
            required
            :min="form.startDate"
            aria-label="종료일"
          />
          <span v-if="nights" class="nights">{{ nights }}</span>
        </div>
        <p v-if="periodError" class="error-msg">{{ periodError }}</p>
      </fieldset>

      <label class="field">
        <span class="field-label">예산 <span class="optional">(선택 · 1인 기준)</span></span>
        <span class="budget">
          <input v-model="form.budget" class="field-input" type="number" min="0" step="1000" placeholder="400,000" />
          <span class="unit">원</span>
        </span>
      </label>
    </div>

    <aside class="side">
      <div class="preview">
        <span class="preview-label">미리보기</span>
        <div class="preview-cover image-placeholder" />
        <div>
          <p class="preview-title">{{ form.title.trim() || '여행방 이름' }}</p>
          <p class="preview-meta">{{ previewMeta }}</p>
        </div>
        <span class="preview-note">최대 {{ MAX_MEMBERS }}명까지 함께해요</span>
      </div>
      <p v-if="errorMsg" class="error-msg" role="alert">{{ errorMsg }}</p>
      <button type="submit" class="btn btn-primary submit" :disabled="submitting || Boolean(periodError)">
        여행방 만들고 초대 코드 받기
      </button>
    </aside>
  </form>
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
.bar-title {
  font-size: 18px;
  font-weight: 700;
}
.trip-create {
  display: grid;
  grid-template-columns: 1fr 420px;
  gap: 56px;
  max-width: 1280px;
  margin: 0 auto;
  padding: 48px 96px;
}
.fields {
  display: flex;
  flex-direction: column;
  gap: 26px;
}
.heading {
  margin: 0;
  font-size: 36px;
  font-weight: 800;
  letter-spacing: -0.04em;
}
fieldset {
  margin: 0;
  padding: 0;
  border: none;
  min-width: 0;
}
legend {
  padding: 0;
  margin-bottom: 8px;
}
.period-label {
  display: flex;
  justify-content: space-between;
  width: 100%;
}
.hint {
  font-size: 13px;
  font-weight: 400;
  color: var(--text-sub);
}
.regions {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}
.region {
  padding: 12px 18px;
  border-radius: var(--radius-pill);
  background: var(--surface-soft);
  font-size: 15px;
  font-weight: 600;
  cursor: pointer;
}
.region input {
  position: absolute;
  opacity: 0;
  pointer-events: none;
}
.region.selected {
  background: var(--ink);
  color: #fff;
}
.region.disabled {
  color: var(--text-placeholder);
  cursor: not-allowed;
}
.region:focus-within {
  outline: 2px solid var(--accent-blue);
  outline-offset: 2px;
}
.period {
  display: flex;
  align-items: center;
  gap: 10px;
}
.period .field-input {
  flex: 1;
  min-width: 0;
}
.tilde {
  color: var(--text-sub);
}
.nights {
  display: flex;
  align-items: center;
  height: 52px;
  padding: 0 14px;
  border-radius: var(--radius-field);
  background: var(--surface-soft);
  font-size: 15px;
  font-weight: 700;
  white-space: nowrap;
}
.budget {
  position: relative;
  display: block;
}
.budget .field-input {
  padding-right: 48px;
}
.unit {
  position: absolute;
  top: 50%;
  right: 18px;
  transform: translateY(-50%);
  color: var(--text-sub);
}
.side {
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.preview {
  display: flex;
  flex-direction: column;
  gap: 20px;
  padding: 28px;
  border-radius: var(--radius-card);
  background: var(--surface-soft);
}
.preview-label {
  font-size: 14px;
  font-weight: 600;
  color: var(--text-sub);
}
.preview-cover {
  height: 140px;
  border-radius: 16px;
}
.preview-title {
  margin: 0;
  font-size: 22px;
  font-weight: 800;
  letter-spacing: -0.03em;
  overflow-wrap: anywhere;
}
.preview-meta {
  margin: 4px 0 0;
  font-size: 15px;
  color: var(--text-sub);
}
.preview-note {
  font-size: 13px;
  color: var(--text-sub);
}
.submit {
  height: 56px;
  font-size: 16px;
}
@media (max-width: 960px) {
  .trip-create {
    grid-template-columns: 1fr;
    padding: 32px 24px;
  }
}
</style>
