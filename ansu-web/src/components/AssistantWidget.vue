<template>
  <div class="aw-root" :class="{ fullscreen }">
    <Transition name="aw-panel">
      <section
        v-if="open"
        id="ansu-assistant-panel"
        ref="panelEl"
        class="aw-panel"
        role="complementary"
        aria-label="安宿智能助手"
      >
        <header class="aw-head">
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
            <p class="aw-lead">{{ greeting }}</p>
            <div class="aw-caps">
              <span>违规判定</span>
              <span>功率限额</span>
              <span>断电恢复</span>
              <span>报修 / 申诉</span>
            </div>
            <div class="aw-feature-list">
              <div><b>查规定</b><span>违规电器、功率限额、多校参考</span></div>
              <div><b>看处置</b><span>为什么跳闸、多久恢复、怎么申诉</span></div>
              <div><b>去报修</b><span>插座、线路故障与工单进度</span></div>
            </div>
            <div class="aw-starters">
              <button v-for="s in starters" :key="s.title" @click="ask(s.q)">
                <span class="aw-starter-title">{{ s.title }}</span>
                <span class="aw-starter-q">{{ s.q }}</span>
                <svg viewBox="0 0 24 24" fill="none"><path d="m9 6 6 6-6 6" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" /></svg>
              </button>
            </div>
            <p class="aw-tipbox">怎么问更准：带上设备名或数字，例如“热得快算违规吗”“宿舍多少瓦会跳闸”；命中多条时只引用最相关的一份规定。</p>
          </div>

          <template v-for="(msg, idx) in messages" :key="idx">
            <div v-if="msg.role === 'user'" class="aw-msg user">{{ msg.text }}</div>
            <div v-else class="aw-msg bot">
              <div v-if="msg.loading && !msg.text" class="aw-typing" aria-label="正在查规定">
                <i /><i /><i />
              </div>
              <template v-else>
                <span v-if="msg.source" class="aw-source" :class="qaSourceClass(msg.source)">{{ sourceText(msg.source) }}</span>
                <p class="aw-text">{{ msg.text }}<span v-if="msg.loading" class="aw-cursor" aria-hidden="true" /></p>
                <button
                  v-if="msg.citations && msg.citations.length"
                  class="aw-cite"
                  :aria-expanded="openCite === idx"
                  @click="openCite = openCite === idx ? null : idx"
                >
                  <svg viewBox="0 0 24 24" fill="none"><path d="M5 4h10l4 4v12H5V4Z" stroke="currentColor" stroke-width="1.6" stroke-linejoin="round" /><path d="M15 4v4h4" stroke="currentColor" stroke-width="1.6" /></svg>
                  <span>{{ msg.citations[0].article_no || '查看依据' }}</span>
                  <svg class="aw-chev" :class="{ up: openCite === idx }" viewBox="0 0 24 24" fill="none"><path d="m9 6 6 6-6 6" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" /></svg>
                </button>
                <p v-if="msg.citations?.length && openCite !== idx" class="aw-cite-preview">{{ truncate(msg.citations[0].snippet) }}</p>
                <div v-if="openCite === idx" class="aw-cite-body">
                  <b>{{ msg.citations?.[0]?.document_title }}</b>
                  <p>{{ msg.citations?.[0]?.snippet }}</p>
                </div>
              </template>
            </div>
          </template>
        </div>

        <div v-if="messages.length" class="aw-quick">
          <span class="aw-quick-label">继续问</span>
          <button v-for="q in props.suggestions" :key="q" @click="ask(q)">{{ q }}</button>
        </div>

        <form class="aw-form" @submit.prevent="ask()">
          <input
            ref="inputEl"
            v-model="draft"
            aria-label="输入问题"
            placeholder="问问违规电器、功率限额、常识或报修…"
            maxlength="200"
            :disabled="loading"
            @keydown.enter.exact.prevent="ask()"
          />
          <button class="aw-send" type="submit" :disabled="loading || !draft.trim()" aria-label="发送">
            <span v-if="loading" class="aw-spin" />
            <svg v-else viewBox="0 0 24 24" fill="none"><path d="M5 12h13M13 6.5 18.5 12 13 17.5" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" /></svg>
          </button>
        </form>
        <p class="aw-note">内容由 AI 生成，请以规定原文为准</p>
      </section>
    </Transition>

    <button
      v-if="!open"
      ref="launcherEl"
      class="aw-launcher"
      aria-label="打开安宿助手"
      aria-controls="ansu-assistant-panel"
      aria-expanded="false"
      @click="openPanel"
    >
      <span class="aw-launcher-avatar"><Mascot /></span>
      <span class="aw-tip">有问题？问小安</span>
    </button>
  </div>
</template>

