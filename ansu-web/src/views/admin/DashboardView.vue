<template>
  <div class="command-page">
    <div class="bg-radar" aria-hidden="true" />
    <div class="bg-sweep" aria-hidden="true" />
    <div class="bg-grain" aria-hidden="true" />
    <aside class="side">
      <div class="brand">
        <div class="brand-mark">
          <svg viewBox="0 0 24 24" fill="none"><path d="M3.5 10.6 12 3.8l8.5 6.8" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" /><path d="M5.4 9.4V20h13.2V9.4" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" /><path d="M13.2 11 9.9 15h2.4l-.6 3.6 3.4-4.2h-2.4l.5-3.4Z" fill="currentColor" /></svg>
        </div>
        <div><b>安宿</b><span>管理端</span></div>
      </div>

      <div class="nav-group">
        <div class="nav-label">监控中心</div>
        <RouterLink class="nav-item on" to="/admin/dashboard">
          <svg viewBox="0 0 24 24" fill="none"><rect x="3" y="3" width="7.5" height="7.5" rx="1.6" stroke="currentColor" stroke-width="1.6" /><rect x="13.5" y="3" width="7.5" height="7.5" rx="1.6" stroke="currentColor" stroke-width="1.6" /><rect x="3" y="13.5" width="7.5" height="7.5" rx="1.6" stroke="currentColor" stroke-width="1.6" /><rect x="13.5" y="13.5" width="7.5" height="7.5" rx="1.6" stroke="currentColor" stroke-width="1.6" /></svg>
          安全大屏
        </RouterLink>
        <RouterLink class="nav-item" :class="{ on: route.path === '/admin/alerts' }" to="/admin/alerts">
          <svg viewBox="0 0 24 24" fill="none"><path d="M12 3 21 20H3L12 3Z" stroke="currentColor" stroke-width="1.6" stroke-linejoin="round" /><path d="M12 9v4.5M12 17h.01" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" /></svg>
          实时告警<span class="nav-badge" :class="{ zero: !badgeStore.badges.alerts }">{{ badgeStore.badges.alerts }}</span>
        </RouterLink>
      </div>
      <div class="nav-group">
        <div class="nav-label">处置中心</div>
        <RouterLink class="nav-item" to="/admin/appeals">
          <svg viewBox="0 0 24 24" fill="none"><path d="M5 4h14v16H5z" stroke="currentColor" stroke-width="1.6" stroke-linejoin="round" /><path d="M8.5 8.5h7M8.5 12h7M8.5 15.5h4.5" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" /></svg>
          申诉工作台<span class="nav-badge" :class="{ zero: !badgeStore.badges.appeals }">{{ badgeStore.badges.appeals }}</span>
        </RouterLink>
        <RouterLink class="nav-item" to="/admin/repairs">
          <svg viewBox="0 0 24 24" fill="none"><path d="M14.5 6.5a3.5 3.5 0 0 0 4.7 4.7L21 13l-8 8-1.8-1.8a3.5 3.5 0 0 0-4.7-4.7L4.7 12.7 3 11l8-8 1.8 1.8Z" stroke="currentColor" stroke-width="1.6" stroke-linejoin="round" /><path d="m6 18 2.5-2.5" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" /></svg>
          报修工单<span class="nav-badge" :class="{ zero: !badgeStore.badges.repairs }">{{ badgeStore.badges.repairs }}</span>
        </RouterLink>
        <RouterLink class="nav-item" to="/admin/notifications">
          <svg viewBox="0 0 24 24" fill="none"><path d="M18 8a6 6 0 0 0-12 0c0 7-3 7-3 9h18c0-2-3-2-3-9Z" stroke="currentColor" stroke-width="1.6" stroke-linejoin="round" /><path d="M10 21h4" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" /></svg>
          通知中心<span class="nav-badge info" :class="{ zero: !badgeStore.badges.notifications }">{{ badgeStore.badges.notifications }}</span>
        </RouterLink>
      </div>
      <div class="nav-group">
        <div class="nav-label">内容与规则</div>
        <RouterLink class="nav-item" to="/admin/regulations">
          <svg viewBox="0 0 24 24" fill="none"><path d="M6 3.8h8.4L19 8.4v11.8H6V3.8Z" stroke="currentColor" stroke-width="1.6" stroke-linejoin="round" /><path d="M14 3.8v5h5M9 13h6M9 16.4h4" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" /></svg>
          规定库
        </RouterLink>
        <RouterLink class="nav-item" to="/admin/quizzes">
          <svg viewBox="0 0 24 24" fill="none"><path d="M5 4h14v16H5z" stroke="currentColor" stroke-width="1.6" stroke-linejoin="round" /><path d="M8.5 9h7M8.5 12.5h5" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" /><path d="m8.5 17 1.6 1.6L13 15.7" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" /></svg>
          出题工作台
        </RouterLink>
        <RouterLink class="nav-item" to="/admin/briefings">
          <svg viewBox="0 0 24 24" fill="none"><path d="M6 3.8h8.4L19 8.4v11.8H6V3.8Z" stroke="currentColor" stroke-width="1.6" stroke-linejoin="round" /><path d="M14 3.8v5h5M9 13h6M9 17h4" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" /></svg>
          简报中心
        </RouterLink>
      </div>
      <div class="nav-group">
        <div class="nav-label">运营分析</div>
        <RouterLink class="nav-item" to="/admin/analytics">
          <svg viewBox="0 0 24 24" fill="none"><path d="M4 20V10M10 20V4M16 20v-7M22 20H2" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" /></svg>
          数据分析
        </RouterLink>
      </div>

      <div class="side-foot">
        <div class="row"><span>值班账号</span><b>{{ auth.user?.display_name || '宿管 01' }}</b></div>
        <div class="row"><span>登录角色</span><b>宿管</b></div>
        <div class="row"><span>在线状态</span><span class="online"><i class="dot" />正常</span></div>
      </div>
    </aside>

    <main class="console-main">
      <header class="topbar">
        <div class="crumb"><b>1 号楼</b><span>/</span><span>学生社区</span><span>/</span><span>安全大屏</span></div>
        <div class="top-actions">
          <button class="mode-btn" type="button" :aria-pressed="isFullscreen" @click="toggleFullscreen">
            <svg v-if="!isFullscreen" viewBox="0 0 24 24" fill="none" aria-hidden="true"><path d="M8 4H4v4M16 4h4v4M20 16v4h-4M4 16v4h4" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" /></svg>
            <svg v-else viewBox="0 0 24 24" fill="none" aria-hidden="true"><path d="M9 4v5H4M15 4v5h5M15 20v-5h5M9 20v-5H4" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" /></svg>
            {{ isFullscreen ? '退出全屏' : '全屏' }}
          </button>
          <button class="mode-btn" @click="router.push('/admin/appeals')">工作台</button>
          <span class="live-pill"><i />{{ dorms.length || 0 }} 间在线</span>
          <span class="clock num">{{ clock }}</span>
          <div ref="userMenuWrap" class="user-wrap">
            <button class="user" type="button" aria-haspopup="menu" :aria-expanded="userMenuOpen" @click.stop="userMenuOpen = !userMenuOpen">
              <span class="avatar" aria-hidden="true">{{ avatar }}</span><span class="who-text"><span class="n">{{ auth.user?.display_name || '用户' }}</span><span class="r">{{ roleText }} · 1 号楼</span></span>
              <svg class="user-chev" viewBox="0 0 24 24" fill="none"><path d="m7 10 5 5 5-5" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" /></svg>
            </button>
            <div v-if="userMenuOpen" class="user-menu" role="menu">
              <button type="button" role="menuitem" @click="goNotifications">通知中心</button>
              <button type="button" role="menuitem" @click="logout">退出登录</button>
            </div>
          </div>
        </div>
      </header>

      <AdminTabs />

      <section class="view">
        <div v-if="error" class="state-banner" role="alert"><span>数据加载失败：{{ error }}</span><button @click="refresh">重试</button></div>
        <div class="screen-head">
          <div><h1>安全大屏</h1><p class="sub">1 号楼 · {{ dorms.length || 20 }} 间宿舍 · 每 5 秒刷新 · 最近同步 {{ lastSync }}</p></div>
          <div class="head-right">
            <button class="ghost" @click="router.push('/admin/briefings')">导出值班记录</button>
            <button v-if="canInject" class="primary" @click="openInject">+ 注入测试数据</button>
          </div>
        </div>

        <div class="kpis">
          <div class="kpi">
            <div class="kpi-ico"><svg viewBox="0 0 24 24" fill="none"><path d="M4 20V9.5L12 4l8 5.5V20" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" /><path d="M9.5 20v-4.5h5V20" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" /></svg></div>
            <div><span>在线电表</span><b class="num">{{ dorms.length || '—' }}<small>/ 20</small></b></div>
            <span class="trend">全部在线</span>
          </div>
          <div class="kpi">
            <div class="kpi-ico amber"><svg viewBox="0 0 24 24" fill="none"><path d="M12 3 21 20H3L12 3Z" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" /><path d="M12 9v4.5M12 17h.01" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" /></svg></div>
            <div><span>今日告警</span><b class="num">{{ summary?.today?.alerts ?? '—' }}<small>条</small></b></div>
            <span class="trend amber-text">{{ badgeStore.badges.alerts }} 条待处理</span>
          </div>
          <div class="kpi">
            <div class="kpi-ico green"><svg viewBox="0 0 24 24" fill="none"><path d="m5 12 4.5 4.5L19 6.8" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round" /></svg></div>
            <div><span>今日已闭环</span><b class="num">{{ summary?.today?.closed ?? '—' }}<small>条</small></b></div>
            <span class="trend">{{ closedRate }}</span>
          </div>
          <div class="kpi">
            <div class="kpi-ico violet"><svg viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="8.5" stroke="currentColor" stroke-width="1.7" /><path d="M12 7.5V12l3 2" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" /></svg></div>
            <div><span>平均响应</span><b class="num">{{ summary?.today?.avg_response_s ?? '—' }}<small>s</small></b></div>
            <span class="trend">近 7 日闭环 {{ closurePct }}%</span>
          </div>
        </div>

        <div v-if="loading && !summary" class="loading">正在加载安全大屏…</div>
        <div v-else class="command-grid">
          <div class="left-stack">
            <div class="panel">
              <div class="panel-head"><h2>今日待办</h2><span class="count-pill">{{ todoCount }}</span></div>
              <div class="todo-list">
                <button class="todo" @click="router.push('/admin/appeals')"><b>{{ badgeStore.badges.appeals }}</b><div><strong>待复核申诉</strong><small>{{ summary?.pending_appeals ? '请及时核对证据' : '暂无待复核' }}</small></div><span class="arrow">›</span></button>
                <button class="todo" @click="openAlertsDrawer"><b>{{ badgeStore.badges.alerts }}</b><div><strong>待处理告警</strong><small>{{ badgeStore.badges.alerts ? '点击查看告警流' : '暂无待处理' }}</small></div><span class="arrow">›</span></button>
                <button class="todo" @click="focusLockedDorm"><b>{{ summary?.counts?.locked || 0 }}</b><div><strong>锁定宿舍</strong><small>{{ lockedText }}</small></div><span class="arrow">›</span></button>
              </div>
            </div>

            <div id="alerts" class="panel">
              <div class="panel-head"><h2>最近告警</h2><button class="more" @click="router.push('/admin/alerts')">查看全部 →</button></div>
              <div class="alert-list">
                <button v-for="a in alerts.slice(0, 4)" :key="a.id" class="alert-row" @click="router.push(`/admin/alerts/${a.id}`)">
                  <i class="sev" :class="alertTone(a)" />
                  <div class="alert-main"><b>{{ a.room_no }} · {{ alertTypeText(a.type) }}</b><span>{{ Math.round(a.trigger_value) }}W · {{ alertStatusText(a.status) }}</span></div>
                  <time>{{ alertTime(a.created_at) }}</time>
                </button>
                <div v-if="alerts.length === 0" class="empty">暂无告警</div>
              </div>
            </div>
          </div>

          <div class="center-stack">
            <div class="panel floor-panel">
              <div class="panel-head">
                <h2>楼层态势 · 1 号楼</h2>
                <div class="legend"><span><i class="ok" />正常</span><span><i class="warn" />提醒</span><span><i class="danger" />严重</span><span><i class="lock" />锁定</span></div>
              </div>
              <div class="floor-wrap">
                <div v-for="floor in floors" :key="floor" class="floor-row">
                  <div class="floor-label">{{ floor }}F</div>
                  <div class="rooms">
                    <button v-for="d in roomsForFloor(floor)" :key="d.id" class="room" :class="[roomTone(d), { selected: selectedDorm === d.id }]" @click="selectDorm(d.id)">
                      <b>{{ d.room_no }}</b><small>{{ d.power_w }}W <i /></small>
                    </button>
                  </div>
                </div>
                <div v-if="floors.length === 0" class="empty">暂无宿舍数据</div>
              </div>
            </div>

            <div class="panel trend-panel">
              <div class="trend-head">
                <div><h2>{{ selectedDormData?.room_no || '—' }} 宿舍 · 最近 60 分钟</h2><p>{{ chartRange }} · 采样间隔 5s</p></div>
                <div class="trend-meta">
                  <div><span>当前功率</span><b class="num" :class="{ warn: selectedDormData?.status !== 'normal' }">{{ selectedDormData?.power_w ?? '—' }}<small>W</small></b></div>
                  <div><span>安全阈值</span><b class="num">{{ thresholdValue }}<small>W</small></b></div>
                  <div><span>事件签名</span><b class="signature-label">{{ selectedSignatureText }}</b></div>
                </div>
              </div>
              <div class="chart-wrap">
                <div ref="chartRef" class="chart" />
                <div v-if="chartHint" class="chart-hint">{{ chartHint }}</div>
              </div>
              <div v-if="selectedDormData?.status === 'locked'" class="room-action">
                <span>该宿舍已锁定</span><button @click="unlockSelected">填写原因并解锁</button>
              </div>
            </div>
          </div>

          <div class="right-stack">
            <div class="panel">
              <div class="panel-head"><h2>风险构成</h2><span class="more">{{ dorms.length || 20 }} 间</span></div>
              <div class="risk">
                <div class="donut" :style="{ background: riskStyle }"><span><b>{{ dorms.length || 20 }}</b>宿舍</span></div>
                <div class="risk-legend">
                  <div><i class="ok" />正常<b>{{ counts.normal }}</b></div>
                  <div><i class="warn" />提醒<b>{{ counts.warned }}</b></div>
                  <div><i class="danger" />严重<b>{{ counts.cut_off }}</b></div>
                  <div><i class="lock" />锁定<b>{{ counts.locked }}</b></div>
                </div>
              </div>
            </div>

            <div class="panel">
              <div class="panel-head"><h2>楼层告警次数</h2><span class="more">近期</span></div>
              <div class="rank">
                <div v-for="(r, i) in floorRanking" :key="r.floor" class="rank-row">
                  <em>{{ String(i + 1).padStart(2, '0') }}</em><span>{{ r.floor }}F</span>
                  <div class="rank-bar"><i :style="{ width: r.width + '%', background: r.color }" /></div><b>{{ r.count }}</b>
                </div>
              </div>
            </div>

            <div class="panel">
              <div class="panel-head"><h2>最近事件签名</h2><span class="more">最近 {{ signatures.length }} 条</span></div>
              <div class="signature-list">
                <button v-for="row in signatures" :key="row.alert.id" class="signature" @click="router.push(`/admin/alerts/${row.alert.id}`)">
                  <span class="sig-icon" :class="signatureTone(row.signature?.signature)">{{ signatureLetter(row.signature?.signature) }}</span>
                  <div><b>{{ row.alert.room_no }} · {{ signatureText(row.signature?.signature) }}</b><span>+{{ Math.round(row.signature?.delta_p_w || row.alert.trigger_value) }}W · PF {{ Number(row.signature?.pf || 0).toFixed(3) }} · {{ Number(row.signature?.duration_s || 0).toFixed(1) }}s</span></div>
                  <time>{{ alertTime(row.alert.created_at) }}</time>
                </button>
                <div v-if="signatures.length === 0" class="empty">暂无签名记录</div>
              </div>
            </div>
          </div>
        </div>

        <div class="bottom-strip">
          <div><svg viewBox="0 0 24 24" fill="none"><path d="M4 20V9.5L12 4l8 5.5V20" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" /><path d="M9.5 20v-4.5h5V20" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" /></svg><div><span>在线电表</span><b class="num">{{ dorms.length || 0 }}<small>/20</small></b></div></div>
          <div><svg viewBox="0 0 24 24" fill="none"><path d="M12 3 21 20H3L12 3Z" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" /><path d="M12 9v4.5M12 17h.01" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" /></svg><div><span>今日告警</span><b class="num">{{ summary?.today?.alerts ?? 0 }}<small>条</small></b></div></div>
          <div><svg viewBox="0 0 24 24" fill="none"><path d="m5 12 4.5 4.5L19 6.8" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round" /></svg><div><span>已闭环</span><b class="num">{{ summary?.today?.closed ?? 0 }}<small>/{{ summary?.today?.alerts ?? 0 }}</small></b></div></div>
          <div><svg viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="8.5" stroke="currentColor" stroke-width="1.7" /><path d="M12 7.5V12l3 2" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" /></svg><div><span>平均响应</span><b class="num">{{ summary?.today?.avg_response_s ?? 0 }}<small>s</small></b></div></div>
        </div>
      </section>
    </main>

    <div v-if="alertsOpen" class="drawer-backdrop" @click.self="alertsOpen = false">
      <aside class="alert-drawer" role="dialog" aria-modal="true" aria-label="实时告警">
        <div class="drawer-head">
          <div><h2>实时告警</h2><p>最近 {{ alerts.length }} 条 · 未处理 {{ badgeStore.badges.alerts }} 条</p></div>
          <button class="drawer-close" aria-label="关闭" @click="alertsOpen = false">×</button>
        </div>
        <div class="drawer-list">
          <button v-for="a in alerts" :key="a.id" class="drawer-row" @click="openAlert(a.id)">
            <i class="sev" :class="alertTone(a)" />
            <div><b>{{ a.room_no }} · {{ alertTypeText(a.type) }}</b><span>{{ Math.round(a.trigger_value) }}W · {{ alertStatusText(a.status) }} · {{ alertTime(a.created_at) }}</span></div>
            <span class="drawer-arrow">›</span>
          </button>
          <div v-if="alerts.length === 0" class="drawer-empty">当前没有告警记录。<br />系统检测到异常后，会在这里出现。</div>
        </div>
        <button class="drawer-foot" @click="router.push('/admin/notifications')">打开通知中心 →</button>
      </aside>
    </div>

    <div v-if="showInject" class="modal-backdrop" @click.self="showInject = false">
      <div class="modal" role="dialog" aria-modal="true" aria-label="注入合成数据">
        <div class="modal-head"><h2>注入合成数据</h2><button aria-label="关闭" @click="showInject = false">×</button></div>
        <p class="modal-sub">仅用于验收事件签名与告警流程，不会作为真实告警统计。</p>
        <label class="modal-field"><span>选择宿舍</span><select v-model.number="injectDormId"><option v-for="d in dorms" :key="d.id" :value="d.id">{{ d.room_no }} 宿舍</option></select></label>
        <label class="modal-field"><span>选择场景</span><select v-model="injectScenario"><option value="normal">正常多设备</option><option value="heater">热得快 800W</option><option value="two_heaters">两台 500W 先后</option><option value="mixed">电脑 + 热得快混合</option><option value="motor">吹风机 1800W</option></select></label>
        <div class="modal-actions"><button class="ghost" @click="showInject = false">取消</button><button class="primary" :disabled="injecting" @click="injectTest">{{ injecting ? '注入中…' : '开始注入' }}</button></div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from '../../utils/feedback'
