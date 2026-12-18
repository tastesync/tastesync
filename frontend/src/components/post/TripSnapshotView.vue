<script setup>
import { computed, ref } from 'vue'

import TripMap from '@/components/trip/TripMap.vue'
import { formatMonthDayDot } from '@/utils/format'

/**
 * 글에 첨부된 여행 일정 (S07-c 오른쪽). 원본 여행이 아니라 글을 저장할 때 복사해 둔 일정이다.
 * trip: TripSnapshot { title, startDate, endDate, capturedAt, days: [{ dayNo, date, places }] }
 */
const props = defineProps({ trip: { type: Object, required: true } })

const selectedDayNo = ref(
  (props.trip.days.find((day) => day.places.length) ?? props.trip.days[0])?.dayNo ?? null,
)
const selectedDay = computed(() => props.trip.days.find((day) => day.dayNo === selectedDayNo.value))

// TripMap 은 여행 상세의 모양(dayId, items)을 받는다. 스냅샷에는 번호가 없으므로 dayNo 를 대신 쓴다.
const mapDays = computed(() =>
  props.trip.days.map((day) => ({ dayId: day.dayNo, dayNo: day.dayNo, items: day.places })),
)
</script>

<template>
  <section class="snapshot">
    <header class="head">
      <h2>첨부된 여행 일정</h2>
      <span>{{ formatMonthDayDot(trip.capturedAt.slice(0, 10)) }} 저장 시점</span>
    </header>
    <p class="trip">
      <strong>{{ trip.title }}</strong>
      <span>{{ formatMonthDayDot(trip.startDate) }} ~ {{ formatMonthDayDot(trip.endDate) }}</span>
    </p>
    <div class="map"><TripMap :days="mapDays" :selected-day-id="selectedDayNo" /></div>
    <div class="days">
      <button
        v-for="day in trip.days"
        :key="day.dayNo"
        type="button"
        :class="{ active: day.dayNo === selectedDayNo }"
        :aria-pressed="day.dayNo === selectedDayNo"
        @click="selectedDayNo = day.dayNo"
      >
        {{ day.dayNo }}일차
      </button>
    </div>
    <ol v-if="selectedDay?.places.length" class="places">
      <li v-for="place in selectedDay.places" :key="place.sortOrder">
        <b>{{ place.sortOrder }}</b>
        <span class="name">{{ place.placeName }}</span>
        <span v-if="place.visitTime" class="time">{{ place.visitTime }}</span>
      </li>
    </ol>
    <p v-else class="none">이 날은 일정이 없어요</p>
  </section>
</template>

<style scoped>
.snapshot {
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding: 24px;
  border-radius: var(--radius-card);
  background: var(--surface-soft);
}
.head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 12px;
  color: var(--text-sub);
}
.head h2 {
  margin: 0;
  font-size: 15px;
  font-weight: 700;
  color: var(--ink);
}
.trip {
  display: flex;
  flex-direction: column;
  gap: 2px;
  margin: 0;
  font-size: 13px;
  color: var(--text-sub);
}
.trip strong {
  font-size: 16px;
  color: var(--ink);
  overflow-wrap: anywhere;
}
.map {
  height: 220px;
  overflow: hidden;
  border-radius: 16px;
}
.map :deep(.trip-map) {
  min-height: 0;
}
.days {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}
.days button {
  padding: 6px 11px;
  border: none;
  border-radius: var(--radius-pill);
  background: var(--surface);
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
}
.days button.active {
  background: var(--ink);
  color: #fff;
}
.places {
  display: flex;
  flex-direction: column;
  gap: 10px;
  margin: 0;
  padding: 0;
  font-size: 14px;
  list-style: none;
}
.places li {
  display: flex;
  gap: 10px;
}
.places b {
  min-width: 14px;
}
.name {
  flex: 1;
  min-width: 0;
  overflow-wrap: anywhere;
}
.time {
  color: var(--text-sub);
}
.none {
  margin: 0;
  font-size: 14px;
  color: var(--text-sub);
}
</style>
