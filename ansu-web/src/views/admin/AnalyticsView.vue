<template>
  <AdminShell active="analytics" :appeal-count="0" :unread-count="0">
    <div class="page-head">
      <div>
        <h1>数据分析</h1>
      </div>
      <div class="head-actions">
        <div class="seg">
          <button :class="{ on: days === 7 }" @click="setDays(7)">近 7 天</button>
          <button :class="{ on: days === 30 }" @click="setDays(30)">近 30 天</button>
        </div>
        <button class="btn" :disabled="loading" @click="load">刷新</button>
      </div>
    </div>

    <div class="kpis">
      <div class="kpi">
        <div class="k-label">问答总量</div>
        <div class="k-value num">{{ qa.total ?? 0 }}</div>
        <div class="trend">LLM 回答 {{ qa.llm ?? 0 }} 次</div>
      </div>
      <div class="kpi ok">
        <div class="k-label">命中率</div>
        <div class="k-value num">{{ qa.hit_rate ?? 0 }}<small>%</small></div>
        <div class="trend">有引用 {{ qa.rag ?? 0 }} / {{ qa.total ?? 0 }}</div>
      </div>
      <div class="kpi">
        <div class="k-label">平均耗时</div>
        <div class="k-value num">{{ fmtMs(qa.avg_ms) }}</div>
        <div class="trend">含检索与模型调用</div>
      </div>
      <div class="kpi warn">
        <div class="k-label">P95 耗时</div>
        <div class="k-value num">{{ fmtMs(qa.p95_ms) }}</div>
        <div class="trend">95% 的提问在此之内</div>
      </div>
    </div>

    <div v-if="error" class="state-banner" role="alert">
      <span>{{ error }}</span>
      <button class="btn sm" @click="load">重试</button>
    </div>

    <div class="grid">
      <section class="card chart-card">
        <div class="card-head">
          <h3>问答量与命中率</h3>
          <span>按天</span>
        </div>
        <div ref="chartRef" class="chart" />
      </section>

      <section class="card">
        <div class="card-head"><h3>命中来源</h3><span>近 {{ windowDays }} 天</span></div>
        <div class="bars">
          <div v-for="s in sources" :key="s.key" class="bar-row">
            <div class="bar-top">
              <span class="dot" :class="s.key" />
              <span class="bar-label">{{ s.label }}</span>
              <span class="bar-num num">{{ s.value }}</span>
            </div>
            <div class="track"><i :class="s.key" :style="{ width: pct(s.value, qa.total) + '%' }" /></div>
            <div class="bar-foot">{{ pct(s.value, qa.total) }}%</div>
          </div>
        </div>
      </section>

      <section class="card">
        <div class="card-head"><h3>耗时分布</h3><span>全部提问</span></div>
        <div class="buckets">
          <div v-for="b in qa.buckets || []" :key="b.label" class="bucket">
            <div class="bucket-bar">
              <i :style="{ height: bucketHeight(b.count) + '%' }" />
            </div>
            <div class="bucket-num num">{{ b.count }}</div>
            <div class="bucket-label">{{ b.label }}</div>
          </div>
        </div>
      </section>

      <section class="card confusion-card">
        <div class="card-head">
          <h3>高频疑问规定</h3>
          <span>近 30 天 · 按引用次数排序</span>
        </div>
        <div class="confusion-body">
          <div class="conf-chart-wrap">
            <div v-if="!conf.articles || !conf.articles.length" class="empty">暂无引用数据</div>
            <div ref="confChartRef" class="conf-chart" />
          </div>
          <div class="conf-summary">
            <span>共 {{ conf.total || 0 }} 条提问</span>
            <span>未命中 {{ conf.unanswered || 0 }} 条</span>
            <span class="conf-tip">点击条形查看对应提问</span>
            <button class="btn sm" @click="loadConfusion">刷新统计</button>
          </div>
        </div>
      </section>

      <section class="card">
        <div class="card-head"><h3>运营概览</h3><span>近 {{ windowDays }} 天</span></div>
        <div class="ops">
          <div class="op">
            <span>告警闭环率</span>
            <b class="num">{{ ops.closure_rate ?? 0 }}%</b>
            <em>{{ ops.alerts_closed ?? 0 }} / {{ ops.alerts ?? 0 }} 条</em>
          </div>
          <div class="op">
            <span>申诉通过率</span>
            <b class="num">{{ ops.appeal_rate ?? 0 }}%</b>
            <em>{{ ops.appeals_approved ?? 0 }} / {{ ops.appeals ?? 0 }} 条</em>
          </div>
          <div class="op">
            <span>试卷</span>
            <b class="num">{{ ops.papers ?? 0 }}</b>
            <em>已发布 {{ ops.published_papers ?? 0 }}</em>
          </div>
          <div class="op">
            <span>简报 / 报修</span>
            <b class="num">{{ ops.briefings ?? 0 }} / {{ ops.repairs ?? 0 }}</b>
            <em>待处理 {{ ops.repairs_open ?? 0 }}</em>
          </div>
        </div>
      </section>
    </div>

    <section class="card gap-card">
      <div class="card-head">
        <h3>知识缺口与反馈</h3>
        <span>近 30 天 · 有帮助 {{ gaps.feedback?.up ?? 0 }} · 没帮助 {{ gaps.feedback?.down ?? 0 }}</span>
      </div>
      <div class="gap-grid">
        <div class="gap-col">
          <b>未命中的规定问题</b>
          <p class="gap-tip">可补充查询同义词，或上传对应规定</p>
          <div v-if="!(gaps.unmatched || []).length" class="empty sm">暂无</div>
          <ul v-else>
            <li v-for="(g, gi) in gaps.unmatched" :key="'u' + gi">
              <span>{{ g.question }}</span><em class="num">{{ g.count }}</em>
            </li>
          </ul>
        </div>
        <div class="gap-col">
          <b>域外问题</b>
          <p class="gap-tip">超出小安服务范围的提问，用于校准能力边界</p>
          <div v-if="!(gaps.oos || []).length" class="empty sm">暂无</div>
          <ul v-else>
            <li v-for="(g, gi) in gaps.oos" :key="'o' + gi">
              <span>{{ g.question }}</span><em class="num">{{ g.count }}</em>
            </li>
          </ul>
        </div>
        <div class="gap-col">
          <b>没帮助的回答</b>
          <p class="gap-tip">
            <template v-if="(gaps.reasons || []).length">{{ reasonSummary }}</template>
            <template v-else>点踩原因分布会显示在这里</template>
          </p>
          <div v-if="!(gaps.downvoted || []).length" class="empty sm">暂无点踩</div>
          <ul v-else>
            <li v-for="(g, gi) in gaps.downvoted" :key="'d' + gi">
              <span>{{ g.question }}<i v-if="g.reasons"> · {{ g.reasons }}</i></span>
            </li>
          </ul>
        </div>
      </div>
    </section>

    <section class="card recent">
      <div class="card-head">
        <h3>提问总库</h3>
        <span>共 {{ lib.total || 0 }} 条 · 每 10 秒自动更新</span>
      </div>
      <div class="lib-toolbar">
        <input
          v-model="keyword"
          class="lib-search"
          type="text"
          placeholder="搜索问题或回答内容…"
          @keyup.enter="loadLibrary(1)"
        />
        <select v-model="source" @change="loadLibrary(1)">
          <option value="">全部来源</option>
          <option value="rag">依据条款</option>
          <option value="fallback">兜底回答</option>
          <option value="rule">规则/模板回答</option>
          <option value="llm">通用回答</option>
        </select>
        <button class="btn sm" :disabled="libLoading" @click="loadLibrary(1)">搜索</button>
        <button class="btn sm" @click="resetLibrary">重置</button>
      </div>
      <div v-if="articleFilter" class="filter-hint">
        正在查看引用「{{ articleFilter }}」的提问
        <button class="link-btn" @click="resetLibrary">清除筛选</button>
      </div>
      <div class="table lib-table">
        <div class="thead">
          <span>时间</span><span>提问人 / 问题</span><span>来源</span><span class="right">引用</span><span class="right">耗时</span>
        </div>
        <div v-if="libLoading && !lib.items" class="empty">正在加载…</div>
        <div v-else-if="(lib.items || []).length === 0" class="empty">没有匹配的提问记录</div>
        <template v-for="row in lib.items || []" :key="row.id">
          <div class="trow clickable" @click="toggleRow(row.id)">
            <span class="when">{{ fmtTime(row.created_at) }}</span>
            <span class="q"><b class="asker">{{ row.asker }}</b> {{ row.question }}</span>
            <span><span class="chip" :class="row.hit_source">{{ sourceText(row.hit_source) }}</span></span>
            <span class="right num">{{ (row.citations || []).length }}</span>
            <span class="right num" :class="{ slow: row.latency_ms > 5000 }">{{ fmtMs(row.latency_ms) }}</span>
          </div>
          <div v-if="expanded === row.id" class="lib-detail">
            <div class="detail-q"><b>问题</b>{{ row.question }}</div>
            <div v-if="row.intent" class="detail-q"><b>意图</b>{{ intentText(row.intent) }}</div>
            <div class="detail-a"><b>回答</b>{{ row.answer }}</div>
            <div v-if="(row.citations || []).length" class="detail-cites">
              <b>引用依据</b>
              <span v-for="(c, ci) in row.citations" :key="ci" class="cite-chip">
                {{ c.document_title }}{{ c.article_no ? ' · ' + c.article_no : '' }}
              </span>
            </div>
          </div>
        </template>
      </div>
      <div class="pager" v-if="lib.total > lib.size">
        <button class="btn sm" :disabled="lib.page <= 1 || libLoading" @click="loadLibrary(lib.page - 1)">上一页</button>
        <span>{{ lib.page }} / {{ Math.ceil((lib.total || 0) / (lib.size || 20)) }}</span>
        <button class="btn sm" :disabled="lib.page * lib.size >= lib.total || libLoading" @click="loadLibrary(lib.page + 1)">下一页</button>
      </div>
    </section>
  </AdminShell>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import AdminShell from '../../components/AdminShell.vue'
