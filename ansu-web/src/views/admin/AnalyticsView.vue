<template>
  <AdminShell active="analytics" :appeal-count="0" :unread-count="0">
    <div class="page-head">
      <div>
        <h1>数据分析</h1>
        <div class="page-meta" v-if="lastUpdated">
          更新于 {{ lastUpdated }} · <span class="poll-dot" :class="pollState" aria-hidden="true" />{{ pollLabel }}
        </div>
      </div>
      <div class="head-actions">
        <div class="seg">
          <button :class="{ on: days === 7 }" @click="setDays(7)">近 7 天</button>
          <button :class="{ on: days === 30 }" @click="setDays(30)">近 30 天</button>
        </div>
        <button class="btn" @click="openExport">导出 CSV</button>
        <button class="btn" :disabled="refreshing" @click="refreshAll">
          <span v-if="refreshing" class="spin" aria-hidden="true" />{{ refreshing ? '刷新中' : '刷新' }}
        </button>
      </div>
    </div>

    <nav class="anchor-bar" aria-label="页面分区">
      <a href="#sec-overview">总览</a>
      <a href="#sec-diagnosis">质量诊断</a>
      <a href="#sec-library">明细检索</a>
      <span class="anchor-tip">点击锚点平滑滚动到对应分区</span>
    </nav>

    <div v-if="error" class="state-banner" role="alert">
      <span>{{ error }}</span>
      <button class="btn sm" @click="refreshAll">重试</button>
    </div>

    <!-- ================= 总览 ================= -->
    <div class="kpis sec-anchor" id="sec-overview" :class="{ switching }">
      <div v-for="k in kpis" :key="k.key" class="kpi" :class="k.cls" :title="k.tip">
        <div class="k-label">{{ k.label }}</div>
        <template v-if="overviewState === 'loading' && !overviewLoaded">
          <div class="skeleton sk-val" />
          <div class="skeleton sk-sub" />
        </template>
        <template v-else-if="overviewState === 'error' && !overviewLoaded">
          <div class="k-value">—</div>
          <div class="trend">加载失败</div>
        </template>
        <template v-else>
          <div class="k-value num">{{ k.value }}<small v-if="k.unit">{{ k.unit }}</small></div>
          <div class="trend">
            <span>{{ k.sub }}</span>
            <span v-if="k.delta" class="delta" :class="k.delta.cls">{{ k.delta.text }}</span>
          </div>
        </template>
      </div>
    </div>

    <section class="card insight-card" :class="insightState">
      <div class="card-head">
        <h3><span class="ai-badge">AI</span> 洞察摘要</h3>
        <div class="card-tools">
          <template v-if="insightState === 'ready' && insight">
            <span>生成于 {{ fmtHm(insight.generatedAt) }} · {{ insight.genBy === 'ai' ? '模型摘要' : '自动摘要' }}</span>
            <button class="btn sm" :disabled="regenCooldown > 0 || insightBusy" @click="regenerateInsight(true)">
              {{ regenCooldown > 0 ? `${regenCooldown}s 后可重试` : (insightBusy ? '生成中…' : '重新生成') }}
            </button>
          </template>
        </div>
      </div>
      <div v-if="insightState === 'loading'" class="insight-body">
        <div class="skeleton sk-line" />
        <div class="skeleton sk-line short" />
      </div>
      <div v-else-if="insightState === 'pending'" class="insight-body insight-muted">正在生成洞察…</div>
      <div v-else-if="insightState === 'error'" class="insight-body insight-error">
        {{ insightError || '洞察暂不可用，稍后重试' }}
        <button class="link-btn" @click="fetchInsight()">重试</button>
      </div>
      <template v-else>
        <p class="insight-text">{{ insight.content }}</p>
        <div v-if="insightBusy" class="insight-updating">正在重新生成，稍后自动更新…</div>
      </template>
    </section>

    <section class="grid">
      <section class="card chart-card" :class="{ switching }">
        <div class="card-head">
          <h3>问答量与命中率</h3>
          <div class="card-tools">
            <span>目标线 · 零提问日断点 · 点击某日下钻</span>
            <button class="btn sm" :disabled="!hasDaily" @click="exportLinePng">PNG</button>
          </div>
        </div>
        <div v-if="overviewState === 'error' && !overviewLoaded" class="empty card-error">
          加载失败 <button class="btn sm" @click="loadOverview()">重试</button>
        </div>
        <div v-else-if="overviewState === 'loading' && !overviewLoaded" class="chart chart-skeleton"><div class="skeleton sk-chart" /></div>
        <template v-else>
          <div v-show="hasDaily" ref="chartRef" class="chart" aria-label="按天问答量与命中率折线图" />
          <div v-if="!hasDaily" class="empty">暂无提问数据</div>
        </template>
      </section>

      <section class="card sources-card" :class="{ switching }">
        <div class="card-head">
          <h3>命中来源</h3>
          <span>近 {{ days }} 天 · 点击下钻</span>
        </div>
        <div class="bars">
          <button
            v-for="s in sources"
            :key="s.key"
            type="button"
            class="bar-row bar-btn"
            :title="`查看来源为「${s.label}」的提问`"
            @click="drillSource(s.drill.source, s.drill.cited)"
          >
            <div class="bar-top">
              <span class="dot" :class="'src-' + s.key" />
              <span class="bar-label">{{ s.label }}</span>
              <span class="bar-num num">{{ fmtInt(s.value) }}</span>
            </div>
            <div class="track"><i :class="'src-' + s.key" :style="{ width: pct(s.value, qa.total) + '%' }" /></div>
            <div class="bar-foot">{{ pct(s.value, qa.total) }}%</div>
          </button>
        </div>
      </section>

      <div class="grid3">
        <section class="card intent-card" :class="{ switching }">
          <div class="card-head">
            <h3>意图分布</h3>
            <div class="card-tools">
              <button class="btn sm" :disabled="!hasIntents" @click="exportIntentPng">PNG</button>
            </div>
          </div>
          <div v-show="hasIntents && overviewState === 'ready'" ref="intentChartRef" class="intent-chart" aria-label="各意图提问量条形图" />
          <div v-if="overviewState === 'loading' && !overviewLoaded" class="empty sm">加载中…</div>
          <div v-else-if="!hasIntents" class="empty sm">暂无提问数据</div>
          <p class="card-hint">点击某一意图 → 总库按意图筛选</p>
        </section>

        <section class="card bucket-card" :class="{ switching }">
          <div class="card-head">
            <h3>耗时分布</h3>
            <span>非空耗时 · {{ fmtInt(qa.latency_unknown ?? 0) }} 条未知</span>
          </div>
          <div class="buckets">
            <div v-for="b in qa.buckets || []" :key="b.label" class="bucket">
              <div class="bucket-bar"><i :style="{ height: bucketHeight(b.count) + '%' }" /></div>
              <div class="bucket-num num">{{ fmtInt(b.count) }}</div>
              <div class="bucket-label">{{ b.label }}</div>
            </div>
          </div>
          <p v-if="(qa.latency_unknown ?? 0) > 0" class="card-hint">{{ qa.latency_unknown }} 条提问耗时未知，不计入四档分布</p>
        </section>

        <section class="card ops-card" :class="{ switching }">
          <div class="card-head"><h3>运营概览</h3><span>窗口内新增 / 当前存量</span></div>
          <div class="ops">
            <div v-for="o in opsRows" :key="o.label" class="op">
              <span>{{ o.label }}</span>
              <b class="num">{{ o.value }}</b>
              <em>{{ o.sub }}</em>
            </div>
          </div>
        </section>
      </div>
    </section>

    <!-- ================= 质量诊断 ================= -->
    <section class="grid diag sec-anchor" id="sec-diagnosis">
      <section class="card confusion-card">
        <div class="card-head">
          <h3>高频疑问规定</h3>
          <div class="card-tools">
            <span>近 {{ days }} 天 · 按引用次数排序</span>
            <button class="btn sm" :disabled="!hasArticles" @click="exportConfPng">PNG</button>
          </div>
        </div>
        <div class="confusion-body">
          <div class="conf-chart-wrap">
            <div v-if="confState === 'error'" class="empty card-error">
              加载失败 <button class="btn sm" @click="loadConfusion()">重试</button>
            </div>
            <div v-else-if="confState === 'loading' && !confLoaded" class="empty">正在加载…</div>
            <div v-else-if="!hasArticles" class="empty">暂无引用数据</div>
            <div
              v-show="hasArticles && confState === 'ready'"
              ref="confChartRef"
              class="conf-chart"
              :style="{ height: confChartHeight + 'px' }"
              aria-label="高频疑问规定引用次数条形图"
            />
          </div>
          <div class="conf-summary">
            <span>共 {{ fmtInt(conf.total ?? 0) }} 条提问</span>
            <span>未命中 {{ fmtInt(conf.unanswered ?? 0) }} 条（无引用）</span>
            <span class="conf-tip">点击条形按条款筛选总库</span>
            <button class="btn sm" @click="loadConfusion()">刷新统计</button>
          </div>
        </div>
      </section>

      <section class="card repeats-card">
        <div class="card-head">
          <h3>重复提问榜</h3>
          <span>近 {{ days }} 天 · 归一化后 TOP 8</span>
        </div>
        <div v-if="confState === 'error'" class="empty card-error">
          加载失败 <button class="btn sm" @click="loadConfusion()">重试</button>
        </div>
        <div v-else-if="confState === 'loading' && !confLoaded" class="empty sm">加载中…</div>
        <div v-else-if="!(conf.repeats || []).length" class="empty sm">暂无重复提问</div>
        <ul v-else class="repeat-list">
          <li v-for="(r, ri) in conf.repeats" :key="'r' + ri">
            <button type="button" class="repeat-btn" :title="r.match_key || r.question" @click="drillKeyword(r.match_key || r.question)">
              <span class="repeat-q">{{ r.question }}</span>
              <em class="num">× {{ r.count }}</em>
            </button>
          </li>
        </ul>
      </section>
    </section>

    <section class="card gap-card">
      <div class="card-head">
        <h3>知识缺口与反馈</h3>
        <span>近 {{ days }} 天 · 有帮助 {{ gaps.feedback?.up ?? 0 }} · 没帮助 {{ gaps.feedback?.down ?? 0 }}</span>
      </div>
      <div v-if="gapsState === 'error'" class="empty card-error">
        加载失败 <button class="btn sm" @click="loadGaps()">重试</button>
      </div>
      <div v-else class="gap-grid">
        <div class="gap-col">
          <b>未命中的规定问题</b>
          <p class="gap-tip">可补充查询同义词，或上传对应规定</p>
          <div v-if="gapsState === 'loading' && !gapsLoaded" class="empty sm">加载中…</div>
          <div v-else-if="!(gaps.unmatched || []).length" class="empty sm">暂无</div>
          <ul v-else>
            <li v-for="(g, gi) in gaps.unmatched" :key="'u' + gi" class="gap-item">
              <div class="gap-q">
                <button type="button" class="q-link" :title="g.match_key || g.question" @click="drillKeyword(g.match_key || g.question)">{{ g.question }}</button>
                <em class="num">{{ g.count }}</em>
              </div>
              <RouterLink class="reg-link" :to="regLink(g)">去规定库处理 →</RouterLink>
            </li>
          </ul>
        </div>
        <div class="gap-col">
          <b>域外问题</b>
          <p class="gap-tip">超出小安服务范围的提问，用于校准能力边界</p>
          <div v-if="gapsState === 'loading' && !gapsLoaded" class="empty sm">加载中…</div>
          <div v-else-if="!(gaps.oos || []).length" class="empty sm">暂无</div>
          <ul v-else>
            <li v-for="(g, gi) in gaps.oos" :key="'o' + gi">
              <div class="gap-q">
                <button type="button" class="q-link" :title="g.match_key || g.question" @click="drillKeyword(g.match_key || g.question)">{{ g.question }}</button>
                <em class="num">{{ g.count }}</em>
              </div>
            </li>
          </ul>
        </div>
        <div class="gap-col">
          <b>没帮助的回答</b>
          <p class="gap-tip">
            <template v-if="(gaps.reasons || []).length">{{ reasonSummary }}</template>
            <template v-else>点踩原因分布会显示在这里</template>
          </p>
          <div v-if="gapsState === 'loading' && !gapsLoaded" class="empty sm">加载中…</div>
          <div v-else-if="!(gaps.downvoted || []).length" class="empty sm">暂无点踩</div>
          <ul v-else>
            <li v-for="(g, gi) in gaps.downvoted" :key="'d' + gi">
              <div class="gap-q">
                <button type="button" class="q-link" :title="g.match_key || g.question" @click="drillKeyword(g.match_key || g.question)">{{ g.question }}</button>
              </div>
              <i v-if="g.reasons" class="down-reason">{{ g.reasons }}</i>
            </li>
          </ul>
        </div>
      </div>
    </section>

    <!-- ================= 明细检索 ================= -->
    <section class="card recent sec-anchor" id="sec-library">
      <div class="card-head">
        <h3>提问总库</h3>
        <div class="card-tools">
          <span v-if="libUpdatedHint > 0" class="update-hint">列表已更新（+{{ libUpdatedHint }}）</span>
          <span>共 {{ fmtInt(lib.total || 0) }} 条</span>
          <button class="btn sm" @click="copyLink">复制链接</button>
        </div>
      </div>
      <div class="lib-toolbar">
        <input
          v-model="keywordInput"
          class="lib-search"
          type="text"
          placeholder="搜索问题或回答内容（输入后自动检索）…"
          aria-label="搜索问题或回答"
          @input="onKeywordInput"
          @keyup.enter="submitKeyword"
        />
        <select v-model="applied.source" aria-label="来源筛选" @change="onFilterChange">
          <option value="">全部来源</option>
          <option value="rag">依据条款</option>
          <option value="rule">规则 / 模板 / 速查</option>
          <option value="fallback">兜底回答</option>
          <option value="llm">通用回答</option>
        </select>
        <select v-model="applied.intent" aria-label="意图筛选" @change="onFilterChange">
          <option value="">全部意图</option>
          <option value="regulation_qa">规定问答</option>
          <option value="account_status">本宿舍状态</option>
          <option value="meta_capability">能力说明</option>
          <option value="oos">超出范围</option>
          <option value="general">通用对话</option>
        </select>
        <select v-model="applied.rating" aria-label="反馈筛选" @change="onFilterChange">
          <option value="">全部反馈</option>
          <option value="up">已点赞</option>
          <option value="down">已点踩</option>
          <option value="none">无反馈</option>
        </select>
        <select v-model="applied.cited" aria-label="引用筛选" @change="onFilterChange">
          <option value="">引用不限</option>
          <option value="yes">有引用</option>
          <option value="no">无引用</option>
        </select>
        <select v-model="applied.days" aria-label="时间范围" @change="onLibraryDaysChange">
          <option value="">全部时间</option>
          <option value="7">近 7 天</option>
          <option value="30">近 30 天</option>
        </select>
        <select v-model="applied.sort" aria-label="排序" @change="onFilterChange">
          <option value="time_desc">最新优先</option>
          <option value="time_asc">最早优先</option>
          <option value="latency_desc">耗时从高到低</option>
          <option value="latency_asc">耗时从低到高</option>
        </select>
        <button class="btn sm" :disabled="libLoading" @click="submitKeyword">搜索</button>
        <button class="btn sm" @click="resetLibrary">重置</button>
        <button class="btn sm primary" @click="openExport">导出 CSV</button>
      </div>

      <div v-if="activeChips.length" class="chips-row">
        <span v-for="c in activeChips" :key="c.key" class="filter-chip">
          {{ c.label }}
          <button type="button" class="chip-x" :aria-label="`移除筛选 ${c.label}`" @click="c.clear()">×</button>
        </span>
        <button v-if="activeChips.length > 1" type="button" class="link-btn" @click="resetLibrary">清除全部</button>
      </div>

      <div v-if="libState === 'error'" class="empty card-error">
        加载失败 <button class="btn sm" @click="loadLibrary()">重试</button>
      </div>
      <div
        v-else
        class="table lib-table"
        :class="{ dim: libLoading && (lib.items || []).length > 0 }"
        @mouseenter="hoverTable = true"
        @mouseleave="hoverTable = false"
      >
        <div class="thead">
          <span>时间</span><span>提问人 / 问题</span><span>来源</span><span class="right">引用</span><span class="right">耗时</span><span>反馈</span>
        </div>
        <div v-if="libState === 'loading' && !(lib.items || []).length" class="empty">正在加载…</div>
        <div v-else-if="(lib.items || []).length === 0" class="empty">没有匹配的提问记录</div>
        <template v-for="row in lib.items || []" :key="row.id">
          <div
            class="trow clickable"
            :class="{ open: expanded === row.id }"
            role="button"
            tabindex="0"
            :aria-expanded="expanded === row.id"
            @click="toggleRow(row.id)"
            @keydown.enter.prevent="toggleRow(row.id)"
            @keydown.space.prevent="toggleRow(row.id)"
          >
            <span class="when">{{ fmtTime(row.created_at) }}</span>
            <span class="q"><b class="asker">{{ row.asker }}</b>{{ row.question }}</span>
            <span><span class="chip" :class="chipClass(row)">{{ sourceText(row) }}</span></span>
            <span class="right num">{{ (row.citations || []).length }}</span>
            <span class="right num" :class="{ slow: row.latency_ms > 5000 }">{{ row.latency_ms == null ? '—' : fmtMs(row.latency_ms) }}</span>
            <span class="fb" :class="row.feedback_rating || ''">{{ feedbackText(row) }}</span>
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
            <div v-if="row.feedback_rating" class="detail-q">
              <b>反馈</b>{{ row.feedback_rating === 'up' ? '有帮助' : '没帮助' }}<template v-if="row.feedback_reasons"> · {{ row.feedback_reasons }}</template>
            </div>
          </div>
        </template>
      </div>
      <div class="pager" v-if="(lib.total || 0) > 0">
        <span class="pager-info">共 {{ fmtInt(lib.total || 0) }} 条 · 第 {{ applied.page }} / {{ totalPages }} 页</span>
        <select class="page-size" :value="applied.size" aria-label="每页条数" @change="onSizeChange">
          <option :value="20">20 条/页</option>
          <option :value="50">50 条/页</option>
        </select>
        <button class="btn sm" :disabled="applied.page <= 1 || libLoading" @click="goPage(applied.page - 1)">上一页</button>
        <input
          class="page-input"
          type="number"
          :value="applied.page"
          :min="1"
          :max="totalPages"
          aria-label="跳转页码"
          @change="jumpPage"
        />
        <button class="btn sm" :disabled="applied.page >= totalPages || libLoading" @click="goPage(applied.page + 1)">下一页</button>
      </div>
    </section>

    <Teleport to="body">
      <div v-if="exportOpen" class="modal-mask" @click.self="exportOpen = false">
        <div class="modal-card" role="dialog" aria-modal="true" aria-label="导出提问总库 CSV">
          <div class="modal-head">
            <h3>导出提问总库 CSV</h3>
            <button type="button" class="modal-x" aria-label="关闭" @click="exportOpen = false">×</button>
          </div>
          <div class="modal-body">
            <p class="modal-row"><span>筛选条件</span><b>{{ exportSummary }}</b></p>
            <p class="modal-row"><span>预计行数</span><b class="num">{{ fmtInt(lib.total || 0) }} 条</b></p>
            <p class="modal-note">单次上限 {{ fmtInt(MAX_EXPORT_ROWS) }} 行，超出将截断并提示；导出文件为 UTF-8 CSV，Excel 可直接打开。</p>
            <label class="check-row">
              <input type="checkbox" v-model="exportOpts.asker" />
              <span>包含提问人姓名<em>默认脱敏为 学生01、学生02…</em></span>
            </label>
            <label class="check-row">
              <input type="checkbox" v-model="exportOpts.answer" />
              <span>包含回答全文<em>默认只导出问题与元数据，控制敏感信息范围</em></span>
            </label>
            <p class="modal-tip">导出时会对问题 / 回答原文中的手机号、证件号、房号做脱敏；本次导出会记录操作日志（操作人、时间、筛选条件、行数）。</p>
          </div>
          <div class="modal-foot">
            <button class="btn sm" @click="exportOpen = false">取消</button>
            <button class="btn sm primary" :disabled="exporting" @click="doExport">{{ exporting ? '导出中…' : '确认导出' }}</button>
          </div>
        </div>
      </div>
      <div v-if="toastText" class="toast" role="status">{{ toastText }}</div>
    </Teleport>
  </AdminShell>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import AdminShell from '../../components/AdminShell.vue'
