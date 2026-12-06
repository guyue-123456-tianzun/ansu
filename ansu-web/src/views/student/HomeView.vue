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
      <nav class="desk-nav" aria-label="学生端导航">
        <button class="on" @click="router.push('/m/home')">首页</button>
        <button @click="router.push('/m/notifications')">通知<span v-if="overview?.unread_notifications" class="nav-dot">{{ overview.unread_notifications }}</span></button>
        <button @click="goRepairs">报修</button>
        <button @click="goQa">问规定</button>
      </nav>
      <div class="right">
        <button
          class="icon-btn"
          :aria-label="overview?.unread_notifications ? `通知，${overview.unread_notifications} 条未读` : '通知'"
          @click="router.push('/m/notifications')"
        >
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor"><path d="M6 17h12l-1.4-2.2V10a4.6 4.6 0 0 0-9.2 0v4.8L6 17Z" stroke-width="1.7" stroke-linejoin="round" /><path d="M10.2 20a2 2 0 0 0 3.6 0" stroke-width="1.7" stroke-linecap="round" /></svg>
          <span v-if="overview?.unread_notifications" class="badge" aria-hidden="true">{{ overview.unread_notifications }}</span>
        </button>
        <button class="avatar" @click="profileOpen = true">{{ avatarLetter }}</button>
      </div>
    </header>

    <div class="m-scroll">
      <div class="col main-col">
        <!-- Hero -->
        <section class="hero" :class="overview?.dorm?.status">
          <span class="glow" />
          <div class="hero-top">
            <div class="dorm">
              {{ overview?.dorm?.room_no ?? '——' }} 宿舍
              <span class="b">· 1 号楼</span>
            </div>
            <span class="chip" :class="statusChipClass">
              <span class="chip-dot" />{{ statusShortText }}
            </span>
          </div>

          <div class="power">
            <span class="v num">{{ overview?.power_w ?? '--' }}</span><span class="u">W</span>
            <div v-if="overThreshold > 0" class="chg">
              <b>超过阈值 {{ overThreshold }}W</b>
              阈值 {{ Math.round(overview.active_alert.threshold) }}W
            </div>
          </div>

          <svg class="hero-wave" viewBox="0 0 390 78" fill="none" preserveAspectRatio="none" aria-hidden="true">
            <defs>
              <linearGradient id="hw" x1="0" y1="0" x2="0" y2="1">
                <stop offset="0%" stop-color="#38bdf8" stop-opacity=".28" />
                <stop offset="100%" stop-color="#38bdf8" stop-opacity="0" />
              </linearGradient>
            </defs>
            <path d="M0 66 L150 66 L166 66 L172 40 L178 66 L196 66 L260 66 L268 64 L274 26 L280 64 L294 66 L390 66 L390 78 L0 78 Z" fill="url(#hw)" />
            <path d="M0 66 L150 66 L166 66 L172 40 L178 66 L196 66 L260 66 L268 64 L274 26 L280 64 L294 66 L390 66" stroke="#7cc9f2" stroke-width="1.3" opacity=".7" />
          </svg>

          <div class="hero-stats">
            <div class="hs"><div class="k">今日用电</div><div class="v num">{{ energyValue(overview?.today_kwh) }} <small>{{ energyUnit(overview?.today_kwh) }}</small></div></div>
            <div class="hs"><div class="k">信用分</div><div class="v num">{{ overview?.dorm?.credit_score ?? 100 }} <small>/ 100</small></div></div>
            <div class="hs"><div class="k">累计违规</div><div class="v num">{{ overview?.dorm?.violation_count ?? 0 }} <small>次</small></div></div>
          </div>

          <div v-if="overview?.recovery" class="recover">
            <div class="r-top">
              <svg width="13" height="13" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="8.5" stroke="#9bd8f7" stroke-width="1.8" /><path d="M12 7.5V12l3 2" stroke="#9bd8f7" stroke-width="1.8" stroke-linecap="round" /></svg>
              危险负载已自动撤除，<b>{{ recoveryLeft > 0 ? `${recoveryLeft} 秒后恢复供电` : '正在恢复供电' }}</b>
              <span class="time num">{{ countdownText }}</span>
            </div>
            <div class="bar"><i :style="{ width: recoveryProgress + '%' }" /></div>
          </div>

          <div v-else-if="isLocked" class="recover lock">
            <div class="r-top">
              <svg width="13" height="13" viewBox="0 0 24 24" fill="none"><rect x="5" y="10" width="14" height="10" rx="2.5" stroke="#ffd7a8" stroke-width="1.8" /><path d="M8.4 10V7.6a3.6 3.6 0 0 1 7.2 0V10" stroke="#ffd7a8" stroke-width="1.8" /></svg>
              宿舍已锁定，<b>{{ lockRemainingText(overview?.dorm?.lock_until) }}</b>
              <span class="time num">需管理员解锁</span>
            </div>
          </div>
        </section>

        <!-- 告警卡 -->
        <section
          v-if="overview?.active_alert"
          class="mcard alert-card"
          role="button"
          tabindex="0"
          @click="openAlert"
          @keydown.enter="openAlert"
        >
          <div class="alert-icon">
            <svg viewBox="0 0 24 24" fill="none"><path d="M12 3.2 21 19H3L12 3.2Z" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" /><path d="M12 9v4.2" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" /><circle cx="12" cy="16.2" r="1" fill="currentColor" /></svg>
          </div>
          <div class="alert-main">
            <div class="row1">
              <span class="ttl">{{ overview.active_alert.title }}</span>
              <span class="chip small" :class="alertStatusChip">{{ alertStatusText(overview.active_alert.status) }}</span>
            </div>
            <div class="desc">{{ alertDesc }}</div>
            <div class="foot">
              <span class="tm">{{ shortTime(overview.active_alert.created_at) }} · 证据 8 条</span>
              <span class="go">查看证据
                <svg viewBox="0 0 24 24" fill="none"><path d="M9 5.5 15.5 12 9 18.5" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" /></svg>
              </span>
            </div>
          </div>
        </section>
        <section v-else class="mcard empty-card">
          <strong>当前没有告警</strong>
          <p>宿舍用电状态正常。系统会持续监测功率、阻性负载与漏电，异常时这里会第一时间出现提醒。</p>
        </section>

        <div v-if="error" class="state-banner" role="alert">
          <span>数据加载失败：{{ error }}</span>
          <button class="retry" @click="refresh">重试</button>
        </div>

        <section class="mcard trend">
          <div class="card-h">
            <h3>近 30 分钟负荷</h3>
            <span class="more"><i class="live-dot" />{{ loadSeries.length ? `${loadSeries.length} 个采样点 · 3s 刷新` : '实时刷新' }}</span>
          </div>
          <div v-if="spark" class="spark">
            <svg viewBox="0 0 560 96" preserveAspectRatio="none" role="img" :aria-label="`近 30 分钟负荷曲线，当前 ${spark.last} 千瓦`">
              <defs>
                <linearGradient id="sparkFill" x1="0" y1="0" x2="0" y2="1">
                  <stop offset="0" stop-color="#1d4ed8" stop-opacity=".18" />
                  <stop offset="1" stop-color="#1d4ed8" stop-opacity="0" />
                </linearGradient>
              </defs>
              <line
                v-for="(g, i) in spark.grid"
                :key="i"
                x1="0"
                x2="560"
                :y1="g"
                :y2="g"
                stroke="#e8eef6"
                stroke-width="1"
                vector-effect="non-scaling-stroke"
              />
              <line
                v-if="spark.showLimit"
                x1="0"
                x2="560"
                :y1="spark.limitY"
                :y2="spark.limitY"
                stroke="var(--warning)"
                stroke-width="1"
                stroke-dasharray="4 4"
                vector-effect="non-scaling-stroke"
              />
              <path :d="spark.area" fill="url(#sparkFill)" />
              <path :d="spark.line" fill="none" stroke="var(--accent)" stroke-width="2" vector-effect="non-scaling-stroke" />
            </svg>
            <div class="spark-foot">
              <span>峰值 {{ spark.peak }} kW</span>
              <span v-if="spark.showLimit">虚线：回路阈值 {{ spark.limitLabel }} kW</span>
              <span v-else>回路阈值 {{ spark.limitLabel }} kW（量程外）</span>
              <span>当前 {{ spark.last }} kW</span>
            </div>
          </div>
          <div v-else class="mini-empty">暂无负荷数据，请检查电表采集是否正常。</div>
        </section>

        <section class="mcard recent">
          <div class="card-h">
            <h3>最近告警</h3>
            <span class="more">{{ recentAlerts.length ? `最近 ${recentAlerts.length} 条` : '' }}</span>
          </div>
          <div v-if="!recentAlerts.length" class="mini-empty">暂无历史告警。系统每 3 秒刷新一次用电数据，异常会自动留痕。</div>
          <button
            v-for="a in recentAlerts"
            :key="a.id"
            class="recent-row"
            @click="router.push(`/m/alerts/${a.id}`)"
          >
            <span class="rdot" :class="a.level" />
            <span class="rmain">
              <b>{{ typeText(a.alert_type) }}</b>
              <span>{{ shortTime(a.created_at) }} · 触发 {{ Math.round(a.trigger_value) }}W</span>
            </span>
            <span class="rstat">{{ alertStatusText(a.status) }}</span>
          </button>
        </section>

        <section class="mcard energy">
          <div class="card-h">
            <h3>本月用电对比</h3>
            <span class="more">{{ energy?.month_label || '' }}</span>
          </div>
          <template v-if="energy">
            <div class="e-grid">
              <div><span class="e-k">本月累计</span><b>{{ energy.month_kwh }}<small>kWh</small></b></div>
              <div><span class="e-k">日均</span><b>{{ energy.avg_daily_kwh }}<small>kWh</small></b></div>
              <div><span class="e-k">较上月</span><b :class="deltaClass">{{ deltaText }}</b></div>
            </div>
            <div class="e-bars" role="img" :aria-label="dailyAria">
              <div v-for="d in energy.daily" :key="d.date" class="e-bar">
                <i :class="{ today: d.today }" :style="{ height: barHeight(d.kwh) }" />
                <span>{{ d.label }}</span>
              </div>
            </div>
            <p v-if="energyDaysWithData < 2" class="energy-hint">
              本月仅记录 {{ energyDaysWithData }} 天，数据满 2 天后即可看出逐日对比趋势。
            </p>
          </template>
          <div v-else class="mini-empty">本月还没有用电数据，电表采集后会自动显示。</div>
        </section>
      </div>

      <div class="col side-col">
        <!-- 今日概览 -->
        <section class="mcard">
          <div class="card-h">
            <h3>今日概览</h3>
            <span class="more">{{ clock }} 更新</span>
          </div>
          <div class="ov-grid">
            <div class="ov"><div class="k">当前功率</div><div class="v num" :class="{ danger: overThreshold > 0 }">{{ overview?.power_w ?? 0 }}<small>W</small></div></div>
            <div class="ov"><div class="k">今日用电</div><div class="v num">{{ energyValue(overview?.today_kwh) }}<small>{{ energyUnit(overview?.today_kwh) }}</small></div></div>
            <div class="ov"><div class="k">累计违规</div><div class="v num">{{ overview?.dorm?.violation_count ?? 0 }}<small>次</small></div></div>
            <div class="ov"><div class="k">安全评分</div><div class="v num">{{ overview?.dorm?.credit_score ?? 100 }}<small>/ 100</small></div></div>
          </div>
        </section>

        <!-- 信用分 -->
        <section class="mcard credit">
          <div class="card-h">
            <h3>信用分</h3>
            <span class="chip accent">本月 {{ monthDeltaText }}</span>
          </div>
          <div class="score-row">
            <span class="n num">{{ overview?.dorm?.credit_score ?? 100 }}</span>
            <span class="d">/ 100</span>
            <span class="tag label">{{ creditLevel }}</span>
          </div>
          <div class="progress"><i :style="{ width: (overview?.dorm?.credit_score ?? 100) + '%' }" /></div>
          <p class="label tip-line">基础 100 分 · 学习 +3/次 · 申诉通过撤销扣分</p>
        </section>

        <section class="mcard quick">
          <div class="card-h"><h3>快捷入口</h3></div>
          <div class="qgrid">
            <button @click="goRepairs"><b>报修</b><span>插座 / 跳闸</span></button>
            <button @click="goQa"><b>问规定</b><span>条款问答</span></button>
            <button @click="router.push('/m/notifications')"><b>通知</b><span>{{ overview?.unread_notifications ?? 0 }} 条未读</span></button>
          </div>
        </section>

        <section class="mcard learn">
          <div class="card-h">
            <h3>最近学习</h3>
            <span class="more">{{ learnRecords.length ? `共 ${learnRecords.length} 次` : '' }}</span>
          </div>
          <div v-if="!learnRecords.length" class="mini-empty">完成安全学习后，成绩、卷别和信用分变化会记录在这里。</div>
          <div v-for="r in learnRecords.slice(0, 3)" :key="r.id" class="learn-row">
            <span class="lscore" :class="{ pass: r.passed }">{{ r.score }}</span>
            <span class="lmain"><b>{{ r.course_id }}</b><span>{{ r.paper_variant }} 卷 · 第 {{ r.attempt_no }} 次</span></span>
            <span class="lwhen">{{ shortTime(r.completed_at) }}</span>
          </div>
        </section>

        <!-- 建议 -->
        <section class="tips">
          <div class="ti">
            <svg viewBox="0 0 24 24" fill="none"><path d="M12 3.3a6 6 0 0 0-3.6 10.8V17h7.2v-2.9A6 6 0 0 0 12 3.3Z" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" /><path d="M9.6 20h4.8" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" /></svg>
          </div>
          <div class="tx">
            <b>下一步：</b>
            <template v-if="isLocked">锁定期间只能等待管理员解锁；解锁后可提交申诉或完成安全学习。</template>
            <template v-else-if="overview?.recovery">设备已撤除，等待恢复供电；恢复后仍可通过学习或申诉处理本次违规。</template>
            <template v-else>点告警卡片进详情：可“已撤除 / 提交申诉 / 安全学习”；宿管会在申诉工作台复核。</template>
          </div>
          <button class="tips-link" @click="goRepairs">我要报修 →</button>
        </section>
      </div>

      <section class="mcard tips-wide">
        <div class="card-h">
          <h3>用电小贴士</h3>
          <button class="more link" @click="goQa">问规定 →</button>
        </div>
        <div class="tip-grid">
          <div><b>拔掉不用的电器</b><span>待机也会发热，长期不用建议断电。</span></div>
          <div><b>焦味先断电</b><span>插座发烫、有焦味，立即停用并报修。</span></div>
          <div><b>大功率错峰</b><span>吹风机、热水壶不要同时开。</span></div>
        </div>
      </section>
    </div>

    <!-- 底部导航 -->
    <nav class="m-tabbar">
      <button class="tab active" @click="router.push('/m/home')">
        <svg viewBox="0 0 24 24" fill="none"><path d="M4 20V9.5L12 4l8 5.5V20" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round" /><path d="M9.5 20v-5h5v5" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round" /></svg>
        首页<span class="dot-ind" />
      </button>
      <button class="tab" @click="router.push('/m/notifications')">
        <svg viewBox="0 0 24 24" fill="none"><path d="M6 17h12l-1.4-2.2V10a4.6 4.6 0 0 0-9.2 0v4.8L6 17Z" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" /><path d="M10.2 20a2 2 0 0 0 3.6 0" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" /></svg>
        通知<span v-if="overview?.unread_notifications" class="tab-badge">{{ overview.unread_notifications }}</span>
      </button>
      <button class="tab" @click="profileOpen = true">
        <svg viewBox="0 0 24 24" fill="none"><circle cx="12" cy="8" r="3.4" stroke="currentColor" stroke-width="1.7" /><path d="M5 20c.6-3.6 3.4-5.5 7-5.5s6.4 1.9 7 5.5" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" /></svg>
        我的
      </button>
    </nav>

    <!-- 我的 -->
    <div v-if="profileOpen" class="sheet-mask" @click.self="profileOpen = false">
      <div class="sheet">
        <div class="sheet-bar" />
        <div class="sheet-user">
          <div class="avatar lg">{{ avatarLetter }}</div>
          <div>
            <div class="sheet-name">{{ auth.user?.display_name || '用户' }}</div>
            <div class="label">{{ roleText }} · {{ overview?.dorm?.room_no ?? '——' }} 宿舍</div>
          </div>
        </div>
        <div class="sheet-row"><span>未读通知</span><b>{{ overview?.unread_notifications ?? 0 }} 条</b></div>
        <button class="sheet-row link-row" @click="goQa">
          <span>问规定</span><b>违规判定 / 恢复 / 信用 →</b>
        </button>
        <button class="sheet-row link-row" @click="goRepairs">
          <span>报修工单</span><b>插座 / 跳闸 / 发热 →</b>
        </button>
        <div class="sheet-row"><span>累计违规</span><b>{{ overview?.dorm?.violation_count ?? 0 }} 次</b></div>
        <div class="sheet-row"><span>信用分</span><b>{{ overview?.dorm?.credit_score ?? 100 }} / 100</b></div>
        <button class="sheet-logout" @click="logout">退出登录</button>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import http from '../../api/http'
