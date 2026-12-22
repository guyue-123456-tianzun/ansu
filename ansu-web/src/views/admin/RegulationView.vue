<template>
  <AdminShell active="regulations" :appeal-count="0" :unread-count="0">
    <div class="page-head">
      <div>
        <h1>规定库</h1>
        <p class="page-sub">江西水利电力大学学生宿舍用电统一制度 · 共 {{ docs.length }} 份 / {{ totalChunks }} 条</p>
      </div>
      <div class="head-actions">
        <input ref="fileInput" type="file" accept=".pdf,.docx,.txt,.md" class="hidden-input" @change="onFilePicked" />
        <button class="btn" :disabled="uploading" @click="fileInput?.click()">
          <svg class="ico" viewBox="0 0 24 24" fill="none"><path d="M12 16V4m0 0L8 8m4-4 4 4" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" /><path d="M5 16v3h14v-3" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" /></svg>
          {{ uploading ? '解析中…' : '上传规定' }}
        </button>
        <button class="btn" :disabled="loading" @click="load">
          <svg class="ico" viewBox="0 0 24 24" fill="none"><path d="M4 12a8 8 0 1 0 2.4-5.7" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" /><path d="M4 4v4h4" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" /></svg>
          刷新
        </button>
      </div>
    </div>

    <div class="kpis">
      <div class="kpi">
        <div class="k-label">文档数</div>
        <div class="k-value num">{{ docs.length }}</div>
        <div class="trend">含 {{ readyCount }} 份已就绪</div>
      </div>
      <div class="kpi">
        <div class="k-label">条款分块</div>
        <div class="k-value num">{{ totalChunks }}</div>
        <div class="trend">平均 {{ avgChunks }} 块 / 份 · 全部可检索</div>
      </div>
      <div class="kpi">
        <div class="k-label">制度主题</div>
        <div class="k-value num">{{ topicCount }} 类</div>
        <div class="trend topic-line"><span v-for="t in categories" :key="t" class="topic-dot">{{ t }}</span></div>
      </div>
    </div>

    <div v-if="error" class="state-banner" role="alert">
      <span>{{ error }}</span>
      <button class="btn sm" @click="load">重试</button>
    </div>

    <div class="board">
      <!-- 左：文档列表 -->
      <aside class="card docs">
        <div class="card-head">
          <h3>文档</h3>
          <span class="count">{{ docs.length }} 份</span>
        </div>
        <div v-if="loading && docs.length === 0" class="empty">正在加载…</div>
        <div v-else-if="docs.length === 0" class="empty">还没有规定文档，点右上角上传</div>
        <div class="doc-list">
          <button
            v-for="doc in docs"
            :key="doc.id"
            class="doc"
            :class="{ active: selectedId === doc.id }"
            @click="selectDoc(doc.id)"
          >
            <span class="doc-ic" :class="doc.file_type">
              <svg viewBox="0 0 24 24" fill="none"><path d="M6 3.8h8.4L19 8.4v11.8H6V3.8Z" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" /><path d="M14 3.8v5h5" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" /></svg>
            </span>
            <span class="doc-body">
              <span class="doc-title">{{ doc.title }}</span>
              <span class="doc-meta">
                <span v-if="doc.category" class="chip cat" :class="catClass(doc.category)">{{ doc.category }}</span>
                <span class="chip" :class="statusClass(doc.status)">{{ statusText(doc.status) }}</span>
                <span v-if="doc.active" class="chip accent">当前版本</span>
                <span class="muted">{{ doc.chunk_count }} 块 · {{ doc.file_type.toUpperCase() }}</span>
              </span>
            </span>
          </button>
        </div>
      </aside>

      <!-- 右：检索 + 详情 -->
      <section class="main">
        <div class="card search-card">
          <div class="search-head">
            <h3>条款检索</h3>
            <span class="count">{{ hits.length ? `命中 ${searchTotal} 条，显示前 ${hits.length} 条` : '按关键词找条款，覆盖全部已就绪文档' }}</span>
          </div>
          <div class="search-row">
            <div class="search">
              <svg viewBox="0 0 24 24" fill="none"><circle cx="11" cy="11" r="6.5" stroke="currentColor" stroke-width="1.7" /><path d="m16 16 4 4" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" /></svg>
              <input v-model="query" placeholder="例如：热得快 / 500W / 漏电 500mA" @keyup.enter="search" />
            </div>
            <button class="btn primary" :disabled="searching || !query.trim()" @click="search">
              {{ searching ? '检索中…' : '检索' }}
            </button>
          </div>
          <div v-if="hits.length" class="hits">
            <div v-for="hit in hits" :key="`${hit.document_id}-${hit.chunk_no}`" class="hit">
              <div class="hit-top">
                <span class="hit-article">{{ hit.article_no || `第 ${hit.chunk_no} 块` }}</span>
                <span class="hit-doc">{{ hit.document_title }}</span>
                <span class="hit-score">相关度 {{ hit.score }}</span>
              </div>
              <p class="hit-snippet">{{ hit.content || hit.snippet }}</p>
              <div class="hit-foot">
                <span>{{ hit.chapter || '未分章' }}<template v-if="hit.page_no"> · 第 {{ hit.page_no }} 页</template></span>
                <button class="link" @click="locate(hit)">定位到分块 →</button>
              </div>
            </div>
          </div>
        </div>

        <div class="card detail">
          <template v-if="detail">
            <div class="detail-head">
              <div>
                <h3>{{ detail.title }}</h3>
                <div class="detail-meta">
                  <span v-if="detail.category" class="chip cat" :class="catClass(detail.category)">{{ detail.category }}</span>
                  <span class="chip" :class="statusClass(detail.status)">{{ statusText(detail.status) }}</span>
                  <span class="chip accent">{{ detail.version }}</span>
                  <span v-if="detail.effective_from">自 {{ detail.effective_from }} 起施行</span>
                  <span class="sep" />
                  <span>{{ detail.chunk_count }} 条<template v-if="detail.page_count"> · {{ detail.page_count }} 页</template></span>
                  <span class="sep" />
                  <span>{{ formatSize(detail.file_size) }}</span>
                </div>
              </div>
              <div class="detail-actions">
                <button class="btn sm" :disabled="busy" @click="reindex">重建索引</button>
                <button class="btn sm danger-ghost" :disabled="busy" @click="archive">归档</button>
                <button class="btn sm danger" :disabled="busy" @click="purge">删除</button>
              </div>
            </div>
            <div v-if="detail.error_message" class="error-line">解析失败：{{ detail.error_message }}</div>
            <div v-if="visibleChunks.length" class="toc" aria-label="条款导航">
              <span class="toc-label">条款导航</span>
              <button
                v-for="chunk in visibleChunks"
                :key="`toc-${chunk.chunk_no}`"
                type="button"
                class="toc-item"
                @click="jumpChunk(chunk.chunk_no)"
              >
                {{ chunk.article_no || `第 ${chunk.chunk_no} 条` }}
              </button>
            </div>
            <div class="chunks" tabindex="0" role="region" aria-label="条款列表">
              <div v-for="chunk in visibleChunks" :key="chunk.chunk_no" class="chunk" :id="`chunk-${chunk.chunk_no}`">
                <div class="chunk-head">
                  <span class="chunk-article">{{ chunk.article_no || `第 ${chunk.chunk_no} 条` }}</span>
                  <span v-if="chunk.chapter" class="chunk-chapter">{{ chunk.chapter }}</span>
                  <span class="chunk-len">{{ chunk.char_count }} 字</span>
                </div>
                <p class="chunk-text">{{ chunkBody(chunk.content) }}</p>
              </div>
              <div v-if="visibleChunks.length === 0" class="empty">该文档还没有分块</div>
            </div>
          </template>
          <div v-else class="empty">从左侧选择一份文档查看解析结果</div>
        </div>
      </section>
    </div>
  </AdminShell>
