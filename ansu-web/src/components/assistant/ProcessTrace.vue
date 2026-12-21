<template>
  <div v-if="visible" class="pt" :class="{ live: loading }">
    <button
      v-if="expandable"
      type="button"
      class="pt-head"
      :aria-expanded="expanded"
      @click="expanded = !expanded"
    >
      <span v-if="loading" class="pt-dots" aria-hidden="true"><i /><i /><i /></span>
      <span v-else class="pt-check" aria-hidden="true">✓</span>
      <span class="pt-label">{{ headline }}</span>
      <span v-if="elapsedText" class="pt-time" aria-hidden="true">{{ elapsedText }}</span>
      <svg class="pt-chev" :class="{ up: expanded }" viewBox="0 0 24 24" fill="none" aria-hidden="true">
        <path d="m9 6 6 6-6 6" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" />
      </svg>
    </button>
    <div v-else class="pt-head">
      <span v-if="loading" class="pt-dots" aria-hidden="true"><i /><i /><i /></span>
      <span v-else class="pt-check" aria-hidden="true">✓</span>
      <span class="pt-label">{{ headline }}</span>
      <span v-if="elapsedText" class="pt-time" aria-hidden="true">{{ elapsedText }}</span>
    </div>
    <div v-if="expanded && expandable" class="pt-body">
      <ul v-if="stages.length" class="pt-stages">
        <li v-for="(stage, i) in stages" :key="i" :class="{ on: stage.done }">
          <span class="pt-mark" aria-hidden="true">{{ stage.done ? '✓' : '•' }}</span>
          <span class="pt-stage-label">{{ stage.label }}</span>
          <span v-if="stage.elapsed_ms" class="pt-stage-time">{{ stageTime(stage.elapsed_ms) }}</span>
        </li>
      </ul>
      <dl v-if="detailRows.length" class="pt-detail">
        <template v-for="row in detailRows" :key="row.label">
          <dt>{{ row.label }}</dt>
          <dd>{{ row.value }}</dd>
        </template>
      </dl>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import type { QaStatus, QaTrace } from '../../composables/useQaStream'

const props = defineProps<{
  stages: QaStatus[]
  loading: boolean
  finished: boolean
  stopped?: boolean
  totalMs?: number | null
  trace?: QaTrace | null
}>()

const INTENT_TEXT: Record<string, string> = {
  regulation: '规定问答',
  regulation_qa: '规定问答',
  account_status: '本宿舍状态',
  meta_capability: '能力说明',
  oos: '超出范围',
  general: '通用对话',
}

const expanded = ref(false)
const tick = ref(Date.now())
const startedAt = Date.now()
let timer: number | null = null

onMounted(() => {
  timer = window.setInterval(() => {
    tick.value = Date.now()
  }, 500)
})

watch(
  () => props.finished,
  (done) => {
    if (done && timer) {
      window.clearInterval(timer)
      timer = null
    }
  },
  { immediate: true },
)

onBeforeUnmount(() => {
  if (timer) window.clearInterval(timer)
})

const liveMs = computed(() => tick.value - startedAt)
const elapsedMs = computed(() => {
  if (!props.loading && typeof props.totalMs === 'number' && props.totalMs > 0) {
    return props.totalMs
  }
  const last = props.stages.length ? props.stages[props.stages.length - 1].elapsed_ms : 0
  return Math.max(liveMs.value, last || 0)
})
const displaySec = computed(() => {
  const raw = elapsedMs.value / 1000
  return props.loading ? Math.floor(raw) : Math.max(1, Math.round(raw))
})
const elapsedText = computed(() => {
  if (props.loading) return displaySec.value >= 1 ? `用时 ${displaySec.value}s` : ''
  return `用时 ${displaySec.value}s`
})

const visible = computed(() => {
  if (props.loading) return true
  if (props.stopped) return true
  return elapsedMs.value >= 1000
})

