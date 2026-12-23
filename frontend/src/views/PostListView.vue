<script setup>
import { computed, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'

import * as postApi from '@/api/post'
import PostCard from '@/components/post/PostCard.vue'

/**
 * S07-a 게시판 목록 · S07-b 검색 결과 없음 (화면 명세서 v4). 로그인 없이 볼 수 있다.
 * 검색어와 페이지는 주소(?keyword=&page=)에 둔다. 글을 보고 뒤로 와도 보던 목록이 그대로다.
 */
const PAGE_SIZE = 10
const PAGE_BUTTONS = 5

const route = useRoute()
const router = useRouter()

const posts = ref([])
const totalCount = ref(0)
const loading = ref(true)
const errorMsg = ref('')
const searchText = ref('')

const keyword = computed(() => String(route.query.keyword ?? '').trim())
const page = computed(() => Math.max(1, Number.parseInt(route.query.page, 10) || 1))
const lastPage = computed(() => Math.max(1, Math.ceil(totalCount.value / PAGE_SIZE)))
/** 지금 페이지를 가운데에 둔 최대 5개의 페이지 번호 */
const pageNumbers = computed(() => {
  const first = Math.max(1, Math.min(page.value - 2, lastPage.value - PAGE_BUTTONS + 1))
  return Array.from({ length: Math.min(PAGE_BUTTONS, lastPage.value) }, (_, index) => first + index)
})

let latestRequest = 0

async function loadPosts() {
  const request = ++latestRequest
  loading.value = true
  errorMsg.value = ''
  try {
    const result = await postApi.getPosts({ keyword: keyword.value, page: page.value, size: PAGE_SIZE })
    if (request !== latestRequest) return // 그사이 다른 검색이나 페이지로 바뀌었다.
    posts.value = result.items
    totalCount.value = result.totalCount
    // 글이 지워져 없어진 페이지면 마지막 페이지로 간다.
    if (page.value > lastPage.value) router.replace(pageLink(lastPage.value))
  } catch (failure) {
    if (request === latestRequest) errorMsg.value = failure.msg
  } finally {
    if (request === latestRequest) loading.value = false
  }
}

function pageLink(number) {
  const query = {}
  if (keyword.value) query.keyword = keyword.value
  if (number > 1) query.page = number
  return { path: '/posts', query }
}

function submitSearch() {
  const next = searchText.value.trim()
  router.push({ path: '/posts', query: next ? { keyword: next } : {} })
}

function clearSearch() {
  searchText.value = ''
  if (keyword.value) router.push('/posts')
}

watch(
  [keyword, page],
  () => {
    if (route.name !== 'post-list') return // 다른 화면으로 떠나는 중이다.
    searchText.value = keyword.value
    loadPosts()
  },
  { immediate: true },
)
</script>

<template>
  <main class="post-list">
    <div class="top">
      <div>
        <h1 class="page-title">여행 이야기</h1>
        <p class="page-sub">다른 일행들이 다녀온 일정을 구경해보세요</p>
      </div>
      <div class="tools">
        <form class="search" role="search" @submit.prevent="submitSearch">
          <input v-model="searchText" maxlength="100" placeholder="제목으로 검색" aria-label="제목으로 검색" />
          <button v-if="searchText" type="button" aria-label="검색어 지우기" @click="clearSearch">×</button>
          <button type="submit" aria-label="검색">⌕</button>
        </form>
        <RouterLink to="/posts/new" class="btn btn-primary">글쓰기</RouterLink>
      </div>
    </div>

    <p v-if="errorMsg" class="error-msg" role="alert">{{ errorMsg }}</p>
    <section v-else-if="!loading && posts.length === 0" class="empty">
      <template v-if="keyword">
        <h2>‘{{ keyword }}’에 맞는 글이 없어요</h2>
        <p>다른 단어로 검색해보세요</p>
      </template>
      <template v-else>
        <h2>아직 올라온 글이 없어요</h2>
        <p>첫 여행 이야기를 들려주세요</p>
      </template>
    </section>
    <ul v-else class="posts" :aria-busy="loading">
      <li v-for="post in posts" :key="post.postId"><PostCard :post="post" /></li>
    </ul>

    <nav v-if="!errorMsg && posts.length && lastPage > 1" class="pages" aria-label="페이지">
      <RouterLink v-if="page > 1" :to="pageLink(page - 1)" aria-label="이전 페이지">‹</RouterLink>
      <span v-else aria-hidden="true">‹</span>
      <RouterLink
        v-for="number in pageNumbers"
        :key="number"
        :to="pageLink(number)"
        :class="{ current: number === page }"
        :aria-current="number === page ? 'page' : undefined"
      >
        {{ number }}
      </RouterLink>
      <RouterLink v-if="page < lastPage" :to="pageLink(page + 1)" aria-label="다음 페이지">›</RouterLink>
      <span v-else aria-hidden="true">›</span>
    </nav>
  </main>
</template>

<style scoped>
.post-list {
  display: flex;
  flex-direction: column;
  gap: 24px;
  max-width: 1280px;
  min-height: calc(100vh - 72px);
  margin: 0 auto;
  padding: 40px 96px;
}
.top {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
}
.tools {
  display: flex;
  gap: 10px;
}
.search {
  display: flex;
  align-items: center;
  width: 280px;
  height: 48px;
  padding: 0 12px 0 20px;
  border: 2px solid transparent;
  border-radius: var(--radius-pill);
  background: var(--surface-soft);
}
.search:focus-within {
  border-color: var(--ink);
  background: var(--surface);
}
.search input {
  flex: 1;
  min-width: 0;
  border: none;
  background: none;
  font-size: 15px;
  outline: none;
}
.search input::placeholder {
  color: var(--text-placeholder);
}
.search button {
  width: 28px;
  height: 28px;
  border: none;
  background: none;
  color: var(--text-sub);
  cursor: pointer;
}
.posts {
  margin: 0;
  padding: 0;
  list-style: none;
}
.empty {
  display: flex;
  flex: 1;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 10px;
  text-align: center;
}
.empty h2 {
  margin: 0;
  font-size: 24px;
  font-weight: 800;
  letter-spacing: -0.03em;
  overflow-wrap: anywhere;
}
.empty p {
  margin: 0;
  font-size: 15px;
  color: var(--text-sub);
}
.pages {
  display: flex;
  justify-content: center;
  gap: 6px;
  margin-top: auto;
}
.pages > * {
  display: flex;
  align-items: center;
  justify-content: center;
  min-width: 36px;
  height: 36px;
  border-radius: var(--radius-pill);
  text-decoration: none;
}
.pages > span {
  color: var(--text-placeholder);
}
.pages .current {
  background: var(--ink);
  color: #fff;
  font-weight: 700;
}
@media (max-width: 960px) {
  .post-list {
    padding: 32px 24px;
  }
  .tools {
    width: 100%;
  }
  .search {
    flex: 1;
    width: auto;
    min-width: 0;
  }
}
</style>
