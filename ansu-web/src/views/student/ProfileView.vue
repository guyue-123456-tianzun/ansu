<template>
  <div class="m-page">
    <header class="m-appbar">
      <div class="brand">
        <div class="logo">
          <svg viewBox="0 0 24 24" fill="none">
            <path d="M3.5 10.6 12 3.8l8.5 6.8" stroke="#fff" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" />
            <path d="M5.4 9.4V20h13.2V9.4" stroke="#fff" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" />
            <path d="M13.2 11 9.9 15h2.4l-.6 3.6 3.4-4.2h-2.4l.5-3.4Z" fill="#7cc9f2" />
          </svg>
        </div>
        <div>
          <div class="t">安宿</div>
          <div class="s">学生端</div>
        </div>
      </div>
      <StudentTopNav active="profile" :unread="overview?.unread_notifications ?? 0" />
      <span class="icon ghost" />
    </header>

    <div class="m-scroll">
      <section class="profile-card">
        <div class="profile-user">
          <div class="avatar">{{ avatarLetter }}</div>
          <div class="who">
            <div class="name">{{ auth.user?.display_name || '同学' }}</div>
            <div class="meta">{{ roleText }} · {{ overview?.dorm?.room_no ?? '——' }} 宿舍</div>
          </div>
        </div>
        <div class="stats">
          <div class="stat">
            <span>信用分</span>
            <b>{{ overview?.dorm?.credit_score ?? 100 }}<small>/100</small></b>
          </div>
          <div class="stat">
            <span>累计违规</span>
            <b>{{ overview?.dorm?.violation_count ?? 0 }}<small>次</small></b>
          </div>
          <div class="stat">
            <span>未读通知</span>
            <b>{{ overview?.unread_notifications ?? 0 }}<small>条</small></b>
          </div>
        </div>
      </section>

      <section class="menu-card">
        <button class="menu-row" @click="router.push('/m/notifications')">
          <span class="ic">
            <svg viewBox="0 0 24 24" fill="none"><path d="M6 17h12l-1.4-2.2V10a4.6 4.6 0 0 0-9.2 0v4.8L6 17Z" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" /><path d="M10.2 20a2 2 0 0 0 3.6 0" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" /></svg>
          </span>
          <span class="tx"><b>通知</b><small>告警、申诉、学习与系统消息</small></span>
          <span class="arr">→</span>
        </button>
        <button class="menu-row" @click="router.push('/m/repairs')">
          <span class="ic">
            <svg viewBox="0 0 24 24" fill="none"><path d="M14.5 6.5a3.8 3.8 0 0 0-5.2 4.3L4 16v3h3l5.2-5.3a3.8 3.8 0 0 0 4.3-5.2l-2.2 2.2-2.1-2.1 2.3-2.1Z" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" /></svg>
          </span>
          <span class="tx"><b>报修工单</b><small>插座、跳闸、发热问题报修与进度</small></span>
          <span class="arr">→</span>
        </button>
        <button class="menu-row" @click="router.push('/m/qa')">
          <span class="ic">
            <svg viewBox="0 0 24 24" fill="none"><path d="M5 5h14v12H9l-4 3V5Z" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" /><path d="M9 9.5h6M9 12.5h4" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" /></svg>
          </span>
          <span class="tx"><b>问规定</b><small>违规判定、跳闸恢复、信用分与多校参考</small></span>
          <span class="arr">→</span>
        </button>
      </section>

      <button class="logout" @click="logout">退出登录</button>
      <p class="foot">安宿 · 学生社区用电安全平台</p>
    </div>

    <StudentTabbar active="profile" :unread="overview?.unread_notifications ?? 0" />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import http from '../../api/http'
import { useAuthStore } from '../../stores/auth'
import StudentTabbar from '../../components/StudentTabbar.vue'
import StudentTopNav from '../../components/StudentTopNav.vue'

const router = useRouter()
const auth = useAuthStore()
const overview = ref<any>(null)

const avatarLetter = computed(() => (auth.user?.role === 'student' ? '学' : (auth.user?.display_name || '安').slice(-2)))
const roleText = computed(() => {
  const map: Record<string, string> = {
    student: '学生',
    manager: '宿管',
    admin: '管理员',
    counselor: '辅导员',
    repair: '维修工',
    guest: '访客',
  }
  return map[auth.user?.role || 'student'] || '学生'
})

