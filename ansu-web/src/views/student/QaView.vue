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
      <StudentTopNav active="qa" />
      <div class="right">
        <button class="icon" aria-label="返回" @click="router.back()">
          <svg viewBox="0 0 24 24" fill="none"><path d="M14.5 5.5 8 12l6.5 6.5" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round" /></svg>
        </button>
      </div>
    </header>

    <div ref="scrollEl" class="m-scroll">
      <section class="intro">
        <h3>宿舍用电规定问答</h3>
        <p>用电规定会给条款依据，用电常识、应急处置和日常问题也可以直接问。</p>
      </section>

      <section v-if="messages.length === 0" class="starters">
        <p class="starters-hint">从常见问题开始，或者直接输入你的说法</p>
        <button v-for="s in catalog.starters" :key="s.q" class="starter" @click="ask(s.q)">
          <b>{{ s.title }}</b>
          <span>{{ s.q }}</span>
        </button>
      </section>

      <section v-if="messages.length === 0" class="tips">
        <b>怎么问更准</b>
        <ul>
          <li>带上设备名或数字，例如「热得快」「电热毯」「多少瓦」</li>
          <li>问处置，例如「跳闸了怎么办」「宿舍总功率限制多少」</li>
          <li>问后果，例如「会扣信用分吗」「怎么恢复用电」</li>
          <li>想问某类设备可直接打设备名，例如「空气炸锅」「热得快」「饮水机」</li>
          <li>也可以问用电常识，例如「电器着火先做什么」「湿手能拔插头吗」</li>
        </ul>
      </section>

      <div v-else class="chips">
        <button v-for="q in catalog.suggestions" :key="q" @click="ask(q)">{{ q }}</button>
      </div>

      <div class="thread">
        <template v-for="(msg, idx) in messages" :key="idx">
          <div v-if="msg.role === 'user'" class="bubble user">{{ msg.text }}</div>
          <div v-else class="answer">
            <div v-if="msg.source" class="a-head">
              <span class="badge" :class="qaSourceClass(msg.source, msg.intent)">{{ qaSourceText(msg.source, msg.intent) }}</span>
            </div>
            <ProcessTrace
              :stages="msg.stages || []"
              :loading="!!msg.loading"
              :finished="!msg.loading"
              :stopped="!!msg.stopped"
              :total-ms="msg.totalMs ?? null"
              :trace="msg.trace || null"
            />
            <AnswerBody
              v-if="msg.text"
              :text="msg.text"
              :citations="msg.citations || []"
              :loading="!!msg.loading"
              :active-cite="msg.activeCite ?? null"
              @cite-click="(ci) => openCitation(idx, ci)"
            />
            <div v-if="msg.links && msg.links.length" class="a-links">
              <button v-for="(link, li) in msg.links" :key="li" type="button" class="a-link" @click="goLink(link.path)">
                {{ link.label }} →
              </button>
            </div>
            <div v-if="msg.citations && msg.citations.length" class="cites">
              <button
                v-for="(c, ci) in msg.citations"
                :key="ci"
                :id="`cite-${idx}-${ci}`"
                type="button"
                class="cite"
                :class="{ on: msg.activeCite === ci, open: isCiteOpen(idx, c), expired: c.expired }"
                :aria-expanded="isCiteOpen(idx, c)"
                @click="toggleCite(idx, c)"
              >
                <span class="cite-top">
                  <span class="cite-art">{{ ci + 1 }}. {{ c.article_no || `第 ${c.chunk_no} 块` }}</span>
                  <span class="cite-doc">{{ c.document_title }}</span>
                  <svg class="cite-chev" viewBox="0 0 24 24" fill="none" aria-hidden="true"><path d="m9 6 6 6-6 6" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" /></svg>
                </span>
                <span v-if="c.version || c.effective_from" class="cite-meta">
                  版本 {{ c.version || '—' }}<template v-if="c.effective_from"> · 生效 {{ c.effective_from }}</template><template v-if="c.expired"> · <em>已过期</em></template>
                </span>
                <span v-if="!isCiteOpen(idx, c)" class="cite-text">{{ c.snippet }}</span>
                <span v-else class="cite-full">{{ c.content || c.snippet }}</span>
                <span class="cite-toggle">{{ isCiteOpen(idx, c) ? '收起条款' : '点击查看完整条款' }}</span>
              </button>
            </div>
            <MessageActions v-if="!msg.loading && msg.text" :text="msg.text" :request-id="msg.requestId" />
          </div>
        </template>
      </div>
      <div class="tail" />
    </div>

    <footer class="ask-bar">
      <div class="ask-box" :class="{ focused: inputFocused, generating: loading }">
        <textarea
          ref="inputEl"
          v-model="draft"
          rows="1"
          aria-label="输入问题"
          placeholder="输入问题…（Enter 发送，Shift+Enter 换行）"
          maxlength="200"
          @input="autoGrow"
          @focus="inputFocused = true"
          @blur="inputFocused = false"
          @keydown="onKeydown"
          @compositionstart="composing = true"
          @compositionend="composing = false"
        />
        <button v-if="loading" class="send stop" type="button" aria-label="停止生成" @click="stop">停止</button>
        <button v-else class="send" type="button" :disabled="!draft.trim()" aria-label="发送" @click="ask()">发送</button>
      </div>
      <p class="hint">内容由 AI 生成，仅供参考；判定与处置以系统记录和规定原文为准</p>
    </footer>
    <StudentTabbar active="qa" />
  </div>
