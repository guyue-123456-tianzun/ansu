<template>
  <AdminShell active="quizzes" :appeal-count="0" :unread-count="0">
    <div class="page-head">
      <div>
        <h1>出题工作台</h1>
        <p class="page-sub">按规定条款生成 A/B 两套单选题，逐题审核后发布；发布卷会替换学习模块的内置题库。</p>
      </div>
      <div class="gen">
        <select v-model="genForm.courseType" class="select" aria-label="课程类型">
          <option value="resistive">阻性负载</option>
          <option value="overload">总功率</option>
          <option value="safety">漏电与温度</option>
          <option value="general">综合</option>
        </select>
        <select v-model="genForm.mode" class="select" aria-label="生成方式">
          <option value="auto">自动（AI 优先）</option>
          <option value="ai">仅 AI</option>
          <option value="rule">仅规则</option>
        </select>
        <select v-model.number="genForm.count" class="select" aria-label="每卷题目数量">
          <option :value="5">5 题 / 卷</option>
          <option :value="6">6 题 / 卷</option>
          <option :value="8">8 题 / 卷</option>
        </select>
        <button class="btn primary" :disabled="generating" :title="generating ? '正在生成，请勿离开页面' : 'AI 生成通常需要 20–50 秒'" @click="generate">
          <svg class="ico" viewBox="0 0 24 24" fill="none"><path d="M13 2 4.5 13.5H10L9 22l8.5-11.5H12L13 2Z" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" /></svg>
          {{ generating ? '生成中…' : '生成 A/B 卷' }}
        </button>
      </div>
    </div>

    <div class="kpis">
      <div class="kpi">
        <div class="k-label">试卷</div>
        <div class="k-value num">{{ papers.length }}</div>
        <div class="trend">含 {{ draftCount }} 份草稿</div>
      </div>
      <div class="kpi">
        <div class="k-label">待审核题目</div>
        <div class="k-value num">{{ pendingQuestions }}</div>
        <div class="trend">草稿卷里未通过的题</div>
      </div>
      <div class="kpi ok">
        <div class="k-label">已发布卷</div>
        <div class="k-value num">{{ publishedCount }}</div>
        <div class="trend">学习模块优先使用</div>
      </div>
    </div>

    <div v-if="error" class="state-banner" role="alert">
      <span>{{ error }}</span>
      <button class="btn sm" @click="load">重试</button>
    </div>

    <div class="board">
      <!-- 左：试卷列表 -->
      <aside class="card papers">
        <div class="card-head">
          <h3>试卷</h3>
          <span class="count">{{ papers.length }} 份</span>
        </div>
        <div class="paper-filter" role="group" aria-label="试卷筛选">
          <button
            v-for="f in filters"
            :key="f.key"
            :aria-pressed="filter === f.key"
            :class="{ on: filter === f.key }"
            @click="setFilter(f.key)"
          >{{ f.label }}<i>{{ f.count }}</i></button>
        </div>
        <div v-if="loading && papers.length === 0" class="empty">正在加载…</div>
        <div v-else-if="papers.length === 0" class="empty">还没有试卷，先点右上角生成</div>
        <div v-else-if="visiblePapers.length === 0" class="empty">该分组下没有试卷</div>
        <div class="paper-list">
          <button
            v-for="p in visiblePapers"
            :key="p.id"
            class="paper"
            :class="{ active: selectedId === p.id }"
            :aria-current="selectedId === p.id ? 'true' : undefined"
            @click="selectPaper(p.id)"
          >
            <span class="paper-body">
              <span class="paper-title">{{ p.course_label }} · {{ p.variant }} 卷</span>
              <span class="paper-meta">
                <span class="chip" :class="paperStatusClass(p.status)">{{ paperStatusText(p.status) }}</span>
                <span class="muted">{{ p.approved }}/{{ p.total }} 已审</span>
                <span class="muted">#{{ p.id }}</span>
              </span>
            </span>
          </button>
        </div>
      </aside>

      <!-- 右：题目审核 -->
      <section class="card detail">
        <template v-if="detail">
          <div class="detail-head">
            <div>
              <h3>{{ detail.title }}</h3>
              <div class="meta">
                <span class="chip" :class="paperStatusClass(detail.status)">{{ paperStatusText(detail.status) }}</span>
                <span>{{ detail.model === 'rule-template' ? '规则生成' : `AI 生成 · ${detail.model}` }}</span>
                <span class="sep" />
                <span>{{ approvedCount }}/{{ detail.questions.length }} 已通过</span>
                <span class="sep" />
                <span>{{ detail.created_at?.slice(0, 16).replace('T', ' ') }}</span>
              </div>
            </div>
            <div class="actions">
              <button
                v-if="detail.status === 'draft' && approvedCount < detail.questions.length"
                class="btn sm"
                :disabled="busy"
                @click="approveAll"
              >全部通过（{{ detail.questions.length - approvedCount }}）</button>
              <button
                v-if="detail.status === 'draft'"
                class="btn primary sm"
                :disabled="busy || approvedCount < detail.questions.length"
                :title="approvedCount < detail.questions.length ? `还有 ${detail.questions.length - approvedCount} 题未通过` : '发布后学习模块优先使用'"
                @click="publish"
              >{{ approvedCount < detail.questions.length ? '发布（未审核完）' : '发布' }}</button>
              <button v-if="detail.status === 'published'" class="btn sm danger-ghost" :disabled="busy" @click="retire">
                退役
              </button>
            </div>
          </div>

          <div class="questions">
            <div v-for="q in detail.questions" :key="q.id" class="q-card" :class="q.validation_status">
              <div class="q-top">
                <span class="q-no">Q{{ q.question_no }}</span>
                <span class="q-topic">{{ q.topic || '综合' }}</span>
                <span class="q-diff">{{ diffText(q.difficulty) }}</span>
                <span class="q-status" :class="qStatusClass(q.validation_status)">{{ qStatusText(q.validation_status) }}</span>
              </div>

              <template v-if="editingId === q.id">
                <textarea v-model="editForm.stem" class="edit-stem" rows="2" />
                <div class="edit-options">
                  <label v-for="(opt, i) in editForm.options" :key="i" class="edit-opt">
                    <input v-model="editForm.answerIndex" type="radio" :value="i" />
                    <span class="opt-letter">{{ String.fromCharCode(65 + i) }}</span>
                    <input v-model="editForm.options[i]" class="opt-input" />
                  </label>
                </div>
                <input v-model="editForm.explanation" class="edit-exp" placeholder="解析（可选）" />
                <div class="edit-actions">
                  <button class="btn sm" @click="cancelEdit">取消</button>
                  <button class="btn sm primary" :disabled="busy" @click="saveEdit(q)">保存（转待审）</button>
                </div>
              </template>

              <template v-else>
                <p class="q-stem">{{ q.stem }}</p>
                <div class="options">
                  <div
                    v-for="(opt, i) in q.options"
                    :key="i"
                    class="opt"
                    :class="{ correct: i === q.answer_index }"
                  >
                    <span class="opt-letter">{{ String.fromCharCode(65 + i) }}</span>
                    <span class="opt-text">{{ opt }}</span>
                    <span v-if="i === q.answer_index" class="opt-flag">正确</span>
                  </div>
                </div>
                <p v-if="q.explanation" class="q-exp">{{ q.explanation }}</p>
                <blockquote v-if="q.source_quote" class="q-quote">依据原文：{{ q.source_quote }}</blockquote>
                <div v-if="q.flags && q.flags.length" class="q-flags">
                  <span v-for="f in q.flags" :key="f">{{ f }}</span>
                </div>
                <div class="q-actions">
                  <button class="btn sm" @click="startEdit(q)">编辑</button>
                  <button class="btn sm danger-ghost" :disabled="busy" @click="review(q, 'rejected')">驳回</button>
                  <button class="btn sm primary" :disabled="busy || q.validation_status === 'approved'" @click="review(q, 'approved')">
                    {{ q.validation_status === 'approved' ? '已通过' : '通过' }}
                  </button>
                </div>
              </template>
            </div>
          </div>
        </template>
        <div v-else class="empty">从左侧选择一份试卷查看题目</div>
      </section>
    </div>
  </AdminShell>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import AdminShell from '../../components/AdminShell.vue'
