<template>
  <div class="aw-root" :class="{ fullscreen, dragging: panelDragging }">
    <Transition name="aw-panel">
      <section
        v-if="open"
        id="ansu-assistant-panel"
        ref="panelEl"
        class="aw-panel"
        :class="{ floating: !fullscreen, 'is-measuring': measuring }"
        :style="panelStyle"
        role="complementary"
        aria-label="安宿智能助手"
      >
        <header
          class="aw-head"
          @pointerdown="onPanelDragStart"
          @pointermove="onPanelDragMove"
          @pointerup="onPanelDragEnd"
          @pointercancel="onPanelDragEnd"
        >
          <div class="aw-topbar">
            <div class="aw-id">
              <b>小安</b>
              <span class="aw-ai">AI</span>
              <span class="aw-status"><i />在线</span>
            </div>
            <div class="aw-actions">
              <button class="aw-textbtn" title="开始一个新对话" aria-label="新对话" @click="reset">
                <svg viewBox="0 0 24 24" fill="none"><path d="M20 11a8 8 0 1 0-2.3 5.7" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" /><path d="M20 4v7h-7" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" /></svg>
                <span>新对话</span>
              </button>
              <button
                class="aw-textbtn"
                :title="fullscreen ? '退出全屏（Esc）' : '全屏'"
                :aria-label="fullscreen ? '退出全屏' : '全屏'"
                :aria-pressed="fullscreen"
                @click="toggleFullscreen"
              >
                <svg v-if="!fullscreen" viewBox="0 0 24 24" fill="none"><path d="M8 4H4v4M16 4h4v4M20 16v4h-4M4 16v4h4" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" /></svg>
                <svg v-else viewBox="0 0 24 24" fill="none"><path d="M9 4v5H4M15 4v5h5M15 20v-5h5M9 20v-5H4" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" /></svg>
                <span>{{ fullscreen ? '退出' : '全屏' }}</span>
              </button>
              <button class="aw-textbtn" title="收起助手" aria-label="收起助手" @click="closePanel">
                <span>收起</span>
                <svg viewBox="0 0 24 24" fill="none"><path d="m6 9 6 6 6-6" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round" /></svg>
              </button>
            </div>
          </div>
          <div class="aw-avatar"><Mascot /></div>
        </header>

        <div ref="threadEl" class="aw-thread" :class="{ empty: messages.length === 0 }" role="log" aria-live="polite" aria-label="对话记录">
          <div v-if="messages.length === 0" class="aw-welcome">
            <p class="aw-lead">{{ greetingText }}</p>
            <div class="aw-caps">
              <span v-for="cap in catalog.capabilities" :key="cap.key">{{ cap.title }}</span>
            </div>
            <div class="aw-feature-list">
              <div v-for="cap in catalog.capabilities" :key="cap.key">
                <b>{{ cap.title }}</b>
                <span>{{ cap.desc }}</span>
              </div>
            </div>
            <div class="aw-starters">
              <button v-for="s in catalog.starters" :key="s.title" @click="ask(s.q)">
                <span class="aw-starter-title">{{ s.title }}</span>
                <span class="aw-starter-q">{{ s.q }}</span>
                <svg viewBox="0 0 24 24" fill="none"><path d="m9 6 6 6-6 6" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" /></svg>
              </button>
            </div>
            <p class="aw-tipbox">怎么问更准：带上设备名或数字，例如“热得快算违规吗”“宿舍多少瓦会跳闸”；也可以直接问用电常识，例如“电器着火先做什么”。命中多条时只引用最相关的一份规定。</p>
          </div>

          <template v-for="(msg, idx) in messages" :key="idx">
            <div v-if="msg.role === 'user'" class="aw-msg user">{{ msg.text }}</div>
            <div v-else class="aw-msg bot">
              <ProcessTrace
                :stages="msg.stages || []"
                :loading="!!msg.loading"
                :finished="!msg.loading"
                :stopped="!!msg.stopped"
                :total-ms="msg.totalMs ?? null"
                :trace="msg.trace || null"
              />
              <span v-if="msg.source" class="aw-source" :class="qaSourceClass(msg.source, msg.intent)">{{ sourceText(msg.source, msg.intent) }}</span>
              <AnswerBody
                v-if="msg.text"
                :text="msg.text"
                :citations="msg.citations || []"
                :loading="!!msg.loading"
                :active-cite="msg.activeCite ?? null"
                @cite-click="(ci) => openCitation(idx, ci)"
              />
              <div v-if="msg.links && msg.links.length" class="aw-links">
                <button v-for="(link, li) in msg.links" :key="li" type="button" class="aw-link" @click="goLink(link.path)">
                  {{ link.label }} →
                </button>
              </div>
              <template v-if="msg.citations && msg.citations.length">
                <button
                  type="button"
                  class="aw-cite"
                  :aria-expanded="!!msg.openCites"
                  @click="toggleCites(idx)"
                >
                  <svg viewBox="0 0 24 24" fill="none"><path d="M5 4h10l4 4v12H5V4Z" stroke="currentColor" stroke-width="1.6" stroke-linejoin="round" /><path d="M15 4v4h4" stroke="currentColor" stroke-width="1.6" /></svg>
                  <span>依据条款 · {{ msg.citations.length }} 条</span>
                  <svg class="aw-chev" :class="{ up: !!msg.openCites }" viewBox="0 0 24 24" fill="none"><path d="m9 6 6 6-6 6" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" /></svg>
                </button>
                <div v-if="msg.openCites" class="aw-cite-list">
                  <div
                    v-for="(c, ci) in msg.citations"
                    :key="ci"
                    class="aw-cite-card"
                    :class="{ on: msg.activeCite === ci, expired: c.expired }"
                    :data-cite="`${idx}-${ci}`"
                  >
                    <div class="aw-cite-top">
                      <b>{{ ci + 1 }}. {{ c.article_no || '条款片段' }}</b>
                      <span class="aw-cite-doc">{{ c.document_title }}</span>
                    </div>
                    <p v-if="c.version || c.effective_from" class="aw-cite-meta">
                      版本 {{ c.version || '—' }}<template v-if="c.effective_from"> · 生效 {{ c.effective_from }}</template><template v-if="c.expired"> · <em>已过期</em></template>
                    </p>
                    <p class="aw-cite-text">{{ c.snippet }}</p>
                    <template v-if="c.content">
                      <p v-if="msg.activeCite === ci" class="aw-cite-full">{{ c.content }}</p>
                      <button type="button" class="aw-cite-toggle" @click="toggleCiteCard(idx, ci)">
                        {{ msg.activeCite === ci ? '收起条款' : '点击查看完整条款' }}
                      </button>
                    </template>
                  </div>
                </div>
              </template>
              <MessageActions v-if="!msg.loading && msg.text" :text="msg.text" :request-id="msg.requestId" />
            </div>
          </template>
        </div>

        <div v-if="messages.length" class="aw-quick">
          <span class="aw-quick-label">继续问</span>
          <button v-for="q in quickSuggestions" :key="q" @click="ask(q)">{{ q }}</button>
        </div>

        <form class="aw-form" :class="{ focused: inputFocused, generating: loading }" @submit.prevent="ask()">
          <textarea
            ref="inputEl"
            v-model="draft"
            rows="1"
            aria-label="输入问题"
            placeholder="问问违规电器、功率限额、常识或报修…（Enter 发送，Shift+Enter 换行）"
            maxlength="200"
            @input="autoGrow"
            @focus="inputFocused = true"
            @blur="inputFocused = false"
            @keydown="onKeydown"
            @compositionstart="composing = true"
            @compositionend="composing = false"
          />
          <button v-if="loading" class="aw-send stop" type="button" aria-label="停止生成" title="停止生成" @click="stop">
            <svg viewBox="0 0 24 24" fill="none"><rect x="7" y="7" width="10" height="10" rx="2" fill="currentColor" /></svg>
          </button>
          <button v-else class="aw-send" type="submit" :disabled="!draft.trim()" aria-label="发送">
            <svg viewBox="0 0 24 24" fill="none"><path d="M12 19V5M6.5 10.5 12 5l5.5 5.5" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" /></svg>
          </button>
        </form>
        <p class="aw-note">内容由 AI 生成，仅供参考；判定与处置以系统记录和规定原文为准</p>
      </section>
    </Transition>

    <button
      v-if="!open"
      ref="launcherEl"
      class="aw-launcher"
      :class="{ 'tip-right': launcherPos ? launcherPos.left < 150 : false }"
      :style="launcherStyle"
      aria-label="打开安宿助手"
      aria-controls="ansu-assistant-panel"
      aria-expanded="false"
      @click="onLauncherClick"
      @pointerdown="onDragStart"
      @pointermove="onDragMove"
      @pointerup="onDragEnd"
      @pointercancel="onDragEnd"
    >
      <span class="aw-launcher-avatar"><Mascot /></span>
      <span class="aw-tip">有问题？问小安</span>
    </button>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import http from '../api/http'
