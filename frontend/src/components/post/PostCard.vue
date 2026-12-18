<script setup>
import { computed } from 'vue'
import { RouterLink } from 'vue-router'

import { formatDateDot } from '@/utils/format'
import { toImageUrl } from '@/utils/postPolicy'

/** 게시글 목록 한 줄 (S07-a). post: PostSummaryResponse */
const props = defineProps({ post: { type: Object, required: true } })

const imageUrl = computed(() => toImageUrl(props.post.imagePath))
</script>

<template>
  <RouterLink :to="`/posts/${post.postId}`" class="post">
    <img v-if="imageUrl" :src="imageUrl" alt="" class="thumb" loading="lazy" />
    <span v-else class="thumb none">사진 없음</span>
    <span class="text">
      <span class="head">
        <strong class="title">{{ post.title }}</strong>
        <span v-if="post.hasTrip" class="badge">일정 첨부</span>
      </span>
      <span class="meta">{{ post.authorName }} · {{ formatDateDot(post.createdAt) }}</span>
    </span>
  </RouterLink>
</template>

<style scoped>
.post {
  display: flex;
  align-items: center;
  gap: 20px;
  padding: 18px 0;
  border-bottom: 1px solid var(--line);
  text-decoration: none;
}
.post:hover .title {
  text-decoration: underline;
}
.thumb {
  flex: none;
  width: 96px;
  height: 72px;
  border-radius: 14px;
  background: var(--surface-soft);
  object-fit: cover;
}
.thumb.none {
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 12px;
  color: var(--text-placeholder);
}
.text {
  flex: 1;
  min-width: 0;
}
.head {
  display: flex;
  align-items: center;
  gap: 8px;
}
.title {
  overflow: hidden;
  font-size: 18px;
  font-weight: 700;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.badge {
  flex: none;
  padding: 3px 8px;
  border-radius: var(--radius-pill);
  background: var(--ink);
  color: #fff;
  font-size: 11px;
  font-weight: 700;
}
.meta {
  display: block;
  margin-top: 6px;
  font-size: 14px;
  color: var(--text-sub);
}
</style>
