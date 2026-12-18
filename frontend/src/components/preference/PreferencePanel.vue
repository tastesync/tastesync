<script setup>
import { computed, onMounted, ref } from 'vue'

import { getTags } from '@/api/attraction'
import * as preferenceApi from '@/api/preference'
import MemberPreferenceList from '@/components/preference/MemberPreferenceList.vue'

/**
 * 관심 분야 고르기 (화면명세서 S04-d, F07). S04 참여자 화면(A)이 "내 관심 분야 수정"을 누르면 보여 준다.
 * - 9개 중 1~3개. 이미 고른 값이 있으면 채워서 시작한다. 3개를 고르면 나머지는 누를 수 없다.
 * - 오른쪽에 일행이 고른 관심 분야를 보여 준다.
 * - "이대로 할게요"로 저장하면 saved(내 선호)를 보낸다. 여는 쪽이 창을 닫거나 목록을 다시 읽는다.
 *
 * props·이벤트 (구현·운영 2.3 "다른 담당의 컴포넌트를 넣을 때는 props와 이벤트 이름을 먼저 정한다")
 * - tripId (필수), myMno (필수: 로그인한 회원 번호)
 * - saved(preference): 저장 성공. preference = { mno, name, interestTags, submitted }
 */
const props = defineProps({
  tripId: { type: [Number, String], required: true },
  myMno: { type: Number, required: true },
})
const emit = defineEmits(['saved'])

const MAX_TAGS = 3

const tags = ref([])
const tagLabels = computed(() => Object.fromEntries(tags.value.map((tag) => [tag.code, tag.label])))
const preferences = ref([])
const selected = ref([])
const loading = ref(true)
const saving = ref(false)
const error = ref('')

function toggle(code) {
  if (selected.value.includes(code)) {
    selected.value = selected.value.filter((tag) => tag !== code)
  } else if (selected.value.length < MAX_TAGS) {
    selected.value = [...selected.value, code]
  }
}

async function save() {
  if (!selected.value.length || saving.value) return
  saving.value = true
  error.value = ''
  try {
    const mine = await preferenceApi.saveMine(props.tripId, selected.value)
    preferences.value = preferences.value.map((member) => (member.mno === mine.mno ? mine : member))
    emit('saved', mine)
  } catch (failure) {
    error.value = failure.msg
  } finally {
    saving.value = false
  }
}

onMounted(async () => {
  try {
    const [tagList, all] = await Promise.all([getTags(), preferenceApi.getAll(props.tripId)])
    tags.value = tagList
    preferences.value = all
    selected.value = [...(all.find((member) => member.mno === props.myMno)?.interestTags ?? [])]
  } catch (failure) {
    error.value = failure.msg
  } finally {
    loading.value = false
  }
})
</script>

<template>
  <div class="preference-panel">
    <div class="picker">
      <div>
        <h2>이번 여행, 뭐가 제일 좋으세요?</h2>
        <p class="hint">
          1~3개까지 골라주세요 · <b>{{ selected.length }} / {{ MAX_TAGS }}</b>
        </p>
      </div>
      <div class="grid" role="group" aria-label="관심 분야">
        <button
          v-for="tag in tags"
          :key="tag.code"
          type="button"
          class="tag-card"
          :class="{ on: selected.includes(tag.code) }"
          :aria-pressed="selected.includes(tag.code)"
          :disabled="loading || (!selected.includes(tag.code) && selected.length >= MAX_TAGS)"
          @click="toggle(tag.code)"
        >
          <span class="check" aria-hidden="true">{{ selected.includes(tag.code) ? '✓' : '' }}</span>
          <span class="label">{{ tag.label }}</span>
        </button>
      </div>
      <p v-if="error" class="error" role="alert">! {{ error }}</p>
      <div class="actions">
        <button type="button" class="btn btn-primary btn-lg" :disabled="!selected.length || saving" @click="save">
          {{ saving ? '저장하는 중…' : '이대로 할게요' }}
        </button>
      </div>
    </div>
    <MemberPreferenceList :preferences="preferences" :tag-labels="tagLabels" :hide-mno="myMno" />
  </div>
</template>

<style scoped>
.preference-panel {
  display: grid;
  grid-template-columns: 1fr 320px;
  gap: 48px;
}
.picker {
  display: flex;
  flex-direction: column;
  gap: 24px;
}
h2 {
  margin: 0;
  font-size: 32px;
  font-weight: 800;
  letter-spacing: -0.04em;
}
.hint {
  margin: 6px 0 0;
  font-size: 16px;
  color: var(--text-sub);
}
.hint b {
  color: var(--ink);
}
.grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 12px;
}
.tag-card {
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  height: 104px;
  padding: 16px 18px;
  border: none;
  border-radius: 20px;
  background: var(--surface-soft);
  text-align: left;
  cursor: pointer;
}
.tag-card.on {
  background: var(--ink);
  color: #fff;
}
.tag-card:disabled {
  cursor: not-allowed;
  opacity: 0.5;
}
.tag-card.on:disabled {
  opacity: 1;
}
.check {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 26px;
  height: 26px;
  box-sizing: border-box;
  border: 2px solid #d9d8d3;
  border-radius: 50%;
  font-size: 14px;
  font-weight: 800;
}
.on .check {
  border: none;
  background: #fff;
  color: var(--ink);
}
.label {
  font-size: 18px;
  font-weight: 700;
}
.error {
  margin: 0;
  font-size: 14px;
  color: var(--validation-error);
}
.actions {
  display: flex;
  justify-content: flex-end;
}
@media (max-width: 860px) {
  .preference-panel {
    grid-template-columns: 1fr;
  }
}
</style>