import { qaSourceClass, qaSourceText } from '../utils/labels'
import { useQaCatalog } from '../composables/useQaCatalog'
import { useQaStream, type ChatTurn, type Citation, type QaLink, type QaMeta, type QaStatus, type QaTrace } from '../composables/useQaStream'
import Mascot from './Mascot.vue'
import ProcessTrace from './assistant/ProcessTrace.vue'
import AnswerBody from './assistant/AnswerBody.vue'
import MessageActions from './assistant/MessageActions.vue'
import { createTyper, type Typer } from '../utils/typer'

type Message = {
  role: 'user' | 'assistant'
  text: string
  loading?: boolean
  stopped?: boolean
  source?: string
  intent?: string
  citations?: Citation[]
  links?: QaLink[]
  latency?: number
  requestId?: string
  trace?: QaTrace
  stages?: QaStatus[]
  totalMs?: number | null
  startedAt?: number
  openCites?: boolean
  activeCite?: number | null
}

const props = defineProps<{
  greeting?: string
  suggestions?: string[]
}>()

const router = useRouter()
const { catalog, load: loadCatalog } = useQaCatalog()
const greetingText = computed(() => props.greeting || catalog.value.greeting)
const quickSuggestions = computed(() =>
  props.suggestions && props.suggestions.length ? props.suggestions : catalog.value.suggestions,
)

const open = ref(false)
const fullscreen = ref(false)
const draft = ref('')
const loading = ref(false)
const messages = ref<Message[]>([])
const threadEl = ref<HTMLElement | null>(null)
const inputEl = ref<HTMLTextAreaElement | null>(null)
const launcherEl = ref<HTMLButtonElement | null>(null)
const panelEl = ref<HTMLElement | null>(null)
const inputFocused = ref(false)
const composing = ref(false)

let activeStream: ReturnType<typeof useQaStream> | null = null
let activeTyper: Typer | null = null

const LINK_WHITELIST = /^\/m\/(alerts\/\d+|repairs|home|qa|notifications)$|^\/(admin\/dashboard|repair\/workbench|counselor\/overview)$/

function sourceText(source?: string, intent?: string) {
  return qaSourceText(source, intent)
}

function goLink(path: string) {
  if (!LINK_WHITELIST.test(path)) return
  void router.push(path)
}

onMounted(() => {
  // 默认收起，避免面板遮挡页面右侧的告警/详情入口；点击悬浮球再展开。
  // 全屏为面板自身的铺满模式（在预览 iframe 内也能生效），不依赖浏览器 Fullscreen API。
  window.addEventListener('keydown', onGlobalKey)
  window.addEventListener('resize', onViewportResize)
  restoreLauncherPos()
  void loadCatalog()
})

