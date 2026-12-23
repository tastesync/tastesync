<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'

import * as postApi from '@/api/post'
import ModalDialog from '@/components/common/ModalDialog.vue'
import TripSnapshotView from '@/components/post/TripSnapshotView.vue'
import { useAuthStore } from '@/stores/auth'
import { formatDateDot } from '@/utils/format'
import { toImageUrl } from '@/utils/postPolicy'

/**
 * S07-c·d 게시글 상세, S07-e 삭제 확인 창 (화면 명세서 v4). 로그인 없이 볼 수 있다.
 * 수정·삭제는 내 글에만 보인다. 실제 권한은 서버가 검사한다.
 */
const auth = useAuthStore()
const route = useRoute()
const router = useRouter()

const post = ref(null)
const errorMsg = ref('')
const deleteDialog = reactive({ open: false, saving: false, error: '' })

const isMine = computed(() => auth.member != null && post.value?.authorMno === auth.member.mno)
const imageUrl = computed(() => toImageUrl(post.value?.imagePath))

onMounted(async () => {
  try {
    post.value = await postApi.getDetail(route.params.postId)
  } catch (failure) {
    errorMsg.value = failure.resCode === 'P001' ? '글이 없거나 삭제됐어요' : failure.msg
  }
})

function openDelete() {
  deleteDialog.error = ''
  deleteDialog.open = true
}

async function confirmDelete() {
  deleteDialog.error = ''
  deleteDialog.saving = true
  try {
    await postApi.deletePost(post.value.postId)
    router.replace('/posts')
  } catch (failure) {
    deleteDialog.error = failure.msg
  } finally {
    deleteDialog.saving = false
  }
}
</script>

<template>
  <header class="bar">
    <RouterLink to="/posts" class="back"><span aria-hidden="true">‹</span>게시판</RouterLink>
    <div v-if="isMine" class="actions">
      <RouterLink :to="`/posts/${post.postId}/edit`" class="small">수정</RouterLink>
      <button type="button" class="small" @click="openDelete">삭제</button>
    </div>
  </header>

  <main v-if="errorMsg" class="missing">
    <h1>{{ errorMsg }}</h1>
    <RouterLink to="/posts" class="btn btn-primary">게시판으로</RouterLink>
  </main>

  <main v-else-if="post" class="post" :class="{ single: !post.trip }">
    <article>
      <h1>{{ post.title }}</h1>
      <div class="author">
        <span class="avatar" aria-hidden="true">{{ post.authorName.charAt(0) }}</span>
        <span><b>{{ post.authorName }}</b> · {{ formatDateDot(post.createdAt) }}</span>
      </div>
      <img v-if="imageUrl" :src="imageUrl" alt="첨부 사진" class="photo" />
      <!-- 본문은 글자로만 보여준다(v-html 금지). 줄바꿈은 CSS 로 살린다. -->
      <p class="content">{{ post.content }}</p>
    </article>
    <TripSnapshotView v-if="post.trip" :trip="post.trip" />
  </main>

  <ModalDialog v-if="deleteDialog.open" :busy="deleteDialog.saving" :width="440" @close="deleteDialog.open = false">
    <div class="confirm">
      <h2>이 글을 삭제할까요?</h2>
      <p>삭제하면 되돌릴 수 없어요.</p>
      <p v-if="deleteDialog.error" class="error-msg" role="alert">{{ deleteDialog.error }}</p>
    </div>
    <template #actions>
      <button type="button" class="btn btn-secondary" :disabled="deleteDialog.saving" @click="deleteDialog.open = false">
        취소
      </button>
      <button type="button" class="btn btn-primary" :disabled="deleteDialog.saving" @click="confirmDelete">삭제</button>
    </template>
  </ModalDialog>
</template>

<style scoped>
.bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: 72px;
  padding: 0 40px;
  border-bottom: 1px solid var(--line);
}
.back {
  display: flex;
  align-items: center;
  gap: 16px;
  font-size: 17px;
  font-weight: 700;
  text-decoration: none;
}
.back span {
  font-size: 22px;
  font-weight: 400;
  color: var(--text-label);
}
.actions {
  display: flex;
  gap: 8px;
}
.small {
  padding: 10px 18px;
  border: none;
  border-radius: var(--radius-pill);
  background: var(--surface-soft-2);
  font-size: 14px;
  font-weight: 600;
  line-height: 1.2;
  text-decoration: none;
  cursor: pointer;
}
.post {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 400px;
  align-items: start;
  gap: 48px;
  max-width: 1280px;
  margin: 0 auto;
  padding: 40px 96px;
}
.post.single {
  grid-template-columns: minmax(0, 1fr);
  max-width: 960px;
}
article {
  display: flex;
  flex-direction: column;
  gap: 18px;
}
h1 {
  margin: 0;
  font-size: 32px;
  font-weight: 800;
  line-height: 1.25;
  letter-spacing: -0.04em;
  overflow-wrap: anywhere;
}
.author {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 14px;
  color: var(--text-sub);
}
.author b {
  color: var(--ink);
}
.avatar {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  border-radius: 50%;
  background: var(--accent-coral);
  color: #fff;
  font-size: 13px;
  font-weight: 700;
}
.photo {
  width: 100%;
  max-height: 560px;
  border-radius: 20px;
  background: var(--surface-soft);
  object-fit: contain;
}
.content {
  margin: 0;
  font-size: 16px;
  line-height: 1.75;
  color: var(--text-strong);
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}
.missing {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 24px;
  min-height: calc(100vh - 72px);
  padding: 24px;
  text-align: center;
}
.missing h1 {
  font-size: 24px;
}
.confirm h2 {
  margin: 0 0 14px;
  font-size: 22px;
  font-weight: 800;
  letter-spacing: -0.03em;
}
.confirm p {
  margin: 0 0 8px;
  font-size: 15px;
}
@media (max-width: 960px) {
  .bar {
    padding: 0 24px;
  }
  .post {
    grid-template-columns: minmax(0, 1fr);
    padding: 32px 24px;
  }
}
</style>
