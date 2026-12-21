<template>
  <AdminShell active="alerts">
    <div class="detail-layout">
      <aside class="alert-side">
        <div class="side-head"><span>最近告警</span><b>{{ alertList.length }}</b></div>
        <div class="side-list-scroll">
          <button v-for="a in alertList" :key="a.id" class="side-row" :class="{ on: String(a.id) === String(route.params.id) }" @click="router.push(`/admin/alerts/${a.id}`)">
            <i class="side-dot" :class="a.level === 'urgent' ? 'danger' : a.status === 'resolved' || a.status === 'closed' ? 'muted' : 'warn'" />
            <span class="side-main"><b>{{ a.room_no }} · {{ alertTypeText(a.type) }}</b><span>{{ Math.round(a.trigger_value) }}W · {{ alertStatusText(a.status) }} · {{ shortTime(a.created_at) }}</span></span>
            <span class="side-arrow">›</span>
          </button>
          <div v-if="alertList.length === 0" class="side-empty">暂无告警</div>
        </div>
      </aside>
      <div class="detail">
      <button class="back" type="button" @click="router.push('/admin/dashboard')">
        <svg viewBox="0 0 24 24" fill="none"><path d="M14.5 5.5 8 12l6.5 6.5" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round" /></svg>
        返回安全大屏
      </button>

      <div v-if="error" class="state-banner" role="alert">
        <span>详情加载失败：{{ error }}</span>
        <button class="retry" @click="load">重试</button>
      </div>
      <div v-else-if="!detail" class="loading">加载中…</div>

      <template v-else>
        <header class="hero">
          <div>
            <div class="tags">
              <span class="tag" :class="detail.alert.tier">{{ tierText }}</span>
              <span class="tag outline">{{ alertStatusText(detail.alert.status) }}</span>
            </div>
            <h1>{{ detail.alert.room_no }} 宿舍 · 疑似{{ alertTypeText(detail.alert.type) }}负载</h1>
            <p>{{ fullTime(detail.alert.created_at) }} · 1 号楼 · 智能电表 {{ detail.alert.room_no }}-01</p>
          </div>
          <div class="hero-actions">
            <button
              v-if="!['resolved', 'closed'].includes(detail.alert.status)"
              class="btn primary"
              type="button"
              @click="openDisposition('acknowledge')"
            >标记已处置</button>
            <button
              v-if="!['resolved', 'closed'].includes(detail.alert.status)"
              class="btn"
              type="button"
              @click="openDisposition('restore')"
            >直接恢复用电</button>
            <button class="btn" type="button" @click="openDisposition('repair')">转报修工单</button>
            <button class="btn" type="button" @click="router.push('/admin/appeals')">申诉工作台</button>
          </div>
        </header>

        <section v-if="disposition" class="card disposition">
          <div class="card-head">
            <h2>{{ dispositionTitle }}</h2>
            <button class="close-x" type="button" aria-label="关闭" @click="disposition = null">×</button>
          </div>
          <p class="disp-hint">{{ dispositionHint }}</p>

          <template v-if="disposition === 'repair'">
            <div class="disp-row">
              <label>报修类别</label>
              <select v-model="repairCategory">
                <option value="socket">插座</option>
                <option value="trip">跳闸</option>
                <option value="heat">发热</option>
                <option value="other">其他</option>
              </select>
            </div>
          </template>
          <div class="disp-row">
            <label>{{ disposition === 'repair' ? '问题描述' : '处置说明' }}</label>
            <textarea
              v-model="dispositionNote"
              :placeholder="disposition === 'repair' ? '请描述设备故障现象…' : '选填，会写入处置记录…'"
              maxlength="200"
              rows="2"
            />
          </div>
          <div class="disp-actions">
            <button class="btn" type="button" @click="disposition = null">取消</button>
            <button class="btn primary" type="button" :disabled="handling" @click="submitDisposition">
              {{ handling ? '提交中…' : '确认处置' }}
            </button>
          </div>
        </section>

        <div class="stats">
          <div><span>触发功率</span><b>{{ Math.round(detail.alert.trigger_value) }}<small>W</small></b></div>
          <div><span>安全阈值</span><b>{{ Math.round(detail.alert.threshold) }}<small>W</small></b></div>
          <div><span>超阈</span><b>{{ overValue }}<small>W</small></b></div>
          <div><span>信用影响</span><b>{{ detail.penalty ? `−${Math.abs(detail.penalty)}` : '—' }}<small v-if="detail.penalty">分</small></b></div>
        </div>

        <div class="grid">
          <section class="card evidence">
            <div class="card-head">
              <h2>功率证据 · 最近 60 分钟</h2>
              <span class="chip">{{ detail.evidence?.points?.length || 0 }} 条</span>
            </div>
            <div ref="chartRef" class="chart" />
            <div v-if="!detail.evidence?.points?.length" class="empty">暂无证据曲线</div>
          </section>

          <section v-if="detail.signature" class="card signature">
            <div class="card-head">
              <h2>事件签名 · 电表标量</h2>
              <span class="chip" :class="signatureMeta.tone">{{ signatureMeta.label }}</span>
            </div>
            <div class="sig-grid">
              <div><span>新增负荷</span><b>+{{ Math.round(detail.signature.delta_p_w) }}<small>W</small></b></div>
              <div><span>功率因数</span><b>{{ Number(detail.signature.pf).toFixed(3) }}</b></div>
              <div><span>持续时间</span><b>{{ Number(detail.signature.duration_s).toFixed(1) }}<small>s</small></b></div>
              <div><span>同签名累计</span><b>{{ Math.round(detail.signature.cumulative_w || 0) }}<small>W</small></b></div>
            </div>
            <p class="note">{{ detail.waveform ? '以上为电表标量；下方波形 / V-I 为合成演示数据（不参与判定）。' : '当前为电表标量签名；THD、涌流、V-I 轨迹未采集。' }}</p>
          </section>

          <section v-if="detail.waveform" class="card signature waveform">
            <div class="card-head">
              <h2>波形 / V-I 特征</h2>
              <span class="chip warn">合成演示</span>
            </div>
            <div class="sig-grid">
              <div><span>电流 THD</span><b>{{ wfFmt(wfFeatures.thd_i_pct) }}<small>%</small></b></div>
              <div><span>3/5/7 次谐波</span><b>{{ wfFmt(wfFeatures.h3_pct) }} / {{ wfFmt(wfFeatures.h5_pct) }} / {{ wfFmt(wfFeatures.h7_pct) }}<small>%</small></b></div>
              <div><span>启动涌流</span><b>{{ wfFmt(wfFeatures.inrush_x) }}<small>×</small></b></div>
              <div><span>波峰系数</span><b>{{ wfFmt(wfFeatures.crest) }}</b></div>
            </div>
            <div v-if="viPoints" class="vi-box">
              <svg viewBox="0 0 120 120" role="img" aria-label="合成 V-I 轨迹">
                <line x1="0" y1="60" x2="120" y2="60" class="vi-axis" />
                <line x1="60" y1="0" x2="60" y2="120" class="vi-axis" />
                <polyline :points="viPoints" class="vi-line" />
              </svg>
              <p class="note">V-I 轨迹：{{ wfFeatures.vi_shape }}<br />波形类型：{{ wfFeatures.waveform_type }}</p>
            </div>
            <p class="note">合成演示数据（{{ detail.waveform.sample_rate_hz }} Hz 模拟波形计算），不参与告警判定；接入真实采集前端后替换为实测波形。</p>
          </section>

          <section class="card explain">
            <div class="card-head"><h2>判定说明</h2></div>
            <div class="kv"><span>现象</span><p>{{ detail.explain?.what || '检测到异常负荷事件。' }}</p></div>
            <div class="kv"><span>依据</span><p>{{ detail.explain?.why || '新增负荷与阻性负载特征一致。' }}</p></div>
            <div class="kv"><span>建议</span><p>{{ detail.explain?.action || '查看证据并联系学生确认。' }}</p></div>
          </section>

          <section class="card timeline">
            <div class="card-head"><h2>处置时间线</h2></div>
            <div v-for="(t, i) in detail.alert.timeline || []" :key="i" class="tl">
              <i />
              <div><b>{{ t.event }}</b><span>{{ fullTime(t.at) }}</span></div>
            </div>
            <div v-if="!detail.alert.timeline?.length" class="empty">暂无时间线</div>
          </section>
        </div>
      </template>
      </div>
    </div>
  </AdminShell>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AdminShell from '../../components/AdminShell.vue'
