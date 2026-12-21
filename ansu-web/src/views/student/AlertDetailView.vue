<template>
  <div class="m-page">
    <header class="m-appbar">
      <button class="icon" aria-label="返回" @click="router.back()">
        <svg viewBox="0 0 24 24" fill="none"><path d="M14.5 5.5 8 12l6.5 6.5" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round" /></svg>
      </button>
      <div class="m-title">告警详情</div>
      <span class="icon ghost" />
    </header>

    <div v-if="error" class="state-banner" role="alert">
      <span>证据加载失败：{{ error }}</span>
      <button class="retry" @click="load">重试</button>
    </div>
    <div v-else-if="!detail" class="loading">加载中…</div>

    <div v-else class="m-scroll" tabindex="0" aria-label="告警详情内容">
      <!-- 摘要 -->
      <section class="summary" :class="detail.alert.status">
        <div class="top">
          <span class="chip" :class="statusChipClass"><span class="chip-dot" />{{ statusText }}</span>
          <span class="chip info small">{{ alertTypeText(detail.alert.type) }}负载</span>
          <span class="evt">{{ eventId }}</span>
        </div>
        <h2>{{ detail.alert.room_no }} 宿舍 · 疑似{{ alertTypeText(detail.alert.type) }}负载</h2>
        <div class="meta">{{ fullTime(detail.alert.created_at) }} · 1 号楼 · 智能电表 {{ detail.alert.room_no }}-01</div>

        <div class="facts">
          <div class="f"><div class="k">峰值功率</div><div class="v d num">{{ Math.round(detail.alert.trigger_value) }}<small>W</small></div></div>
          <div class="f"><div class="k">安全阈值</div><div class="v num">{{ Math.round(detail.alert.threshold) }}<small>W</small></div></div>
          <div class="f"><div class="k">响应时长</div><div class="v num">{{ responseText }}<small v-if="responseText !== '立即'">s</small></div></div>
          <div class="f"><div class="k">信用影响</div><div class="v penalty num">{{ penalty }}<small>分</small></div></div>
        </div>

        <div v-if="warningRemediation" class="recover hold">
          <div class="r"><b>已记录用电警告，本次未分闸</b><span class="t">完成安全学习后消除</span></div>
        </div>
        <div v-else-if="requiresRemediation" class="recover hold">
          <div class="r"><b>已分闸，需完成安全学习或申诉后恢复</b><span class="t">不会自动恢复</span></div>
        </div>
        <div v-else-if="recoveryActive" class="recover">
          <div class="r">
            <svg width="12" height="12" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="8.5" stroke="currentColor" stroke-width="1.8" /><path d="M12 7.5V12l3 2" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" /></svg>
            危险负载已撤除，<b>{{ recoveryRemaining > 0 ? `${recoveryRemaining} 秒后自动恢复供电` : '正在确认恢复' }}</b>
            <span class="t num">{{ countdownText }}</span>
          </div>
          <div class="bar"><i :style="{ width: progress + '%' }" /></div>
        </div>
        <div v-else-if="justRecovered" class="recover done">
          <div class="r"><b>已恢复供电</b><span class="t">扣分保留</span></div>
        </div>
      </section>

      <!-- 证据 -->
      <section class="ev-card">
        <div class="ev-h">
          <h3>功率证据 · 最近 60 分钟</h3>
          <span class="chip warn small">已固化 {{ detail.evidence?.points?.length || 0 }} 条</span>
        </div>
        <div class="chart-wrap">
          <div ref="chartRef" class="chart" />
          <div v-if="!detail.evidence?.points?.length" class="chart-empty" role="status">暂无证据曲线数据</div>
        </div>
        <div class="ev-foot">
          <span><i class="dot-line red" />实测功率</span>
          <span><i class="dot-line amber" />阈值 {{ Math.round(detail.alert.threshold) }}W</span>
          <span class="right">峰值 {{ Math.round(detail.alert.trigger_value) }}W · 超阈 {{ overValue }}W</span>
        </div>
      </section>

      <!-- 事件签名 -->
      <section v-if="detail.signature" class="sig-card">
        <div class="ev-h">
          <h3>事件签名 · 电表标量</h3>
          <span class="chip small" :class="signatureMeta.tone">{{ signatureMeta.label }}</span>
        </div>
        <div class="sig-grid">
          <div><span>新增负荷</span><b class="num">+{{ Math.round(detail.signature.delta_p_w) }}<small>W</small></b></div>
          <div><span>功率因数 PF</span><b class="num">{{ Number(detail.signature.pf).toFixed(3) }}</b></div>
          <div><span>持续时间</span><b class="num">{{ Number(detail.signature.duration_s).toFixed(1) }}<small>s</small></b></div>
          <div><span>同签名累计</span><b class="num">{{ Math.round(detail.signature.cumulative_w || 0) }}<small>W</small></b></div>
        </div>
        <p class="sig-note">{{ detail.waveform ? '以上为电表标量；下方波形 / V-I 为合成演示数据（不参与判定）。' : '当前接入的是电表标量签名（ΔP / PF / 持续时间）；THD、涌流、V-I 轨迹需要波形采集，暂未纳入。' }}</p>
      </section>

      <!-- 波形 / V-I（合成演示） -->
      <section v-if="detail.waveform" class="sig-card">
        <div class="ev-h">
          <h3>波形 / V-I 特征</h3>
          <span class="chip warn small">合成演示</span>
        </div>
        <div class="sig-grid">
          <div><span>电流 THD</span><b class="num">{{ wfFmt(wfFeatures.thd_i_pct) }}<small>%</small></b></div>
          <div><span>3/5/7 次谐波</span><b class="num">{{ wfFmt(wfFeatures.h3_pct) }} / {{ wfFmt(wfFeatures.h5_pct) }} / {{ wfFmt(wfFeatures.h7_pct) }}<small>%</small></b></div>
          <div><span>启动涌流</span><b class="num">{{ wfFmt(wfFeatures.inrush_x) }}<small>×</small></b></div>
          <div><span>波峰系数</span><b class="num">{{ wfFmt(wfFeatures.crest) }}</b></div>
        </div>
        <div v-if="viPoints" class="vi-box">
          <svg viewBox="0 0 120 120" role="img" aria-label="合成 V-I 轨迹">
            <line x1="0" y1="60" x2="120" y2="60" class="vi-axis" />
            <line x1="60" y1="0" x2="60" y2="120" class="vi-axis" />
            <polyline :points="viPoints" class="vi-line" />
          </svg>
          <p class="sig-note">V-I 轨迹：{{ wfFeatures.vi_shape }}<br />波形类型：{{ wfFeatures.waveform_type }}</p>
        </div>
        <p class="sig-note">合成演示数据（{{ detail.waveform.sample_rate_hz }} Hz 模拟波形计算），不参与告警判定；接入真实采集前端后替换为实测波形。</p>
      </section>

      <!-- 判定说明 -->
      <section class="explain">
        <div class="eh">
          <h3>判定说明</h3>
          <span class="eh-right">
            <span class="gen-chip" :class="detail.explain?.gen_by === 'llm' ? 'llm' : 'tmpl'">
              {{ detail.explain?.gen_by === 'llm' ? 'AI 生成' : '模板' }}
            </span>
            基于 {{ detail.evidence?.points?.length || 0 }} 条证据 · 可申诉
          </span>
        </div>

        <div class="step hot">
          <div class="n">1</div>
          <div class="body">
            <b>发生了什么</b>
            <p>{{ detail.explain.what }}</p>
          </div>
        </div>

        <div class="step">
          <div class="n">2</div>
          <div class="body">
            <b>为什么判定为{{ alertTypeText(detail.alert.type) }}负载</b>
            <div class="bullets">
              <span v-for="line in whyBullets" :key="line">{{ line }}</span>
            </div>
          </div>
        </div>

        <div class="step">
          <div class="n">3</div>
          <div class="body">
            <b>现在可以做什么</b>
            <p>{{ detail.explain.action }}</p>
          </div>
        </div>

        <div class="timeline">
          <span v-for="item in detail.alert.timeline" :key="item.event" class="tl-item">
            <i />{{ item.event }} · {{ shortTime(item.at) }}
          </span>
        </div>
      </section>
    </div>

    <!-- 底部操作 -->
    <div v-if="detail" class="bottom">
      <button class="btn" :disabled="removing" @click="removeDevice">
        <svg viewBox="0 0 24 24" fill="none"><path d="M12 3 4.8 7.2v5.1c0 4.2 2.9 7.2 7.2 8.7 4.3-1.5 7.2-4.5 7.2-8.7V7.2L12 3Z" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" /><path d="m9 12 2 2 4-4" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" /></svg>
        {{ removing ? '处理中…' : '已撤除' }}
      </button>
      <button class="btn" @click="goLearn">
        <svg viewBox="0 0 24 24" fill="none"><path d="M4 6.5A2.5 2.5 0 0 1 6.5 4H19v16H6.5A2.5 2.5 0 0 1 4 17.5V6.5Z" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" /><path d="M8 9h7M8 12.5h5" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" /></svg>
        安全学习
      </button>
      <button class="btn primary" @click="appealVisible = true">
        <svg viewBox="0 0 24 24" fill="none"><path d="M5 4h14v16H5z" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" /><path d="M8.5 9.5h7M8.5 13.5h4.5" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" /></svg>
        提交申诉
      </button>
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
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onMounted, onUnmounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElDialog, ElForm, ElFormItem, ElInput, ElOption, ElSelect } from 'element-plus'
import { ElMessage } from '../../utils/feedback'
import { init, type EChartsType } from '../../utils/echarts'
import http from '../../api/http'
import { alertStatusText, alertTypeText } from '../../utils/labels'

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