onBeforeUnmount(() => {
  window.removeEventListener('keydown', onGlobalKey)
  window.removeEventListener('resize', onViewportResize)
  activeStream?.abort()
  activeTyper?.cancel()
})

/* ---------- 悬浮球拖动（位置持久化，透明无边框） ---------- */
const launcherPos = ref<{ left: number; top: number } | null>(null)
const launcherStyle = computed(() =>
  launcherPos.value
    ? {
        position: 'fixed' as const,
        left: `${launcherPos.value.left}px`,
        top: `${launcherPos.value.top}px`,
        right: 'auto',
        bottom: 'auto',
      }
    : {},
)

let dragState: {
  pointerId: number
  startX: number
  startY: number
  originLeft: number
  originTop: number
  moved: boolean
} | null = null
let suppressClick = false

function clampLauncherPos(left: number, top: number) {
  const el = launcherEl.value
  const w = el?.offsetWidth || 66
  const h = el?.offsetHeight || 66
  const pad = 6
  return {
    left: Math.min(Math.max(pad, left), Math.max(pad, window.innerWidth - w - pad)),
    top: Math.min(Math.max(pad, top), Math.max(pad, window.innerHeight - h - pad)),
  }
}

function restoreLauncherPos() {
  try {
    const raw = localStorage.getItem('ansu_assistant_pos')
    if (!raw) return
    const saved = JSON.parse(raw)
    if (typeof saved?.left === 'number' && typeof saved?.top === 'number') {
      launcherPos.value = clampLauncherPos(saved.left, saved.top)
    }
  } catch {
    // 无效存档直接忽略，回到默认角落
  }
}

function onViewportResize() {
  if (launcherPos.value) {
    launcherPos.value = clampLauncherPos(launcherPos.value.left, launcherPos.value.top)
  }
  if (panelPos.value && !fullscreen.value && panelEl.value) {
    const pad = 6
    const w = panelEl.value.offsetWidth
    const h = panelEl.value.offsetHeight
    panelPos.value = {
      left: Math.min(Math.max(pad, panelPos.value.left), Math.max(pad, window.innerWidth - w - pad)),
      top: Math.min(Math.max(pad, panelPos.value.top), Math.max(pad, window.innerHeight - h - pad)),
    }
  }
}

function onDragStart(e: PointerEvent) {
  if (e.button !== 0) return
  const el = launcherEl.value
  if (!el) return
  const rect = el.getBoundingClientRect()
  dragState = {
    pointerId: e.pointerId,
    startX: e.clientX,
    startY: e.clientY,
    originLeft: rect.left,
    originTop: rect.top,
    moved: false,
  }
  try {
    el.setPointerCapture(e.pointerId)
  } catch {
    // ignore
  }
}

function onDragMove(e: PointerEvent) {
  if (!dragState || e.pointerId !== dragState.pointerId) return
  const dx = e.clientX - dragState.startX
  const dy = e.clientY - dragState.startY
  if (!dragState.moved && Math.hypot(dx, dy) > 4) {
    dragState.moved = true
  }
  if (!dragState.moved) return
  launcherPos.value = clampLauncherPos(dragState.originLeft + dx, dragState.originTop + dy)
}

function onDragEnd(e: PointerEvent) {
  if (!dragState || e.pointerId !== dragState.pointerId) return
  const moved = dragState.moved
  dragState = null
  try {
    launcherEl.value?.releasePointerCapture(e.pointerId)
  } catch {
    // ignore
  }
  if (moved) {
    // 拖动结束后浏览器仍会派发一次 click，这里拦掉避免误打开面板
    suppressClick = true
    window.setTimeout(() => {
      suppressClick = false
    }, 80)
    if (launcherPos.value) {
      try {
        localStorage.setItem('ansu_assistant_pos', JSON.stringify(launcherPos.value))
      } catch {
        // ignore
      }
    }
  }
}

function onLauncherClick() {
  if (suppressClick) {
    suppressClick = false
    return
  }
  void openPanel()
}

/** 面板全屏：铺满当前可视区域；Esc 或再次点击“退出”还原。 */
function toggleFullscreen() {
  fullscreen.value = !fullscreen.value
}

/* ---------- 对话面板拖动 & 跟随小安位置打开 ---------- */
const panelPos = ref<{ left: number; top: number } | null>(null)
const panelDragging = ref(false)
const measuring = ref(false)
const panelStyle = computed(() =>
  fullscreen.value || !panelPos.value
    ? {}
    : { left: `${panelPos.value.left}px`, top: `${panelPos.value.top}px` },
)

let panelDrag: {
  pointerId: number
  startX: number
  startY: number
  originLeft: number
  originTop: number
} | null = null

/** 计算面板应出现的位置：贴近小安所在处，优先在图标上方弹出，空间不够则放到下方，并保证不出屏。 */
function computeAnchoredPos(
  anchor: { left: number; top: number; width: number; height: number },
  pw: number,
  ph: number,
) {
  const pad = 10
  const gap = 10
  const vw = window.innerWidth
  const vh = window.innerHeight
  const centerX = anchor.left + anchor.width / 2
  let left = centerX > vw / 2 ? anchor.left + anchor.width - pw : anchor.left
  const spaceAbove = anchor.top - pad - gap
  const spaceBelow = vh - (anchor.top + anchor.height) - pad - gap
  let top = spaceAbove >= ph || spaceAbove >= spaceBelow ? anchor.top - gap - ph : anchor.top + anchor.height + gap
  left = Math.min(Math.max(pad, left), Math.max(pad, vw - pw - pad))
  top = Math.min(Math.max(pad, top), Math.max(pad, vh - ph - pad))
  return { left, top }
}