import http from '../../api/http'
import { init, type EChartsType } from '../../utils/echarts'

const MAX_EXPORT_ROWS = 10000
const SOURCE_TEXT: Record<string, string> = { rag: '依据条款', rule: '规则/模板', fallback: '兜底回答', llm: '通用回答' }
const INTENT_META: { key: string; label: string }[] = [
  { key: 'regulation_qa', label: '规定问答' },
  { key: 'account_status', label: '本宿舍状态' },
  { key: 'meta_capability', label: '能力说明' },
  { key: 'oos', label: '超出范围' },
  { key: 'general', label: '通用对话' },
]

const route = useRoute()
const router = useRouter()

// ---------- 全局状态 ----------
const days = ref<7 | 30>(7)
const refreshing = ref(false)
const lastUpdated = ref('')
const pollState = ref<'ok' | 'error' | 'idle'>('idle')
const error = ref('')

const qa = ref<any>({})
const ops = ref<any>({})
const conf = ref<any>({ articles: [], repeats: [] })
const gaps = ref<any>({ unmatched: [], oos: [], downvoted: [], reasons: [], feedback: {} })
const lib = ref<any>({ items: [], total: 0, page: 1, size: 20 })

const overviewState = ref<'loading' | 'ready' | 'error'>('loading')
const overviewLoaded = ref(false)
const switching = ref(false)
const confState = ref<'loading' | 'ready' | 'error'>('loading')
const confLoaded = ref(false)
const gapsState = ref<'loading' | 'ready' | 'error'>('loading')
const gapsLoaded = ref(false)
const libState = ref<'loading' | 'ready' | 'error'>('loading')

