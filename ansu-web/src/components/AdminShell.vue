<template>
  <div class="console-shell">
    <aside class="side" :class="{ open: navOpen }">
      <div class="brand">
        <div class="logo">
          <svg viewBox="0 0 24 24" fill="none"><path d="M3.5 10.6 12 3.8l8.5 6.8" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" /><path d="M5.4 9.4V20h13.2V9.4" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" /><path d="M13.2 11 9.9 15h2.4l-.6 3.6 3.4-4.2h-2.4l.5-3.4Z" fill="currentColor" /></svg>
        </div>
        <div><b>安宿</b><span>管理端</span></div>
      </div>

      <div class="nav-group">
        <div class="nav-label">监控中心</div>
        <RouterLink class="nav-item" :class="{ on: active === 'dashboard' }" to="/admin/dashboard">
          <svg viewBox="0 0 24 24" fill="none"><rect x="3" y="3" width="7.5" height="7.5" rx="1.6" stroke="currentColor" stroke-width="1.6" /><rect x="13.5" y="3" width="7.5" height="7.5" rx="1.6" stroke="currentColor" stroke-width="1.6" /><rect x="3" y="13.5" width="7.5" height="7.5" rx="1.6" stroke="currentColor" stroke-width="1.6" /><rect x="13.5" y="13.5" width="7.5" height="7.5" rx="1.6" stroke="currentColor" stroke-width="1.6" /></svg>
          安全大屏
        </RouterLink>
        <RouterLink class="nav-item" :class="{ on: active === 'alerts' }" to="/admin/alerts">
          <svg viewBox="0 0 24 24" fill="none"><path d="M12 3 21 20H3L12 3Z" stroke="currentColor" stroke-width="1.6" stroke-linejoin="round" /><path d="M12 9v4.5M12 17h.01" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" /></svg>
          实时告警<span class="nav-badge" :class="{ zero: !badgeStore.badges.alerts }">{{ badgeStore.badges.alerts }}</span>
        </RouterLink>
      </div>

      <div class="nav-group">
        <div class="nav-label">处置中心</div>
        <RouterLink class="nav-item" :class="{ on: active === 'appeals' }" to="/admin/appeals">
          <svg viewBox="0 0 24 24" fill="none"><path d="M5 4h14v16H5z" stroke="currentColor" stroke-width="1.6" stroke-linejoin="round" /><path d="M8.5 8.5h7M8.5 12h7M8.5 15.5h4.5" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" /></svg>
          申诉工作台<span class="nav-badge" :class="{ zero: !badgeStore.badges.appeals }">{{ badgeStore.badges.appeals }}</span>
        </RouterLink>
        <RouterLink class="nav-item" :class="{ on: active === 'repairs' }" to="/admin/repairs">
          <svg viewBox="0 0 24 24" fill="none"><path d="M14.5 6.5a3.5 3.5 0 0 0 4.7 4.7L21 13l-8 8-1.8-1.8a3.5 3.5 0 0 0-4.7-4.7L4.7 12.7 3 11l8-8 1.8 1.8Z" stroke="currentColor" stroke-width="1.6" stroke-linejoin="round" /><path d="m6 18 2.5-2.5" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" /></svg>
          报修工单<span class="nav-badge" :class="{ zero: !badgeStore.badges.repairs }">{{ badgeStore.badges.repairs }}</span>
        </RouterLink>
        <RouterLink class="nav-item" :class="{ on: active === 'notifications' }" to="/admin/notifications">
          <svg viewBox="0 0 24 24" fill="none"><path d="M18 8a6 6 0 0 0-12 0c0 7-3 7-3 9h18c0-2-3-2-3-9Z" stroke="currentColor" stroke-width="1.6" stroke-linejoin="round" /><path d="M10 21h4" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" /></svg>
          通知中心<span class="nav-badge info" :class="{ zero: !badgeStore.badges.notifications }">{{ badgeStore.badges.notifications }}</span>
        </RouterLink>
      </div>

      <div class="nav-group">
        <div class="nav-label">内容与规则</div>
        <RouterLink class="nav-item" :class="{ on: active === 'regulations' }" to="/admin/regulations">
          <svg viewBox="0 0 24 24" fill="none"><path d="M6 3.8h8.4L19 8.4v11.8H6V3.8Z" stroke="currentColor" stroke-width="1.6" stroke-linejoin="round" /><path d="M14 3.8v5h5M9 13h6M9 16.4h4" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" /></svg>
          规定库
        </RouterLink>
        <RouterLink class="nav-item" :class="{ on: active === 'quizzes' }" to="/admin/quizzes">
          <svg viewBox="0 0 24 24" fill="none"><path d="M5 4h14v16H5z" stroke="currentColor" stroke-width="1.6" stroke-linejoin="round" /><path d="M8.5 9h7M8.5 12.5h5" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" /><path d="m8.5 17 1.6 1.6L13 15.7" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" /></svg>
          出题工作台
        </RouterLink>
        <RouterLink class="nav-item" :class="{ on: active === 'briefings' }" to="/admin/briefings">
          <svg viewBox="0 0 24 24" fill="none"><path d="M6 3.8h8.4L19 8.4v11.8H6V3.8Z" stroke="currentColor" stroke-width="1.6" stroke-linejoin="round" /><path d="M14 3.8v5h5M9 13h6M9 17h4" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" /></svg>
          简报中心
        </RouterLink>
      </div>

      <div class="nav-group">
        <div class="nav-label">运营分析</div>
        <RouterLink class="nav-item" :class="{ on: active === 'analytics' }" to="/admin/analytics">
          <svg viewBox="0 0 24 24" fill="none"><path d="M4 20V10M10 20V4M16 20v-7M22 20H2" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" /></svg>
          数据分析
        </RouterLink>
      </div>

      <div class="side-foot">
        <div class="row"><span>值班账号</span><b>{{ auth.user?.display_name || '宿管 01' }}</b></div>
        <div class="row"><span>登录角色</span><b>{{ roleText }}</b></div>
        <div class="row"><span>在线状态</span><span class="online"><i />正常</span></div>
      </div>
    </aside>
    <div v-if="navOpen" class="nav-mask" @click="navOpen = false" />

    <div class="console-body">
      <header class="topbar">
        <button class="nav-toggle" type="button" aria-label="打开导航" :aria-expanded="navOpen" @click="navOpen = true">
          <svg viewBox="0 0 24 24" fill="none" aria-hidden="true"><path d="M4 7h16M4 12h16M4 17h16" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" /></svg>
        </button>
        <div class="crumb"><b>1 号楼</b><span>/</span><span>学生社区</span><span>/</span><span>{{ pageLabel }}</span></div>
        <div class="top-actions">
          <span class="live"><i />实时数据 · 5s</span>
          <span class="clock num">{{ clock }}</span>
          <button class="icon-btn" aria-label="通知" @click="router.push('/admin/notifications')">
            <svg viewBox="0 0 24 24" fill="none"><path d="M6 17h12l-1.4-2.2V10a4.6 4.6 0 0 0-9.2 0v4.8L6 17Z" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" /><path d="M10.2 20a2 2 0 0 0 3.6 0" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" /></svg>
            <span v-if="badgeStore.badges.notifications" class="badge">{{ badgeStore.badges.notifications }}</span>
          </button>
          <div ref="menuWrap" class="who-wrap">
            <button ref="triggerRef" type="button" class="who" aria-haspopup="menu" :aria-expanded="menuOpen" @click.stop="toggleMenu" @keydown.down.prevent="openMenu(true)" @keydown.esc.prevent="closeMenu(true)">
              <span class="avatar" aria-hidden="true">{{ avatar }}</span>
              <span class="who-text"><span class="n">{{ auth.user?.display_name || '用户' }}</span><span class="r">{{ roleText }} · 1 号楼</span></span>
              <svg class="chev" viewBox="0 0 24 24" fill="none" aria-hidden="true"><path d="m7 10 5 5 5-5" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" /></svg>
            </button>
            <div v-if="menuOpen" class="menu" role="menu" aria-label="账号菜单" @click.stop @keydown="onMenuKey">
              <div class="menu-head" role="presentation"><b>{{ auth.user?.display_name || '用户' }}</b><span>{{ roleText }} · 1 号楼</span></div>
              <button class="menu-item" type="button" role="menuitem" @click="goNotifications">通知中心</button>
              <button class="menu-item" type="button" role="menuitem" @click="switchRole">退出登录</button>
            </div>
          </div>
        </div>
      </header>
      <AdminTabs />
      <main class="content"><slot /></main>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onMounted, onUnmounted, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import AdminTabs from './AdminTabs.vue'
