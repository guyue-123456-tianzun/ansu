<template>
  <div class="m-page">
    <header class="m-appbar">
      <button class="icon" aria-label="返回" @click="router.back()">
        <svg viewBox="0 0 24 24" fill="none"><path d="M14.5 5.5 8 12l6.5 6.5" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round" /></svg>
      </button>
      <div class="m-title">问规定</div>
      <span class="icon ghost" />
    </header>

    <div ref="scrollEl" class="m-scroll">
      <section class="intro">
        <h3>宿舍用电规定问答</h3>
        <p>只回答规定里写了的；条款里没有的会直接说“没找到依据”，不猜。</p>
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
          <li>带上设备名，例如「热得快」「吹风机」</li>
          <li>问处置，例如「跳闸了怎么办」「被发现了会怎么处理」</li>
          <li>问后果，例如「会扣信用分吗」「怎么恢复用电」</li>
        </ul>
      </section>

      <div v-else class="chips">
        <button v-for="q in suggestions" :key="q" @click="ask(q)">{{ q }}</button>
      </div>

      <div class="thread">
        <template v-for="(msg, idx) in messages" :key="idx">
          <div v-if="msg.role === 'user'" class="bubble user">{{ msg.text }}</div>
          <div v-else class="answer">
            <div class="a-head">
              <span class="badge" :class="msg.source === 'rag' ? 'ok' : msg.source === 'fallback' ? 'warn' : 'info'">
                {{ msg.source === 'rag' ? '依据条款' : msg.source === 'fallback' ? '兜底回答' : '未找到依据' }}
              </span>
              <span v-if="msg.latency" class="lat">{{ (msg.latency / 1000).toFixed(1) }}s</span>
            </div>
            <p v-if="msg.loading" class="loading">正在查规定…</p>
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
          placeholder="输入你的问题…"
          maxlength="200"
          :disabled="loading"
          @keyup.enter="ask()"
        />
        <button class="send" :disabled="loading || !draft.trim()" @click="ask()">
          {{ loading ? '…' : '发送' }}
        </button>
      </div>
      <p class="hint">回答基于规定库检索，具体以原文为准</p>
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
  messages.value.push({ role: 'assistant', text: '', loading: true, source: 'rag' })
  loading.value = true
  await scrollToBottom()

  try {
    const res: any = await http.post('/qa', { question: text })
    const data = res.data
    messages.value[answerIndex] = {
      role: 'assistant',
      text: data.answer,
      source: data.hit_source,
      citations: data.citations || [],
      latency: data.latency_ms,
      loading: false,
    }
  } catch (e: any) {
    messages.value[answerIndex] = {
      role: 'assistant',
      text: e?.response?.data?.message || '问答服务暂时不可用，请稍后再试。',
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
  height: 50px;
  flex: none;
  padding: 0 12px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: #fff;
  border-bottom: 1px solid var(--line-soft);
}
.m-appbar .icon {
  width: 34px;
  height: 34px;
  border: 0;
  background: transparent;
  border-radius: 10px;
  display: grid;
  place-items: center;
  color: var(--ink-2);
  cursor: pointer;
}
.m-appbar .icon svg { width: 19px; height: 19px; }
.m-appbar .icon.ghost { pointer-events: none; }
.m-title { font-size: 15px; font-weight: 600; }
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
  font-size: 11.5px;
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
.lat { margin-left: auto; font-size: 10px; color: var(--faint); }
.a-text { margin: 7px 0 0; font-size: 12.5px; line-height: 1.75; color: var(--ink-2); }
.loading { margin: 7px 0 0; font-size: 12px; color: var(--faint); }

.cites { margin-top: 9px; border-top: 1px dashed var(--line-soft); padding-top: 8px; display: flex; flex-direction: column; gap: 7px; }
.cite {
  background: #f8fafc;
  border-left: 2px solid var(--accent);
  border-radius: 0 6px 6px 0;
  padding: 7px 9px;
}
.cite-top { display: flex; align-items: center; gap: 6px; }
.cite-art { font-size: 10px; font-weight: 600; color: var(--accent); }
.cite-doc { font-size: 10px; color: var(--faint); overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.cite-text { margin: 4px 0 0; font-size: 10.5px; line-height: 1.6; color: var(--muted); }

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
.hint { margin: 6px 0 0; text-align: center; font-size: 10px; color: var(--faint); }
.tail { height: 8px; }

@media (min-width: 900px) {
  .m-page { height: auto; min-height: 100dvh; overflow: visible; }
  .m-appbar, .m-scroll, .ask-bar { width: 100%; max-width: 760px; margin: 0 auto; }
  .m-scroll { overflow: visible; padding: 24px 20px 12px; }
  .ask-bar { position: sticky; bottom: 0; border-radius: 16px 16px 0 0; }
}
.tips { margin: 16px 0 0; padding: 12px 14px; border-radius: 12px; background: #fff; border: 1px solid var(--line-soft); }
.tips b { font-size: 11.5px; color: var(--ink-2); }
.tips ul { margin: 6px 0 0; padding-left: 16px; }
.tips li { font-size: 11px; line-height: 1.8; color: var(--muted); }
.starters { display: grid; grid-template-columns: 1fr 1fr; gap: 10px; margin: 4px 0 6px; }
.starters-hint { grid-column: 1 / -1; margin: 0 0 2px; font-size: 11.5px; color: var(--faint); }
.starter {
  text-align: left; padding: 12px; border-radius: 12px; border: 1px solid var(--line-soft);
  background: #fff; cursor: pointer; box-shadow: var(--shadow-1);
}
.starter:active { background: var(--accent-soft); }
.starter b { display: block; font-size: 12px; color: var(--ink); font-weight: 600; }
.starter span { display: block; margin-top: 4px; font-size: 11px; line-height: 1.5; color: var(--muted); }
.tips { margin: 16px 0 0; padding: 12px 14px; border-radius: 12px; background: #fff; border: 1px solid var(--line-soft); }
.tips b { font-size: 11.5px; color: var(--ink-2); }
.tips ul { margin: 6px 0 0; padding-left: 16px; }
.tips li { font-size: 11px; line-height: 1.8; color: var(--muted); }
.starters { display: grid; grid-template-columns: 1fr 1fr; gap: 10px; margin: 4px 0 6px; }
.starters-hint { grid-column: 1 / -1; margin: 0 0 2px; font-size: 11.5px; color: var(--faint); }
.starter {
  text-align: left; padding: 12px; border-radius: 12px; border: 1px solid var(--line-soft);
  background: #fff; cursor: pointer; box-shadow: var(--shadow-1);
}
.starter:active { background: var(--accent-soft); }
.starter b { display: block; font-size: 12px; color: var(--ink); font-weight: 600; }
.starter span { display: block; margin-top: 4px; font-size: 11px; line-height: 1.5; color: var(--muted); }
</style>