</template>

<script setup lang="ts">
import { computed, nextTick, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import AdminShell from '../../components/AdminShell.vue'
import { ElMessage, ElMessageBox } from '../../utils/feedback'
import http from '../../api/http'

const docs = ref<any[]>([])
const detail = ref<any>(null)
const selectedId = ref<number | null>(null)
const loading = ref(true)
const uploading = ref(false)
const busy = ref(false)
const error = ref('')
const fileInput = ref<HTMLInputElement | null>(null)
const query = ref('')
const hits = ref<any[]>([])
const searchTotal = ref(0)
const searching = ref(false)
const route = useRoute()

const readyCount = computed(() => docs.value.filter((d) => d.status === 'ready').length)
const totalChunks = computed(() => docs.value.reduce((sum, d) => sum + (d.chunk_count || 0), 0))
const avgChunks = computed(() => (docs.value.length ? Math.round(totalChunks.value / docs.value.length) : 0))
const categories = computed(() => Array.from(new Set(docs.value.map((d) => d.category).filter(Boolean))))
const topicCount = computed(() => categories.value.length)
const visibleChunks = computed(() => (detail.value?.chunks || []).filter((c: any) => !String(c.content || '').trim().startsWith('# ')))

function catClass(category?: string) {
  if (!category) return 'info'
  if (category.includes('违规')) return 'danger'
  if (category.includes('消防') || category.includes('电池')) return 'warn'
  if (category.includes('报修')) return 'info'
  return 'ok'
}
function chunkBody(content?: string) {
  const text = String(content || '').trim()
  return text.replace(/^第[一二三四五六七八九十百千两0-9]+条\s*/, '')
}
function jumpChunk(chunkNo: number) {
  const el = document.getElementById(`chunk-${chunkNo}`)
  if (!el) return
  el.scrollIntoView({ behavior: 'smooth', block: 'center' })
  el.classList.add('flash')
  window.setTimeout(() => el.classList.remove('flash'), 1600)
}

function statusText(status: string) {
  const map: Record<string, string> = {
    uploaded: '待解析', parsing: '解析中', indexing: '建索引', ready: '已就绪', failed: '解析失败', archived: '已归档',
  }
  return map[status] || status
}
function statusClass(status: string) {
  if (status === 'ready') return 'ok'
  if (status === 'failed') return 'danger'
  if (status === 'parsing' || status === 'indexing') return 'warn'
  return 'info'
}
function formatSize(size: number) {
  if (!size) return '—'
  if (size < 1024) return `${size} B`
  if (size < 1024 * 1024) return `${(size / 1024).toFixed(1)} KB`
  return `${(size / 1024 / 1024).toFixed(1)} MB`
}

async function load() {
  loading.value = true
  try {
    const res: any = await http.get('/admin/regulations')
    docs.value = res.data || []
    error.value = ''
    if (!selectedId.value && docs.value.length) {
      await selectDoc(docs.value[0].id)
    } else if (selectedId.value && !docs.value.some((d) => d.id === selectedId.value)) {
      selectedId.value = null
      detail.value = null
    }
  } catch (e: any) {
    error.value = e?.response?.data?.message || '加载失败，请检查后端是否启动'
  } finally {
    loading.value = false
  }
}

async function selectDoc(id: number) {
  selectedId.value = id
  try {
    const res: any = await http.get(`/admin/regulations/${id}`, { params: { chunkLimit: 50 } })
    detail.value = res.data
  } catch (e: any) {
    ElMessage.error(e?.response?.data?.message || '加载文档失败')
  }
}

async function onFilePicked(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file) return
  const form = new FormData()
  form.append('file', file)
  uploading.value = true
  try {
    const res: any = await http.post('/admin/regulations', form, { timeout: 120000 })
    ElMessage.success(`已解析 ${res.data.title}，生成 ${res.data.chunk_count} 块`)
    await load()
    await selectDoc(res.data.id)
  } catch (e: any) {
    ElMessage.error(e?.response?.data?.message || '上传失败')
  } finally {
    uploading.value = false
    input.value = ''
  }
}