import { useAuthStore } from '../stores/auth'
import { useBadgeStore } from '../stores/badge'

type Active = 'dashboard' | 'alerts' | 'appeals' | 'repairs' | 'regulations' | 'quizzes' | 'briefings' | 'analytics' | 'notifications'
const props = withDefaults(defineProps<{ active?: Active; appealCount?: number; unreadCount?: number }>(), {
  active: 'dashboard', appealCount: 0, unreadCount: 0,
})

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const badgeStore = useBadgeStore()
const navOpen = ref(false)
const menuOpen = ref(false)
const menuWrap = ref<HTMLElement | null>(null)
const triggerRef = ref<HTMLButtonElement | null>(null)
const clock = ref('')
let clockTimer: number | undefined

const pageLabels: Record<Active, string> = {
  dashboard: '安全大屏',
  alerts: '实时告警',
  appeals: '申诉工作台',
  repairs: '报修工单',
  regulations: '规定库',
  quizzes: '出题工作台',
  briefings: '简报中心',
  analytics: '数据分析',
  notifications: '通知中心',
}
const pageLabel = computed(() => pageLabels[props.active] || '管理端')
const avatar = computed(() => (auth.user?.display_name || '安').trim().slice(0, 1))
const roleText = computed(() => ({ manager: '宿管', admin: '管理员', counselor: '辅导员', repair: '维修工', guest: '访客' } as Record<string, string>)[auth.user?.role || 'manager'] || '宿管')