import { ElMessage, ElMessageBox } from '../../utils/feedback'
import http from '../../api/http'

const papers = ref<any[]>([])
const detail = ref<any>(null)
const selectedId = ref<number | null>(null)
const loading = ref(true)
const generating = ref(false)
const busy = ref(false)
const error = ref('')
const genForm = ref({ courseType: 'resistive', count: 5, mode: 'auto' })
const filter = ref<'all' | 'draft' | 'published'>('all')

const editingId = ref<number | null>(null)
const editForm = ref({ stem: '', options: ['', '', '', ''], answerIndex: 0, explanation: '' })

const draftCount = computed(() => papers.value.filter((p) => p.status === 'draft').length)
const publishedCount = computed(() => papers.value.filter((p) => p.status === 'published').length)
const pendingQuestions = computed(() =>
  papers.value.filter((p) => p.status === 'draft').reduce((sum, p) => sum + (p.total - p.approved), 0))
const filters = computed(() => [
  { key: 'all' as const, label: '全部', count: papers.value.length },
  { key: 'draft' as const, label: '草稿', count: draftCount.value },
  { key: 'published' as const, label: '已发布', count: publishedCount.value },
])
const visiblePapers = computed(() => {
  if (filter.value === 'all') return papers.value
  return papers.value.filter((p) => p.status === filter.value)
})
const approvedCount = computed(() =>
  detail.value ? detail.value.questions.filter((q: any) => q.validation_status === 'approved').length : 0)