import { useAuthStore } from '../../stores/auth'
import { alertStatusText, dormStatusText, lockRemainingText } from '../../utils/labels'

const router = useRouter()
const auth = useAuthStore()
const overview = ref<any>(null)
const loading = ref(true)
const error = ref('')
const profileOpen = ref(false)
const clock = ref('')
let timer: number | undefined

const avatarLetter = computed(() => (auth.user?.role === 'student' ? '学' : (auth.user?.display_name || '安').slice(-2)))

const isLocked = computed(() => overview.value?.dorm?.status === 'locked')

const statusShortText = computed(() => {
  const s = overview.value?.dorm?.status
  if (!s) return '加载中'
  return dormStatusText(s)
})
const statusChipClass = computed(() => {
  const s = overview.value?.dorm?.status
  if (s === 'cut_off') return 'danger'
  if (s === 'warned') return 'warn'
  if (s === 'locked') return 'lock'
  return 'ok'
})
const alertStatusChip = computed(() => {
  const s = overview.value?.active_alert?.status
  if (s === 'resolved' || s === 'closed') return 'ok'
  if (s === 'reviewing') return 'info'
  return 'warn'
})
const alertDesc = computed(() => {
  const a = overview.value?.active_alert
  if (!a) return ''
  const t = Math.round(a.trigger_value || 0)
  const th = Math.round(a.threshold || 500)
  return `功率由 32W 持续升至 ${t}W，超过安全阈值 ${th}W，系统已在 5 秒内完成分闸。`
})
const overThreshold = computed(() => {
  const a = overview.value?.active_alert
  if (!a) return 0
  return Math.max(0, Math.round((a.trigger_value || 0) - (a.threshold || 0)))
})

