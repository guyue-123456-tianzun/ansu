<template>
  <AdminShell active="appeals" :appeal-count="pendingCount" :unread-count="0">
    <div class="page-head">
      <div>
        <h1>申诉工作台</h1>
        <p class="page-sub">核对被诉告警的证据链，通过后自动回滚本次扣分并恢复宿舍用电。</p>
      </div>
      <div class="head-actions">
        <button class="btn" :disabled="loading" @click="load">
          <svg class="ico" viewBox="0 0 24 24" fill="none"><path d="M4 12a8 8 0 1 0 2.4-5.7" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" /><path d="M4 4v4h4" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" /></svg>
          {{ loading ? '刷新中…' : '刷新' }}
        </button>
        <button class="btn" @click="exportRecords">
          <svg class="ico" viewBox="0 0 24 24" fill="none"><path d="M12 4v10m0 0 3.5-3.5M12 14l-3.5-3.5" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" /><path d="M5 17v2h14v-2" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" /></svg>
          导出记录
        </button>
      </div>
    </div>

    <div class="kpis">
      <div class="kpi accent">
        <div class="k-top"><span class="k-ic warn"><svg viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="8.5" stroke="currentColor" stroke-width="1.7" /><path d="M12 7.5V12l3 2" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" /></svg></span>待复核</div>
        <div class="k-row"><b class="num">{{ pendingCount }}</b><span>条</span><em>{{ oldestPendingText }}</em></div>
      </div>
      <div class="kpi">
        <div class="k-top"><span class="k-ic ok"><svg viewBox="0 0 24 24" fill="none"><path d="m5 12.5 4.5 4.5 9.5-10" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" /></svg></span>今日已通过</div>
        <div class="k-row"><b class="num">{{ approvedToday }}</b><span>条</span><em>信用回滚 {{ approvedToday }} 次</em></div>
      </div>
      <div class="kpi">
        <div class="k-top"><span class="k-ic danger"><svg viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="8.5" stroke="currentColor" stroke-width="1.7" /><path d="M9 9l6 6M15 9l-6 6" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" /></svg></span>今日已驳回</div>
        <div class="k-row"><b class="num">{{ rejectedToday }}</b><span>条</span><em>均附驳回理由</em></div>
      </div>
      <div class="kpi">
        <div class="k-top"><span class="k-ic info"><svg viewBox="0 0 24 24" fill="none"><path d="M4 19V5M4 19h16" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" /><path d="m7 15 3.5-4 3 2.5L19 8" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" /></svg></span>平均处理时长</div>
        <div class="k-row"><b class="num">{{ avgHandleHours }}</b><span v-if="avgHandleHours !== '—'">h</span><em>目标 ≤ 2h</em></div>
      </div>
    </div>

    <div v-if="error" class="state-banner" role="alert">
      <span>申诉加载失败：{{ error }}</span>
      <button class="btn sm" @click="load">重试</button>
    </div>

    <div class="board">
      <!-- 左：队列 -->
      <section class="card queue">
        <div class="tabs">
          <button v-for="t in tabs" :key="t.key" :class="{ on: tab === t.key }" @click="tab = t.key">
            {{ t.label }}<span v-if="t.key === 'submitted'">{{ pendingCount }}</span>
          </button>
        </div>
        <div class="toolbar">
          <div class="search">
            <svg viewBox="0 0 24 24" fill="none"><circle cx="11" cy="11" r="6.5" stroke="currentColor" stroke-width="1.7" /><path d="m16 16 4 4" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" /></svg>
            <input v-model="keyword" placeholder="搜索宿舍 / 学生 / 理由" />
          </div>
          <span class="count">{{ visibleAppeals.length }} 条</span>
        </div>

        <div class="table">
          <div class="thead">
            <span>宿舍</span><span>学生</span><span>告警时间</span><span>申诉理由</span><span class="right">信用</span><span class="right">状态</span>
          </div>
          <button
            v-for="a in visibleAppeals"
            :key="a.id"
            class="trow"
            :class="{ active: selected?.id === a.id }"
            @click="selected = a"
          >
            <span class="room num">{{ a.room_no }}</span>
            <span class="stu">
              <i class="avatar">{{ (a.submitter || '学').slice(-1) }}</i>{{ a.submitter }}
            </span>
            <span class="when">{{ formatWhen(a.created_at) }}</span>
            <span class="why">{{ a.statement }}</span>
            <span class="credit num" :class="{ low: a.credit_score < 90 }">{{ a.credit_score }}<small>/100</small></span>
            <span class="status right" :class="statusClass(a.status)">{{ appealStatusText(a.status) }}</span>
          </button>
          <div v-if="visibleAppeals.length === 0" class="empty">
            <b>没有符合条件的申诉</b>
            <p>学生提交申诉后会出现在这里；可在学生端告警详情中发起申诉。</p>
            <RouterLink class="empty-link" to="/admin/dashboard">去安全大屏 →</RouterLink>
          </div>
        </div>
      </section>

      <!-- 右：详情 -->
      <aside class="card detail">
        <template v-if="selected">
          <div class="d-head">
            <div class="who">
              <i class="avatar lg">{{ (selected.submitter || '学').slice(0, 1) }}</i>
              <div>
                <div class="name">{{ studentLabel(selected) }}</div>
                <div class="sub">2025 级 · 1 号楼 · 智能电表 {{ selected.room_no }}-01</div>
              </div>
            </div>
            <div class="credit-box">
              <div class="cb-k">当前信用</div>
              <div class="cb-v num">{{ selected.credit_score }}<small>/100</small></div>
            </div>
          </div>

          <div class="alert-box">
            <div class="ab-top">
              <span class="chip danger">原始告警 · 疑似阻性负载</span>
              <span class="ab-time">{{ shortTime(selected.created_at) }}</span>
            </div>
            <div class="ab-line">
              功率 5 秒内由 32W 升至 <b>{{ Math.round(selected.trigger_value) }}W</b>，超过阈值
              <b>{{ Math.round(selected.threshold) }}W</b>，已自动分闸并扣 {{ Math.abs(selected.original_penalty || 0) }} 分。
            </div>
            <div class="ab-tags">
              <span>峰值 {{ Math.round(selected.trigger_value) }}W</span>
              <span>阈值 {{ Math.round(selected.threshold) }}W</span>
              <span>证据 8 条</span>
            </div>
          </div>

          <div class="block">
            <div class="block-h">学生申诉理由 <span>提交于 {{ formatWhen(selected.created_at) }}</span></div>
            <blockquote>{{ selected.statement }}</blockquote>
          </div>

          <div class="block">
            <div class="block-h">关键证据</div>
            <div class="ev-row"><span>功率曲线（60 分钟）</span><b>峰值 {{ Math.round(selected.trigger_value) }}W</b></div>
            <div class="ev-row"><span>设备特征匹配</span><b>阻性 · PF 0.998</b></div>
            <div class="ev-row"><span>处置规则</span><b>resistive_ge_cutoff_for_3s</b></div>
          </div>

          <div class="block">
            <div class="block-h">复核意见 <span>驳回时必填</span></div>
            <textarea v-model="note" rows="3" placeholder="填写复核依据，将同步通知学生……" :disabled="!reviewable" />
            <p class="hint">通过后自动回滚 {{ Math.abs(selected.original_penalty || 0) }} 分，信用恢复至 {{ Math.min(100, selected.credit_score + Math.abs(selected.original_penalty || 0)) }}。</p>
          </div>

          <div v-if="reviewable" class="d-actions">
            <button class="btn" :disabled="busy === selected.id" @click="reject(selected)">驳回申诉</button>
            <button class="btn primary" :disabled="busy === selected.id" @click="approve(selected)">
              {{ busy === selected.id ? '处理中…' : '通过并恢复信用' }}
            </button>
          </div>
          <div v-else class="done-note" :class="selected.status">
            <b>{{ appealStatusText(selected.status) }}</b>
            <span>{{ selected.review_note || '该申诉已处理完成' }}</span>
          </div>
        </template>
        <div v-else class="detail-empty">从左侧选择一条申诉查看证据与处理</div>
      </aside>
    </div>
  </AdminShell>