<script setup lang="ts">
import { nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import http from '../api/http'
import { qaSourceClass, qaSourceText } from '../utils/labels'
import Mascot from './Mascot.vue'

type Citation = { article_no?: string; document_title?: string; snippet?: string; chunk_id?: string }
type Message = {
  role: 'user' | 'assistant'
  text: string
  loading?: boolean
  source?: string
  citations?: Citation[]
  latency?: number
}

const props = withDefaults(
  defineProps<{
    greeting?: string
    suggestions?: string[]
  }>(),
  {
    greeting: '我是小安。已收录本校规定和多所高校用电管理参考，违规电器、功率限额、断电恢复、学习与报修都可以问我，回答会附条款依据或常识说明。',
    suggestions: () => ['热得快算违规吗？', '跳闸了怎么办？', '安全学习几分通过？'],
  },
)

const open = ref(false)
const fullscreen = ref(false)
const starters = [
  { title: '违规判定', q: '热得快算违规吗？' },
  { title: '跳闸恢复', q: '跳闸了怎么办？' },
  { title: '报修申诉', q: '插座坏了怎么报修？' },
]
const draft = ref('')
const loading = ref(false)
const messages = ref<Message[]>([])
const openCite = ref<number | null>(null)
const threadEl = ref<HTMLElement | null>(null)
const inputEl = ref<HTMLInputElement | null>(null)
const launcherEl = ref<HTMLButtonElement | null>(null)
const panelEl = ref<HTMLElement | null>(null)


function sourceText(source?: string) {
  return qaSourceText(source)
}

function truncate(value?: string) {
  if (!value) return ''
  return value.length > 72 ? `${value.slice(0, 72)}…` : value
}

onMounted(() => {
  // 默认收起，避免面板遮挡页面右侧的告警/详情入口；点击悬浮球再展开。
  // 全屏为面板自身的铺满模式（在预览 iframe 内也能生效），不依赖浏览器 Fullscreen API。
  window.addEventListener('keydown', onGlobalKey)
})

onBeforeUnmount(() => {
  window.removeEventListener('keydown', onGlobalKey)
})

/** 面板全屏：铺满当前可视区域；Esc 或再次点击“退出”还原。 */
function toggleFullscreen() {
  fullscreen.value = !fullscreen.value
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
  open.value = true
  fullscreen.value = false
  localStorage.removeItem('ansu_assistant_closed')
  await nextTick()
  inputEl.value?.focus()
}

async function closePanel() {
  open.value = false
  fullscreen.value = false
  localStorage.setItem('ansu_assistant_closed', '1')
  await nextTick()
  launcherEl.value?.focus()
}

async function reset() {
  messages.value = []
  openCite.value = null
  draft.value = ''
  await nextTick()
  inputEl.value?.focus()
}

async function ask(preset?: string) {
  const text = (preset ?? draft.value).trim()
  if (!text || loading.value) return
  draft.value = ''
  messages.value.push({ role: 'user', text })
  const answerIndex = messages.value.length
  messages.value.push({ role: 'assistant', text: '', loading: true })
  loading.value = true
  openCite.value = null
  await scrollToBottom()

  try {
    await streamAnswer(text, answerIndex)
  } catch {
    await fallbackAnswer(text, answerIndex)
  } finally {
    messages.value[answerIndex].loading = false
    loading.value = false
    await scrollToBottom()
  }
}

async function streamAnswer(question: string, index: number) {
  const token = localStorage.getItem('ansu_token')
  const response = await fetch('/api/qa/stream', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
    },
    body: JSON.stringify({ question }),
  })
  if (!response.ok || !response.body) {
    throw new Error('stream unavailable')
  }

  const reader = response.body.getReader()
  const decoder = new TextDecoder()
  let buffer = ''
  let chunks = 0
  let finished = false

  while (!finished) {
    const { value, done } = await reader.read()
    if (done) break
    buffer += decoder.decode(value, { stream: true })
    const blocks = buffer.split(/\r?\n\r?\n/)
    buffer = blocks.pop() || ''

    for (const block of blocks) {
      const event = parseSse(block)
      if (!event) continue
      if (event.name === 'meta') {
        const meta = JSON.parse(event.data)
        const message = messages.value[index]
        message.source = meta.hit_source
        message.citations = meta.citations || []
        message.latency = meta.latency_ms
      } else if (event.name === 'delta') {
        messages.value[index].text += event.data
        chunks += 1
        if (chunks % 6 === 0) {
          await nextTick()
          await scrollToBottom()
        }
      } else if (event.name === 'error') {
        throw new Error(event.data)
      } else if (event.name === 'done') {
        finished = true
      }
    }
  }

  if (!messages.value[index].text) throw new Error('empty stream')
}

function parseSse(block: string) {
  let name = 'message'
  let data = ''
  for (const line of block.split(/\r?\n/)) {
    if (line.startsWith('event:')) name = line.slice(6).trim()
    else if (line.startsWith('data:')) data += (data ? '\n' : '') + line.slice(5).replace(/^ /, '')
  }
  return data ? { name, data } : null
}