const loadSeries = ref<Array<{ ts: string; kw: number }>>([])
const recentAlerts = ref<any[]>([])
const learnRecords = ref<any[]>([])
let extrasTimer: number | undefined
let loadTimer: number | undefined

const limitKw = computed(() => (Number(overview.value?.dorm?.policy_limit_w) || 1500) / 1000)

const energy = ref<any>(null)
const energyMax = computed(() => {
  const values = (energy.value?.daily || []).map((d: any) => Number(d.kwh) || 0)
  return Math.max(...values, 0.05)
})
const deltaText = computed(() => {
  const delta = energy.value?.delta_pct
  if (delta === null || delta === undefined) return '上月无数据'
  if (delta === 0) return '持平'
  return `${delta > 0 ? '+' : ''}${delta}%`
})
const deltaClass = computed(() => {
  const delta = energy.value?.delta_pct
  if (delta === null || delta === undefined || delta === 0) return 'flat'
  return delta > 0 ? 'up' : 'down'
})
const dailyAria = computed(() => {
  const rows = (energy.value?.daily || []).map((d: any) => `${d.label} ${d.kwh} 千瓦时`)
  return `近 7 天用电：${rows.join('，')}`
})
const energyDaysWithData = computed(() =>
  (energy.value?.daily || []).filter((d: any) => Number(d.kwh) > 0).length,
)

