<template>
  <div class="aw-root" :class="{ fullscreen }">
    <Transition name="aw-panel">
      <section
        v-if="open"
        id="ansu-assistant-panel"
        ref="panelEl"
        class="aw-panel"
        :class="{ fullscreen }"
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
                ref="fullscreenBtn"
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
              <span>跳闸恢复</span>
              <span>报修 / 申诉</span>
            </div>
            <div v-if="fullscreen" class="aw-feature-list">
              <div><b>查规定</b><span>违规电器、处罚依据、信用恢复</span></div>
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
            <p v-if="fullscreen" class="aw-tipbox">怎么问更准：带上设备名，或直接问“跳闸了怎么办”。回答只引用规定原文，没有依据会明确说没找到。</p>
          </div>

          <template v-for="(msg, idx) in messages" :key="idx">
            <div v-if="msg.role === 'user'" class="aw-msg user">{{ msg.text }}</div>
            <div v-else class="aw-msg bot">
              <div v-if="msg.loading && !msg.text" class="aw-typing" aria-label="正在查规定">
                <i /><i /><i />
              </div>
              <template v-else>
                <span v-if="msg.source" class="aw-source" :class="msg.source">{{ sourceText(msg.source) }}</span>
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
            placeholder="问问用电、申诉或报修…"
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
      <span class="aw-launcher-avatar"><Mascot head /></span>
      <span class="aw-dot" />
      <span class="aw-tip">有问题？问小安</span>
    </button>
  </div>
</template>

<script setup lang="ts">
import { nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import http from '../api/http'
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
    greeting: '我是小安。用电、申诉、报修都可以问我，回答会附上规定依据。',
    suggestions: () => ['热得快算违规吗？', '跳闸了怎么办？', '怎么报修？'],
  },
)

const open = ref(false)
const fullscreen = ref(false)
const starters = [
  { title: '违规判定', q: '热得快算违规吗？' },
  { title: '断电恢复', q: '跳闸了怎么办？' },
  { title: '报修流程', q: '插座坏了怎么报修？' },
]
const draft = ref('')
const loading = ref(false)
const messages = ref<Message[]>([])
const openCite = ref<number | null>(null)
const threadEl = ref<HTMLElement | null>(null)
const inputEl = ref<HTMLInputElement | null>(null)
const launcherEl = ref<HTMLButtonElement | null>(null)
const fullscreenBtn = ref<HTMLButtonElement | null>(null)
const panelEl = ref<HTMLElement | null>(null)


function sourceText(source?: string) {
  if (source === 'rag') return '依据条款'
  if (source === 'fallback') return '兜底回答'
  return '未找到依据'
}

function truncate(value?: string) {
  if (!value) return ''
  return value.length > 72 ? `${value.slice(0, 72)}…` : value
}

onMounted(() => {
  const seen = localStorage.getItem('ansu_assistant_closed') === '1'
  if (!seen && window.innerWidth >= 900) {
    open.value = true
  }
  window.addEventListener('keydown', onGlobalKey)
})

onBeforeUnmount(() => {
  window.removeEventListener('keydown', onGlobalKey)
  document.body.classList.remove('aw-lock')
})

async function enterFullscreen() {
  fullscreen.value = true
  document.body.classList.add('aw-lock')
  await nextTick()
  inputEl.value?.focus()
}

async function exitFullscreen() {
  fullscreen.value = false
  document.body.classList.remove('aw-lock')
  await nextTick()
  fullscreenBtn.value?.focus()
}

async function toggleFullscreen() {
  if (fullscreen.value) {
    await exitFullscreen()
  } else {
    await enterFullscreen()
  }
}

function onGlobalKey(event: KeyboardEvent) {
  if (event.key !== 'Escape') return
  if (fullscreen.value) {
    event.preventDefault()
    void exitFullscreen()
  } else if (open.value) {
    event.preventDefault()
    void closePanel()
  }
}

async function openPanel() {
  open.value = true
  localStorage.removeItem('ansu_assistant_closed')
  await nextTick()
  inputEl.value?.focus()
}