function onPanelDragStart(e: PointerEvent) {
  if (e.button !== 0 || fullscreen.value) return
  const target = e.target as HTMLElement | null
  // 顶栏按钮/输入框不触发面板拖动
  if (target?.closest('button, input, textarea, select, a, label')) return
  const panel = panelEl.value
  if (!panel) return
  const rect = panel.getBoundingClientRect()
  panelPos.value = { left: rect.left, top: rect.top }
  panelDrag = {
    pointerId: e.pointerId,
    startX: e.clientX,
    startY: e.clientY,
    originLeft: rect.left,
    originTop: rect.top,
  }
  panelDragging.value = true
  e.preventDefault()
  try {
    ;(e.currentTarget as HTMLElement).setPointerCapture(e.pointerId)
  } catch {
    // ignore
  }
}

function onPanelDragMove(e: PointerEvent) {
  if (!panelDrag || e.pointerId !== panelDrag.pointerId) return
  const panel = panelEl.value
  if (!panel) return
  const pad = 6
  const dx = e.clientX - panelDrag.startX
  const dy = e.clientY - panelDrag.startY
  const maxLeft = Math.max(pad, window.innerWidth - panel.offsetWidth - pad)
  const maxTop = Math.max(pad, window.innerHeight - panel.offsetHeight - pad)
  panelPos.value = {
    left: Math.min(Math.max(pad, panelDrag.originLeft + dx), maxLeft),
    top: Math.min(Math.max(pad, panelDrag.originTop + dy), maxTop),
  }
}

function onPanelDragEnd(e: PointerEvent) {
  if (!panelDrag || e.pointerId !== panelDrag.pointerId) return
  panelDrag = null
  panelDragging.value = false
  try {
    ;(e.currentTarget as HTMLElement).releasePointerCapture(e.pointerId)
  } catch {
    // ignore
  }
}

function onGlobalKey(event: KeyboardEvent) {
  if (event.key !== 'Escape') return
  if (open.value && fullscreen.value) {
    event.preventDefault()
    fullscreen.value = false
    return
  }
  if (open.value) {
    event.preventDefault()
    void closePanel()
  }
}

async function openPanel() {
  // 先记录小安当前所在位置，再打开面板并把面板摆到它旁边
  const rect = launcherEl.value?.getBoundingClientRect()
  const anchor = rect
    ? { left: rect.left, top: rect.top, width: rect.width, height: rect.height }
    : { left: window.innerWidth - 90, top: window.innerHeight - 90, width: 66, height: 66 }
  measuring.value = true
  panelPos.value = null
  fullscreen.value = false
  open.value = true
  localStorage.removeItem('ansu_assistant_closed')
  await nextTick()
  const panel = panelEl.value
  if (panel) {
    panelPos.value = computeAnchoredPos(anchor, panel.offsetWidth, panel.offsetHeight)
  }
  measuring.value = false
  await nextTick()
  inputEl.value?.focus()
}

async function closePanel() {
  open.value = false
  fullscreen.value = false
  panelPos.value = null
  localStorage.setItem('ansu_assistant_closed', '1')
  await nextTick()
  launcherEl.value?.focus()
}

async function reset() {
  activeStream?.abort()
  activeTyper?.cancel()
  activeTyper = null
  loading.value = false
  messages.value = []
  draft.value = ''
  await nextTick()
  autoGrow()
  inputEl.value?.focus()
}

function autoGrow() {
  const el = inputEl.value
  if (!el) return
  el.style.height = 'auto'
  el.style.height = `${Math.min(el.scrollHeight, 84)}px`
}

/** Enter 发送、Shift+Enter 换行；输入法组合期（拼音选词）按 Enter 不发送。 */
function onKeydown(event: KeyboardEvent) {
  if (event.key !== 'Enter' || event.shiftKey) return
  if (composing.value || event.isComposing || event.keyCode === 229) return
  event.preventDefault()
  void ask()
}

function stop() {
  if (!loading.value) return
  activeStream?.abort()
  activeTyper?.cancel()
}

function toggleCiteCard(index: number, citeIndex: number) {
  const msg = messages.value[index]
  if (!msg) return
  msg.activeCite = msg.activeCite === citeIndex ? null : citeIndex
}

function openCitation(index: number, citeIndex: number) {
  const msg = messages.value[index]
  if (!msg) return
  msg.openCites = true
  msg.activeCite = citeIndex
  void nextTick(() => {
    const el = threadEl.value?.querySelector(`[data-cite="${index}-${citeIndex}"]`)
    el?.scrollIntoView({ block: 'nearest', behavior: 'smooth' })
  })
}

function toggleCites(index: number) {
  const msg = messages.value[index]
  if (!msg) return
  msg.openCites = !msg.openCites
  if (!msg.openCites) msg.activeCite = null
}

