<script setup>
import { computed, reactive, ref } from 'vue'

import ModalDialog from '@/components/common/ModalDialog.vue'
import { searchAddress } from '@/composables/useKakaoMap'
import { formatDuration, formatMonthDay } from '@/utils/format'

/**
 * 일정 항목 창. mode 'create' 는 S03-f 직접 추가, 'edit' 는 S03-e 항목 수정이다. (화면 명세서 v4)
 * - 직접 추가: 장소명은 필수, 주소는 카카오 주소 검색으로 고르면 좌표가 채워진다. 검색 없이 적은 주소는 좌표가 없어
 *   지도에 표시되지 않는다. (S03-j)
 * - 항목 수정: 수정은 PUT 이라 모든 값을 보내야 하므로 장소 정보(관광지 번호, 장소명, 주소, 좌표)는 그대로 실어 보낸다.
 *   일차를 바꾸면 그 일차의 마지막으로 옮겨진다.
 * - initial 이 있으면(로그인 만료로 보관했던 값) 그 값으로 채운다.
 * 저장은 부르는 쪽이 한다. submit 으로 { dayId, fields } 를 보낸다.
 */
const props = defineProps({
  mode: { type: String, required: true, validator: (value) => ['create', 'edit'].includes(value) },
  days: { type: Array, required: true },
  dayId: { type: Number, required: true },
  item: { type: Object, default: null },
  initial: { type: Object, default: null },
  saving: { type: Boolean, default: false },
  errorMsg: { type: String, default: '' },
})
const emit = defineEmits(['submit', 'delete', 'close'])

const source = { ...(props.item ?? {}), ...(props.initial ?? {}) }
const form = reactive({
  dayId: props.initial?.dayId ?? props.dayId,
  placeName: source.placeName ?? '',
  address: source.address ?? '',
  latitude: source.latitude ?? null,
  longitude: source.longitude ?? null,
  visitTime: source.visitTime ?? '',
  stayMinutes: source.stayMinutes ?? '',
  cost: source.cost ?? '',
  memo: source.memo ?? '',
})

const isCreate = computed(() => props.mode === 'create')
const hasCoords = computed(() => form.latitude != null && form.longitude != null)
const stayLabel = computed(() => (form.stayMinutes === '' ? '' : formatDuration(Number(form.stayMinutes))))

// 주소 검색 (직접 추가만)
const searching = ref(false)
const searchResults = ref(null)
const searchMsg = ref('')

async function clickSearch() {
  const query = form.address.trim()
  if (!query) {
    searchMsg.value = '검색할 주소를 적어주세요'
    return
  }
  searching.value = true
  searchMsg.value = ''
  try {
    searchResults.value = await searchAddress(query)
    if (searchResults.value.length === 0) searchMsg.value = '맞는 주소가 없어요. 도로명이나 지번으로 다시 찾아보세요'
  } catch {
    searchResults.value = null
    searchMsg.value = '주소 검색을 쓸 수 없어요. 좌표 없이 추가할 수 있어요'
  } finally {
    searching.value = false
  }
}

function pickAddress(result) {
  form.address = result.address
  form.latitude = result.latitude
  form.longitude = result.longitude
  searchResults.value = null
  searchMsg.value = ''
}

/** 고른 뒤 주소를 손으로 고치면 좌표가 그 주소와 맞지 않으므로 비운다. */
function onAddressInput() {
  if (isCreate.value) {
    form.latitude = null
    form.longitude = null
  }
}

const toNumberOrNull = (value) => (value === '' || value == null ? null : Number(value))
const toTextOrNull = (value) => (typeof value === 'string' && value.trim() !== '' ? value.trim() : null)

function submitForm() {
  const base = isCreate.value
    ? // 관광지 검색에서 넣다가 로그인이 만료돼 다시 연 창이면 관광지 번호를 그대로 보낸다.
      { attractionNo: props.initial?.attractionNo ?? null, kakaoPlaceId: null }
    : { attractionNo: props.item.attractionNo, kakaoPlaceId: props.item.kakaoPlaceId }
  emit('submit', {
    dayId: form.dayId,
    fields: {
      ...base,
      placeName: toTextOrNull(form.placeName),
      address: toTextOrNull(form.address),
      latitude: form.latitude,
      longitude: form.longitude,
      visitTime: form.visitTime || null,
      stayMinutes: toNumberOrNull(form.stayMinutes),
      cost: toNumberOrNull(form.cost),
      memo: toTextOrNull(form.memo),
    },
  })
}
</script>

