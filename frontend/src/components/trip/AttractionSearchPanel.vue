<script setup>
import { computed, onMounted, reactive, ref } from 'vue'

import * as attractionApi from '@/api/attraction'
import { formatDuration, formatWon } from '@/utils/format'

/**
 * S03 가운데 칸: 관광지 검색(S03-a·b)과 상세 패널(S03-c·d).
 * - 지역은 여행 지역으로 고정이다. 키워드나 유형 중 하나는 있어야 검색한다(빈 검색은 시범 지역 전체가 나온다).
 * - "+ 일정에"는 고른 일차 마지막에 바로 넣는다. 상세의 "N일차에 추가"는 기본 체류 시간과 예상 비용도 함께 보낸다.
 * - 고른 일차에 같은 관광지가 이미 있으면 "✓ 추가됨"으로 보여준다.
 * - 실제 저장은 부모(TripWorkspaceView)가 한다: add 이벤트 { attraction, stayMinutes, cost }.
 *
 * 화면 명세서와 다른 점: 관심 분야 칩 대신 관광지 유형 선택을 둔다.
 * 관광지 검색 API 에 관심 분야 조건이 없기 때문이다(B 와 정할 것, CLAUDE.md 10절).
 */
const props = defineProps({
  sidoCode: { type: Number, required: true },
  sidoName: { type: String, default: '' },
  day: { type: Object, default: null }, // 고른 일차 { dayId, dayNo, items }
  addingNo: { type: Number, default: null }, // 지금 추가 중인 관광지 번호
})
const emit = defineEmits(['add'])

const PAGE_SIZE = 20

const keyword = ref('')
const contentTypeId = ref('')
const contentTypes = ref([])
const tagLabels = ref({})

const result = reactive({ query: null, items: [], totalCount: 0, page: 0, loading: false, error: '' })
const hasMore = computed(() => result.items.length < result.totalCount)
const hint = ref('')

const detail = reactive({ open: false, loading: false, error: '', data: null })

onMounted(async () => {
  // 목록 두 개는 실패해도 검색은 된다. 유형 선택만 비고, 관심 분야는 코드 그대로 보인다.
  const [types, tags] = await Promise.allSettled([attractionApi.getContentTypes(), attractionApi.getTags()])
  if (types.status === 'fulfilled') contentTypes.value = types.value
  if (tags.status === 'fulfilled') tagLabels.value = Object.fromEntries(tags.value.map((tag) => [tag.code, tag.label]))
})

function isAdded(attractionNo) {
  return props.day?.items.some((item) => item.attractionNo === attractionNo) ?? false
}

async function fetchPage(query, page) {
  result.loading = true
  result.error = ''
  try {
    const data = await attractionApi.search({ sidoCode: props.sidoCode, ...query, page, size: PAGE_SIZE })
    result.items = page === 1 ? data.items : [...result.items, ...data.items]
    result.totalCount = data.totalCount
    result.page = page
  } catch (failure) {
    result.error = failure.msg
  } finally {
    result.loading = false
  }
}

function submitSearch() {
  const query = { keyword: keyword.value.trim(), contentTypeId: contentTypeId.value ? Number(contentTypeId.value) : null }
  if (!query.keyword && !query.contentTypeId) {
    hint.value = '이름이나 유형을 하나 이상 넣어주세요'
    return
  }
  hint.value = ''
  detail.open = false
  result.query = query
  result.items = []
  result.totalCount = 0
  fetchPage(query, 1)
}

function loadMore() {
  if (!result.loading && hasMore.value) fetchPage(result.query, result.page + 1)
}

async function openDetail(attractionNo) {
  Object.assign(detail, { open: true, loading: true, error: '', data: null })
  try {
    detail.data = await attractionApi.getDetail(attractionNo)
  } catch (failure) {
    detail.error = failure.msg
  } finally {
    detail.loading = false
  }
}

function addFromList(attraction) {
  emit('add', { attraction, stayMinutes: null, cost: null })
}

function addFromDetail() {
  const data = detail.data
  emit('add', { attraction: data, stayMinutes: data.defaultStayMinutes, cost: data.estimatedCost })
}

/** "제주특별자치도 제주시 구좌읍 ..." → "제주시 구좌읍" (목록 한 줄용) */
function shortAddress(address) {
  const words = (address ?? '').split(/\s+/).filter(Boolean)
  return words.slice(1, 3).join(' ')
}

/** 관광공사 소개에는 <br> 같은 태그가 섞여 있어 글자만 남긴다. */
function plainOverview(text) {
  return (text ?? '')
    .replace(/<br\s*\/?>/gi, '\n')
    .replace(/<[^>]*>/g, '')
    .replace(/&nbsp;/g, ' ')
    .replace(/&amp;/g, '&')
    .trim()
}

function costLabel(cost) {
  if (cost == null) return '정보 없음'
  return cost === 0 ? '무료' : `${formatWon(cost)}원`
}

function hideBrokenImage(event) {
  event.target.style.display = 'none'
}
</script>