</template>

<script setup lang="ts">
import { nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import http from '../../api/http'
import { qaSourceClass, qaSourceText } from '../../utils/labels'
import { useQaCatalog } from '../../composables/useQaCatalog'
import StudentTabbar from '../../components/StudentTabbar.vue'
import StudentTopNav from '../../components/StudentTopNav.vue'
import {
  useQaStream,
  type ChatTurn,
  type Citation,
  type QaLink,
  type QaMeta,
  type QaStatus,
  type QaTrace,
} from '../../composables/useQaStream'
import ProcessTrace from '../../components/assistant/ProcessTrace.vue'
import AnswerBody from '../../components/assistant/AnswerBody.vue'
import MessageActions from '../../components/assistant/MessageActions.vue'
import { createTyper, type Typer } from '../../utils/typer'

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
  activeCite?: number | null
}

const LINK_WHITELIST = /^\/m\/(alerts\/\d+|repairs|home|qa|notifications)$|^\/(admin\/dashboard|repair\/workbench|counselor\/overview)$/

const router = useRouter()
const { catalog, load: loadCatalog } = useQaCatalog()
const draft = ref('')
const loading = ref(false)
const messages = ref<Message[]>([])
const scrollEl = ref<HTMLElement | null>(null)
const inputEl = ref<HTMLTextAreaElement | null>(null)
const inputFocused = ref(false)
const composing = ref(false)
let activeStream: ReturnType<typeof useQaStream> | null = null
let activeTyper: Typer | null = null

onMounted(() => {
  void loadCatalog()
})

onBeforeUnmount(() => {
  activeStream?.abort()
  activeTyper?.cancel()
})

function goLink(path: string) {
  if (!LINK_WHITELIST.test(path)) return
  void router.push(path)
}

function autoGrow() {
  const el = inputEl.value
  if (!el) return
  el.style.height = 'auto'
  el.style.height = `${Math.min(el.scrollHeight, 96)}px`
}

/** Enter 发送、Shift+Enter 换行；输入法组合期按 Enter 不发送。 */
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

const openCiteKey = ref<string | null>(null)

function citeKey(index: number, c: Citation) {
  return `${index}:${c.chunk_id ?? c.chunk_no ?? c.article_no}`
}
function isCiteOpen(index: number, c: Citation) {
  return openCiteKey.value === citeKey(index, c)
}
function toggleCite(index: number, c: Citation) {
  const key = citeKey(index, c)
  openCiteKey.value = openCiteKey.value === key ? null : key
}

function openCitation(index: number, citeIndex: number) {
  const msg = messages.value[index]
  if (!msg) return
  msg.activeCite = citeIndex
  const citation = msg.citations?.[citeIndex]
  if (citation) openCiteKey.value = citeKey(index, citation)
  void nextTick(() => {
    document.getElementById(`cite-${index}-${citeIndex}`)?.scrollIntoView({ block: 'nearest', behavior: 'smooth' })
  })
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
      if (target) target.text = shown
    })
    activeTyper = typer
    await typer.playFull(full)
    msg.text = full
  } catch (e: any) {
    msg.text = e?.response?.data?.message || '问答服务暂时不可用，请稍后再试。'
    msg.source = 'rule'
    msg.citations = []
    msg.links = []
  } finally {
    activeTyper = null
  }
}

async function scrollToBottom() {
  await nextTick()
  if (scrollEl.value) {
    scrollEl.value.scrollTop = scrollEl.value.scrollHeight
  }
}
</script>