async function closePanel() {
  fullscreen.value = false
  document.body.classList.remove('aw-lock')
  open.value = false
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
  background: rgba(255, 255, 255, 0.58);
  border: 1px solid rgba(29, 78, 216, 0.14);
  box-shadow: 0 20px 55px rgba(11, 37, 69, 0.14);
  backdrop-filter: blur(16px);
  -webkit-backdrop-filter: blur(16px);
  color: var(--ink, #142033);
  font-family: 'PingFang SC', 'Microsoft YaHei', 'Noto Sans SC', sans-serif;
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
  color: var(--ink, #142033);
}
.aw-ai {
  height: 15px;
  padding: 0 4px;
  border-radius: 3px;
  background: var(--accent, #1d4ed8);
  color: #fff;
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
  color: var(--muted, #55657a);
}
.aw-status i {
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: #22c55e;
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
  color: var(--muted, #55657a);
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
  color: var(--accent, #1d4ed8);
  border-color: var(--accent, #1d4ed8);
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
  color: var(--muted, #55657a);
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
  color: var(--accent, #1d4ed8);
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
  color: var(--ink, #142033);
  text-align: left;
  cursor: pointer;
}
.aw-starters button:hover {
  border-color: var(--accent, #1d4ed8);
  background: rgba(255, 255, 255, 0.85);
}
.aw-starter-title {
  flex: none;
  font-size: 9px;
  font-weight: 600;
  color: var(--accent, #1d4ed8);
}
.aw-starter-q {
  flex: 1;
  font-size: 10px;
  color: var(--muted, #55657a);
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}
.aw-starters svg {
  width: 11px;
  height: 11px;
  flex: none;
  color: var(--muted, #55657a);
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
  color: var(--ink, #142033);
}
.aw-msg.bot {
  align-self: flex-start;
  background: rgba(255, 255, 255, 0.9);
  border: 1px solid rgba(29, 78, 216, 0.12);
  border-bottom-left-radius: 4px;
  color: var(--ink, #142033);
}
.aw-source {
  display: inline-block;
  margin-bottom: 4px;
  font-size: 8px;
  color: var(--accent, #1d4ed8);
  letter-spacing: 0.3px;
}
.aw-source.fallback {
  color: var(--warning, #b45309);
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
  background: var(--accent, #1d4ed8);
  animation: aw-dot 1s infinite ease-in-out;
}
.aw-cursor {
  display: inline-block;
  width: 2px;
  height: 1em;
  margin-left: 2px;
  vertical-align: -2px;
  background: var(--accent, #1d4ed8);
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
  border-left: 2px solid var(--accent, #1d4ed8);
  border-radius: 0 6px 6px 0;
  background: rgba(29, 78, 216, 0.06);
  color: var(--muted, #55657a);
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
  color: var(--muted, #55657a);
}
.aw-cite-body b { display: block; margin-bottom: 2px; color: var(--ink, #142033); }
.aw-cite-body p { margin: 0; }
.aw-cite-preview {
  margin: 4px 0 0;
  padding: 0 2px;
  font-size: 9.5px;
  line-height: 1.5;
  color: var(--muted, #55657a);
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
  color: var(--muted, #55657a);
  margin-right: 1px;
}
.aw-quick button {
  height: 26px;
  padding: 0 8px;
  border: 1px solid rgba(29, 78, 216, 0.16);
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.55);
  color: var(--muted, #55657a);
  font-size: 9px;
  cursor: pointer;
}
.aw-quick button:hover {
  border-color: var(--accent, #1d4ed8);
  color: var(--accent, #1d4ed8);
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
  color: var(--ink, #142033);
}
.aw-form input::placeholder { color: var(--muted, #55657a); }
.aw-send {
  width: 30px;
  height: 30px;
  border: 0;
  border-radius: 8px;
  background: var(--accent, #1d4ed8);
  color: #fff;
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
  border-top-color: #fff;
  animation: aw-spin 0.8s linear infinite;
}
@keyframes aw-spin { to { transform: rotate(360deg); } }
.aw-note {
  margin: 5px 0 0;
  text-align: center;
  font-size: 8px;
  color: var(--muted, #55657a);
  opacity: 0.85;
}
.aw-launcher {
  position: absolute;
  right: 0;
  bottom: 0;
  width: 58px;
  height: 58px;
  border-radius: 50%;
  border: 1px solid rgba(29, 78, 216, 0.18);
  background: rgba(255, 255, 255, 0.9);
  box-shadow: 0 16px 40px rgba(11, 37, 69, 0.18);
  backdrop-filter: blur(12px);
  cursor: pointer;
  display: grid;
  place-items: center;
}
.aw-launcher-avatar {
  width: 46px;
  height: 46px;
  display: block;
}
.aw-dot {
  position: absolute;
  right: 2px;
  top: 2px;
  width: 10px;
  height: 10px;
  border-radius: 50%;
  background: #22c55e;
  border: 2px solid #fff;
}
.aw-tip {
  position: absolute;
  right: 70px;
  bottom: 14px;
  white-space: nowrap;
  padding: 6px 9px;
  border-radius: 7px;
  background: #fff;
  border: 1px solid rgba(29, 78, 216, 0.14);
  color: var(--ink, #142033);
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
:global(body.aw-lock) {
  overflow: hidden;
}
.aw-root.fullscreen {
  inset: 0;
  right: 0;
  bottom: 0;
  width: auto;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  background: rgba(8, 20, 35, 0.34);
  backdrop-filter: blur(5px);
  -webkit-backdrop-filter: blur(5px);
  pointer-events: auto;
  z-index: 80;
}
.aw-panel.fullscreen {
  width: min(1080px, calc(100vw - 40px));
  height: calc(100vh - 40px);
  padding: 16px 18px 12px;
  display: flex;
  flex-direction: column;
  border-radius: 20px;
  background: rgba(255, 255, 255, 0.96);
}
.aw-panel.fullscreen .aw-head {
  height: 190px;
  flex: none;
}
.aw-panel.fullscreen .aw-avatar {
  right: 12px;
  top: 28px;
  width: 150px;
  height: 186px;
}
.aw-panel.fullscreen .aw-thread {
  flex: 1;
  min-height: 0;
  max-height: none;
  width: 100%;
  max-width: 860px;
  margin: 0 auto;
}
.aw-panel.fullscreen .aw-thread.empty {
  justify-content: center;
}
.aw-panel.fullscreen .aw-msg {
  max-width: 74%;
}
.aw-panel.fullscreen .aw-welcome {
  max-width: 760px;
  width: 100%;
  margin: 0 auto;
}
.aw-panel.fullscreen .aw-starters {
  max-width: 640px;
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
  color: var(--accent, #1d4ed8);
}
.aw-feature-list span {
  display: block;
  font-size: 9.5px;
  line-height: 1.5;
  color: var(--muted, #55657a);
}
.aw-tipbox {
  margin: 12px 0 0;
  padding: 8px 10px;
  border-left: 2px solid rgba(29, 78, 216, 0.4);
  background: rgba(29, 78, 216, 0.04);
  border-radius: 0 7px 7px 0;
  font-size: 9.5px;
  line-height: 1.55;
  color: var(--muted, #55657a);
}
.aw-panel.fullscreen .aw-quick {
  width: 100%;
  max-width: 860px;
  margin: 8px auto 0;
}
.aw-panel.fullscreen .aw-form {
  width: 100%;
  max-width: 760px;
  margin: 8px auto 0;
}
.aw-panel :deep(button:focus-visible),
.aw-panel :deep(input:focus-visible) {
  outline: 2px solid var(--accent, #1d4ed8);
  outline-offset: 2px;
}
@media (max-width: 720px) {
  .aw-root {
    right: 14px;
    bottom: 80px;
    width: min(360px, calc(100vw - 24px));
  }
  .aw-thread { max-height: 300px; }
  .aw-root.fullscreen {
    right: 0;
    bottom: 0;
    width: auto;
    height: 100%;
  }
  .aw-panel.fullscreen {
    width: 100%;
    height: 100%;
    padding: 12px 12px calc(10px + env(safe-area-inset-bottom));
    border-radius: 0;
  }
  .aw-panel.fullscreen .aw-head { height: 150px; }
  .aw-panel.fullscreen .aw-feature-list { flex-direction: column; gap: 6px; }
  .aw-panel.fullscreen .aw-avatar {
    width: 104px;
    height: 130px;
    top: 24px;
  }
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
</style>