function paperStatusText(s: string) {
  return s === 'published' ? '已发布' : s === 'retired' ? '已退役' : '草稿'
}
function paperStatusClass(s: string) {
  return s === 'published' ? 'ok' : s === 'retired' ? 'info' : 'warn'
}
function qStatusText(s: string) {
  const map: Record<string, string> = { approved: '已通过', passed: '自动通过·待人工', pending: '待审核', failed: '已驳回' }
  return map[s] || s
}
function qStatusClass(s: string) {
  if (s === 'approved') return 'ok'
  if (s === 'failed') return 'danger'
  if (s === 'passed') return 'accent'
  return 'warn'
}
function diffText(d: string) {
  return d === 'easy' ? '简单' : d === 'hard' ? '困难' : '中等'
}

async function load() {
  loading.value = true
  try {
    const res: any = await http.get('/admin/quizzes')
    papers.value = res.data || []
    error.value = ''
    if (!selectedId.value && papers.value.length) {
      await selectPaper(papers.value[0].id)
    } else if (selectedId.value && !papers.value.some((p) => p.id === selectedId.value)) {
      selectedId.value = null
      detail.value = null
    }
  } catch (e: any) {
    error.value = e?.response?.data?.message || '加载失败，请检查后端是否启动'
  } finally {
    loading.value = false
  }
}

function setFilter(key: 'all' | 'draft' | 'published') {
  filter.value = key
  if (!visiblePapers.value.some((p) => p.id === selectedId.value)) {
    const first = visiblePapers.value[0]
    if (first) {
      selectPaper(first.id, true)
    }
  }
}

async function selectPaper(id: number, force = false) {
  if (!force && editingId.value !== null && id !== selectedId.value) {
    try {
      await ElMessageBox.confirm('当前题目有未保存的修改，切换试卷会丢失。', '未保存的修改', {
        confirmButtonText: '放弃并切换',
        cancelButtonText: '继续编辑',
      })
    } catch {
      return
    }
    editingId.value = null
  }
  selectedId.value = id
  editingId.value = null
  try {
    const res: any = await http.get(`/admin/quizzes/${id}`)
    detail.value = res.data
  } catch (e: any) {
    ElMessage.error(e?.response?.data?.message || '加载试卷失败')
  }
}

async function generate() {
  generating.value = true
  try {
    const res: any = await http.post('/admin/quizzes/generate', genForm.value)
    const engine = res.data.generator === 'rule-template' ? '规则生成' : `AI 生成（${res.data.generator}）`
    const reason = res.data.fallback_reason ? `；${res.data.fallback_reason}` : ''
    ElMessage.success(`已生成 ${genForm.value.count * 2} 道题（${engine}）${reason}`)
    await load()
    await selectPaper(res.data.paper_a_id)
  } catch (e: any) {
    ElMessage.error(e?.response?.data?.message || '生成失败')
  } finally {
    generating.value = false
  }
}

