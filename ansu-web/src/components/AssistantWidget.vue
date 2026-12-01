<template>
  <div class="aw-root">
    <Transition name="aw-panel">
      <section
        v-if="open"
        id="ansu-assistant-panel"
        ref="panelEl"
        class="aw-panel"
        role="complementary"
        aria-label="安宿智能助手"
        @keydown.esc="closePanel"
      >
        <header class="aw-head">
          <div class="aw-titlebar">
            <b>小安</b>
            <span class="aw-ai">AI</span>
            <span class="aw-status"><i />在线</span>
            <div class="aw-actions">
              <button aria-label="新对话" title="新对话" @click="reset">
                <svg viewBox="0 0 24 24" fill="none"><path d="M12 5v14M5 12h14" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" /></svg>
              </button>
              <button aria-label="收起助手" title="收起" @click="closePanel">
                <svg viewBox="0 0 24 24" fill="none"><path d="M5 12h14" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" /></svg>
              </button>
            </div>
          </div>
          <div class="aw-avatar"><Mascot /></div>
        </header>

        <div ref="threadEl" class="aw-thread" role="log" aria-live="polite" aria-label="对话记录">
          <div v-if="messages.length === 0" class="aw-welcome">
            <p>{{ greeting }}</p>
          </div>

          <template v-for="(msg, idx) in messages" :key="idx">
            <div v-if="msg.role === 'user'" class="aw-msg user">{{ msg.text }}</div>
            <div v-else class="aw-msg bot">
              <div v-if="msg.loading" class="aw-typing" aria-label="正在查规定">
                <i /><i /><i />
              </div>
              <template v-else>
                <span v-if="msg.source" class="aw-source" :class="msg.source">{{ sourceText(msg.source) }}</span>
                <p class="aw-text">{{ msg.text }}</p>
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
                <div v-if="openCite === idx" class="aw-cite-body">
                  <b>{{ msg.citations?.[0]?.document_title }}</b>
                  <p>{{ msg.citations?.[0]?.snippet }}</p>
                </div>
              </template>
            </div>
          </template>
        </div>

        <div v-if="messages.length === 0" class="aw-quick">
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
import { nextTick, onMounted, ref } from 'vue'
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
const draft = ref('')
const loading = ref(false)
const messages = ref<Message[]>([])
const openCite = ref<number | null>(null)
const threadEl = ref<HTMLElement | null>(null)
const inputEl = ref<HTMLInputElement | null>(null)
const launcherEl = ref<HTMLButtonElement | null>(null)
const panelEl = ref<HTMLElement | null>(null)


function sourceText(source?: string) {
  if (source === 'rag') return '依据条款'
  if (source === 'fallback') return '兜底回答'
  return '未找到依据'
}

onMounted(() => {
  const seen = localStorage.getItem('ansu_assistant_closed') === '1'
  if (!seen && window.innerWidth >= 900) {
    open.value = true
  }
})

async function openPanel() {
  open.value = true
  localStorage.removeItem('ansu_assistant_closed')
  await nextTick()
  inputEl.value?.focus()
}

async function closePanel() {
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
    const res: any = await http.post('/qa', { question: text })
    const data = res.data ?? res
    messages.value[answerIndex] = {
      role: 'assistant',
      text: data.answer || '没有找到可用的回答。',
      source: data.hit_source,
      citations: data.citations || [],
      latency: data.latency_ms,
      loading: false,
    }
  } catch (err: any) {
    messages.value[answerIndex] = {
      role: 'assistant',
      text: err?.response?.data?.message || '问答服务暂时不可用，请稍后再试。',
      source: 'fallback',
      citations: [],
      loading: false,
    }
  } finally {
    loading.value = false
    await scrollToBottom()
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
  width: 304px;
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
  height: 136px;
}
.aw-titlebar {
  position: absolute;
  left: 0;
  top: 0;
  height: 28px;
  display: flex;
  align-items: center;
  gap: 5px;
  padding: 0 3px;
  z-index: 3;
}
.aw-titlebar b {
  font-size: 12px;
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
  gap: 3px;
}
.aw-actions button {
  width: 22px;
  height: 22px;
  border: 1px solid rgba(29, 78, 216, 0.14);
  border-radius: 6px;
  background: rgba(255, 255, 255, 0.55);
  color: var(--muted, #55657a);
  display: grid;
  place-items: center;
  cursor: pointer;
}
.aw-actions button:hover {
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
  top: 0;
  width: 104px;
  height: 130px;
  z-index: 1;
  filter: drop-shadow(0 0 1px rgba(124, 201, 242, 0.55)) drop-shadow(0 10px 16px rgba(11, 37, 69, 0.18));
}
.aw-thread {
  max-height: 226px;
  overflow-y: auto;
  padding: 2px 2px 0;
  display: flex;
  flex-direction: column;
  gap: 7px;
  scrollbar-width: thin;
}
.aw-welcome {
  padding: 2px 4px 0;
}
.aw-welcome p {
  margin: 0;
  font-size: 12px;
  line-height: 1.6;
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
.aw-quick {
  display: flex;
  gap: 5px;
  flex-wrap: wrap;
  margin-top: 7px;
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
.aw-panel :deep(button:focus-visible),
.aw-panel :deep(input:focus-visible) {
  outline: 2px solid var(--accent, #1d4ed8);
  outline-offset: 2px;
}
@media (max-width: 720px) {
  .aw-root {
    right: 14px;
    bottom: 80px;
    width: min(304px, calc(100vw - 28px));
  }
  .aw-thread { max-height: 200px; }
}
@media (prefers-reduced-motion: reduce) {
  .aw-panel-enter-active,
  .aw-panel-leave-active { transition: none; }
  .aw-typing i, .aw-spin { animation: none; }
}
</style>
