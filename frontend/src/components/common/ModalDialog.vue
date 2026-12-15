<script setup>
import { onBeforeUnmount, onMounted } from 'vue'

/**
 * 가운데 뜨는 창 (화면 명세서 v3 S03-e~h). 제목과 × 버튼, 본문 슬롯, 아래 버튼 슬롯(actions)이 있다.
 * 바깥을 누르거나 Esc 를 누르면 close 를 보낸다. 저장 중에는 부르는 쪽이 busy 로 닫기를 막는다.
 */
const props = defineProps({
  title: { type: String, default: '' },
  busy: { type: Boolean, default: false },
  width: { type: Number, default: 480 },
})
const emit = defineEmits(['close'])

function requestClose() {
  if (!props.busy) emit('close')
}
function onKeydown(event) {
  if (event.key === 'Escape') requestClose()
}
onMounted(() => document.addEventListener('keydown', onKeydown))
onBeforeUnmount(() => document.removeEventListener('keydown', onKeydown))
</script>

<template>
  <Teleport to="body">
    <div class="backdrop" @click.self="requestClose">
      <section class="dialog" role="dialog" aria-modal="true" :aria-label="title" :style="{ width: `${width}px` }">
        <header v-if="title" class="head">
          <h2>{{ title }}</h2>
          <button type="button" class="close" aria-label="닫기" :disabled="busy" @click="requestClose">×</button>
        </header>
        <div class="body"><slot /></div>
        <footer v-if="$slots.actions" class="actions"><slot name="actions" /></footer>
      </section>
    </div>
  </Teleport>
</template>

<style scoped>
.backdrop {
  position: fixed;
  inset: 0;
  z-index: 50;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 24px;
  background: rgba(24, 24, 26, 0.4);
}
.dialog {
  display: flex;
  flex-direction: column;
  gap: 20px;
  max-width: 100%;
  max-height: calc(100vh - 48px);
  padding: 28px;
  overflow-y: auto;
  border-radius: var(--radius-card);
  background: var(--surface);
  box-shadow: rgba(0, 0, 0, 0.2) 0 24px 64px;
}
.head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.head h2 {
  margin: 0;
  font-size: 22px;
  font-weight: 800;
  letter-spacing: -0.03em;
}
.close {
  width: 36px;
  height: 36px;
  border: none;
  border-radius: 50%;
  background: var(--surface-soft-2);
  font-size: 20px;
  cursor: pointer;
}
.body {
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.actions {
  display: flex;
  gap: 8px;
}
.actions :slotted(.btn) {
  flex: 1;
}
</style>
