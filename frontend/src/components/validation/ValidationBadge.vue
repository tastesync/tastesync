<script setup>
import { computed } from 'vue'

/**
 * 검진 배지 (F09). "통과" 또는 "문제 N건". 색은 A 의 S03 일차 배지(.check-badge)와 같다.
 * S05 대안 카드(6일차)와 S03 일차 머리(8일차)에서 쓴다 (6일차 안건 P6). S03 은 compact 로 작게 그린다.
 */
const props = defineProps({
  /** ValidationResult { status: PASS | HAS_WARNINGS | HAS_ERRORS, issues } */
  validation: { type: Object, default: null },
  /** S03 일차 머리용 작은 크기 */
  compact: { type: Boolean, default: false },
})

const STATUS_KIND = { PASS: 'pass', HAS_WARNINGS: 'warning', HAS_ERRORS: 'error' }

const kind = computed(() => STATUS_KIND[props.validation?.status] ?? null)
const label = computed(() => {
  if (!props.validation) return ''
  return props.validation.status === 'PASS' ? '통과' : `문제 ${props.validation.issues.length}건`
})
</script>

<template>
  <span v-if="kind" class="validation-badge" :class="[kind, { compact }]">{{ label }}</span>
</template>

<style scoped>
.validation-badge {
  display: inline-flex;
  align-items: center;
  padding: 6px 12px;
  border-radius: var(--radius-pill);
  font-size: 13px;
  font-weight: 700;
}
.validation-badge.compact {
  padding: 3px 9px;
  font-size: 12px;
}
.validation-badge.pass {
  background: var(--validation-pass-soft);
  color: var(--validation-pass);
}
.validation-badge.warning {
  background: var(--validation-warning-soft);
  color: var(--validation-warning);
}
.validation-badge.error {
  background: var(--validation-error-soft);
  color: var(--validation-error);
}
</style>
