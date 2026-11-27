<template>
  <div class="shell">
    <header class="topbar">
      <div class="brand">
        <div class="logo">
          <svg viewBox="0 0 24 24" fill="none">
            <path d="M12 2.5 20 6v5.4c0 5-3.4 8.6-8 10.1-4.6-1.5-8-5.1-8-10.1V6l8-3.5Z" stroke="#fff" stroke-width="1.5" stroke-linejoin="round" />
            <path d="M12.6 7.4 9.2 12.6h2.6l-.7 4 3.7-5.5h-2.6l.4-3.7Z" fill="#7cc9f2" />
          </svg>
        </div>
        <div>
          <div class="t">安宿</div>
          <div class="s">ANSU · SAFETY CONSOLE</div>
        </div>
      </div>

      <nav class="nav">
        <RouterLink to="/admin/dashboard" :class="{ on: active === 'dashboard' }">
          <svg viewBox="0 0 24 24" fill="none"><rect x="3" y="3" width="7.5" height="7.5" rx="1.6" stroke="currentColor" stroke-width="1.7" /><rect x="13.5" y="3" width="7.5" height="7.5" rx="1.6" stroke="currentColor" stroke-width="1.7" /><rect x="3" y="13.5" width="7.5" height="7.5" rx="1.6" stroke="currentColor" stroke-width="1.7" /><rect x="13.5" y="13.5" width="7.5" height="7.5" rx="1.6" stroke="currentColor" stroke-width="1.7" /></svg>
          安全大屏
        </RouterLink>
        <RouterLink to="/admin/appeals" :class="{ on: active === 'appeals' }">
          <svg viewBox="0 0 24 24" fill="none"><path d="M5 4h14v16H5z" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" /><path d="M8.5 8.5h7M8.5 12h7M8.5 15.5h4.5" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" /></svg>
          申诉工作台
          <span v-if="appealCount" class="nav-badge">{{ appealCount }}</span>
        </RouterLink>
        <RouterLink to="/admin/repairs" :class="{ on: active === 'repairs' }">
          <svg viewBox="0 0 24 24" fill="none"><path d="M14.5 6.5a3.5 3.5 0 0 0 4.7 4.7L21 13l-8 8-1.8-1.8a3.5 3.5 0 0 0-4.7-4.7L4.7 12.7 3 11l8-8 1.8 1.8Z" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" /><path d="m6 18 2.5-2.5" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" /></svg>
          报修工单
        </RouterLink>
        <RouterLink to="/admin/regulations" :class="{ on: active === 'regulations' }">
          <svg viewBox="0 0 24 24" fill="none"><path d="M6 3.8h8.4L19 8.4v11.8H6V3.8Z" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" /><path d="M14 3.8v5h5M9 13h6M9 16.4h4" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" /></svg>
          规定库
        </RouterLink>
        <RouterLink to="/admin/quizzes" :class="{ on: active === 'quizzes' }">
          <svg viewBox="0 0 24 24" fill="none"><path d="M5 4h14v16H5z" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" /><path d="M8.5 9h7M8.5 12.5h5" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" /><path d="m8.5 17 1.6 1.6L13 15.7" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" /></svg>
          出题工作台
        </RouterLink>
        <RouterLink to="/admin/briefings" :class="{ on: active === 'briefings' }">
          <svg viewBox="0 0 24 24" fill="none"><path d="M6 3.8h8.4L19 8.4v11.8H6V3.8Z" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" /><path d="M14 3.8v5h5" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" /><path d="M9 13h6M9 17h4" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" /></svg>
          简报中心
        </RouterLink>
        <RouterLink to="/admin/analytics" :class="{ on: active === 'analytics' }">
          <svg viewBox="0 0 24 24" fill="none"><path d="M4 20h16" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" /><path d="M7 20v-6M12 20V7M17 20v-9" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" /></svg>
          数据分析
        </RouterLink>
        <RouterLink to="/admin/notifications" :class="{ on: active === 'notifications' }">
          <svg viewBox="0 0 24 24" fill="none"><path d="M6 17h12l-1.4-2.2V10a4.6 4.6 0 0 0-9.2 0v4.8L6 17Z" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" /><path d="M10.2 20a2 2 0 0 0 3.6 0" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" /></svg>
          通知中心
          <span v-if="unreadCount" class="nav-badge info">{{ unreadCount }}</span>
        </RouterLink>
      </nav>

      <span class="spacer" />
      <span class="live"><span class="pulse" />实时数据 · 5s</span>
      <button class="icon-btn" aria-label="通知" @click="router.push('/admin/notifications')">
        <svg viewBox="0 0 24 24" fill="none"><path d="M6 17h12l-1.4-2.2V10a4.6 4.6 0 0 0-9.2 0v4.8L6 17Z" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" /><path d="M10.2 20a2 2 0 0 0 3.6 0" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" /></svg>
        <span v-if="unreadCount" class="badge">{{ unreadCount }}</span>
      </button>
      <div class="who">
        <div class="avatar">{{ avatar }}</div>
        <div>
          <div class="n">{{ auth.user?.display_name || '演示用户' }}</div>
          <div class="r">{{ roleText }} · 1 号楼</div>
        </div>
      </div>
    </header>

    <main class="content">
      <slot />
    </main>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import { useAuthStore } from '../stores/auth'

