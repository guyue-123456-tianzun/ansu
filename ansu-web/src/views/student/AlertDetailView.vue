<template>
  <div class="page">
    <header class="topbar">
      <button class="back" @click="router.back()">← 返回</button>
      <strong>告警证据</strong>
      <span class="spacer" />
    </header>

    <div v-if="error" class="state-banner error" role="alert">
      <span>证据加载失败：{{ error }}</span>
      <el-button size="small" @click="load">重试</el-button>
    </div>
    <div v-else-if="!detail" class="loading">加载中…</div>

    <template v-else>
      <section class="status-card" :class="detail.alert.status">
        <div class="status-row">
          <span class="tag">{{ alertLevelText(detail.alert.level) }}</span>
          <span class="room">{{ detail.alert.room_no }} 宿舍</span>
          <span class="state">{{ alertStatusText(detail.alert.status) }}</span>
        </div>
        <div class="big">{{ detail.alert.trigger_value }}<span>W</span></div>
        <div class="sub">阈值 {{ detail.alert.threshold }}W · {{ shortTime(detail.alert.created_at) }}</div>
      </section>

      <div v-if="recoveryActive" class="recovery-banner" role="status" aria-live="polite">
        <div class="recovery-head">
          <strong>{{ recoveryRemaining > 0 ? `已撤除，${recoveryRemaining} 秒后恢复用电` : '正在确认恢复…' }}</strong>
          <span class="recovery-note">恢复后不撤销本次违规与扣分</span>
        </div>
        <div class="recovery-track"><span :style="{ width: progress + '%' }" /></div>
      </div>
      <div v-else-if="justRecovered" class="recovery-banner done" role="status">
        <div class="recovery-head">
          <strong>已恢复用电</strong>
          <span class="recovery-note">本次违规与扣分仍保留，可用安全学习或申诉处理</span>
        </div>
      </div>

      <section class="card">
        <div class="card-title">证据曲线</div>
        <div class="chart-wrap">
          <div ref="chartRef" class="chart" />
          <div v-if="!detail.evidence?.points?.length" class="chart-empty" role="status">
            暂无证据曲线数据
          </div>
        </div>
        <div class="evidence-line">
          PF 0.998 · 阶跃 780W · 持续 5.0s · 规则 resistive_ge_cutoff_for_3s
        </div>
      </section>

      <section class="card">
        <div class="card-title">三段式解释</div>
        <div class="explain">
          <div class="explain-item">
            <span class="label">发生了什么</span>
            <p>{{ detail.explain.what }}</p>
          </div>
          <div class="explain-item">
            <span class="label">为什么判定</span>
            <p>{{ detail.explain.why }}</p>
          </div>
          <div class="explain-item">
            <span class="label">现在可以做什么</span>
            <p>{{ detail.explain.action }}</p>
          </div>
        </div>
      </section>

      <section class="card">
        <div class="card-title">处置时间线</div>
        <div v-for="item in detail.alert.timeline" :key="item.event" class="timeline-row">
          <span class="dot" />
          <span class="time">{{ shortTime(item.at) }}</span>
          <span>{{ item.event }}</span>
        </div>
      </section>

      <div class="actions">
        <el-button :loading="removing" @click="removeDevice">已撤除</el-button>
        <el-button type="primary" @click="appealVisible = true">提交申诉</el-button>
        <el-button @click="goLearn">安全学习</el-button>
      </div>

      <el-dialog v-model="appealVisible" title="提交申诉" width="92%">
        <el-form label-position="top">
          <el-form-item label="原因">
            <el-select v-model="appealReason" style="width: 100%">
              <el-option label="误判" value="misjudge" />
              <el-option label="设备故障" value="device_fault" />
              <el-option label="特殊情况" value="special" />
            </el-select>
          </el-form-item>
          <el-form-item label="说明">
            <el-input v-model="appealText" type="textarea" :rows="4" placeholder="例如：这是台式机电源，不是热得快" />
          </el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="appealVisible = false">取消</el-button>
          <el-button type="primary" :loading="appealing" @click="submitAppeal">提交</el-button>
        </template>
      </el-dialog>
    </template>
  </div>
</template>

<script setup lang="ts">
import { nextTick, onMounted, onUnmounted, ref, computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElDialog, ElForm, ElFormItem, ElInput, ElOption, ElSelect } from 'element-plus'
import { ElMessage } from '../../utils/feedback'
import { init, type EChartsType } from '../../utils/echarts'
import http from '../../api/http'
import { alertLevelText, alertStatusText } from '../../utils/labels'

