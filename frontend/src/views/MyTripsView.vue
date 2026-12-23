<script setup>
import { computed, onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'

import * as tripApi from '@/api/trip'
import InviteJoinDialog from '@/components/trip/InviteJoinDialog.vue'
import { useAuthStore } from '@/stores/auth'
import { formatPeriod } from '@/utils/format'
import { MAX_MEMBERS, ROLE_LABELS } from '@/utils/tripPolicy'

/**
 * S02-a 내 여행 목록 · S02-b 빈 상태 (화면 명세서 v4). 로그인 후 첫 화면이다.
 * 만든 여행과 참여한 여행을 최신순 카드로 보여준다. 카드 사진은 일정에 있는 관광지 사진이고, 없으면 빗금으로 둔다.
 * 초대 코드 입장(S02-d·e)은 오른쪽 위 버튼과 빈 상태의 "초대 코드 입력"으로 창을 연다(InviteJoinDialog).
 */
const auth = useAuthStore()

const trips = ref([])
const loading = ref(true)
const errorMsg = ref('')
const joinOpen = ref(false)

const heading = computed(() => (auth.member ? `${auth.member.name}님의 여행` : '내 여행'))

/** 관광공사 사진 주소가 깨졌으면 사진을 숨겨 빗금이 보이게 한다. */
function hideBrokenImage(event) {
  event.target.style.display = 'none'
}

onMounted(async () => {
  try {
    trips.value = await tripApi.getMyTrips()
  } catch (failure) {
    errorMsg.value = failure.msg
  } finally {
    loading.value = false
  }
})
</script>

<template>
  <main class="my-trips">
    <p v-if="errorMsg" class="error-msg" role="alert">{{ errorMsg }}</p>

    <section v-else-if="!loading && trips.length === 0" class="empty">
      <div class="empty-faces" aria-hidden="true"><i /><i /><i /></div>
      <div class="empty-text">
        <p class="empty-title">아직 함께하는 여행이 없어요</p>
        <p class="page-sub">여행방을 만들거나, 받은 초대 코드로 들어가보세요</p>
      </div>
      <div class="actions">
        <RouterLink to="/trips/new" class="btn btn-primary btn-lg">여행방 만들기</RouterLink>
        <button type="button" class="btn btn-secondary btn-lg" @click="joinOpen = true">초대 코드 입력</button>
      </div>
    </section>

    <template v-else-if="!loading">
      <div class="top">
        <div>
          <h1 class="page-title">{{ heading }}</h1>
          <p class="page-sub">{{ trips.length }}개의 여행에 함께하고 있어요</p>
        </div>
        <div class="actions">
          <button type="button" class="btn btn-secondary" @click="joinOpen = true">초대 코드 8자리 입장</button>
          <RouterLink to="/trips/new" class="btn btn-primary">+ 여행방 만들기</RouterLink>
        </div>
      </div>

      <ul class="cards">
        <li v-for="trip in trips" :key="trip.tripId">
          <RouterLink :to="`/trips/${trip.tripId}`" class="card">
            <div class="cover image-placeholder">
              <img
                v-if="trip.coverImage"
                :src="trip.coverImage"
                alt=""
                class="cover-image"
                referrerpolicy="no-referrer"
                @error="hideBrokenImage"
              />
              <span class="badge" :class="{ owner: trip.myRole === 'OWNER' }">{{ ROLE_LABELS[trip.myRole] }}</span>
            </div>
            <div class="body">
              <strong class="title">{{ trip.title }}</strong>
              <span class="meta">{{ trip.sidoName }} · {{ formatPeriod(trip.startDate, trip.endDate) }}</span>
              <span class="count">{{ trip.memberCount }} / {{ MAX_MEMBERS }}명</span>
            </div>
          </RouterLink>
        </li>
      </ul>
    </template>

    <InviteJoinDialog v-if="joinOpen" @close="joinOpen = false" />
  </main>
</template>

<style scoped>
.my-trips {
  max-width: 1280px;
  margin: 0 auto;
  padding: 48px 64px;
}
.top {
  display: flex;
  justify-content: space-between;
  align-items: flex-end;
  gap: 16px;
  margin-bottom: 32px;
}
.actions {
  display: flex;
  align-items: center;
  gap: 10px;
}
.cards {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 20px;
  margin: 0;
  padding: 0;
  list-style: none;
}
.card {
  display: flex;
  flex-direction: column;
  overflow: hidden;
  border-radius: var(--radius-card);
  background: var(--surface-soft);
  text-decoration: none;
  transition: transform 0.15s;
}
.card:hover {
  transform: translateY(-2px);
}
.cover {
  position: relative;
  height: 160px;
}
.cover-image {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
}
.badge {
  position: absolute;
  top: 14px;
  left: 14px;
  padding: 5px 10px;
  border-radius: var(--radius-pill);
  background: var(--surface);
  font-size: 12px;
  font-weight: 700;
}
.badge.owner {
  background: var(--ink);
  color: #fff;
}
.body {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 20px;
}
.title {
  font-size: 19px;
  font-weight: 800;
  letter-spacing: -0.03em;
}
.meta {
  font-size: 14px;
  color: var(--text-sub);
}
.count {
  align-self: flex-end;
  margin-top: 8px;
  font-size: 13px;
  font-weight: 700;
}
.empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 24px;
  min-height: calc(100vh - 72px - 96px);
  text-align: center;
}
.empty-faces {
  display: flex;
}
.empty-faces i {
  width: 56px;
  height: 56px;
  border: 2px dashed var(--line-dashed);
  border-radius: 50%;
}
.empty-faces i + i {
  margin-left: -14px;
}
.empty-title {
  margin: 0;
  font-size: 28px;
  font-weight: 800;
  letter-spacing: -0.04em;
}
@media (max-width: 960px) {
  .my-trips {
    padding: 32px 24px;
  }
  .cards {
    grid-template-columns: repeat(auto-fill, minmax(260px, 1fr));
  }
}
</style>