import http from '../../api/http'
import { init, type EChartsType } from '../../utils/echarts'

const qa = ref<any>({})
const ops = ref<any>({})
const conf = ref<any>({})
const gaps = ref<any>({ unmatched: [], oos: [], downvoted: [], reasons: [], feedback: {} })
const lib = ref<any>({ items: [], total: 0, page: 1, size: 20 })
const keyword = ref('')
const source = ref('')
const articleFilter = ref('')
const libLoading = ref(false)
const expanded = ref<number | null>(null)
const loading = ref(true)
const error = ref('')
const windowDays = ref(7)
const days = ref(7)
const chartRef = ref<HTMLElement | null>(null)
let chart: EChartsType | null = null
const confChartRef = ref<HTMLElement | null>(null)
let confChart: EChartsType | null = null

const sources = computed(() => [
  { key: 'rag', label: '依据条款', value: qa.value.rag || 0 },
  { key: 'fallback', label: '兜底回答', value: qa.value.fallback || 0 },
  { key: 'rule', label: '规则/模板回答', value: qa.value.rule || 0 },
  { key: 'llm', label: '通用回答', value: qa.value.chat || 0 },
])
const reasonSummary = computed(() =>
  (gaps.value.reasons || []).map((r: any) => `${r.reasons} ${r.count}`).join(' · '),
)