function barHeight(kwh: number) {
  return Math.max(4, Math.round((Number(kwh) || 0) / energyMax.value * 46)) + 'px'
}

const spark = computed(() => {
  const values = loadSeries.value.map((x) => x.kw)
  if (values.length < 2) return null
  const width = 560
  const height = 96
  const pad = 10
  const peak = Math.max(...values)
  const dataMax = Math.max(peak, 0.05)
  // 正常用电远低于回路阈值时，自适应放大数据；阈值线移到图外，避免整条线贴底
  const showLimit = limitKw.value <= dataMax * 2.2
  const max = showLimit
    ? Math.max(limitKw.value * 1.05, dataMax * 1.2)
    : dataMax * 1.3
  const step = width / (values.length - 1)
  const y = (v: number) => height - pad - (v / max) * (height - pad * 2)
  const points = values.map((v, i) => [i * step, y(v)])
  const line = points.map(([px, py], i) => `${i ? 'L' : 'M'}${px.toFixed(1)},${py.toFixed(1)}`).join(' ')
  const area = `M0,${height - pad} ${line.replace('M', 'L')} L${width},${height - pad} Z`
  return {
    line,
    area,
    peak: peak.toFixed(2),
    last: values[values.length - 1].toFixed(2),
    showLimit,
    limitY: showLimit ? y(limitKw.value).toFixed(1) : 0,
    limitLabel: limitKw.value.toFixed(2),
    grid: [0.25, 0.5, 0.75].map((ratio) => height - pad - ratio * (height - pad * 2)),
  }
})

async function fetchLoad() {
  const dormId = auth.user?.dorm_id ?? overview.value?.dorm_id
  if (!dormId) return
  try {
    const res: any = await http.get('/load', { params: { dormId, minutes: 30 } })
    const rows = res.data || []
    loadSeries.value = rows.map((r: any) => ({
      ts: r.ts,
      kw: Number(r.p_w ?? (Number(r.p_active_kw) * 1000)) / 1000 || 0,
    }))
  } catch {
    // keep the last good series; overview shows the connection error
  }
}

async function fetchExtras() {
  const dormId = auth.user?.dorm_id ?? overview.value?.dorm_id
  if (!dormId) return
  const results = await Promise.allSettled([
    http.get('/student/alerts', { params: { limit: 4 } }),
    http.get('/student/learning/records'),
    http.get('/student/energy/summary'),
  ])
  if (results[0].status === 'fulfilled') {
    recentAlerts.value = (results[0].value as any).data || []
  }
  if (results[1].status === 'fulfilled') {
    learnRecords.value = (results[1].value as any).data || []
  }
  if (results[2].status === 'fulfilled') {
    energy.value = (results[2].value as any).data || null
  }
}

function typeText(type: string) {
  return ({ resistive: '阻性负载', leakage: '漏电', overload: '总功率超限', temp: '温度异常' } as Record<string, string>)[type] || type
}

const nowTick = ref(Date.now())
let tickTimer: number | undefined
const recoveryLeft = computed(() => {
  const at = overview.value?.recovery?.recover_at
  if (!at) return 0
  const end = new Date(at).getTime()
  if (Number.isNaN(end)) return 0
  return Math.max(0, Math.ceil((end - nowTick.value) / 1000))
})
const recoveryTotal = computed(() => {
  const info = overview.value?.recovery
  if (!info?.recover_at || !info?.started_at) return 30
  const span = (new Date(info.recover_at).getTime() - new Date(info.started_at).getTime()) / 1000
  return span > 0 ? Math.round(span) : 30
})
const recoveryProgress = computed(() => {
  const total = recoveryTotal.value
  return Math.min(100, Math.max(0, Math.round(((total - recoveryLeft.value) / total) * 100)))
})
const countdownText = computed(() => {
  const left = recoveryLeft.value
  return `00:${String(left).padStart(2, '0')}`
})

const monthDeltaText = computed(() => {
  const delta = overview.value?.credit_month_delta ?? 0
  return delta >= 0 ? `+${delta}` : String(delta)
})
const creditLevel = computed(() => {
  const score = overview.value?.dorm?.credit_score ?? 100
  if (score >= 90) return '良好'
  if (score >= 75) return '一般'
  return '需改善'
})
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

function energyValue(value?: number) {
  const n = Number(value) || 0
  return n < 0.1 ? Math.round(n * 1000) : Math.round(n * 10) / 10
}

function energyUnit(value?: number) {
  return (Number(value) || 0) < 0.1 ? 'Wh' : 'kWh'
}

function shortTime(value?: string) {
  if (!value) return ''
  const date = new Date(value)
  return Number.isNaN(date.getTime()) ? value : date.toLocaleTimeString('zh-CN', { hour12: false })
}

async function refresh() {
  if (!overview.value) loading.value = true
  try {
    const res: any = await http.get('/student/overview')
    overview.value = res.data
    error.value = ''
  } catch (e: any) {
    error.value = e?.response?.data?.message || '网络异常，请检查后端是否启动'
  } finally {
    loading.value = false
  }
}

function openAlert() {
  const id = overview.value?.active_alert?.id
  if (id) router.push(`/m/alerts/${id}`)
}

function goQa() {
  profileOpen.value = false
  router.push('/m/qa')
}

function goRepairs() {
  profileOpen.value = false
  router.push('/m/repairs')
}

function logout() {
  profileOpen.value = false
  auth.logout()
  router.push('/login')
}

function updateClock() {
  const d = new Date()
  clock.value = d.toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit', hour12: false })
  nowTick.value = d.getTime()
}

onMounted(() => {
  updateClock()
  refresh()
  fetchLoad()
  fetchExtras()
  timer = window.setInterval(refresh, 1500)
  tickTimer = window.setInterval(updateClock, 500)
  loadTimer = window.setInterval(fetchLoad, 3000)
  extrasTimer = window.setInterval(fetchExtras, 15000)
})