import { init, type EChartsType } from '../../utils/echarts'
import http from '../../api/http'
import { useAuthStore } from '../../stores/auth'
import { useBadgeStore } from '../../stores/badge'
import AdminTabs from '../../components/AdminTabs.vue'
import { alertStatusText, alertTypeText, lockRemainingText } from '../../utils/labels'

// ECharts 画布不继承 CSS，需要显式给字体；与 tokens.css 的 --font-sans 保持一致
const FONT_SANS = '"PingFang SC", "HarmonyOS Sans SC", "Microsoft YaHei UI", "Microsoft YaHei", "Source Han Sans SC", "Noto Sans SC", system-ui, sans-serif'

const route = useRoute()
const router = useRouter()
const isFullscreen = ref(false)

function syncFullscreen() {
  isFullscreen.value = !!document.fullscreenElement
}

async function toggleFullscreen() {
  try {
    if (document.fullscreenElement) await document.exitFullscreen()
    else await document.documentElement.requestFullscreen()
  } catch {
    ElMessage.warning('当前浏览器不允许进入全屏')
  }
  syncFullscreen()
}
const auth = useAuthStore()
const avatar = computed(() => (auth.user?.display_name || '安').trim().slice(0, 1))
const roleText = computed(() => ({ manager: '宿管', admin: '管理员', counselor: '辅导员', repair: '维修工', guest: '访客' } as Record<string, string>)[auth.user?.role || 'manager'] || '宿管')
const badgeStore = useBadgeStore()
const summary = ref<any>(null)
const dorms = ref<any[]>([])
const alerts = ref<any[]>([])
const signatures = ref<any[]>([])
const loadPoints = ref<any[]>([])
const selectedDorm = ref(314)
const loading = ref(true)
const error = ref('')
const clock = ref('')
const lastSync = ref('—')
const injecting = ref(false)
const unlocking = ref(false)
const showInject = ref(false)
const alertsOpen = ref(false)
const userMenuOpen = ref(false)
const injectDormId = ref(314)
const injectScenario = ref('heater')
const chartRef = ref<HTMLElement | null>(null)
const userMenuWrap = ref<HTMLElement | null>(null)
let chart: EChartsType | null = null
let timer: number | undefined
let clockTimer: number | undefined