</template>

<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import AdminShell from '../../components/AdminShell.vue'
import { ElMessage, ElMessageBox } from '../../utils/feedback'
import http from '../../api/http'
import { appealStatusText } from '../../utils/labels'

const route = useRoute()
const appeals = ref<any[]>([])
const loading = ref(true)
const error = ref('')
const busy = ref<number | null>(null)
const tab = ref<'submitted' | 'approved' | 'rejected' | 'all'>('submitted')
const keyword = ref('')
const selected = ref<any>(null)
const note = ref('')

const tabs = [
  { key: 'submitted' as const, label: '待复核' },
  { key: 'approved' as const, label: '已通过' },
  { key: 'rejected' as const, label: '已驳回' },
  { key: 'all' as const, label: '全部' },
]

const pendingCount = computed(() => appeals.value.filter((a) => ['submitted', 'reviewing'].includes(a.status)).length)
const approvedToday = computed(() => appeals.value.filter((a) => a.status === 'approved' && isToday(a.reviewed_at)).length)
const rejectedToday = computed(() => appeals.value.filter((a) => a.status === 'rejected' && isToday(a.reviewed_at)).length)
const avgHandleHours = computed(() => {
  const done = appeals.value.filter((a) => a.reviewed_at && a.created_at)
  if (done.length === 0) return '—'
  const total = done.reduce((sum, a) => sum + (new Date(a.reviewed_at).getTime() - new Date(a.created_at).getTime()), 0)
  const hours = total / done.length / 3600000
  return hours < 1 ? hours.toFixed(2) : hours.toFixed(1)
})
const oldestPendingText = computed(() => {
  const pending = appeals.value.filter((a) => ['submitted', 'reviewing'].includes(a.status))
  if (pending.length === 0) return '暂无待办'
  const oldest = pending[pending.length - 1]
  return `最早 ${formatWhen(oldest.created_at)}`
})
const visibleAppeals = computed(() => {
  const key = keyword.value.trim()
  return appeals.value.filter((a) => {
    const statusOk = tab.value === 'all'
      ? true
      : tab.value === 'submitted'
        ? ['submitted', 'reviewing'].includes(a.status)
        : a.status === tab.value
    if (!statusOk) return false
    if (!key) return true
    return [a.room_no, a.submitter, a.statement].some((v) => String(v || '').includes(key))
  })
})
const reviewable = computed(() => selected.value && ['submitted', 'reviewing'].includes(selected.value.status))