onUnmounted(() => {
  if (timer) window.clearInterval(timer)
  if (tickTimer) window.clearInterval(tickTimer)
  if (extrasTimer) window.clearInterval(extrasTimer)
  if (loadTimer) window.clearInterval(loadTimer)
})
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
.brand {
  display: flex;
  align-items: center;
  gap: 9px;
}
.logo {
  width: 30px;
  height: 30px;
  border-radius: 9px;
  display: grid;
  place-items: center;
  background: linear-gradient(145deg, var(--navy-3), var(--navy));
  box-shadow: 0 6px 16px rgba(11, 37, 69, 0.28);
  flex: none;
}
.logo svg {
  width: 17px;
  height: 17px;
}
.brand .t {
  font-size: 15px;
  font-weight: 600;
  letter-spacing: 0.2px;
}
.brand .s {
  font-size: 9.5px;
  color: var(--faint);
  letter-spacing: 0.5px;
  margin-top: -2px;
}
.right {
  display: flex;
  align-items: center;
  gap: 8px;
}
.icon-btn {
  position: relative;
  width: 32px;
  height: 32px;
  border-radius: 9px;
  background: #fff;
  border: 1px solid var(--line);
  display: grid;
  place-items: center;
  color: var(--ink-2);
  cursor: pointer;
}
.icon-btn svg {
  width: 17px;
  height: 17px;
}
.badge {
  position: absolute;
  top: -5px;
  right: -5px;
  min-width: 17px;
  height: 17px;
  padding: 0 4px;
  border-radius: 9px;
  background: var(--danger);
  color: #fff;
  font-size: 10px;
  font-weight: 600;
  display: grid;
  place-items: center;
  border: 2px solid #fff;
}
.avatar {
  width: 31px;
  height: 31px;
  border-radius: 50%;
  border: 0;
  background: var(--info-soft);
  color: var(--ink-2);
  display: grid;
  place-items: center;
  font-size: 11px;
  font-weight: 600;
  cursor: pointer;
}
.avatar.lg {
  width: 46px;
  height: 46px;
  font-size: 14px;
}

.m-scroll {
  flex: 1;
  padding: 6px 16px 84px;
  min-width: 0;
}
.col {
  display: flex;
  flex-direction: column;
  gap: 0;
}