async function fallbackAnswer(question: string, index: number) {
  try {
    const res: any = await http.post('/qa', { question })
    const data = res.data ?? res
    const message = messages.value[index]
    message.text = data.answer || '没有找到可用的回答。'
    message.source = data.hit_source
    message.citations = data.citations || []
    message.latency = data.latency_ms
  } catch (err: any) {
    const message = messages.value[index]
    message.text = err?.response?.data?.message || '问答服务暂时不可用，请稍后再试。'
    message.source = 'fallback'
    message.citations = []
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
.aw-typing {
  display: flex;
  gap: 3px;
  align-items: center;
  height: 16px;
}
.aw-typing i {
  width: 4px;
  height: 4px;
  border-radius: 50%;
  background: var(--accent);
  animation: aw-dot 1s infinite ease-in-out;
}
.aw-cursor {
  display: inline-block;
  width: 2px;
  height: 1em;
  margin-left: 2px;
  vertical-align: -2px;
  background: var(--accent);
  animation: aw-blink 0.9s steps(2, start) infinite;
}
@keyframes aw-blink {
  0%, 45% { opacity: 1; }
  46%, 100% { opacity: 0; }
}
.aw-typing i:nth-child(2) { animation-delay: 0.15s; }
.aw-typing i:nth-child(3) { animation-delay: 0.3s; }
@keyframes aw-dot {
  0%, 80%, 100% { opacity: 0.25; transform: translateY(0); }
  40% { opacity: 1; transform: translateY(-2px); }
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
.aw-cite-preview {
  margin: 4px 0 0;
  padding: 0 2px;
  font-size: 9.5px;
  line-height: 1.5;
  color: var(--muted);
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}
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
  align-items: center;
  gap: 6px;
  height: 40px;
  margin-top: 8px;
  padding: 0 5px 0 10px;
  border-radius: 11px;
  background: rgba(255, 255, 255, 0.82);
  border: 1px solid rgba(29, 78, 216, 0.18);
}
.aw-form input {
  flex: 1;
  min-width: 0;
  border: 0;
  outline: 0;
  background: transparent;
  font-size: 10.5px;
  color: var(--ink);
}
.aw-form input::placeholder { color: var(--muted); }
.aw-send {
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
.aw-send:disabled { opacity: 0.4; cursor: not-allowed; }
.aw-send svg { width: 13px; height: 13px; }
.aw-spin {
  width: 12px;
  height: 12px;
  border-radius: 50%;
  border: 2px solid rgba(255, 255, 255, 0.4);
  border-top-color: var(--surface);
  animation: aw-spin 0.8s linear infinite;
}
@keyframes aw-spin { to { transform: rotate(360deg); } }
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
  border: 1px solid rgba(140, 200, 255, 0.3);
  background: rgba(8, 26, 48, 0.66);
  box-shadow: 0 12px 30px -10px rgba(3, 12, 24, 0.72);
  backdrop-filter: blur(10px);
  -webkit-backdrop-filter: blur(10px);
  cursor: pointer;
  display: grid;
  place-items: center;
  padding: 0;
  transition: transform 0.18s ease;
}
.aw-launcher::before {
  content: '';
  position: absolute;
  inset: 2px;
  border-radius: 50%;
  background: radial-gradient(circle at 50% 58%, rgba(111, 208, 255, 0.34), rgba(111, 208, 255, 0) 68%);
  opacity: 0;
  transition: opacity 0.18s ease;
}
.aw-launcher:hover { transform: translateY(-1px) scale(1.02); }
.aw-launcher:hover::before,
.aw-launcher:focus-visible::before { opacity: 1; }
.aw-launcher:focus-visible { outline: 2px solid var(--accent); outline-offset: 2px; }
.aw-launcher-avatar {
  width: 58px;
  height: 58px;
  display: block;
  filter: drop-shadow(0 8px 14px rgba(6, 24, 43, 0.28));
  position: relative;
  z-index: 1;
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
  display: flex;
  gap: 10px;
  margin-top: 16px;
}
.aw-feature-list div {
  flex: 1;
  padding: 10px 11px;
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
.aw-panel :deep(input:focus-visible) {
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
  .aw-typing i, .aw-spin, .aw-cursor { animation: none; }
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
.aw-cite-body { background: rgba(255, 255, 255, .05); }
.aw-cite-body b { color: var(--on-dark); }
.aw-quick button {
  background: rgba(255, 255, 255, .05);
  border-color: rgba(126, 190, 240, .18);
  color: var(--on-dark-muted);
}
.aw-form { background: rgba(255, 255, 255, .06); border-color: rgba(126, 190, 240, .20); }
.aw-form input { color: var(--on-dark); }
.aw-form input::placeholder { color: var(--on-dark-muted); }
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