watch(selected, (val) => {
  note.value = val?.review_note || ''
})

function isToday(value?: string) {
  if (!value) return false
  const d = new Date(value)
  return !Number.isNaN(d.getTime()) && d.toDateString() === new Date().toDateString()
}
function statusClass(status?: string) {
  if (status === 'approved') return 'ok'
  if (status === 'rejected') return 'danger'
  return 'warn'
}
function studentLabel(a: any) {
  const name = String(a?.submitter || '学生')
  const room = String(a?.room_no || '')
  if (room && name.includes(room)) return `${room} 宿舍 · 学生`
  return `${name} · ${room} 宿舍`
}
function formatWhen(value?: string) {
  if (!value) return '—'
  const d = new Date(value)
  if (Number.isNaN(d.getTime())) return '—'
  const time = d.toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit', hour12: false })
  if (d.toDateString() === new Date().toDateString()) return `今天 ${time}`
  return `${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')} ${time}`
}
function shortTime(value?: string) {
  if (!value) return ''
  const d = new Date(value)
  return Number.isNaN(d.getTime()) ? '' : d.toLocaleTimeString('zh-CN', { hour12: false })
}

async function load() {
  loading.value = true
  try {
    const res: any = await http.get('/manager/appeals')
    appeals.value = res.data || []
    error.value = ''
    const wanted = route.query.id ? Number(route.query.id) : null
    const current = selected.value
    if (wanted) {
      selected.value = appeals.value.find((a) => a.id === wanted) || null
      if (selected.value) tab.value = 'all'
    } else if (current) {
      selected.value = appeals.value.find((a) => a.id === current.id) || null
    }
    if (!selected.value) {
      selected.value = appeals.value.find((a) => ['submitted', 'reviewing'].includes(a.status)) || appeals.value[0] || null
    }
  } catch (e: any) {
    error.value = e?.response?.data?.message || '网络异常，请检查后端是否启动'
  } finally {
    loading.value = false
  }
}