function startEdit(q: any) {
  editingId.value = q.id
  editForm.value = {
    stem: q.stem,
    options: [...q.options],
    answerIndex: q.answer_index,
    explanation: q.explanation || '',
  }
}
function cancelEdit() {
  editingId.value = null
}

async function saveEdit(q: any) {
  if (editForm.value.options.some((o) => !o.trim())) {
    ElMessage.warning('选项不能为空')
    return
  }
  busy.value = true
  try {
    await http.patch(`/admin/quizzes/questions/${q.id}`, {
      stem: editForm.value.stem,
      options: editForm.value.options,
      answerIndex: editForm.value.answerIndex,
      explanation: editForm.value.explanation,
    })
    ElMessage.success('已保存，需重新审核')
    editingId.value = null
    await selectPaper(selectedId.value as number)
    await load()
  } catch (e: any) {
    ElMessage.error(e?.response?.data?.message || '保存失败')
  } finally {
    busy.value = false
  }
}

async function review(q: any, action: 'approved' | 'rejected') {
  let note = ''
  if (action === 'rejected') {
    try {
      const { value } = await ElMessageBox.prompt('请填写驳回原因，会记录在题目上', '驳回题目', {
        inputPlaceholder: '例如：题干表述不清 / 答案与原文不符',
        inputValidator: (v) => (v && v.trim().length >= 2 ? true : '至少 2 个字'),
      })
      note = value.trim()
    } catch {
      return
    }
  }
  busy.value = true
  try {
    await http.post(`/admin/quizzes/questions/${q.id}/review`, { action, note })
    ElMessage.success(action === 'approved' ? '已通过' : '已驳回')
    await selectPaper(selectedId.value as number)
    await load()
  } catch (e: any) {
    ElMessage.error(e?.response?.data?.message || '操作失败')
  } finally {
    busy.value = false
  }
}

async function approveAll() {
  const remaining = detail.value.questions.filter((q: any) => q.validation_status !== 'approved')
  if (!remaining.length) return
  try {
    await ElMessageBox.confirm(
      `将把剩余 ${remaining.length} 道题标记为通过，建议先逐题浏览。确定吗？`,
      '批量通过',
      { confirmButtonText: '全部通过', cancelButtonText: '再看看' },
    )
  } catch {
    return
  }
  busy.value = true
  let done = 0
  try {
    for (const q of remaining) {
      await http.post(`/admin/quizzes/questions/${q.id}/review`, { action: 'approved', note: '' })
      done++
    }
    ElMessage.success(`已通过 ${done} 道题`)
    await selectPaper(selectedId.value as number, true)
    await load()
  } catch (e: any) {
    ElMessage.error(e?.response?.data?.message || `已通过 ${done} 道，剩余失败`)
  } finally {
    busy.value = false
  }
}

async function publish() {
  if (approvedCount.value < detail.value.questions.length) {
    ElMessage.warning(`还有 ${detail.value.questions.length - approvedCount.value} 题未通过审核`)
    return
  }
  try {
    await ElMessageBox.confirm(
      '发布后学习模块会优先使用这份卷子，内置题库将被替换。确定发布？',
      '发布试卷',
      { confirmButtonText: '发布', cancelButtonText: '取消' },
    )
  } catch {
    return
  }
  busy.value = true
  try {
    await http.post(`/admin/quizzes/${selectedId.value}/publish`)
    ElMessage.success('已发布：学习模块将使用这份卷子')
    await load()
    await selectPaper(selectedId.value as number)
  } catch (e: any) {
    ElMessage.error(e?.response?.data?.message || '发布失败')
  } finally {
    busy.value = false
  }
}