async function ask(preset?: string) {
  const text = (preset ?? draft.value).trim()
  if (!text || loading.value) return
  const history: ChatTurn[] = messages.value
    .filter((m) => m.text && !m.loading)
    .slice(-6)
    .map((m) => ({ role: m.role, content: m.text }))

  draft.value = ''
  await nextTick()
  autoGrow()

  messages.value.push({ role: 'user', text })
  const answerIndex = messages.value.length
  messages.value.push({
    role: 'assistant',
    text: '',
    loading: true,
    citations: [],
    links: [],
    stages: [],
    startedAt: Date.now(),
    totalMs: null,
    openCites: false,
    activeCite: null,
  })
  loading.value = true
  await scrollToBottom()

  const stream = useQaStream()
  activeStream = stream
  let chunks = 0
  try {
    const outcome = await stream.start(text, history, {
      onStatus: (status) => {
        const msg = messages.value[answerIndex]
        if (!msg) return
        msg.stages = [...(msg.stages || []), status]
        void scrollToBottom()
      },
      onMeta: (meta: QaMeta) => {
        const msg = messages.value[answerIndex]
        if (!msg) return
        msg.source = meta.hit_source
        msg.intent = meta.intent
        msg.citations = meta.citations || []
        msg.links = meta.links || []
        msg.latency = meta.latency_ms
        msg.requestId = meta.request_id
        msg.trace = meta.trace
      },
      onDelta: (chunk) => {
        const msg = messages.value[answerIndex]
        if (!msg) return
        msg.text += chunk
        chunks += 1
        if (chunks % 6 === 0) void scrollToBottom()
      },
      onDone: (done) => {
        const msg = messages.value[answerIndex]
        if (!msg) return
        msg.totalMs = done.elapsed_ms ?? Date.now() - (msg.startedAt || Date.now())
        if (done.request_id) msg.requestId = done.request_id
      },
    })
    if (outcome === 'aborted') {
      const msg = messages.value[answerIndex]
      if (msg) msg.stopped = true
    } else if (!messages.value[answerIndex].text) {
      throw new Error('empty stream')
    }
  } catch {
    const msg = messages.value[answerIndex]
    if (!msg?.stopped) {
      await fallbackAnswer(text, history, answerIndex)
    }
  } finally {
    const msg = messages.value[answerIndex]
    if (msg) {
      msg.loading = false
      if (!msg.totalMs) msg.totalMs = Date.now() - (msg.startedAt || Date.now())
    }
    loading.value = false
    activeStream = null
    activeTyper = null
    await scrollToBottom()
  }
}

async function fallbackAnswer(question: string, history: ChatTurn[], index: number) {
  const msg = messages.value[index]
  if (!msg) return
  try {
    const res: any = await http.post('/qa', { question, history })
    const data = res.data ?? res
    msg.source = data.hit_source
    msg.intent = data.intent
    msg.citations = data.citations || []
    msg.links = data.links || []
    msg.latency = data.latency_ms
    msg.requestId = data.request_id
    msg.trace = data.trace
    msg.totalMs = data.elapsed_ms ?? data.latency_ms
    const full = String(data.answer || '没有找到可用的回答。')
    // 普通接口兜底也走前端打字机，保持与流式回答一致的节奏
    const typer = createTyper((shown) => {
      const target = messages.value[index]
      if (!target) return
      target.text = shown
      void scrollToBottom()
    })
    activeTyper = typer
    await typer.playFull(full)
    msg.text = full
  } catch (err: any) {
    msg.text = err?.response?.data?.message || '问答服务暂时不可用，请稍后再试。'
    msg.source = 'rule'
    msg.citations = []
    msg.links = []
  } finally {
    activeTyper = null
  }
}

async function scrollToBottom() {
  await nextTick()
  if (threadEl.value) threadEl.value.scrollTop = threadEl.value.scrollHeight
}
</script>