function pct(value: number, total: number) {
  if (!total) return 0
  return Math.round((value / total) * 100)
}
function bucketHeight(count: number) {
  const max = Math.max(1, ...(qa.value.buckets || []).map((b: any) => b.count))
  return Math.max(4, Math.round((count / max) * 100))
}
function fmtMs(ms?: number) {
  if (!ms && ms !== 0) return '—'
  return ms >= 1000 ? `${(ms / 1000).toFixed(1)}s` : `${Math.round(ms)}ms`
}
function fmtTime(value?: string) {
  if (!value) return ''
  const d = new Date(value)
  return Number.isNaN(d.getTime()) ? '' : d.toLocaleString('zh-CN', {
    month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit', hour12: false,
  })
}
function sourceText(s: string) {
  return ({
    rag: '依据条款',
    fallback: '兜底',
    rule: '规则/模板',
    llm: '通用回答',
  } as Record<string, string>)[s] || s
}

function intentText(intent: string) {
  const map: Record<string, string> = {
    regulation: '规定问答',
    regulation_qa: '规定问答',
    account_status: '本宿舍状态',
    meta_capability: '能力说明',
    oos: '超出范围',
    general: '通用对话',
  }
  return map[intent] || intent
}

async function loadGaps() {
  try {
    const res: any = await http.get('/admin/analytics/knowledge-gaps?days=30')
    gaps.value = res.data || { unmatched: [], oos: [], downvoted: [], reasons: [], feedback: {} }
  } catch {
    // 知识缺口加载失败不影响主页面
  }
}