async function reindex() {
  if (!detail.value) return
  busy.value = true
  try {
    await http.post(`/admin/regulations/${detail.value.id}/reindex`)
    ElMessage.success('已重建索引')
    await load()
    await selectDoc(detail.value.id)
  } catch (e: any) {
    ElMessage.error(e?.response?.data?.message || '重建失败')
  } finally {
    busy.value = false
  }
}

async function archive() {
  if (!detail.value) return
  try {
    await ElMessageBox.confirm('归档后该文档不再参与检索，确定吗？', '归档文档', {
      confirmButtonText: '归档',
      cancelButtonText: '取消',
    })
  } catch {
    return
  }
  busy.value = true
  try {
    await http.delete(`/admin/regulations/${detail.value.id}`)
    ElMessage.success('已归档')
    detail.value = null
    selectedId.value = null
    await load()
  } catch (e: any) {
    ElMessage.error(e?.response?.data?.message || '归档失败')
  } finally {
    busy.value = false
  }
}

async function purge() {
  if (!detail.value) return
  const doc = detail.value
  try {
    await ElMessageBox.confirm(
      `将永久删除《${doc.title}》及其 ${doc.chunk_count ?? 0} 个分块和源文件，删除后无法恢复，确定吗？`,
      '永久删除文档',
      {
        confirmButtonText: '确认删除',
        cancelButtonText: '取消',
        type: 'warning',
        confirmButtonClass: 'el-button--danger',
      },
    )
  } catch {
    return
  }
  busy.value = true
  try {
    const res: any = await http.delete(`/admin/regulations/${doc.id}/purge`)
    const cleaned = res.data?.chunks_deleted ?? doc.chunk_count ?? 0
    ElMessage.success(`已删除《${doc.title}》，清理 ${cleaned} 个分块`)
    detail.value = null
    selectedId.value = null
    await load()
  } catch (e: any) {
    ElMessage.error(e?.response?.data?.message || '删除失败')
  } finally {
    busy.value = false
  }
}