function onDocClick(event: MouseEvent) {
  if (!menuOpen.value) return
  const target = event.target as Node | null
  if (target && menuWrap.value && !menuWrap.value.contains(target)) menuOpen.value = false
}
function openMenu(focusFirst = false) {
  menuOpen.value = true
  if (focusFirst) nextTick(() => (menuWrap.value?.querySelector('.menu-item') as HTMLElement | null)?.focus())
}
function toggleMenu() { menuOpen.value ? closeMenu() : openMenu() }
function closeMenu(returnFocus = false) {
  menuOpen.value = false
  if (returnFocus) triggerRef.value?.focus()
}
function onMenuKey(event: KeyboardEvent) {
  if (event.key === 'Escape') { event.preventDefault(); closeMenu(true); return }
  if (event.key !== 'ArrowDown' && event.key !== 'ArrowUp') return
  event.preventDefault()
  const items = [...(menuWrap.value?.querySelectorAll('.menu-item') || [])] as HTMLElement[]
  if (!items.length) return
  const current = items.indexOf(document.activeElement as HTMLElement)
  const next = event.key === 'ArrowDown' ? (current + 1) % items.length : (current - 1 + items.length) % items.length
  items[next]?.focus()
}
function goNotifications() { closeMenu(); router.push('/admin/notifications') }
function switchRole() { closeMenu(); auth.logout(); router.push('/login') }
function updateClock() { clock.value = new Date().toLocaleTimeString('zh-CN', { hour12: false }) }

onMounted(() => {
  badgeStore.start()
  updateClock()
  clockTimer = window.setInterval(updateClock, 1000)
  document.addEventListener('click', onDocClick)
})
watch(() => route.path, () => { navOpen.value = false })

onUnmounted(() => {
  badgeStore.stop()
  if (clockTimer) window.clearInterval(clockTimer)
  document.removeEventListener('click', onDocClick)
})
</script>