async function loadConfusion() {
  try {
    const res: any = await http.get('/admin/analytics/confusion?days=30')
    conf.value = res.data || {}
    await nextTick()
    renderConfusionChart()
  } catch { /* 统计数据失败不影响主页面 */ }
}

function renderConfusionChart() {
  if (!confChartRef.value) return
  if (!confChart) {
    confChart = init(confChartRef.value)
    confChart.on('click', (params: any) => {
      // 图表数据做了 reverse，点击索引要还原到原始 articles
      const list = [...(conf.value.articles || [])].reverse()
      const article = list[params.dataIndex]
      if (article) searchArticle(article)
    })
  }
  const articles = [...(conf.value.articles || [])].reverse() // ECharts 纵向从下往上排，反转让最多的在顶部
  if (!articles.length) {
    confChart.clear()
    return
  }
  const labels = articles.map((a: any) => {
    const doc = a.document_title || '未命名规定'
    const short = doc.length > 12 ? doc.slice(0, 12) + '…' : doc
    return (a.article_no ? a.article_no + ' · ' : '') + short
  })
  const values = articles.map((a: any) => a.count)
  const max = Math.max(...values, 1)
  confChart.setOption({
    grid: { left: 8, right: 46, top: 6, bottom: 6, containLabel: true },
    tooltip: {
      trigger: 'item',
      formatter: (p: any) => {
        const a = articles[p.dataIndex]
        return `<b>${a.article_no || ''} ${a.document_title || ''}</b><br/>引用 ${a.count} 次<br/><span style="color:#9fbcd9">${a.sample || ''}</span>`
      },
    },
    xAxis: {
      type: 'value', max: max + Math.ceil(max * 0.15), minInterval: 1,
      axisLabel: { color: '#a9c1d8', fontSize: 10 },
      axisLine: { show: false }, axisTick: { show: false },
      splitLine: { lineStyle: { color: 'rgba(255,255,255,.08)' } },
    },
    yAxis: {
      type: 'category', data: labels,
      axisLabel: { color: '#c5daf0', fontSize: 10.5, width: 215, overflow: 'truncate' },
      axisLine: { show: false }, axisTick: { show: false },
    },
    series: [{
      type: 'bar', data: values, barWidth: '58%',
      itemStyle: {
        borderRadius: [0, 5, 5, 0],
        color: (p: any) => p.dataIndex >= values.length - 3
          ? 'rgba(251, 191, 36, .92)' : 'rgba(77, 157, 255, .85)',
      },
      label: {
        show: true, position: 'right', formatter: '{c} 次',
        color: '#d6e8ff', fontSize: 10.5, fontWeight: 600,
      },
      emphasis: { itemStyle: { color: 'rgba(140, 196, 255, 1)' } },
      cursor: 'pointer',
    }],
  }, true)
}

async function loadLibrary(page = 1) {
  libLoading.value = true
  try {
    const params = new URLSearchParams({ page: String(page), size: '20' })
    if (keyword.value.trim()) params.set('keyword', keyword.value.trim())
    if (source.value) params.set('source', source.value)
    if (articleFilter.value) params.set('article', articleFilter.value)
    const res: any = await http.get('/admin/analytics/qa-library?' + params.toString())
    lib.value = res.data || { items: [], total: 0, page: 1, size: 20 }
    expanded.value = null
  } catch {
    lib.value = { items: [], total: 0, page: 1, size: 20 }
  } finally {
    libLoading.value = false
  }
}

function resetLibrary() {
  keyword.value = ''
  source.value = ''
  articleFilter.value = ''
  loadLibrary(1)
}

function searchArticle(a: any) {
  keyword.value = ''
  source.value = ''
  articleFilter.value = a.article_no || a.document_title
  loadLibrary(1)
  document.querySelector('.recent')?.scrollIntoView({ behavior: 'smooth' })
}

function toggleRow(id: number) {
  expanded.value = expanded.value === id ? null : id
}

async function setDays(value: 7 | 30) {
  if (days.value === value) return
  days.value = value
  await load()
}

async function load() {
  loading.value = true
  try {
    const res: any = await http.get(`/admin/analytics/overview?days=${days.value}`)
    qa.value = res.data.qa || {}
    ops.value = res.data.ops || {}
    windowDays.value = res.data.window_days || 7
    error.value = ''
    await nextTick()
    renderChart()
  } catch (e: any) {
    error.value = e?.response?.data?.message || '加载失败，请检查后端是否启动'
  } finally {
    loading.value = false
  }
}