import http from '../../api/http'
import { init, type EChartsType } from '../../utils/echarts'
import { alertStatusText, alertTypeText } from '../../utils/labels'
import { ElMessage } from '../../utils/feedback'

const route = useRoute()
const router = useRouter()
const detail = ref<any>(null)
const alertList = ref<any[]>([])
const error = ref('')
const disposition = ref<'acknowledge' | 'restore' | 'repair' | null>(null)
const dispositionNote = ref('')
const repairCategory = ref('socket')
const handling = ref(false)
const chartRef = ref<HTMLDivElement | null>(null)
let chart: EChartsType | null = null

const dispositionTitle = computed(() => {
  if (disposition.value === 'acknowledge') return '标记已处置'
  if (disposition.value === 'restore') return '直接恢复用电'
  return '转报修工单'
})
const dispositionHint = computed(() => {
  if (disposition.value === 'acknowledge') return '表示宿管已确认处置，结束本条待办；不改变用电状态，也不回滚扣分。'
  if (disposition.value === 'restore') return '立即恢复宿舍用电；扣分与违规记录保留，学生后续完成学习或申诉仍可恢复信用分。锁定状态需到「寝室管理」解锁。'
  return '创建报修工单并关联本条告警；告警仍保持待处理，待维修闭环后再处置。'
})
const overValue = computed(() => Math.max(0, Math.round((detail.value?.alert?.trigger_value || 0) - (detail.value?.alert?.threshold || 0))))
const tierText = computed(() => detail.value?.alert?.type === 'motor' ? '待复核' : detail.value?.alert?.tier === 'severe' ? '严重档' : detail.value?.alert?.tier === 'warning' ? '警告档' : '提示')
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