<template>
  <section class="search-panel">
    <!-- 상세 패널 (S03-c·d) -->
    <template v-if="detail.open">
      <button type="button" class="back" @click="detail.open = false">‹ 검색 결과</button>

      <p v-if="detail.loading" class="state">불러오는 중…</p>
      <p v-else-if="detail.error" class="state error-msg" role="alert">{{ detail.error }}</p>

      <article v-else-if="detail.data" class="detail">
        <div class="photo">
          <span>대표 이미지 없음</span>
          <img
            v-if="detail.data.firstImage1"
            :src="detail.data.firstImage1"
            :alt="detail.data.title"
            referrerpolicy="no-referrer"
            @error="hideBrokenImage"
          />
        </div>
        <h3>{{ detail.data.title }}</h3>
        <p class="address">{{ detail.data.address || '주소 정보 없음' }}</p>
        <div v-if="detail.data.interestTags.length" class="tags">
          <span v-for="tag in detail.data.interestTags" :key="tag" class="tag">{{ tagLabels[tag] ?? tag }}</span>
        </div>

        <dl class="facts">
          <div>
            <dt>기본 체류 시간</dt>
            <dd>{{ detail.data.defaultStayMinutes ? formatDuration(detail.data.defaultStayMinutes) : '정보 없음' }}</dd>
          </div>
          <div>
            <dt>예상 비용 (1인)</dt>
            <dd>{{ costLabel(detail.data.estimatedCost) }}</dd>
          </div>
        </dl>

        <p v-if="plainOverview(detail.data.overview)" class="overview">{{ plainOverview(detail.data.overview) }}</p>
        <p v-else class="overview none">소개가 아직 없어요</p>

        <button
          type="button"
          class="btn btn-primary add-detail"
          :disabled="!day || isAdded(detail.data.attractionNo) || addingNo === detail.data.attractionNo"
          @click="addFromDetail"
        >
          <template v-if="isAdded(detail.data.attractionNo)">✓ {{ day.dayNo }}일차에 추가됨</template>
          <template v-else-if="addingNo === detail.data.attractionNo">추가하는 중…</template>
          <template v-else>{{ day?.dayNo }}일차에 추가</template>
        </button>
        <p class="source">출처: 한국관광공사</p>
      </article>
    </template>

    <!-- 검색 (S03-a·b) -->
    <template v-else>
      <span class="region">{{ sidoName }} · 고정</span>
      <form class="search-form" role="search" @submit.prevent="submitSearch">
        <input v-model="keyword" class="search-input" maxlength="100" placeholder="관광지 이름으로 검색" aria-label="관광지 이름" />
        <button type="submit" class="search-button" aria-label="검색" :disabled="result.loading">⌕</button>
      </form>
      <select v-model="contentTypeId" class="type-select" aria-label="관광지 유형" @change="result.query && submitSearch()">
        <option value="">유형 전체</option>
        <option v-for="type in contentTypes" :key="type.contentTypeId" :value="type.contentTypeId">
          {{ type.contentTypeName }}
        </option>
      </select>
      <p v-if="hint" class="hint">{{ hint }}</p>

      <div v-if="!result.query" class="search-empty">키워드나 유형으로 찾아보세요</div>

      <template v-else>
        <p v-if="result.error" class="state error-msg" role="alert">{{ result.error }}</p>
        <p v-else-if="result.page" class="count">검색 결과 {{ formatWon(result.totalCount) }}곳</p>

        <div v-if="result.page && !result.items.length && !result.error" class="search-empty">
          맞는 관광지가 없어요<br />다른 이름으로 찾아보세요
        </div>

        <ul v-if="result.items.length" class="results">
          <li v-for="attraction in result.items" :key="attraction.attractionNo" class="result">
            <button type="button" class="result-main" @click="openDetail(attraction.attractionNo)">
              <span class="thumb">
                <img
                  v-if="attraction.firstImage1"
                  :src="attraction.firstImage1"
                  alt=""
                  loading="lazy"
                  referrerpolicy="no-referrer"
                  @error="hideBrokenImage"
                />
              </span>
              <span class="result-text">
                <strong>{{ attraction.title }}</strong>
                <small>{{ shortAddress(attraction.address) || '주소 정보 없음' }}</small>
              </span>
            </button>
            <span v-if="isAdded(attraction.attractionNo)" class="added">✓ 추가됨</span>
            <button
              v-else
              type="button"
              class="add"
              :disabled="!day || addingNo != null"
              @click="addFromList(attraction)"
            >
              {{ addingNo === attraction.attractionNo ? '추가 중' : '+ 일정에' }}
            </button>
          </li>
        </ul>

        <button v-if="hasMore" type="button" class="btn btn-secondary more" :disabled="result.loading" @click="loadMore">
          {{ result.loading ? '불러오는 중…' : '더 보기' }}
        </button>
        <p v-else-if="result.loading" class="state">찾는 중…</p>
        <p v-if="result.items.length" class="hint">결과를 누르면 상세 패널이 열려요</p>
      </template>
    </template>
  </section>
