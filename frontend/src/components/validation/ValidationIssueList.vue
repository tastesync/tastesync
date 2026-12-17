<script setup>
import { computed } from 'vue'

/**
 * 검진 문제 목록 (F09). S05 대안 카드와 적용 거절 창(S05-d)에서 쓴다.
 * - issue.itemOrder 는 항목의 sortOrder 와 같다. 그 항목을 찾아 "장소명 시작 ~ 종료"를 붙인다.
 * - itemOrder 가 null 이면 하루 전체 문제(DAY_TOO_LONG)라 "하루 전체"로 보여 준다.
 * - 시간 겹침은 바로 앞 항목과 비교한 결과라 "앞 장소 시각과 겹침"으로 바꿔 보여 준다 (화면명세서 S05-d, 6일차 안건 P9).
 *   나머지 규칙은 서버 문장을 그대로 쓴다.
 */
const props = defineProps({
  /** ValidationIssue[] { ruleCode, severity, itemOrder, message } */
  issues: { type: Array, default: () => [] },
  /** 그 일정의 항목 (sortOrder, placeName, visitTime, stayMinutes) */
  items: { type: Array, default: () => [] },
})

const rows = computed(() =>
  props.issues.map((issue, index) => {
    const item = props.items.find((candidate) => candidate.sortOrder === issue.itemOrder) ?? null
    return {
      key: `${issue.ruleCode}-${issue.itemOrder ?? 'day'}-${index}`,
      severity: issue.severity === 'ERROR' ? 'error' : 'warning',
      placeName: item ? item.placeName : '하루 전체',
      timeRange: item ? timeRange(item) : '',
      reason: reasonOf(issue, item),
    }
  }),
)

function reasonOf(issue, item) {
  if (issue.ruleCode !== 'TIME_OVERLAP' || !item) return issue.message
  const previous = props.items.find((candidate) => candidate.sortOrder === item.sortOrder - 1)
  if (!previous?.visitTime) return issue.message
  return `${previous.placeName} ${previous.visitTime}${timeParticle(previous.visitTime)} 겹침`
}

/** '11:30' + 90분 → '11:30 ~ 13:00'. 시각이나 체류 시간이 없으면 있는 것만 */
function timeRange(item) {
  if (!item.visitTime) return ''
  if (item.stayMinutes == null) return item.visitTime
  const [hour, minute] = item.visitTime.split(':').map(Number)
  const end = (hour * 60 + minute + item.stayMinutes) % (24 * 60)
  const pad = (value) => String(value).padStart(2, '0')
  return `${item.visitTime} ~ ${pad(Math.floor(end / 60))}:${pad(end % 60)}`
}

/** 시각 끝 숫자의 읽는 소리로 '과'/'와'를 고른다. 2(이)·4(사)·5(오)·9(구)는 받침이 없다. */
function timeParticle(time) {
  return ['2', '4', '5', '9'].includes(time.at(-1)) ? '와' : '과'
}
</script>

<template>
  <ul v-if="rows.length" class="issue-list">
    <li v-for="row in rows" :key="row.key" :class="row.severity">
      <span class="where">
        <b>{{ row.placeName }}</b>
        <span v-if="row.timeRange"> {{ row.timeRange }}</span>
      </span>
      <span class="reason">{{ row.reason }}</span>
    </li>
  </ul>
</template>

<style scoped>
.issue-list {
  display: flex;
  flex-direction: column;
  margin: 0;
  padding: 6px 16px;
  border-radius: 16px;
  background: var(--surface-soft);
  list-style: none;
}
.issue-list li {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  gap: 4px 12px;
  padding: 12px 0;
  font-size: 14px;
}
.issue-list li + li {
  border-top: 1px solid var(--stripe-2);
}
.where b {
  font-weight: 700;
}
.reason {
  color: var(--text-sub);
}
.issue-list li.error .reason {
  color: var(--validation-error);
}
.issue-list li.warning .reason {
  color: var(--validation-warning);
}
</style>
