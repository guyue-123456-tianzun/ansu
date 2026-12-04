<template>
  <AdminShell
    active="dashboard"
    :appeal-count="summary?.pending_appeals || 0"
    :unread-count="summary?.unread_notifications || 0"
  >
    <div class="page-head">
      <h1>
        安全大屏
        <span class="meta">
          <span>1 号楼</span><span class="sep" /><span>{{ dorms.length }} 间宿舍</span>
          <span class="sep" /><span>更新于 {{ clock }}</span>
        </span>
      </h1>
      <div class="head-actions">
        <div v-if="canInject" class="test-inject">
          <select v-model.number="injectDormId" aria-label="选择注入宿舍">
            <option v-for="d in dorms" :key="d.id" :value="d.id">{{ d.room_no }} 宿舍</option>
          </select>
          <select v-model="injectScenario" aria-label="选择合成数据场景">
            <option value="normal">正常多设备</option>
            <option value="heater">热得快 800W</option>
            <option value="two_heaters">两台 500W 先后</option>
            <option value="mixed">电脑+热得快混合</option>
            <option value="motor">吹风机 1800W</option>
          </select>
          <button class="btn" :disabled="injecting" @click="injectTest">
            {{ injecting ? '注入中…' : '注入合成数据' }}
          </button>
        </div>
        <button class="btn" @click="router.push('/admin/appeals')">
          <svg class="ico" viewBox="0 0 24 24" fill="none"><path d="M5 4h14v16H5z" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" /><path d="M8.5 8.5h7M8.5 12h7M8.5 15.5h4.5" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" /></svg>
          申诉工作台
        </button>
      </div>
    </div>

    <div v-if="error" class="state-banner" role="alert">
      <span>数据加载失败：{{ error }}</span>
      <button class="btn sm" @click="refresh">重试</button>
    </div>

    <div class="kpis">
      <div class="kpi">
        <div class="k-label"><span class="dot ok" />正常</div>
        <div class="k-value num">{{ summary ? summary.counts.normal : '—' }}</div>
        <div class="trend">{{ dorms.length }} 间中</div>
      </div>
      <div class="kpi warn">
        <div class="k-label"><span class="dot warn" />提醒</div>
        <div class="k-value num">{{ summary ? summary.counts.warned : '—' }}</div>
        <div class="trend">{{ summary?.counts.warned ? '待学生确认' : '无待确认' }}</div>
      </div>
      <div class="kpi danger">
        <div class="k-label"><span class="dot danger" />分闸</div>
        <div class="k-value num">{{ summary ? summary.counts.cut_off : '—' }}</div>
        <div class="trend">{{ cutOffText }}</div>
      </div>
      <div class="kpi">
        <div class="k-label"><span class="dot info" />锁定</div>
        <div class="k-value num">{{ summary ? summary.counts.locked : '—' }}</div>
        <div class="trend">{{ lockedText }}</div>
      </div>
      <div class="kpi ok">
        <div class="k-label"><span class="dot ok" />闭环率</div>
        <div class="k-value num">{{ summary ? Math.round(summary.closure_rate * 100) : '—' }}<small>%</small></div>
        <div class="trend">近 7 日</div>
      </div>
      <div class="kpi">
        <div class="k-label">
          <svg width="12" height="12" viewBox="0 0 24 24" fill="none" style="color: var(--accent-2)"><path d="M13 2 4.5 13.5H10L9 22l8.5-11.5H12L13 2Z" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round" /></svg>
          总功率
        </div>
        <div class="k-value num">{{ summary ? summary.total_power_w : '—' }}<small> W</small></div>
        <div class="trend">全楼合计</div>
      </div>
    </div>

    <div class="grid">
      <!-- 左：宿舍状态 -->
      <aside class="card dorms">
        <div class="head">
          <div class="section-title"><h3>宿舍状态</h3><span class="count">{{ dorms.length }} 间</span></div>
          <div class="filter">
            <button :class="{ on: dormFilter === 'all' }" @click="dormFilter = 'all'">全部</button>
            <button :class="{ on: dormFilter === 'abnormal' }" @click="dormFilter = 'abnormal'">异常 {{ abnormalCount }}</button>
            <button :class="{ on: dormFilter === 'locked' }" @click="dormFilter = 'locked'">锁定</button>
          </div>
        </div>
        <div class="dorm-list">
          <button
            v-for="d in filteredDorms"
            :key="d.id"
            class="dorm"
            :class="[{ active: selectedDorm === d.id }, d.status]"
            @click="selectDorm(d.id)"
          >
            <span class="dot" :class="dotClass(d.status)" />
            <div class="info">
              <div class="id num">{{ d.room_no }}</div>
              <div class="st" :class="statusClass(d.status)">
                <template v-if="d.status === 'locked'">
                  <span class="lock-mini">
                    <svg viewBox="0 0 24 24" fill="none"><rect x="5" y="10.5" width="14" height="9.5" rx="2" stroke="currentColor" stroke-width="1.8" /><path d="M8.5 10.5V8a3.5 3.5 0 0 1 7 0v2.5" stroke="currentColor" stroke-width="1.8" /></svg>
                    {{ lockRemainingText(d.lock_until) }}
                  </span>
                </template>
                <template v-else-if="d.status === 'cut_off' && d.recover_in_s != null">恢复中 · {{ d.recover_in_s }}s</template>
                <template v-else>{{ dormStatusText(d.status) }}</template>
              </div>
            </div>
            <div class="w num">{{ d.power_w }}<i>W</i></div>
          </button>
        </div>
      </aside>

      <!-- 中：图表 + 闭环 -->
      <section class="center">
        <div class="card chart-card">
          <div class="chart-head">
            <div>
              <div class="t">
                {{ selectedDorm }} 宿舍 · 最近 60 分钟
                <span class="chip" :class="tagClass(selectedDormData?.status)">{{ dormStatusText(selectedDormData?.status) }}</span>
              </div>
              <div class="chart-facts">
                <div class="fact"><div class="fl">当前功率</div><div class="fv num">{{ selectedDormData?.power_w ?? 0 }}<small>W</small></div></div>
                <div class="fact"><div class="fl">判定阈值</div><div class="fv num">{{ thresholdValue }}<small>W</small></div></div>
                <div class="fact"><div class="fl">信用分</div><div class="fv num">{{ selectedDormData?.credit_score ?? 100 }}<small>/ 100</small></div></div>
                <div class="fact"><div class="fl">本次响应</div><div class="fv num">5.0<small>s</small></div></div>
              </div>
            </div>
            <div class="chart-side">
              <span v-if="selectedDormData?.status === 'cut_off' && selectedDormData?.recover_in_s != null" class="recovery-pill">
                <span class="mini-dot" />恢复中 · {{ selectedDormData.recover_in_s }}s
                <span class="bar"><i :style="{ width: recoveryPct + '%' }" /></span>
              </span>
              <span v-else-if="selectedDormData?.status === 'locked'" class="recovery-pill lock">
                <span class="mini-dot" />已锁定
              </span>
              <span class="side-note">{{ lastEventTime }}</span>
              <button
                v-if="selectedDormData?.status === 'locked' && isAdmin"
                class="btn sm warn"
                :disabled="unlocking"
                @click="unlockSelected"
              >{{ unlocking ? '解锁中…' : '解锁' }}</button>
            </div>
          </div>

          <div class="chart-body">
            <div ref="chartRef" class="chart" />
            <div v-if="chartHint" class="chart-empty" role="status">
              <span>{{ chartHint }}</span>
              <button v-if="error" class="btn sm" @click="refresh">重试</button>
            </div>
          </div>

          <div class="chart-foot">
            <div class="legend">
              <span><i style="background:#1d4ed8" />实时功率</span>
              <span><i style="background:#d97706" />安全阈值</span>
              <span><i style="background:#b91c1c" />峰值</span>
            </div>
            <span>采样间隔 5s · 数据来自 {{ selectedDorm }} 宿舍智能电表</span>
          </div>
        </div>

        <div class="card flow">
          <div class="flow-head">
            <h3>本次告警闭环</h3>
            <span>{{ flowHeadline }}</span>
          </div>
          <div class="flow-track">
            <div v-for="(step, i) in flowSteps" :key="step.name" class="step" :class="step.state">
              <div class="circle">
                <svg v-if="i === 0" viewBox="0 0 24 24" fill="none"><path d="M3 15.5 8 10l4 4 5-6 4 4" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" /></svg>
                <svg v-else-if="i === 1" viewBox="0 0 24 24" fill="none"><path d="M13 2 4.5 13.5H10L9 22l8.5-11.5H12L13 2Z" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round" /></svg>
                <svg v-else-if="i === 2" viewBox="0 0 24 24" fill="none"><path d="M6 5h12v14H6z" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round" /><path d="M9 9h6M9 12.5h6M9 16h3.5" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" /></svg>
                <svg v-else-if="i === 3" viewBox="0 0 24 24" fill="none"><path d="M4 20V9.5L12 4l8 5.5V20" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round" /><path d="M9.5 20v-4.5h5V20" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round" /></svg>
                <svg v-else viewBox="0 0 24 24" fill="none"><path d="M12 21a8.5 8.5 0 1 0 0-17 8.5 8.5 0 0 0 0 17Z" stroke="currentColor" stroke-width="1.8" /><path d="M12 7.5V12l3 2" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" /></svg>
              </div>
              <div class="name">{{ step.name }}</div>
              <div class="time">{{ step.time }}</div>
            </div>
          </div>
        </div>
      </section>

      <!-- 右：告警流 + 待办 -->
      <aside class="right">
        <div class="card alerts-card">
          <div class="alerts-head">
            <h3>告警流 <span class="cnt">{{ alerts.length }}</span></h3>
            <button class="link" @click="router.push('/admin/notifications')">查看全部 →</button>
          </div>
          <div class="alert-list">
            <div v-if="alerts.length === 0" class="empty">暂无告警</div>
            <div v-for="a in alerts.slice(0, 3)" :key="a.id" class="alert-item" :class="{ hot: a.level === 'urgent' || a.status === 'reviewing' }" role="button" tabindex="0" @click="router.push(`/admin/alerts/${a.id}`)" @keydown.enter="router.push(`/admin/alerts/${a.id}`)">
              <div class="a-top">
                <span class="a-tag" :class="alertTagClass(a)">{{ alertTagText(a) }}</span>
                <span class="a-title">{{ a.room_no }} · {{ alertTypeText(a.type) }}</span>
                <span class="a-time">{{ shortTime(a.created_at) }}</span>
              </div>
              <div class="a-desc">{{ alertDesc(a) }}</div>
              <div class="a-foot">
                <span class="who2">阈值 {{ Math.round(a.threshold) }}W · 触发 {{ Math.round(a.trigger_value) }}W</span>
                <button class="act" type="button" @click.stop="router.push(`/admin/alerts/${a.id}`)">查看详情 →</button>
              </div>
            </div>
          </div>
          <div class="alert-stat">
            <div>今日告警<b>{{ summary?.today?.alerts ?? 0 }}</b></div>
            <div>已闭环<b>{{ summary?.today?.closed ?? 0 }}</b></div>
            <div>平均响应<b>{{ summary?.today?.avg_response_s ?? 0 }}s</b></div>
          </div>
        </div>

        <div class="card todo-card">
          <div class="section-title"><h3>待办</h3><span class="count">{{ todoCount }} 项</span></div>
          <button v-if="summary?.latest_appeal" class="tr" @click="router.push('/admin/appeals')">
            <span class="ic">
              <svg viewBox="0 0 24 24" fill="none"><path d="M5 4h14v16H5z" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" /><path d="M8.5 9h7M8.5 13h5" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" /></svg>
            </span>
            <span class="tx"><b>申诉待复核</b><br /><span class="sub">{{ summary.latest_appeal.room_no }} · 理由：{{ appealReasonText(summary.latest_appeal.reason_type) }}</span></span>
            <span class="tm">{{ shortTime(summary.latest_appeal.created_at) }}</span>
          </button>
          <button v-if="lockedDorm" class="tr" @click="selectDorm(lockedDorm.id)">
            <span class="ic info">
              <svg viewBox="0 0 24 24" fill="none"><rect x="5" y="10.5" width="14" height="9.5" rx="2" stroke="currentColor" stroke-width="1.7" /><path d="M8.5 10.5V8a3.5 3.5 0 0 1 7 0v2.5" stroke="currentColor" stroke-width="1.7" /></svg>
            </span>
            <span class="tx"><b>宿舍锁定</b><br /><span class="sub">{{ lockedDorm.room_no }} · {{ lockRemainingText(lockedDorm.lock_until) }}</span></span>
            <span class="tm">待处理</span>
          </button>
          <div v-if="todoCount === 0" class="empty small">暂无待办</div>
        </div>
      </aside>
    </div>
  </AdminShell>