// ---------- 图表 ----------
const chartRef = ref<HTMLElement | null>(null)
const confChartRef = ref<HTMLElement | null>(null)
const intentChartRef = ref<HTMLElement | null>(null)
let chart: EChartsType | null = null
let confChart: EChartsType | null = null
let intentChart: EChartsType | null = null
let resizeObserver: ResizeObserver | null = null

// ---------- AI 洞察 ----------
const insight = ref<any>(null)
const insightState = ref<'loading' | 'pending' | 'ready' | 'error'>('loading')
const insightError = ref('')
const insightBusy = ref(false)
const regenCooldown = ref(0)
let insightPollTimer: number | undefined
let insightPollUntil = 0
let cooldownTimer: number | undefined

// ---------- 总库筛选（已提交状态） ----------
interface AppliedFilters { keyword: string; source: string; intent: string; rating: string; cited: string; article: string; days: string; date: string; sort: string; page: number; size: number }
const applied = reactive<AppliedFilters>({ keyword: '', source: '', intent: '', rating: '', cited: '', article: '', days: '', date: '', sort: 'time_desc', page: 1, size: 20 })
const keywordInput = ref('')
const expanded = ref<number | null>(null)
const hoverTable = ref(false)
const libLoading = ref(false)
const libUpdatedHint = ref(0)
let libSeq = 0
let prevTopId = 0
let prevQueryKey = ''
let kwTimer: number | undefined
let hintTimer: number | undefined
let pollTimer: number | undefined
let polling = false

// ---------- 导出弹窗 ----------
const exportOpen = ref(false)
const exporting = ref(false)
const exportOpts = reactive({ asker: false, answer: false })
const toastText = ref('')
let toastTimer: number | undefined