const canInject = computed(() => auth.user?.role === 'admin' || auth.user?.role === 'manager')
const selectedDormData = computed(() => dorms.value.find((d) => d.id === selectedDorm.value))
const counts = computed(() => ({
  normal: Number(summary.value?.counts?.normal || 0),
  warned: Number(summary.value?.counts?.warned || 0),
  cut_off: Number(summary.value?.counts?.cut_off || 0),
  locked: Number(summary.value?.counts?.locked || 0),
}))
const openAlerts = computed(() => alerts.value.filter((a) => !['resolved', 'closed'].includes(a.status)))
const todoCount = computed(() => badgeStore.badges.appeals + badgeStore.badges.alerts + counts.value.locked)
const closurePct = computed(() => Math.round(Number(summary.value?.closure_rate || 0) * 100))
const closedRate = computed(() => {
  const total = Number(summary.value?.today?.alerts || 0)
  const closed = Number(summary.value?.today?.closed || 0)
  return total ? `闭环率 ${Math.round((closed / total) * 100)}%` : '今日暂无告警'
})
const lockedText = computed(() => {
  const d = dorms.value.find((x) => x.status === 'locked')
  return d ? `${d.room_no} · ${lockRemainingText(d.lock_until)}` : '无锁定'
})
const thresholdValue = computed(() => {
  const alert = alerts.value.find((a) => a.dorm_id === selectedDorm.value)
  return Math.round(alert?.threshold || 500)
})
const selectedSignatureText = computed(() => {
  const row = signatures.value.find((s) => s.alert.dorm_id === selectedDorm.value)
  return row ? signatureText(row.signature?.signature) : '暂无告警'
})
const floors = computed(() => {
  const set = new Set<number>()
  dorms.value.forEach((d) => set.add(Number(d.floor) || Math.floor(Number(d.room_no) / 100)))
  return [...set].filter((n) => n > 0).sort((a, b) => b - a)
})
const chartRange = computed(() => {
  if (loadPoints.value.length === 0) return '最近 60 分钟'
  const first = shortTime(loadPoints.value[0]?.ts)
  const last = shortTime(loadPoints.value[loadPoints.value.length - 1]?.ts)
  return `${first} – ${last}`
})
const chartHint = computed(() => {
  if (error.value) return '数据加载失败，图表暂不可用'
  if (!loading.value && loadPoints.value.length === 0) return '最近 60 分钟暂无采样'
  return ''
})
const riskStyle = computed(() => {
  const total = Math.max(dorms.value.length, 1)
  const n = (counts.value.normal / total) * 100
  const w = n + (counts.value.warned / total) * 100
  const s = w + (counts.value.cut_off / total) * 100
  return `conic-gradient(#3ddc97 0 ${n}%, #ffb74d ${n}% ${w}%, #ff6b6b ${w}% ${s}%, #5d718a ${s}% 100%)`
})
const floorRanking = computed(() => {
  const map = new Map<number, number>()
  floors.value.forEach((f) => map.set(f, 0))
  alerts.value.forEach((a) => {
    const f = Number(a.floor) || Math.floor(Number(a.room_no) / 100)
    if (map.has(f)) map.set(f, (map.get(f) || 0) + 1)
  })
  const rows = [...map.entries()].map(([floor, count]) => ({ floor, count }))
  const max = Math.max(...rows.map((r) => r.count), 1)
  return rows.sort((a, b) => b.count - a.count).slice(0, 4).map((r) => ({
    ...r,
    width: Math.max(8, Math.round((r.count / max) * 100)),
    color: r.count >= 3 ? '#ffb74d' : r.count >= 2 ? '#ff6b6b' : '#2f7bff',
  }))
})

