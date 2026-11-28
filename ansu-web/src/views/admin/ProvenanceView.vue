<template>
  <AdminShell active="analytics" :appeal-count="0" :unread-count="0">
    <div class="page-head">
      <div>
        <h1>数据凭证</h1>
        <p class="page-sub">页面上的数字来自哪里、用的哪个规则版本与模型；只读。</p>
      </div>
      <div class="actions">
        <RouterLink class="btn" to="/admin/analytics">返回数据分析</RouterLink>
        <button class="btn" :disabled="loading" @click="load">刷新</button>
      </div>
    </div>

    <div v-if="error" class="state-banner"><span>{{ error }}</span><button class="btn sm" @click="load">重试</button></div>

    <div class="kpis">
      <div v-for="c in countCards" :key="c.key" class="kpi">
        <span>{{ c.label }}</span>
        <b class="num">{{ counts[c.key] ?? 0 }}</b>
      </div>
    </div>

    <div class="grid">
      <section class="card">
        <div class="card-head"><h3>规则与模型</h3><span>生成于 {{ fmt(data.generated_at) }}</span></div>
        <dl class="meta">
          <div><dt>判定规则版本</dt><dd>{{ data.rule_version || '—' }}</dd></div>
          <div><dt>对话模型</dt><dd>{{ data.ai?.chat_model }}</dd></div>
          <div><dt>向量模型</dt><dd>{{ data.ai?.embedding_model }}（512 维）</dd></div>
          <div><dt>重排模型</dt><dd>{{ data.ai?.rerank_model }} · {{ data.ai?.rerank_enabled ? '已启用' : '未启用' }}</dd></div>
        </dl>
        <div class="guards">
          <span v-for="g in data.ai?.guards || []" :key="g">{{ g }}</span>
        </div>
      </section>

      <section class="card">
        <div class="card-head"><h3>数据库迁移</h3><span>最近 8 条</span></div>
        <div class="migrations">
          <div v-for="m in data.migrations || []" :key="m.version" class="mig">
            <span class="ver">V{{ m.version }}</span>
            <span class="desc">{{ m.description }}</span>
            <span class="when">{{ fmt(m.installed_on) }}</span>
          </div>
          <div v-if="(data.migrations || []).length === 0" class="empty">暂无记录</div>
        </div>
      </section>
    </div>

    <section class="card docs">
      <div class="card-head"><h3>规定文档与分块</h3><span>共 {{ counts.regulations ?? 0 }} 份 / {{ counts.chunks ?? 0 }} 块</span></div>
      <div class="table">
        <div class="thead">
          <span>文档</span><span>版本</span><span>状态</span>
          <span class="right">分块</span><span class="right">已向量化</span><span>向量模型</span><span class="right">导入时间</span>
        </div>
        <div v-if="loading && (data.documents || []).length === 0" class="empty">正在加载…</div>
        <div v-else-if="(data.documents || []).length === 0" class="empty">还没有导入规定</div>
        <div v-for="d in data.documents || []" :key="d.title + d.version" class="trow">
          <span class="title" :title="d.title">{{ d.title }}</span>
          <span>{{ d.version }}</span>
          <span><span class="tag" :class="d.status">{{ d.status }}</span></span>
          <span class="right num">{{ d.chunks }}</span>
          <span class="right num" :class="{ warn: d.embedded < d.chunks }">{{ d.embedded }}</span>
          <span class="mono">{{ d.embedding_model || '—' }}</span>
          <span class="right when">{{ fmt(d.created_at) }}</span>
        </div>
      </div>
    </section>

    <p class="note">
      说明：统计数字直接来自数据库；规则版本取自阈值配置；模型名称来自部署配置，不实时探测。
      AI 回答都经过「数字来自输入、引用来自片段」的护栏，失败会回退模板。
    </p>
  </AdminShell>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import AdminShell from '../../components/AdminShell.vue'
import http from '../../api/http'

const data = ref<any>({})
const counts = computed(() => data.value.counts || {})
const loading = ref(true)
const error = ref('')
const countCards = [
  { key: 'alerts', label: '告警' },
  { key: 'appeals', label: '申诉' },
  { key: 'quiz_papers', label: '试卷' },
  { key: 'briefings', label: '简报' },
  { key: 'repairs', label: '报修' },
  { key: 'qa_logs', label: '问答日志' },
  { key: 'regulations', label: '规定文档' },
  { key: 'chunks', label: '规定分块' },
]

function fmt(value?: string) {
  if (!value) return '—'
  const d = new Date(value)
  return Number.isNaN(d.getTime()) ? value : d.toLocaleString('zh-CN', {
    month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit', hour12: false,
  })
}