function fullTime(value: string | null | undefined) {
  if (!value) return '—'
  return String(value).replace('T', ' ').slice(0, 19)
}

async function loadList() {
  try {
    const res: any = await http.get('/alerts', { params: { limit: 12 } })
    alertList.value = res.data || []
  } catch {
    alertList.value = []
  }
}

function shortTime(value?: string) {
  if (!value) return '—'
  const d = new Date(value)
  return Number.isNaN(d.getTime()) ? '—' : d.toLocaleTimeString('zh-CN', { hour12: false }).slice(0, 5)
}

function openDisposition(type: 'acknowledge' | 'restore' | 'repair') {
  disposition.value = type
  dispositionNote.value = ''
}

async function submitDisposition() {
  if (!disposition.value || handling.value || !detail.value) return
  const id = detail.value.alert.id
  const type = disposition.value
  handling.value = true
  try {
    let url = ''
    let body: any = {}
    if (type === 'repair') {
      url = `/manager/alerts/${id}/to-repair`
      body = { category: repairCategory.value, description: dispositionNote.value }
    } else {
      url = `/manager/alerts/${id}/${type}`
      body = { note: dispositionNote.value }
    }
    const res: any = await http.post(url, body)
    if (type === 'repair') {
      ElMessage.success(`已转报修工单 #${res.data?.ticket_id}`)
      disposition.value = null
    } else {
      ElMessage.success(type === 'restore' ? '已恢复用电' : '已标记为处置完成')
      disposition.value = null
      await load()
      await loadList()
    }
  } catch (e: any) {
    ElMessage.error(e?.response?.data?.message || '处置失败')
  } finally {
    handling.value = false
  }
}

async function load() {
  error.value = ''
  detail.value = null
  try {
    const res: any = await http.get(`/alerts/${route.params.id}`)
    detail.value = res.data
    await nextTick()
    drawChart()
  } catch (e: any) {
    error.value = e?.response?.data?.message || '告警不存在'
  }
}