withDefaults(defineProps<{
  active?: 'dashboard' | 'appeals' | 'repairs' | 'regulations' | 'quizzes' | 'briefings' | 'analytics' | 'notifications'
  appealCount?: number
  unreadCount?: number
}>(), {
  active: 'dashboard',
  appealCount: 0,
  unreadCount: 0,
})

const router = useRouter()
const auth = useAuthStore()

const avatar = computed(() => (auth.user?.display_name || '安').trim().slice(0, 1))
const roleText = computed(() => {
  const map: Record<string, string> = { manager: '宿管', admin: '管理员', counselor: '辅导员', repair: '维修工', guest: '访客' }
  return map[auth.user?.role || 'manager'] || '宿管'
})
</script>

<style scoped>
.shell {
  min-height: 100dvh;
  height: 100dvh;
  overflow: hidden;
  display: flex;
  flex-direction: column;
  background: var(--bg);
}
.topbar {
  height: 66px;
  flex: none;
  background: #fff;
  border-bottom: 1px solid var(--line);
  display: flex;
  align-items: center;
  padding: 0 32px;
  gap: 20px;
  position: sticky;
  top: 0;
  z-index: 10;
}
.brand {
  display: flex;
  align-items: center;
  gap: 11px;
}
.logo {
  width: 34px;
  height: 34px;
  border-radius: 10px;
  display: grid;
  place-items: center;
  background: linear-gradient(145deg, var(--navy-3), var(--navy));
  box-shadow: 0 6px 16px rgba(11, 37, 69, 0.28);
  flex: none;
}
.logo svg {
  width: 19px;
  height: 19px;
}
.brand .t {
  font-size: 15px;
  font-weight: 600;
  letter-spacing: 0.2px;
}
.brand .s {
  font-size: 10.5px;
  color: var(--faint);
  letter-spacing: 0.8px;
  margin-top: -1px;
}
.nav {
  display: flex;
  align-items: center;
  gap: 4px;
  margin-left: 14px;
}
.nav a,
.nav-btn {
  height: 34px;
  padding: 0 14px;
  border-radius: 9px;
  text-decoration: none;
  display: flex;
  align-items: center;
  gap: 7px;
  font-size: 13px;
  color: var(--muted);
  border: 0;
  background: transparent;
  cursor: pointer;
  white-space: nowrap;
}
.nav a svg,
.nav-btn::before {
  width: 16px;
  height: 16px;
  opacity: 0.75;
}
.nav a.on {
  background: var(--accent-soft);
  color: var(--accent);
  font-weight: 600;
}
.nav a.on svg {
  opacity: 1;
}
.nav a:hover,
.nav-btn:hover {
  color: var(--ink);
}
.nav-badge {
  min-width: 18px;
  height: 18px;
  padding: 0 6px;
  border-radius: 99px;
  background: var(--warning-soft);
  color: var(--warning);
  font-size: 10px;
  font-weight: 600;
  display: grid;
  place-items: center;
}
.nav-badge.info {
  background: var(--accent-soft);
  color: var(--accent);
}
.spacer {
  flex: 1;
}
.live {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  height: 30px;
  padding: 0 11px;
  border-radius: 99px;
  background: var(--success-soft);
  color: var(--success);
  font-size: 12px;
  font-weight: 500;
  white-space: nowrap;
}
.live .pulse {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: var(--success);
  animation: pulse 2s infinite;
}
@keyframes pulse {
  0%, 100% { box-shadow: 0 0 0 0 rgba(21, 128, 61, 0.35); }
  50% { box-shadow: 0 0 0 5px rgba(21, 128, 61, 0); }
}
.icon-btn {
  position: relative;
  width: 34px;
  height: 34px;
  border-radius: 10px;
  background: #fff;
  border: 1px solid var(--line);
  display: grid;
  place-items: center;
  color: var(--ink-2);
  cursor: pointer;
}
.icon-btn svg {
  width: 17px;
  height: 17px;
}
.badge {
  position: absolute;
  top: -5px;
  right: -5px;
  min-width: 17px;
  height: 17px;
  padding: 0 4px;
  border-radius: 9px;
  background: var(--danger);
  color: #fff;
  font-size: 10px;
  font-weight: 600;
  display: grid;
  place-items: center;
  border: 2px solid #fff;
}
.who {
  display: flex;
  align-items: center;
  gap: 9px;
  padding-left: 8px;
}
.avatar {
  width: 34px;
  height: 34px;
  border-radius: 50%;
  background: var(--info-soft);
  color: var(--ink-2);
  display: grid;
  place-items: center;
  font-size: 12px;
  font-weight: 600;
}
.who .n {
  font-size: 12.5px;
  font-weight: 500;
}
.who .r {
  font-size: 11px;
  color: var(--faint);
}
.content {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  gap: 16px;
  padding: 20px 32px 24px;
  height: calc(100dvh - 66px);
  overflow: hidden;
}
@media (max-width: 1100px) {
  .shell {
    height: auto;
    min-height: 100dvh;
    overflow: visible;
  }
  .content {
    height: auto;
    min-height: calc(100dvh - 66px);
    overflow: visible;
    padding: 16px 20px 24px;
  }
}

@media (max-width: 1180px) {
  .topbar {
    padding: 0 20px;
    gap: 12px;
  }
  .nav a,
  .nav-btn {
    padding: 0 10px;
    font-size: 12px;
  }
  .live,
  .who .r {
    display: none;
  }
}
@media (max-width: 820px) {
  .nav {
    display: none;
  }
  .topbar {
    height: 58px;
  }
}
</style>
