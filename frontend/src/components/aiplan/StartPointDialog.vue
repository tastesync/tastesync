<script setup>
import { ref } from 'vue'

import ModalDialog from '@/components/common/ModalDialog.vue'
import { searchPlaces } from '@/composables/useKakaoMap'

/**
 * AI 대안 출발지 창 (F08, S03 "이 날 AI 대안 받기"에서 연다).
 * 숙소나 동네 이름으로 제주 안의 장소를 찾아 고르면 그 근처(7~10km)에서 일정을 만든다. 건너뛰면 서버가 지역을 정한다.
 * - initial: 이 여행에서 마지막으로 고른 출발지. 있으면 처음부터 골라 둔다.
 * - submit 으로 고른 출발지({ name, address, latitude, longitude }) 또는 null(출발지 없이)을 보낸다.
 */
const props = defineProps({
  dayLabel: { type: String, default: '' },
  initial: { type: Object, default: null },
})
const emit = defineEmits(['submit', 'close'])

const query = ref('')
const searching = ref(false)
const results = ref(null)
const searchMsg = ref('')
const picked = ref(props.initial)

async function clickSearch() {
  const text = query.value.trim()
  if (!text) {
    searchMsg.value = '숙소나 동네 이름을 적어주세요'
    return
  }
  searching.value = true
  searchMsg.value = ''
  try {
    results.value = await searchPlaces(text)
    if (results.value.length === 0) searchMsg.value = '제주 안에서 찾지 못했어요. 다른 이름으로 찾아보세요'
  } catch {
    results.value = null
    searchMsg.value = '장소 검색을 쓸 수 없어요. 출발지 없이 추천받을 수 있어요'
  } finally {
    searching.value = false
  }
}

function pickPlace(place) {
  picked.value = place
  results.value = null
  searchMsg.value = ''
}
</script>

<template>
  <ModalDialog :title="`${dayLabel} 어디서 출발하세요?`" :width="520" @close="emit('close')">
    <p class="lead">숙소나 출발할 곳을 고르면 그 근처 장소로 하루 일정을 만들어요</p>

    <div class="field">
      <span class="field-label">출발지 검색</span>
      <div class="search-row">
        <input
          v-model="query"
          class="field-input"
          maxlength="50"
          placeholder="예: 애월 숙소 이름, 성산읍"
          aria-label="출발지 검색"
          @keydown.enter.prevent="clickSearch"
        />
        <button type="button" class="btn btn-secondary" :disabled="searching" @click="clickSearch">검색</button>
      </div>
      <ul v-if="results?.length" class="results">
        <li v-for="place in results" :key="`${place.latitude},${place.longitude},${place.name}`">
          <button type="button" @click="pickPlace(place)">
            <strong>{{ place.name }}</strong>
            <span>{{ place.address }}</span>
          </button>
        </li>
      </ul>
      <p v-if="searchMsg" class="hint">{{ searchMsg }}</p>
    </div>

    <div v-if="picked" class="picked">
      <span class="picked-label">출발지</span>
      <strong>{{ picked.name }}</strong>
      <span>{{ picked.address }}</span>
      <button type="button" class="clear" aria-label="출발지 지우기" @click="picked = null">×</button>
    </div>

    <template #actions>
      <button type="button" class="btn btn-secondary" @click="emit('submit', null)">출발지 없이 추천받기</button>
      <button type="button" class="btn btn-primary" :disabled="!picked" @click="emit('submit', picked)">
        이 곳에서 출발
      </button>
    </template>
  </ModalDialog>
</template>

<style scoped>
.lead {
  margin: 0;
  font-size: 14px;
  color: var(--text-sub);
}
.field {
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.search-row {
  display: flex;
  gap: 8px;
}
.search-row .field-input {
  flex: 1;
}
.search-row .btn {
  height: 52px;
}
.results {
  max-height: 240px;
  margin: 0;
  padding: 6px;
  overflow-y: auto;
  list-style: none;
  border: 1px solid var(--line);
  border-radius: var(--radius-field);
}
.results button {
  display: flex;
  flex-direction: column;
  gap: 2px;
  width: 100%;
  padding: 10px 12px;
  border: none;
  border-radius: 10px;
  background: none;
  text-align: left;
  cursor: pointer;
}
.results button:hover {
  background: var(--surface-soft);
}
.results strong {
  font-size: 15px;
}
.results span {
  font-size: 13px;
  color: var(--text-sub);
}
.hint {
  margin: 0;
  font-size: 13px;
  color: var(--text-muted);
}
.picked {
  position: relative;
  display: flex;
  flex-direction: column;
  gap: 2px;
  padding: 14px 48px 14px 16px;
  border-radius: var(--radius-field);
  background: var(--surface-soft);
}
.picked-label {
  font-size: 12px;
  font-weight: 700;
  color: var(--text-muted);
}
.picked strong {
  font-size: 16px;
}
.picked span:last-of-type {
  font-size: 13px;
  color: var(--text-sub);
}
.clear {
  position: absolute;
  top: 50%;
  right: 12px;
  width: 28px;
  height: 28px;
  border: none;
  border-radius: 50%;
  background: var(--surface-soft-2);
  font-size: 16px;
  cursor: pointer;
  transform: translateY(-50%);
}
</style>