async function load() {
  try {
    const res: any = await http.get('/student/overview')
    overview.value = res.data
  } catch {
    overview.value = null
  }
}

function logout() {
  auth.logout()
  router.push('/login')
}

onMounted(load)
</script>

<style scoped>
.m-page {
  min-height: 100dvh;
  display: flex;
  flex-direction: column;
  background: var(--bg);
}
.m-appbar {
  height: 52px;
  flex: none;
  padding: 0 16px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: rgba(242, 245, 249, 0.92);
  position: sticky;
  top: 0;
  z-index: 5;
  backdrop-filter: blur(8px);
}
.brand { display: flex; align-items: center; gap: 9px; }
.logo {
  width: 30px; height: 30px; border-radius: 9px; display: grid; place-items: center;
  background: linear-gradient(145deg, var(--navy-3), var(--navy));
  box-shadow: 0 6px 16px rgba(11, 37, 69, .28); flex: none;
}
.logo svg { width: 17px; height: 17px; }
.brand .t { font-size: 15px; font-weight: 600; letter-spacing: .2px; }
.brand .s { font-size: 9.5px; color: var(--faint); letter-spacing: .5px; margin-top: -2px; }
.m-title { font-size: 15px; font-weight: 600; }
.m-appbar .icon.ghost { width: 34px; }
.m-scroll { flex: 1; padding: 14px 16px 84px; min-width: 0; }
.profile-card {
  background: #fff;
  border: 1px solid rgba(20, 32, 51, 0.06);
  border-radius: 18px;
  box-shadow: 0 6px 18px rgba(11, 37, 69, 0.045);
  padding: 18px 16px 14px;
}
.profile-user { display: flex; align-items: center; gap: 12px; }
.avatar {
  width: 48px; height: 48px; border-radius: 50%;
  background: var(--accent-soft); color: var(--accent);
  display: grid; place-items: center; font-size: 16px; font-weight: 700; flex: none;
}
.who .name { font-size: 16px; font-weight: 600; color: var(--ink); }
.who .meta { margin-top: 3px; font-size: 12px; color: var(--muted); }
.stats {
  margin-top: 16px;
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 8px;
}
.stat {
  padding: 10px 8px;
  border-radius: 12px;
  background: var(--bg);
  text-align: center;
}
.stat span { display: block; font-size: 11px; color: var(--muted); }
.stat b { display: block; margin-top: 4px; font-size: 18px; color: var(--ink); font-weight: 700; }
.stat small { font-size: 10px; font-weight: 500; color: var(--muted); margin-left: 1px; }
.menu-card {
  margin-top: 14px;
  background: #fff;
  border: 1px solid rgba(20, 32, 51, 0.06);
  border-radius: 18px;
  box-shadow: 0 6px 18px rgba(11, 37, 69, 0.045);
  overflow: hidden;
}
.menu-row {
  width: 100%;
  border: 0;
  background: transparent;
  display: flex;
  align-items: center;
  gap: 11px;
  padding: 13px 14px;
  text-align: left;
  cursor: pointer;
}
.menu-row + .menu-row { border-top: 1px solid var(--line-soft); }
.menu-row:active { background: var(--bg); }
.menu-row .ic {
  width: 32px; height: 32px; border-radius: 10px;
  background: var(--accent-soft); color: var(--accent);
  display: grid; place-items: center; flex: none;
}
.menu-row .ic svg { width: 17px; height: 17px; }
.menu-row .tx { flex: 1; min-width: 0; }
.menu-row .tx b { display: block; font-size: 13.5px; color: var(--ink); font-weight: 600; }
.menu-row .tx small { display: block; margin-top: 2px; font-size: 11px; color: var(--muted); }
.menu-row .arr { color: var(--faint); font-size: 13px; }
.logout {
  margin-top: 18px;
  width: 100%;
  height: 44px;
  border-radius: 12px;
  border: 1px solid #f5c2c2;
  background: var(--danger-soft);
  color: var(--danger);
  font-size: 14px;
  font-weight: 600;
  cursor: pointer;
}
.foot { margin: 16px 0 0; text-align: center; font-size: 11px; color: var(--faint); }
@media (min-width: 900px) {
  .m-appbar, .m-scroll { width: 100%; max-width: 760px; margin: 0 auto; }
  .m-scroll { padding: 24px 20px 40px; }
}
</style>