// ================= 格式化 =================
function esc(s: unknown) {
  return String(s ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c] as string))
}
function fmtInt(v: any) {
  if (v == null || v === '') return '0'
  const n = Number(v)
  return Number.isFinite(n) ? n.toLocaleString('zh-CN') : '—'
}
function fmtPct(v: any) {
  if (v == null || !Number.isFinite(Number(v))) return '—'
  return String(Math.round(Number(v) * 10) / 10)
}
function fmtMs(ms?: number | null) {
  if (ms == null || !Number.isFinite(Number(ms))) return '—'
  const n = Number(ms)
  return n >= 1000 ? `${(n / 1000).toFixed(1)}s` : `${Math.round(n)}ms`
}
function fmtTime(value?: string) {
  if (!value) return ''
  const d = new Date(value)
  return Number.isNaN(d.getTime()) ? '' : d.toLocaleString('zh-CN', { month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit', hour12: false })
}
function fmtHm(value?: string) {
  if (!value) return ''
  const d = new Date(value)
  return Number.isNaN(d.getTime()) ? '' : d.toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit', hour12: false })
}
function fmtClock(d: Date) {
  return d.toLocaleTimeString('zh-CN', { hour12: false })
}
function pct(value: number, total: number) {
  if (!total) return 0
  return Math.round((Number(value) / Number(total)) * 100)
}
function intentText(intent: string) {
  const map: Record<string, string> = {
    regulation: '规定问答', regulation_qa: '规定问答', account_status: '本宿舍状态',
    meta_capability: '能力说明', oos: '超出范围', general: '通用对话',
  }
  return map[intent] || intent
}
function sourceText(row: any) {
  if (row.hit_source === 'rule') return (row.citations || []).length ? '速查已回答' : '未命中'
  return SOURCE_TEXT[row.hit_source] || row.hit_source
}
function chipClass(row: any) {
  if (row.hit_source === 'rule') return (row.citations || []).length ? 'rule_cited' : 'rule_miss'
  return row.hit_source
}
function feedbackText(row: any) {
  if (row.feedback_rating === 'up') return '赞'
  if (row.feedback_rating === 'down') return '踩'
  return '—'
}

// ================= 计算属性 =================
function deltaObj(cur: any, prev: any, kind: 'pp' | 'pct', upIsGood: boolean, baselineTotal?: any): { text: string; cls: string } {
  if (cur == null || prev == null || !Number.isFinite(Number(cur)) || !Number.isFinite(Number(prev))) {
    return { text: '— · 无对比数据', cls: 'flat' }
  }
  if (baselineTotal !== undefined && !(Number(baselineTotal) > 0)) {
    return { text: '— · 无对比数据', cls: 'flat' }
  }
  const c = Number(cur)
  const p = Number(prev)
  if (kind === 'pct' && p === 0) return { text: '— · 无对比数据', cls: 'flat' }
  const d = kind === 'pp' ? Math.round((c - p) * 10) / 10 : Math.round(((c - p) / p) * 1000) / 10
  if (d === 0) return { text: '较上期持平', cls: 'flat' }
  const good = d > 0 ? upIsGood : !upIsGood
  return { text: `较上期 ${d > 0 ? '+' : ''}${d}${kind === 'pp' ? 'pp' : '%'}`, cls: good ? 'good' : 'bad' }
}

const kpis = computed(() => {
  const q = qa.value || {}
  const prev = q.prev || {}
  const t = q.targets || {}
  const hitTarget = Number.isFinite(Number(t.hit_rate_target)) ? Number(t.hit_rate_target) : 70
  const p95Target = Number.isFinite(Number(t.p95_target_ms)) ? Number(t.p95_target_ms) : 5000
  return [
    {
      key: 'total', label: '问答总量', value: fmtInt(q.total ?? 0), unit: '', sub: `LLM 回答 ${fmtInt(q.llm ?? 0)} 次`, cls: '',
      delta: deltaObj(q.total, prev.total, 'pct', true), tip: '窗口内全部提问（含规则/模板回答）',
    },
    {
      key: 'hit', label: '整体命中率', value: fmtPct(q.hit_rate), unit: q.hit_rate == null ? '' : '%',
      sub: `有引用 ${fmtInt(q.rag ?? 0)} / ${fmtInt(q.total ?? 0)}`,
      cls: q.hit_rate == null ? '' : (Number(q.hit_rate) >= hitTarget ? 'ok' : 'warn'),
      delta: deltaObj(q.hit_rate, prev.hit_rate, 'pp', true, prev.total), tip: `依据条款引用（rag）/ 全部提问；目标 ${hitTarget}%`,
    },
    {
      key: 'reghit', label: '规定命中率', value: fmtPct(q.regulation_hit_rate), unit: q.regulation_hit_rate == null ? '' : '%',
      sub: `规定类提问 ${fmtInt(q.regulation_total ?? 0)} 条`,
      cls: q.regulation_hit_rate == null ? '' : (Number(q.regulation_hit_rate) >= hitTarget ? 'ok' : 'warn'),
      delta: deltaObj(q.regulation_hit_rate, prev.regulation_hit_rate, 'pp', true, prev.total),
      tip: '规定类提问中，依据条款或速查已回答（带引用）的比例',
    },
    {
      key: 'avg', label: '平均耗时', value: fmtMs(q.avg_ms), unit: '',
      sub: (q.latency_unknown ?? 0) > 0 ? `${q.latency_unknown} 条耗时未知` : '含检索与模型调用', cls: '',
      delta: deltaObj(q.avg_ms, prev.avg_ms, 'pct', false), tip: '仅统计非空耗时',
    },
    {
      key: 'p95', label: 'P95 耗时', value: fmtMs(q.p95_ms), unit: '',
      sub: `95% 的提问在此之内 · 目标 ${fmtMs(p95Target)}`,
      cls: q.p95_ms == null ? '' : (Number(q.p95_ms) <= p95Target ? 'ok' : 'warn'),
      delta: deltaObj(q.p95_ms, prev.p95_ms, 'pct', false), tip: '非空耗时的 95 分位',
    },
  ]
})

const sources = computed(() => [
  { key: 'rag', label: '依据条款', value: qa.value.rag || 0, drill: { source: 'rag', cited: '' } },
  { key: 'rule_cited', label: '速查已回答（带引用）', value: qa.value.rule_cited || 0, drill: { source: 'rule', cited: 'yes' } },
  { key: 'rule_miss', label: '未命中（无引用）', value: qa.value.rule_miss || 0, drill: { source: 'rule', cited: 'no' } },
  { key: 'fallback', label: '兜底回答', value: qa.value.fallback || 0, drill: { source: 'fallback', cited: '' } },
  { key: 'llm', label: '通用回答', value: qa.value.chat || 0, drill: { source: 'llm', cited: '' } },
])

const opsRows = computed(() => {
  const o = ops.value || {}
  const scope = `近 ${days.value} 天`
  return [
    { label: '告警闭环率', value: o.closure_rate == null ? '—' : `${o.closure_rate}%`, sub: `${fmtInt(o.alerts_closed ?? 0)} / ${fmtInt(o.alerts ?? 0)} 条 · ${scope}` },
    { label: '申诉通过率', value: `${o.appeal_rate ?? 0}%`, sub: `${fmtInt(o.appeals_approved ?? 0)} / ${fmtInt(o.appeals ?? 0)} 条 · ${scope}` },
    { label: '试卷（全量存量）', value: fmtInt(o.papers ?? 0), sub: `已发布 ${fmtInt(o.published_papers ?? 0)}` },
    { label: '简报 / 报修（全量存量）', value: `${fmtInt(o.briefings ?? 0)} / ${fmtInt(o.repairs ?? 0)}`, sub: `报修待处理 ${fmtInt(o.repairs_open ?? 0)}` },
  ]
})

const intentRows = computed(() => {
  const counts: Record<string, number> = {}
  for (const it of qa.value.intents || []) {
    counts[it.intent] = (counts[it.intent] || 0) + Number(it.count || 0)
  }
  const rows = INTENT_META.map((m) => ({ key: m.key, label: m.label, count: counts[m.key] || 0 }))
  for (const key of Object.keys(counts)) {
    if (!INTENT_META.some((m) => m.key === key)) rows.push({ key, label: key, count: counts[key] })
  }
  return rows
})

const hasDaily = computed(() => (qa.value.daily || []).length > 0)
const hasIntents = computed(() => intentRows.value.some((r) => r.count > 0))
const hasArticles = computed(() => (conf.value.articles || []).length > 0)
const confChartHeight = computed(() => Math.min(Math.max((conf.value.articles || []).length, 2), 10) * 34 + 40)
const bucketMax = computed(() => Math.max(1, ...((qa.value.buckets || []).map((b: any) => Number(b.count) || 0))))
function bucketHeight(count: number) {
  if (!count) return 0
  return Math.max(4, Math.round((Number(count) / bucketMax.value) * 100))
}

const reasonSummary = computed(() => (gaps.value.reasons || []).map((r: any) => `${r.reasons} ${r.count}`).join(' · '))

const pollLabel = computed(() => {
  if (pollState.value === 'error') return '刷新失败，将自动重试'
  if (pollState.value === 'ok') return '每 10 秒自动刷新'
  return '正在加载'
})

const totalPages = computed(() => Math.max(1, Math.ceil((lib.value.total || 0) / (lib.value.size || applied.size || 20))))

const activeChips = computed(() => {
  const list: { key: string; label: string; clear: () => void }[] = []
  const a = applied
  if (a.keyword) list.push({ key: 'keyword', label: `关键词：${a.keyword}`, clear: () => { a.keyword = ''; keywordInput.value = ''; applyFilterChange() } })
  if (a.article) list.push({ key: 'article', label: `引用条款：${a.article}`, clear: () => { a.article = ''; applyFilterChange() } })
  if (a.source) list.push({ key: 'source', label: `来源：${SOURCE_TEXT[a.source] || a.source}`, clear: () => { a.source = ''; applyFilterChange() } })
  if (a.cited) list.push({ key: 'cited', label: a.cited === 'yes' ? '有引用' : '无引用', clear: () => { a.cited = ''; applyFilterChange() } })
  if (a.intent) list.push({ key: 'intent', label: `意图：${intentText(a.intent)}`, clear: () => { a.intent = ''; applyFilterChange() } })
  if (a.rating) list.push({ key: 'rating', label: `反馈：${a.rating === 'up' ? '已点赞' : a.rating === 'down' ? '已点踩' : '无反馈'}`, clear: () => { a.rating = ''; applyFilterChange() } })
  if (a.date) list.push({ key: 'date', label: `日期：${a.date}`, clear: () => { a.date = ''; applyFilterChange() } })
  else if (a.days) list.push({ key: 'days', label: `近 ${a.days} 天`, clear: () => { a.days = ''; applyFilterChange() } })
  return list
})

const exportSummary = computed(() => {
  const parts = activeChips.value.map((c) => c.label)
  return parts.length ? parts.join('；') : '全部提问（不筛选）'
})

// ================= 数据加载 =================
let overviewInFlight = false
async function loadOverview(opts: { silent?: boolean } = {}) {
  if (overviewInFlight) return
  overviewInFlight = true
  if (!opts.silent) {
    if (!overviewLoaded.value) overviewState.value = 'loading'
    else switching.value = true
  }
  try {
    const res: any = await http.get(`/admin/analytics/overview?days=${days.value}`)
    qa.value = res.data?.qa || {}
    ops.value = res.data?.ops || {}
    overviewState.value = 'ready'
    overviewLoaded.value = true
    error.value = ''
    pollState.value = 'ok'
    lastUpdated.value = fmtClock(new Date())
    await nextTick()
    renderLineChart()
    renderIntentChart()
  } catch (e: any) {
    pollState.value = 'error'
    if (!overviewLoaded.value) {
      overviewState.value = 'error'
      error.value = e?.response?.data?.message || '加载失败，请检查后端是否启动'
    }
  } finally {
    overviewInFlight = false
    switching.value = false
  }
}

let confInFlight = false
async function loadConfusion(silent = false) {
  if (confInFlight) return
  confInFlight = true
  if (!silent && !confLoaded.value) confState.value = 'loading'
  try {
    const res: any = await http.get(`/admin/analytics/confusion?days=${days.value}`)
    conf.value = res.data || { articles: [], repeats: [] }
    confState.value = 'ready'
    confLoaded.value = true
    pollState.value = 'ok'
    await nextTick()
    renderConfusionChart()
  } catch {
    pollState.value = 'error'
    if (!confLoaded.value) confState.value = 'error'
  } finally {
    confInFlight = false
  }
}

let gapsInFlight = false
async function loadGaps(silent = false) {
  if (gapsInFlight) return
  gapsInFlight = true
  if (!silent && !gapsLoaded.value) gapsState.value = 'loading'
  try {
    const res: any = await http.get(`/admin/analytics/knowledge-gaps?days=${days.value}`)
    gaps.value = res.data || { unmatched: [], oos: [], downvoted: [], reasons: [], feedback: {} }
    gapsState.value = 'ready'
    gapsLoaded.value = true
    pollState.value = 'ok'
  } catch {
    pollState.value = 'error'
    if (!gapsLoaded.value) gapsState.value = 'error'
  } finally {
    gapsInFlight = false
  }
}

function queryKey() {
  return JSON.stringify(applied)
}

async function loadLibrary(silent = false) {
  const seq = ++libSeq
  const keyAtStart = queryKey()
  libLoading.value = true
  if (!silent && libState.value !== 'ready') libState.value = 'loading'
  try {
    const params = new URLSearchParams()
    params.set('page', String(applied.page))
    params.set('size', String(applied.size))
    if (applied.keyword.trim()) params.set('keyword', applied.keyword.trim())
    if (applied.source) params.set('source', applied.source)
    if (applied.article) params.set('article', applied.article)
    if (applied.intent) params.set('intent', applied.intent)
    if (applied.rating) params.set('rating', applied.rating)
    if (applied.cited) params.set('cited', applied.cited)
    if (applied.date) params.set('date', applied.date)
    else if (applied.days) params.set('days', applied.days)
    if (applied.sort && applied.sort !== 'time_desc') params.set('sort', applied.sort)
    const res: any = await http.get('/admin/analytics/qa-library?' + params.toString())
    if (seq !== libSeq) return
    const data = res.data || { items: [], total: 0, page: applied.page, size: applied.size }
    const newTop = data.items?.[0]?.id ?? 0
    if (silent && prevQueryKey === keyAtStart && prevTopId && newTop > prevTopId) {
      const fresh = (data.items || []).filter((r: any) => r.id > prevTopId).length
      if (fresh > 0) showUpdatedHint(fresh)
    }
    lib.value = data
    libState.value = 'ready'
    prevTopId = newTop
    prevQueryKey = keyAtStart
    pollState.value = 'ok'
  } catch (e: any) {
    if (seq !== libSeq) return
    if (!silent) libState.value = 'error'
    pollState.value = 'error'
  } finally {
    if (seq === libSeq) libLoading.value = false
  }
}

function showUpdatedHint(n: number) {
  libUpdatedHint.value = n
  if (hintTimer) window.clearTimeout(hintTimer)
  hintTimer = window.setTimeout(() => { libUpdatedHint.value = 0 }, 5000)
}

// ================= AI 洞察 =================
function stopInsightPoll() {
  if (insightPollTimer) {
    window.clearInterval(insightPollTimer)
    insightPollTimer = undefined
  }
}

function applyInsightResponse(d: any) {
  if (d.status === 'ready' && d.content) {
    insight.value = d
    insightState.value = 'ready'
    insightError.value = ''
    insightBusy.value = false
    stopInsightPoll()
  } else {
    insightState.value = insight.value?.content ? 'ready' : 'pending'
    insightPollUntil = Date.now() + 45000
    startInsightPoll()
  }
}

async function fetchInsight() {
  stopInsightPoll()
  if (!insight.value?.content) insightState.value = 'loading'
  try {
    const res: any = await http.get(`/admin/analytics/insight?days=${days.value}`)
    applyInsightResponse(res?.data || {})
  } catch {
    if (insight.value?.content) {
      /* 保留旧内容，不打断阅读 */
    } else {
      insightState.value = 'error'
      insightError.value = '洞察加载失败'
    }
  }
}

function startInsightPoll() {
  if (insightPollTimer) return
  if (!insightPollUntil) insightPollUntil = Date.now() + 45000
  insightPollTimer = window.setInterval(async () => {
    if (Date.now() > insightPollUntil) {
      stopInsightPoll()
      insightBusy.value = false
      if (!insight.value?.content) {
        insightState.value = 'error'
        insightError.value = '洞察生成超时，稍后重试'
      }
      return
    }
    try {
      const res: any = await http.get(`/admin/analytics/insight?days=${days.value}`)
      const d = res?.data || {}
      if (d.status === 'ready' && d.content) {
        insight.value = d
        insightState.value = 'ready'
        insightBusy.value = false
        insightError.value = ''
        stopInsightPoll()
      }
    } catch {
      /* 继续轮询直到超时 */
    }
  }, 3000)
}

function startCooldown(sec: number) {
  regenCooldown.value = Math.max(0, Math.ceil(sec))
  if (cooldownTimer) window.clearInterval(cooldownTimer)
  cooldownTimer = window.setInterval(() => {
    regenCooldown.value -= 1
    if (regenCooldown.value <= 0 && cooldownTimer) {
      window.clearInterval(cooldownTimer)
      cooldownTimer = undefined
    }
  }, 1000)
}

async function regenerateInsight(withToast: boolean) {
  if (regenCooldown.value > 0) {
    if (withToast) toast(`请 ${regenCooldown.value} 秒后再试`)
    return
  }
  if (insightBusy.value) return
  insightBusy.value = true
  startCooldown(60)
  try {
    await http.post(`/admin/analytics/insight/regenerate?days=${days.value}`)
    insightPollUntil = Date.now() + 40000
    startInsightPoll()
  } catch (e: any) {
    insightBusy.value = false
    const status = e?.response?.status
    if (status === 429) {
      const ra = Number(e?.response?.data?.data?.retryAfterSeconds)
      if (Number.isFinite(ra) && ra > 0) {
        regenCooldown.value = 0
        startCooldown(ra)
      }
      if (withToast) toast(`操作过于频繁，请 ${Number.isFinite(ra) && ra > 0 ? ra : 60} 秒后再试`)
    } else {
      if (withToast) toast('重新生成失败，请稍后重试')
      if (!insight.value?.content) insightState.value = 'error'
    }
  }
}

// ================= 图表渲染 =================
const TOOLTIP_STYLE = { backgroundColor: 'rgba(15,34,56,.96)', borderColor: 'rgba(126,186,246,.3)', textStyle: { color: '#e2e8f0', fontSize: 12 } }

function renderLineChart() {
  if (!chartRef.value) return
  if (!chart) {
    chart = init(chartRef.value)
    chart.getZr().on('click', (e: any) => {
      if (!chart || !(qa.value.daily || []).length) return
      const pt = [e.offsetX, e.offsetY]
      if (!chart.containPixel('grid', pt)) return
      const idx = Math.round(Number(chart.convertFromPixel({ xAxisIndex: 0 }, pt)))
      const row = qa.value.daily[idx]
      if (row && row.date) drillDate(row.date)
    })
  }
  const daily = qa.value.daily || []
  if (!daily.length) {
    chart.clear()
    return
  }
  const target = Number(qa.value.targets?.hit_rate_target)
  const hasTarget = Number.isFinite(target)
  chart.setOption({
    color: ['#6cb0ff', '#4ade80', '#38bdf8'],
    grid: { left: 46, right: 50, top: 40, bottom: 28 },
    tooltip: {
      trigger: 'axis',
      ...TOOLTIP_STYLE,
      formatter: (ps: any) => {
        const arr = Array.isArray(ps) ? ps : [ps]
        if (!arr.length) return ''
        const d = daily[arr[0].dataIndex] || {}
        return [
          `<b>${esc(d.date)}</b>`,
          `问答量：${esc(fmtInt(d.total))} 条`,
          `整体命中率：${d.hit_rate == null ? '—' : esc(fmtPct(d.hit_rate)) + '%'}`,
          `规定命中率：${d.regulation_hit_rate == null ? '—' : esc(fmtPct(d.regulation_hit_rate)) + '%'}`,
          '<span style="color:#9fbcd9">点击查看当日提问</span>',
        ].join('<br/>')
      },
    },
    legend: { top: 2, right: 0, itemWidth: 12, itemHeight: 8, textStyle: { color: '#a9c1d8', fontSize: 11 }, data: ['问答量', '整体命中率', '规定命中率'] },
    xAxis: {
      type: 'category',
      data: daily.map((d: any) => String(d.date).slice(5)),
      axisLabel: { color: '#a9c1d8', fontSize: 11 },
      axisLine: { lineStyle: { color: 'rgba(255,255,255,.16)' } },
      axisTick: { show: false },
    },
    yAxis: [
      {
        type: 'value', name: '条', nameTextStyle: { color: '#8a99ad', fontSize: 10 },
        axisLabel: { color: '#a9c1d8', fontSize: 11 }, splitLine: { lineStyle: { color: 'rgba(255,255,255,.08)' } }, minInterval: 1,
      },
      {
        type: 'value', name: '%', max: 100, min: 0, nameTextStyle: { color: '#8a99ad', fontSize: 10 },
        axisLabel: { color: '#a9c1d8', fontSize: 11 }, splitLine: { show: false },
      },
    ],
    series: [
      {
        name: '问答量', type: 'line', smooth: true, symbol: 'circle', symbolSize: 6,
        data: daily.map((d: any) => d.total),
        lineStyle: { color: '#6cb0ff', width: 2.2 }, itemStyle: { color: '#6cb0ff' }, areaStyle: { color: 'rgba(108,176,255,0.12)' },
      },
      {
        name: '整体命中率', type: 'line', yAxisIndex: 1, smooth: true, connectNulls: false, symbol: 'circle', symbolSize: 5,
        data: daily.map((d: any) => d.hit_rate),
        lineStyle: { color: '#4ade80', width: 2 }, itemStyle: { color: '#4ade80' },
        markLine: hasTarget ? {
          silent: true, symbol: 'none',
          label: { formatter: `目标 ${target}%`, color: '#fbbf24', fontSize: 10, position: 'insideEndTop' },
          lineStyle: { color: '#fbbf24', type: 'dashed', width: 1.2 },
          data: [{ yAxis: target }],
        } : undefined,
      },
      {
        name: '规定命中率', type: 'line', yAxisIndex: 1, smooth: true, connectNulls: false, symbol: 'none',
        data: daily.map((d: any) => d.regulation_hit_rate),
        lineStyle: { color: '#38bdf8', width: 1.6, type: 'dashed' }, itemStyle: { color: '#38bdf8' },
      },
    ],
  }, true)
}

function renderConfusionChart() {
  if (!confChartRef.value) return
  if (!confChart) {
    confChart = init(confChartRef.value)
    confChart.on('click', (params: any) => {
      const list = [...(conf.value.articles || [])].reverse()
      const article = list[params.dataIndex]
      if (article) drillArticle(article)
    })
  }
  const articles = [...(conf.value.articles || [])].reverse()
  if (!articles.length) {
    confChart.clear()
    return
  }
  const labels = articles.map((a: any) => {
    const doc = a.document_title || '未命名规定'
    const short = doc.length > 12 ? doc.slice(0, 12) + '…' : doc
    return (a.article_no ? a.article_no + ' · ' : '') + short
  })
  const values = articles.map((a: any) => Number(a.count) || 0)
  const max = Math.max(...values, 1)
  confChart.setOption({
    grid: { left: 8, right: 72, top: 6, bottom: 6, containLabel: true },
    tooltip: {
      trigger: 'item',
      ...TOOLTIP_STYLE,
      formatter: (p: any) => {
        const a = articles[p.dataIndex] || {}
        const rate = a.down_rate == null ? '—' : esc(fmtPct(a.down_rate)) + '%'
        return `<b>${esc(a.article_no || '')} ${esc(a.document_title || '')}</b><br/>引用 ${esc(a.count)} 次 · 点踩 ${esc(a.down_count ?? 0)} 次（${rate}）<br/><span style="color:#9fbcd9">${esc(a.sample || '')}</span>`
      },
    },
    xAxis: {
      type: 'value', max: max + Math.ceil(max * 0.15), minInterval: 1,
      axisLabel: { color: '#a9c1d8', fontSize: 10 }, axisLine: { show: false }, axisTick: { show: false },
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
        color: (p: any) => (p.dataIndex >= values.length - 3 ? 'rgba(251, 191, 36, .92)' : 'rgba(77, 157, 255, .85)'),
      },
      label: { show: true, position: 'right', formatter: '{c} 次', color: '#d6e8ff', fontSize: 10.5, fontWeight: 600 },
      emphasis: { itemStyle: { color: 'rgba(140, 196, 255, 1)' } },
      cursor: 'pointer',
    }],
  }, true)
}