const warningRemediation = computed(() => detail.value?.dorm_status === 'warned' && detail.value?.alert?.tier === 'warning')
const requiresRemediation = computed(() => detail.value?.dorm_status === 'cut_off' && !!detail.value?.restore_mode)
const responseText = computed(() => detail.value?.alert?.tier === 'severe' ? '立即' : '5.0')
const recoveryActive = computed(() => detail.value?.dorm_status === 'cut_off' && !!detail.value?.recovery)
const progress = computed(() => {
  if (!recoveryActive.value) return 0
  const done = recoverTotal.value - recoveryRemaining.value
  return Math.min(100, Math.max(0, Math.round((done / recoverTotal.value) * 100)))
})
const countdownText = computed(() => `00:${String(recoveryRemaining.value).padStart(2, '0')}`)

const signatureMeta = computed(() => {
  const type = detail.value?.signature?.signature
  if (type === 'resistive_like') return { label: '阻性负荷', tone: 'warn' }
  if (type === 'pc_like') return { label: '电脑 / 开关电源', tone: 'ok' }
  if (type === 'motor_like') return { label: '电机类', tone: 'info' }
  return { label: '未知签名', tone: 'muted' }
})
const wfFeatures = computed(() => detail.value?.waveform?.features || {})
const viPoints = computed(() => {
  const v = detail.value?.waveform?.vi_trajectory?.v
  const i = detail.value?.waveform?.vi_trajectory?.i
  if (!Array.isArray(v) || !Array.isArray(i) || !v.length) return ''
  return v.map((x: number, idx: number) => `${(60 + Number(x) * 50).toFixed(1)},${(60 - Number(i[idx] ?? 0) * 50).toFixed(1)}`).join(' ')
})
function wfFmt(value: any) {
  const n = Number(value)
  return Number.isFinite(n) ? String(Math.round(n * 100) / 100) : '—'
}
const eventId = computed(() => `#A-${String(detail.value?.alert?.id ?? 0).padStart(6, '0')}`)
const penalty = computed(() => {
  const v = Math.abs(detail.value?.penalty ?? 0)
  return v === 0 ? '—' : `−${v}`
})
const overValue = computed(() => Math.max(0, Math.round((detail.value?.alert?.trigger_value || 0) - (detail.value?.alert?.threshold || 0))))
const statusText = computed(() => {
  if (detail.value?.alert?.type === 'motor') return '待复核'
  if (detail.value?.dorm_status === 'cut_off') return requiresRemediation.value ? '待整改' : '已分闸'
  if (detail.value?.alert?.tier === 'warning') return '警告'
  const s = detail.value?.alert?.status
  if (s === 'resolved' || s === 'closed') return '已处理'
  if (s === 'reviewing') return '复核中'
  return alertStatusText(s)
})
const statusChipClass = computed(() => {
  const s = detail.value?.alert?.status
  if (s === 'resolved' || s === 'closed') return 'ok'
  if (s === 'reviewing') return 'info'
  if (detail.value?.alert?.tier === 'warning') return 'warn'
  return detail.value?.dorm_status === 'cut_off' ? 'danger' : 'warn'
})
const whyBullets = computed(() => {
  const why = String(detail.value?.explain?.why || '')
  return why.split('；').map((s) => s.trim()).filter(Boolean)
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

function fullTime(value?: string) {
  if (!value) return ''
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return value
  return date.toLocaleString('zh-CN', {
    year: 'numeric', month: '2-digit', day: '2-digit',
    hour: '2-digit', minute: '2-digit', second: '2-digit', hour12: false,
  })
}

function timeWithSeconds(value?: string) {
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
  const threshold = Math.round(detail.value?.alert?.threshold || 500)
  chart.setOption({
    grid: { left: 44, right: 26, top: 18, bottom: 26 },
    tooltip: { trigger: 'axis' },
    xAxis: {
      type: 'category',
      data: points.map((p: any) => timeWithSeconds(p.ts)),
      axisLabel: { color: '#8a99ad', fontSize: 10, hideOverlap: true },
      axisLine: { lineStyle: { color: '#e6edf6' } },
      axisTick: { show: false },
    },
    yAxis: {
      type: 'value',
      axisLabel: { color: '#8a99ad', fontSize: 10 },
      splitLine: { lineStyle: { color: '#eef2f7' } },
    },
    series: [
      {
        type: 'line',
        smooth: false,
        symbol: 'none',
        data: points.map((p: any) => p.p_w),
        lineStyle: { color: '#b91c1c', width: 2 },
        areaStyle: { color: 'rgba(220,38,38,0.12)' },
        markLine: {
          silent: true,
          symbol: 'none',
          data: [{
            yAxis: threshold,
            label: { formatter: threshold + 'W', color: '#b45309', position: 'insideEndTop' },
            lineStyle: { color: '#d97706', type: 'dashed' },
          }],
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
.m-page {
  height: 100dvh;
  overflow: hidden;
  display: flex;
  flex-direction: column;
  background: var(--bg);
}
.m-appbar {
  height: 50px;
  flex: none;
  padding: 0 12px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: #fff;
  border-bottom: 1px solid var(--line-soft);
  position: sticky;
  top: 0;
  z-index: 5;
}
.m-appbar .icon {
  width: 34px;
  height: 34px;
  border: 0;
  background: transparent;
  border-radius: 10px;
  display: grid;
  place-items: center;
  color: var(--ink-2);
  cursor: pointer;
}
.m-appbar .icon svg {
  width: 19px;
  height: 19px;
}
.m-appbar .icon.ghost {
  pointer-events: none;
  /* 纯占位：不加底色，否则全局深色主题给它画的半透明圆角底会显示成一个空方块 */
  background: transparent !important;
  border-color: transparent !important;
  box-shadow: none;
  visibility: hidden;
}
.m-title {
  font-size: 15px;
  font-weight: 600;
}
.m-scroll {
  flex: 1;
  overflow-y: auto;
  padding: 10px 16px 24px;
  min-width: 0;
  padding-bottom: 24px;
}
.loading {
  padding: 40px 0;
  text-align: center;
  color: var(--muted);
  font-size: 13px;
}
.state-banner {
  margin: 12px 16px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 10px 12px;
  border-radius: var(--radius-md);
  font-size: var(--text-sm);
  background: var(--danger-soft);
  color: #8f1111;
  border: 1px solid #f5c2c2;
}
.retry {
  border: 0;
  background: #fff;
  color: var(--danger);
  border-radius: var(--radius-sm);
  min-height: 32px;
  padding: 0 12px;
}

/* ---------- 摘要 ---------- */
.summary {
  position: relative;
  overflow: hidden;
  border-radius: 16px;
  background: #fff;
  border: 1px solid #f0d3d3;
  box-shadow: 0 8px 24px rgba(185, 28, 28, 0.06);
  padding: 12px 14px 10px 16px;
}
.summary::before {
  content: '';
  position: absolute;
  left: 0;
  top: 0;
  bottom: 0;
  width: 4px;
  background: linear-gradient(180deg, #dc2626, #991b1b);
}
.summary.warned {
  border-color: #f3e2bd;
  box-shadow: 0 8px 24px rgba(180, 83, 9, 0.06);
}
.summary.warned::before {
  background: linear-gradient(180deg, #f59e0b, #b45309);
}
.summary.reviewing {
  border-color: #dbe4ee;
  box-shadow: var(--shadow-2);
}
.summary.reviewing::before {
  background: linear-gradient(180deg, #94a3b8, #475569);
}
.summary .top {
  display: flex;
  align-items: center;
  gap: 8px;
}
.chip {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  height: 22px;
  padding: 0 9px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 500;
  white-space: nowrap;
}
.chip.danger { color: var(--danger); background: var(--danger-soft); }
.chip.warn { color: var(--warning); background: var(--warning-soft); }
.chip.info { color: var(--info); background: var(--info-soft); }
.chip.ok { color: var(--success); background: var(--success-soft); }
.chip.small { height: 20px; font-size: 10px; padding: 0 7px; }
.chip-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: currentColor;
}
.summary .evt {
  font-size: 10.5px;
  color: var(--faint);
  font-family: var(--font-mono);
  margin-left: auto;
}
.summary h2 {
  margin: 8px 0 0;
  font-size: 19px;
  line-height: 1.3;
  font-weight: 600;
  letter-spacing: -0.3px;
}
.summary .meta {
  margin-top: 3px;
  font-size: 11.5px;
  color: var(--muted);
}
.facts {
  margin-top: 10px;
  display: flex;
  border-top: 1px dashed #f0dcda;
  padding-top: 11px;
}
.facts .f {
  flex: 1;
  min-width: 0;
}
.facts .f + .f {
  padding-left: 12px;
  border-left: 1px solid #f3e4e3;
}
.facts .k {
  font-size: 10px;
  color: var(--faint);
}
.facts .v {
  margin-top: 1px;
  font-size: 17px;
  font-weight: 600;
  letter-spacing: -0.3px;
}
.facts .v.d {
  color: var(--danger);
}
.facts .v.penalty {
  color: var(--warning);
}
.facts .v small {
  font-size: 9.5px;
  color: var(--faint);
  font-weight: 400;
  margin-left: 1px;
}
.recover {
  margin-top: 9px;
  background: #fdf3f3;
  border: 1px solid #f6dede;
  border-radius: 10px;
  padding: 8px 11px;
}
.recover.hold {
  background: #fff7ed;
  border-color: #fed7aa;
  color: #9a3412;
}
.recover.hold .r b {
  color: #9a3412;
}
.recover.done {
  background: var(--success-soft);
  border-color: #bbf7d0;
}
.recover .r {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 11px;
  color: #9a3b3b;
  flex-wrap: wrap;
}
.recover .r b {
  color: var(--danger);
  font-weight: 600;
}
.recover.done .r,
.recover.done .r b {
  color: var(--success);
}
.recover .r .t {
  margin-left: auto;
  font-size: 11.5px;
  font-weight: 600;
  color: var(--danger);
}
.recover .bar {
  margin-top: 6px;
  height: 3.5px;
  border-radius: 9px;
  background: #f2dada;
  overflow: hidden;
}
.recover .bar i {
  display: block;
  height: 100%;
  border-radius: 9px;
  background: linear-gradient(90deg, #ef4444, #b91c1c);
  transition: width 0.25s linear;
}

/* ---------- 证据 ---------- */
.ev-card {
  margin-top: 10px;
  border-radius: 16px;
  background: #fff;
  border: 1px solid rgba(20, 32, 51, 0.06);
  box-shadow: 0 6px 18px rgba(11, 37, 69, 0.045);
  padding: 14px 14px 10px;
}
.ev-h {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.ev-h h3 {
  margin: 0;
  font-size: 13px;
  font-weight: 600;
}
.chart-wrap {
  position: relative;
  height: 180px;
  margin-top: 6px;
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
  border: 1px dashed #e6edf6;
  border-radius: 10px;
  color: var(--muted);
  font-size: 12px;
}
.ev-foot {
  display: flex;
  align-items: center;
  gap: 14px;
  border-top: 1px solid var(--line-soft);
  padding-top: 8px;
  font-size: 10px;
  color: var(--faint);
  flex-wrap: wrap;
}
.ev-foot .right {
  margin-left: auto;
}
.dot-line {
  display: inline-block;
  width: 8px;
  height: 3px;
  border-radius: 2px;
  margin-right: 4px;
  vertical-align: middle;
}
.dot-line.red { background: #b91c1c; }
.dot-line.amber { background: #d97706; }

/* ---------- 判定说明 ---------- */
.sig-card {
  margin: 12px 16px 0;
  background: #fff;
  border: 1px solid #dfe9f8;
  border-radius: 14px;
  padding: 14px;
}
.sig-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 8px;
  margin-top: 10px;
}
.sig-grid div {
  background: #f5f9ff;
  border-radius: 9px;
  padding: 9px 10px;
}
.sig-grid span {
  display: block;
  font-size: 10px;
  color: #7189a6;
}
.sig-grid b {
  display: block;
  margin-top: 3px;
  font-size: 15px;
  color: #10233f;
}
.sig-grid b small {
  font-size: 9px;
  margin-left: 2px;
  color: #7189a6;
  font-weight: 400;
}
.sig-note {
  margin: 10px 0 0;
  font-size: 10px;
  line-height: 1.6;
  color: #7189a6;
}
.chip.muted { color: #5f6f83; background: #eef2f7; }
@media (max-width: 420px) {
  .sig-grid { grid-template-columns: repeat(2, 1fr); }
}
.sig-card {
  margin: 12px 16px 0;
  background: #fff;
  border: 1px solid #dfe9f8;
  border-radius: 14px;
  padding: 14px;
}
.sig-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 8px;
  margin-top: 10px;
}
.sig-grid div {
  background: #f5f9ff;
  border-radius: 9px;
  padding: 9px 10px;
}
.sig-grid span {
  display: block;
  font-size: 10px;
  color: #7189a6;
}
.sig-grid b {
  display: block;
  margin-top: 3px;
  font-size: 15px;
  color: #10233f;
}
.sig-grid b small {
  font-size: 9px;
  margin-left: 2px;
  color: #7189a6;
  font-weight: 400;
}
.sig-note {
  margin: 10px 0 0;
  font-size: 10px;
  line-height: 1.6;
  color: #7189a6;
}
.chip.muted { color: #5f6f83; background: #eef2f7; }
@media (max-width: 420px) {
  .sig-grid { grid-template-columns: repeat(2, 1fr); }
}
.explain {
  margin-top: 10px;
  border-radius: 16px;
  background: #fff;
  border: 1px solid rgba(20, 32, 51, 0.06);
  box-shadow: 0 6px 18px rgba(11, 37, 69, 0.045);
  padding: 12px 15px 8px;
}
.eh {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.eh h3 {
  margin: 0;
  font-size: 13px;
  font-weight: 600;
}
.eh-right {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 10px;
  color: var(--faint);
}
.gen-chip {
  font-size: 9px;
  padding: 1px 6px;
  border-radius: 4px;
  background: var(--info-soft);
  color: var(--info);
}
.gen-chip.llm {
  background: var(--accent-soft);
  color: var(--accent);
}
.step {
  display: flex;
  gap: 10px;
  padding: 8px 0;
  border-bottom: 1px solid var(--line-soft);
}
.step:last-of-type {
  border-bottom: 0;
}
.step .n {
  width: 20px;
  height: 20px;
  border-radius: 50%;
  flex: none;
  display: grid;
  place-items: center;
  font-size: 10px;
  font-weight: 600;
  background: var(--info-soft);
  color: var(--ink-2);
  margin-top: 1px;
}
.step.hot .n {
  background: var(--danger-soft);
  color: var(--danger);
}
.step .body {
  flex: 1;
  min-width: 0;
}
.step .body b {
  display: block;
  font-size: 12px;
  font-weight: 600;
  /* 显式给色：此卡片为白底，不能继承页面级（深色壁纸用的）浅色变量 */
  color: var(--ink);
}
.step .body p {
  margin: 3px 0 0;
  font-size: 11.5px;
  line-height: 1.6;
  color: var(--muted);
}
.bullets {
  margin-top: 3px;
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.bullets span {
  font-size: 11px;
  color: var(--muted);
  display: flex;
  align-items: center;
  gap: 6px;
}
.bullets span::before {
  content: '';
  width: 3px;
  height: 3px;
  border-radius: 50%;
  background: #b6c2d1;
  flex: none;
}
.timeline {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  border-top: 1px solid var(--line-soft);
  padding: 8px 0 4px;
}
.tl-item {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 10px;
  color: var(--faint);
}
.tl-item i {
  width: 4px;
  height: 4px;
  border-radius: 50%;
  background: var(--accent-2);
}

/* ---------- 底栏 ---------- */
.bottom {
  position: static;
  flex: none;
  background: #fff;
  border-top: 1px solid var(--line-soft);
  padding: 9px 16px 14px;
  display: flex;
  gap: 8px;
  align-items: center;
  box-shadow: 0 -8px 24px rgba(11, 37, 69, 0.05);
  z-index: 6;
}
.bottom .btn {
  flex: 1;
  height: 46px;
  border-radius: 12px;
  border: 1px solid #d7e2ef;
  background: #fff;
  /* 白底按钮固定深色字，不随学生端深色壁纸主题变化 */
  color: #142033;
  font-size: 13px;
  font-weight: 500;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 5px;
  cursor: pointer;
}
.bottom .btn svg {
  width: 15px;
  height: 15px;
}
.bottom .btn.primary {
  flex: 1.2;
  background: var(--accent);
  border-color: transparent;
  color: #fff;
  box-shadow: 0 6px 16px rgba(29, 78, 216, 0.22);
}
.bottom .btn:disabled {
  opacity: 0.7;
}

@media (min-width: 900px) {
  .m-page {
    align-items: center;
    height: auto;
    min-height: 100dvh;
    overflow: visible;
  }
  .m-scroll {
    overflow: visible;
  }
  .m-appbar {
    width: 100%;
    max-width: 980px;
    padding: 0 20px;
  }
  .m-scroll {
    width: 100%;
    max-width: 980px;
    padding: 20px 20px 0;
    display: grid;
    grid-template-columns: minmax(0, 0.9fr) minmax(0, 1.1fr);
    gap: 16px;
    align-items: start;
  }
  .summary {
    grid-column: 1;
  }
  .ev-card {
    grid-column: 2;
    margin-top: 0;
  }
  .explain {
    grid-column: 1 / -1;
    margin-top: 0;
  }
  .chart-wrap {
    height: 240px;
  }
  .bottom {
    width: 100%;
    max-width: 980px;
    padding: 14px 20px 24px;
    position: static;
    box-shadow: none;
    border-top: 0;
    background: transparent;
    justify-content: flex-end;
  }
  .bottom .btn {
    flex: none;
    padding: 0 22px;
  }
}
.vi-box { display: flex; align-items: center; gap: 12px; margin: 12px 0 0; }
.vi-box svg { width: 88px; height: 88px; flex: none; }
.vi-axis { stroke: currentColor; opacity: .25; stroke-width: .6; }
.vi-line { fill: none; stroke: #2563eb; stroke-width: 1.6; stroke-linejoin: round; }
.vi-box .sig-note { margin: 0; }
</style>