async function load() {
  loading.value = true
  try {
    const res: any = await http.get('/admin/provenance')
    data.value = res.data || {}
    error.value = ''
  } catch (e: any) {
    error.value = e?.response?.data?.message || '加载失败'
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.page-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 12px; flex-wrap: wrap; }
.page-head h1 { margin: 0; font-size: 24px; line-height: 32px; font-weight: 600; letter-spacing: -0.5px; }
.page-sub { margin: 4px 0 0; font-size: 12.5px; color: var(--muted); }
.actions { display: flex; gap: 8px; }
.btn {
  display: inline-flex; align-items: center; height: 34px; padding: 0 13px; border-radius: 9px;
  background: #fff; color: var(--ink); border: 1px solid var(--line); font-size: 12.5px;
  text-decoration: none; cursor: pointer;
}
.btn.sm { height: 28px; padding: 0 10px; font-size: 11.5px; }
.btn:disabled { opacity: 0.6; cursor: progress; }
.state-banner {
  display: flex; justify-content: space-between; align-items: center; padding: 9px 12px;
  border-radius: 10px; background: var(--danger-soft); color: #8f1111; font-size: 12.5px;
}
.kpis { display: grid; grid-template-columns: repeat(8, minmax(0, 1fr)); gap: 10px; }
.kpi { background: #fff; border: 1px solid var(--line-soft); border-radius: 12px; padding: 10px 12px; }
.kpi span { font-size: 10.5px; color: var(--muted); }
.kpi b { display: block; margin-top: 2px; font-size: 20px; font-weight: 600; }
.grid { display: grid; grid-template-columns: minmax(0, 1.35fr) minmax(0, 1fr); gap: 16px; }
.card { background: #fff; border: 1px solid var(--line-soft); border-radius: 16px; box-shadow: var(--shadow-1); padding: 14px 16px; }
.card-head { display: flex; align-items: center; justify-content: space-between; }
.card-head h3 { margin: 0; font-size: 14px; font-weight: 600; }
.card-head span { font-size: 11px; color: var(--faint); }
.meta { display: grid; grid-template-columns: 1fr 1fr; gap: 10px 18px; margin: 12px 0 0; }
.meta div { min-width: 0; }
.meta dt { font-size: 10.5px; color: var(--faint); }
.meta dd { margin: 2px 0 0; font-size: 12.5px; color: var(--ink-2); }
.guards { display: flex; flex-wrap: wrap; gap: 6px; margin-top: 12px; }
.guards span { font-size: 10px; padding: 2px 7px; border-radius: 4px; background: var(--info-soft); color: var(--info); }
.migrations { margin-top: 10px; display: flex; flex-direction: column; gap: 6px; }
.mig { display: flex; align-items: center; gap: 8px; font-size: 11.5px; }
.ver { font-family: var(--mono); font-size: 10px; color: var(--accent); background: var(--accent-soft); padding: 1px 5px; border-radius: 4px; }
.mig .desc { color: var(--ink-2); overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.mig .when { margin-left: auto; color: var(--faint); font-size: 10px; white-space: nowrap; }
.docs { margin-top: 16px; }
.table { margin-top: 8px; }
.thead, .trow {
  display: grid; grid-template-columns: minmax(0, 1.6fr) 64px 68px 52px 76px 130px 92px;
  gap: 8px; align-items: center; padding: 8px 4px; font-size: 11.5px;
}
.thead { color: var(--faint); font-size: 10.5px; border-bottom: 1px solid var(--line-soft); }
.trow { border-bottom: 1px solid var(--line-soft); }
.trow:last-child { border-bottom: 0; }
.right { justify-self: end; text-align: right; }
.title { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.tag { font-size: 9.5px; padding: 1px 6px; border-radius: 4px; background: var(--info-soft); color: var(--info); }
.tag.ready { background: var(--success-soft); color: var(--success); }
.tag.draft { background: var(--warning-soft); color: var(--warning); }
.warn { color: var(--warning); }
.mono { font-family: var(--mono); font-size: 10px; color: var(--muted); }
.when { font-size: 10px; color: var(--faint); }
.empty { padding: 26px 4px; text-align: center; color: var(--faint); font-size: 12px; }
.note { margin: 14px 0 0; font-size: 10.5px; line-height: 1.7; color: var(--faint); }
@media (max-width: 1200px) {
  .kpis { grid-template-columns: repeat(4, minmax(0, 1fr)); }
  .grid { grid-template-columns: 1fr; }
}
</style>
