<template>
  <AdminShell active="briefings" :appeal-count="0" :unread-count="0">
    <div class="page-head">
      <div>
        <h1>简报中心</h1>
        <p class="page-sub">按天或按周聚合告警、处置、申诉与学习数据，生成值班简报；数字全部来自数据库。</p>
      </div>
      <div class="gen">
        <select v-model="gen.type" class="select" aria-label="简报类型">
          <option value="daily">日报</option>
          <option value="weekly">周报</option>
        </select>
        <input v-model="gen.date" type="date" class="select" aria-label="简报日期" />
        <button class="btn primary" :disabled="generating" @click="generate">
          {{ generating ? '生成中…' : '生成简报' }}
        </button>
      </div>
    </div>

    <div class="kpis">
      <div class="kpi">
        <div class="k-label">简报</div>
        <div class="k-value num">{{ list.length }}</div>
        <div class="trend">含历史草稿</div>
      </div>
      <div class="kpi ok">
        <div class="k-label">已确认</div>
        <div class="k-value num">{{ confirmedCount }}</div>
        <div class="trend">可对外通报</div>
      </div>
      <div class="kpi">
        <div class="k-label">最近一期</div>
        <div class="k-value num">{{ list.length ? `${list[0].date} ${typeText(list[0].type)}` : '—' }}</div>
        <div class="trend">生成方式：模板</div>
      </div>
    </div>

    <div v-if="error" class="state-banner" role="alert">
      <span>{{ error }}</span>
      <button class="btn sm" @click="load">重试</button>
    </div>

    <div class="board">
      <aside class="card list">
        <div class="card-head">
          <h3>简报列表</h3>
          <span class="count">{{ list.length }} 份</span>
        </div>
        <div v-if="loading && list.length === 0" class="empty">正在加载…</div>
        <div v-else-if="list.length === 0" class="empty">还没有简报，点右上角生成</div>
        <button
          v-for="b in list"
          :key="b.id"
          class="item"
          :class="{ active: selectedId === b.id }"
          @click="select(b.id)"
        >
          <span class="item-body">
            <span class="item-title">{{ b.date }} · {{ typeText(b.type) }}</span>
            <span class="item-meta">
              <span class="chip" :class="b.status === 'confirmed' ? 'ok' : 'warn'">{{ statusText(b.status) }}</span>
              <span class="muted">{{ b.gen_by === 'llm' ? 'AI 生成' : '模板生成' }}</span>
            </span>
          </span>
        </button>
      </aside>

      <section class="card preview">
        <template v-if="detail">
          <div class="preview-head">
            <div>
              <h3>{{ detail.date }} · {{ typeText(detail.type) }}</h3>
              <div class="meta">
                <span class="chip" :class="detail.status === 'confirmed' ? 'ok' : 'warn'">{{ statusText(detail.status) }}</span>
                <span>{{ detail.gen_by === 'llm' ? `AI 生成 · ${detail.model || 'llm'}` : '模板生成' }}</span>
                <template v-if="detail.latency_ms">
                  <span class="sep" />
                  <span>{{ (detail.latency_ms / 1000).toFixed(1) }}s</span>
                </template>
                <span class="sep" />
                <span>生成于 {{ formatTime(detail.created_at) }}</span>
              </div>
            </div>
            <div class="actions">
              <button class="btn sm" @click="download">下载 .md</button>
              <button v-if="detail.status === 'draft'" class="btn sm primary" :disabled="busy" @click="confirmBriefing">
                确认简报
              </button>
            </div>
          </div>
          <div class="markdown" v-html="rendered" />
        </template>
        <div v-else class="empty">从左侧选择一份简报预览</div>
      </section>
    </div>
  </AdminShell>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import AdminShell from '../../components/AdminShell.vue'
import { ElMessage } from '../../utils/feedback'
import http from '../../api/http'

