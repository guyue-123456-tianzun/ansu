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
        <button @click="router.push('/m/home')">首页</button>
        <button @click="router.push('/m/notifications')">通知</button>
        <button @click="router.push('/m/repairs')">报修</button>
        <button class="on" @click="router.push('/m/qa')">问规定</button>
      </nav>
      <div class="right">
        <button class="icon" aria-label="返回" @click="router.back()">
          <svg viewBox="0 0 24 24" fill="none"><path d="M14.5 5.5 8 12l6.5 6.5" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round" /></svg>
        </button>
      </div>
    </header>

    <div ref="scrollEl" class="m-scroll">
      <section class="intro">
        <h3>宿舍用电规定问答</h3>
        <p>规定问题会给条款依据；打招呼、闲聊和其他问题也可以直接问。</p>
      </section>

      <section v-if="messages.length === 0" class="starters">
        <p class="starters-hint">从常见问题开始，或者直接输入你的说法</p>
        <button v-for="s in starters" :key="s.q" class="starter" @click="ask(s.q)">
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
          <li>查高校参考可带学校名，例如「厦门大学大功率电器多少瓦」</li>
        </ul>
      </section>

      <div v-else class="chips">
        <button v-for="q in suggestions" :key="q" @click="ask(q)">{{ q }}</button>
      </div>

      <div class="thread">
        <template v-for="(msg, idx) in messages" :key="idx">
          <div v-if="msg.role === 'user'" class="bubble user">{{ msg.text }}</div>
          <div v-else class="answer">
            <p v-if="msg.loading && !msg.text" class="loading">正在思考…</p>
            <p v-else class="a-text">{{ msg.text }}</p>
            <div v-if="msg.citations && msg.citations.length" class="cites">
              <div v-for="c in msg.citations" :key="c.chunk_id" class="cite">
                <div class="cite-top">
                  <span class="cite-art">{{ c.article_no || `第 ${c.chunk_no} 块` }}</span>
                  <span class="cite-doc">{{ c.document_title }}</span>
                </div>
                <p class="cite-text">{{ c.snippet }}</p>
              </div>
            </div>
          </div>
        </template>
      </div>
      <div class="tail" />
    </div>

    <footer class="ask-bar">
      <div class="ask-box">
        <input
          v-model="draft"
          placeholder="输入问题，也可以随便聊聊…"
          maxlength="200"
          :disabled="loading"
          @keyup.enter="ask()"
        />
        <button class="send" :disabled="loading || !draft.trim()" @click="ask()">
          {{ loading ? '…' : '发送' }}
        </button>
      </div>
      <p class="hint">涉及具体规定时以原文为准</p>
    </footer>
  </div>
</template>

<script setup lang="ts">
import { nextTick, ref } from 'vue'
import { useRouter } from 'vue-router'
import http from '../../api/http'

const router = useRouter()
const draft = ref('')
const loading = ref(false)
const messages = ref<any[]>([])
const scrollEl = ref<HTMLElement | null>(null)
const suggestions = ['热得快算违规吗？', '跳闸了怎么办？', '信用分怎么恢复？']
const starters = [
  { title: '违规判定', q: '热得快算违规电器吗？' },
  { title: '断电与恢复', q: '跳闸了怎么办？' },
  { title: '信用与申诉', q: '被扣分了怎么恢复信用分？' },
  { title: '报修流程', q: '宿舍插座坏了怎么报修？' },
]

async function ask(preset?: string) {
  const text = (preset ?? draft.value).trim()
  if (!text || loading.value) return
  draft.value = ''
  messages.value.push({ role: 'user', text })
  const answerIndex = messages.value.length
  messages.value.push({ role: 'assistant', text: '', loading: true })
  loading.value = true
  await scrollToBottom()

  try {
    await streamAnswer(text, answerIndex)
  } catch {
    // 流式不可用时回退到普通接口，保证仍能回答
    try {
      const res: any = await http.post('/qa', { question: text })
      const data = res.data
      messages.value[answerIndex] = {
        role: 'assistant',
        text: data.answer,
        citations: data.citations || [],
        loading: false,
      }
    } catch (e: any) {
      messages.value[answerIndex] = {
        role: 'assistant',
        text: e?.response?.data?.message || '问答服务暂时不可用，请稍后再试。',
        citations: [],
        loading: false,
      }
    }
  } finally {
    loading.value = false
    await scrollToBottom()
  }
}

