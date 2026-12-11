<script setup>
import { computed, onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'

import * as tripApi from '@/api/trip'
import { useAuthStore } from '@/stores/auth'
import { formatPeriod, today } from '@/utils/format'
import { MAX_MEMBERS, ROLE_LABELS } from '@/utils/tripPolicy'

/**
 * S02 내 여행 목록. 로그인 후 첫 화면이다. 만든 여행과 참여한 여행을 최신순 카드로 보여준다.
 * 초대 코드 입장은 F06 에서 붙인다.
 */
const auth = useAuthStore()

const trips = ref([])
const loading = ref(true)
const errorMsg = ref('')

const todayDate = today()
const isPast = (trip) => trip.endDate < todayDate

const heading = computed(() => (auth.member ? `${auth.member.name}님의 여행` : '내 여행'))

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
    <div class="top">
      <div>
        <h1>{{ heading }}</h1>
        <p v-if="trips.length" class="sub">{{ trips.length }}개의 여행에 함께하고 있어요</p>
      </div>
      <!-- TODO(F06): 초대 코드 8자리 입력과 입장 버튼 -->
      <RouterLink to="/trips/new" class="primary">+ 여행방 만들기</RouterLink>
    </div>

    <p v-if="loading" class="sub">불러오는 중…</p>
    <p v-else-if="errorMsg" class="error" role="alert">{{ errorMsg }}</p>

    <section v-else-if="trips.length === 0" class="empty">
      <p class="empty-title">아직 함께하는 여행이 없어요</p>
      <p class="sub">여행방을 만들거나, 받은 초대 코드로 들어가보세요</p>
      <RouterLink to="/trips/new" class="primary">여행방 만들기</RouterLink>
    </section>

    <ul v-else class="cards">
      <li v-for="trip in trips" :key="trip.tripId">
        <RouterLink :to="`/trips/${trip.tripId}`" class="card" :class="{ past: isPast(trip) }">
          <span class="badge" :class="trip.myRole.toLowerCase()">
            {{ ROLE_LABELS[trip.myRole] }}<template v-if="isPast(trip)"> · 지난 여행</template>
          </span>
          <strong class="title">{{ trip.title }}</strong>
          <span class="meta">{{ trip.sidoName }} · {{ formatPeriod(trip.startDate, trip.endDate) }}</span>
          <span class="count">{{ trip.memberCount }} / {{ MAX_MEMBERS }}명</span>
        </RouterLink>
      </li>
    </ul>
  </main>
</template>

<style scoped>
.my-trips {
  max-width: 960px;
  margin: 40px auto;
  padding: 0 16px;
}
.top {
  display: flex;
  justify-content: space-between;
  align-items: flex-end;
  gap: 16px;
  margin-bottom: 24px;
}
h1 {
  margin: 0 0 4px;
}
.sub {
  color: #666;
  margin: 0;
}
.error {
  color: #c62828;
}
.primary {
  padding: 8px 16px;
  border-radius: 8px;
  background: #ff7a45;
  color: #fff;
  text-decoration: none;
  white-space: nowrap;
}
.empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  padding: 64px 0;
}
.empty-title {
  font-weight: 700;
  margin: 0;
}
.cards {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(260px, 1fr));
  gap: 16px;
  list-style: none;
  padding: 0;
}
.card {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 16px;
  border: 1px solid #e0e0e0;
  border-radius: 12px;
  color: inherit;
  text-decoration: none;
}
.card:hover {
  border-color: #ff7a45;
}
.card.past {
  opacity: 0.6;
}
.badge {
  align-self: flex-start;
  font-size: 0.8em;
  padding: 2px 8px;
  border-radius: 999px;
  background: #eee;
}
.badge.owner {
  background: #fff1ea;
  color: #d4380d;
}
.title {
  font-size: 1.1em;
}
.meta,
.count {
  color: #666;
  font-size: 0.9em;
}
</style>