<template>
  <ModalDialog :title="isCreate ? '일정 직접 추가' : '일정 항목 수정'" :busy="saving" @close="emit('close')">
    <form id="item-form" class="form" @submit.prevent="submitForm">
      <template v-if="isCreate">
        <label class="field">
          <span class="field-label">장소명</span>
          <input v-model="form.placeName" class="field-input" required maxlength="100" placeholder="예: 친구네 귤밭" />
        </label>
        <div class="field">
          <span class="field-label">주소 <span class="optional">(선택)</span></span>
          <div class="address-row">
            <input
              v-model="form.address"
              class="field-input"
              maxlength="200"
              placeholder="도로명 또는 지번 주소"
              aria-label="주소"
              @input="onAddressInput"
              @keydown.enter.prevent="clickSearch"
            />
            <button type="button" class="btn btn-secondary" :disabled="searching" @click="clickSearch">주소 검색</button>
          </div>
          <ul v-if="searchResults?.length" class="results">
            <li v-for="result in searchResults" :key="`${result.latitude},${result.longitude},${result.address}`">
              <button type="button" @click="pickAddress(result)">{{ result.address }}</button>
            </li>
          </ul>
          <p v-if="searchMsg" class="hint">{{ searchMsg }}</p>
          <p v-else-if="hasCoords" class="ok-msg">좌표가 채워졌어요</p>
          <p v-else class="hint">주소를 검색해서 고르면 좌표가 채워져요. 좌표가 없으면 지도에 표시되지 않아요</p>
        </div>
      </template>
      <div v-else class="place">
        <strong>{{ item.placeName }}</strong>
        <span>{{ item.address || '주소 없음' }}</span>
        <span v-if="!hasCoords" class="no-coords">지도에 표시되지 않아요</span>
      </div>

      <label class="field">
        <span class="field-label">{{ isCreate ? '추가할 일차' : '일차' }}</span>
        <select v-model="form.dayId" class="field-input">
          <option v-for="day in days" :key="day.dayId" :value="day.dayId">
            {{ day.dayNo }}일차 · {{ formatMonthDay(day.date) }}
          </option>
        </select>
      </label>

      <div class="row">
        <label class="field">
          <span class="field-label">방문 시각</span>
          <input v-model="form.visitTime" class="field-input" type="time" />
        </label>
        <label class="field">
          <span class="field-label">머무는 시간 <span class="optional">{{ stayLabel }}</span></span>
          <span class="suffix-input">
            <input v-model="form.stayMinutes" class="field-input" type="number" min="1" step="1" placeholder="90" />
            <span>분</span>
          </span>
        </label>
      </div>

      <label class="field">
        <span class="field-label">비용 <span class="optional">(1인)</span></span>
        <span class="suffix-input">
          <input v-model="form.cost" class="field-input" type="number" min="0" step="1" placeholder="비워두면 비용 미입력" />
          <span>원</span>
        </span>
      </label>

      <label class="field">
        <span class="field-label">메모 <span class="optional">(선택)</span></span>
        <textarea v-model="form.memo" class="field-input memo" maxlength="500" placeholder="일행에게 남길 메모" />
      </label>

      <p v-if="errorMsg" class="error-msg" role="alert">{{ errorMsg }}</p>
    </form>

    <template #actions>
      <button v-if="!isCreate" type="button" class="btn btn-secondary" :disabled="saving" @click="emit('delete')">
        삭제
      </button>
      <button type="submit" form="item-form" class="btn btn-primary" :disabled="saving">
        {{ isCreate ? '추가' : '저장' }}
      </button>
    </template>
  </ModalDialog>
</template>

<style scoped>
.form {
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.place {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 14px 16px;
  border-radius: var(--radius-field);
  background: var(--surface-soft);
}
.place strong {
  font-size: 17px;
}
.place span {
  font-size: 13px;
  color: var(--text-sub);
}
.place .no-coords {
  font-weight: 700;
  color: var(--ink);
}
.address-row {
  display: flex;
  gap: 8px;
}
.address-row .btn {
  height: 52px;
}
.results {
  margin: 0;
  padding: 6px;
  list-style: none;
  border: 1px solid var(--line);
  border-radius: var(--radius-field);
}
.results button {
  width: 100%;
  padding: 10px 12px;
  border: none;
  border-radius: 10px;
  background: none;
  font-size: 14px;
  text-align: left;
  cursor: pointer;
}
.results button:hover {
  background: var(--surface-soft);
}
.hint {
  margin: 0;
  font-size: 13px;
  color: var(--text-muted);
}
.row {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
}
.suffix-input {
  display: flex;
  align-items: center;
  gap: 8px;
  font-weight: 600;
}
select.field-input {
  appearance: auto;
}
.memo {
  height: 88px;
  padding: 14px 18px;
  resize: vertical;
}
</style>