function renderIntentChart() {
  if (!intentChartRef.value) return
  if (!intentChart) {
    intentChart = init(intentChartRef.value)
    intentChart.on('click', (params: any) => {
      const row = intentRows.value[params.dataIndex]
      if (row && row.count > 0) drillIntent(row.key)
    })
  }
  const rows = intentRows.value
  if (!rows.length || rows.every((r) => !r.count)) {
    intentChart.clear()
    return
  }
  intentChart.setOption({
    grid: { left: 6, right: 48, top: 6, bottom: 6, containLabel: true },
    tooltip: {
      trigger: 'item',
      ...TOOLTIP_STYLE,
      formatter: (p: any) => {
        const r = rows[p.dataIndex] || { label: '', count: 0 }
        return `<b>${esc(r.label)}</b><br/>${esc(fmtInt(r.count))} 次 · 占比 ${esc(pct(r.count, qa.value.total))}%<br/><span style="color:#9fbcd9">点击按此意图筛选</span>`
      },
    },
    xAxis: {
      type: 'value', minInterval: 1, axisLabel: { color: '#a9c1d8', fontSize: 10 },
      axisLine: { show: false }, axisTick: { show: false }, splitLine: { lineStyle: { color: 'rgba(255,255,255,.08)' } },
    },
    yAxis: {
      type: 'category', inverse: true, data: rows.map((r) => r.label),
      axisLabel: { color: '#c5daf0', fontSize: 11 }, axisLine: { show: false }, axisTick: { show: false },
    },
    series: [{
      type: 'bar', data: rows.map((r) => r.count), barWidth: '55%',
      itemStyle: { borderRadius: [0, 5, 5, 0], color: 'rgba(77, 157, 255, .85)' },
      label: { show: true, position: 'right', color: '#d6e8ff', fontSize: 10.5, fontWeight: 600 },
      emphasis: { itemStyle: { color: 'rgba(140, 196, 255, 1)' } },
      cursor: 'pointer',
    }],
  }, true)
}

function exportChartPng(instance: EChartsType | null, name: string) {
  if (!instance) return
  const url = instance.getDataURL({ type: 'png', pixelRatio: 2, backgroundColor: '#0f2238' })
  const a = document.createElement('a')
  a.href = url
  a.download = `${name}.png`
  document.body.appendChild(a)
  a.click()
  a.remove()
}
function exportLinePng() { exportChartPng(chart, `问答量与命中率-近${days.value}天`) }
function exportConfPng() { exportChartPng(confChart, `高频疑问规定-近${days.value}天`) }
function exportIntentPng() { exportChartPng(intentChart, `意图分布-近${days.value}天`) }

