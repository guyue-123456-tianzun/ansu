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
import { nextTick, onMounted, onUnmounted, ref } from 'vue'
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
    ElMessage.success(res.data?.message || '已撤除')
    setTimeout(load, 1200)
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
onUnmounted(() => chart?.dispose())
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