</template>

<script setup lang="ts">
import { computed, nextTick, onMounted, onUnmounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import AdminShell from '../../components/AdminShell.vue'
import { ElMessage, ElMessageBox } from '../../utils/feedback'
import { init, type EChartsType } from '../../utils/echarts'
import http from '../../api/http'
import { useAuthStore } from '../../stores/auth'
import {
  alertLevelText, alertStatusText, alertTypeText, appealReasonText,
  dormStatusText, lockRemainingText,
} from '../../utils/labels'

const router = useRouter()
const auth = useAuthStore()

const summary = ref<any>(null)
const dorms = ref<any[]>([])
const loadPoints = ref<any[]>([])
const alerts = ref<any[]>([])
const selectedDorm = ref(314)
const loading = ref(true)
const error = ref('')
const unlocking = ref(false)
const injecting = ref(false)
const injectScenario = ref('heater')
const injectDormId = ref(314)
const dormFilter = ref<'all' | 'abnormal' | 'locked'>('all')
const clock = ref('')
const chartRef = ref<HTMLDivElement | null>(null)
let chart: EChartsType | null = null
let timer: number | undefined
let clockTimer: number | undefined

const isAdmin = computed(() => auth.user?.role === 'admin')
const canInject = computed(() => auth.user?.role === 'admin' || auth.user?.role === 'manager')
const selectedDormData = computed(() => dorms.value.find((d) => d.id === selectedDorm.value))
const abnormalCount = computed(() => dorms.value.filter((d) => d.status === 'warned' || d.status === 'cut_off').length)
const lockedDorm = computed(() => dorms.value.find((d) => d.status === 'locked'))
const filteredDorms = computed(() => {
  if (dormFilter.value === 'abnormal') return dorms.value.filter((d) => d.status === 'warned' || d.status === 'cut_off')
  if (dormFilter.value === 'locked') return dorms.value.filter((d) => d.status === 'locked')
  return dorms.value
})
const todoCount = computed(() => (summary.value?.latest_appeal ? 1 : 0) + (lockedDorm.value ? 1 : 0))
const cutOffText = computed(() => {
  const d = dorms.value.find((x) => x.status === 'cut_off')
  if (!d) return '无分闸'
  return d.recover_in_s != null ? `${d.room_no} · 恢复中` : `${d.room_no} · 已分闸`
})
const lockedText = computed(() => {
  if (!lockedDorm.value) return '无锁定'
  return `${lockedDorm.value.room_no} · ${lockRemainingText(lockedDorm.value.lock_until)}`
})
const thresholdValue = computed(() => {
  const alert = alerts.value.find((a) => a.dorm_id === selectedDorm.value)
  return Math.round(alert?.threshold || 500)
})
const recoveryPct = computed(() => {
  const left = selectedDormData.value?.recover_in_s ?? 0
  return Math.min(100, Math.max(0, Math.round(((30 - left) / 30) * 100)))
})
const lastEventTime = computed(() => {
  const alert = alerts.value.find((a) => a.dorm_id === selectedDorm.value)
  return alert ? `${shortTime(alert.created_at)} 自动撤除` : '暂无告警'
})
const chartHint = computed(() => {
  if (error.value) return '数据加载失败，图表暂不可用'
  if (loading.value && !summary.value) return '正在加载功率曲线…'
  if (!loading.value && loadPoints.value.length === 0) {
    const last = selectedDormData.value?.last_seen
    return last ? `最近 60 分钟无采样 · 最后更新 ${stampTime(last)}` : '暂无功率曲线数据'
  }
  return ''
})

const flowSteps = computed(() => {
  const alert = alerts.value.find((a) => a.dorm_id === selectedDorm.value)
  const base = alert ? new Date(alert.created_at).getTime() : Date.now()
  const dorm = selectedDormData.value
  const recovered = dorm?.status === 'normal'
  const steps = [
    { name: '识别', offset: 0 },
    { name: '告警', offset: 1 },
    { name: '证据固化', offset: 2 },
    { name: '自动分闸', offset: 5 },
    { name: '30s 后恢复', offset: 35 },
  ]
  return steps.map((s, i) => {
    let state = 'done'
    if (!alert) state = 'idle'
    else if (i === 4) state = recovered ? 'done' : 'now'
    return { ...s, time: alert ? timeOf(base + s.offset * 1000) : '—', state }
  })
})
const flowHeadline = computed(() => {
  const alert = alerts.value.find((a) => a.dorm_id === selectedDorm.value)
  if (!alert) return '暂无告警记录'
  return `${shortTime(alert.created_at)} 触发 · 5 秒内完成分闸`
})

function timeOf(ts: number) {
  return new Date(ts).toLocaleTimeString('zh-CN', { hour12: false })
}
function stampTime(value?: string) {
  if (!value) return ''
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return value
  const mm = String(date.getMonth() + 1).padStart(2, '0')
  const dd = String(date.getDate()).padStart(2, '0')
  const hh = String(date.getHours()).padStart(2, '0')
  const mi = String(date.getMinutes()).padStart(2, '0')
  return `${mm}-${dd} ${hh}:${mi}`
}

function shortTime(value?: string) {
  if (!value) return ''
  const date = new Date(value)
  return Number.isNaN(date.getTime()) ? value : date.toLocaleTimeString('zh-CN', { hour12: false }).slice(0, 5)
}
function timeWithSeconds(value?: string) {
  if (!value) return ''
  const date = new Date(value)
  return Number.isNaN(date.getTime()) ? value : date.toLocaleTimeString('zh-CN', { hour12: false })
}
function dotClass(status?: string) {
  if (status === 'cut_off') return 'danger'
  if (status === 'warned') return 'warn'
  if (status === 'locked') return 'info'
  return 'ok'
}
function statusClass(status?: string) {
  if (status === 'cut_off') return 'danger'
  if (status === 'warned') return 'warn'
  if (status === 'locked') return 'info'
  return 'ok'
}
function tagClass(status?: string) {
  if (status === 'cut_off') return 'danger'
  if (status === 'warned') return 'warn'
  if (status === 'locked') return 'info'
  return 'ok'
}
function alertTagClass(a: any) {
  if (a.level === 'urgent' || a.status === 'reviewing') return 'd'
  if (a.status === 'resolved' || a.status === 'closed') return 'i'
  return 'w'
}
function alertTagText(a: any) {
  if (a.level === 'urgent') return '紧急'
  if (a.status === 'reviewing') return '复核'
  if (a.status === 'resolved' || a.status === 'closed') return '已处理'
  return alertLevelText(a.level)
}
function alertDesc(a: any) {
  const t = Math.round(a.trigger_value)
  const th = Math.round(a.threshold)
  if (a.type === 'resistive') {
    return `功率 ${t}W，超过阈值 ${th}W；5 秒后自动分闸，30 秒后恢复供电。`
  }
  return `${alertTypeText(a.type)}达到 ${t}W，阈值 ${th}W；${alertStatusText(a.status)}。`
}

async function refresh() {
  if (!summary.value) loading.value = true
  try {
    const [summaryRes, dormsRes, loadRes, alertsRes]: any[] = await Promise.all([
      http.get('/dashboard/summary'),
      http.get('/dorms'),
      http.get('/load', { params: { dormId: selectedDorm.value, minutes: 60 } }),
      http.get('/alerts', { params: { limit: 20 } }),
    ])
    summary.value = summaryRes.data
    dorms.value = dormsRes.data
    loadPoints.value = loadRes.data
    alerts.value = alertsRes.data
    error.value = ''
    await nextTick()
    renderChart()
  } catch (e: any) {
    error.value = e?.response?.data?.message || '网络异常，请检查后端是否启动'
  } finally {
    loading.value = false
  }
}

function renderChart() {
  if (!chartRef.value) return
  if (!chart) chart = init(chartRef.value)
  const points = loadPoints.value
  if (points.length === 0) {
    chart.clear()
    return
  }
  const peak = Math.max(...points.map((p: any) => p.p_w))
  const peakIndex = points.findIndex((p: any) => p.p_w === peak)
  const threshold = thresholdValue.value
  const yMax = Math.ceil(Math.max(peak * 1.18, threshold * 1.18, 100) / 100) * 100
  chart.setOption({
    grid: { left: 48, right: 72, top: 26, bottom: 30 },
    tooltip: { trigger: 'axis' },
    xAxis: {
      type: 'category',
      data: points.map((p: any) => timeWithSeconds(p.ts)),
      axisLabel: { color: '#8a99ad', fontSize: 11, hideOverlap: true },
      axisLine: { lineStyle: { color: '#e6edf6' } },
      axisTick: { show: false },
    },
    yAxis: {
      type: 'value',
      max: yMax,
      axisLabel: { color: '#8a99ad', fontSize: 11 },
      splitLine: { lineStyle: { color: '#eef2f7' } },
    },
    series: [
      {
        type: 'line',
        smooth: true,
        symbol: 'none',
        data: points.map((p: any) => p.p_w),
        lineStyle: { color: '#1d4ed8', width: 2.2 },
        areaStyle: { color: 'rgba(29,78,216,0.10)' },
        markLine: {
          silent: true,
          symbol: 'none',
          data: [{
            yAxis: threshold,
            label: { formatter: `安全阈值 ${threshold}W`, color: '#b45309', position: 'insideEndTop' },
            lineStyle: { color: '#d97706', type: 'dashed', width: 1.2 },
          }],
        },
        markPoint: {
          symbol: 'circle',
          symbolSize: 9,
          data: [{ coord: [peakIndex, peak], value: peak, itemStyle: { color: '#b91c1c' } }],
          label: { show: true, formatter: `${Math.round(peak)}W`, color: '#b91c1c', position: 'top', fontSize: 11, fontWeight: 600 },
        },
      },
    ],
  })
}

function selectDorm(id: number) {
  selectedDorm.value = id
  refresh()
}

async function injectTest() {
  injecting.value = true
  try {
    await http.post('/admin/test/inject', {
      dormId: injectDormId.value,
      scenario: injectScenario.value,
    })
    ElMessage.success('已注入合成数据，约 2–5 秒后生成事件签名')
    window.setTimeout(() => refresh(), 3000)
  } catch (e: any) {
    ElMessage.error(e?.response?.data?.message || '注入失败')
  } finally {
    injecting.value = false
  }
}

async function unlockSelected() {
  const dorm = selectedDormData.value
  if (!dorm) return
  let reason = ''
  try {
    const { value } = await ElMessageBox.prompt(
      `${dorm.room_no} 宿舍已锁定（${lockRemainingText(dorm.lock_until)}）。请填写解锁原因，操作会记入日志并通知学生。`,
      '管理员解锁',
      { confirmButtonText: '确认解锁', cancelButtonText: '取消', inputPlaceholder: '例如：现场核实为误判' },
    )
    reason = value || ''
  } catch {
    return
  }
  unlocking.value = true
  try {
    await http.post(`/manager/dorms/${dorm.id}/unlock`, { reason })
    ElMessage.success('已解锁，用电已恢复')
    await refresh()
  } catch (e: any) {
    ElMessage.error(e?.response?.data?.message || '解锁失败')
  } finally {
    unlocking.value = false
  }
}

function updateClock() {
  clock.value = new Date().toLocaleTimeString('zh-CN', { hour12: false })
}

onMounted(() => {
  updateClock()
  refresh()
  timer = window.setInterval(refresh, 3000)
  clockTimer = window.setInterval(updateClock, 1000)
  window.addEventListener('resize', resizeChart)
})

onUnmounted(() => {
  if (timer) window.clearInterval(timer)
  if (clockTimer) window.clearInterval(clockTimer)
  window.removeEventListener('resize', resizeChart)
  chart?.dispose()
})

function resizeChart() {
  chart?.resize()
}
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
  height: 52px;
  flex: none;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}