/* ---------- Hero ---------- */
.hero {
  position: relative;
  overflow: hidden;
  border-radius: 22px;
  padding: 16px 16px 14px;
  color: #fff;
  background: radial-gradient(130% 120% at 92% 0%, #17497e 0%, #0b2545 58%, #081c36 100%);
  box-shadow: 0 16px 34px rgba(11, 37, 69, 0.26);
}
.hero.cut_off {
  background: radial-gradient(130% 120% at 92% 0%, #7f1d1d 0%, #5c1414 58%, #401010 100%);
}
.hero.warned {
  background: radial-gradient(130% 120% at 92% 0%, #7c3a0b 0%, #5a2a08 58%, #3f1d05 100%);
}
.hero.locked {
  background: radial-gradient(130% 120% at 92% 0%, #3b4a5f 0%, #24344a 58%, #16233a 100%);
}
.hero::after {
  content: '';
  position: absolute;
  inset: 0;
  background-image: radial-gradient(rgba(255, 255, 255, 0.1) 1px, transparent 1px);
  background-size: 22px 22px;
  opacity: 0.35;
  -webkit-mask-image: radial-gradient(80% 60% at 80% 10%, #000, transparent 75%);
  mask-image: radial-gradient(80% 60% at 80% 10%, #000, transparent 75%);
  pointer-events: none;
}
.glow {
  position: absolute;
  width: 220px;
  height: 220px;
  right: -80px;
  top: -100px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(56, 189, 248, 0.28), transparent 68%);
}
.hero-top {
  position: relative;
  z-index: 2;
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.hero-top .dorm {
  font-size: 13px;
  font-weight: 600;
  letter-spacing: 0.2px;
  display: flex;
  align-items: center;
  gap: 7px;
}
.hero-top .dorm .b {
  font-size: 10.5px;
  color: rgba(255, 255, 255, 0.5);
  font-weight: 400;
}
.chip {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  height: 24px;
  padding: 0 9px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 500;
  white-space: nowrap;
}
.hero .chip.danger {
  color: #ffc9c9;
  background: rgba(248, 113, 113, 0.16);
  border: 1px solid rgba(248, 113, 113, 0.25);
}
.hero .chip.warn {
  color: #ffe0b3;
  background: rgba(245, 158, 11, 0.16);
  border: 1px solid rgba(245, 158, 11, 0.28);
}
.hero .chip.lock {
  color: #ffe3b8;
  background: rgba(255, 255, 255, 0.1);
  border: 1px solid rgba(255, 255, 255, 0.16);
}
.hero .chip.ok {
  color: #c7f2d6;
  background: rgba(21, 128, 61, 0.18);
  border: 1px solid rgba(21, 128, 61, 0.3);
}
.chip-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: currentColor;
}
.power {
  position: relative;
  z-index: 2;
  margin-top: 8px;
  display: flex;
  align-items: flex-end;
  gap: 6px;
}
.power .v {
  font-size: 46px;
  line-height: 1;
  font-weight: 600;
  letter-spacing: -2px;
}
.power .u {
  font-size: 16px;
  font-weight: 500;
  color: rgba(255, 255, 255, 0.55);
  margin-bottom: 7px;
  letter-spacing: 0.5px;
}
.power .chg {
  margin-left: auto;
  margin-bottom: 5px;
  text-align: right;
  font-size: 10.5px;
  color: rgba(255, 255, 255, 0.45);
  line-height: 1.5;
}
.power .chg b {
  display: block;
  font-size: 12px;
  color: #ffb4b4;
  font-weight: 500;
}
.hero-wave {
  position: absolute;
  left: 0;
  right: 0;
  bottom: 58px;
  height: 78px;
  opacity: 0.45;
  z-index: 1;
  pointer-events: none;
}
.hero-stats {
  position: relative;
  z-index: 2;
  display: flex;
  margin-top: 8px;
  padding-top: 8px;
  border-top: 1px solid rgba(255, 255, 255, 0.1);
}
.hs {
  flex: 1;
}
.hs + .hs {
  padding-left: 14px;
  border-left: 1px solid rgba(255, 255, 255, 0.1);
}
.hs .k {
  font-size: 9.5px;
  color: rgba(255, 255, 255, 0.45);
}
.hs .v {
  font-size: 13px;
  font-weight: 600;
  margin-top: 2px;
}
.hs .v small {
  font-size: 9.5px;
  color: rgba(255, 255, 255, 0.5);
  font-weight: 400;
}
.recover {
  position: relative;
  z-index: 2;
  margin-top: 8px;
  background: rgba(255, 255, 255, 0.08);
  border: 1px solid rgba(255, 255, 255, 0.1);
  border-radius: 11px;
  padding: 8px 11px;
}
.recover .r-top {
  display: flex;
  align-items: center;
  gap: 7px;
  font-size: 11.5px;
  color: rgba(255, 255, 255, 0.82);
  flex-wrap: wrap;
}
.recover .r-top b {
  font-weight: 600;
  color: #fff;
}
.recover .r-top .time {
  margin-left: auto;
  font-size: 12px;
  font-weight: 600;
  color: #9bd8f7;
  letter-spacing: 0.4px;
}
.recover .bar {
  margin-top: 8px;
  height: 4px;
  border-radius: 9px;
  background: rgba(255, 255, 255, 0.14);
  overflow: hidden;
}
.recover .bar i {
  display: block;
  height: 100%;
  border-radius: 9px;
  background: linear-gradient(90deg, #38bdf8, #7cc9f2);
  transition: width 0.3s linear;
}

/* ---------- 卡片 ---------- */
.mcard {
  margin-top: 10px;
  border-radius: 18px;
  padding: 13px 15px;
  background: #fff;
  border: 1px solid rgba(20, 32, 51, 0.06);
  box-shadow: 0 6px 18px rgba(11, 37, 69, 0.045);
}
.card-h {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.card-h h3 {
  margin: 0;
  font-size: 13.5px;
  font-weight: 600;
}
.live-dot {
  display: inline-block;
  width: 5px;
  height: 5px;
  margin-right: 4px;
  border-radius: 50%;
  background: #22c55e;
  vertical-align: 1px;
  animation: live-pulse 2s ease-in-out infinite;
}
@keyframes live-pulse {
  0%, 100% { opacity: 1; }
  50% { opacity: .35; }
}
.card-h .more {
  font-size: 11px;
  color: var(--faint);
}
.alert-card {
  display: flex;
  gap: 11px;
  background: linear-gradient(180deg, #fffdf6, #fff);
  border-color: #f3e2bd;
  position: relative;
  overflow: hidden;
  cursor: pointer;
  text-align: left;
  width: 100%;
}
.alert-card::before {
  content: '';
  position: absolute;
  left: 0;
  top: 14px;
  bottom: 14px;
  width: 3px;
  border-radius: 0 3px 3px 0;
  background: #d97706;
}
.alert-icon {
  width: 36px;
  height: 36px;
  border-radius: 11px;
  background: var(--warning-soft);
  color: var(--warning);
  display: grid;
  place-items: center;
  flex: none;
}
.alert-icon svg {
  width: 19px;
  height: 19px;
}
.alert-main {
  flex: 1;
  min-width: 0;
}
.alert-main .row1 {
  display: flex;
  align-items: center;
  gap: 7px;
}
.alert-main .ttl {
  font-size: 13.5px;
  font-weight: 600;
}
.chip.small {
  height: 19px;
  font-size: 10px;
  padding: 0 6px;
}
.chip.warn {
  color: var(--warning);
  background: var(--warning-soft);
}
.chip.ok {
  color: var(--success);
  background: var(--success-soft);
}
.chip.info {
  color: var(--info);
  background: var(--info-soft);
}
.chip.accent {
  color: var(--accent);
  background: var(--accent-soft);
}
.alert-main .desc {
  margin-top: 3px;
  font-size: 11.5px;
  color: var(--muted);
  line-height: 1.55;
}
.alert-main .foot {
  margin-top: 8px;
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.alert-main .foot .tm {
  font-size: 10.5px;
  color: var(--faint);
}
.alert-main .foot .go {
  font-size: 11.5px;
  font-weight: 600;
  color: var(--warning);
  display: flex;
  align-items: center;
  gap: 3px;
}
.alert-main .foot .go svg {
  width: 12px;
  height: 12px;
}
.empty-card strong {
  font-size: 13.5px;
}
.empty-card p {
  margin: 6px 0 0;
  font-size: 12px;
  color: var(--muted);
  line-height: 1.6;
}

.ov-grid {
  margin-top: 8px;
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 7px 9px;
}
.ov {
  background: #f8fafc;
  border: 1px solid #eef2f7;
  border-radius: 11px;
  padding: 7px 10px;
}
.ov .k {
  font-size: 10.5px;
  color: var(--muted);
}
.ov .v {
  margin-top: 1px;
  font-size: 16px;
  font-weight: 600;
  letter-spacing: -0.4px;
}
.ov .v small {
  font-size: 10px;
  color: var(--faint);
  font-weight: 400;
  margin-left: 2px;
}
.ov .v.danger {
  color: var(--danger);
}

.credit .score-row {
  margin-top: 10px;
  display: flex;
  align-items: flex-end;
  gap: 5px;
}
.credit .score-row .n {
  font-size: 26px;
  line-height: 1;
  font-weight: 600;
  letter-spacing: -1px;
}
.credit .score-row .d {
  font-size: 12px;
  color: var(--faint);
  margin-bottom: 3px;
}
.credit .score-row .tag {
  margin-left: auto;
}
.label {
  font-size: 12px;
  line-height: 18px;
  color: var(--muted);
}
.tip-line {
  margin: 5px 0 0;
  line-height: 1.5;
}
.progress {
  margin-top: 9px;
  height: 6px;
  border-radius: 99px;
  background: #e8eef6;
  overflow: hidden;
}
.progress > i {
  display: block;
  height: 100%;
  border-radius: 99px;
  background: var(--accent);
  transition: width 0.3s ease;
}

.tips {
  margin-top: 12px;
  border-radius: 16px;
  padding: 13px 15px;
  background: #eef6ff;
  border: 1px solid #dcebfb;
  display: flex;
  gap: 10px;
}
.tips .ti {
  width: 28px;
  height: 28px;
  border-radius: 9px;
  background: #fff;
  color: var(--accent);
  display: grid;
  place-items: center;
  flex: none;
  box-shadow: var(--shadow-1);
}
.tips .ti svg {
  width: 15px;
  height: 15px;
}
.tips .tx {
  font-size: 11.5px;
  line-height: 1.6;
  color: var(--ink-2);
}
.tips-link {
  margin-left: auto;
  align-self: center;
  flex: none;
  border: 0;
  background: transparent;
  color: var(--accent);
  font-size: 11.5px;
  font-weight: 600;
  cursor: pointer;
  white-space: nowrap;
}
.tips .tx b {
  font-weight: 600;
  color: var(--accent);
}

.state-banner {
  margin-top: 10px;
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

/* ---------- 底栏 ---------- */
.m-tabbar {
  position: sticky;
  bottom: 0;
  height: 64px;
  flex: none;
  background: #fff;
  border-top: 1px solid var(--line-soft);
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  padding: 6px 12px 8px;
  z-index: 6;
}
.m-tabbar .tab {
  position: relative;
  border: 0;
  background: transparent;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 2px;
  font-size: 10px;
  color: var(--faint);
  cursor: pointer;
}
.m-tabbar .tab svg {
  width: 20px;
  height: 20px;
}
.m-tabbar .tab.active {
  color: var(--accent);
  font-weight: 600;
}
.dot-ind {
  width: 4px;
  height: 4px;
  border-radius: 50%;
  background: var(--accent);
  margin-top: 1px;
}
.tab-badge {
  position: absolute;
  top: -2px;
  right: 26%;
  min-width: 15px;
  height: 15px;
  padding: 0 4px;
  border-radius: 8px;
  background: var(--danger);
  color: #fff;
  font-size: 9px;
  display: grid;
  place-items: center;
}

/* ---------- 我的 ---------- */
.sheet-mask {
  position: fixed;
  inset: 0;
  background: rgba(11, 37, 69, 0.34);
  z-index: 20;
  display: flex;
  align-items: flex-end;
  justify-content: center;
}
.sheet {
  width: min(430px, 100%);
  background: #fff;
  border-radius: 20px 20px 0 0;
  padding: 10px 18px 22px;
  box-shadow: var(--shadow-3);
}
.sheet-bar {
  width: 38px;
  height: 4px;
  border-radius: 99px;
  background: #dbe4ee;
  margin: 0 auto 14px;
}
.sheet-user {
  display: flex;
  align-items: center;
  gap: 12px;
  padding-bottom: 14px;
  border-bottom: 1px solid var(--line-soft);
}
.sheet-name {
  font-size: 15px;
  font-weight: 600;
}
.sheet-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 11px 0;
  border-bottom: 1px solid var(--line-soft);
  font-size: 13px;
  color: var(--ink-2);
}
.sheet-row.link-row {
  width: 100%;
  border: 0;
  background: transparent;
  text-align: left;
  cursor: pointer;
}
.sheet-row.link-row b {
  color: var(--accent);
  font-weight: 500;
}
.sheet-row b {
  font-weight: 600;
  color: var(--ink);
}
.sheet-logout {
  margin-top: 16px;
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

/* ---------- 桌面 ---------- */
.trend .spark {
  margin-top: 10px;
}
.trend svg {
  display: block;
  width: 100%;
  height: 96px;
}
.mini-empty {
  margin-top: 10px;
  padding: 16px 0;
  text-align: center;
  font-size: 11px;
  color: var(--faint);
}
.recent-row {
  display: flex;
  align-items: center;
  gap: 9px;
  width: 100%;
  padding: 9px 0;
  border: 0;
  border-top: 1px solid var(--line-soft);
  background: transparent;
  text-align: left;
  cursor: pointer;
}
.recent-row:first-of-type {
  border-top: 0;
}
.recent-row:hover {
  background: #f8fafc;
}
.recent-row:focus-visible {
  outline: 2px solid var(--accent);
  outline-offset: 2px;
}
.rdot {
  width: 7px;
  height: 7px;
  flex: none;
  border-radius: 50%;
  background: var(--warning);
}
.rdot.urgent,
.rdot.danger {
  background: var(--danger);
}
.rmain {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.rmain b {
  font-size: 12px;
  font-weight: 500;
}
.rmain span {
  font-size: 10.5px;
  color: var(--faint);
}
.rstat {
  flex: none;
  font-size: 10px;
  color: var(--muted);
  background: #f1f5f9;
  border-radius: 4px;
  padding: 1px 6px;
}
.qgrid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 8px;
  margin-top: 10px;
}
.qgrid button {
  padding: 10px 8px;
  border: 1px solid var(--line-soft);
  border-radius: 10px;
  background: #fbfdff;
  text-align: left;
  cursor: pointer;
}
.qgrid button:hover {
  border-color: var(--accent);
  background: var(--accent-soft);
}
.qgrid button:focus-visible {
  outline: 2px solid var(--accent);
  outline-offset: 2px;
}
.qgrid b {
  display: block;
  font-size: 12px;
  color: var(--ink);
  font-weight: 600;
}
.qgrid span {
  display: block;
  margin-top: 3px;
  font-size: 9.5px;
  color: var(--faint);
}
.learn-row {
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 8px 0;
  border-top: 1px solid var(--line-soft);
}
.learn-row:first-of-type {
  border-top: 0;
}
.lscore {
  width: 30px;
  height: 30px;
  flex: none;
  display: grid;
  place-items: center;
  border-radius: 8px;
  background: var(--danger-soft);
  color: var(--danger);
  font-size: 11px;
  font-weight: 600;
}
.lscore.pass {
  background: var(--success-soft);
  color: var(--success);
}
.lmain {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.lmain b {
  font-size: 11.5px;
  font-weight: 500;
}
.lmain span {
  font-size: 10px;
  color: var(--faint);
}
.lwhen {
  flex: none;
  font-size: 10px;
  color: var(--faint);
}

.spark-foot {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  gap: 6px;
  margin-top: 6px;
  font-size: 10.5px;
  color: var(--faint);
}
.e-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 8px;
  margin-top: 10px;
}
.e-grid span {
  display: block;
  font-size: 10px;
  color: var(--faint);
}
.e-grid b {
  display: block;
  margin-top: 2px;
  font-size: 15px;
  font-weight: 600;
  color: var(--ink);
}
.e-grid b small {
  margin-left: 2px;
  font-size: 9.5px;
  font-weight: 400;
  color: var(--faint);
}
.e-grid b.up {
  color: var(--danger);
}
.e-grid b.down {
  color: var(--success);
}
.e-grid b.flat {
  color: var(--muted);
  font-size: 12px;
}
.e-bars {
  margin-top: 12px;
  height: 64px;
  display: flex;
  align-items: flex-end;
  gap: 6px;
}
.e-bar {
  flex: 1;
  height: 100%;
  display: flex;
  flex-direction: column;
  justify-content: flex-end;
  align-items: center;
  gap: 4px;
}
.e-bar i {
  width: 100%;
  max-width: 22px;
  border-radius: 4px 4px 2px 2px;
  background: #c9d9f5;
}
.e-bar i.today {
  background: var(--accent);
}
.e-bar span {
  font-size: 8.5px;
  color: var(--faint);
}
.energy-hint {
  margin: 6px 0 0;
  font-size: 10.5px;
  line-height: 1.5;
  color: var(--faint);
  text-align: center;
}
.tips-wide .more.link {
  border: 0;
  background: none;
  color: var(--accent);
  font-size: 11px;
  cursor: pointer;
  padding: 0;
}
.tip-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 10px;
  margin-top: 10px;
}
.tip-grid div {
  padding: 10px 12px;
  border-radius: 10px;
  background: #f7faff;
  border: 1px solid #e3edfb;
}
.tip-grid b {
  display: block;
  font-size: 11.5px;
  color: var(--ink-2);
  font-weight: 600;
}
.tip-grid span {
  display: block;
  margin-top: 4px;
  font-size: 10.5px;
  line-height: 1.6;
  color: var(--muted);
}
@media (min-width: 900px) {
  .tips-wide {
    grid-column: 1 / -1;
  }
}

@media (min-width: 900px) {
  .m-page {
    min-height: 100dvh;
  }
  .m-scroll {
    display: grid;
    grid-template-columns: minmax(0, 1.4fr) minmax(320px, 0.6fr);
    gap: 18px;
    align-items: start;
    padding: 24px 32px 32px;
    max-width: 1360px;
    margin: 0 auto;
    width: 100%;
  }
  .m-appbar {
    padding: 0 32px;
  }
  .power .v {
    font-size: 54px;
  }
  .m-tabbar {
    display: none;
  }
  .mcard {
    margin-top: 0;
  }
  .side-col > * + * {
    margin-top: 12px;
  }
  .main-col > * + * {
    margin-top: 12px;
  }
  .tips {
    margin-top: 0;
  }
}

/* ---------- 2026-12 student skin: light service desk ---------- */
.m-page {
  background:
    radial-gradient(900px 520px at 8% -10%, rgba(59, 141, 255, .16), transparent 60%),
    radial-gradient(700px 460px at 100% 100%, rgba(29, 78, 216, .08), transparent 66%),
    linear-gradient(135deg, #f8fcff 0%, #eef6ff 52%, #eaf2fd 100%);
}
.m-page .m-appbar {
  height: 64px;
  padding: 0 32px;
  background: rgba(255, 255, 255, .92);
  border-bottom: 1px solid var(--line);
  box-shadow: 0 8px 24px -26px rgba(16, 35, 63, .5);
}
.m-page .brand .logo {
  width: 34px;
  height: 34px;
  border-radius: 10px;
  background: linear-gradient(145deg, #2f7bff, #0e3f8c);
}
.m-page .brand .t { font-size: 16px; }
.m-page .brand .s { font-size: 8.5px; letter-spacing: 1.4px; }
.desk-nav { display: none; }
.m-page .right { gap: 7px; }
.m-page .icon-btn {
  width: 34px;
  height: 34px;
  border-radius: 9px;
  background: #fff;
}
.m-page .m-scroll { padding-top: 24px; }
.m-page .mcard {
  border-radius: 16px;
  border-color: #dce8f5;
  box-shadow: 0 16px 36px -32px rgba(16, 35, 63, .42);
}

/* hero: light, personal, not the admin command center */
.m-page .hero {
  border-radius: 20px;
  border: 1px solid #d6e7fb;
  color: var(--ink);
  background:
    radial-gradient(120% 150% at 100% 0%, rgba(111, 208, 255, .30) 0%, rgba(111, 208, 255, 0) 55%),
    linear-gradient(135deg, #fafdff 0%, #eaf4ff 56%, #dfeeff 100%);
  box-shadow: 0 18px 40px -30px rgba(29, 78, 216, .38);
}
.m-page .hero.cut_off {
  background:
    radial-gradient(120% 150% at 100% 0%, rgba(248, 113, 113, .22), transparent 58%),
    linear-gradient(135deg, #fffafa, #fff0f0);
  border-color: #f4cccc;
}
.m-page .hero.warned {
  background:
    radial-gradient(120% 150% at 100% 0%, rgba(245, 158, 11, .22), transparent 58%),
    linear-gradient(135deg, #fffdf8, #fff5df);
  border-color: #f0dfb5;
}
.m-page .hero.locked {
  background:
    radial-gradient(120% 150% at 100% 0%, rgba(100, 116, 139, .16), transparent 58%),
    linear-gradient(135deg, #fbfcfe, #eef3f9);
  border-color: #d8e2ee;
}
.m-page .hero::after {
  background-image: radial-gradient(rgba(29, 78, 216, .10) 1px, transparent 1px);
  opacity: .55;
}
.m-page .hero .glow {
  background: radial-gradient(circle, rgba(56, 189, 248, .22), transparent 68%);
}
.m-page .hero-top .dorm { color: var(--ink); }
.m-page .hero-top .dorm .b { color: var(--muted); }
.m-page .hero .power .v { color: var(--ink); }
.m-page .hero .power .u { color: var(--muted); }
.m-page .hero .power .chg { color: var(--muted); }
.m-page .hero .power .chg b { color: var(--danger); }
.m-page .hero .hero-stats { border-top-color: #d9e8f8; }
.m-page .hero .hs + .hs { border-left-color: #d9e8f8; }
.m-page .hero .hs .k { color: var(--muted); }
.m-page .hero .hs .v { color: var(--ink); }
.m-page .hero .hs .v small { color: var(--faint); }
.m-page .hero-wave { opacity: .72; filter: saturate(1.05); }
.m-page .hero .chip.ok { color: #0f6e56; background: #e8f7f0; border-color: #c8eadb; }
.m-page .hero .chip.warn { color: #a16207; background: #fff7e6; border-color: #f0dfb5; }
.m-page .hero .chip.danger { color: #b42318; background: #fff0f0; border-color: #f4cccc; }
.m-page .hero .chip.lock { color: #475569; background: #f1f5f9; border-color: #d8e2ee; }
.m-page .hero .recover {
  background: rgba(255, 255, 255, .68);
  border-color: #d6e7fb;
}
.m-page .hero .recover .r-top { color: var(--ink-2); }
.m-page .hero .recover .r-top b { color: var(--ink); }
.m-page .hero .recover .r-top .time { color: var(--accent); }
.m-page .hero .recover .bar { background: rgba(29, 78, 216, .10); }
.m-page .hero .recover.lock { background: #fff7e6; border-color: #f0dfb5; }
.m-page .hero .recover.lock .r-top { color: #8a5a12; }
.m-page .hero .recover.lock .r-top b { color: #8a5a12; }

@media (min-width: 900px) {
  .desk-nav {
    display: flex;
    align-items: center;
    gap: 4px;
    margin-left: 30px;
    margin-right: auto;
  }
  .desk-nav button {
    height: 32px;
    padding: 0 13px;
    border: 0;
    border-radius: 8px;
    background: transparent;
    color: var(--muted);
    font-size: 12px;
    cursor: pointer;
    position: relative;
  }
  .desk-nav button:hover { color: var(--ink); background: #f5f9ff; }
  .desk-nav button.on { color: var(--accent); background: var(--accent-soft); font-weight: 600; }
  .nav-dot {
    display: inline-grid;
    place-items: center;
    min-width: 16px;
    height: 16px;
    padding: 0 4px;
    margin-left: 4px;
    border-radius: 8px;
    background: var(--danger);
    color: #fff;
    font-size: 9px;
    vertical-align: 1px;
  }
  .m-page .m-appbar { padding: 0 32px; }
  .m-page .m-scroll { padding-top: 26px; }
}
@media (max-width: 899px) {
  .desk-nav { display: none; }
}
</style>
