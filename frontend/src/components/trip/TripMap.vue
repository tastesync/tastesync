<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'

import { loadKakaoMaps } from '@/composables/useKakaoMap'
import { DEFAULT_CENTER, dayColor, hasCoords } from '@/utils/dayColors'

/**
 * F05 지도. 서버 호출 없이 여행 상세의 좌표와 순서로 그린다. (화면 명세서 v4 S03-a 오른쪽, S03-i)
 * - 일차별 색으로 순번 마커를 찍고, 방문 순서대로 직선으로 잇는다. 실제 도로 경로가 아니다.
 * - 좌표가 없는 항목은 마커와 선에서 빼고, 앞뒤 좌표 항목끼리 잇는다. 순번은 목록과 같게 sortOrder 를 쓴다.
 * - mode 'day': 고른 일차만 그린다. 'all': 모든 일차를 그리고 고른 일차를 진하게 보여준다.
 * - days 가 바뀌면(편집, 다시 불러오기) 모두 지우고 다시 그린다. 일차 10개 × 항목 수십 개라 충분히 빠르다.
 */
const props = defineProps({
  days: { type: Array, required: true },
  selectedDayId: { type: Number, default: null },
  mode: { type: String, default: 'day', validator: (value) => ['day', 'all'].includes(value) },
})

const container = ref(null)
const failed = ref(false)

let kakao = null
let map = null
let drawn = [] // 지도에 올린 마커·선. 다시 그릴 때 모두 지운다.
let resizeObserver = null

const selectedDay = computed(() => props.days.find((day) => day.dayId === props.selectedDayId) ?? null)
const visibleDays = computed(() => {
  if (props.mode === 'all') return props.days
  return selectedDay.value ? [selectedDay.value] : []
})
const label = computed(() => {
  if (props.mode === 'all') return '지도 · 전체 일차'
  return selectedDay.value ? `지도 · ${selectedDay.value.dayNo}일차` : '지도'
})
const isEmpty = computed(() => !visibleDays.value.some((day) => day.items.some(hasCoords)))

function clear() {
  drawn.forEach((shape) => shape.setMap(null))
  drawn = []
}

function pinElement(item, day, emphasized) {
  const pin = document.createElement('div')
  pin.className = emphasized ? 'trip-map-pin' : 'trip-map-pin faded'
  pin.style.background = dayColor(day.dayNo)
  pin.textContent = String(item.sortOrder)
  pin.title = `${day.dayNo}일차 ${item.sortOrder}. ${item.placeName}`
  return pin
}

function draw() {
  if (!map) return
  clear()
  const bounds = new kakao.maps.LatLngBounds()
  let boundsCount = 0

  visibleDays.value.forEach((day) => {
    const emphasized = props.mode === 'day' || day.dayId === props.selectedDayId || props.selectedDayId == null
    const points = day.items
      .filter(hasCoords)
      .map((item) => ({ item, position: new kakao.maps.LatLng(Number(item.latitude), Number(item.longitude)) }))
    if (points.length === 0) return

    if (points.length > 1) {
      const line = new kakao.maps.Polyline({
        path: points.map((point) => point.position),
        strokeWeight: emphasized ? 5 : 3,
        strokeColor: dayColor(day.dayNo),
        strokeOpacity: emphasized ? 0.9 : 0.35,
        strokeStyle: 'solid',
      })
      line.setMap(map)
      drawn.push(line)
    }

    points.forEach(({ item, position }) => {
      const overlay = new kakao.maps.CustomOverlay({
        position,
        content: pinElement(item, day, emphasized),
        xAnchor: 0.5,
        yAnchor: 0.5,
        zIndex: emphasized ? 3 : 1,
      })
      overlay.setMap(map)
      drawn.push(overlay)
      // 그린 장소가 모두 보이게 화면을 잡는다. (전체 보기도 다른 일차가 화면 밖으로 나가지 않게)
      bounds.extend(position)
      boundsCount += 1
    })
  })

  if (boundsCount === 0) {
    map.setCenter(new kakao.maps.LatLng(DEFAULT_CENTER.latitude, DEFAULT_CENTER.longitude))
    map.setLevel(DEFAULT_CENTER.level)
  } else if (boundsCount === 1) {
    map.setCenter(bounds.getSouthWest())
    map.setLevel(5)
  } else {
    map.setBounds(bounds, 60, 60, 60, 60)
  }
}

