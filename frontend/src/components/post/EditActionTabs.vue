<script setup>
/** 글 수정에서 사진과 첨부 여행을 각각 유지·바꾸기·빼기 중에 고른다 (S08-b). 값은 서버의 EditAction 과 같다. */
defineProps({ label: { type: String, required: true } })
const action = defineModel({ type: String, required: true })

const ACTIONS = [
  { value: 'KEEP', name: '유지' },
  { value: 'REPLACE', name: '바꾸기' },
  { value: 'CLEAR', name: '빼기' },
]
</script>

<template>
  <div class="tabs" role="group" :aria-label="`${label} 처리`">
    <button
      v-for="{ value, name } in ACTIONS"
      :key="value"
      type="button"
      :class="{ active: action === value }"
      :aria-pressed="action === value"
      @click="action = value"
    >
      {{ name }}
    </button>
  </div>
</template>

<style scoped>
.tabs {
  display: flex;
  padding: 4px;
  border-radius: var(--radius-pill);
  background: var(--surface-soft-2);
}
button {
  padding: 6px 14px;
  border: none;
  border-radius: var(--radius-pill);
  background: none;
  font-size: 13px;
  font-weight: 600;
  color: var(--text-sub);
  cursor: pointer;
}
button.active {
  background: var(--ink);
  color: #fff;
}
</style>
