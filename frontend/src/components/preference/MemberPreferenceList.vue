<script setup>
import { computed } from 'vue'

/**
 * 일행이 고른 관심 분야 (화면명세서 S04-d 오른쪽 상자). 입력한 사람만 이름과 태그를 보여 준다.
 * 점 색은 A 의 S03 참여자 아바타와 같은 순서(코랄·초록·파랑)다.
 */
const props = defineProps({
  /** [{ mno, name, interestTags, submitted }] (참여 순) */
  preferences: { type: Array, default: () => [] },
  /** 태그 코드 → 표시 이름 */
  tagLabels: { type: Object, default: () => ({}) },
  /** 이 회원은 빼고 보여 준다 (보통 나) */
  hideMno: { type: Number, default: null },
})

const MEMBER_COLORS = ['var(--accent-coral)', 'var(--accent-green)', 'var(--accent-blue)']

const rows = computed(() =>
  props.preferences
    .map((member, index) => ({ ...member, color: MEMBER_COLORS[index % MEMBER_COLORS.length] }))
    .filter((member) => member.submitted && member.mno !== props.hideMno),
)
</script>

<template>
  <section class="member-preferences">
    <h3>일행이 고른 관심 분야</h3>
    <div v-for="member in rows" :key="member.mno" class="member">
      <p class="name"><span class="dot" :style="{ background: member.color }" />{{ member.name }}</p>
      <div class="tags">
        <span v-for="tag in member.interestTags" :key="tag" class="tag">{{ tagLabels[tag] ?? tag }}</span>
      </div>
    </div>
    <p v-if="!rows.length" class="empty">아직 고른 일행이 없어요</p>
  </section>
</template>

<style scoped>
.member-preferences {
  display: flex;
  flex-direction: column;
  gap: 18px;
  align-self: flex-start;
  padding: 28px;
  border-radius: var(--radius-card);
  background: var(--surface-soft);
}
h3 {
  margin: 0;
  font-size: 15px;
  font-weight: 700;
}
.member {
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.name {
  display: flex;
  align-items: center;
  gap: 8px;
  margin: 0;
  font-size: 14px;
  font-weight: 600;
}
.dot {
  width: 10px;
  height: 10px;
  border-radius: 50%;
}
.tags {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}
.tag {
  padding: 6px 12px;
  border-radius: var(--radius-pill);
  background: var(--surface);
  font-size: 13px;
}
.empty {
  margin: 0;
  font-size: 13px;
  color: var(--text-muted);
}
</style>
