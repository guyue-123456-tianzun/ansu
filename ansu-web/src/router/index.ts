import { createRouter, createWebHistory } from 'vue-router'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', redirect: '/login' },
    { path: '/login', component: () => import('../views/LoginView.vue') },
    { path: '/admin/dashboard', component: () => import('../views/admin/DashboardView.vue') },
    { path: '/admin/repairs', component: () => import('../views/admin/RepairView.vue') },
    { path: '/admin/briefings', component: () => import('../views/admin/BriefingView.vue') },
    { path: '/admin/analytics', component: () => import('../views/admin/AnalyticsView.vue') },
    { path: '/admin/provenance', component: () => import('../views/admin/ProvenanceView.vue') },
    { path: '/repair/workbench', component: () => import('../views/repair/WorkerView.vue') },
    { path: '/counselor/overview', component: () => import('../views/counselor/CounselorView.vue') },
    { path: '/admin/regulations', component: () => import('../views/admin/RegulationView.vue') },
    { path: '/admin/quizzes', component: () => import('../views/admin/QuizView.vue') },
    { path: '/admin/appeals', component: () => import('../views/admin/AppealsView.vue') },
    { path: '/admin/alerts/:id', component: () => import('../views/admin/AlertDetailView.vue') },
    { path: '/m/home', component: () => import('../views/student/HomeView.vue') },
    { path: '/m/notifications', component: () => import('../views/NotificationView.vue') },
    { path: '/m/repairs', component: () => import('../views/student/MyRepairsView.vue') },
    { path: '/m/qa', component: () => import('../views/student/QaView.vue') },
    { path: '/admin/notifications', component: () => import('../views/admin/NotificationsView.vue') },
    { path: '/m/alerts/:id', component: () => import('../views/student/AlertDetailView.vue') },
    { path: '/m/learning/:id', component: () => import('../views/student/LearningView.vue') },
  ],
})

router.beforeEach((to) => {
  if (to.path === '/login') return true
  const token = localStorage.getItem('ansu_token')
  if (!token) return '/login'
  return true
})

export default router