const activeStage = computed(() => {
  for (let i = props.stages.length - 1; i >= 0; i--) {
    if (!props.stages[i].done) return props.stages[i]
  }
  return props.stages.length ? props.stages[props.stages.length - 1] : null
})

const headline = computed(() => {
  if (props.loading) return activeStage.value?.label || '正在思考…'
  if (props.stopped) return '已停止生成'
  return '已完成'
})

const detailRows = computed(() => {
  const trace = props.trace || {}
  const rows: { label: string; value: string }[] = []
  const intent = trace.intent ? INTENT_TEXT[String(trace.intent)] || String(trace.intent) : ''
  if (intent) rows.push({ label: '意图', value: intent })
  if (trace.expanded_query && trace.expanded_query !== trace.query) {
    rows.push({ label: '查询改写', value: String(trace.expanded_query) })
  }
  if (typeof trace.chunks === 'number') rows.push({ label: '命中片段', value: `${trace.chunks} 条` })
  if (trace.model) rows.push({ label: '模型', value: String(trace.model) })
  if (trace.retried === true) rows.push({ label: '引用重试', value: '1 次' })
  return rows
})

const expandable = computed(() => props.stages.length > 0 || detailRows.value.length > 0)

function stageTime(ms: number) {
  return ms >= 1000 ? `${(ms / 1000).toFixed(1)}s` : `${ms}ms`
}
</script>

<style scoped>
.pt {
  margin-bottom: 6px;
  font-size: 11px;
  line-height: 1.5;
  color: inherit;
  opacity: 0.82;
}
.pt-head {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  max-width: 100%;
  padding: 0;
  border: 0;
  background: transparent;
  color: inherit;
  font: inherit;
  text-align: left;
  cursor: default;
}
button.pt-head {
  cursor: pointer;
}
button.pt-head:hover .pt-label {
  text-decoration: underline;
  text-underline-offset: 2px;
}
.pt-label {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.pt-time {
  flex: none;
  font-variant-numeric: tabular-nums;
  opacity: 0.85;
}
.pt-time::before {
  content: '· ';
}
.pt-dots {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  flex: none;
}
.pt-dots i {
  width: 3px;
  height: 3px;
  border-radius: 50%;
  background: currentColor;
  animation: pt-dot 1s infinite ease-in-out;
}
.pt-dots i:nth-child(2) { animation-delay: 0.15s; }
.pt-dots i:nth-child(3) { animation-delay: 0.3s; }
@keyframes pt-dot {
  0%, 80%, 100% { opacity: 0.25; transform: translateY(0); }
  40% { opacity: 1; transform: translateY(-2px); }
}
.pt-check {
  flex: none;
  color: var(--success, #1f9d6b);
  font-weight: 700;
}
.pt-chev {
  width: 11px;
  height: 11px;
  flex: none;
  transition: transform 0.15s ease;
}
.pt-chev.up {
  transform: rotate(90deg);
}
.pt-body {
  margin-top: 5px;
  padding: 6px 8px;
  border-radius: 7px;
  background: rgba(120, 150, 190, 0.12);
  opacity: 0.95;
}
.pt-stages {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.pt-stages li {
  display: flex;
  align-items: center;
  gap: 5px;
}
.pt-stages li .pt-mark {
  flex: none;
  opacity: 0.55;
}
.pt-stages li.on .pt-mark {
  opacity: 1;
  color: var(--success, #1f9d6b);
}
.pt-stage-label {
  flex: 1;
  min-width: 0;
}
.pt-stage-time {
  flex: none;
  font-variant-numeric: tabular-nums;
  opacity: 0.7;
}
.pt-detail {
  display: grid;
  grid-template-columns: auto 1fr;
  gap: 2px 8px;
  margin: 6px 0 0;
  padding-top: 6px;
  border-top: 1px dashed rgba(120, 150, 190, 0.3);
}
.pt-detail dt {
  opacity: 0.65;
}
.pt-detail dd {
  margin: 0;
  word-break: break-all;
}
@media (prefers-reduced-motion: reduce) {
  .pt-dots i { animation: none; }
}
</style>