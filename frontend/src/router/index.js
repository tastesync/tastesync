import { createRouter, createWebHistory } from 'vue-router'

import { useAuthStore } from '@/stores/auth'

/**
 * 화면은 views/*View.vue 로 만들고 여기에 등록한다.
 * - 로그인이 필요한 화면: meta: { requiresAuth: true } → 로그인 안 했으면 /login?redirect=원래경로
 * - 로그인 안 한 사람만 보는 화면: meta: { guestOnly: true } → 로그인했으면 / 로 보낸다
 * - 자기 상단 바가 있는 화면: meta: { ownHeader: true } → 공통 헤더(AppHeader)를 숨긴다
 *
 * | 화면       | 경로                                   | View (담당)               |
 * | S01 인증   | /login, /signup                        | LoginView, SignupView (A) |
 * | S02 내 여행 | /trips, /trips/new                     | MyTripsView, TripCreateView (A) |
 * | S03 여행 작업 | /trips/:tripId                       | TripWorkspaceView (A)     |
 * | S04 참여자 | /trips/:tripId/members                 | TripMembersView (A)       |
 * | S05 AI 대안 | /trips/:tripId/days/:dayId/ai-plans   | AiPlanView (B)            |
 * | S06 내 정보 | /me                                    | MyPageView (A)            |
 * | S07 게시판 | /posts, /posts/:postId                 | PostListView, PostDetailView (A) |
 * | S08 글쓰기 | /posts/new, /posts/:postId/edit        | PostEditView (A)          |
 * | S09 관광지 동기화 | /admin/attraction-syncs            | AdminSyncView (B)         |
 * - 관리자만 보는 화면: meta: { adminOnly: true } → 회원 정보의 role 이 ADMIN 이 아니면 / 로 보낸다 (B, F14)
 */
const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    // 로그인 후 첫 화면은 내 여행(S02)이다.
    { path: '/', redirect: '/trips' },
    {
      path: '/trips',
      name: 'my-trips',
      component: () => import('@/views/MyTripsView.vue'),
      meta: { requiresAuth: true },
    },
    {
      path: '/trips/new',
      name: 'trip-create',
      component: () => import('@/views/TripCreateView.vue'),
      meta: { requiresAuth: true, ownHeader: true },
    },
    {
      path: '/trips/:tripId(\\d+)',
      name: 'trip-workspace',
      component: () => import('@/views/TripWorkspaceView.vue'),
      meta: { requiresAuth: true, ownHeader: true },
    },
    {
      path: '/trips/:tripId(\\d+)/members',
      name: 'trip-members',
      component: () => import('@/views/TripMembersView.vue'),
      meta: { requiresAuth: true, ownHeader: true },
    },
    {
      path: '/trips/:tripId(\\d+)/days/:dayId(\\d+)/ai-plans',
      name: 'ai-plan',
      component: () => import('@/views/AiPlanView.vue'),
      meta: { requiresAuth: true, ownHeader: true },
    },
    // 게시판은 로그인 없이 본다. 글쓰기와 수정만 로그인이 필요하다.
    {
      path: '/posts',
      name: 'post-list',
      component: () => import('@/views/PostListView.vue'),
    },
    {
      path: '/posts/new',
      name: 'post-create',
      component: () => import('@/views/PostEditView.vue'),
      meta: { requiresAuth: true, ownHeader: true },
    },
    {
      path: '/posts/:postId(\\d+)',
      name: 'post-detail',
      component: () => import('@/views/PostDetailView.vue'),
      meta: { ownHeader: true },
    },
    {
      path: '/posts/:postId(\\d+)/edit',
      name: 'post-edit',
      component: () => import('@/views/PostEditView.vue'),
      meta: { requiresAuth: true, ownHeader: true },
    },
    {
      path: '/admin/attraction-syncs',
      name: 'admin-sync',
      component: () => import('@/views/AdminSyncView.vue'),
      meta: { requiresAuth: true, adminOnly: true, ownHeader: true },
    },
    {
      path: '/login',
      name: 'login',
      component: () => import('@/views/LoginView.vue'),
      meta: { guestOnly: true, ownHeader: true },
    },
    {
      path: '/signup',
      name: 'signup',
      component: () => import('@/views/SignupView.vue'),
      meta: { guestOnly: true, ownHeader: true },
    },
    {
      path: '/me',
      name: 'my-page',
      component: () => import('@/views/MyPageView.vue'),
      meta: { requiresAuth: true },
    },
    // 맨 끝에 둔다. 위의 어느 경로와도 맞지 않으면 404 화면을 보여준다.
    {
      path: '/:pathMatch(.*)*',
      name: 'not-found',
      component: () => import('@/views/NotFoundView.vue'),
    },
  ],
})

router.beforeEach(async (to) => {
  const auth = useAuthStore()
  const { isLoggedIn } = auth
  if (to.meta.guestOnly && isLoggedIn) return { path: '/' }
  if (to.meta.requiresAuth && !isLoggedIn) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }
  if (to.meta.adminOnly) {
    // 새로고침 뒤에는 회원 정보가 없으므로 먼저 읽는다. 서버도 /api/admin/** 를 ADMIN 만 통과시킨다.
    const member = auth.member ?? (await auth.loadMe().catch(() => null))
    if (member?.role !== 'ADMIN') return { path: '/' }
  }
  return true
})

export default router