<style scoped>
.aw-root {
  position: fixed;
  right: 24px;
  bottom: 24px;
  z-index: 50;
  width: 360px;
  pointer-events: none;
}
.aw-panel,
.aw-launcher {
  pointer-events: auto;
}
.aw-panel {
  position: relative;
  border-radius: 16px;
  padding: 10px 10px 8px;
  background: rgba(248, 252, 255, 0.94);
  border: 1px solid var(--line-strong);
  box-shadow: 0 24px 60px rgba(3, 12, 24, 0.38);
  backdrop-filter: blur(16px);
  -webkit-backdrop-filter: blur(16px);
  color: var(--ink);
  font-family: var(--font-sans);
}
.aw-head {
  position: relative;
  height: 160px;
  cursor: grab;
  user-select: none;
  -webkit-user-select: none;
  touch-action: none;
}
.aw-root.dragging .aw-head {
  cursor: grabbing;
}
.aw-root.fullscreen .aw-head {
  cursor: default;
  touch-action: auto;
}
.aw-head button {
  cursor: pointer;
}
/* 悬浮面板：自由定位 + 拖动，尺寸跟随视口 */
.aw-panel.floating {
  position: fixed;
  right: auto;
  bottom: auto;
  width: min(360px, calc(100vw - 24px));
  max-height: calc(100vh - 24px);
  overflow-y: auto;
  overscroll-behavior: contain;
}
.aw-panel.is-measuring {
  opacity: 0;
  pointer-events: none;
}
.aw-topbar {
  position: relative;
  z-index: 3;
  height: 30px;
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 0 2px;
}
.aw-id {
  display: flex;
  align-items: center;
  gap: 5px;
  min-width: 0;
}
.aw-id b {
  font-size: 13px;
  letter-spacing: 0.3px;
  color: var(--ink);
}
.aw-ai {
  height: 15px;
  padding: 0 4px;
  border-radius: 3px;
  background: var(--accent);
  color: var(--surface);
  font-size: 7.5px;
  font-weight: 700;
  letter-spacing: 0.6px;
  display: inline-flex;
  align-items: center;
}
.aw-status {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  font-size: 8.5px;
  color: var(--muted);
}
.aw-status i {
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: var(--success);
}
.aw-actions {
  margin-left: auto;
  display: flex;
  align-items: center;
  gap: 5px;
}
.aw-textbtn,
.aw-iconbtn {
  height: 24px;
  border: 1px solid rgba(29, 78, 216, 0.14);
  border-radius: 6px;
  background: rgba(255, 255, 255, 0.55);
  color: var(--muted);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 3px;
  cursor: pointer;
}
.aw-textbtn {
  padding: 0 6px;
  font-size: 9px;
}
.aw-iconbtn {
  width: 24px;
  padding: 0;
}
.aw-textbtn:hover,
.aw-iconbtn:hover {
  color: var(--accent);
  border-color: var(--accent);
}
.aw-actions svg {
  width: 12px;
  height: 12px;
}
.aw-avatar {
  position: absolute;
  right: 0;
  top: 24px;
  width: 104px;
  height: 130px;
  z-index: 1;
  filter: drop-shadow(0 0 1px rgba(124, 201, 242, 0.55)) drop-shadow(0 10px 16px rgba(11, 37, 69, 0.18));
}
.aw-thread {
  max-height: 326px;
  overflow-y: auto;
  padding: 4px 2px 0;
  display: flex;
  flex-direction: column;
  gap: 7px;
  scrollbar-width: thin;
}
.aw-welcome {
  padding: 2px 4px 0;
}
.aw-lead {
  margin: 0;
  font-size: 12px;
  line-height: 1.6;
  color: var(--muted);
}
.aw-caps {
  display: flex;
  gap: 5px;
  flex-wrap: wrap;
  margin-top: 9px;
}
.aw-caps span {
  padding: 3px 7px;
  border-radius: 5px;
  background: rgba(29, 78, 216, 0.06);
  color: var(--accent);
  font-size: 9px;
}
.aw-starters {
  display: flex;
  flex-direction: column;
  gap: 5px;
  margin-top: 10px;
}
.aw-starters button {
  width: 100%;
  min-height: 34px;
  padding: 5px 7px;
  display: flex;
  align-items: center;
  gap: 6px;
  border: 1px solid rgba(29, 78, 216, 0.12);
  border-radius: 8px;
  background: rgba(255, 255, 255, 0.55);
  color: var(--ink);
  text-align: left;
  cursor: pointer;
}
.aw-starters button:hover {
  border-color: var(--accent);
  background: rgba(255, 255, 255, 0.85);
}
.aw-starter-title {
  flex: none;
  font-size: 9px;
  font-weight: 600;
  color: var(--accent);
}
.aw-starter-q {
  flex: 1;
  font-size: 10px;
  color: var(--muted);
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}
.aw-starters svg {
  width: 11px;
  height: 11px;
  flex: none;
  color: var(--muted);
}
.aw-msg {
  max-width: 92%;
  border-radius: 11px;
  padding: 8px 10px;
  font-size: 12.5px;
  line-height: 1.55;
}
.aw-msg.user {
  align-self: flex-end;
  background: rgba(29, 78, 216, 0.12);
  border: 1px solid rgba(29, 78, 216, 0.18);
  border-bottom-right-radius: 4px;
  color: var(--ink);
}
.aw-msg.bot {
  align-self: flex-start;
  background: rgba(255, 255, 255, 0.9);
  border: 1px solid rgba(29, 78, 216, 0.12);
  border-bottom-left-radius: 4px;
  color: var(--ink);
}
.aw-source {
  display: inline-block;
  margin-bottom: 4px;
  font-size: 8px;
  color: var(--accent);
  letter-spacing: 0.3px;
}
.aw-source.warn {
  color: var(--warning);
}
.aw-source.info {
  color: var(--info);
}
.aw-text {
  margin: 0;
  white-space: pre-wrap;
}
.aw-links {
  display: flex;
  flex-wrap: wrap;
  gap: 5px;
  margin-top: 7px;
}
.aw-link {
  height: 26px;
  padding: 0 9px;
  border: 1px solid rgba(29, 78, 216, 0.2);
  border-radius: 7px;
  background: rgba(29, 78, 216, 0.06);
  color: var(--accent);
  font-size: 10px;
  cursor: pointer;
}
.aw-link:hover {
  border-color: var(--accent);
}
.aw-cite {
  margin-top: 6px;
  padding: 4px 6px;
  width: 100%;
  display: flex;
  align-items: center;
  gap: 4px;
  border: 0;
  border-left: 2px solid var(--accent);
  border-radius: 0 6px 6px 0;
  background: rgba(29, 78, 216, 0.06);
  color: var(--muted);
  font-size: 8.5px;
  text-align: left;
  cursor: pointer;
}
.aw-cite svg {
  width: 10px;
  height: 10px;
  flex: none;
}
.aw-cite .aw-chev {
  margin-left: auto;
  transition: transform 0.15s ease;
}
.aw-cite .aw-chev.up {
  transform: rotate(90deg);
}
.aw-cite-list {
  margin-top: 5px;
  display: flex;
  flex-direction: column;
  gap: 5px;
}
.aw-cite-card {
  padding: 6px 7px;
  border-radius: 6px;
  border-left: 2px solid rgba(29, 78, 216, 0.35);
  background: rgba(29, 78, 216, 0.05);
  font-size: 9.5px;
  line-height: 1.5;
  color: var(--muted);
}
.aw-cite-card.on {
  border-left-color: var(--accent);
  background: rgba(29, 78, 216, 0.1);
}
.aw-cite-card.expired {
  border-left-color: var(--warning);
}
.aw-cite-top {
  display: flex;
  align-items: baseline;
  gap: 5px;
  flex-wrap: wrap;
}
.aw-cite-top b {
  color: var(--ink);
  font-size: 10px;
}
.aw-cite-doc {
  color: var(--muted);
}
.aw-cite-meta {
  margin: 2px 0 0;
  font-size: 9px;
  opacity: 0.85;
}
.aw-cite-meta em {
  font-style: normal;
  color: var(--warning);
}
.aw-cite-text {
  margin: 3px 0 0;
}
.aw-cite-full {
  margin: 5px 0 0;
  max-height: 160px;
  overflow-y: auto;
  font-size: 10px;
  line-height: 1.65;
  white-space: pre-wrap;
  word-break: break-word;
  color: var(--ink);
}
.aw-cite-toggle {
  display: inline-block;
  margin-top: 4px;
  padding: 0;
  border: 0;
  background: none;
  font: inherit;
  font-size: 9px;
  color: var(--accent);
  cursor: pointer;
}
.aw-cite-toggle:hover { text-decoration: underline; }
.aw-cite-body {
  margin-top: 5px;
  padding: 6px 7px;
  border-radius: 6px;
  background: rgba(29, 78, 216, 0.05);
  font-size: 9.5px;
  line-height: 1.5;
  color: var(--muted);
}
.aw-cite-body b { display: block; margin-bottom: 2px; color: var(--ink); }
.aw-cite-body p { margin: 0; }
.aw-quick {
  display: flex;
  align-items: center;
  gap: 5px;
  flex-wrap: wrap;
  margin-top: 7px;
}
.aw-quick-label {
  font-size: 8.5px;
  color: var(--muted);
  margin-right: 1px;
}
.aw-quick button {
  height: 26px;
  padding: 0 8px;
  border: 1px solid rgba(29, 78, 216, 0.16);
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.55);
  color: var(--muted);
  font-size: 9px;
  cursor: pointer;
}
.aw-quick button:hover {
  border-color: var(--accent);
  color: var(--accent);
}
.aw-form {
  display: flex;
  align-items: flex-end;
  gap: 6px;
  min-height: 40px;
  margin-top: 8px;
  padding: 5px 5px 5px 10px;
  border-radius: 11px;
  background: rgba(255, 255, 255, 0.82);
  border: 1px solid rgba(29, 78, 216, 0.18);
}
.aw-form.focused {
  border-color: var(--accent);
  box-shadow: 0 0 0 2px rgba(29, 78, 216, 0.14);
}
.aw-form textarea {
  flex: 1;
  min-width: 0;
  max-height: 84px;
  padding: 7px 0;
  border: 0;
  outline: 0;
  background: transparent;
  resize: none;
  font: inherit;
  font-size: 11px;
  line-height: 1.5;
  color: var(--ink);
}
.aw-form textarea::placeholder { color: var(--muted); }
.aw-send {
  flex: none;
  width: 30px;
  height: 30px;
  border: 0;
  border-radius: 8px;
  background: var(--accent);
  color: var(--surface);
  display: grid;
  place-items: center;
  cursor: pointer;
}
.aw-send:disabled { opacity: 0.35; cursor: not-allowed; }
.aw-send svg { width: 14px; height: 14px; }
.aw-send.stop {
  border-radius: 8px;
}
.aw-note {
  margin: 5px 0 0;
  text-align: center;
  font-size: 8px;
  color: var(--muted);
  opacity: 0.85;
}
.aw-launcher {
  position: absolute;
  right: 0;
  bottom: 0;
  width: 66px;
  height: 66px;
  border-radius: 50%;
  border: 0;
  background: transparent;
  box-shadow: none;
  cursor: grab;
  touch-action: none;
  user-select: none;
  -webkit-user-select: none;
  display: grid;
  place-items: center;
  padding: 0;
  transition: transform 0.18s ease;
}
.aw-launcher:hover { transform: translateY(-1px) scale(1.04); }
.aw-launcher:active { cursor: grabbing; }
.aw-launcher:focus-visible { outline: 2px solid var(--accent); outline-offset: 2px; }
.aw-launcher-avatar {
  width: 62px;
  height: 62px;
  display: block;
  filter: drop-shadow(0 8px 14px rgba(6, 24, 43, 0.28));
  position: relative;
  z-index: 1;
  pointer-events: none;
}
.aw-tip {
  position: absolute;
  right: 78px;
  bottom: 20px;
  white-space: nowrap;
  padding: 6px 9px;
  border-radius: 7px;
  background: var(--surface);
  border: 1px solid rgba(29, 78, 216, 0.14);
  color: var(--ink);
  font-size: 10px;
  box-shadow: 0 10px 24px rgba(11, 37, 69, 0.12);
  opacity: 0;
  pointer-events: none;
  transform: translateX(4px);
  transition: opacity 0.15s ease, transform 0.15s ease;
}
.aw-launcher:hover .aw-tip,
.aw-launcher:focus-visible .aw-tip {
  opacity: 1;
  transform: translateX(0);
}
/* 悬浮球被拖到屏幕左侧时，提示气泡改到右侧，避免超出可视区域 */
.aw-launcher.tip-right .aw-tip {
  right: auto;
  left: 78px;
  transform: translateX(-4px);
}
.aw-launcher.tip-right:hover .aw-tip,
.aw-launcher.tip-right:focus-visible .aw-tip {
  transform: translateX(0);
}
.aw-panel-enter-active,
.aw-panel-leave-active {
  transition: opacity 0.18s ease, transform 0.18s cubic-bezier(0.2, 0.8, 0.2, 1);
  transform-origin: right bottom;
}
.aw-panel-enter-from,
.aw-panel-leave-to {
  opacity: 0;
  transform: translateY(8px) scale(0.98);
}
.aw-feature-list {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 6px;
  margin-top: 12px;
}
.aw-feature-list div {
  padding: 8px 9px;
  border-radius: 9px;
  background: rgba(29, 78, 216, 0.05);
  border: 1px solid rgba(29, 78, 216, 0.1);
}
.aw-feature-list b {
  display: block;
  margin-bottom: 3px;
  font-size: 10.5px;
  color: var(--accent);
}
.aw-feature-list span {
  display: block;
  font-size: 9.5px;
  line-height: 1.5;
  color: var(--muted);
}
.aw-tipbox {
  margin: 12px 0 0;
  padding: 8px 10px;
  border-left: 2px solid rgba(29, 78, 216, 0.4);
  background: rgba(29, 78, 216, 0.04);
  border-radius: 0 7px 7px 0;
  font-size: 9.5px;
  line-height: 1.55;
  color: var(--muted);
}
.aw-panel :deep(button:focus-visible),
.aw-panel :deep(textarea:focus-visible) {
  outline: 2px solid var(--accent);
  outline-offset: 2px;
}
@media (max-width: 720px) {
  .aw-root {
    right: 14px;
    bottom: 80px;
    width: min(360px, calc(100vw - 24px));
  }
  .aw-thread { max-height: 300px; }
}
@media (max-width: 380px) {
  .aw-avatar {
    width: 88px;
    height: 110px;
  }
  .aw-head { height: 140px; }
  .aw-thread { max-height: 270px; }
}
@media (prefers-reduced-motion: reduce) {
  .aw-panel-enter-active,
  .aw-panel-leave-active { transition: none; }
}
/* ---- 深色玻璃主题（与安宿深蓝界面统一） ---- */
.aw-panel {
  background:
    radial-gradient(520px 260px at 88% -10%, rgba(77, 157, 255, .18), transparent 66%),
    linear-gradient(160deg, rgba(16, 42, 71, .96), rgba(8, 24, 42, .97));
  border-color: rgba(126, 190, 240, .24);
  color: var(--on-dark);
  box-shadow: 0 28px 70px -22px rgba(0, 0, 0, .78), inset 0 1px 0 rgba(255, 255, 255, .08);
}
.aw-id b { color: var(--on-dark); }
.aw-status { color: var(--on-dark-muted); }
.aw-textbtn {
  background: rgba(255, 255, 255, .06);
  border-color: rgba(126, 190, 240, .20);
  color: var(--on-dark-muted);
}
.aw-textbtn:hover { color: var(--accent-on-dark); border-color: rgba(140, 200, 255, .45); }
.aw-lead,
.aw-note,
.aw-quick-label,
.aw-tipbox,
.aw-cite,
.aw-cite-preview,
.aw-cite-body,
.aw-feature-list span,
.aw-starter-q { color: var(--on-dark-muted); }
.aw-caps span { background: rgba(77, 157, 255, .14); color: var(--accent-on-dark); }
.aw-feature-list div { background: rgba(77, 157, 255, .08); border-color: rgba(126, 190, 240, .16); }
.aw-feature-list b { color: var(--accent-on-dark); }
.aw-starters button {
  background: rgba(255, 255, 255, .05);
  border-color: rgba(126, 190, 240, .16);
  color: var(--on-dark);
}
.aw-starters button:hover { background: rgba(255, 255, 255, .10); border-color: rgba(140, 200, 255, .45); }
.aw-msg.user {
  background: rgba(77, 157, 255, .20);
  border-color: rgba(111, 180, 255, .32);
  color: var(--on-dark);
}
.aw-msg.bot {
  background: rgba(255, 255, 255, .06);
  border-color: rgba(126, 190, 240, .16);
  color: var(--on-dark);
}
.aw-cite { background: rgba(77, 157, 255, .10); }
.aw-cite-card { background: rgba(255, 255, 255, .05); color: var(--on-dark-muted); }
.aw-cite-full { color: var(--on-dark); }
.aw-cite-toggle { color: var(--accent-on-dark); }
.aw-cite-card.on { background: rgba(77, 157, 255, .16); }
.aw-cite-top b { color: var(--on-dark); }
.aw-cite-doc { color: var(--on-dark-muted); }
.aw-link {
  background: rgba(77, 157, 255, .14);
  border-color: rgba(126, 190, 240, .3);
  color: var(--accent-on-dark);
}
.aw-quick button {
  background: rgba(255, 255, 255, .05);
  border-color: rgba(126, 190, 240, .18);
  color: var(--on-dark-muted);
}
.aw-form { background: rgba(255, 255, 255, .06); border-color: rgba(126, 190, 240, .20); }
.aw-form.focused { border-color: rgba(140, 200, 255, .55); box-shadow: 0 0 0 2px rgba(77, 157, 255, .18); }
.aw-form textarea { color: var(--on-dark); }
.aw-form textarea::placeholder { color: var(--on-dark-muted); }
.aw-tip { background: var(--navy); border-color: rgba(126, 190, 240, .24); color: var(--on-dark); box-shadow: 0 14px 30px -12px rgba(0, 0, 0, .7); }

