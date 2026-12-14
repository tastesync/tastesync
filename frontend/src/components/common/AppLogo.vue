<script setup>
import { RouterLink } from 'vue-router'

// compact: 이름 없이 "합" 표시만 보여준다. (S03 여행 작업 화면의 상단 바)
defineProps({ compact: { type: Boolean, default: false } })
</script>

<!-- 로고 (화면 명세서 v3): 검은 사각형의 "합" 과 세 가지 색 점, 그 옆의 "취향합". 누르면 첫 화면으로 간다. -->
<template>
  <RouterLink to="/" class="brand" :aria-label="compact ? '취향합 첫 화면' : undefined">
    <span class="mark" aria-hidden="true">
      합<span class="dots"><i class="coral" /><i class="green" /><i class="blue" /></span>
    </span>
    <span v-if="!compact" class="brand-name">취향합</span>
  </RouterLink>
</template>

<style scoped>
.brand {
  display: flex;
  align-items: center;
  gap: 10px;
  text-decoration: none;
}
.mark {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  border-radius: 10px;
  background: var(--ink);
  color: #fff;
  font-size: 16px;
  font-weight: 800;
}
.dots {
  position: absolute;
  top: 3px;
  right: 3px;
  display: flex;
}
.dots i {
  width: 4px;
  height: 4px;
  border-radius: 50%;
}
.dots i + i {
  margin-left: -1px;
}
.dots .coral {
  background: var(--accent-coral);
}
.dots .green {
  background: var(--accent-green);
}
.dots .blue {
  background: var(--accent-blue);
}
.brand-name {
  font-size: 20px;
  font-weight: 800;
  letter-spacing: -0.04em;
}
</style>
