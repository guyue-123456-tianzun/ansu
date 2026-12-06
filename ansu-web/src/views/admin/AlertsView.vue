<template>
  <AdminShell active="alerts">
    <div class="page-head">
      <div>
        <h1>实时告警</h1>
      </div>
      <button class="btn" :disabled="loading" @click="load">
        {{ loading ? '刷新中…' : '刷新' }}
      </button>
    </div>

    <div class="kpis">
      <div class="kpi danger">
        <div class="k-label">待处理</div>
        <div class="k-value num">{{ openCount }}</div>
        <div class="trend">需要尽快处置</div>
      </div>
      <div class="kpi">
        <div class="k-label">全部告警</div>
        <div class="k-value num">{{ alerts.length }}</div>
        <div class="trend">最近 {{ alerts.length }} 条</div>
      </div>
      <div class="kpi ok">
        <div class="k-label">已处理</div>
        <div class="k-value num">{{ doneCount }}</div>
        <div class="trend">含已关闭</div>
      </div>
    </div>

    <div v-if="error" class="state-banner" role="alert">
      <span>告警加载失败：{{ error }}</span>
      <button class="btn sm" @click="load">重试</button>
    </div>

    <section class="card">
      <div class="tabs">
        <button v-for="t in tabs" :key="t.key" :class="{ on: tab === t.key }" @click="tab = t.key">
          {{ t.label }}
        </button>
      </div>

      <div class="table">
        <div class="thead">
          <span>级别</span><span>宿舍</span><span>类型</span><span class="right">触发功率</span>
          <span class="right">阈值</span><span>状态</span><span>时间</span><span class="right">操作</span>
        </div>
        <div v-if="loading && alerts.length === 0" class="empty">正在加载告警…</div>
        <div v-else-if="visible.length === 0" class="empty">没有符合条件的告警</div>
        <div
          v-for="a in visible"
          :key="a.id"
          class="trow"
          :class="{ highlight: highlightId === a.id }"
          @click="router.push(`/admin/alerts/${a.id}`)"
        >
          <span><i class="sev" :class="alertTone(a)" /></span>
          <span class="room num">{{ a.room_no }}</span>
          <span class="type">{{ alertTypeText(a.type) }}</span>
          <span class="right num">{{ Math.round(a.trigger_value) }} W</span>
          <span class="right num faint">{{ Math.round(a.threshold) }} W</span>
          <span><span class="status" :class="alertTone(a)">{{ alertStatusText(a.status) }}</span></span>
          <span class="when">{{ alertTime(a.created_at) }}</span>
          <span class="right"><span class="go">查看 ›</span></span>
        </div>
      </div>
    </section>
  </AdminShell>
</template>

<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AdminShell from '../../components/AdminShell.vue'
import http from '../../api/http'
import { alertStatusText, alertTypeText } from '../../utils/labels'

const route = useRoute()
const router = useRouter()
const alerts = ref<any[]>([])
const loading = ref(true)
const error = ref('')
const tab = ref<'all' | 'open' | 'processing' | 'done'>('all')
let timer: number | undefined

const tabs = [
  { key: 'all' as const, label: '全部' },
  { key: 'open' as const, label: '待处理' },
  { key: 'processing' as const, label: '处理中' },
  { key: 'done' as const, label: '已处理' },
]

const isOpen = (s: string) => !['resolved', 'closed', 'student_responded'].includes(s)
const isProcessing = (s: string) => s === 'student_responded'
const isDone = (s: string) => ['resolved', 'closed'].includes(s)
const highlightId = computed(() => (route.query.highlight ? Number(route.query.highlight) : null))
const openCount = computed(() => alerts.value.filter((a) => isOpen(a.status)).length)
const doneCount = computed(() => alerts.value.filter((a) => isDone(a.status)).length)
const visible = computed(() => {
  if (tab.value === 'open') return alerts.value.filter((a) => isOpen(a.status))
  if (tab.value === 'processing') return alerts.value.filter((a) => isProcessing(a.status))
  if (tab.value === 'done') return alerts.value.filter((a) => isDone(a.status))
  return alerts.value
})

function alertTone(a: any) {
  if (a.level === 'urgent' || a.status === 'reviewing') return 'danger'
  if (a.status === 'resolved' || a.status === 'closed') return 'info'
  return 'warning'
}
function alertTime(value?: string) {
  if (!value) return '—'
  const d = new Date(value)
  if (Number.isNaN(d.getTime())) return '—'
  const now = new Date()
  const sameDay = d.getFullYear() === now.getFullYear() && d.getMonth() === now.getMonth() && d.getDate() === now.getDate()
  const time = d.toLocaleTimeString('zh-CN', { hour12: false }).slice(0, 5)
  return sameDay ? time : `${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')} ${time}`
}