function renderChart() {
  if (!chartRef.value) return
  if (!chart) chart = init(chartRef.value)
  const daily = qa.value.daily || []
  if (daily.length === 0) {
    chart.clear()
    return
  }
  chart.setOption({
    grid: { left: 42, right: 46, top: 34, bottom: 28 },
    tooltip: { trigger: 'axis' },
    legend: { top: 0, right: 0, itemWidth: 10, itemHeight: 8, textStyle: { color: '#a9c1d8', fontSize: 11 } },
    xAxis: {
      type: 'category',
      data: daily.map((d: any) => d.date.slice(5)),
      axisLabel: { color: '#a9c1d8', fontSize: 11 },
      axisLine: { lineStyle: { color: 'rgba(255,255,255,.16)' } },
      axisTick: { show: false },
    },
    yAxis: [
      {
        type: 'value', name: '条', nameTextStyle: { color: '#8a99ad', fontSize: 10 },
        axisLabel: { color: '#a9c1d8', fontSize: 11 },
        splitLine: { lineStyle: { color: '#eef2f7' } }, minInterval: 1,
      },
      {
        type: 'value', name: '%', max: 100, min: 0,
        nameTextStyle: { color: '#8a99ad', fontSize: 10 },
        axisLabel: { color: '#a9c1d8', fontSize: 11, formatter: '{value}' },
        splitLine: { show: false },
      },
    ],
    series: [
      {
        name: '问答量', type: 'line', smooth: true, symbol: 'circle', symbolSize: 5,
        data: daily.map((d: any) => d.total),
        lineStyle: { color: '#1d4ed8', width: 2.2 }, itemStyle: { color: '#1d4ed8' },
        areaStyle: { color: 'rgba(29,78,216,0.08)' },
      },
      {
        name: '命中率', type: 'line', yAxisIndex: 1, smooth: true, symbol: 'none',
        data: daily.map((d: any) => d.hit_rate),
        lineStyle: { color: '#0f766e', width: 1.8, type: 'dashed' }, itemStyle: { color: '#0f766e' },
      },
    ],
  })
}

function resize() {
  chart?.resize()
  confChart?.resize()
}
let refreshTimer: ReturnType<typeof setInterval> | null = null
onMounted(() => {
  load()
  loadConfusion()
  loadGaps()
  loadLibrary(1)
  // 实时更新：统计与提问总库每 10 秒自动刷新
  refreshTimer = setInterval(() => {
    if (document.visibilityState === 'visible') {
      void loadConfusion()
      void loadGaps()
      void loadLibrary(lib.value.page || 1)
    }
  }, 10000)
  window.addEventListener('resize', resize)
})
onBeforeUnmount(() => {
  if (refreshTimer) clearInterval(refreshTimer)
  window.removeEventListener('resize', resize)
  chart?.dispose()
  chart = null
  confChart?.dispose()
  confChart = null
})
</script>