function drawChart() {
  if (!chartRef.value) return
  const points = detail.value?.evidence?.points || []
  if (!points.length) return
  chart = init(chartRef.value)
  chart.setOption({
    animationDuration: 260,
    grid: { left: 42, right: 16, top: 18, bottom: 28 },
    tooltip: { trigger: 'axis' },
    xAxis: {
      type: 'category',
      data: points.map((p: any) => String(p.ts || '').slice(11, 19)),
      axisLabel: { fontSize: 10, color: '#a9c1d8' },
      axisLine: { lineStyle: { color: 'rgba(255,255,255,.16)' } },
    },
    yAxis: {
      type: 'value',
      name: 'W',
      nameTextStyle: { color: '#7189a6', fontSize: 10 },
      axisLabel: { fontSize: 10, color: '#a9c1d8' },
      splitLine: { lineStyle: { color: '#eef3fa' } },
    },
    series: [{
      type: 'line',
      data: points.map((p: any) => Math.round(Number(p.p_w) || 0)),
      smooth: true,
      symbol: 'none',
      lineStyle: { color: '#175cd3', width: 2 },
      areaStyle: { color: 'rgba(23,92,211,.10)' },
      markLine: {
        silent: true,
        symbol: 'none',
        lineStyle: { color: '#d97706', type: 'dashed' },
        label: { formatter: `阈值 ${Math.round(detail.value.alert.threshold)}W`, color: '#a16207', fontSize: 10 },
        data: [{ yAxis: Math.round(detail.value.alert.threshold) }],
      },
    }],
  })
}

onMounted(() => { load(); loadList() })
watch(() => route.params.id, () => load())
onBeforeUnmount(() => chart?.dispose())
</script>

