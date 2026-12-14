<script setup>
import { onBeforeUnmount, onMounted, ref } from 'vue'

import { CONFLICT_EVENT } from '@/api/http'

/**
 * version 충돌(409 T007) 배너 (화면 명세서 v3 공통 상태 · 배너). http.js 가 보내는 CONFLICT_EVENT 를 받아 화면 위에 띄운다.
 * 입력 중인 값은 건드리지 않는다. "새로고침"을 누르면 reload 를 보내고, 부르는 쪽이 최신 일정을 다시 불러온다.
 * 자동 병합은 하지 않는다. (노션 공통 규칙 · version 충돌)
 */
const emit = defineEmits(['reload'])

const visible = ref(false)

function show() {
  visible.value = true
}
function clickReload() {
  visible.value = false
  emit('reload')
}

onMounted(() => window.addEventListener(CONFLICT_EVENT, show))
onBeforeUnmount(() => window.removeEventListener(CONFLICT_EVENT, show))
</script>

<template>
  <div v-if="visible" class="conflict" role="alert">
    <span class="mark" aria-hidden="true">!</span>
    <div class="text">
      <strong>다른 일행이 방금 일정을 고쳤어요</strong>
      <span>새로고침 후 다시 저장해주세요</span>
    </div>
    <button type="button" class="btn btn-primary" @click="clickReload">새로고침</button>
  </div>
</template>

<style scoped>
.conflict {
  position: fixed;
  top: 16px;
  left: 50%;
  z-index: 60;
  display: flex;
  align-items: center;
  gap: 14px;
  width: min(560px, calc(100vw - 32px));
  padding: 14px 14px 14px 18px;
  border-radius: 18px;
  background: var(--surface);
  box-shadow: rgba(0, 0, 0, 0.18) 0 12px 32px;
  transform: translateX(-50%);
}
.mark {
  display: flex;
  flex: none;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  border-radius: 50%;
  background: var(--ink);
  color: #fff;
  font-weight: 800;
}
.text {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 2px;
  font-size: 14px;
}
.text span {
  color: var(--text-sub);
  font-size: 13px;
}
.btn {
  height: 40px;
  padding: 0 18px;
  font-size: 14px;
}
</style>