function roomsForFloor(floor: number) {
  return dorms.value
    .filter((d) => (Number(d.floor) || Math.floor(Number(d.room_no) / 100)) === floor)
    .sort((a, b) => String(a.room_no).localeCompare(String(b.room_no)))
}
function roomTone(d: any) {
  if (d.status === 'locked') return 'locked'
  if (d.status === 'cut_off') return 'severe'
  if (d.status === 'warned') return 'warning'
  return 'normal'
}
function alertTone(a: any) {
  if (a.level === 'urgent' || a.status === 'reviewing') return 'danger'
  if (a.status === 'resolved' || a.status === 'closed') return 'info'
  return 'warning'
}
function signatureText(type?: string) {
  if (type === 'resistive_like') return '阻性负荷'
  if (type === 'pc_like') return '电脑 / 电源'
  if (type === 'motor_like') return '电机类'
  return '未知签名'
}
function signatureTone(type?: string) {
  if (type === 'resistive_like') return 'warn'
  if (type === 'pc_like') return 'info'
  if (type === 'motor_like') return 'ok'
  return 'muted'
}
function signatureLetter(type?: string) {
  if (type === 'resistive_like') return 'R'
  if (type === 'pc_like') return 'P'
  if (type === 'motor_like') return 'M'
  return '?'
}
function shortTime(value?: string) {
  if (!value) return '—'
  const d = new Date(value)
  return Number.isNaN(d.getTime()) ? '—' : d.toLocaleTimeString('zh-CN', { hour12: false }).slice(0, 5)
}
function alertTime(value?: string) {
  if (!value) return '—'
  const d = new Date(value)
  if (Number.isNaN(d.getTime())) return '—'
  const now = new Date()
  const sameDay = d.getFullYear() === now.getFullYear() && d.getMonth() === now.getMonth() && d.getDate() === now.getDate()
  return sameDay ? d.toLocaleTimeString('zh-CN', { hour12: false }).slice(0, 5) : `${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')} ${d.toLocaleTimeString('zh-CN', { hour12: false }).slice(0, 5)}`
}
function stampTime(value?: string) {
  if (!value) return '—'
  const d = new Date(value)
  if (Number.isNaN(d.getTime())) return '—'
  return d.toLocaleTimeString('zh-CN', { hour12: false })
}
function openAlertsDrawer() {
  alertsOpen.value = true
  userMenuOpen.value = false
}
function openAlert(id: number) {
  alertsOpen.value = false
  router.push(`/admin/alerts/${id}`)
}
function goNotifications() {
  userMenuOpen.value = false
  router.push('/admin/notifications')
}
function logout() {
  userMenuOpen.value = false
  auth.logout()
  router.push('/login')
}
function onDocClick(event: MouseEvent) {
  if (!userMenuOpen.value) return
  const target = event.target as Node | null
  if (target && userMenuWrap.value && !userMenuWrap.value.contains(target)) userMenuOpen.value = false
}
function focusLockedDorm() {
  const dorm = dorms.value.find((d) => d.status === 'locked')
  if (!dorm) return
  selectDorm(dorm.id)
  setTimeout(() => document.querySelector('.trend-panel')?.scrollIntoView({ behavior: 'smooth', block: 'center' }), 400)
}

async function loadSignatures() {
  const rows = await Promise.all(alerts.value.slice(0, 3).map(async (a) => {
    try {
      const res: any = await http.get(`/alerts/${a.id}`)
      return { alert: a, signature: res.data?.signature || null }
    } catch {
      return { alert: a, signature: null }
    }
  }))
  signatures.value = rows
}

