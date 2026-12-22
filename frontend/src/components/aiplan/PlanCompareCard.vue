<script setup>
import { computed } from 'vue'

import ValidationBadge from '@/components/validation/ValidationBadge.vue'
import ValidationIssueList from '@/components/validation/ValidationIssueList.vue'
import { formatDuration, formatTravel, formatWon, sumTravel } from '@/utils/format'

/**
 * AI 대안 하나 (화면명세서 S05-a 카드). 누르면 select 를 보내고, 고른 카드는 검정 테두리와 ✓ 로 표시한다.
 * - 배지: 검진 결과 "통과"/"문제 N건" (ValidationBadge, 6일차 안건 P6). 문제가 있으면 카드 아래에 목록을 붙인다 (PDF F09)
 * - 하루 시간: 체류 시간 합. A 의 S03 일차 머리와 같은 계산·표기 (6일차 안건 P8)
 * - 항목 옆 관심 분야: 응답의 itemTags(관광지 번호 → 태그)를 표시 이름으로 바꾼다 (6일차 안건 P7)
 * - 이동 시간: 응답의 travelMinutes(items 와 같은 순서, 앞 장소에서 오는 자동차 시간)를 항목 위에, 합계를 칩으로 보인다.
 *   출발지를 썼으면 첫 항목 위에 출발지에서 오는 시간을 보인다
 * ERROR 가 있는 대안도 고를 수 있다. 확정하면 서버가 다시 검진해 거절한다(S05-d).
 */
const props = defineProps({
  /** PlanOption { title, reason, items, totalCost, hasUnknownCost, validation, itemTags, travelMinutes } */
  plan: { type: Object, required: true },
  /** 'A안' 'B안' */
  label: { type: String, required: true },
  selected: { type: Boolean, default: false },
  /** 태그 코드 → 표시 이름 ('SEA' → '바다') */
  tagLabels: { type: Object, default: () => ({}) },
  /** 출발지 이름. 있으면 첫 항목 위 이동 시간(travelMinutes[0])을 '애월 숙소에서 차로 N분'으로 보인다 */
  startName: { type: String, default: '' },
})
const emit = defineEmits(['select'])

const stayMinutes = computed(() => props.plan.items.reduce((sum, item) => sum + (item.stayMinutes ?? 0), 0))
const travelTotal = computed(() => sumTravel(props.plan.travelMinutes))
const unknownCostCount = computed(() => props.plan.items.filter((item) => item.cost == null).length)
const issues = computed(() => props.plan.validation?.issues ?? [])

/** 항목 위 이동 시간. 첫 항목은 출발지에서 오는 시간이다. */
function travelLabel(index) {
  const minutes = props.plan.travelMinutes?.[index]
  if (index > 0 || minutes == null || !props.startName) return formatTravel(minutes)
  return minutes === 0 ? `↓ ${props.startName} 바로 옆` : `↓ ${props.startName}에서 차로 ${formatDuration(minutes)}`
}

function itemMeta(item) {
  const tags = (props.plan.itemTags?.[item.attractionNo] ?? []).map((tag) => props.tagLabels[tag] ?? tag)
  return [item.visitTime ?? '시각 미정', ...tags].join(' · ')
}
</script>

<template>
  <article
    class="plan-card"
    :class="{ selected }"
    role="radio"
    :aria-checked="selected"
    tabindex="0"
    @click="emit('select')"
    @keydown.enter.prevent="emit('select')"
    @keydown.space.prevent="emit('select')"
  >
    <header class="head">
      <div>
        <p class="label">{{ label }}</p>
        <h2>{{ plan.title }}</h2>
      </div>
      <span class="check" aria-hidden="true">{{ selected ? '✓' : '' }}</span>
    </header>

    <p v-if="plan.reason" class="reason">{{ plan.reason }}</p>

    <div class="chips">
      <ValidationBadge :validation="plan.validation" />
      <span v-if="stayMinutes" class="chip">하루 {{ formatDuration(stayMinutes) }}</span>
      <span v-if="travelTotal" class="chip">이동 {{ formatDuration(travelTotal) }}</span>
      <span class="chip">1인 {{ formatWon(plan.totalCost) }}원</span>
      <span v-if="plan.hasUnknownCost" class="chip">비용 미입력 {{ unknownCostCount }}곳</span>
    </div>

    <ol class="items">
      <li v-for="(item, index) in plan.items" :key="item.sortOrder" class="item">
        <span class="order">{{ item.sortOrder }}</span>
        <div class="text">
          <p v-if="travelLabel(index)" class="travel">{{ travelLabel(index) }}</p>
          <p class="name">{{ item.placeName }}</p>
          <p class="meta">{{ itemMeta(item) }}</p>
        </div>
      </li>
    </ol>

    <ValidationIssueList v-if="issues.length" :issues="issues" :items="plan.items" />
  </article>
</template>

<style scoped>
.plan-card {
  display: flex;
  flex-direction: column;
  gap: 16px;
  min-width: 0;
  padding: 24px;
  border: 2px solid var(--line);
  border-radius: var(--radius-card);
  background: var(--surface);
  cursor: pointer;
}
.plan-card.selected {
  border-color: var(--ink);
}
.plan-card:focus-visible {
  outline: 3px solid var(--accent-blue);
  outline-offset: 2px;
}
.head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
}
.label {
  margin: 0;
  font-size: 13px;
  font-weight: 700;
  color: var(--text-sub);
}
.head h2 {
  margin: 2px 0 0;
  font-size: 22px;
  font-weight: 800;
  letter-spacing: -0.03em;
}
.check {
  display: flex;
  flex: none;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  box-sizing: border-box;
  border: 2px solid #d9d8d3;
  border-radius: 50%;
  font-size: 14px;
  font-weight: 800;
}
.selected .check {
  border-color: var(--ink);
  background: var(--ink);
  color: #fff;
}
.reason {
  margin: -6px 0 0;
  font-size: 14px;
  line-height: 1.5;
  color: var(--text-sub);
}
.chips {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
.chip {
  padding: 6px 12px;
  border-radius: var(--radius-pill);
  background: var(--surface-soft-2);
  font-size: 13px;
  font-weight: 600;
}
.items {
  display: flex;
  flex-direction: column;
  gap: 12px;
  margin: 0;
  padding: 0;
  list-style: none;
}
.item {
  display: flex;
  align-items: center;
  gap: 12px;
}
.order {
  display: flex;
  flex: none;
  align-items: center;
  justify-content: center;
  width: 24px;
  height: 24px;
  border-radius: 50%;
  background: #d9d8d3;
  font-size: 12px;
  font-weight: 700;
}
.selected .order {
  background: var(--ink);
  color: #fff;
}
.text {
  min-width: 0;
}
.name {
  margin: 0;
  font-size: 15px;
  font-weight: 700;
}
.meta {
  margin: 0;
  font-size: 13px;
  color: var(--text-sub);
}
.travel {
  margin: 0 0 2px;
  font-size: 12px;
  font-weight: 600;
  color: var(--text-sub);
}
</style>
