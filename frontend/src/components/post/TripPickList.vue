<script setup>
import { formatMonthDayDot } from '@/utils/format'

/**
 * 첨부할 여행 고르기 (S08-a 오른쪽). 방장인 여행만 고를 수 있고, 고른 여행을 다시 누르면 취소한다.
 * trips: TripSummaryResponse 목록
 */
defineProps({ trips: { type: Array, required: true } })
const tripId = defineModel({ type: Number, default: null })

const isOwner = (trip) => trip.myRole === 'OWNER'
const meta = (trip) =>
  isOwner(trip)
    ? `${formatMonthDayDot(trip.startDate)} ~ ${formatMonthDayDot(trip.endDate)} · 방장`
    : '동행자 · 방장만 첨부할 수 있어요'
</script>

<template>
  <ul class="trips">
    <li v-for="trip in trips" :key="trip.tripId">
      <button
        type="button"
        :class="{ selected: trip.tripId === tripId }"
        :aria-pressed="trip.tripId === tripId"
        :disabled="!isOwner(trip)"
        @click="tripId = trip.tripId === tripId ? null : trip.tripId"
      >
        <span class="check" aria-hidden="true">{{ trip.tripId === tripId ? '✓' : '' }}</span>
        <span class="text">
          <strong>{{ trip.title }}</strong>
          <span>{{ meta(trip) }}</span>
        </span>
      </button>
    </li>
  </ul>
</template>

<style scoped>
.trips {
  display: flex;
  flex-direction: column;
  gap: 8px;
  max-height: 360px;
  margin: 0;
  padding: 0;
  overflow-y: auto;
  list-style: none;
}
button {
  display: flex;
  align-items: center;
  gap: 12px;
  width: 100%;
  padding: 14px 16px;
  border: 2px solid transparent;
  border-radius: 16px;
  background: var(--surface-soft);
  text-align: left;
  cursor: pointer;
}
button.selected {
  border-color: var(--ink);
  background: var(--surface);
}
button:disabled {
  opacity: 0.45;
  cursor: not-allowed;
}
.check {
  display: flex;
  flex: none;
  align-items: center;
  justify-content: center;
  width: 22px;
  height: 22px;
  border: 2px solid var(--line-dashed);
  border-radius: 50%;
  font-size: 12px;
}
.selected .check {
  border-color: var(--ink);
  background: var(--ink);
  color: #fff;
}
.text {
  display: flex;
  flex-direction: column;
  min-width: 0;
  font-size: 13px;
  color: var(--text-sub);
}
.text strong {
  font-size: 15px;
  color: var(--ink);
  overflow-wrap: anywhere;
}
</style>
