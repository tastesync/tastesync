import { createRouter, createWebHistory } from 'vue-router'

import { useAuthStore } from '@/stores/auth'

/**
 * 화면은 views/*View.vue 로 만들고 여기에 등록한다. 로그인이 필요한 화면은 meta: { requiresAuth: true }.
 *
 * | 화면       | 경로                                   | View (담당)               |
 * | S01 인증   | /login, /signup                        | LoginView, SignupView (A) |
 * | S02 내 여행 | /trips                                 | MyTripsView (A)           |
 * | S03 여행 작업 | /trips/:tripId                       | TripWorkspaceView (A)     |
 * | S04 참여자 | /trips/:tripId/members                 | TripMembersView (A)       |
 * | S05 AI 대안 | /trips/:tripId/days/:dayId/ai-plans   | AiPlanView (B)            |
 * | S07 게시판 | /posts, /posts/:postId                 | PostListView, PostDetailView (A) |
 * | S08 글쓰기 | /posts/new, /posts/:postId/edit        | PostEditView (A)          |
 */
const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [],
})

router.beforeEach((to) => {
  if (!to.meta.requiresAuth) return true
  if (useAuthStore().isLoggedIn) return true
  return { path: '/login', query: { redirect: to.fullPath } }
})

export default router