// ================= 下钻 =================
function focusLibrary() {
  window.setTimeout(() => document.getElementById('sec-library')?.scrollIntoView({ behavior: 'smooth', block: 'start' }), 30)
}
function drillLibrary() {
  applied.page = 1
  expanded.value = null
  syncUrl()
  void loadLibrary()
  focusLibrary()
}
function drillArticle(a: any) {
  applied.article = a.article_no || a.document_title || ''
  drillLibrary()
}
function drillKeyword(text: string) {
  applied.keyword = text || ''
  keywordInput.value = text || ''
  drillLibrary()
}
function drillSource(source: string, cited = '') {
  applied.source = source
  applied.cited = cited
  drillLibrary()
}
function drillIntent(intent: string) {
  applied.intent = intent
  drillLibrary()
}
function drillDate(date: string) {
  applied.date = date
  applied.days = ''
  drillLibrary()
}
function regLink(g: any) {
  const q = String(g?.match_key || g?.question || '').replace(/[\s，。？！、；：,.?!;:（）()]/g, '').slice(0, 20)
  return { path: '/admin/regulations', query: { q } }
}

// ================= 筛选与分页 =================
function onFilterChange() {
  applied.page = 1
  expanded.value = null
  syncUrl()
  void loadLibrary()
}
function onLibraryDaysChange() {
  applied.date = ''
  onFilterChange()
}
function applyFilterChange() {
  onFilterChange()
}
function onKeywordInput() {
  if (kwTimer) window.clearTimeout(kwTimer)
  kwTimer = window.setTimeout(() => {
    if (keywordInput.value !== applied.keyword) {
      applied.keyword = keywordInput.value
      applyFilterChange()
    }
  }, 300)
}
function submitKeyword() {
  if (kwTimer) window.clearTimeout(kwTimer)
  if (keywordInput.value !== applied.keyword) {
    applied.keyword = keywordInput.value
    applyFilterChange()
  }
}
function resetLibrary() {
  applied.keyword = ''
  keywordInput.value = ''
  applied.source = ''
  applied.intent = ''
  applied.rating = ''
  applied.cited = ''
  applied.article = ''
  applied.days = ''
  applied.date = ''
  applied.sort = 'time_desc'
  applyFilterChange()
}
function toggleRow(id: number) {
  expanded.value = expanded.value === id ? null : id
}
function goPage(p: number) {
  const target = Math.min(Math.max(1, Math.floor(p) || 1), totalPages.value)
  if (target === applied.page) return
  applied.page = target
  expanded.value = null
  syncUrl()
  void loadLibrary()
}
function jumpPage(e: Event) {
  goPage(Number((e.target as HTMLInputElement).value) || 1)
}
function onSizeChange(e: Event) {
  const v = Number((e.target as HTMLSelectElement).value)
  applied.size = v === 50 ? 50 : 20
  applied.page = 1
  expanded.value = null
  syncUrl()
  void loadLibrary()
}

// ================= URL 同步 =================
function syncUrl() {
  const q: Record<string, string> = {}
  if (days.value !== 7) q.days = String(days.value)
  if (applied.keyword) q.kw = applied.keyword
  if (applied.source) q.source = applied.source
  if (applied.intent) q.intent = applied.intent
  if (applied.rating) q.rating = applied.rating
  if (applied.cited) q.cited = applied.cited
  if (applied.article) q.article = applied.article
  if (applied.days) q.ldays = applied.days
  if (applied.date) q.date = applied.date
  if (applied.sort && applied.sort !== 'time_desc') q.sort = applied.sort
  if (applied.page > 1) q.page = String(applied.page)
  if (applied.size !== 20) q.size = String(applied.size)
  router.replace({ path: route.path, query: q }).catch(() => {})
}

function readUrl() {
  const q = route.query
  const s = (k: string) => (typeof q[k] === 'string' ? (q[k] as string) : '')
  if (s('days') === '30') days.value = 30
  applied.keyword = s('kw')
  keywordInput.value = applied.keyword
  applied.source = ['rag', 'fallback', 'rule', 'llm'].includes(s('source')) ? s('source') : ''
  applied.intent = ['regulation_qa', 'account_status', 'meta_capability', 'oos', 'general'].includes(s('intent')) ? s('intent') : ''
  applied.rating = ['up', 'down', 'none'].includes(s('rating')) ? s('rating') : ''
  applied.cited = ['yes', 'no'].includes(s('cited')) ? s('cited') : ''
  applied.article = s('article')
  applied.days = ['7', '30'].includes(s('ldays')) ? s('ldays') : ''
  applied.date = /^\d{4}-\d{2}-\d{2}$/.test(s('date')) ? s('date') : ''
  applied.sort = ['time_desc', 'time_asc', 'latency_desc', 'latency_asc'].includes(s('sort')) ? s('sort') : 'time_desc'
  const pg = parseInt(s('page'), 10)
  applied.page = pg > 0 ? pg : 1
  const sz = parseInt(s('size'), 10)
  applied.size = sz === 50 ? 50 : 20
}

async function copyLink() {
  try {
    await navigator.clipboard.writeText(window.location.href)
    toast('链接已复制')
  } catch {
    toast('复制失败，请手动复制地址栏链接')
  }
}

// ================= 导出 =================
function openExport() {
  exportOpen.value = true
}

async function doExport() {
  if (exporting.value) return
  exporting.value = true
  try {
    const params = new URLSearchParams()
    if (applied.keyword.trim()) params.set('keyword', applied.keyword.trim())
    if (applied.source) params.set('source', applied.source)
    if (applied.article) params.set('article', applied.article)
    if (applied.intent) params.set('intent', applied.intent)
    if (applied.rating) params.set('rating', applied.rating)
    if (applied.cited) params.set('cited', applied.cited)
    if (applied.date) params.set('date', applied.date)
    else if (applied.days) params.set('days', applied.days)
    if (applied.sort && applied.sort !== 'time_desc') params.set('sort', applied.sort)
    params.set('include_asker', exportOpts.asker ? '1' : '0')
    params.set('include_answer', exportOpts.answer ? '1' : '0')
    const token = localStorage.getItem('ansu_token')
    const headers: Record<string, string> = token ? { Authorization: `Bearer ${token}` } : {}
    const res = await fetch(`/api/admin/analytics/qa-library/export?${params.toString()}`, { headers })
    if (!res.ok) throw new Error(`export ${res.status}`)
    const truncated = res.headers.get('X-Export-Truncated') === 'true'
    const blob = await res.blob()
    const cd = res.headers.get('Content-Disposition') || ''
    const m = /filename="?([^";]+)"?/.exec(cd)
    const filename = m ? m[1] : `qa-library-${Date.now()}.csv`
    const url = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = filename
    document.body.appendChild(a)
    a.click()
    a.remove()
    URL.revokeObjectURL(url)
    exportOpen.value = false
    toast(truncated ? `已导出前 ${fmtInt(MAX_EXPORT_ROWS)} 行，其余已截断` : `已导出 ${fmtInt(Math.min(lib.value.total || 0, MAX_EXPORT_ROWS))} 行`)
  } catch {
    toast('导出失败，请稍后重试')
  } finally {
    exporting.value = false
  }
}

function toast(msg: string) {
  toastText.value = msg
  if (toastTimer) window.clearTimeout(toastTimer)
  toastTimer = window.setTimeout(() => { toastText.value = '' }, 2600)
}

// ================= 刷新与轮询 =================
async function refreshAll() {
  if (refreshing.value) return
  refreshing.value = true
  try {
    await Promise.all([loadOverview(), loadConfusion(), loadGaps(), loadLibrary()])
    void regenerateInsight(false)
  } finally {
    refreshing.value = false
  }
}

async function setDays(value: 7 | 30) {
  if (days.value === value) return
  days.value = value
  syncUrl()
  loadOverview()
  loadConfusion()
  loadGaps()
  insight.value = null
  insightState.value = 'loading'
  insightBusy.value = false
  insightPollUntil = 0
  stopInsightPoll()
  fetchInsight()
}

function libraryPollPaused() {
  return document.visibilityState !== 'visible'
    || expanded.value !== null
    || keywordInput.value !== applied.keyword
    || libLoading.value
    || hoverTable.value
}

async function pollTick() {
  if (polling || document.visibilityState !== 'visible') return
  polling = true
  try {
    await loadOverview({ silent: true })
    await loadConfusion(true)
    await loadGaps(true)
    if (!libraryPollPaused()) await loadLibrary(true)
  } finally {
    polling = false
  }
}

function onResize() {
  chart?.resize()
  confChart?.resize()
  intentChart?.resize()
}

onMounted(() => {
  readUrl()
  loadOverview()
  loadConfusion()
  loadGaps()
  loadLibrary()
  fetchInsight()
  pollTimer = window.setInterval(() => { void pollTick() }, 10000)
  window.addEventListener('resize', onResize)
  if (typeof ResizeObserver !== 'undefined') {
    resizeObserver = new ResizeObserver(() => onResize())
    for (const el of [chartRef.value, confChartRef.value, intentChartRef.value]) {
      if (el) resizeObserver.observe(el)
    }
  }
})

onBeforeUnmount(() => {
  if (pollTimer) window.clearInterval(pollTimer)
  if (kwTimer) window.clearTimeout(kwTimer)
  if (hintTimer) window.clearTimeout(hintTimer)
  if (toastTimer) window.clearTimeout(toastTimer)
  stopInsightPoll()
  if (cooldownTimer) window.clearInterval(cooldownTimer)
  window.removeEventListener('resize', onResize)
  resizeObserver?.disconnect()
  chart?.dispose()
  chart = null
  confChart?.dispose()
  confChart = null
  intentChart?.dispose()
  intentChart = null
})
</script>