</template>

<style scoped>
.search-panel {
  display: flex;
  flex-direction: column;
  gap: 12px;
  min-height: 0;
  padding: 16px;
  overflow-y: auto;
  border-right: 1px solid var(--line);
  background: #fafaf8;
}
.region {
  align-self: flex-start;
  padding: 6px 10px;
  border-radius: var(--radius-pill);
  background: var(--line);
  font-size: 12px;
  font-weight: 700;
}
.search-form {
  display: flex;
  gap: 6px;
}
.search-input {
  flex: 1;
  min-width: 0;
  height: 44px;
  padding: 0 14px;
  border: 1px solid var(--stripe-2);
  border-radius: 12px;
  background: var(--surface);
  font-size: 14px;
}
.search-button {
  width: 44px;
  border: none;
  border-radius: 12px;
  background: var(--ink);
  color: #fff;
  font-size: 18px;
  cursor: pointer;
}
.type-select {
  height: 38px;
  padding: 0 10px;
  border: 1px solid var(--stripe-2);
  border-radius: 10px;
  background: var(--surface);
  font-size: 13px;
}
.hint {
  margin: 0;
  font-size: 12px;
  color: var(--text-muted);
}
.count {
  margin: 4px 0 0;
  font-size: 13px;
  font-weight: 700;
}
.state {
  margin: 0;
  font-size: 13px;
  color: var(--text-sub);
}
.search-empty {
  display: flex;
  flex: 1;
  align-items: center;
  justify-content: center;
  min-height: 160px;
  border-radius: 14px;
  background: var(--surface);
  font-size: 13px;
  line-height: 1.6;
  text-align: center;
  color: var(--text-placeholder);
}

.results {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin: 0;
  padding: 0;
  list-style: none;
}
.result {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px;
  border-radius: 14px;
  background: var(--surface);
}
.result-main {
  display: flex;
  flex: 1;
  align-items: center;
  gap: 10px;
  min-width: 0;
  padding: 0;
  border: none;
  background: none;
  text-align: left;
  cursor: pointer;
}
.thumb {
  flex: none;
  width: 48px;
  height: 48px;
  overflow: hidden;
  border-radius: 10px;
  background: repeating-linear-gradient(135deg, var(--stripe-1) 0 6px, var(--stripe-2) 6px 12px);
}
.thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}
.result-text {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}
.result-text strong {
  overflow: hidden;
  font-size: 14px;
  white-space: nowrap;
  text-overflow: ellipsis;
}
.result-text small {
  font-size: 12px;
  color: var(--text-muted);
}
.add,
.added {
  flex: none;
  padding: 7px 10px;
  border-radius: var(--radius-pill);
  font-size: 12px;
  font-weight: 700;
}
.add {
  border: 1px solid var(--stripe-2);
  background: var(--surface);
  cursor: pointer;
}
.add:disabled {
  cursor: default;
  opacity: 0.5;
}
.added {
  color: var(--text-sub);
  background: var(--surface-soft);
}
.more {
  height: 40px;
}

/* 상세 패널 */
.back {
  align-self: flex-start;
  padding: 0;
  border: none;
  background: none;
  font-size: 13px;
  font-weight: 700;
  color: var(--text-sub);
  cursor: pointer;
}
.detail {
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.photo {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  height: 180px;
  overflow: hidden;
  border-radius: 14px;
  background: repeating-linear-gradient(135deg, var(--stripe-1) 0 8px, var(--stripe-2) 8px 16px);
  font-size: 12px;
  color: var(--text-muted);
}
.photo img {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  object-fit: cover;
}
.detail h3 {
  margin: 4px 0 0;
  font-size: 18px;
}
.address {
  margin: 0;
  font-size: 13px;
  color: var(--text-sub);
}
.tags {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}
.tag {
  padding: 4px 9px;
  border-radius: var(--radius-pill);
  background: var(--line);
  font-size: 12px;
  font-weight: 700;
}
.facts {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 8px;
  margin: 0;
}
.facts div {
  padding: 10px 12px;
  border-radius: 12px;
  background: var(--surface);
}
.facts dt {
  font-size: 12px;
  color: var(--text-muted);
}
.facts dd {
  margin: 2px 0 0;
  font-size: 14px;
  font-weight: 700;
}
.overview {
  margin: 0;
  font-size: 13px;
  line-height: 1.7;
  white-space: pre-line;
  color: var(--text-strong);
}
.overview.none {
  color: var(--text-placeholder);
}
.add-detail {
  height: 46px;
}
.source {
  margin: 0;
  font-size: 11px;
  text-align: center;
  color: var(--text-muted);
}

/* 좁은 화면: S03 이 위에서 아래로 쌓을 때 */
@media (max-width: 1100px) {
  .search-panel {
    max-height: 640px;
    border-right: none;
    border-bottom: 1px solid var(--line);
  }
}
</style>