/* 小助手全屏：铺满预览/浏览器可视区域，内部滚动，不依赖 Fullscreen API */
.aw-root.fullscreen {
  left: 0;
  top: 0;
  right: 0;
  bottom: 0;
  width: 100vw;
  height: 100vh;
  z-index: 1000;
  pointer-events: auto;
}
.aw-root.fullscreen .aw-panel {
  width: 100%;
  height: 100%;
  max-width: none;
  max-height: none;
  border-radius: 0;
  padding: 16px clamp(14px, 4vw, 40px) 12px;
  box-sizing: border-box;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}
.aw-root.fullscreen .aw-panel > * {
  flex: none;
}
.aw-root.fullscreen .aw-head {
  height: 150px;
}
.aw-root.fullscreen .aw-avatar {
  width: 116px;
  height: 144px;
  right: clamp(8px, 4vw, 48px);
  top: 18px;
}
.aw-root.fullscreen .aw-thread {
  flex: 1 1 auto;
  max-height: none;
  min-height: 0;
  width: 100%;
  max-width: 920px;
  margin: 0 auto;
}
.aw-root.fullscreen .aw-welcome,
.aw-root.fullscreen .aw-quick,
.aw-root.fullscreen .aw-form,
.aw-root.fullscreen .aw-note {
  width: 100%;
  max-width: 920px;
  margin-left: auto;
  margin-right: auto;
}
.aw-root.fullscreen .aw-quick {
  margin-top: 10px;
}
.aw-root.fullscreen .aw-feature-list {
  max-width: 720px;
}
@media (max-width: 720px) {
  .aw-root.fullscreen .aw-panel { padding: 12px 12px 10px; }
  .aw-root.fullscreen .aw-head { height: 132px; }
  .aw-root.fullscreen .aw-avatar { width: 92px; height: 118px; }
}
</style>