.page-head h1 {
  font-size: 24px;
  line-height: 32px;
  font-weight: 600;
  letter-spacing: -0.5px;
  display: flex;
  align-items: center;
  gap: 12px;
  margin: 0;
}
.page-head .meta {
  font-size: 12px;
  color: var(--muted);
  font-weight: 400;
  display: flex;
  align-items: center;
  gap: 8px;
}
.page-head .meta .sep {
  width: 1px;
  height: 12px;
  background: var(--line);
}
.test-inject {
  display: flex;
  align-items: center;
  gap: 6px;
}
.test-inject select {
  height: 32px;
  border: 1px solid #dfe9f8;
  border-radius: 8px;
  background-color: #fff;
  background-image: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 24 24' fill='none'%3E%3Cpath d='m6 9 6 6 6-6' stroke='%237d93ad' stroke-width='1.8' stroke-linecap='round' stroke-linejoin='round'/%3E%3C/svg%3E");
  background-repeat: no-repeat;
  background-position: right 7px center;
  background-size: 13px;
  appearance: none;
  color: #334b6b;
  font-size: 12px;
  padding: 0 26px 0 9px;
  cursor: pointer;
}
.test-inject {
  display: flex;
  align-items: center;
  gap: 6px;
}
.test-inject select {
  height: 32px;
  border: 1px solid #dfe9f8;
  border-radius: 8px;
  background-color: #fff;
  background-image: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 24 24' fill='none'%3E%3Cpath d='m6 9 6 6 6-6' stroke='%237d93ad' stroke-width='1.8' stroke-linecap='round' stroke-linejoin='round'/%3E%3C/svg%3E");
  background-repeat: no-repeat;
  background-position: right 7px center;
  background-size: 13px;
  appearance: none;
  color: #334b6b;
  font-size: 12px;
  padding: 0 26px 0 9px;
  cursor: pointer;
}
.head-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.readonly-tag {
  height: 26px;
  padding: 0 10px;
  display: inline-flex;
  align-items: center;
  border-radius: 999px;
  background: var(--info-soft);
  color: var(--info);
  font-size: 10.5px;
  font-weight: 500;
}
.readonly-tag {
  height: 26px;
  padding: 0 10px;
  display: inline-flex;
  align-items: center;
  border-radius: 999px;
  background: var(--info-soft);
  color: var(--info);
  font-size: 10.5px;
  font-weight: 500;
}
.run-id {
  font-size: 11.5px;
  color: var(--faint);
  font-family: Consolas, monospace;
  margin-right: 4px;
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
.btn.danger {
  background: var(--danger);
  border-color: transparent;
  color: #fff;
  box-shadow: 0 6px 16px rgba(185, 28, 28, 0.22);
}
.btn.warn {
  background: var(--warning);
  border-color: transparent;
  color: #fff;
}
.btn.sm {
  height: 30px;
  padding: 0 12px;
  font-size: 12px;
  border-radius: 8px;
}
.btn:disabled {
  opacity: 0.7;
  cursor: progress;
}
.ico {
  width: 16px;
  height: 16px;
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

.kpis {
  display: grid;
  grid-template-columns: repeat(6, minmax(0, 1fr));
  gap: 12px;
  flex: none;
}
.kpi {
  background: #fff;
  border: 1px solid rgba(20, 32, 51, 0.06);
  border-radius: var(--radius-lg);
  padding: 12px 16px;
  box-shadow: var(--shadow-1);
  min-width: 0;
}
.k-label {
  font-size: 12px;
  color: var(--muted);
  display: flex;
  align-items: center;
  gap: 6px;
}
.k-value {
  margin-top: 4px;
  font-size: 25px;
  line-height: 32px;
  font-weight: 600;
  letter-spacing: -0.4px;
}
.k-value small {
  font-size: 13px;
  font-weight: 500;
  color: var(--faint);
}
.trend {
  font-size: 11px;
  color: var(--faint);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.kpi.warn .k-value { color: var(--warning); }
.kpi.danger .k-value { color: var(--danger); }
.kpi.ok .k-value { color: var(--success); }
.dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  flex: none;
}
.dot.ok { background: var(--success); }
.dot.warn { background: #d97706; }
.dot.danger { background: var(--danger); }
.dot.info { background: var(--info); }

.grid {
  flex: 1;
  min-height: 0;
  display: grid;
  grid-template-columns: 236px minmax(0, 1fr) 322px;
  gap: 16px;
}
.card {
  background: #fff;
  border: 1px solid rgba(20, 32, 51, 0.06);
  border-radius: var(--radius-xl);
  box-shadow: var(--shadow-2);
}

/* 左栏 */
.dorms {
  display: flex;
  flex-direction: column;
  overflow: hidden;
}
.dorms .head {
  padding: 16px 16px 12px;
  flex: none;
}
.section-title {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.section-title h3 {
  margin: 0;
  font-size: 14px;
  font-weight: 600;
}
.section-title .count {
  font-size: 12px;
  color: var(--muted);
}
.filter {
  display: flex;
  gap: 4px;
  margin-top: 10px;
  background: #f2f5f9;
  border-radius: 8px;
  padding: 3px;
}
.filter button {
  flex: 1;
  text-align: center;
  font-size: 11.5px;
  color: var(--muted);
  padding: 4px 0;
  border-radius: 6px;
  border: 0;
  background: transparent;
  cursor: pointer;
}
.filter button.on {
  background: #fff;
  color: var(--ink);
  font-weight: 600;
  box-shadow: var(--shadow-1);
}
.dorm-list {
  flex: 1;
  overflow-y: auto;
  padding: 2px 8px 10px;
}
.dorm {
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 7px 8px;
  border-radius: 10px;
  position: relative;
  width: 100%;
  border: 0;
  background: transparent;
  text-align: left;
  cursor: pointer;
}
.dorm:hover {
  background: #f8fafc;
}
.dorm .info {
  flex: 1;
  min-width: 0;
}
.dorm .id {
  font-size: 13px;
  font-weight: 600;
  letter-spacing: 0.2px;
}
.dorm .st {
  font-size: 10.5px;
  color: var(--faint);
  margin-top: 1px;
}
.dorm .st.ok { color: var(--success); }
.dorm .st.warn { color: var(--warning); }
.dorm .st.danger { color: var(--danger); }
.dorm .st.info { color: var(--info); }
.dorm .w {
  margin-left: auto;
  font-size: 12px;
  color: var(--ink-2);
  font-weight: 500;
}
.dorm .w i {
  font-style: normal;
  font-size: 9.5px;
  color: var(--faint);
  margin-left: 1px;
}
.dorm.active {
  background: var(--danger-soft);
  box-shadow: inset 2px 0 0 var(--danger);
}
.dorm.active .id { color: var(--danger); }
.dorm.active .w { color: var(--danger); font-weight: 700; }
.lock-mini {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  font-size: 10px;
  color: var(--info);
  background: var(--info-soft);
  border-radius: 5px;
  padding: 1px 5px;
}
.lock-mini svg {
  width: 9px;
  height: 9px;
}

/* 中栏 */
.center {
  display: flex;
  flex-direction: column;
  gap: 16px;
  min-width: 0;
}
.chart-card {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  padding: 18px 20px 12px;
}
.chart-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
}
.chart-head .t {
  font-size: 15px;
  font-weight: 600;
  display: flex;
  align-items: center;
  gap: 9px;
}
.chip {
  display: inline-flex;
  align-items: center;
  height: 22px;
  padding: 0 9px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 500;
}
.chip.danger { color: var(--danger); background: var(--danger-soft); }
.chip.warn { color: var(--warning); background: var(--warning-soft); }
.chip.info { color: var(--info); background: var(--info-soft); }
.chip.ok { color: var(--success); background: var(--success-soft); }
.chart-facts {
  display: flex;
  gap: 22px;
  margin-top: 8px;
  flex-wrap: wrap;
}
.fact .fl {
  font-size: 11px;
  color: var(--faint);
}
.fact .fv {
  font-size: 15px;
  font-weight: 600;
  margin-top: 1px;
}
.fact .fv small {
  font-size: 10px;
  color: var(--faint);
  font-weight: 400;
  margin-left: 2px;
}
.chart-side {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 8px;
}
.recovery-pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 26px;
  padding: 0 10px;
  border-radius: 99px;
  background: var(--accent-soft);
  color: var(--accent);
  font-size: 11.5px;
  font-weight: 500;
}
.recovery-pill.lock {
  background: var(--info-soft);
  color: var(--info);
}
.recovery-pill .mini-dot {
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: currentColor;
}
.recovery-pill .bar {
  width: 52px;
  height: 4px;
  border-radius: 9px;
  background: rgba(29, 78, 216, 0.18);
  overflow: hidden;
}
.recovery-pill .bar i {
  display: block;
  height: 100%;
  background: var(--accent);
  border-radius: 9px;
  transition: width 0.3s linear;
}
.side-note {
  font-size: 11px;
  color: var(--faint);
}
.chart-body {
  flex: 1;
  min-height: 0;
  margin-top: 4px;
  position: relative;
}
.chart {
  width: 100%;
  height: 100%;
  min-height: 200px;
}
.chart-empty {
  position: absolute;
  inset: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 10px;
  background: #fff;
  border: 1px dashed #dbe4ee;
  border-radius: var(--radius-md);
  color: var(--muted);
  font-size: 13px;
}
.chart-foot {
  flex: none;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-top: 10px;
  border-top: 1px solid var(--line-soft);
  font-size: 11.5px;
  color: var(--faint);
  gap: 10px;
  flex-wrap: wrap;
}
.chart-foot .legend {
  display: flex;
  gap: 18px;
}
.chart-foot .legend i {
  display: inline-block;
  width: 9px;
  height: 3px;
  border-radius: 2px;
  margin-right: 5px;
  vertical-align: middle;
}

/* 闭环 */
.flow {
  flex: none;
  padding: 16px 20px 18px;
}
.flow-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.flow-head h3 {
  margin: 0;
  font-size: 14px;
  font-weight: 600;
}
.flow-head span {
  font-size: 11.5px;
  color: var(--faint);
}
.flow-track {
  margin-top: 18px;
  display: flex;
  align-items: flex-start;
}
.step {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  position: relative;
}
.step + .step::before {
  content: '';
  position: absolute;
  top: 17px;
  right: 50%;
  width: 100%;
  height: 1.5px;
  background: var(--line);
}
.step.done + .step::before {
  background: linear-gradient(90deg, #86c8a0, #b9d9c5);
}
.step .circle {
  width: 34px;
  height: 34px;
  border-radius: 50%;
  background: #fff;
  z-index: 1;
  display: grid;
  place-items: center;
  border: 1.5px solid var(--line);
  color: var(--faint);
}
.step .circle svg {
  width: 16px;
  height: 16px;
}
.step.done .circle {
  background: var(--success-soft);
  border-color: #9fceb0;
  color: var(--success);
}
.step.now .circle {
  background: var(--accent);
  border-color: var(--accent);
  color: #fff;
  box-shadow: 0 0 0 4px rgba(29, 78, 216, 0.13);
}
.step .name {
  margin-top: 8px;
  font-size: 12px;
  font-weight: 500;
  color: var(--ink-2);
}
.step .time {
  font-size: 10.5px;
  color: var(--faint);
  margin-top: 1px;
}
.step.now .name {
  color: var(--accent);
}

/* 右栏 */
.right {
  display: flex;
  flex-direction: column;
  gap: 16px;
  min-height: 0;
}
.alerts-card {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}
.alerts-head {
  padding: 16px 18px 12px;
  flex: none;
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.alerts-head h3 {
  margin: 0;
  font-size: 14px;
  font-weight: 600;
  display: flex;
  align-items: center;
  gap: 7px;
}
.alerts-head .cnt {
  font-size: 11px;
  font-weight: 500;
  color: var(--danger);
  background: var(--danger-soft);
  border-radius: 99px;
  padding: 1px 7px;
}
.link {
  font-size: 11.5px;
  color: var(--accent);
  background: transparent;
  border: 0;
  cursor: pointer;
}
.alert-list {
  flex: 1;
  overflow-y: auto;
  padding: 0 12px 8px;
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.alert-item {
  cursor: pointer;
  border: 1px solid var(--line-soft);
  border-radius: 12px;
  padding: 12px;
  background: #fff;
}
.alert-item.hot {
  background: #fffbfb;
  border-color: #f3cfcf;
}
.a-top {
  display: flex;
  align-items: center;
  gap: 8px;
}
.a-tag {
  font-size: 10.5px;
  font-weight: 600;
  padding: 1px 6px;
  border-radius: 5px;
}
.a-tag.d { color: var(--danger); background: var(--danger-soft); }
.a-tag.w { color: var(--warning); background: var(--warning-soft); }
.a-tag.i { color: var(--info); background: var(--info-soft); }
.a-title {
  font-size: 12.5px;
  font-weight: 600;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.a-time {
  margin-left: auto;
  font-size: 10.5px;
  color: var(--faint);
  flex: none;
}
.a-desc {
  font-size: 11.5px;
  color: var(--muted);
  margin-top: 6px;
  line-height: 1.55;
}
.a-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 8px;
  gap: 8px;
}
.a-foot .who2 {
  font-size: 10.5px;
  color: var(--faint);
}
.a-foot .act {
  border: 0;
  background: transparent;
  padding: 0;
  font-family: inherit;
  cursor: pointer;
  font-size: 11px;
  color: var(--accent);
  font-weight: 500;
  white-space: nowrap;
}
.alert-stat {
  flex: none;
  margin: 2px 12px 10px;
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 7px;
}
.alert-stat div {
  background: #f8fafc;
  border: 1px solid #eef2f7;
  border-radius: 9px;
  padding: 7px 9px;
  font-size: 10px;
  color: var(--faint);
}
.alert-stat b {
  display: block;
  font-size: 14px;
  line-height: 18px;
  color: var(--ink);
  font-weight: 600;
  margin-top: 1px;
}

.todo-card {
  flex: none;
  padding: 14px 16px;
}
.todo-card .tr {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-top: 10px;
  width: 100%;
  border: 0;
  background: transparent;
  text-align: left;
  cursor: pointer;
}
.todo-card .tr .ic {
  width: 28px;
  height: 28px;
  border-radius: 8px;
  display: grid;
  place-items: center;
  background: var(--warning-soft);
  color: var(--warning);
  flex: none;
}
.todo-card .tr .ic.info {
  background: var(--info-soft);
  color: var(--info);
}
.todo-card .tr .ic svg {
  width: 14px;
  height: 14px;
}
.todo-card .tr .tx {
  font-size: 12px;
  line-height: 1.4;
}
.todo-card .tr .tx b {
  font-weight: 600;
}
.todo-card .tr .tx .sub {
  font-size: 11px;
  color: var(--muted);
}
.todo-card .tr .tm {
  margin-left: auto;
  font-size: 10.5px;
  color: var(--faint);
  white-space: nowrap;
}
.empty {
  color: var(--muted);
  font-size: 12px;
  padding: 18px 6px;
  text-align: center;
}
.empty.small {
  padding: 10px 0;
}

@media (max-width: 1280px) {
  .grid {
    grid-template-columns: 210px minmax(0, 1fr) 290px;
  }
  .kpis {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}
@media (max-width: 1100px) {
  .content {
    padding: 16px 20px 20px;
  }
  .grid {
    grid-template-columns: 210px minmax(0, 1fr);
    align-items: start;
  }
  .right {
    grid-column: 1 / -1;
    flex-direction: row;
  }
  .alerts-card {
    flex: 2;
  }
  .todo-card {
    flex: 1;
  }
  .dorms {
    max-height: 470px;
    position: sticky;
    top: 12px;
  }
  .chart-card {
    min-height: 420px;
  }
}
@media (max-width: 860px) {
  .grid {
    grid-template-columns: 1fr;
  }
  .right {
    flex-direction: column;
  }
  .dorms {
    position: static;
    max-height: 300px;
  }
  .page-head h1 {
    font-size: 20px;
  }
  .test-inject {
  display: flex;
  align-items: center;
  gap: 6px;
}
.test-inject select {
  height: 32px;
  border: 1px solid #dfe9f8;
  border-radius: 8px;
  background-color: #fff;
  background-image: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 24 24' fill='none'%3E%3Cpath d='m6 9 6 6 6-6' stroke='%237d93ad' stroke-width='1.8' stroke-linecap='round' stroke-linejoin='round'/%3E%3C/svg%3E");
  background-repeat: no-repeat;
  background-position: right 7px center;
  background-size: 13px;
  appearance: none;
  color: #334b6b;
  font-size: 12px;
  padding: 0 26px 0 9px;
  cursor: pointer;
}
.test-inject {
  display: flex;
  align-items: center;
  gap: 6px;
}
.test-inject select {
  height: 32px;
  border: 1px solid #dfe9f8;
  border-radius: 8px;
  background-color: #fff;
  background-image: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 24 24' fill='none'%3E%3Cpath d='m6 9 6 6 6-6' stroke='%237d93ad' stroke-width='1.8' stroke-linecap='round' stroke-linejoin='round'/%3E%3C/svg%3E");
  background-repeat: no-repeat;
  background-position: right 7px center;
  background-size: 13px;
  appearance: none;
  color: #334b6b;
  font-size: 12px;
  padding: 0 26px 0 9px;
  cursor: pointer;
}
.head-actions {
    width: 100%;
  }
  .kpis {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .flow-track {
    flex-wrap: wrap;
    gap: 12px;
  }
  .step {
    flex: 0 0 30%;
  }
  .step + .step::before {
    display: none;
  }
}
</style>