async function load() {
  if (alerts.value.length === 0) loading.value = true
  try {
    const res: any = await http.get('/alerts', { params: { limit: 50 } })
    alerts.value = res.data || []
    error.value = ''
  } catch (e: any) {
    error.value = e?.response?.data?.message || '网络异常，请检查后端是否启动'
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  load()
  timer = window.setInterval(load, 10000)
})
onUnmounted(() => {
  if (timer) window.clearInterval(timer)
})
</script>

<style scoped>
.page-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 12px; flex-wrap: wrap; }
.page-head h1 { margin: 0; font-size: 24px; line-height: 32px; font-weight: 600; letter-spacing: -0.5px; }
.btn {
  height: 36px; padding: 0 14px; border-radius: 9px; font-size: 13px; font-weight: 500;
  display: inline-flex; align-items: center; justify-content: center; cursor: pointer;
  background: rgba(255, 255, 255, .06); color: #dbeaff; border: 1px solid rgba(122, 180, 240, .20);
}
.btn:hover { border-color: rgba(140, 200, 255, .40); color: #fff; }
.btn.sm { height: 28px; padding: 0 10px; font-size: 11.5px; }
.btn:disabled { opacity: 0.65; cursor: progress; }
.kpis { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 12px; }
.kpi {
  border-radius: 12px; padding: 12px 16px;
  background: linear-gradient(160deg, rgba(23, 54, 89, .96), rgba(14, 38, 66, .98));
  border: 1px solid rgba(122, 180, 240, .16);
}
.k-label { font-size: 12px; color: var(--muted); }
.k-value { margin-top: 4px; font-size: 24px; line-height: 32px; font-weight: 600; letter-spacing: -0.4px; }
.trend { font-size: 11px; color: var(--faint); }
.kpi.danger .k-value { color: #ff9c9c; }
.kpi.ok .k-value { color: #6ee7a0; }
.state-banner {
  display: flex; align-items: center; justify-content: space-between; gap: 10px; padding: 10px 14px;
  border-radius: 10px; font-size: 13px;
  background: rgba(255, 107, 107, .12); color: #ffb0b0; border: 1px solid rgba(255, 107, 107, .3);
}
.card {
  border-radius: 16px; overflow: hidden;
  background: linear-gradient(160deg, rgba(23, 54, 89, .96), rgba(14, 38, 66, .98));
  border: 1px solid rgba(122, 180, 240, .16);
}
.tabs { display: flex; gap: 6px; padding: 12px 14px 8px; flex-wrap: wrap; }
.tabs button {
  height: 30px; padding: 0 12px; border-radius: 8px; border: 0; background: transparent;
  color: #a8c3de; font-size: 12.5px; cursor: pointer;
}
.tabs button.on { background: rgba(77, 157, 255, .22); color: #8cc4ff; font-weight: 600; }
.table { padding: 0 8px 10px; }
.thead, .trow {
  display: grid; grid-template-columns: 40px 70px 90px 100px 90px 90px 110px 70px;
  gap: 8px; align-items: center; padding: 9px 10px; font-size: 11.5px;
}
.thead { color: var(--faint); font-size: 10.5px; border-bottom: 1px solid rgba(122, 180, 240, .12); }
.trow { border-bottom: 1px solid rgba(122, 180, 240, .10); cursor: pointer; transition: background .15s; }
.trow:hover { background: rgba(77, 157, 255, .12); }
.trow.highlight { background: rgba(77, 157, 255, .16); box-shadow: inset 3px 0 0 #4d9dff; }
.right { justify-self: end; text-align: right; }
.room { font-weight: 600; font-size: 12.5px; }
.type { color: #dbeaff; }
.faint { color: var(--faint); }
.when { color: #9fbcd9; }
.sev { width: 6px; height: 6px; border-radius: 50%; display: inline-block; background: var(--muted); }
.sev.warning { background: #fbbf24; box-shadow: 0 0 0 3px rgba(245, 158, 11, .14); }
.sev.danger { background: #ff6b6b; box-shadow: 0 0 0 3px rgba(255, 107, 107, .14); }
.sev.info { background: #6fd0ff; box-shadow: 0 0 0 3px rgba(111, 208, 255, .14); }
.status { font-size: 10px; font-weight: 500; padding: 1px 7px; border-radius: 5px; }
.status.warning { background: rgba(245, 158, 11, .16); color: #fbbf24; }
.status.danger { background: rgba(255, 107, 107, .16); color: #ff9c9c; }
.status.info { background: rgba(111, 208, 255, .14); color: #8cc4ff; }
.go { color: #8cc4ff; font-size: 11px; }
.empty { padding: 40px 8px; text-align: center; color: var(--faint); font-size: 12px; }
@media (max-width: 980px) {
  .kpis { grid-template-columns: 1fr; }
  .thead { display: none; }
  .trow { grid-template-columns: 20px 60px 1fr auto; }
}
</style>