async function refresh() {
  if (!summary.value) loading.value = true
  try {
    const [summaryRes, dormsRes, alertsRes]: any[] = await Promise.all([
      http.get('/dashboard/summary'),
      http.get('/dorms'),
      http.get('/alerts', { params: { limit: 20 } }),
    ])
    summary.value = summaryRes.data
    dorms.value = dormsRes.data || []
    alerts.value = alertsRes.data || []
    if (dorms.value.length && !dorms.value.some((d) => d.id === selectedDorm.value)) {
      selectedDorm.value = dorms.value.find((d) => d.room_no === '314')?.id || dorms.value[0].id
    }
    const loadRes: any = await http.get('/load', { params: { dormId: selectedDorm.value, minutes: 60 } })
    loadPoints.value = loadRes.data || []
    await loadSignatures()
    error.value = ''
    lastSync.value = stampTime(new Date().toISOString())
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
  if (points.length === 0) { chart.clear(); return }
  const peak = Math.max(...points.map((p: any) => Number(p.p_w) || 0))
  const peakIndex = points.findIndex((p: any) => Number(p.p_w) === peak)
  const threshold = thresholdValue.value
  const yMax = Math.ceil(Math.max(peak * 1.18, threshold * 1.18, 100) / 100) * 100
  chart.setOption({
    backgroundColor: 'transparent',
    textStyle: { fontFamily: FONT_SANS },
    grid: { left: 42, right: 18, top: 22, bottom: 26 },
    tooltip: { trigger: 'axis', backgroundColor: '#0b2445', borderColor: 'rgba(111,208,255,.2)', textStyle: { color: '#edf6ff', fontSize: 11 } },
    xAxis: {
      type: 'category',
      data: points.map((p: any) => stampTime(p.ts)),
      axisLabel: { color: '#6f8fb2', fontSize: 9, hideOverlap: true, interval: Math.max(1, Math.floor(points.length / 5)), formatter: (v: string) => String(v).slice(0, 5) },
      axisLine: { lineStyle: { color: 'rgba(111,208,255,.14)' } },
      axisTick: { show: false },
    },
    yAxis: {
      type: 'value', max: yMax,
      axisLabel: { color: '#6f8fb2', fontSize: 9 },
      splitLine: { lineStyle: { color: 'rgba(111,208,255,.08)' } },
    },
    series: [{
      type: 'line', smooth: true, symbol: 'none',
      data: points.map((p: any) => Number(p.p_w) || 0),
      lineStyle: { color: '#6fd0ff', width: 2 },
      areaStyle: {
        color: {
          type: 'linear', x: 0, y: 0, x2: 0, y2: 1,
          colorStops: [{ offset: 0, color: 'rgba(111,208,255,.22)' }, { offset: 1, color: 'rgba(111,208,255,0)' }],
        },
      },
      markArea: { silent: true, itemStyle: { color: 'rgba(255,183,77,.04)' }, data: [[{ yAxis: threshold }, { yAxis: yMax }]] },
      markLine: {
        silent: true, symbol: 'none',
        data: [{ yAxis: threshold, label: { formatter: `安全阈值 ${threshold}W`, color: '#ffb74d', position: 'insideEndTop', fontSize: 9 }, lineStyle: { color: '#ffb74d', type: 'dashed', width: 1 } }],
      },
      markPoint: {
        symbol: 'circle', symbolSize: 7,
        data: [{ coord: [peakIndex, peak], value: peak, itemStyle: { color: '#ffb74d' } }],
        label: { show: true, formatter: `${Math.round(peak)}W`, color: '#ffb74d', position: 'top', fontSize: 9, fontWeight: 600 },
      },
    }],
  })
}

function selectDorm(id: number) {
  selectedDorm.value = id
  refresh()
}

function openInject() {
  injectDormId.value = selectedDorm.value
  showInject.value = true
}

async function injectTest() {
  injecting.value = true
  try {
    await http.post('/admin/test/inject', { dormId: injectDormId.value, scenario: injectScenario.value })
    showInject.value = false
    ElMessage.success('已注入合成数据，约 2–5 秒后生成事件签名')
    window.setTimeout(refresh, 3000)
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
    const result = await ElMessageBox.prompt(
      `${dorm.room_no} 宿舍已锁定（${lockRemainingText(dorm.lock_until)}）。请填写解锁原因。`,
      '管理员解锁',
      { confirmButtonText: '确认解锁', cancelButtonText: '取消', inputPlaceholder: '例如：现场核实为误判' },
    )
    reason = result.value || ''
  } catch { return }
  unlocking.value = true
  try {
    await http.post(`/manager/dorms/${dorm.id}/unlock`, { reason })
    ElMessage.success('已解锁，用电已恢复')
    await refresh()
  } catch (e: any) {
    ElMessage.error(e?.response?.data?.message || '解锁失败')
  } finally { unlocking.value = false }
}

function updateClock() {
  clock.value = new Date().toLocaleTimeString('zh-CN', { hour12: false })
}
function resizeChart() { chart?.resize() }

onMounted(() => {
  badgeStore.start()
  syncFullscreen()
  document.addEventListener('fullscreenchange', syncFullscreen)
  updateClock()
  if (route.query.alerts === '1') alertsOpen.value = true
  refresh()
  timer = window.setInterval(refresh, 5000)
  clockTimer = window.setInterval(updateClock, 1000)
  window.addEventListener('resize', resizeChart)
  document.addEventListener('click', onDocClick)
})
watch(() => route.query.alerts, (value) => {
  if (value === '1') alertsOpen.value = true
})

watch(() => route.query.alerts, (value) => {
  if (value === '1') alertsOpen.value = true
})

onUnmounted(() => {
  badgeStore.stop()
  document.removeEventListener('fullscreenchange', syncFullscreen)
  if (timer) window.clearInterval(timer)
  if (clockTimer) window.clearInterval(clockTimer)
  window.removeEventListener('resize', resizeChart)
  document.removeEventListener('click', onDocClick)
  chart?.dispose()
})
</script>

<style scoped>
.command-page {
  --bg: #081d30; --panel: rgba(20, 52, 84, .66); --panel-2: rgba(26, 62, 98, .58); --line: rgba(126,186,246,.22);
  --line-strong: rgba(126,186,246,.34); --text: #f4f9ff; --muted: #a8c2dc; --faint: #94b0cc;
  --accent: #6fd0ff; --blue: #2f7bff; --green: #3ddc97; --amber: #ffb74d; --red: #ff6b6b; --violet: #a99bff;
  position: relative; isolation: isolate;
  min-height: 100vh; display: grid; grid-template-columns: 224px minmax(0,1fr);
  background: var(--bg); color: var(--text);
  font-family: var(--font-sans);
}

/* 背景：雷达图 → 模糊、压暗、加颗粒，形成磨砂底 */
.bg-radar {
  position: fixed; inset: -30px; z-index: 0; pointer-events: none;
  background: url('../../assets/bg-radar.svg') center / cover no-repeat;
  filter: blur(1.6px) saturate(1.25) brightness(1.22);
  transform: scale(1.04);
  opacity: 1;
}
.bg-radar::after {
  content: ''; position: absolute; inset: 0;
  background:
    radial-gradient(1280px 820px at 52% 44%, rgba(5, 18, 31, 0) 26%, rgba(6, 22, 38, .30) 84%),
    linear-gradient(180deg, rgba(6, 22, 38, .26) 0%, rgba(6, 22, 38, .04) 46%, rgba(6, 22, 38, .36) 100%);
}
/* 雷达扫掠：很慢的锥形高光，关闭动效时不显示 */
.bg-sweep {
  position: fixed; left: 50%; top: 44%; width: 1120px; height: 1120px;
  margin: -560px 0 0 -560px; z-index: 0; pointer-events: none;
  border-radius: 50%;
  background: conic-gradient(from 0deg, rgba(111, 208, 255, .16) 0deg, rgba(111, 208, 255, 0) 26deg, rgba(111, 208, 255, 0) 360deg);
  mask-image: radial-gradient(circle, #000 12%, rgba(0,0,0,.75) 44%, transparent 72%);
  -webkit-mask-image: radial-gradient(circle, #000 12%, rgba(0,0,0,.75) 44%, transparent 72%);
  opacity: .55;
  animation: radar-sweep 46s linear infinite;
}
@keyframes radar-sweep { to { transform: rotate(360deg); } }
/* 细颗粒，避免大面积渐变出现色带 */
.bg-grain {
  position: fixed; inset: 0; z-index: 0; pointer-events: none; opacity: .16;
  mix-blend-mode: overlay;
  background-image: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='140' height='140'%3E%3Cfilter id='n'%3E%3CfeTurbulence type='fractalNoise' baseFrequency='.85' numOctaves='2'/%3E%3C/filter%3E%3Crect width='140' height='140' filter='url(%23n)'/%3E%3C/svg%3E");
}
.side, .console-main { position: relative; z-index: 1; }
.command-page *, .command-page *::before, .command-page *::after { box-sizing: border-box; }
button, select { font: inherit; color: inherit; }
.side {
  position: sticky; top: 0; height: 100vh; padding: 20px 14px 16px;
  background:
    radial-gradient(420px 260px at 50% -8%, rgba(92, 172, 255, .28), transparent 70%),
    linear-gradient(180deg, #0b2a44 0%, #11405f 54%, #0b2d49 100%);
  border-right: 1px solid rgba(111, 180, 255, .14);
  display: flex; flex-direction: column; gap: 16px; z-index: 3;
}
.brand { display: flex; align-items: center; gap: 10px; padding: 2px 8px 14px; border-bottom: 1px solid var(--line); }
.brand-mark { width: 34px; height: 34px; border-radius: 10px; display: grid; place-items: center; background: linear-gradient(145deg, #3b8dff, #1b4fa8); color: #eaf6ff; box-shadow: 0 8px 18px -6px rgba(59, 141, 255, .55); flex: none; }
.brand-mark svg { width: 19px; height: 19px; }
.brand b { display: block; font-size: 15px; letter-spacing: 1.2px; }
.brand span { display: block; margin-top: 2px; font-size: 8px; letter-spacing: 1.3px; color: var(--muted); }
.nav-group { display: flex; flex-direction: column; gap: 3px; }
.nav-label { padding: 7px 9px 3px; font-size: 9px; letter-spacing: 1.2px; color: #7d9fc2; }
.nav-item { display: flex; align-items: center; gap: 9px; min-height: 34px; padding: 0 9px; border: 0; border-radius: 8px; background: transparent; color: #a8c3de; text-align: left; cursor: pointer; text-decoration: none; font-size: 12px; transition: background .16s, color .16s; }
.nav-item svg { width: 15px; height: 15px; flex: none; opacity: .8; }
.nav-item:hover { background: rgba(77, 157, 255, .12); color: #d3e8ff; }
.nav-item.on { background: linear-gradient(90deg, rgba(77, 157, 255, .24), rgba(77, 157, 255, .07)); color: #8cc4ff; font-weight: 600; box-shadow: inset 3px 0 0 #4d9dff; }
.nav-badge.zero { background: rgba(255,255,255,.06); color: #7f9bb8; }
.nav-badge { margin-left: auto; min-width: 18px; height: 18px; padding: 0 5px; border-radius: 9px; display: inline-grid; place-items: center; font-size: 9px; background: rgba(245, 158, 11, .18); color: #fbbf24; }
.nav-item.on .nav-badge { background: rgba(77, 157, 255, .2); color: #8cc4ff; }
.side-foot {
  margin-top: auto;
  border: 1px solid rgba(111, 180, 255, .16);
  border-radius: 12px;
  padding: 10px 10px 9px;
  background: linear-gradient(145deg, rgba(255, 255, 255, .07), rgba(77, 157, 255, .05));
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, .06);
}
.side-foot::after {
  content: '让每一度电，都有迹可循';
  display: block; margin-top: 8px; padding-top: 7px;
  border-top: 1px solid rgba(111, 180, 255, .14);
  color: #7395b8; font-size: 8px; letter-spacing: .2px;
}
.side-foot .row { display: flex; align-items: center; justify-content: space-between; color: #9db8d4; font-size: 10px; }
.side-foot .row + .row { margin-top: 8px; }
.side-foot b { color: #e4f0ff; font-weight: 500; }
.side-foot .online { display: inline-flex; align-items: center; gap: 5px; color: #4ade80; }
.dot { width: 5px; height: 5px; border-radius: 50%; background: currentColor; display: inline-block; }
.console-main { min-width: 0; }
.topbar {
  height: 62px; padding: 0 22px; display: flex; align-items: center; justify-content: space-between;
  border-bottom: 1px solid var(--line); background: rgba(11, 35, 58, .66);
  backdrop-filter: blur(18px) saturate(135%); -webkit-backdrop-filter: blur(18px) saturate(135%);
  position: sticky; top: 0; z-index: 4;
}
.crumb { display: flex; align-items: center; gap: 8px; color: var(--muted); font-size: 11px; }
.crumb b { color: var(--text); font-size: 13px; }
.top-actions { display: flex; align-items: center; gap: 14px; }
.live-pill { display: inline-flex; align-items: center; gap: 6px; height: 26px; padding: 0 10px; border-radius: 999px; background: rgba(61,220,151,.10); color: var(--green); font-size: 10px; }
.live-pill i { width: 5px; height: 5px; border-radius: 50%; background: currentColor; box-shadow: 0 0 0 4px rgba(61,220,151,.10); }
.mode-btn { display: inline-flex; align-items: center; gap: 5px; height: 30px; padding: 0 11px; border-radius: 7px; border: 1px solid var(--line-strong); background: transparent; color: var(--muted); font-size: 10.5px; cursor: pointer; }
.mode-btn svg { width: 13px; height: 13px; }
.mode-btn:hover { color: var(--accent); border-color: rgba(111, 208, 255, .45); }
.mode-btn:hover { color: var(--accent); border-color: var(--accent); }
.clock { color: var(--muted); font-size: 10.5px; }
.user-wrap { position: relative; padding-left: 13px; border-left: 1px solid var(--line); }
.user { display: flex; align-items: center; gap: 8px; padding: 3px 5px 3px 3px; border: 0; border-radius: 9px; background: transparent; color: inherit; cursor: pointer; }
.user:hover { background: rgba(111,208,255,.07); }
.user:focus-visible { outline: 2px solid var(--accent); outline-offset: 2px; }
.user-chev { width: 13px; height: 13px; color: var(--faint); }
.user-menu { position: absolute; right: 0; top: calc(100% + 8px); width: 160px; padding: 5px; background: #0b2445; border: 1px solid var(--line-strong); border-radius: 10px; box-shadow: 0 18px 40px -16px #000; z-index: 30; }
.user-menu button { display: block; width: 100%; height: 31px; padding: 0 9px; border: 0; border-radius: 6px; background: transparent; color: var(--text); text-align: left; font-size: 10.5px; cursor: pointer; }
.user-menu button:hover { background: rgba(47,123,255,.16); color: var(--accent); }

.avatar { width: 34px; height: 34px; border-radius: 50%; background: rgba(77, 157, 255, .18); color: #cfe6ff; display: grid; place-items: center; font-size: 12px; font-weight: 600; }
.who-text { display: flex; flex-direction: column; align-items: flex-start; line-height: 1.25; }
.user .n { font-size: 12.5px; font-weight: 500; color: #eaf3ff; }
.user .r { font-size: 11px; color: #8fabca; }
.view { padding: 22px; }
.state-banner { margin-bottom: 14px; padding: 10px 12px; border: 1px solid rgba(255,107,107,.3); background: rgba(255,107,107,.08); color: #ffb0b0; border-radius: 9px; display: flex; justify-content: space-between; font-size: 11px; }
.state-banner button { border: 0; background: transparent; color: #ffb0b0; text-decoration: underline; cursor: pointer; }
.screen-head { display: flex; align-items: flex-end; justify-content: space-between; gap: 16px; margin-bottom: 16px; }
.screen-head h1 { margin: 0; font-size: 28px; line-height: 1.2; letter-spacing: -.6px; }
.screen-head .sub { margin: 5px 0 0; color: var(--muted); font-size: 10.5px; }
.head-right { display: flex; align-items: center; gap: 8px; }
.ghost, .primary { height: 29px; padding: 0 11px; border-radius: 7px; border: 1px solid var(--line); background: transparent; color: var(--muted); font-size: 10px; cursor: pointer; }
.primary { border-color: rgba(111,208,255,.45); background: rgba(47,123,255,.20); color: var(--accent); }
.kpis { display: grid; grid-template-columns: repeat(4,1fr); gap: 12px; margin-bottom: 14px; }
.kpi {
  padding: 13px 15px;
  background-color: var(--panel);
  background-image: linear-gradient(158deg, rgba(255, 255, 255, .075) 0%, rgba(255, 255, 255, .012) 40%, rgba(255, 255, 255, 0) 66%);
  border: 1px solid rgba(126, 190, 240, .18); border-radius: 12px;
  display: flex; align-items: center; gap: 12px; min-width: 0;
  backdrop-filter: blur(20px) saturate(135%);
  -webkit-backdrop-filter: blur(20px) saturate(135%);
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, .08);
}
.kpi-ico { width: 34px; height: 34px; border-radius: 9px; display: grid; place-items: center; background: rgba(111,208,255,.10); color: var(--accent); flex: none; }
.kpi-ico.amber { background: rgba(255,183,77,.10); color: var(--amber); }.kpi-ico.green { background: rgba(61,220,151,.10); color: var(--green); }.kpi-ico.violet { background: rgba(169,155,255,.10); color: var(--violet); }
.kpi-ico svg { width: 16px; height: 16px; }
.kpi span { display: block; color: var(--muted); font-size: 9.5px; }
.kpi b { display: block; margin-top: 2px; font-size: 21px; line-height: 1.15; font-weight: 600; }
.kpi b small { margin-left: 2px; font-size: 9px; color: var(--faint); font-weight: 400; }
.kpi .trend { margin-left: auto; font-size: 9px; color: var(--green); white-space: nowrap; }
.amber-text { color: var(--amber) !important; }
.loading { padding: 40px; color: var(--muted); font-size: 12px; }
.command-grid { display: grid; grid-template-columns: 282px minmax(0,1fr) 310px; gap: 14px; align-items: stretch; }
.left-stack, .center-stack, .right-stack { display: flex; flex-direction: column; gap: 14px; min-width: 0; }
.panel {
  background-color: var(--panel);
  background-image: linear-gradient(158deg, rgba(255, 255, 255, .075) 0%, rgba(255, 255, 255, .015) 34%, rgba(255, 255, 255, 0) 62%);
  border: 1px solid rgba(126, 190, 240, .20); border-radius: 16px;
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, .09), 0 26px 60px -36px rgba(0, 0, 0, .8);
  backdrop-filter: blur(22px) saturate(135%);
  -webkit-backdrop-filter: blur(22px) saturate(135%);
  min-width: 0;
}
.panel-head { display: flex; align-items: center; justify-content: space-between; gap: 10px; padding: 14px 16px 10px; }
.panel-head h2 { margin: 0; font-size: 13px; font-weight: 600; }
.panel-head .more { border: 0; background: transparent; color: var(--muted); font-size: 9.5px; cursor: pointer; padding: 0; }
.panel-head .more:hover { color: var(--accent); }
.count-pill { min-width: 19px; height: 19px; padding: 0 6px; display: inline-grid; place-items: center; border-radius: 999px; background: rgba(255,183,77,.16); color: var(--amber); font-size: 9px; }
.empty { padding: 16px; color: var(--faint); font-size: 10px; }
.todo-list { padding: 0 12px 12px; display: flex; flex-direction: column; gap: 7px; }
.todo { width: 100%; border: 1px solid var(--line); border-radius: 9px; background: var(--panel-2); padding: 9px 10px; display: flex; align-items: center; gap: 9px; text-align: left; cursor: pointer; }
.todo:hover { border-color: var(--line-strong); background: rgba(47,123,255,.10); }
.todo > b { width: 27px; height: 27px; border-radius: 8px; display: grid; place-items: center; background: rgba(255,183,77,.14); color: var(--amber); font-size: 13px; flex: none; }
.todo:nth-child(2) > b { background: rgba(47,123,255,.16); color: var(--accent); }.todo:nth-child(3) > b { background: rgba(255,107,107,.13); color: var(--red); }
.todo strong { display: block; font-size: 10.5px; font-weight: 600; }.todo small { display: block; margin-top: 2px; color: var(--muted); font-size: 8.5px; }.todo .arrow { margin-left: auto; color: var(--faint); font-size: 13px; }
.alert-list { padding: 0 12px 10px; display: flex; flex-direction: column; gap: 2px; }
.alert-row { width: 100%; border: 0; border-bottom: 1px solid var(--line); background: transparent; display: flex; align-items: center; gap: 9px; padding: 9px 3px; text-align: left; cursor: pointer; }
.alert-row:last-child { border-bottom: 0; }.alert-row:hover { background: rgba(111,208,255,.05); }
.sev { width: 6px; height: 6px; border-radius: 50%; flex: none; background: var(--muted); }.sev.warning { background: var(--amber); box-shadow: 0 0 0 3px rgba(255,183,77,.10); }.sev.danger { background: var(--red); box-shadow: 0 0 0 3px rgba(255,107,107,.10); }.sev.info { background: var(--accent); }
.alert-main { min-width: 0; }.alert-main b { display: block; font-size: 10.5px; font-weight: 600; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }.alert-main span { display: block; margin-top: 2px; color: var(--muted); font-size: 8.5px; }.alert-row time { margin-left: auto; color: var(--faint); font-size: 8.5px; white-space: nowrap; }
.legend { display: flex; align-items: center; gap: 10px; color: var(--muted); font-size: 8.5px; }.legend i { width: 5px; height: 5px; border-radius: 50%; display: inline-block; margin-right: 4px; }.legend .ok { background: var(--green); }.legend .warn { background: var(--amber); }.legend .danger { background: var(--red); }.legend .lock { background: var(--faint); }
.floor-wrap { padding: 0 15px 12px; }.floor-row { display: grid; grid-template-columns: 30px minmax(0,1fr); gap: 8px; padding: 5px 0; }.floor-row + .floor-row { border-top: 1px dashed var(--line); }.floor-label { display: flex; align-items: center; justify-content: center; color: var(--faint); font-size: 9px; font-family: var(--font-mono); }.rooms { display: grid; grid-template-columns: repeat(5,minmax(0,1fr)); gap: 7px; }
.room { border: 1px solid var(--line); border-radius: 8px; background: rgba(111,208,255,.06); padding: 7px; text-align: left; cursor: pointer; color: var(--text); min-width: 0; }.room:hover { border-color: var(--line-strong); }.room b { display: block; font-size: 10px; font-weight: 600; font-family: var(--font-mono); }.room small { display: flex; align-items: center; justify-content: space-between; margin-top: 4px; color: var(--muted); font-size: 8px; }.room small i { width: 4px; height: 4px; border-radius: 50%; background: var(--green); }.room.warning { background: rgba(255,183,77,.10); border-color: rgba(255,183,77,.36); }.room.warning i { background: var(--amber); }.room.severe { background: rgba(255,107,107,.12); border-color: rgba(255,107,107,.42); }.room.severe i { background: var(--red); }.room.locked { background: rgba(140,160,180,.08); border-color: rgba(140,160,180,.18); opacity: .75; }.room.locked i { background: var(--faint); }.room.selected { outline: 2px solid var(--accent); outline-offset: 1px; background: rgba(47,123,255,.20); }.room.selected b { color: var(--accent); }
.trend-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 10px; padding: 13px 16px 0; }.trend-head h2 { margin: 0; font-size: 13px; }.trend-head p { margin: 3px 0 0; color: var(--muted); font-size: 9px; }.trend-meta { display: flex; gap: 14px; text-align: right; }.trend-meta span { display: block; color: var(--muted); font-size: 8px; }.trend-meta b { display: block; margin-top: 1px; font-size: 14px; }.trend-meta b.warn { color: var(--amber); }.signature-label { font-size: 10px !important; color: var(--amber) !important; }
.chart-wrap { position: relative; padding: 0 8px 4px; }.chart { height: 205px; }.chart-hint { position: absolute; inset: 0; display: grid; place-items: center; color: var(--faint); font-size: 10px; }
.room-action { padding: 0 16px 13px; display: flex; align-items: center; justify-content: space-between; color: var(--amber); font-size: 10px; }.room-action button { border: 1px solid rgba(255,183,77,.35); background: rgba(255,183,77,.08); color: var(--amber); border-radius: 6px; padding: 4px 8px; cursor: pointer; font-size: 9px; }
.risk { display: flex; align-items: center; gap: 15px; padding: 0 16px 14px; }.donut { width: 90px; height: 90px; border-radius: 50%; flex: none; display: grid; place-items: center; position: relative; }.donut::after { content: ""; position: absolute; inset: 10px; border-radius: 50%; background: var(--panel); }.donut span { position: relative; z-index: 1; text-align: center; font-size: 8px; color: var(--muted); }.donut b { display: block; font-size: 20px; line-height: 1.1; color: var(--text); }.risk-legend { flex: 1; display: flex; flex-direction: column; gap: 6px; }.risk-legend div { display: flex; align-items: center; font-size: 9px; color: var(--muted); }.risk-legend i { width: 5px; height: 5px; border-radius: 50%; margin-right: 6px; }.risk-legend .ok { background: var(--green); }.risk-legend .warn { background: var(--amber); }.risk-legend .danger { background: var(--red); }.risk-legend .lock { background: var(--faint); }.risk-legend b { margin-left: auto; font-size: 10px; color: var(--text); }
.rank { padding: 2px 16px 14px; display: flex; flex-direction: column; gap: 8px; }.rank-row { display: flex; align-items: center; gap: 7px; font-size: 9px; color: var(--muted); }.rank-row em { width: 15px; font-style: normal; color: var(--faint); font-family: var(--font-mono); }.rank-row span { width: 31px; color: var(--text); }.rank-bar { flex: 1; height: 4px; border-radius: 2px; background: rgba(111,208,255,.08); overflow: hidden; }.rank-bar i { display: block; height: 100%; border-radius: 2px; }.rank-row b { width: 16px; text-align: right; color: var(--text); font-family: var(--font-mono); }
.signature-list { padding: 0 16px 14px; display: flex; flex-direction: column; gap: 7px; }.signature { width: 100%; padding: 8px 9px; border-radius: 8px; background: var(--panel-2); border: 1px solid var(--line); display: flex; align-items: center; gap: 8px; text-align: left; cursor: pointer; }.signature:hover { border-color: var(--line-strong); }.sig-icon { width: 24px; height: 24px; border-radius: 7px; display: grid; place-items: center; background: rgba(255,183,77,.12); color: var(--amber); font-size: 10px; flex: none; }.sig-icon.warn { background: rgba(255,183,77,.12); color: var(--amber); }.sig-icon.info { background: rgba(47,123,255,.12); color: var(--accent); }.sig-icon.ok { background: rgba(61,220,151,.10); color: var(--green); }.signature b { display: block; font-size: 9.5px; }.signature span { display: block; color: var(--muted); font-size: 8px; margin-top: 1px; }.signature time { margin-left: auto; color: var(--faint); font-size: 8px; }
.bottom-strip { display: grid; grid-template-columns: repeat(4,1fr); gap: 1px; margin-top: 14px; background: var(--line); border: 1px solid var(--line); border-radius: 12px; overflow: hidden; }.bottom-strip div { background: var(--panel); padding: 10px 15px; display: flex; align-items: center; gap: 9px; }.bottom-strip svg { width: 15px; height: 15px; color: var(--accent); flex: none; }.bottom-strip span { display: block; color: var(--muted); font-size: 8.5px; }.bottom-strip b { display: block; font-size: 15px; line-height: 1.2; }.bottom-strip b small { font-size: 8px; color: var(--faint); font-weight: 400; }
.num { font-family: var(--font-mono); font-variant-numeric: tabular-nums; }
.drawer-backdrop { position: fixed; inset: 0; background: rgba(1,9,20,.55); backdrop-filter: blur(3px); display: flex; justify-content: flex-end; z-index: 25; }
.alert-drawer { width: 390px; max-width: 92vw; height: 100%; background: var(--panel); border-left: 1px solid var(--line-strong); box-shadow: -20px 0 60px -20px #000; display: flex; flex-direction: column; padding: 18px; }
.drawer-head { display: flex; align-items: flex-start; justify-content: space-between; padding-bottom: 13px; border-bottom: 1px solid var(--line); }
.drawer-head h2 { margin: 0; font-size: 16px; }.drawer-head p { margin: 4px 0 0; color: var(--muted); font-size: 9.5px; }
.drawer-close { border: 0; background: transparent; color: var(--muted); font-size: 22px; line-height: 1; cursor: pointer; }
.drawer-list { flex: 1; overflow: auto; padding: 6px 0; }
.drawer-row { width: 100%; border: 0; border-bottom: 1px solid var(--line); background: transparent; display: flex; align-items: center; gap: 9px; padding: 11px 3px; text-align: left; cursor: pointer; }.drawer-row:hover { background: rgba(111,208,255,.05); }.drawer-row b { display: block; font-size: 10.5px; }.drawer-row span { display: block; margin-top: 3px; color: var(--muted); font-size: 8.5px; }.drawer-arrow { margin-left: auto; color: var(--faint); font-size: 15px; }
.drawer-empty { padding: 40px 10px; color: var(--muted); text-align: center; font-size: 10px; line-height: 1.8; }
.drawer-foot { height: 34px; border: 1px solid var(--line); border-radius: 7px; background: transparent; color: var(--accent); font-size: 10px; cursor: pointer; }
.drawer-backdrop { position: fixed; inset: 0; background: rgba(1,9,20,.55); backdrop-filter: blur(3px); display: flex; justify-content: flex-end; z-index: 25; }
.alert-drawer { width: 390px; max-width: 92vw; height: 100%; background: var(--panel); border-left: 1px solid var(--line-strong); box-shadow: -20px 0 60px -20px #000; display: flex; flex-direction: column; padding: 18px; }
.drawer-head { display: flex; align-items: flex-start; justify-content: space-between; padding-bottom: 13px; border-bottom: 1px solid var(--line); }
.drawer-head h2 { margin: 0; font-size: 16px; }.drawer-head p { margin: 4px 0 0; color: var(--muted); font-size: 9.5px; }
.drawer-close { border: 0; background: transparent; color: var(--muted); font-size: 22px; line-height: 1; cursor: pointer; }
.drawer-list { flex: 1; overflow: auto; padding: 6px 0; }
.drawer-row { width: 100%; border: 0; border-bottom: 1px solid var(--line); background: transparent; display: flex; align-items: center; gap: 9px; padding: 11px 3px; text-align: left; cursor: pointer; }.drawer-row:hover { background: rgba(111,208,255,.05); }.drawer-row b { display: block; font-size: 10.5px; }.drawer-row span { display: block; margin-top: 3px; color: var(--muted); font-size: 8.5px; }.drawer-arrow { margin-left: auto; color: var(--faint); font-size: 15px; }
.drawer-empty { padding: 40px 10px; color: var(--muted); text-align: center; font-size: 10px; line-height: 1.8; }
.drawer-foot { height: 34px; border: 1px solid var(--line); border-radius: 7px; background: transparent; color: var(--accent); font-size: 10px; cursor: pointer; }
.modal-backdrop { position: fixed; inset: 0; background: rgba(1,9,20,.65); backdrop-filter: blur(4px); display: grid; place-items: center; z-index: 20; }.modal { width: 390px; background: #0b2445; border: 1px solid rgba(111,208,255,.25); border-radius: 14px; padding: 18px; box-shadow: 0 30px 80px -20px #000; }.modal-head { display: flex; align-items: center; justify-content: space-between; }.modal-head h2 { margin: 0; font-size: 15px; }.modal-head button { border: 0; background: transparent; color: var(--muted); font-size: 20px; cursor: pointer; }.modal-sub { color: var(--muted); font-size: 10px; line-height: 1.6; margin: 8px 0 14px; }.modal-field { display: block; margin-top: 10px; }.modal-field span { display: block; color: var(--muted); font-size: 9px; margin-bottom: 4px; }.modal-field select { width: 100%; height: 34px; border-radius: 7px; border: 1px solid var(--line); background: var(--panel-2); color: var(--text); padding: 0 9px; outline: none; }.modal-actions { display: flex; justify-content: flex-end; gap: 8px; margin-top: 18px; }
@media (max-width: 1240px) { .command-grid { grid-template-columns: 260px minmax(0,1fr); }.right-stack { grid-column: 1/-1; flex-direction: row; }.right-stack .panel { flex: 1; } }
@media (max-width: 900px) { .command-page { grid-template-columns: 1fr; }.side { display: none; }.kpis { grid-template-columns: repeat(2,1fr); }.command-grid { grid-template-columns: 1fr; }.right-stack { flex-direction: column; }.view { padding: 14px; }.topbar { padding: 0 14px; }.screen-head { align-items: flex-start; flex-direction: column; }.head-right { align-self: stretch; }.clock { display: none; }.right-stack { grid-column: auto; } }
</style>