<style scoped>
.page-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 12px; flex-wrap: wrap; }
.page-head h1 { margin: 0; font-size: 24px; line-height: 32px; font-weight: 600; letter-spacing: -0.5px; }
.head-actions { display: flex; gap: 8px; align-items: center; }
.seg { display: inline-flex; padding: 2px; background: #eef2f7; border-radius: 9px; }
.seg button {
  height: 30px; padding: 0 10px; border: 0; border-radius: 7px; background: transparent;
  color: var(--muted); font-size: 11.5px; cursor: pointer;
}
.seg button.on { background: #fff; color: var(--ink); box-shadow: var(--shadow-1); }
.btn {
  display: inline-flex; align-items: center; height: 36px; padding: 0 14px; border-radius: var(--radius-md); background: #fff; color: var(--ink);
  border: 1px solid var(--line); font-size: 13px; font-weight: 500; cursor: pointer; box-shadow: var(--shadow-1);
  text-decoration: none;
}
.btn:hover { border-color: #c6d3e2; }
.btn.sm { height: 30px; padding: 0 12px; font-size: 12px; border-radius: 8px; }
.btn:disabled { opacity: 0.65; cursor: progress; }

.kpis { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 12px; }
.kpi {
  background: #fff; border: 1px solid rgba(20, 32, 51, 0.06); border-radius: var(--radius-lg);
  padding: 12px 16px; box-shadow: var(--shadow-1);
}
.k-label { font-size: 12px; color: var(--muted); }
.k-value { margin-top: 4px; font-size: 24px; line-height: 32px; font-weight: 600; letter-spacing: -0.4px; }
.k-value small { font-size: 13px; font-weight: 500; color: var(--faint); }
.trend { font-size: 11px; color: var(--faint); }
.kpi.ok .k-value { color: var(--success); }
.kpi.warn .k-value { color: var(--warning); }

.state-banner {
  display: flex; align-items: center; justify-content: space-between; gap: 10px; padding: 10px 14px;
  border-radius: var(--radius-md); font-size: 13px; background: var(--danger-soft); color: #8f1111;
  border: 1px solid #f5c2c2;
}

.grid { display: grid; grid-template-columns: minmax(0, 1.6fr) minmax(0, 1fr); gap: 16px; }
.card {
  background: #fff; border: 1px solid rgba(20, 32, 51, 0.06); border-radius: var(--radius-xl);
  box-shadow: var(--shadow-2); padding: 14px 16px; min-width: 0;
}
.card-head { display: flex; align-items: center; justify-content: space-between; gap: 10px; }
.card-head h3 { margin: 0; font-size: 14px; font-weight: 600; }
.card-head span { font-size: 11px; color: var(--faint); }
.chart-card { display: flex; flex-direction: column; }
.chart { height: 240px; margin-top: 8px; }

.bars { margin-top: 14px; display: flex; flex-direction: column; gap: 12px; }
.bar-top { display: flex; align-items: center; gap: 6px; font-size: 12px; }
.dot { width: 8px; height: 8px; border-radius: 50%; background: #94a3b8; }
.dot.rag { background: #0f766e; }
.dot.fallback { background: #d97706; }
.dot.rule { background: #64748b; }
.dot.llm { background: #3b82f6; }
.bar-label { color: var(--ink-2); }
.bar-num { margin-left: auto; font-weight: 600; }
.track { margin-top: 5px; height: 6px; border-radius: 999px; background: #eef2f7; overflow: hidden; }
.track i { display: block; height: 100%; border-radius: 999px; background: #94a3b8; }
.track i.rag { background: #0f766e; }
.track i.fallback { background: #d97706; }
.track i.rule { background: #64748b; }
.bar-foot { margin-top: 3px; font-size: 10px; color: var(--faint); text-align: right; }
.note { margin: 14px 0 0; font-size: 10.5px; line-height: 1.6; color: var(--faint); }

.buckets { display: flex; align-items: flex-end; justify-content: space-between; gap: 10px; height: 170px; margin-top: 16px; }
.bucket { flex: 1; display: flex; flex-direction: column; align-items: center; justify-content: flex-end; height: 100%; }
.bucket-bar { width: 100%; height: 110px; display: flex; align-items: flex-end; justify-content: center; }
.bucket-bar i { width: 52%; border-radius: 6px 6px 2px 2px; background: linear-gradient(180deg, #93b4ff, #1d4ed8); }
.bucket-num { margin-top: 6px; font-size: 12px; font-weight: 600; }
.bucket-label { font-size: 10px; color: var(--faint); }

.ops { margin-top: 8px; display: grid; grid-template-columns: 1fr 1fr; gap: 2px 16px; }
.op { padding: 10px 0; border-bottom: 1px solid var(--line-soft); min-width: 0; }
.op span { display: block; font-size: 11px; color: var(--muted); }
.op b { display: block; margin-top: 2px; font-size: 18px; font-weight: 600; letter-spacing: -0.3px; }
.op em { font-style: normal; font-size: 10px; color: var(--faint); }

.recent { padding-bottom: 6px; }
.table { margin-top: 6px; }
.thead, .trow {
  display: grid; grid-template-columns: 92px minmax(0, 1fr) 84px 44px 64px; gap: 8px;
  align-items: center; padding: 8px 4px; font-size: 11.5px;
}
.thead { color: var(--faint); font-size: 10.5px; border-bottom: 1px solid var(--line-soft); }
.trow { border-bottom: 1px solid var(--line-soft); }
.right { justify-self: end; text-align: right; }
.when { font-size: 10.5px; color: var(--faint); white-space: nowrap; }
.q { color: var(--ink-2); overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.chip { display: inline-flex; height: 19px; align-items: center; padding: 0 7px; border-radius: 5px; font-size: 10px; }
.chip.rag { color: var(--success); background: var(--success-soft); }
.chip.fallback { color: var(--warning); background: var(--warning-soft); }
.chip.rule { color: var(--info); background: var(--info-soft); }
.chip.llm { color: var(--muted); background: rgba(100, 116, 139, 0.12); }
.gap-card { margin-top: 14px; }
.gap-grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 14px; margin-top: 10px; }
.gap-col {
  min-width: 0; padding: 10px 12px; border-radius: 10px;
  background: rgba(29, 78, 216, 0.035); border: 1px solid rgba(29, 78, 216, 0.08);
}
.gap-col b { font-size: 12px; color: var(--ink); }
.gap-tip { margin: 4px 0 8px; font-size: 11px; color: var(--muted); line-height: 1.5; }
.gap-col ul { list-style: none; margin: 0; padding: 0; display: flex; flex-direction: column; gap: 6px; }
.gap-col li {
  display: flex; align-items: baseline; justify-content: space-between; gap: 8px;
  font-size: 11.5px; line-height: 1.5; color: var(--ink-2);
}
.gap-col li span { min-width: 0; overflow-wrap: anywhere; }
.gap-col li i { font-style: normal; color: var(--muted); }
.gap-col em { flex: none; font-style: normal; font-size: 11px; color: var(--accent); font-weight: 600; }
.empty.sm { padding: 6px 0; font-size: 11.5px; text-align: left; }
@media (max-width: 900px) {
  .gap-grid { grid-template-columns: 1fr; }
}
.slow { color: var(--warning); }
.empty { padding: 26px 4px; text-align: center; font-size: 12px; color: var(--faint); }

@media (max-width: 1180px) {
  .grid { grid-template-columns: 1fr; }
  .kpis { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}

/* ---- 高频疑问图表 ---- */
.confusion-card { grid-column: 1 / -1; }
.confusion-body { margin-top: 6px; }
.conf-chart-wrap { min-height: 220px; }
.conf-chart { width: 100%; height: 300px; }
.conf-summary {
  display: flex; align-items: center; gap: 14px; margin-top: 8px;
  padding-top: 9px; border-top: 1px solid var(--line-soft);
  font-size: 10.5px; color: var(--faint);
}
.conf-tip { color: var(--accent); }
.conf-summary .btn { margin-left: auto; }

/* ---- 提问总库 ---- */
.lib-toolbar { display: flex; gap: 8px; margin: 12px 0; }
.lib-search {
  flex: 1; min-width: 0; height: 32px; padding: 0 10px;
  border: 1px solid var(--line); border-radius: 8px;
  background: rgba(255, 255, 255, .06); color: var(--ink); font-size: 12px; outline: none;
}
.lib-search::placeholder { color: var(--faint); }
.lib-search:focus { border-color: var(--accent); }
.lib-toolbar select {
  height: 32px; padding: 0 8px; border: 1px solid var(--line); border-radius: 8px;
  background: var(--surface); color: var(--ink); font-size: 12px;
}
.lib-table .thead, .lib-table .trow { grid-template-columns: 92px minmax(0, 1fr) 84px 44px 64px; }
.trow.clickable { cursor: pointer; border-radius: 6px; }
.trow.clickable:hover { background: rgba(77, 157, 255, .12); }
.asker { color: var(--accent); font-weight: 600; margin-right: 4px; }
.lib-detail {
  margin: 0 4px 8px; padding: 10px 12px; border-radius: 8px;
  background: rgba(126, 186, 246, .06); border: 1px solid var(--line-soft);
  font-size: 11.5px; line-height: 1.7; color: var(--ink-2);
}
.lib-detail > div { margin-bottom: 5px; }
.lib-detail b { display: inline-block; min-width: 52px; color: var(--faint); font-weight: 500; }
.cite-chip {
  display: inline-block; margin: 2px 5px 2px 0; padding: 1px 7px;
  border-radius: 5px; background: var(--accent-soft); color: var(--accent); font-size: 10px;
}
.pager { display: flex; align-items: center; justify-content: flex-end; gap: 10px; margin-top: 10px; font-size: 11px; color: var(--faint); }



.filter-hint {
  display: flex; align-items: center; gap: 8px; margin: -4px 0 10px;
  font-size: 11px; color: var(--accent);
}
.link-btn { border: 0; background: transparent; color: var(--warning); font-size: 11px; cursor: pointer; padding: 0; }
.link-btn:hover { text-decoration: underline; }
</style>