async function search() {
  const q = query.value.trim()
  if (!q) return
  searching.value = true
  try {
    const res: any = await http.get('/admin/regulations/search', { params: { q, limit: 8 } })
    hits.value = res.data.items || []
    searchTotal.value = res.data.total || 0
    if (hits.value.length === 0) ElMessage.info('没有命中条款，换个关键词试试')
  } catch (e: any) {
    ElMessage.error(e?.response?.data?.message || '检索失败')
  } finally {
    searching.value = false
  }
}

async function locate(hit: any) {
  if (selectedId.value !== hit.document_id) {
    await selectDoc(hit.document_id)
    await nextTick()
  }
  const el = document.getElementById(`chunk-${hit.chunk_no}`)
  if (el) {
    el.scrollIntoView({ behavior: 'smooth', block: 'center' })
    el.classList.add('flash')
    window.setTimeout(() => el.classList.remove('flash'), 1600)
  } else {
    ElMessage.info('该分块不在当前展示的前 50 条内')
  }
}

// 数据分析页「去规定库处理」会带 ?q= 跳转过来：预填搜索框并自动检索一次
onMounted(async () => {
  await load()
  const preset = typeof route.query.q === 'string' ? route.query.q.trim() : ''
  if (preset) {
    query.value = preset.slice(0, 40)
    void search()
    document.querySelector('.search-card')?.scrollIntoView({ behavior: 'smooth', block: 'start' })
  }
})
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
.page-sub {
  margin: 4px 0 0;
  font-size: 12px;
  color: var(--muted);
}
.head-actions {
  display: flex;
  gap: 8px;
}
.hidden-input {
  display: none;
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
.btn.primary {
  background: var(--accent);
  border-color: transparent;
  color: #fff;
  box-shadow: 0 6px 16px rgba(29, 78, 216, 0.22);
}
.btn.sm { height: 30px; padding: 0 12px; font-size: 12px; border-radius: 8px; }
.btn.danger-ghost { color: var(--danger); border-color: #f3cfcf; }
.detail-actions .btn.danger,
.btn.danger { background: #b91c1c; border-color: #b91c1c; color: #fff; }
.detail-actions .btn.danger:hover,
.btn.danger:hover { background: #991b1b; border-color: #991b1b; }
.btn:disabled { opacity: 0.6; cursor: progress; }
.ico { width: 16px; height: 16px; }

.kpis {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
}
.kpi {
  background: #fff;
  border: 1px solid rgba(20, 32, 51, 0.06);
  border-radius: var(--radius-lg);
  padding: 12px 16px;
  box-shadow: var(--shadow-1);
  min-width: 0;
  position: relative;
  overflow: hidden;
}
.kpi::before {
  content: '';
  position: absolute;
  left: 0;
  top: 0;
  bottom: 0;
  width: 3px;
  background: linear-gradient(180deg, #3b8dff, #1d4ed8);
  opacity: .75;
}
.topic-line { display: flex; gap: 6px; flex-wrap: wrap; margin-top: 3px; }
.topic-dot { font-size: 10px; color: var(--accent); background: var(--accent-soft); padding: 0 6px; border-radius: 5px; line-height: 17px; }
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
  display: grid;
  grid-template-columns: 300px minmax(0, 1fr);
  gap: 16px;
  align-items: start;
}
.card {
  background: #fff;
  border: 1px solid rgba(20, 32, 51, 0.06);
  border-radius: var(--radius-xl);
  box-shadow: var(--shadow-2);
}
.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 14px 16px 10px;
}
.card-head h3 { margin: 0; font-size: 14px; font-weight: 600; }
.count { font-size: 11.5px; color: var(--faint); }

.docs {
  display: flex;
  flex-direction: column;
  overflow: visible;
  position: sticky;
  top: 0;
  align-self: start;
}
.doc-list {
  overflow: visible;
  padding: 0 8px 10px;
}
.doc {
  display: flex;
  gap: 10px;
  width: 100%;
  border: 0;
  background: transparent;
  text-align: left;
  padding: 9px 8px;
  border-radius: 10px;
  cursor: pointer;
}
.doc:hover { background: rgba(77, 157, 255, .12); }
.doc.active { background: var(--accent-soft); box-shadow: inset 2px 0 0 var(--accent); }
.doc-ic {
  width: 30px;
  height: 30px;
  border-radius: 9px;
  display: grid;
  place-items: center;
  background: var(--info-soft);
  color: var(--info);
  flex: none;
}
.doc-ic.pdf { background: var(--danger-soft); color: var(--danger); }
.doc-ic.docx { background: var(--accent-soft); color: var(--accent); }
.doc-ic.md, .doc-ic.txt { background: var(--success-soft); color: var(--success); }
.doc-ic svg { width: 16px; height: 16px; }
.doc-body { min-width: 0; flex: 1; }
.doc-title {
  display: block;
  font-size: 12.5px;
  font-weight: 600;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.doc-meta {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-top: 4px;
  flex-wrap: wrap;
}
.doc-meta .muted { font-size: 10.5px; color: var(--faint); }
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
.chip.danger { color: var(--danger); background: var(--danger-soft); }
.chip.info { color: var(--info); background: var(--info-soft); }
.chip.accent { color: var(--accent); background: var(--accent-soft); }
.chip.cat { color: #1f3e66; background: #e8f1ff; }

.main {
  display: flex;
  flex-direction: column;
  gap: 16px;
  min-height: 0;
}
.search-card { flex: none; padding: 14px 16px; }
.search-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}
.search-head h3 { margin: 0; font-size: 14px; font-weight: 600; }
.search-row {
  display: flex;
  gap: 8px;
  margin-top: 10px;
}
.search {
  flex: 1;
  height: 36px;
  border: 1px solid var(--line);
  border-radius: 9px;
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 0 10px;
  background: rgba(255, 255, 255, .06);
}
.search svg { width: 15px; height: 15px; color: var(--faint); flex: none; }
.search input {
  flex: 1;
  min-width: 0;
  border: 0;
  outline: 0;
  background: transparent;
  font-size: 12.5px;
  color: var(--ink);
}
.hits { margin-top: 12px; display: flex; flex-direction: column; gap: 8px; }
.hit {
  border: 1px solid var(--line-soft);
  border-radius: 10px;
  padding: 9px 11px;
  background: rgba(255, 255, 255, .06);
}
.hit-top { display: flex; align-items: center; gap: 8px; }
.hit-article {
  font-size: 10.5px;
  font-weight: 600;
  color: var(--accent);
  background: var(--accent-soft);
  border-radius: 5px;
  padding: 1px 6px;
}
.hit-doc { font-size: 11.5px; color: var(--ink-2); font-weight: 500; }
.hit-score { margin-left: auto; font-size: 10.5px; color: var(--faint); }
.hit-snippet { margin: 6px 0 0; font-size: 11.5px; line-height: 1.65; color: var(--muted); white-space: pre-wrap; word-break: break-word; }
.hit-foot {
  margin-top: 6px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 10.5px;
  color: var(--faint);
}
.link {
  border: 0;
  background: transparent;
  color: var(--accent);
  font-size: 11px;
  cursor: pointer;
}

.detail {
  display: flex;
  flex-direction: column;
  padding: 14px 16px 10px;
  overflow: visible;
}
.detail-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 10px;
  padding-bottom: 10px;
  border-bottom: 1px solid var(--line-soft);
}
.detail-head h3 { margin: 0; font-size: 15px; font-weight: 600; }
.detail-meta {
  margin-top: 6px;
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  font-size: 11px;
  color: var(--muted);
}
.detail-meta .sep { width: 1px; height: 10px; background: var(--line); }
.detail-actions { display: flex; gap: 6px; }
.error-line {
  margin-top: 10px;
  font-size: 11.5px;
  color: var(--danger);
  background: var(--danger-soft);
  border-radius: 8px;
  padding: 8px 10px;
}
.chunks {
  overflow: visible;
  padding-top: 10px;
  padding-bottom: 4px;
}
.toc {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
  padding: 9px 0 4px;
  border-bottom: 1px solid var(--line-soft);
}
.toc-label { font-size: 10.5px; color: var(--faint); margin-right: 2px; }
.toc-item {
  border: 1px solid #d7e3f4;
  background: #f6faff;
  color: #1f4c8f;
  font-size: 10.5px;
  border-radius: 6px;
  padding: 2px 7px;
  cursor: pointer;
}
.toc-item:hover { background: #e8f2ff; border-color: #9dc3f7; }
.chunk {
  background: #fbfdff;
  border: 1px solid #e6eef9;
  border-left: 3px solid #cfe0f7;
  border-radius: 10px;
  padding: 10px 12px;
  margin-top: 8px;
  transition: background 0.3s ease, border-color .2s ease;
}
.chunk:hover { border-color: #b8d2f5; background: #f8fbff; }
.chunk.flash { background: #fff8e8; border-color: #f1d28c; }
.chunk-head {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.chunk-article {
  font-size: 11px;
  font-weight: 700;
  color: #1d4ed8;
  background: #e8f1ff;
  border-radius: 6px;
  padding: 2px 8px;
}
.chunk-chapter { font-size: 10.5px; color: var(--muted); }
.chunk-len { margin-left: auto; font-size: 10px; color: var(--faint); }
.chunk-text {
  margin: 7px 0 0;
  font-size: 12.5px;
  line-height: 1.85;
  color: #22324a;
  white-space: pre-wrap;
}
.empty {
  margin: auto;
  padding: 30px 8px;
  text-align: center;
  font-size: 12px;
  color: var(--faint);
}

@media (max-width: 1180px) {
  .board { grid-template-columns: 260px minmax(0, 1fr); }
  .kpis { grid-template-columns: repeat(3, minmax(0, 1fr)); }
}
@media (max-width: 900px) {
  .board { grid-template-columns: 1fr; }
  .docs { position: static; max-height: none; }
  .kpis { grid-template-columns: 1fr; }
}
</style>