async function approve(a: any) {
  busy.value = a.id
  try {
    await http.post(`/manager/appeals/${a.id}/review`, {
      decision: 'approved',
      note: note.value.trim() || '证据核实，撤销本次处置。',
    })
    ElMessage.success('已通过：用电恢复、扣分已回滚')
    await load()
  } catch (e: any) {
    ElMessage.error(e?.response?.data?.message || '操作失败')
  } finally {
    busy.value = null
  }
}

async function reject(a: any) {
  let reason = note.value.trim()
  if (!reason) {
    try {
      const { value } = await ElMessageBox.prompt('请填写驳回理由，将同步通知学生', '驳回申诉', {
        inputPlaceholder: '例如：设备特征与阻性负载一致',
        inputValidator: (v) => (v && v.trim().length >= 2 ? true : '理由至少 2 个字'),
      })
      reason = value.trim()
    } catch {
      return
    }
  }
  busy.value = a.id
  try {
    await http.post(`/manager/appeals/${a.id}/review`, { decision: 'rejected', note: reason })
    ElMessage.success('已驳回')
    await load()
  } catch (e: any) {
    ElMessage.error(e?.response?.data?.message || '操作失败')
  } finally {
    busy.value = null
  }
}

function exportRecords() {
  const rows = appeals.value
  if (!rows.length) {
    ElMessage.info('当前没有可导出的申诉记录')
    return
  }
  const escapeCell = (v: unknown) => {
    const t = String(v ?? '')
    return /[",\n]/.test(t) ? '"' + t.replace(/"/g, '""') + '"' : t
  }
  const statusText: Record<string, string> = { submitted: '待复核', reviewing: '复核中', approved: '已通过', rejected: '已驳回' }
  const header = ['宿舍号', '提交人', '申诉原因', '申诉说明', '状态', '原处罚分', '当前信用分', '触发功率W', '告警类型', '提交时间', '复核时间', '复核结论']
  const lines = [header.join(',')]
  for (const a of rows) {
    lines.push([
      a.room_no, a.submitter, a.reason_type, a.statement,
      statusText[a.status] || a.status,
      a.original_penalty, a.credit_score, a.trigger_value,
      a.alert_type, formatFull(a.created_at), formatFull(a.reviewed_at), a.review_note,
    ].map(escapeCell).join(','))
  }
  const csv = '\uFEFF' + lines.join('\r\n')
  const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' })
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  const d = new Date()
  const stamp = `${d.getFullYear()}${String(d.getMonth() + 1).padStart(2, '0')}${String(d.getDate()).padStart(2, '0')}`
  link.download = `申诉记录_${stamp}.csv`
  document.body.appendChild(link)
  link.click()
  document.body.removeChild(link)
  URL.revokeObjectURL(url)
  ElMessage.success(`已导出 ${rows.length} 条申诉记录`)
}

function formatFull(value?: string) {
  if (!value) return ''
  const d = new Date(value)
  return Number.isNaN(d.getTime()) ? value : d.toLocaleString('zh-CN', { hour12: false })
}

onMounted(load)
</script>

<style scoped>
.content {
  padding: 20px 32px 24px;
  display: flex;
  flex-direction: column;
  gap: 16px;
  min-height: 0;
}
.page-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}
.page-head h1 {
  margin: 0;
  font-size: 24px;
  line-height: 32px;
  font-weight: 600;
  letter-spacing: -0.5px;
}
.page-sub {
  margin: 4px 0 0;
  font-size: 12.5px;
  color: var(--muted);
}
.head-actions {
  display: flex;
  gap: 8px;
}
.btn {
  height: 36px;
  padding: 0 14px;
  border-radius: var(--radius-md);
  background: #fff;
  color: var(--ink);
  border: 1px solid var(--line);
  font-size: 13px;
  font-weight: 500;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  cursor: pointer;
  box-shadow: var(--shadow-1);
  white-space: nowrap;
}
.btn:hover {
  border-color: #c6d3e2;
}
.btn.primary {
  background: var(--accent);
  border-color: transparent;
  color: #fff;
  box-shadow: 0 6px 16px rgba(29, 78, 216, 0.22);
}
.btn.sm {
  height: 30px;
  padding: 0 12px;
  font-size: 12px;
}
.btn:disabled {
  opacity: 0.65;
  cursor: progress;
}
.ico {
  width: 16px;
  height: 16px;
}