const route = useRoute()
const router = useRouter()
const detail = ref<any>(null)
const error = ref('')
const removing = ref(false)
const appealing = ref(false)
const appealVisible = ref(false)
const appealReason = ref('misjudge')
const appealText = ref('')
const chartRef = ref<HTMLDivElement | null>(null)
let chart: EChartsType | null = null

const recoverTotal = ref(30)
const recoveryRemaining = ref(0)
const justRecovered = ref(false)
let tickTimer: number | undefined
let reloadTimer: number | undefined

const recoveryActive = computed(() => detail.value?.dorm_status === 'cut_off' && !!detail.value?.recovery)
const progress = computed(() => {
  if (!recoveryActive.value) return 0
  const done = recoverTotal.value - recoveryRemaining.value
  return Math.min(100, Math.max(0, Math.round((done / recoverTotal.value) * 100)))
})

function stopTimers() {
  if (tickTimer) window.clearInterval(tickTimer)
  if (reloadTimer) window.clearTimeout(reloadTimer)
  tickTimer = undefined
  reloadTimer = undefined
}

/** 用服务端给的 recover_at 起本地倒计时，到 0 后再拉一次接口确认恢复。 */
function startCountdown(recovery: any) {
  if (!recovery?.recover_at) {
    stopTimers()
    recoveryRemaining.value = 0
    return
  }
  const deadline = new Date(recovery.recover_at).getTime()
  const startedAt = recovery.started_at ? new Date(recovery.started_at).getTime() : deadline - 30000
  recoverTotal.value = Math.max(1, Math.round((deadline - startedAt) / 1000))
  stopTimers()
  const update = () => {
    const left = Math.max(0, Math.ceil((deadline - Date.now()) / 1000))
    recoveryRemaining.value = left
    if (left === 0) {
      if (tickTimer) window.clearInterval(tickTimer)
      tickTimer = undefined
      reloadTimer = window.setTimeout(async () => {
        await load()
        if (detail.value?.dorm_status !== 'cut_off') {
          justRecovered.value = true
          window.setTimeout(() => { justRecovered.value = false }, 6000)
        }
      }, 1600)
    }
  }
  update()
  tickTimer = window.setInterval(update, 250)
}

function shortTime(value?: string) {
  if (!value) return ''
  const date = new Date(value)
  return Number.isNaN(date.getTime()) ? value : date.toLocaleTimeString('zh-CN', { hour12: false })
}

async function load() {
  try {
    const res: any = await http.get(`/student/alerts/${route.params.id}`)
    detail.value = res.data
    error.value = ''
    startCountdown(res.data.recovery)
    await nextTick()
    renderChart()
  } catch (e: any) {
    error.value = e?.response?.data?.message || '网络异常，请检查后端是否启动'
    console.error(e)
  }
}

function renderChart() {
  if (!chartRef.value) return
  if (!chart) chart = init(chartRef.value)
  const points = detail.value?.evidence?.points || []
  if (points.length === 0) {
    chart.clear()
    return
  }
  chart.setOption({
    grid: { left: 40, right: 64, top: 16, bottom: 28 },
    tooltip: { trigger: 'axis' },
    xAxis: {
      type: 'category',
      data: points.map((p: any) => shortTime(p.ts)),
      axisLabel: { color: 'var(--muted)', fontSize: 10 },
    },
    yAxis: {
      type: 'value',
      name: 'W',
      axisLabel: { color: 'var(--muted)' },
      splitLine: { lineStyle: { color: '#eef3f8' } },
    },
    series: [
      {
        type: 'line',
        smooth: true,
        symbol: 'circle',
        symbolSize: 4,
        data: points.map((p: any) => p.p_w),
        lineStyle: { color: '#ef4444', width: 2 },
        areaStyle: { color: 'rgba(239,68,68,0.12)' },
        markLine: {
          silent: true,
          symbol: 'none',
          data: [{ yAxis: detail.value?.alert?.threshold || 500, label: { formatter: (detail.value?.alert?.threshold || 500) + 'W', color: '#b45309', position: 'insideEndTop' }, lineStyle: { color: '#f59e0b' } }],
        },
      },
    ],
  })
}

async function removeDevice() {
  removing.value = true
  try {
    const res: any = await http.post(`/student/alerts/${route.params.id}/respond`, { action: 'removed' })
    if (res.data?.recover_at) {
      // 分闸后的撤除：用倒计时横幅替代 toast，避免两条提示叠在一起
      detail.value.recovery = {
        alert_id: Number(route.params.id),
        started_at: new Date().toISOString(),
        recover_at: res.data.recover_at,
        remaining_s: res.data.recover_in_s,
      }
      detail.value.dorm_status = 'cut_off'
      startCountdown(detail.value.recovery)
    } else {
      ElMessage.success(res.data?.message || '已撤除')
      setTimeout(load, 800)
    }
  } catch (error: any) {
    ElMessage.error(error?.response?.data?.message || '操作失败')
  } finally {
    removing.value = false
  }
}