<style scoped>
.detail { padding: 22px 26px 40px; max-width: 1180px; }
.back { border: 0; background: transparent; color: #5d718a; font-size: 12px; display: inline-flex; align-items: center; gap: 4px; cursor: pointer; padding: 0 0 14px; }
.back svg { width: 14px; height: 14px; }
.hero { display: flex; justify-content: space-between; gap: 20px; align-items: flex-start; }
.tags { display: flex; gap: 6px; margin-bottom: 8px; }
.tag { font-size: 11px; border-radius: 999px; padding: 3px 9px; background: #eef5ff; color: #175cd3; }
.tag.severe { background: #fdecec; color: #b42318; }
.tag.warning { background: #fff7e6; color: #a16207; }
.tag.outline { background: #fff; border: 1px solid #dfe9f8; color: #5d718a; }
.hero h1 { font-size: 22px; margin: 0 0 6px; color: #10233f; }
.hero p { margin: 0; color: #7189a6; font-size: 12px; }
.btn { height: 34px; padding: 0 14px; border: 1px solid #dfe9f8; border-radius: 8px; background: #fff; color: #334b6b; font-size: 12px; cursor: pointer; }
.btn:hover { border-color: #b5d4f4; color: #175cd3; }
.stats { display: grid; grid-template-columns: repeat(4, 1fr); gap: 10px; margin: 20px 0; }
.stats div { background: #fff; border: 1px solid #dfe9f8; border-radius: 12px; padding: 12px 14px; }
.stats span { display: block; font-size: 11px; color: #7189a6; }
.stats b { display: block; margin-top: 4px; font-size: 20px; color: #10233f; }
.stats b small { font-size: 10px; color: #7189a6; margin-left: 2px; font-weight: 400; }
.grid { display: grid; grid-template-columns: 1.15fr .85fr; gap: 14px; }
.card { background: #fff; border: 1px solid #dfe9f8; border-radius: 14px; padding: 14px 16px; }
.card-head { display: flex; align-items: center; justify-content: space-between; gap: 8px; margin-bottom: 10px; }
.card-head h2 { font-size: 13px; margin: 0; color: #10233f; }
.chip { font-size: 10px; padding: 2px 7px; border-radius: 999px; background: #eef5ff; color: #175cd3; }
.chip.warn { background: #fff7e6; color: #a16207; }
.chip.ok { background: #eaf3de; color: #3b6d11; }
.chip.info { background: #e6f1fb; color: #185fa5; }
.chip.muted { background: #eef2f7; color: #5f6f83; }
.evidence { grid-row: span 2; }
.chart { height: 300px; }
.sig-grid { display: grid; grid-template-columns: repeat(2, 1fr); gap: 8px; }
.sig-grid div { background: #f5f9ff; border-radius: 9px; padding: 9px 10px; }
.sig-grid span { display: block; font-size: 10px; color: #7189a6; }
.sig-grid b { display: block; margin-top: 3px; font-size: 16px; color: #10233f; }
.sig-grid b small { font-size: 9px; margin-left: 2px; color: #7189a6; font-weight: 400; }
.note { margin: 10px 0 0; font-size: 10px; color: #7189a6; line-height: 1.6; }
.kv { margin-top: 10px; }
.kv span { font-size: 10px; color: #7189a6; }
.kv p { margin: 3px 0 0; font-size: 12px; color: #334b6b; line-height: 1.7; }
.tl { display: flex; gap: 9px; padding: 7px 0; border-bottom: 1px solid #f1f5fb; }
.tl:last-child { border-bottom: 0; }
.tl i { width: 7px; height: 7px; border-radius: 50%; background: #175cd3; margin-top: 5px; flex: none; }
.tl b { display: block; font-size: 12px; color: #334b6b; }
.tl span { font-size: 10px; color: #7189a6; }
.empty, .loading { color: #7189a6; font-size: 12px; padding: 20px 0; }
@media (max-width: 900px) {
  .grid { grid-template-columns: 1fr; }
  .evidence { grid-row: auto; }
  .stats { grid-template-columns: repeat(2, 1fr); }
}

.detail-layout {
  display: flex;
  gap: 16px;
  padding: 22px 26px 40px;
  max-width: 1380px;
  align-items: flex-start;
}
.alert-side {
  width: 276px;
  flex: none;
  display: flex;
  flex-direction: column;
  max-height: calc(100vh - 108px);
  background: #fff;
  border: 1px solid #dbe6f4;
  border-radius: 14px;
  padding: 10px;
  position: sticky;
  top: 82px;
}
.side-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 5px 7px 9px;
  color: #647a94;
  font-size: 11px;
  border-bottom: 1px solid #eef4fb;
  flex: none;
}
.side-head b {
  min-width: 20px;
  height: 19px;
  padding: 0 6px;
  display: grid;
  place-items: center;
  border-radius: 99px;
  background: #eef5ff;
  color: #1d4ed8;
  font-size: 10px;
}
.side-row {
  width: 100%;
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 10px 7px;
  border: 0;
  border-bottom: 1px solid #eef4fb;
  background: transparent;
  text-align: left;
  cursor: pointer;
  border-radius: 8px;
}
.side-row:hover { background: rgba(77, 157, 255, .12); }
.side-row.on { background: var(--accent-soft); }
.side-dot { width: 6px; height: 6px; border-radius: 50%; background: #d97706; flex: none; }
.side-dot.danger { background: #d9534f; }
.side-dot.muted { background: #94a3b8; }
.side-main { min-width: 0; }
.side-main b { display: block; font-size: 11.5px; color: #1a2230; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.side-main span { display: block; margin-top: 3px; font-size: 9.5px; color: #647a94; }
.side-arrow { margin-left: auto; color: #94a3b8; }
.side-empty { padding: 20px 7px; color: #94a3b8; font-size: 10px; }
.side-list-scroll {
  overflow-y: auto;
  margin: 0 -4px;
  padding: 0 4px;
  min-height: 0;
  scrollbar-width: thin;
}
.side-list-scroll::-webkit-scrollbar { width: 5px; }
.side-list-scroll::-webkit-scrollbar-thumb { background: rgba(122, 180, 240, .28); border-radius: 99px; }
.detail-layout .detail { flex: 1; min-width: 0; max-width: none; padding: 0; }
@media (max-width: 1180px) {
  .alert-side { display: none; }
  .detail-layout { padding: 18px; }
}

/* ---- 深蓝色工作台适配 ---- */
.hero h1 { color: var(--ink); }
.hero .sub, .hero p { color: var(--muted); }
.btn {
  background: rgba(255, 255, 255, .06);
  border-color: rgba(122, 180, 240, .20);
  color: #dbeaff;
}
.btn:hover { border-color: rgba(140, 196, 255, .40); color: #fff; }
.stats div {
  background: linear-gradient(160deg, rgba(23, 54, 89, .96), rgba(14, 38, 66, .98));
  border-color: rgba(122, 180, 240, .16);
}
.stats b { color: var(--ink); }
.card {
  background: linear-gradient(160deg, rgba(23, 54, 89, .96), rgba(14, 38, 66, .98));
  border-color: rgba(122, 180, 240, .16);
}
.card-head h2 { color: var(--ink); }
.sig-grid b { color: var(--ink); }
.kv p, .tl b { color: var(--muted); }
.tag { background: rgba(77, 157, 255, .16); color: #8cc4ff; }
.tag.warning { background: rgba(245, 158, 11, .16); color: #fbbf24; }
.tag.outline { background: transparent; border-color: rgba(122, 180, 240, .30); color: var(--muted); }
.chip { background: rgba(77, 157, 255, .16); color: #8cc4ff; }
.chip.warn { background: rgba(245, 158, 11, .16); color: #fbbf24; }
.chip.info { background: rgba(56, 189, 248, .14); color: #7dd3fc; }
.alert-side {
  background: linear-gradient(160deg, rgba(23, 54, 89, .96), rgba(14, 38, 66, .98));
  border-color: rgba(122, 180, 240, .16);
}
.side-head { color: var(--muted); border-bottom-color: rgba(122, 180, 240, .12); }
.side-head b { background: rgba(77, 157, 255, .18); color: #8cc4ff; }
.side-row { border-bottom-color: rgba(122, 180, 240, .10); }
.side-row:hover { background: rgba(77, 157, 255, .10); }
.side-row.on { background: rgba(77, 157, 255, .18); }
.side-main b { color: var(--ink); }
.side-main span { color: var(--muted); }
.side-empty { color: var(--faint); }

/* ---- 深蓝色工作台适配 ---- */
.hero h1 { color: var(--ink); }
.hero .sub, .hero p { color: var(--muted); }
.btn {
  background: rgba(255, 255, 255, .06);
  border-color: rgba(122, 180, 240, .20);
  color: #dbeaff;
}
.btn:hover { border-color: rgba(140, 196, 255, .40); color: #fff; }
.stats div {
  background: linear-gradient(160deg, rgba(23, 54, 89, .96), rgba(14, 38, 66, .98));
  border-color: rgba(122, 180, 240, .16);
}
.stats b { color: var(--ink); }
.card {
  background: linear-gradient(160deg, rgba(23, 54, 89, .96), rgba(14, 38, 66, .98));
  border-color: rgba(122, 180, 240, .16);
}
.card-head h2 { color: var(--ink); }
.sig-grid b { color: var(--ink); }
.kv p, .tl b { color: var(--muted); }
.tag { background: rgba(77, 157, 255, .16); color: #8cc4ff; }
.tag.warning { background: rgba(245, 158, 11, .16); color: #fbbf24; }
.tag.outline { background: transparent; border-color: rgba(122, 180, 240, .30); color: var(--muted); }
.chip { background: rgba(77, 157, 255, .16); color: #8cc4ff; }
.chip.warn { background: rgba(245, 158, 11, .16); color: #fbbf24; }
.chip.info { background: rgba(56, 189, 248, .14); color: #7dd3fc; }
.alert-side {
  background: linear-gradient(160deg, rgba(23, 54, 89, .96), rgba(14, 38, 66, .98));
  border-color: rgba(122, 180, 240, .16);
}
.side-head { color: var(--muted); border-bottom-color: rgba(122, 180, 240, .12); }
.side-head b { background: rgba(77, 157, 255, .18); color: #8cc4ff; }
.side-row { border-bottom-color: rgba(122, 180, 240, .10); }
.side-row:hover { background: rgba(77, 157, 255, .10); }
.side-row.on { background: rgba(77, 157, 255, .18); }
.side-main b { color: var(--ink); }
.side-main span { color: var(--muted); }
.side-empty { color: var(--faint); }
.sig-grid div { background: rgba(255, 255, 255, .05); }
.sig-grid span, .sig-grid b small, .note, .kv span, .tl span { color: var(--muted); }
.tl { border-bottom-color: rgba(122, 180, 240, .10); }
.tl i { background: #6cb0ff; }
.sig-grid div { background: rgba(255, 255, 255, .05); }
.sig-grid span, .sig-grid b small, .note, .kv span, .tl span { color: var(--muted); }
.tl { border-bottom-color: rgba(122, 180, 240, .10); }
.tl i { background: #6cb0ff; }

/* ---- 告警处置 ---- */
.btn.primary { background: rgba(59, 141, 255, .9); border-color: transparent; color: #fff; }
.btn.primary:hover { background: rgba(77, 157, 255, 1); }
.disposition { margin-bottom: 14px; padding: 14px 18px; }
.close-x {
  border: 0; background: transparent; color: var(--muted); font-size: 20px;
  line-height: 1; cursor: pointer;
}
.disp-hint { margin: 8px 0 12px; font-size: 11.5px; color: #9fbcd9; line-height: 1.6; }
.disp-row { display: flex; align-items: flex-start; gap: 12px; margin-bottom: 10px; }
.disp-row label { width: 80px; flex: none; font-size: 11.5px; color: #b6cbe1; padding-top: 7px; }
.disp-row select, .disp-row textarea {
  flex: 1; min-width: 0; border: 1px solid rgba(122, 180, 240, .22);
  border-radius: 8px; background: rgba(255, 255, 255, .06); color: #eaf3ff;
  padding: 7px 10px; font-size: 12px; font-family: inherit; outline: none;
}
.disp-row select:focus, .disp-row textarea:focus { border-color: rgba(140, 200, 255, .5); }
.disp-row textarea { resize: vertical; }
.disp-actions { display: flex; justify-content: flex-end; gap: 8px; margin-top: 12px; }

/* ---- 告警处置 ---- */
.btn.primary { background: rgba(59, 141, 255, .9); border-color: transparent; color: #fff; }
.btn.primary:hover { background: rgba(77, 157, 255, 1); }
.disposition { margin-bottom: 14px; padding: 14px 18px; }
.close-x {
  border: 0; background: transparent; color: var(--muted); font-size: 20px;
  line-height: 1; cursor: pointer;
}
.disp-hint { margin: 8px 0 12px; font-size: 11.5px; color: #9fbcd9; line-height: 1.6; }
.disp-row { display: flex; align-items: flex-start; gap: 12px; margin-bottom: 10px; }
.disp-row label { width: 80px; flex: none; font-size: 11.5px; color: #b6cbe1; padding-top: 7px; }
.disp-row select, .disp-row textarea {
  flex: 1; min-width: 0; border: 1px solid rgba(122, 180, 240, .22);
  border-radius: 8px; background: rgba(255, 255, 255, .06); color: #eaf3ff;
  padding: 7px 10px; font-size: 12px; font-family: inherit; outline: none;
}
.disp-row select:focus, .disp-row textarea:focus { border-color: rgba(140, 200, 255, .5); }
.disp-row textarea { resize: vertical; }
.disp-actions { display: flex; justify-content: flex-end; gap: 8px; margin-top: 12px; }
.vi-box { display: flex; align-items: center; gap: 14px; margin-top: 10px; }
.vi-box svg { width: 96px; height: 96px; flex: none; }
.vi-axis { stroke: currentColor; opacity: .25; stroke-width: .6; }
.vi-line { fill: none; stroke: #2563eb; stroke-width: 1.6; stroke-linejoin: round; }
.vi-box .note { margin: 0; }
</style>
