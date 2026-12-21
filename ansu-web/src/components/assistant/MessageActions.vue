<template>
  <div class="ma">
    <div class="ma-row">
      <button type="button" class="ma-btn" :aria-label="copied ? '已复制' : '复制回答'" @click="copy">
        <svg viewBox="0 0 24 24" fill="none" aria-hidden="true">
          <rect x="9" y="9" width="10" height="11" rx="2" stroke="currentColor" stroke-width="1.7" />
          <path d="M5 15V6a2 2 0 0 1 2-2h8" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" />
        </svg>
        <span>{{ copied ? '已复制' : '复制' }}</span>
      </button>
      <button
        type="button"
        class="ma-btn"
        :class="{ on: rating === 'up' }"
        :aria-pressed="rating === 'up'"
        aria-label="有帮助"
        :disabled="!requestId || saving"
        @click="toggle('up')"
      >
        <svg viewBox="0 0 24 24" fill="none" aria-hidden="true">
          <path d="M7 10v10H4V10h3Zm0 0 3.8-6.2a1.4 1.4 0 0 1 2.5 1L12 10h5.1a1.8 1.8 0 0 1 1.8 2.1l-1.1 6.1a2 2 0 0 1-2 1.8H7V10Z" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" />
        </svg>
        <span>有帮助</span>
      </button>
      <button
        type="button"
        class="ma-btn"
        :class="{ on: rating === 'down' }"
        :aria-pressed="rating === 'down'"
        aria-label="没帮助"
        :disabled="!requestId || saving"
        @click="toggle('down')"
      >
        <svg viewBox="0 0 24 24" fill="none" aria-hidden="true">
          <path d="M7 14V4H4v10h3Zm0 0 3.8 6.2a1.4 1.4 0 0 0 2.5-1L12 14h5.1a1.8 1.8 0 0 0 1.8-2.1l-1.1-6.1a2 2 0 0 0-2-1.8H7V14Z" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" />
        </svg>
        <span>没帮助</span>
      </button>
      <span v-if="error" class="ma-error" role="status">{{ error }}</span>
    </div>
    <div v-if="rating === 'down'" class="ma-reasons" role="group" aria-label="没帮助的原因">
      <span class="ma-reasons-label">原因是？</span>
      <button
        v-for="r in REASONS"
        :key="r"
        type="button"
        class="ma-reason"
        :class="{ on: reason === r }"
        :aria-pressed="reason === r"
        :disabled="saving"
        @click="pickReason(r)"
      >
        {{ r }}
      </button>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import http from '../../api/http'

const props = defineProps<{ text: string; requestId?: string }>()

const REASONS = ['依据不对', '答非所问', '没有引用', '回答不完整']

const rating = ref<'up' | 'down' | null>(null)
const reason = ref<string | null>(null)
const copied = ref(false)
const saving = ref(false)
const error = ref('')
let copyTimer: number | null = null
let errorTimer: number | null = null

function flashError(message: string) {
  error.value = message
  if (errorTimer) window.clearTimeout(errorTimer)
  errorTimer = window.setTimeout(() => {
    error.value = ''
  }, 2500)
}

async function copy() {
  const text = props.text || ''
  if (!text) return
  try {
    if (navigator.clipboard?.writeText) {
      await navigator.clipboard.writeText(text)
    } else {
      legacyCopy(text)
    }
    copied.value = true
    if (copyTimer) window.clearTimeout(copyTimer)
    copyTimer = window.setTimeout(() => {
      copied.value = false
    }, 1500)
  } catch {
    flashError('复制失败，请手动选择文字')
  }
}

function legacyCopy(text: string) {
  const area = document.createElement('textarea')
  area.value = text
  area.style.position = 'fixed'
  area.style.opacity = '0'
  document.body.appendChild(area)
  area.select()
  document.execCommand('copy')
  document.body.removeChild(area)
}

async function save(nextRating: 'up' | 'down' | 'none', nextReason: string | null) {
  if (!props.requestId) return
  saving.value = true
  try {
    await http.post('/qa/feedback', {
      request_id: props.requestId,
      rating: nextRating,
      reasons: nextReason ? [nextReason] : [],
    })
  } catch (e: any) {
    flashError(e?.response?.data?.message || '反馈未保存，请稍后重试')
  } finally {
    saving.value = false
  }
}

async function toggle(which: 'up' | 'down') {
  if (!props.requestId || saving.value) return
  if (rating.value === which) {
    rating.value = null
    reason.value = null
    await save('none', null)
    return
  }
  rating.value = which
  if (which === 'up') reason.value = null
  await save(which, reason.value)
}

async function pickReason(next: string) {
  if (saving.value) return
  const value = reason.value === next ? null : next
  reason.value = value
  await save('down', value)
}
</script>

<style scoped>
.ma {
  margin-top: 7px;
}
.ma-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 5px;
}
.ma-btn {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  height: 24px;
  padding: 0 7px;
  border: 1px solid rgba(120, 160, 205, 0.35);
  border-radius: 6px;
  background: transparent;
  color: inherit;
  font-size: 11px;
  line-height: 1;
  opacity: 0.78;
  cursor: pointer;
}
.ma-btn svg {
  width: 12px;
  height: 12px;
  flex: none;
}
.ma-btn:hover:not(:disabled),
.ma-btn.on {
  opacity: 1;
  border-color: var(--accent, #1d4ed8);
  background: rgba(77, 157, 255, 0.14);
}
.ma-btn:disabled {
  opacity: 0.4;
  cursor: not-allowed;
}
.ma-btn:focus-visible,
.ma-reason:focus-visible {
  outline: 2px solid var(--accent, #1d4ed8);
  outline-offset: 1px;
}
.ma-error {
  font-size: 11px;
  opacity: 0.85;
}
.ma-reasons {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 5px;
  margin-top: 5px;
}
.ma-reasons-label {
  font-size: 11px;
  opacity: 0.7;
}
.ma-reason {
  height: 22px;
  padding: 0 8px;
  border: 1px solid rgba(120, 160, 205, 0.35);
  border-radius: 999px;
  background: transparent;
  color: inherit;
  font-size: 11px;
  line-height: 1;
  cursor: pointer;
}
.ma-reason.on {
  border-color: var(--accent, #1d4ed8);
  background: rgba(77, 157, 255, 0.18);
}
.ma-reason:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}
</style>