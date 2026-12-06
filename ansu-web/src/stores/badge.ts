import { defineStore } from 'pinia'
import { ref } from 'vue'
import http from '../api/http'

type Badges = {
  alerts: number
  appeals: number
  repairs: number
  notifications: number
}

/** 侧栏待办角标：所有管理端页面共用一份数据，业务操作后调用 refresh() 立即同步。 */
export const useBadgeStore = defineStore('badge', () => {
  const badges = ref<Badges>({ alerts: 0, appeals: 0, repairs: 0, notifications: 0 })
  const loading = ref(false)
  let timer: number | undefined
  let users = 0

  async function refresh() {
    if (loading.value) return
    loading.value = true
    try {
      const res: any = await http.get('/manager/badges')
      badges.value = {
        alerts: Number(res.data?.alerts || 0),
        appeals: Number(res.data?.appeals || 0),
        repairs: Number(res.data?.repairs || 0),
        notifications: Number(res.data?.notifications || 0),
      }
    } catch {
      // 角标刷新失败不影响页面主体
    } finally {
      loading.value = false
    }
  }

  function start() {
    users += 1
    if (timer) return
    void refresh()
    timer = window.setInterval(() => void refresh(), 8000)
  }

  function stop() {
    users = Math.max(0, users - 1)
    if (users === 0 && timer) {
      window.clearInterval(timer)
      timer = undefined
    }
  }

  return { badges, refresh, start, stop }
})