.kpis {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
}
.kpi {
  background: #fff;
  border: 1px solid rgba(20, 32, 51, 0.06);
  border-radius: var(--radius-lg);
  padding: 14px 16px;
  box-shadow: var(--shadow-1);
}
.k-top {
  display: flex;
  align-items: center;
  gap: 7px;
  font-size: 12px;
  color: var(--muted);
}
.k-ic {
  width: 24px;
  height: 24px;
  border-radius: 8px;
  display: grid;
  place-items: center;
  background: var(--info-soft);
  color: var(--info);
}
.k-ic svg {
  width: 14px;
  height: 14px;
}
.k-ic.warn { background: var(--warning-soft); color: var(--warning); }
.k-ic.ok { background: var(--success-soft); color: var(--success); }
.k-ic.danger { background: var(--danger-soft); color: var(--danger); }
.k-row {
  margin-top: 8px;
  display: flex;
  align-items: baseline;
  gap: 5px;
}
.k-row b {
  font-size: 26px;
  line-height: 1.1;
  font-weight: 600;
  letter-spacing: -0.6px;
}
.k-row span {
  font-size: 12px;
  color: var(--faint);
}
.k-row em {
  margin-left: auto;
  font-style: normal;
  font-size: 11px;
  color: var(--faint);
}

.state-banner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 10px 14px;
  border-radius: var(--radius-md);
  font-size: 13px;
  background: var(--danger-soft);
  color: #8f1111;
  border: 1px solid #f5c2c2;
}

