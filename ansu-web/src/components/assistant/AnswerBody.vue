<template>
  <p class="ab-text">
    <template v-for="(seg, i) in segments" :key="i">
      <template v-if="'text' in seg">{{ seg.text }}</template>
      <template v-else>
        <button
          v-for="ci in seg.chips"
          :key="ci"
          type="button"
          class="ab-chip"
          :class="{ on: activeCite === ci }"
          :aria-label="`查看依据 ${ci + 1}`"
          :title="citationTitle(ci)"
          @click="$emit('cite-click', ci)"
        >
          {{ ci + 1 }}
        </button>
      </template>
    </template>
    <span v-if="loading" class="ab-cursor" aria-hidden="true" />
  </p>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import type { Citation } from '../../composables/useQaStream'

const props = defineProps<{
  text: string
  citations?: Citation[]
  loading?: boolean
  activeCite?: number | null
}>()

defineEmits<{ (e: 'cite-click', index: number): void }>()

type Segment = { text: string } | { chips: number[] }

/**
 * 把回答拆成「正文 / 角标」片段：后端给每条引用算好它在正文中出现的位置（anchor_index，
 * 即条号末尾的下标），前端在对应位置插入可点击的依据角标。
 */
const segments = computed<Segment[]>(() => {
  const text = props.text || ''
  if (!text) return []
  const anchors: { index: number; cite: number }[] = []
  ;(props.citations || []).forEach((citation, i) => {
    const pos = citation.anchor_index
    if (typeof pos === 'number' && pos > 0 && pos <= text.length) {
      anchors.push({ index: pos, cite: i })
    }
  })
  if (!anchors.length) return [{ text }]
  anchors.sort((a, b) => a.index - b.index || a.cite - b.cite)
  const out: Segment[] = []
  let cursor = 0
  let i = 0
  while (i < anchors.length) {
    const at = anchors[i].index
    if (at > cursor) out.push({ text: text.slice(cursor, at) })
    const chips: number[] = []
    while (i < anchors.length && anchors[i].index === at) {
      chips.push(anchors[i].cite)
      i++
    }
    out.push({ chips })
    cursor = at
  }
  if (cursor < text.length) out.push({ text: text.slice(cursor) })
  return out
})

function citationTitle(index: number) {
  const citation = (props.citations || [])[index]
  if (!citation) return `依据 ${index + 1}`
  const article = citation.article_no ? `${citation.article_no} · ` : ''
  return `${article}${citation.document_title || '依据'}`
}
</script>

<style scoped>
.ab-text {
  margin: 0;
  white-space: pre-wrap;
  word-break: break-word;
}
.ab-chip {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 15px;
  height: 15px;
  margin: 0 1px;
  padding: 0 3px;
  border: 1px solid rgba(126, 190, 240, 0.5);
  border-radius: 5px;
  background: rgba(77, 157, 255, 0.16);
  color: inherit;
  font-size: 9.5px;
  font-weight: 600;
  line-height: 1;
  vertical-align: 1px;
  cursor: pointer;
}
.ab-chip:hover,
.ab-chip.on {
  border-color: var(--accent, #1d4ed8);
  background: rgba(77, 157, 255, 0.32);
}
.ab-chip:focus-visible {
  outline: 2px solid var(--accent, #1d4ed8);
  outline-offset: 1px;
}
.ab-cursor {
  display: inline-block;
  width: 2px;
  height: 1em;
  margin-left: 2px;
  vertical-align: -2px;
  background: var(--accent, #1d4ed8);
  animation: ab-blink 0.9s steps(2, start) infinite;
}
@keyframes ab-blink {
  0%, 45% { opacity: 1; }
  46%, 100% { opacity: 0; }
}
@media (prefers-reduced-motion: reduce) {
  .ab-cursor { animation: none; }
}
</style>