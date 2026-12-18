import { createRouter, createWebHistory } from 'vue-router'

const ADMIN_ROLES = ['manager', 'admin']

function readUser(): { role?: string } | null {
  try {
    return JSON.parse(localStorage.getItem('ansu_user') || 'null')
  } catch {
    return null
  }
}

function homeFor(role?: string) {
  if (role === 'student') return '/m/home'
  if (role === 'repair') return '/repair/workbench'
  if (role === 'counselor') return '/counselor/overview'
  return '/admin/dashboard'
}

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', redirect: '/login' },
    { path: '/login', component: () => import('../views/LoginView.vue'), meta: { title: '登录' } },
    { path: '/admin/dashboard', component: () => import('../views/admin/DashboardView.vue'), meta: { title: '安全大屏', roles: ADMIN_ROLES } },
    { path: '/admin/repairs', component: () => import('../views/admin/RepairView.vue'), meta: { title: '报修工单', roles: ADMIN_ROLES } },
    { path: '/admin/briefings', component: () => import('../views/admin/BriefingView.vue'), meta: { title: '简报中心', roles: ADMIN_ROLES } },
    { path: '/admin/analytics', component: () => import('../views/admin/AnalyticsView.vue'), meta: { title: '数据分析', roles: ADMIN_ROLES } },
    { path: '/admin/provenance', redirect: '/admin/analytics' },
    { path: '/repair/workbench', component: () => import('../views/repair/WorkerView.vue'), meta: { title: '维修工作台', roles: ['repair', 'admin'] } },
    { path: '/counselor/overview', component: () => import('../views/counselor/CounselorView.vue'), meta: { title: '辅导员概览', roles: ['counselor', 'admin', 'manager'] } },
    { path: '/admin/regulations', component: () => import('../views/admin/RegulationView.vue'), meta: { title: '规定库', roles: ADMIN_ROLES } },
    { path: '/admin/quizzes', component: () => import('../views/admin/QuizView.vue'), meta: { title: '出题工作台', roles: ADMIN_ROLES } },
    { path: '/admin/appeals', component: () => import('../views/admin/AppealsView.vue'), meta: { title: '申诉工作台', roles: ADMIN_ROLES } },
    { path: '/admin/alerts', component: () => import('../views/admin/AlertsView.vue'), meta: { title: '实时告警', roles: ADMIN_ROLES } },
    { path: '/admin/alerts/:id', component: () => import('../views/admin/AlertDetailView.vue'), meta: { title: '告警详情', roles: ADMIN_ROLES } },
    { path: '/m/home', component: () => import('../views/student/HomeView.vue'), meta: { title: '首页', roles: ['student'] } },
    { path: '/m/notifications', component: () => import('../views/NotificationView.vue'), meta: { title: '通知', roles: ['student'] } },
    { path: '/m/profile', component: () => import('../views/student/ProfileView.vue'), meta: { title: '我的', roles: ['student'] } },
    { path: '/m/repairs', component: () => import('../views/student/MyRepairsView.vue'), meta: { title: '我的报修', roles: ['student'] } },
    { path: '/m/qa', component: () => import('../views/student/QaView.vue'), meta: { title: '问规定', roles: ['student'] } },
    { path: '/admin/notifications', component: () => import('../views/admin/NotificationsView.vue'), meta: { title: '通知', roles: ADMIN_ROLES } },
    { path: '/m/alerts/:id', component: () => import('../views/student/AlertDetailView.vue'), meta: { title: '告警详情', roles: ['student'] } },
    { path: '/m/learning/:id', component: () => import('../views/student/LearningView.vue'), meta: { title: '安全学习', roles: ['student'] } },
    { path: '/:pathMatch(.*)*', component: () => import('../views/NotFoundView.vue'), meta: { title: '页面不存在' } },
  ],
})

router.beforeEach((to) => {
  const token = localStorage.getItem('ansu_token')
  const user = readUser()

  // 启动后始终先到登录页：已登录用户访问 /login 不再自动跳走
  if (to.path === '/login') return true
  if (!token) {
    return { path: '/login', query: to.fullPath === '/' ? undefined : { redirect: to.fullPath } }
  }

  const roles = to.meta.roles as string[] | undefined
  if (roles && user?.role && !roles.includes(user.role)) {
    return homeFor(user.role)
  }
  return true
})

router.afterEach((to) => {
  const title = to.meta.title as string | undefined
  document.title = title ? `${title} · 安宿` : '安宿 · 学生社区用电安全'
})

export default router