<style scoped>
.m-page {
  height: 100dvh;
  display: flex;
  flex-direction: column;
  overflow: hidden;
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
.brand { display: flex; align-items: center; gap: 9px; }
.logo {
  width: 30px; height: 30px; border-radius: 9px; display: grid; place-items: center;
  background: linear-gradient(145deg, var(--navy-3), var(--navy));
  box-shadow: 0 6px 16px rgba(11, 37, 69, .28); flex: none;
}
.logo svg { width: 17px; height: 17px; }
.brand .t { font-size: 15px; font-weight: 600; letter-spacing: .2px; }
.brand .s { font-size: 9.5px; color: var(--faint); letter-spacing: .5px; margin-top: -2px; }
.desk-nav { display: none; }
.right { display: flex; align-items: center; gap: 8px; }
.m-appbar .icon {
  width: 32px; height: 32px; border: 1px solid var(--line); background: #fff;
  border-radius: 9px; display: grid; place-items: center; color: var(--ink-2); cursor: pointer;
}
.m-appbar .icon svg { width: 17px; height: 17px; }
.m-scroll { flex: 1; overflow-y: auto; padding: 12px 16px 8px; }

.intro h3 { margin: 0; font-size: 15px; font-weight: 600; }
.intro p { margin: 5px 0 0; font-size: 11.5px; color: var(--muted); line-height: 1.6; }
.chips { display: flex; gap: 8px; flex-wrap: wrap; margin-top: 12px; }
.chips button {
  height: 30px;
  padding: 0 11px;
  border-radius: 999px;
  border: 1px solid var(--line);
  background: #fff;
  color: var(--ink-2);
  font-size: 12px;
  cursor: pointer;
}
.chips button:active { background: var(--accent-soft); border-color: var(--accent); color: var(--accent); }

.thread { margin-top: 14px; display: flex; flex-direction: column; gap: 10px; }
.bubble {
  max-width: 84%;
  align-self: flex-end;
  background: var(--accent);
  color: #fff;
  border-radius: 14px 14px 4px 14px;
  padding: 9px 12px;
  font-size: 12.5px;
  line-height: 1.6;
}
.answer {
  align-self: flex-start;
  max-width: 94%;
  background: #fff;
  border: 1px solid rgba(20, 32, 51, 0.06);
  border-radius: 4px 14px 14px 14px;
  padding: 11px 12px;
  box-shadow: 0 6px 18px rgba(11, 37, 69, 0.045);
  /* 回答气泡是白底，固定深色字：深色壁纸主题会把 --ink-2 覆写成浅蓝。 */
  color: #33415c;
}
.a-head { display: flex; align-items: center; gap: 8px; margin-bottom: 6px; }
.badge {
  font-size: 9.5px;
  padding: 1px 6px;
  border-radius: 4px;
  background: var(--info-soft);
  color: var(--info);
}
.badge.ok { background: var(--success-soft); color: var(--success); }
.badge.warn { background: var(--warning-soft); color: var(--warning); }
.a-links { display: flex; flex-wrap: wrap; gap: 6px; margin-top: 8px; }
.a-link {
  height: 30px;
  padding: 0 10px;
  border: 1px solid rgba(29, 78, 216, 0.22);
  border-radius: 8px;
  background: var(--accent-soft);
  color: var(--accent);
  font-size: 11.5px;
  cursor: pointer;
}

.cites { margin-top: 9px; border-top: 1px dashed var(--line-soft); padding-top: 8px; display: flex; flex-direction: column; gap: 7px; }
.cite {
  display: block;
  width: 100%;
  text-align: left;
  font: inherit;
  color: inherit;
  background: #f8fafc;
  border: 0;
  border-left: 2px solid var(--accent);
  border-radius: 0 8px 8px 0;
  padding: 8px 10px;
  cursor: pointer;
  transition: background .15s ease, box-shadow .15s ease;
}
.cite:hover { background: #f1f6ff; }
.cite:focus-visible { outline: 2px solid var(--accent); outline-offset: 1px; }
.cite.on, .cite.open { background: #f1f6ff; box-shadow: inset 0 0 0 1px rgba(29, 78, 216, 0.16); }
.cite.expired { border-left-color: var(--warning); }
.cite-top { display: flex; align-items: center; gap: 6px; }
.cite-art { font-size: 11.5px; font-weight: 600; color: var(--accent); flex: none; }
.cite-doc { font-size: 11.5px; color: #46536b; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.cite-chev { width: 14px; height: 14px; margin-left: auto; flex: none; color: #64748b; transition: transform .18s ease; }
.cite.open .cite-chev { transform: rotate(90deg); }
.cite-meta { display: block; margin: 3px 0 0; font-size: 10.5px; color: #55657a; }
.cite-meta em { font-style: normal; color: var(--warning); font-weight: 600; }
.cite-text {
  margin-top: 4px;
  font-size: 11.5px;
  line-height: 1.65;
  color: #46536b;
  overflow: hidden;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
}
.cite-full {
  display: block;
  margin-top: 5px;
  max-height: 240px;
  overflow-y: auto;
  font-size: 12px;
  line-height: 1.75;
  color: #1f2e47;
  white-space: pre-wrap;
  word-break: break-word;
}
.cite-toggle {
  display: inline-block;
  margin-top: 5px;
  font-size: 10.5px;
  font-weight: 500;
  color: var(--accent);
}

.ask-bar {
  flex: none;
  padding: 8px 16px 10px;
  /* 深色壁纸下也保持浅色输入区：显式背景 + 深色字变量，避免被主题浅色字覆盖 */
  background: #fff;
  border-top: 1px solid #dfe6ef;
  color: #142033;
}
.ask-box {
  display: flex;
  gap: 8px;
  align-items: flex-end;
  border: 1px solid var(--line);
  border-radius: 11px;
  padding: 4px 6px 4px 12px;
  background: #fbfdff;
}
.ask-box.focused { border-color: var(--accent); box-shadow: 0 0 0 3px rgba(29, 78, 216, 0.1); }
.ask-box textarea {
  flex: 1;
  min-width: 0;
  max-height: 96px;
  border: 0;
  outline: 0;
  background: transparent;
  resize: none;
  padding: 8px 0;
  font: inherit;
  font-size: 12.5px;
  line-height: 1.5;
  /* 白底输入框固定深色字，不随学生端深色壁纸主题的浅色变量变化 */
  color: #142033;
  caret-color: #1d4ed8;
}
.ask-box textarea::placeholder { color: #4d5d74; opacity: 1; }
.send {
  flex: none;
  height: 38px;
  padding: 0 14px;
  border: 0;
  border-radius: 9px;
  background: var(--accent);
  color: #fff;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
}
.send.stop { background: var(--accent); }
.send:disabled { opacity: 0.55; cursor: not-allowed; }
.hint { margin: 6px 0 0; text-align: center; font-size: 11.5px; color: #3f4f66; }
.tail { height: 8px; }

.tips { margin: 16px 0 0; padding: 12px 14px; border-radius: 12px; background: #fff; border: 1px solid var(--line-soft); }
.tips b { font-size: 11.5px; color: var(--ink-2); }
.tips ul { margin: 6px 0 0; padding-left: 16px; }
.tips li { font-size: 12px; line-height: 1.75; color: var(--ink-2); }
.starters { display: grid; grid-template-columns: 1fr 1fr; gap: 10px; margin: 4px 0 6px; }
.starters-hint { grid-column: 1 / -1; margin: 0 0 2px; font-size: 12px; color: var(--muted); }
.starter {
  text-align: left; padding: 12px; border-radius: 12px; border: 1px solid var(--line-soft);
  background: #fff; cursor: pointer; box-shadow: var(--shadow-1);
}
.starter:active { background: var(--accent-soft); }
.starter b { display: block; font-size: 12px; color: var(--ink); font-weight: 600; }
.starter span { display: block; margin-top: 4px; font-size: 11.5px; line-height: 1.55; color: var(--ink-2); }

@media (min-width: 900px) {
  .m-page { height: auto; min-height: 100dvh; overflow: visible; }
  .m-appbar { padding: 0 32px; }
  .desk-nav {
    display: flex; align-items: center; gap: 4px; margin-left: 30px; margin-right: auto;
  }
  .desk-nav button {
    height: 32px; padding: 0 13px; border: 0; border-radius: 8px; background: transparent;
    color: var(--muted); font-size: 12px; cursor: pointer;
  }
  .desk-nav button:hover { color: var(--ink); background: var(--accent-soft); }
  .desk-nav button.on { color: var(--accent); background: var(--accent-soft); font-weight: 600; }
  .m-appbar, .m-scroll, .ask-bar { width: 100%; max-width: 1360px; margin: 0 auto; }
  .m-scroll { overflow: visible; padding: 24px 32px 12px; }
  .ask-bar { position: sticky; bottom: 0; border-radius: 16px 16px 0 0; }
}
@media (max-width: 899px) {
  .desk-nav { display: none; }
}
</style>