const list = ref<any[]>([])
const detail = ref<any>(null)
const selectedId = ref<number | null>(null)
const loading = ref(true)
const generating = ref(false)
const busy = ref(false)
const error = ref('')
const now = new Date()
const today = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}`
const gen = ref({ type: 'daily', date: today })

const confirmedCount = computed(() => list.value.filter((b) => b.status === 'confirmed').length)
const rendered = computed(() => renderMarkdown(detail.value?.content_md || ''))

function typeText(type: string) {
  return type === 'weekly' ? '周报' : type === 'notice' ? '通报' : '日报'
}
function statusText(s: string) {
  return s === 'confirmed' ? '已确认' : s === 'archived' ? '已归档' : '草稿'
}
function formatTime(value?: string) {
  if (!value) return ''
  const d = new Date(value)
  return Number.isNaN(d.getTime()) ? '' : d.toLocaleString('zh-CN', {
    month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit', hour12: false,
  })
}

/** 极简 Markdown 渲染：先转义再处理标题/列表/引用/加粗，避免 XSS。 */
function renderMarkdown(md: string) {
  const esc = (s: string) => s.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
  const inline = (s: string) => s.replace(/\*\*(.+?)\*\*/g, '<b>$1</b>')
  const lines = md.split('\n')
  let html = ''
  let inList = false
  for (const raw of lines) {
    const line = raw.replace(/\r$/, '')
    if (/^- /.test(line)) {
      if (!inList) {
        html += '<ul>'
        inList = true
      }
      html += `<li>${inline(esc(line.slice(2)))}</li>`
      continue
    }
    if (inList) {
      html += '</ul>'
      inList = false
    }
    if (/^# /.test(line)) html += `<h1>${esc(line.slice(2))}</h1>`
    else if (/^## /.test(line)) html += `<h2>${esc(line.slice(3))}</h2>`
    else if (/^> /.test(line)) html += `<blockquote>${inline(esc(line.slice(2)))}</blockquote>`
    else if (/^---+$/.test(line.trim())) html += '<hr/>'
    else if (line.trim() === '') html += ''
    else html += `<p>${inline(esc(line))}</p>`
  }
  if (inList) html += '</ul>'
  return html
}

async function load() {
  loading.value = true
  try {
    const res: any = await http.get('/admin/briefings', { params: { limit: 30 } })
    list.value = res.data || []
    error.value = ''
    if (!selectedId.value && list.value.length) await select(list.value[0].id)
  } catch (e: any) {
    error.value = e?.response?.data?.message || '加载失败，请检查后端是否启动'
  } finally {
    loading.value = false
  }
}

async function select(id: number) {
  selectedId.value = id
  try {
    const res: any = await http.get(`/admin/briefings/${id}`)
    detail.value = res.data
  } catch (e: any) {
    ElMessage.error(e?.response?.data?.message || '加载简报失败')
  }
}

async function generate() {
  generating.value = true
  try {
    const res: any = await http.post('/admin/briefings/generate', { ...gen.value })
    ElMessage.success(res.data.reused ? '该日期已确认过简报，直接打开' : '简报已生成')
    await load()
    await select(res.data.id)
  } catch (e: any) {
    ElMessage.error(e?.response?.data?.message || '生成失败')
  } finally {
    generating.value = false
  }
}

async function confirmBriefing() {
  busy.value = true
  try {
    await http.post(`/admin/briefings/${selectedId.value}/confirm`)
    ElMessage.success('已确认，可对外通报')
    await load()
    await select(selectedId.value as number)
  } catch (e: any) {
    ElMessage.error(e?.response?.data?.message || '确认失败')
  } finally {
    busy.value = false
  }
}

async function download() {
  try {
    const res: any = await http.get(`/admin/briefings/${selectedId.value}/download`, { responseType: 'blob' })
    const url = URL.createObjectURL(new Blob([res.data], { type: 'text/markdown;charset=utf-8' }))
    const a = document.createElement('a')
    a.href = url
    a.download = `ansu-briefing-${detail.value.date}-${detail.value.type}.md`
    a.click()
    URL.revokeObjectURL(url)
  } catch (e: any) {
    ElMessage.error(e?.response?.data?.message || '下载失败')
  }
}

onMounted(load)
</script>

<style scoped>
.page-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}
.page-head h1 {
  margin: 0;
  font-size: 24px;
  line-height: 32px;
  font-weight: 600;
  letter-spacing: -0.5px;
}
.page-sub { margin: 4px 0 0; font-size: 12.5px; color: var(--muted); max-width: 640px; }
.gen { display: flex; gap: 8px; align-items: center; }
.select {
  height: 36px;
  border-radius: var(--radius-md);
  border: 1px solid var(--line);
  background: #fff;
  padding: 0 10px;
  font-size: 13px;
  color: var(--ink);
  box-shadow: var(--shadow-1);
}
.btn {
  height: 36px;
  padding: 0 14px;
  border-radius: var(--radius-md);
  background: #fff;
  color: var(--ink);
  border: 1px solid var(--line);
  font-size: 13px;
  font-weight: 500;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  cursor: pointer;
  box-shadow: var(--shadow-1);
  white-space: nowrap;
}
.btn:hover { border-color: #c6d3e2; }
.btn.primary { background: var(--accent); border-color: transparent; color: #fff; box-shadow: 0 6px 16px rgba(29, 78, 216, 0.22); }
.btn.sm { height: 30px; padding: 0 12px; font-size: 12px; border-radius: 8px; }
.btn:disabled { opacity: 0.65; cursor: progress; }

.kpis { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 12px; }
.kpi {
  background: #fff;
  border: 1px solid rgba(20, 32, 51, 0.06);
  border-radius: var(--radius-lg);
  padding: 12px 16px;
  box-shadow: var(--shadow-1);
  min-width: 0;
}
.k-label { font-size: 12px; color: var(--muted); }
.k-value {
  margin-top: 4px;
  font-size: 22px;
  line-height: 30px;
  font-weight: 600;
  letter-spacing: -0.4px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.trend { font-size: 11px; color: var(--faint); }
.kpi.ok .k-value { color: var(--success); }
.state-banner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 10px 14px;
  border-radius: var(--radius-md);
  font-size: 13px;
  background: var(--danger-soft);
  color: #8f1111;
  border: 1px solid #f5c2c2;
}

.board {
  flex: 1;
  min-height: 0;
  display: grid;
  grid-template-columns: 280px minmax(0, 1fr);
  gap: 16px;
}
.card {
  background: #fff;
  border: 1px solid rgba(20, 32, 51, 0.06);
  border-radius: var(--radius-xl);
  box-shadow: var(--shadow-2);
}
.list { display: flex; flex-direction: column; min-height: 0; overflow: hidden; }
.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 14px 16px 8px;
}
.card-head h3 { margin: 0; font-size: 14px; font-weight: 600; }
.count { font-size: 11.5px; color: var(--faint); }
.item {
  width: 100%;
  border: 0;
  background: transparent;
  text-align: left;
  padding: 9px 12px;
  border-radius: 10px;
  cursor: pointer;
  margin: 0 4px;
}
.item:hover { background: #f8fafc; }
.item.active { background: var(--accent-soft); box-shadow: inset 2px 0 0 var(--accent); }
.item-title { display: block; font-size: 12.5px; font-weight: 600; }
.item-meta { display: flex; align-items: center; gap: 6px; margin-top: 4px; }
.item-meta .muted { font-size: 10.5px; color: var(--faint); }
.chip {
  display: inline-flex;
  align-items: center;
  height: 18px;
  padding: 0 6px;
  border-radius: 5px;
  font-size: 9.5px;
  font-weight: 500;
}
.chip.ok { color: var(--success); background: var(--success-soft); }
.chip.warn { color: var(--warning); background: var(--warning-soft); }

.preview { display: flex; flex-direction: column; min-height: 0; overflow: hidden; padding: 14px 18px 6px; }
.preview-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 10px;
  padding-bottom: 10px;
  border-bottom: 1px solid var(--line-soft);
}
.preview-head h3 { margin: 0; font-size: 15px; font-weight: 600; }
.meta { margin-top: 6px; display: flex; align-items: center; gap: 8px; flex-wrap: wrap; font-size: 11px; color: var(--muted); }
.meta .sep { width: 1px; height: 10px; background: var(--line); }
.actions { display: flex; gap: 6px; }

.markdown {
  flex: 1;
  overflow-y: auto;
  padding: 12px 4px 20px;
  font-size: 12.5px;
  line-height: 1.8;
  color: var(--ink-2);
}
.markdown :deep(h1) {
  margin: 4px 0 10px;
  font-size: 19px;
  letter-spacing: -0.3px;
  color: var(--ink);
}
.markdown :deep(h2) {
  margin: 16px 0 6px;
  font-size: 14px;
  color: var(--ink);
  padding-left: 9px;
  border-left: 3px solid var(--accent);
}
.markdown :deep(p) { margin: 4px 0; }
.markdown :deep(ul) { margin: 6px 0; padding-left: 18px; }
.markdown :deep(li) { margin: 2px 0; }
.markdown :deep(b) { color: var(--ink); }
.markdown :deep(blockquote) {
  margin: 6px 0;
  padding: 7px 10px;
  background: #f8fafc;
  border-left: 2px solid var(--line);
  border-radius: 0 6px 6px 0;
  color: var(--muted);
  font-size: 11.5px;
}
.markdown :deep(hr) { border: 0; border-top: 1px solid var(--line-soft); margin: 14px 0; }
.empty { margin: auto; padding: 30px 8px; text-align: center; font-size: 12px; color: var(--faint); }

@media (max-width: 1100px) {
  .board { grid-template-columns: 240px minmax(0, 1fr); }
}
@media (max-width: 900px) {
  .board { grid-template-columns: 1fr; }
  .list { max-height: 220px; }
  .kpis { grid-template-columns: 1fr; }
}
</style>