.board {
  flex: 1;
  min-height: 0;
  display: grid;
  grid-template-columns: minmax(0, 1fr) 420px;
  gap: 16px;
}
.card {
  background: #fff;
  border: 1px solid rgba(20, 32, 51, 0.06);
  border-radius: var(--radius-xl);
  box-shadow: var(--shadow-2);
}
.queue {
  display: flex;
  flex-direction: column;
  min-height: 0;
  overflow: hidden;
}
.tabs {
  display: flex;
  gap: 6px;
  padding: 14px 16px 0;
  flex-wrap: wrap;
}
.tabs button {
  height: 32px;
  padding: 0 12px;
  border-radius: 8px;
  border: 0;
  background: transparent;
  color: var(--muted);
  font-size: 12.5px;
  cursor: pointer;
  display: inline-flex;
  align-items: center;
  gap: 6px;
}
.tabs button.on {
  background: var(--accent-soft);
  color: var(--accent);
  font-weight: 600;
}
.tabs button span {
  min-width: 18px;
  height: 18px;
  padding: 0 5px;
  border-radius: 99px;
  background: var(--warning-soft);
  color: var(--warning);
  font-size: 10px;
  display: grid;
  place-items: center;
}
.toolbar {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 16px;
}
.search {
  flex: 1;
  height: 34px;
  border: 1px solid var(--line);
  border-radius: 9px;
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 0 10px;
  background: #fbfdff;
}
.search svg {
  width: 15px;
  height: 15px;
  color: var(--faint);
  flex: none;
}
.search input {
  flex: 1;
  min-width: 0;
  border: 0;
  outline: 0;
  background: transparent;
  font-size: 12px;
  color: var(--ink);
}
.count {
  font-size: 11.5px;
  color: var(--faint);
}
.table {
  flex: 1;
  overflow-y: auto;
  padding: 0 8px 10px;
}
.thead,
.trow {
  display: grid;
  grid-template-columns: 62px 108px 96px minmax(0, 1fr) 64px 64px;
  align-items: center;
  gap: 8px;
  padding: 9px 10px;
  font-size: 11.5px;
}
.thead {
  color: var(--faint);
  font-size: 10.5px;
  border-bottom: 1px solid var(--line-soft);
  position: sticky;
  top: 0;
  background: #fff;
  z-index: 1;
}
.trow {
  width: 100%;
  border: 0;
  background: transparent;
  border-bottom: 1px solid var(--line-soft);
  text-align: left;
  cursor: pointer;
  border-radius: 8px;
}
.trow:hover {
  background: #fbfdff;
}
.trow.active {
  background: var(--accent-soft);
  box-shadow: inset 2px 0 0 var(--accent);
}
.right {
  text-align: right;
  justify-self: end;
}
.room {
  font-weight: 600;
  font-size: 12.5px;
}
.stu {
  display: flex;
  align-items: center;
  gap: 6px;
  color: var(--ink-2);
}
.avatar {
  width: 20px;
  height: 20px;
  border-radius: 50%;
  background: var(--info-soft);
  color: var(--ink-2);
  font-style: normal;
  font-size: 10px;
  font-weight: 600;
  display: grid;
  place-items: center;
  flex: none;
}
.avatar.lg {
  width: 40px;
  height: 40px;
  font-size: 14px;
}
.when {
  color: var(--muted);
  font-size: 11px;
}
.why {
  color: var(--muted);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.credit {
  font-weight: 600;
  color: var(--success);
}
.credit.low {
  color: var(--warning);
}
.credit small {
  font-size: 9px;
  color: var(--faint);
  font-weight: 400;
  margin-left: 1px;
}
.status {
  font-size: 10.5px;
  font-weight: 500;
  padding: 2px 7px;
  border-radius: 5px;
}
.status.warn { color: var(--warning); background: var(--warning-soft); }
.status.ok { color: var(--success); background: var(--success-soft); }
.status.danger { color: var(--danger); background: var(--danger-soft); }

.detail {
  padding: 16px 18px;
  display: flex;
  flex-direction: column;
  gap: 12px;
  overflow-y: auto;
  min-height: 0;
}
.d-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}
.who {
  display: flex;
  align-items: center;
  gap: 10px;
}
.who .name {
  font-size: 13px;
  font-weight: 600;
}
.who .sub {
  font-size: 10.5px;
  color: var(--faint);
  margin-top: 2px;
}
.credit-box {
  text-align: right;
}
.cb-k {
  font-size: 10px;
  color: var(--faint);
}
.cb-v {
  font-size: 20px;
  font-weight: 600;
  color: var(--warning);
  line-height: 1.2;
}
.cb-v small {
  font-size: 10px;
  color: var(--faint);
  font-weight: 400;
}
.alert-box {
  border: 1px solid #f3cfcf;
  background: #fffbfb;
  border-radius: 12px;
  padding: 12px;
}
.ab-top {
  display: flex;
  align-items: center;
  gap: 8px;
}
.chip {
  display: inline-flex;
  align-items: center;
  height: 20px;
  padding: 0 8px;
  border-radius: 999px;
  font-size: 10px;
  font-weight: 500;
}
.chip.danger {
  color: var(--danger);
  background: var(--danger-soft);
}
.ab-time {
  margin-left: auto;
  font-size: 10px;
  color: var(--faint);
}
.ab-line {
  margin-top: 8px;
  font-size: 11.5px;
  line-height: 1.65;
  color: var(--muted);
}
.ab-line b {
  color: var(--ink);
  font-weight: 600;
}
.ab-tags {
  margin-top: 8px;
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}
.ab-tags span {
  font-size: 10px;
  color: var(--muted);
  background: rgba(255, 255, 255, .06);
  border: 1px solid rgba(122, 180, 240, .20);
  border-radius: 5px;
  padding: 1px 6px;
}
.block-h {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 12px;
  font-weight: 600;
  color: var(--ink);
}
.block-h span {
  font-size: 10px;
  color: var(--faint);
  font-weight: 400;
}
blockquote {
  margin: 8px 0 0;
  padding: 10px 12px;
  border-left: 2px solid var(--accent);
  background: #f8fafc;
  border-radius: 0 8px 8px 0;
  font-size: 11.5px;
  line-height: 1.7;
  color: var(--ink-2);
}
.ev-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 7px 0;
  border-bottom: 1px dashed var(--line-soft);
  font-size: 11.5px;
  color: var(--muted);
}
.ev-row b {
  color: var(--ink-2);
  font-weight: 600;
}
textarea {
  margin-top: 8px;
  width: 100%;
  border: 1px solid var(--line);
  border-radius: 9px;
  padding: 9px 11px;
  font-size: 12px;
  line-height: 1.6;
  color: var(--ink);
  resize: vertical;
  outline: 0;
}
textarea:focus {
  border-color: var(--accent);
  box-shadow: 0 0 0 3px rgba(29, 78, 216, 0.1);
}
textarea:disabled {
  background: #f8fafc;
  color: var(--muted);
}
.hint {
  margin: 6px 0 0;
  font-size: 10.5px;
  color: var(--faint);
}
.d-actions {
  margin-top: auto;
  display: flex;
  gap: 10px;
}
.d-actions .btn {
  flex: 1;
  height: 42px;
  justify-content: center;
}
.done-note {
  margin-top: auto;
  border-radius: 10px;
  padding: 10px 12px;
  background: var(--info-soft);
  display: flex;
  flex-direction: column;
  gap: 2px;
  font-size: 11.5px;
  color: var(--muted);
}
.done-note b {
  font-size: 12.5px;
  color: var(--ink-2);
}
.done-note.ok { background: var(--success-soft); }
.done-note.danger { background: var(--danger-soft); }
.detail-empty {
  margin: auto;
  font-size: 12.5px;
  color: var(--faint);
}
.empty b { display: block; font-size: 13px; color: var(--ink-2); font-weight: 600; }
.empty p { margin: 6px auto 0; max-width: 300px; font-size: 11px; line-height: 1.6; color: var(--faint); }
.empty-link { display: inline-block; margin-top: 10px; font-size: 11.5px; color: var(--accent); text-decoration: none; }
.empty b { display: block; font-size: 13px; color: var(--ink-2); font-weight: 600; }
.empty p { margin: 6px auto 0; max-width: 300px; font-size: 11px; line-height: 1.6; color: var(--faint); }
.empty-link { display: inline-block; margin-top: 10px; font-size: 11.5px; color: var(--accent); text-decoration: none; }
.empty {
  padding: 28px 8px;
  text-align: center;
  font-size: 12px;
  color: var(--muted);
}

@media (max-width: 1280px) {
  .board {
    grid-template-columns: minmax(0, 1fr) 380px;
  }
  .thead,
  .trow {
    grid-template-columns: 56px 96px 88px minmax(0, 1fr) 58px 58px;
  }
}
@media (max-width: 1100px) {
  .content {
    padding: 16px 20px 20px;
  }
  .board {
    grid-template-columns: 1fr;
  }
  .detail {
    max-height: none;
  }
  .kpis {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
@media (max-width: 760px) {
  .thead {
    display: none;
  }
  .trow {
    grid-template-columns: 56px minmax(0, 1fr) 66px;
    grid-template-areas:
      'room stu status'
      'when why credit';
    row-gap: 4px;
  }
  .room { grid-area: room; }
  .stu { grid-area: stu; }
  .when { grid-area: when; }
  .why { grid-area: why; }
  .credit { grid-area: credit; }
  .status { grid-area: status; }
}
</style>
