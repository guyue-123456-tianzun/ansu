import axios from 'axios'

const http = axios.create({
  baseURL: '/api',
  timeout: 15000,
})

http.interceptors.request.use((config) => {
  const token = localStorage.getItem('ansu_token')
  if (token) {
    config.headers.set('Authorization', `Bearer ${token}`)
  }
  return config
})

http.interceptors.response.use(
  (response) => {
    // 管理端写操作成功后刷新侧栏角标（告警/申诉/报修/通知）
    const method = (response.config.method || '').toLowerCase()
    if (['post', 'put', 'patch', 'delete'].includes(method)
        && localStorage.getItem('ansu_token')
        && window.location.pathname.startsWith('/admin')) {
      import('../stores/badge').then(({ useBadgeStore }) => {
        try { void useBadgeStore().refresh() } catch { /* store 未初始化时忽略 */ }
      }).catch(() => { /* 忽略 */ })
    }
    return response.data
  },
  (error) => {
    if (error?.response?.status === 401) {
      localStorage.removeItem('ansu_token')
      localStorage.removeItem('ansu_user')
      if (window.location.pathname !== '/login') {
        window.location.href = '/login'
      }
    }
    return Promise.reject(error)
  },
)

export default http