<style scoped>
.console-shell {
  min-height: 100dvh; height: 100dvh; overflow: hidden; display: grid;
  grid-template-columns: 224px minmax(0, 1fr);
  color-scheme: dark;
  /* 深蓝色板：宿舍电力管理端 */
  --bg: #0a2137;
  --surface: #173a5e;
  --ink: #f2f8ff;
  --ink-2: #d9e8f8;
  --muted: #b6cbe1;
  --faint: #9ab5cf;
  --line: rgba(126, 186, 246, .24);
  --line-soft: rgba(126, 186, 246, .14);
  --accent: #6cb0ff;
  --accent-strong: #8cc4ff;
  --accent-soft: rgba(77, 157, 255, .16);
  --success: #4ade80;
  --success-soft: rgba(74, 222, 128, .14);
  --warning: #fbbf24;
  --warning-soft: rgba(245, 158, 11, .16);
  --danger: #f87171;
  --danger-soft: rgba(248, 113, 113, .14);
  --danger-deep: #fca5a5;
  --info: #a3bcd6;
  --info-soft: rgba(255, 255, 255, .08);
  --shadow-1: 0 1px 2px rgba(0, 0, 0, .35);
  --shadow-2: 0 14px 32px -16px rgba(0, 0, 0, .6);
  --shadow-3: 0 24px 70px rgba(0, 0, 0, .55);
  background: var(--bg);
  color: var(--ink);
}
.nav-toggle { display: none; width: 34px; height: 34px; margin-right: 10px; border-radius: 9px; border: 1px solid rgba(111, 180, 255, .18); background: rgba(255, 255, 255, .05); color: #cfe3f8; place-items: center; cursor: pointer; }
.nav-toggle svg { width: 18px; height: 18px; }
.side {
  height: 100dvh; padding: 20px 14px 14px;
  background:
    radial-gradient(420px 260px at 50% -8%, rgba(92, 172, 255, .28), transparent 70%),
    linear-gradient(180deg, #0b2a44 0%, #11405f 54%, #0b2d49 100%);
  border-right: 1px solid rgba(111, 180, 255, .14);
  display: flex; flex-direction: column; gap: 16px; overflow: auto;
}
.brand { display: flex; align-items: center; gap: 10px; padding: 2px 8px 14px; border-bottom: 1px solid rgba(111, 180, 255, .16); }
.logo { width: 34px; height: 34px; border-radius: 10px; display: grid; place-items: center; background: linear-gradient(145deg, #3b8dff, #1b4fa8); color: #eaf6ff; box-shadow: 0 8px 18px -6px rgba(59, 141, 255, .55); flex: none; }
.logo svg { width: 19px; height: 19px; }
.brand b { display: block; font-size: 15px; letter-spacing: 1.2px; color: #f2f8ff; }
.brand span { display: block; margin-top: 2px; font-size: 8px; letter-spacing: 1.3px; color: #7ea3c9; }
.nav-group { display: flex; flex-direction: column; gap: 3px; }
.nav-label { padding: 7px 9px 3px; font-size: 9px; letter-spacing: 1.2px; color: #7d9fc2; }
.nav-item { display: flex; align-items: center; gap: 9px; min-height: 34px; padding: 0 9px; border-radius: 8px; color: #a8c3de; text-decoration: none; font-size: 12px; transition: background .16s, color .16s; }
.nav-item svg { width: 15px; height: 15px; flex: none; opacity: .75; }
.nav-item:hover { background: rgba(77, 157, 255, .12); color: #d3e8ff; }
.nav-item.on { background: linear-gradient(90deg, rgba(77, 157, 255, .24), rgba(77, 157, 255, .07)); color: #8cc4ff; font-weight: 600; box-shadow: inset 3px 0 0 #4d9dff; }
.nav-item.on svg { opacity: 1; }
.nav-item:focus-visible { outline: 2px solid #4d9dff; outline-offset: -2px; }
.nav-badge.zero { background: rgba(255,255,255,.06); color: #7f9bb8; }
.nav-badge { margin-left: auto; min-width: 18px; height: 18px; padding: 0 5px; border-radius: 9px; display: inline-grid; place-items: center; font-size: 9px; background: rgba(245, 158, 11, .18); color: #fbbf24; }
.nav-badge.info { background: rgba(77, 157, 255, .2); color: #8cc4ff; }
.side-foot {
  margin-top: auto;
  border: 1px solid rgba(111, 180, 255, .16);
  border-radius: 12px;
  padding: 10px 10px 9px;
  background: linear-gradient(145deg, rgba(255, 255, 255, .07), rgba(77, 157, 255, .05));
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, .06);
}
.side-foot::after {
  content: '让每一度电，都有迹可循';
  display: block;
  margin-top: 8px;
  padding-top: 7px;
  border-top: 1px solid rgba(111, 180, 255, .14);
  color: #7395b8;
  font-size: 8px;
  letter-spacing: .2px;
}
.side-foot .row { display: flex; align-items: center; justify-content: space-between; color: #9db8d4; font-size: 10px; }
.side-foot .row + .row { margin-top: 8px; }
.side-foot b { color: #e4f0ff; font-weight: 500; }
.side-foot .online { display: inline-flex; align-items: center; gap: 5px; color: #4ade80; }
.side-foot .online i { width: 5px; height: 5px; border-radius: 50%; background: currentColor; }
.console-body { min-width: 0; display: flex; flex-direction: column; height: 100dvh; overflow: hidden; }
.topbar {
  position: relative; z-index: 50;
  height: 62px; flex: none; padding: 0 24px;
  background: rgba(10, 32, 54, .92);
  border-bottom: 1px solid rgba(111, 180, 255, .14);
  backdrop-filter: blur(10px);
  display: flex; align-items: center; justify-content: space-between; gap: 14px;
}
.crumb { display: flex; align-items: center; gap: 8px; color: #9fbcd9; font-size: 11px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.crumb b { color: #f2f8ff; font-size: 13px; }
.top-actions { display: flex; align-items: center; gap: 13px; }
.live { display: inline-flex; align-items: center; gap: 6px; height: 27px; padding: 0 10px; border-radius: 99px; background: rgba(74, 222, 128, .12); color: #6ee7a0; font-size: 10px; white-space: nowrap; }
.live i { width: 5px; height: 5px; border-radius: 50%; background: currentColor; box-shadow: 0 0 0 4px rgba(74, 222, 128, .14); }
.clock { color: #9db8d4; font-size: 10.5px; }
.icon-btn { position: relative; width: 34px; height: 34px; border-radius: 9px; background: rgba(255, 255, 255, .06); border: 1px solid rgba(111, 180, 255, .18); display: grid; place-items: center; color: #cfe3f8; cursor: pointer; }
.icon-btn svg { width: 17px; height: 17px; }
.icon-btn:hover { background: rgba(77, 157, 255, .14); color: #fff; }
.icon-btn:hover { background: rgba(77, 157, 255, .14); color: #fff; }
.badge { position: absolute; top: -5px; right: -5px; min-width: 17px; height: 17px; padding: 0 4px; border-radius: 9px; background: #e04b47; color: #fff; font-size: 10px; font-weight: 600; display: grid; place-items: center; border: 2px solid #071b31; }
.who-wrap { position: relative; }
.who { display: flex; align-items: center; gap: 8px; padding: 3px 5px 3px 3px; border: 0; border-radius: 10px; background: transparent; color: inherit; cursor: pointer; }
.who:hover { background: rgba(77, 157, 255, .12); }
.who:focus-visible { outline: 2px solid var(--accent); outline-offset: 2px; }
.avatar { width: 34px; height: 34px; border-radius: 50%; background: rgba(77, 157, 255, .18); color: #cfe6ff; display: grid; place-items: center; font-size: 12px; font-weight: 600; }
.who-text { display: flex; flex-direction: column; align-items: flex-start; line-height: 1.25; }
.who .n { font-size: 12.5px; font-weight: 500; color: #eaf3ff; }
.who .r { font-size: 11px; color: #8fabca; }
.chev { width: 13px; height: 13px; color: #8fabca; }
.menu { position: absolute; right: 0; top: calc(100% + 8px); width: 190px; padding: 6px; background: #0d2745; border: 1px solid rgba(122, 180, 240, .22); border-radius: 12px; box-shadow: 0 20px 44px -18px rgba(0, 0, 0, .8); z-index: 60; }
.menu-head { padding: 8px 10px 9px; margin-bottom: 4px; border-bottom: 1px solid var(--line-soft); }
.menu-head b { display: block; font-size: 12.5px; font-weight: 600; }
.menu-head span { display: block; margin-top: 2px; font-size: 10.5px; color: var(--faint); }
.menu-item { display: flex; align-items: center; width: 100%; height: 34px; padding: 0 10px; border: 0; border-radius: 8px; background: transparent; color: var(--ink-2); font-size: 12px; text-align: left; cursor: pointer; }
.menu-item:hover { background: var(--accent-soft); color: var(--accent); }
.menu-item:focus-visible { outline: 2px solid var(--accent); outline-offset: -2px; }
.content {
  flex: 1; min-height: 0; display: flex; flex-direction: column; gap: 16px;
  padding: 20px 24px 26px; overflow: auto;
  background-color: #0b2740;
  background-image:
    radial-gradient(900px 500px at 92% -10%, rgba(80, 160, 255, .30), transparent 60%),
    radial-gradient(720px 460px at -6% 104%, rgba(46, 110, 230, .24), transparent 62%),
    linear-gradient(rgba(140, 195, 255, .07) 1px, transparent 1px),
    linear-gradient(90deg, rgba(140, 195, 255, .07) 1px, transparent 1px),
    linear-gradient(180deg, #0c2b45 0%, #081e32 100%);
  background-size: auto, auto, 36px 36px, 36px 36px, auto;
}
/* 内容区是纵向 flex，禁止子块被压缩，否则长页面会把页头挤扁 */
.content > :deep(*) { flex: 0 0 auto; min-height: 0; }
.console-shell :deep(.page-head) {
  position: relative; overflow: hidden;
  padding: 18px 22px;
  color: #eaf3ff;
  background:
    radial-gradient(560px 220px at 88% -30%, rgba(120, 195, 255, .46), transparent 70%),
    linear-gradient(105deg, #17548a 0%, #2273ad 58%, #18547f 100%);
  border: 1px solid rgba(126, 196, 255, .34);
  border-radius: 16px;
  box-shadow: 0 22px 44px -34px rgba(8, 36, 66, .85);
}
.console-shell :deep(.page-head h1) { font-size: 26px; letter-spacing: -.6px; color: #ffffff; }
.console-shell :deep(.page-sub) { margin-top: 5px; color: #a9c6e4; }
.console-shell :deep(.page-head .btn) {
  background: rgba(255, 255, 255, .08);
  border-color: rgba(150, 200, 255, .30);
  color: #dbeaff;
  box-shadow: none;
}
.console-shell :deep(.page-head .btn:hover) { background: rgba(255, 255, 255, .16); color: #fff; }
.console-shell :deep(.page-head .btn:disabled) { opacity: .55; }
.console-shell :deep(.page-head .btn.primary) {
  background: linear-gradient(140deg, #3b8dff, #1d63d6);
  border-color: rgba(140, 196, 255, .45);
  color: #fff;
  box-shadow: 0 10px 22px -14px rgba(59, 141, 255, .9);
}
.console-shell :deep(.page-head .btn.primary:hover) { background: linear-gradient(140deg, #4d9bff, #236fdd); }
.console-shell :deep(.page-head .seg) { background: rgba(255, 255, 255, .10); border: 1px solid rgba(150, 200, 255, .18); }
.console-shell :deep(.page-head .seg button) { color: #b9d3ef; }
.console-shell :deep(.page-head .seg button.on) { background: #eaf3ff; color: #0f3a68; box-shadow: none; }
.console-shell :deep(.page-head input) {
  background: rgba(255, 255, 255, .95);
  border-color: rgba(150, 200, 255, .35);
  color: #0f2f57;
}
.console-shell :deep(.page-head .btn.primary) {
  background: linear-gradient(140deg, #3b8dff, #1d63d6);
  border-color: rgba(140, 196, 255, .45);
  color: #fff;
  box-shadow: 0 10px 22px -14px rgba(59, 141, 255, .9);
}
.console-shell :deep(.page-head .btn.primary:hover) { background: linear-gradient(140deg, #4d9bff, #236fdd); }
.console-shell :deep(.page-head .seg) { background: rgba(255, 255, 255, .10); border: 1px solid rgba(150, 200, 255, .18); }
.console-shell :deep(.page-head .seg button) { color: #b9d3ef; }
.console-shell :deep(.page-head .seg button.on) { background: #eaf3ff; color: #0f3a68; box-shadow: none; }
.console-shell :deep(.page-head input) {
  background: rgba(255, 255, 255, .95);
  border-color: rgba(150, 200, 255, .35);
  color: #0f2f57;
}
.console-shell :deep(.card) {
  border-radius: 16px;
  background: linear-gradient(160deg, rgba(34, 74, 114, .96), rgba(20, 50, 84, .98));
  border-color: rgba(126, 186, 246, .24);
  box-shadow: 0 26px 52px -34px rgba(1, 8, 18, .9);
}
.console-shell :deep(.kpi) {
  border-radius: 14px;
  background: linear-gradient(160deg, rgba(34, 74, 114, .96), rgba(20, 50, 84, .98));
  border-color: rgba(126, 186, 246, .24);
  box-shadow: 0 22px 44px -32px rgba(1, 8, 18, .85);
}
.console-shell :deep(.thead) { background: rgba(255, 255, 255, .04); }
.console-shell :deep(.content .card),
.console-shell :deep(.content .kpi),
.console-shell :deep(.content .mcard),
.console-shell :deep(.content .search-card) {
  background: linear-gradient(160deg, rgba(23, 54, 89, .96), rgba(14, 38, 66, .98));
  border-color: rgba(122, 180, 240, .16);
  box-shadow: var(--shadow-2);
}
.console-shell :deep(.content .card .card),
.console-shell :deep(.content .card .kpi) {
  background: rgba(255, 255, 255, .035);
}
.console-shell :deep(.content input),
.console-shell :deep(.content select),
.console-shell :deep(.content textarea) {
  background: rgba(255, 255, 255, .05);
  border-color: rgba(122, 180, 240, .20);
  color: var(--ink);
}
/* 下拉选项：深色底 + 浅色字，修复出题工作台/简报中心等原生 option 白底白字看不清 */
.console-shell :deep(select option),
.console-shell :deep(select optgroup) {
  background-color: #0e2944 !important;
  color: #eef6ff !important;
  font-weight: 500;
}
.console-shell :deep(select option:checked) {
  background-color: #1f5f9c !important;
  color: #ffffff !important;
}
.console-shell :deep(select option:disabled) {
  color: #8fa9c2 !important;
}
/* 页头下拉框闭合态：与规定库的浅色玻璃按钮同款；点开后的 option 仍是上面的深蓝底浅色字 */
.console-shell :deep(.page-head select) {
  -webkit-appearance: none;
  appearance: none;
  background-color: rgba(255, 255, 255, .10) !important;
  background-image: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='12' height='8' viewBox='0 0 12 8'%3E%3Cpath d='M1 1.5 6 6.5l5-5' fill='none' stroke='%23dbeaff' stroke-width='1.6' stroke-linecap='round' stroke-linejoin='round'/%3E%3C/svg%3E");
  background-repeat: no-repeat;
  background-position: right 10px center;
  background-size: 12px 8px;
  border-color: rgba(150, 200, 255, .34);
  color: #eaf4ff !important;
  padding-right: 28px;
  box-shadow: none;
  cursor: pointer;
}
.console-shell :deep(.page-head select:hover) {
  background-color: rgba(255, 255, 255, .16) !important;
}
.console-shell :deep(.page-head select:focus-visible) {
  outline: 2px solid rgba(160, 210, 255, .9);
  outline-offset: 2px;
}
.console-shell :deep(.content input::placeholder),
.console-shell :deep(.content textarea::placeholder) { color: #7f9cb8; }
.console-shell :deep(.content .btn) {
  background: rgba(255, 255, 255, .06);
  border-color: rgba(122, 180, 240, .20);
  color: #dbeaff;
  box-shadow: none;
}
.console-shell :deep(.content .btn:hover) { background: rgba(255, 255, 255, .12); border-color: rgba(140, 196, 255, .35); }
.console-shell :deep(.content .btn.primary) {
  background: linear-gradient(140deg, #3b8dff, #1d63d6);
  border-color: transparent;
  color: #fff;
}
.console-shell :deep(.content .btn.danger-ghost) {
  background: rgba(248, 113, 113, .08);
  border-color: rgba(248, 113, 113, .35);
  color: #fca5a5;
}
.console-shell :deep(.content .search) {
  background: rgba(255, 255, 255, .05);
  border-color: rgba(122, 180, 240, .20);
}
.console-shell :deep(.content .search input) { background: transparent; border: 0; color: var(--ink); }
.console-shell :deep(.content blockquote) {
  /* 出题审核卡片是白底，引用块也要用浅底深字 */
  background: #f1f6ff;
  border-color: #cfe0fb;
  color: #33415c;
}
.console-shell :deep(.content .alert-box) {
  background: rgba(248, 113, 113, .10);
  border-color: rgba(248, 113, 113, .32);
}
.console-shell :deep(.content .q-card.approved) {
  /* 已通过卷的卡片保持白底，仅用浅绿描边区分 */
  background: #fbfefc;
  border-color: #d8ecdf;
}
.console-shell :deep(.content .chunk-article) {
  background: rgba(255, 255, 255, .08);
  color: var(--ink-2);
}
.console-shell :deep(.content .track) { background: rgba(255, 255, 255, .10); }
.console-shell :deep(.content .filters button),
.console-shell :deep(.content .paper-filter button) {
  background: rgba(255, 255, 255, .05);
  border-color: rgba(122, 180, 240, .18);
  color: var(--muted);
}
.console-shell :deep(.content .filters button.on),
.console-shell :deep(.content .paper-filter button.on) {
  background: linear-gradient(140deg, #3b8dff, #1d63d6);
  border-color: transparent;
  color: #fff;
}
.console-shell :deep(.content .tabs button.on),
.console-shell :deep(.content .tab.on) {
  background: rgba(77, 157, 255, .18);
  color: #cfe6ff;
  border-color: rgba(122, 180, 240, .28);
}
.console-shell :deep(.content .search) {
  background: rgba(255, 255, 255, .05);
  border-color: rgba(122, 180, 240, .20);
}
.console-shell :deep(.content .search input) { background: transparent; border: 0; color: var(--ink); }
.console-shell :deep(.content blockquote) {
  /* 出题审核卡片是白底，引用块也要用浅底深字 */
  background: #f1f6ff;
  border-color: #cfe0fb;
  color: #33415c;
}
.console-shell :deep(.content .alert-box) {
  background: rgba(248, 113, 113, .10);
  border-color: rgba(248, 113, 113, .32);
}
.console-shell :deep(.content .q-card.approved) {
  /* 已通过卷的卡片保持白底，仅用浅绿描边区分 */
  background: #fbfefc;
  border-color: #d8ecdf;
}
.console-shell :deep(.content .chunk-article) {
  background: rgba(255, 255, 255, .08);
  color: var(--ink-2);
}
.console-shell :deep(.content .track) { background: rgba(255, 255, 255, .10); }
.console-shell :deep(.content .filters button),
.console-shell :deep(.content .paper-filter button) {
  background: rgba(255, 255, 255, .05);
  border-color: rgba(122, 180, 240, .18);
  color: var(--muted);
}
.console-shell :deep(.content .filters button.on),
.console-shell :deep(.content .paper-filter button.on) {
  background: linear-gradient(140deg, #3b8dff, #1d63d6);
  border-color: transparent;
  color: #fff;
}
.console-shell :deep(.content .tabs button.on),
.console-shell :deep(.content .tab.on) {
  background: rgba(77, 157, 255, .18);
  color: #cfe6ff;
  border-color: rgba(122, 180, 240, .28);
}
.console-shell :deep(.content > p.note) { color: #8fb0cf; }
.num { font-family: var(--font-mono); font-variant-numeric: tabular-nums; }
@media (max-width: 980px) {
  .console-shell { grid-template-columns: 1fr; height: auto; min-height: 100dvh; overflow: visible; }
  .nav-toggle { display: grid; }
  .side {
    display: flex; position: fixed; left: 0; top: 0; bottom: 0;
    width: 236px; height: 100dvh; z-index: 80;
    transform: translateX(-104%);
    transition: transform .22s cubic-bezier(.2, .8, .2, 1);
    box-shadow: 30px 0 70px -30px rgba(0, 0, 0, .9);
  }
  .side.open { transform: none; }
  .nav-mask {
    position: fixed; inset: 0; z-index: 75;
    background: rgba(2, 10, 20, .62);
    backdrop-filter: blur(2px);
  }
  .console-body { height: auto; min-height: 100dvh; }
  .content { overflow: visible; padding: 16px 16px 24px; }
  .topbar { padding: 0 16px; }
}
@media (max-width: 680px) {
  .clock, .live, .who-text { display: none; }
  .topbar { height: 56px; }
}
</style>