onMounted(async () => {
  try {
    kakao = await loadKakaoMaps()
  } catch {
    failed.value = true
    return
  }
  if (!container.value) return // 불러오는 사이에 화면을 떠났다.
  map = new kakao.maps.Map(container.value, {
    center: new kakao.maps.LatLng(DEFAULT_CENTER.latitude, DEFAULT_CENTER.longitude),
    level: DEFAULT_CENTER.level,
  })
  map.addControl(new kakao.maps.ZoomControl(), kakao.maps.ControlPosition.RIGHT)
  draw()

  // 숨겨져 있다가 보이거나 창 크기가 바뀌면 지도 크기를 다시 잡는다. (크기 0 에서 만든 지도는 비어 보인다)
  resizeObserver = new ResizeObserver(() => {
    map.relayout()
    draw()
  })
  resizeObserver.observe(container.value)
})

onBeforeUnmount(() => {
  resizeObserver?.disconnect()
  clear()
  map = null
})

watch(() => [props.days, props.selectedDayId, props.mode], draw, { deep: true })
</script>

<template>
  <div class="trip-map">
    <div ref="container" class="canvas" />
    <span class="label">{{ label }}</span>
    <span v-if="!failed" class="note">직선 연결 · 실제 경로가 아니에요</span>
    <p v-if="failed" class="overlay-msg">지도를 불러오지 못했어요</p>
    <p v-else-if="isEmpty" class="overlay-msg soft">
      {{ mode === 'day' ? '이 날은 지도에 표시할 장소가 없어요' : '지도에 표시할 장소가 없어요' }}
    </p>
  </div>
</template>

<style scoped>
.trip-map {
  position: relative;
  width: 100%;
  height: 100%;
  min-height: 320px;
  background: repeating-linear-gradient(135deg, #f4f3f0 0 12px, #eceae6 12px 24px);
}
.canvas {
  position: absolute;
  inset: 0;
}
.label,
.note {
  position: absolute;
  left: 14px;
  z-index: 2;
  padding: 6px 10px;
  border-radius: 8px;
  background: var(--surface);
  font-size: 12px;
  color: #77766f;
  box-shadow: rgba(0, 0, 0, 0.08) 0 2px 8px;
}
.label {
  top: 14px;
  font-family: ui-monospace, Menlo, monospace;
}
.note {
  bottom: 14px;
}
.overlay-msg {
  position: absolute;
  top: 50%;
  left: 50%;
  z-index: 2;
  margin: 0;
  padding: 10px 16px;
  border-radius: var(--radius-pill);
  background: var(--ink);
  color: #fff;
  font-size: 13px;
  font-weight: 600;
  transform: translate(-50%, -50%);
  white-space: nowrap;
}
.overlay-msg.soft {
  background: var(--surface);
  color: var(--text-sub);
  box-shadow: rgba(0, 0, 0, 0.1) 0 4px 12px;
}
</style>

<!-- 마커는 카카오맵이 만든 DOM 안에 들어가서 scoped 스타일이 닿지 않는다. 이름이 겹치지 않게 trip-map- 으로 시작한다. -->
<style>
.trip-map-pin {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 30px;
  height: 30px;
  border: 3px solid #fff;
  border-radius: 50%;
  color: #fff;
  font-size: 13px;
  font-weight: 800;
  box-shadow: rgba(0, 0, 0, 0.25) 0 2px 6px;
  cursor: default;
}
.trip-map-pin.faded {
  width: 24px;
  height: 24px;
  border-width: 2px;
  font-size: 11px;
  opacity: 0.55;
}
</style>