/** 读取 SSE：meta 带引用，delta 逐段追加正文，done 结束。 */
async function streamAnswer(question: string, index: number) {
  const token = localStorage.getItem('ansu_token') || ''
  const response = await fetch('/api/qa/stream', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
    },
    body: JSON.stringify({ question }),
  })
  if (!response.ok || !response.body) {
    throw new Error(`stream ${response.status}`)
  }

  const reader = response.body.getReader()
  const decoder = new TextDecoder()
  let buffer = ''
  let text = ''
  let citations: any[] = []
  let finished = false

  while (!finished) {
    const { done, value } = await reader.read()
    if (done) break
    buffer += decoder.decode(value, { stream: true })

    let cut = buffer.indexOf('\n\n')
    while (cut >= 0) {
      const block = buffer.slice(0, cut)
      buffer = buffer.slice(cut + 2)
      cut = buffer.indexOf('\n\n')

      let event = 'message'
      const dataLines: string[] = []
      for (const line of block.split('\n')) {
        if (line.startsWith('event:')) event = line.slice(6).trim()
        else if (line.startsWith('data:')) dataLines.push(line.slice(5).replace(/^ /, ''))
      }
      const payload = dataLines.join('\n')

      if (event === 'meta') {
        try {
          const meta = JSON.parse(payload)
          citations = meta.citations || []
        } catch {
          citations = []
        }
      } else if (event === 'delta') {
        text += payload
        messages.value[index] = { role: 'assistant', text, citations, loading: false }
        await scrollToBottom()
      } else if (event === 'error') {
        throw new Error(payload || 'stream error')
      } else if (event === 'done') {
        finished = true
        break
      }
    }
  }

  if (!text.trim()) throw new Error('empty stream')
  messages.value[index] = { role: 'assistant', text, citations, loading: false }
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

.empty-state { text-align: center; padding: 44px 12px 0; color: var(--faint); }
.empty-icon {
  width: 44px;
  height: 44px;
  margin: 0 auto 10px;
  border-radius: 14px;
  background: var(--accent-soft);
  color: var(--accent);
  display: grid;
  place-items: center;
}
.empty-icon svg { width: 22px; height: 22px; }
.empty-state p { margin: 0; font-size: 11.5px; line-height: 1.7; }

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
}
.a-head { display: flex; align-items: center; gap: 8px; }
.badge {
  font-size: 9.5px;
  padding: 1px 6px;
  border-radius: 4px;
  background: var(--info-soft);
  color: var(--info);
}
.badge.ok { background: var(--success-soft); color: var(--success); }
.badge.warn { background: var(--warning-soft); color: var(--warning); }
.lat { margin-left: auto; font-size: 11px; color: var(--muted); }
/* 回答气泡是白底，必须固定深色字：深色壁纸主题会把 --ink-2 覆写成浅蓝，
   直接引用变量会出现白底浅字。 */
.a-text { margin: 0; font-size: 12.5px; line-height: 1.75; color: #33415c; white-space: pre-wrap; }
.loading { margin: 7px 0 0; font-size: 12px; color: #55657a; }

.cites { margin-top: 9px; border-top: 1px dashed var(--line-soft); padding-top: 8px; display: flex; flex-direction: column; gap: 7px; }
.cite {
  background: #f8fafc;
  border-left: 2px solid var(--accent);
  border-radius: 0 6px 6px 0;
  padding: 7px 9px;
}
.cite-top { display: flex; align-items: center; gap: 6px; }
.cite-art { font-size: 11.5px; font-weight: 600; color: var(--accent); }
.cite-doc { font-size: 11.5px; color: #46536b; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.cite-text { margin: 4px 0 0; font-size: 11.5px; line-height: 1.65; color: #46536b; }

.ask-bar {
  flex: none;
  padding: 8px 16px 10px;
  background: #fff;
  border-top: 1px solid var(--line-soft);
}
.ask-box { display: flex; gap: 8px; align-items: center; }
.ask-box input {
  flex: 1;
  height: 40px;
  border: 1px solid var(--line);
  border-radius: 11px;
  padding: 0 12px;
  font-size: 12.5px;
  outline: 0;
  background: #fbfdff;
}
.ask-box input:focus { border-color: var(--accent); box-shadow: 0 0 0 3px rgba(29, 78, 216, 0.1); }
.send {
  height: 40px;
  padding: 0 16px;
  border: 0;
  border-radius: 11px;
  background: var(--accent);
  color: #fff;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
}
.send:disabled { opacity: 0.55; cursor: not-allowed; }
.hint { margin: 6px 0 0; text-align: center; font-size: 11.5px; color: var(--muted); }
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