async function submitAppeal() {
  if (!appealText.value.trim()) {
    ElMessage.warning('请填写申诉说明')
    return
  }
  appealing.value = true
  try {
    await http.post('/student/appeals', {
      alertId: Number(route.params.id),
      reasonType: appealReason.value,
      statement: appealText.value.trim(),
    })
    ElMessage.success('申诉已提交，等待宿管复核')
    appealVisible.value = false
    await load()
  } catch (error: any) {
    ElMessage.error(error?.response?.data?.message || '提交失败')
  } finally {
    appealing.value = false
  }
}

function goLearn() {
  router.push(`/m/learning/${route.params.id}`)
}

onMounted(load)
onUnmounted(() => {
  stopTimers()
  chart?.dispose()
})
</script>

<style scoped>
.page {
  width: 100%;
  max-width: none;
  margin: 0;
  min-height: 100%;
  padding: 16px;
}
.explain p,
.card p {
  max-width: 68ch;
}
@media (min-width: 900px) {
  .page { padding: 24px 32px; }
}
.topbar {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 14px;
}
.back {
  border: 0;
  background: #fff;
  border-radius: 10px;
  padding: 8px 10px;
  color: var(--navy);
}
.spacer { flex: 1; }
.loading {
  padding: 40px 0;
  text-align: center;
  color: var(--muted);
}
.state-banner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 12px;
  padding: 10px 12px;
  border-radius: var(--radius-md);
  font-size: var(--text-sm);
}
.state-banner.error {
  background: var(--danger-soft);
  color: #8f1111;
  border: 1px solid #f5c2c2;
}
.state-banner :deep(.el-button) { min-height: 40px; }
.status-card {
  background: var(--navy);
  color: #fff;
  border-radius: 18px;
  padding: 18px;
}
.status-card.warned { background: #7c3a0b; }
.status-card.cut_off { background: #7f1d1d; }
.status-row {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
}
.recovery-banner {
  margin-top: 14px;
  background: #f0f9ff;
  border: 1px solid #bae6fd;
  border-radius: 14px;
  padding: 14px 16px;
}
.recovery-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}
.recovery-head strong {
  font-size: 14px;
  color: #075985;
}
.recovery-note {
  font-size: 12px;
  color: #475569;
}
.recovery-track {
  margin-top: 10px;
  height: 6px;
  border-radius: 999px;
  background: #e0f2fe;
  overflow: hidden;
}
.recovery-track span {
  display: block;
  height: 100%;
  background: #0284c7;
  transition: width 0.25s linear;
}
.recovery-banner.done {
  background: #f0fdf4;
  border-color: #bbf7d0;
}
.recovery-banner.done strong {
  color: #15803d;
}
.tag {
  padding: 2px 7px;
  border-radius: 6px;
  background: rgba(255, 255, 255, 0.16);
  font-size: 11px;
}
.state { margin-left: auto; opacity: 0.8; }
.big {
  margin-top: 12px;
  font-size: 40px;
  font-weight: 700;
}
.big span {
  font-size: 15px;
  margin-left: 4px;
  opacity: 0.75;
}
.sub {
  margin-top: 4px;
  font-size: 12px;
  opacity: 0.75;
}
.card {
  margin-top: 14px;
  background: #fff;
  border-radius: 16px;
  padding: 16px;
  box-shadow: 0 8px 24px rgba(11, 37, 69, 0.06);
}
.card-title {
  font-size: 14px;
  font-weight: 700;
  margin-bottom: 10px;
}
.chart-wrap {
  position: relative;
  height: 190px;
}
.chart {
  height: 100%;
}
.chart-empty {
  position: absolute;
  inset: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #fff;
  border: 1px dashed #dbe4ee;
  border-radius: var(--radius-md);
  color: var(--muted);
  font-size: 13px;
}
.evidence-line {
  margin-top: 8px;
  font-size: 12px;
  color: var(--muted);
  line-height: 1.5;
}
.explain {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.label {
  font-size: 11px;
  color: var(--accent-strong);
  font-weight: 700;
}
.explain p {
  margin: 4px 0 0;
  font-size: 13px;
  line-height: 1.7;
  color: var(--ink-2);
}
.timeline-row {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 6px 0;
  font-size: 13px;
  color: var(--ink-2);
}
.timeline-row .dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: var(--accent-2);
}
.timeline-row .time {
  width: 58px;
  color: var(--muted);
  font-size: 12px;
}
.actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 16px;
}
.actions :deep(.el-button) {
  min-height: 40px;
}
</style>