<style scoped>
.page-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 12px; flex-wrap: wrap; }
.page-head h1 { margin: 0; font-size: 24px; line-height: 32px; font-weight: 600; letter-spacing: -0.5px; }
.page-meta { margin-top: 6px; font-size: 11px; color: #a9c6e4; display: inline-flex; align-items: center; gap: 6px; }
.poll-dot { width: 7px; height: 7px; border-radius: 50%; background: #6ee7a0; display: inline-block; }
.poll-dot.error { background: #f87171; }
.poll-dot.idle { background: #94a3b8; }
.head-actions { display: flex; gap: 8px; align-items: center; flex-wrap: wrap; }
.seg { display: inline-flex; padding: 2px; background: #eef2f7; border-radius: 9px; }
.seg button { height: 30px; padding: 0 10px; border: 0; border-radius: 7px; background: transparent; color: var(--muted); font-size: 11.5px; cursor: pointer; }
.seg button.on { background: #fff; color: var(--ink); box-shadow: var(--shadow-1); }
.btn {
  display: inline-flex; align-items: center; justify-content: center; gap: 6px; height: 36px; padding: 0 14px; border-radius: var(--radius-md); background: #fff; color: var(--ink);
  border: 1px solid var(--line); font-size: 13px; font-weight: 500; cursor: pointer; box-shadow: var(--shadow-1); text-decoration: none; white-space: nowrap;
}
.btn:hover { border-color: #c6d3e2; }
.btn.sm { height: 30px; padding: 0 12px; font-size: 12px; border-radius: 8px; }
.btn:disabled { opacity: 0.55; cursor: not-allowed; }
.spin { width: 11px; height: 11px; border: 2px solid rgba(255,255,255,.35); border-top-color: #dbeaff; border-radius: 50%; display: inline-block; animation: spin .8s linear infinite; }
@keyframes spin { to { transform: rotate(360deg); } }

.anchor-bar { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.anchor-bar a {
  display: inline-flex; align-items: center; height: 28px; padding: 0 13px; border-radius: 999px;
  font-size: 12px; text-decoration: none; color: #cfe6ff; background: rgba(77, 157, 255, .12); border: 1px solid rgba(126, 186, 246, .28);
}
.anchor-bar a:hover { background: rgba(77, 157, 255, .24); color: #fff; }
.anchor-tip { font-size: 11px; color: #7f9cb8; }
.sec-anchor { scroll-margin-top: 14px; }

.state-banner {
  display: flex; align-items: center; justify-content: space-between; gap: 10px; padding: 10px 14px;
  border-radius: var(--radius-md); font-size: 13px; background: var(--danger-soft); color: #fecaca;
  border: 1px solid rgba(248, 113, 113, .4);
}

/* ---------- KPI ---------- */
.kpis { display: grid; grid-template-columns: repeat(5, minmax(0, 1fr)); gap: 12px; transition: opacity .15s; }
.switching { opacity: .55; }
.kpi {
  background: #fff; border: 1px solid rgba(20, 32, 51, 0.06); border-radius: var(--radius-lg);
  padding: 12px 14px; box-shadow: var(--shadow-1); min-width: 0; cursor: default;
}
.k-label { font-size: 12px; color: var(--muted); }
.k-value { margin-top: 4px; font-size: 24px; line-height: 32px; font-weight: 600; letter-spacing: -0.4px; white-space: nowrap; }
.k-value small { font-size: 13px; font-weight: 500; color: var(--faint); margin-left: 1px; }
.trend { margin-top: 3px; font-size: 11px; color: var(--faint); display: flex; flex-wrap: wrap; gap: 2px 6px; align-items: baseline; line-height: 1.45; }
.delta { font-weight: 600; white-space: nowrap; }
.delta.good { color: var(--success); }
.delta.bad { color: var(--warning); }
.delta.flat { color: var(--faint); font-weight: 500; }
.kpi.ok .k-value { color: var(--success); }
.kpi.warn .k-value { color: var(--warning); }

.skeleton {
  position: relative; overflow: hidden; border-radius: 6px; background: rgba(255, 255, 255, .08);
}
.skeleton::after {
  content: ''; position: absolute; inset: 0;
  background: linear-gradient(90deg, transparent, rgba(255, 255, 255, .14), transparent);
  animation: shimmer 1.3s infinite;
}
@keyframes shimmer { from { transform: translateX(-100%); } to { transform: translateX(100%); } }
.sk-val { width: 62%; height: 26px; margin: 6px 0 6px; }
.sk-sub { width: 80%; height: 11px; }
.sk-line { height: 14px; margin: 6px 0; width: 96%; }
.sk-line.short { width: 60%; }
.sk-chart { width: 100%; height: 100%; border-radius: 10px; }
.chart-skeleton { display: block; }

/* ---------- 卡片 ---------- */
.grid { display: grid; grid-template-columns: minmax(0, 1.6fr) minmax(0, 1fr); gap: 16px; align-items: stretch; }
.grid3 { grid-column: 1 / -1; display: grid; grid-template-columns: minmax(0, 1fr) minmax(0, 1fr) minmax(0, 1.15fr); gap: 16px; }
.card {
  background: #fff; border: 1px solid rgba(20, 32, 51, 0.06); border-radius: var(--radius-xl);
  box-shadow: var(--shadow-2); padding: 14px 16px; min-width: 0; transition: opacity .15s;
}
.card-head { display: flex; align-items: center; justify-content: space-between; gap: 10px; flex-wrap: wrap; }
.card-head h3 { margin: 0; font-size: 14px; font-weight: 600; display: inline-flex; align-items: center; gap: 7px; }
.card-head span { font-size: 11px; color: var(--faint); }
.card-tools { display: inline-flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.card-hint { margin: 8px 0 0; font-size: 11px; color: var(--faint); }
.card-error { color: #fecaca; font-size: 12px; display: flex; align-items: center; justify-content: center; gap: 8px; padding: 16px 4px; }
.chart-card { display: flex; flex-direction: column; }
.chart { height: 250px; margin-top: 8px; }
.intent-chart { height: 178px; margin-top: 8px; }
.empty { padding: 26px 4px; text-align: center; font-size: 12px; color: var(--faint); }
.empty.sm { padding: 6px 0; font-size: 11.5px; text-align: left; }

/* ---------- AI 洞察 ---------- */
.insight-card {
  border-color: rgba(0, 212, 170, .38);
  background: linear-gradient(150deg, rgba(16, 62, 84, .82), rgba(14, 38, 66, .96)) !important;
}
.ai-badge {
  display: inline-flex; align-items: center; height: 18px; padding: 0 6px; border-radius: 5px;
  font-size: 10px; font-weight: 700; letter-spacing: .5px; color: #062a24; background: #5eead4;
}
.insight-body { margin-top: 8px; }
.insight-text { margin: 8px 0 0; font-size: 13.5px; line-height: 1.75; color: #e6f2ff; }
.insight-muted { font-size: 12px; color: var(--faint); }
.insight-error { font-size: 12px; color: #fecaca; display: flex; align-items: center; gap: 8px; }
.insight-updating { margin-top: 4px; font-size: 11px; color: var(--accent); }

/* ---------- 命中来源 ---------- */
.bars { margin-top: 12px; display: flex; flex-direction: column; gap: 8px; }
.bar-btn { display: block; width: 100%; padding: 4px 6px; margin: 0 -6px; border: 0; border-radius: 8px; background: transparent; text-align: left; cursor: pointer; color: inherit; font: inherit; }
.bar-btn:hover { background: rgba(77, 157, 255, .12); }
.bar-top { display: flex; align-items: center; gap: 6px; font-size: 12px; }
.dot { width: 8px; height: 8px; border-radius: 50%; background: #94a3b8; flex: none; }
.dot.src-rag { background: #34d399; }
.dot.src-rule_cited { background: #38bdf8; }
.dot.src-rule_miss { background: #fbbf24; }
.dot.src-fallback { background: #cbd5e1; }
.dot.src-llm { background: #6cb0ff; }
.bar-label { color: var(--ink-2); }
.bar-num { margin-left: auto; font-weight: 600; }
.track { margin-top: 5px; height: 6px; border-radius: 999px; background: #eef2f7; overflow: hidden; }
.track i { display: block; height: 100%; border-radius: 999px; background: #94a3b8; }
.track i.src-rag { background: #34d399; }
.track i.src-rule_cited { background: #38bdf8; }
.track i.src-rule_miss { background: #fbbf24; }
.track i.src-fallback { background: #cbd5e1; }
.track i.src-llm { background: #6cb0ff; }
.bar-foot { margin-top: 3px; font-size: 10.5px; color: var(--faint); text-align: right; }

/* ---------- 耗时分布 ---------- */
.buckets { display: flex; align-items: flex-end; justify-content: space-between; gap: 10px; height: 150px; margin-top: 14px; }
.bucket { flex: 1; display: flex; flex-direction: column; align-items: center; justify-content: flex-end; height: 100%; min-width: 0; }
.bucket-bar { width: 100%; height: 96px; display: flex; align-items: flex-end; justify-content: center; }
.bucket-bar i { width: 52%; border-radius: 6px 6px 2px 2px; background: linear-gradient(180deg, #93b4ff, #3b82f6); transition: height .2s; }
.bucket-num { margin-top: 6px; font-size: 12px; font-weight: 600; }
.bucket-label { font-size: 10.5px; color: var(--faint); white-space: nowrap; }

/* ---------- 运营概览 ---------- */
.ops { margin-top: 6px; display: grid; grid-template-columns: 1fr 1fr; gap: 0 14px; }
.op { padding: 8px 0; border-bottom: 1px solid var(--line-soft); min-width: 0; }
.op span { display: block; font-size: 11px; color: var(--muted); }
.op b { display: block; margin-top: 2px; font-size: 17px; font-weight: 600; letter-spacing: -0.3px; }
.op em { font-style: normal; font-size: 10.5px; color: var(--faint); }

/* ---------- 高频疑问规定 ---------- */
.confusion-body { margin-top: 6px; }
.conf-chart-wrap { min-height: 120px; }
.conf-chart { width: 100%; }
.conf-summary {
  display: flex; align-items: center; gap: 12px; flex-wrap: wrap; margin-top: 8px;
  padding-top: 9px; border-top: 1px solid var(--line-soft); font-size: 11px; color: var(--faint);
}
.conf-tip { color: var(--accent); }
.conf-summary .btn { margin-left: auto; }

/* ---------- 重复提问榜 ---------- */
.repeat-list { list-style: none; margin: 10px 0 0; padding: 0; display: flex; flex-direction: column; gap: 4px; }
.repeat-btn {
  display: flex; align-items: center; justify-content: space-between; gap: 10px; width: 100%;
  padding: 6px 8px; border: 0; border-radius: 8px; background: transparent; color: var(--ink-2);
  font-size: 12px; text-align: left; cursor: pointer;
}
.repeat-btn:hover { background: rgba(77, 157, 255, .12); color: var(--ink); }
.repeat-q { min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.repeat-btn em { flex: none; font-style: normal; color: var(--accent); font-weight: 600; font-size: 11.5px; }

/* ---------- 知识缺口 ---------- */
.gap-grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 14px; margin-top: 10px; }
.gap-col { min-width: 0; padding: 10px 12px; border-radius: 10px; background: rgba(29, 78, 216, 0.05); border: 1px solid rgba(126, 186, 246, .14); }
.gap-col b { font-size: 12px; color: var(--ink); }
.gap-tip { margin: 4px 0 8px; font-size: 11px; color: var(--muted); line-height: 1.5; }
.gap-col ul { list-style: none; margin: 0; padding: 0; display: flex; flex-direction: column; gap: 6px; }
.gap-col li { font-size: 11.5px; line-height: 1.5; color: var(--ink-2); }
.gap-item { display: flex; flex-direction: column; gap: 2px; }
.gap-q { display: flex; align-items: baseline; justify-content: space-between; gap: 8px; }
.q-link {
  min-width: 0; padding: 0; border: 0; background: transparent; color: var(--ink-2);
  font-size: 11.5px; line-height: 1.5; text-align: left; cursor: pointer; overflow-wrap: anywhere;
}
.q-link:hover { color: var(--accent-strong); text-decoration: underline; }
.gap-q em { flex: none; font-style: normal; font-size: 11px; color: var(--accent); font-weight: 600; }
.reg-link { align-self: flex-start; font-size: 11px; color: var(--accent); text-decoration: none; }
.reg-link:hover { text-decoration: underline; }
.down-reason { display: block; font-style: normal; color: var(--muted); font-size: 10.5px; }

/* ---------- 提问总库 ---------- */
.recent { padding-bottom: 8px; }
.update-hint { color: var(--accent); font-weight: 600; }
.lib-toolbar { display: flex; gap: 8px; margin: 12px 0 8px; flex-wrap: wrap; align-items: center; }
.lib-search {
  flex: 1 1 240px; min-width: 180px; height: 32px; padding: 0 10px;
  border: 1px solid var(--line); border-radius: 8px;
  background: rgba(255, 255, 255, .06); color: var(--ink); font-size: 12px; outline: none;
}
.lib-search::placeholder { color: var(--faint); }
.lib-search:focus { border-color: var(--accent); }
.lib-toolbar select {
  height: 32px; padding: 0 8px; border: 1px solid var(--line); border-radius: 8px;
  background: var(--surface); color: var(--ink); font-size: 12px; max-width: 100%;
}
.chips-row { display: flex; align-items: center; gap: 6px; flex-wrap: wrap; margin: 0 0 8px; }
.filter-chip {
  display: inline-flex; align-items: center; gap: 4px; height: 24px; padding: 0 4px 0 9px;
  border-radius: 999px; font-size: 11px; color: #bfe0ff; background: rgba(77, 157, 255, .16); border: 1px solid rgba(126, 186, 246, .28);
}
.chip-x { border: 0; background: transparent; color: inherit; cursor: pointer; width: 18px; height: 18px; border-radius: 50%; font-size: 13px; line-height: 1; display: inline-grid; place-items: center; }
.chip-x:hover { background: rgba(255, 255, 255, .16); }
.link-btn { border: 0; background: transparent; color: var(--warning); font-size: 11px; cursor: pointer; padding: 0 4px; }
.link-btn:hover { text-decoration: underline; }
.table { margin-top: 4px; transition: opacity .15s; }
.table.dim { opacity: .6; }
.thead, .trow {
  display: grid; grid-template-columns: 96px minmax(0, 1fr) 88px 44px 64px 58px; gap: 8px;
  align-items: center; padding: 8px 4px; font-size: 11.5px;
}
.thead { color: var(--faint); font-size: 10.5px; border-bottom: 1px solid var(--line-soft); }
.trow { border-bottom: 1px solid var(--line-soft); outline: none; }
.trow:focus-visible { box-shadow: inset 0 0 0 2px var(--accent); border-radius: 6px; }
.trow.open { background: rgba(77, 157, 255, .08); }
.right { justify-self: end; text-align: right; }
.when { font-size: 10.5px; color: var(--faint); white-space: nowrap; }
.q { color: var(--ink-2); overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.chip { display: inline-flex; height: 19px; align-items: center; padding: 0 7px; border-radius: 5px; font-size: 10px; white-space: nowrap; }
.chip.rag { color: var(--success); background: var(--success-soft); }
.chip.rule_cited { color: #7dd3fc; background: rgba(56, 189, 248, .14); }
.chip.rule_miss { color: var(--warning); background: var(--warning-soft); }
.chip.fallback { color: var(--muted); background: rgba(148, 163, 184, .16); }
.chip.llm { color: var(--muted); background: rgba(100, 116, 139, 0.2); }
.fb { font-size: 11px; color: var(--faint); white-space: nowrap; }
.fb.up { color: var(--success); }
.fb.down { color: var(--danger); }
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
.pager { display: flex; align-items: center; justify-content: flex-end; gap: 8px; margin-top: 10px; font-size: 11px; color: var(--faint); flex-wrap: wrap; }
.pager-info { margin-right: auto; }
.pager select, .pager input {
  height: 30px; border: 1px solid var(--line); border-radius: 8px; background: var(--surface); color: var(--ink); font-size: 12px; padding: 0 8px;
}
.page-input { width: 56px; text-align: center; }
.slow { color: var(--warning); }

/* ---------- 弹窗与提示（Teleport 到 body，需自带配色） ---------- */
.modal-mask { position: fixed; inset: 0; z-index: 200; background: rgba(2, 10, 20, .66); backdrop-filter: blur(2px); display: grid; place-items: center; padding: 16px; }
.modal-card { width: min(520px, 100%); background: #12283f; color: #e6f2ff; border: 1px solid rgba(126, 186, 246, .28); border-radius: 14px; box-shadow: 0 24px 70px rgba(0, 0, 0, .55); overflow: hidden; }
.modal-head { display: flex; align-items: center; justify-content: space-between; padding: 14px 18px; border-bottom: 1px solid rgba(126, 186, 246, .16); }
.modal-head h3 { margin: 0; font-size: 15px; font-weight: 600; }
.modal-x { border: 0; background: transparent; color: #9fbcd9; font-size: 20px; line-height: 1; cursor: pointer; padding: 2px 6px; border-radius: 6px; }
.modal-x:hover { background: rgba(255, 255, 255, .1); color: #fff; }
.modal-body { padding: 14px 18px; font-size: 12.5px; line-height: 1.7; }
.modal-row { display: flex; gap: 10px; align-items: baseline; margin: 0 0 6px; }
.modal-row span { flex: none; width: 64px; color: #8fb0cf; font-size: 12px; }
.modal-row b { color: #eaf3ff; font-weight: 600; overflow-wrap: anywhere; }
.modal-note { margin: 0 0 10px; color: #8fb0cf; font-size: 11.5px; }
.check-row { display: flex; align-items: flex-start; gap: 8px; padding: 8px 10px; margin: 6px 0; border: 1px solid rgba(126, 186, 246, .18); border-radius: 8px; background: rgba(255, 255, 255, .04); cursor: pointer; }
.check-row input { margin-top: 5px; accent-color: #4d9dff; }
.check-row em { display: block; font-style: normal; color: #8fb0cf; font-size: 11px; }
.modal-tip { margin: 10px 0 0; padding: 8px 10px; border-radius: 8px; background: rgba(245, 158, 11, .1); color: #fcd9a0; font-size: 11.5px; }
.modal-foot { display: flex; justify-content: flex-end; gap: 8px; padding: 12px 18px 16px; }
.modal-foot .btn { height: 32px; background: rgba(255, 255, 255, .06); border-color: rgba(122, 180, 240, .24); color: #dbeaff; box-shadow: none; }
.modal-foot .btn.primary { background: linear-gradient(140deg, #3b8dff, #1d63d6); border-color: rgba(140, 196, 255, .45); color: #fff; }
.toast {
  position: fixed; left: 50%; bottom: 32px; transform: translateX(-50%); z-index: 220;
  padding: 9px 16px; border-radius: 10px; font-size: 12.5px; color: #eaf3ff;
  background: rgba(13, 39, 69, .96); border: 1px solid rgba(126, 186, 246, .32); box-shadow: 0 14px 36px rgba(0, 0, 0, .45);
  max-width: calc(100vw - 32px);
}

/* ---------- 响应式 ---------- */
@media (max-width: 1280px) {
  .kpis { grid-template-columns: repeat(3, minmax(0, 1fr)); }
}
@media (max-width: 1180px) {
  .grid { grid-template-columns: 1fr; }
  .grid3 { grid-template-columns: 1fr; }
}
@media (max-width: 900px) {
  .gap-grid { grid-template-columns: 1fr; }
  .kpis { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
@media (max-width: 680px) {
  .kpis { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .kpis .kpi:last-child { grid-column: 1 / -1; }
  .anchor-bar { flex-wrap: nowrap; overflow-x: auto; padding-bottom: 2px; }
  .anchor-bar a { flex: none; }
  .anchor-tip { display: none; }
  .lib-toolbar { flex-direction: column; align-items: stretch; }
  .lib-toolbar .lib-search { flex: none; width: 100%; }
  .lib-toolbar select { width: 100%; }
  .lib-toolbar .btn { width: 100%; }
  .lib-table .thead { display: none; }
  .lib-table .trow {
    display: flex; flex-wrap: wrap; align-items: center; gap: 4px 8px;
    padding: 10px 6px; grid-template-columns: none;
  }
  .lib-table .trow .when { order: 1; }
  .lib-table .trow .chip { order: 2; }
  .lib-table .trow .fb { order: 3; margin-left: auto; }
  .lib-table .trow .q { order: 5; flex: 1 1 100%; white-space: normal; overflow: visible; display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; font-size: 13px; line-height: 1.55; }
  .lib-table .trow > .right { order: 4; font-size: 11px; color: var(--faint); }
  .lib-table .trow > span:nth-of-type(4)::before { content: '引用 '; }
  .lib-table .trow > span:nth-of-type(5)::before { content: '耗时 '; }
  .lib-detail { margin: 0 0 10px; }
  .pager { justify-content: space-between; }
  .pager-info { flex: 1 1 100%; }
  .conf-chart-wrap { overflow-x: auto; }
  .chart { height: 220px; }
}
</style>