async function retire() {
  try {
    await ElMessageBox.confirm('退役后学习模块会回退到内置题库，确定吗？', '退役试卷', {
      confirmButtonText: '退役',
      cancelButtonText: '取消',
    })
  } catch {
    return
  }
  busy.value = true
  try {
    await http.post(`/admin/quizzes/${selectedId.value}/retire`)
    ElMessage.success('已退役')
    await load()
    await selectPaper(selectedId.value as number)
  } catch (e: any) {
    ElMessage.error(e?.response?.data?.message || '退役失败')
  } finally {
    busy.value = false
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
.page-sub {
  margin: 4px 0 0;
  font-size: 12.5px;
  color: var(--muted);
  max-width: 680px;
}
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
.btn.primary {
  background: var(--accent);
  border-color: transparent;
  color: #fff;
  box-shadow: 0 6px 16px rgba(29, 78, 216, 0.22);
}
.btn.sm { height: 30px; padding: 0 12px; font-size: 12px; border-radius: 8px; }
.btn.danger-ghost { color: var(--danger); border-color: #f3cfcf; }
.btn:disabled { opacity: 0.6; cursor: progress; }
.ico { width: 16px; height: 16px; }

.kpis { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 12px; }
.kpi {
  background: #fff;
  border: 1px solid rgba(20, 32, 51, 0.06);
  border-radius: var(--radius-lg);
  padding: 12px 16px;
  box-shadow: var(--shadow-1);
}
.kpi.ok .k-value { color: var(--success); }
.k-label { font-size: 12px; color: var(--muted); }
.k-value {
  margin-top: 4px;
  font-size: 24px;
  line-height: 32px;
  font-weight: 600;
  letter-spacing: -0.4px;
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
.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 14px 16px 10px;
}
.card-head h3 { margin: 0; font-size: 14px; font-weight: 600; }
.count { font-size: 11.5px; color: var(--faint); }
.papers { display: flex; flex-direction: column; min-height: 0; overflow: hidden; }
.paper-list { flex: 1; overflow-y: auto; padding: 0 8px 10px; }
.paper {
  width: 100%;
  border: 0;
  background: transparent;
  text-align: left;
  padding: 9px 8px;
  border-radius: 10px;
  cursor: pointer;
}
.paper:hover { background: #f8fafc; }
.paper:focus-visible,
.btn:focus-visible,
.select:focus-visible {
  outline: 2px solid var(--accent);
  outline-offset: 2px;
}
.paper-filter {
  display: flex;
  gap: 6px;
  padding: 0 12px 8px;
  flex-wrap: wrap;
}
.paper-filter button {
  height: 26px;
  padding: 0 9px;
  border-radius: 999px;
  border: 1px solid var(--line);
  background: #fff;
  color: var(--muted);
  font-size: 10.5px;
  cursor: pointer;
}
.paper-filter button.on {
  background: var(--accent-soft);
  border-color: var(--accent);
  color: var(--accent);
}
.paper-filter i {
  font-style: normal;
  margin-left: 4px;
}
.paper-filter button:focus-visible {
  outline: 2px solid var(--accent);
  outline-offset: 2px;
}
.paper.active { background: var(--accent-soft); box-shadow: inset 2px 0 0 var(--accent); }
.paper-title { display: block; font-size: 12.5px; font-weight: 600; }
.paper-meta { display: flex; align-items: center; gap: 6px; margin-top: 4px; flex-wrap: wrap; }
.paper-meta .muted { font-size: 10.5px; color: var(--faint); }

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
.chip.info { color: var(--info); background: var(--info-soft); }
.chip.accent { color: var(--accent); background: var(--accent-soft); }
.chip.danger { color: var(--danger); background: var(--danger-soft); }

.detail { display: flex; flex-direction: column; min-height: 0; padding: 14px 16px 6px; overflow: hidden; }
.detail-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 10px;
  padding-bottom: 10px;
  border-bottom: 1px solid var(--line-soft);
}
.detail-head h3 { margin: 0; font-size: 15px; font-weight: 600; }
.meta { margin-top: 6px; display: flex; align-items: center; gap: 8px; flex-wrap: wrap; font-size: 11px; color: var(--muted); }
.meta .sep { width: 1px; height: 10px; background: var(--line); }
.actions { display: flex; gap: 6px; }
.questions { flex: 1; overflow-y: auto; padding: 10px 2px 10px 0; display: flex; flex-direction: column; gap: 10px; }
.q-card {
  border: 1px solid var(--line-soft);
  border-radius: 12px;
  padding: 12px;
  background: #fff;
}
.q-card.approved { background: #fbfefc; border-color: #d8ecdf; }
.q-card.failed { background: #fffbfb; border-color: #f3cfcf; }
.q-top { display: flex; align-items: center; gap: 8px; }
.q-no {
  font-size: 10.5px;
  font-weight: 700;
  color: var(--accent);
  background: var(--accent-soft);
  border-radius: 5px;
  padding: 1px 6px;
}
.q-topic { font-size: 10.5px; color: var(--muted); }
.q-diff { font-size: 10px; color: var(--faint); }
.q-status { margin-left: auto; font-size: 10px; font-weight: 500; padding: 1px 6px; border-radius: 5px; }
.q-status.ok { color: var(--success); background: var(--success-soft); }
.q-status.warn { color: var(--warning); background: var(--warning-soft); }
.q-status.accent { color: var(--accent); background: var(--accent-soft); }
.q-status.danger { color: var(--danger); background: var(--danger-soft); }
.q-stem { margin: 8px 0 0; font-size: 13px; font-weight: 600; line-height: 1.6; color: var(--ink); }
.options { margin-top: 8px; display: grid; grid-template-columns: 1fr 1fr; gap: 6px; }
.opt {
  display: flex;
  align-items: center;
  gap: 7px;
  border: 1px solid var(--line-soft);
  border-radius: 8px;
  padding: 6px 9px;
  font-size: 11.5px;
  color: var(--ink-2);
  min-width: 0;
}
.opt.correct { border-color: rgba(74, 222, 128, .35); background: rgba(74, 222, 128, .14); color: #d7fbe4; }
.opt-letter {
  background: rgba(255, 255, 255, .08);
  color: var(--ink-2);
  width: 18px;
  height: 18px;
  border-radius: 5px;
  display: grid;
  place-items: center;
  font-size: 10px;
  font-weight: 600;
  flex: none;
}
.opt.correct .opt-letter { background: rgba(74, 222, 128, .22); color: #a7f3c6; }
.opt-text { flex: 1; min-width: 0; }
.opt-flag { font-size: 9.5px; color: var(--success); flex: none; }
.q-exp { margin: 8px 0 0; font-size: 11px; line-height: 1.6; color: var(--muted); }
.q-quote {
  margin: 6px 0 0;
  padding: 7px 10px;
  border-left: 2px solid var(--accent);
  background: #f8fafc;
  border-radius: 0 6px 6px 0;
  font-size: 10.5px;
  line-height: 1.6;
  color: var(--muted);
}
.q-flags { margin-top: 6px; display: flex; gap: 6px; flex-wrap: wrap; }
.q-flags span {
  font-size: 10px;
  color: var(--warning);
  background: var(--warning-soft);
  border-radius: 5px;
  padding: 1px 6px;
}
.q-actions { margin-top: 10px; display: flex; justify-content: flex-end; gap: 6px; }

.edit-stem {
  margin-top: 8px;
  width: 100%;
  border: 1px solid var(--line);
  border-radius: 8px;
  padding: 8px 10px;
  font-size: 12.5px;
  line-height: 1.6;
  resize: vertical;
  outline: 0;
}
.edit-options { margin-top: 6px; display: grid; grid-template-columns: 1fr 1fr; gap: 6px; }
.edit-opt { display: flex; align-items: center; gap: 6px; }
.edit-opt input[type='radio'] { accent-color: var(--accent); }
.opt-input {
  flex: 1;
  min-width: 0;
  height: 30px;
  border: 1px solid var(--line);
  border-radius: 7px;
  padding: 0 8px;
  font-size: 11.5px;
  outline: 0;
}
.edit-exp {
  margin-top: 6px;
  width: 100%;
  height: 30px;
  border: 1px solid var(--line);
  border-radius: 7px;
  padding: 0 8px;
  font-size: 11.5px;
  outline: 0;
}
.edit-actions { margin-top: 8px; display: flex; justify-content: flex-end; gap: 6px; }
.empty { margin: auto; padding: 30px 8px; text-align: center; font-size: 12px; color: var(--faint); }

@media (max-width: 1180px) {
  .board { grid-template-columns: 240px minmax(0, 1fr); }
  .options, .edit-options { grid-template-columns: 1fr; }
}
@media (max-width: 900px) {
  .board { grid-template-columns: 1fr; }
  .papers { max-height: 240px; }
  .kpis { grid-template-columns: 1fr; }
}
</style>
