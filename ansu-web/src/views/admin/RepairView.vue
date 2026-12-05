<template>
  <AdminShell active="repairs" :appeal-count="0" :unread-count="0">
    <div class="page-head">
      <div>
        <h1>报修工单</h1>
        <p class="page-sub">学生提交的插座、跳闸、发热等问题，接单 → 处理中 → 完成，学生评价后关闭。</p>
      </div>
      <button class="btn" :disabled="loading" @click="load">刷新</button>
    </div>

    <div class="kpis">
      <div class="kpi warn">
        <div class="k-label">待接单</div>
        <div class="k-value num">{{ stats.open ?? 0 }}</div>
        <div class="trend">需要尽快响应</div>
      </div>
      <div class="kpi">
        <div class="k-label">处理中</div>
        <div class="k-value num">{{ stats.doing ?? 0 }}</div>
        <div class="trend">已接单或到场</div>
      </div>
      <div class="kpi ok">
        <div class="k-label">已完成</div>
        <div class="k-value num">{{ stats.done ?? 0 }}</div>
        <div class="trend">含已评价关闭</div>
      </div>
      <div class="kpi">
        <div class="k-label">平均处理时长</div>
        <div class="k-value num">{{ stats.avg_minutes ?? 0 }}<small> 分钟</small></div>
        <div class="trend">评分 {{ stats.avg_rating ?? 0 }} / 5</div>
      </div>
    </div>

    <div v-if="error" class="state-banner" role="alert">
      <span>{{ error }}</span>
      <button class="btn sm" @click="load">重试</button>
    </div>

    <section class="card">
      <div class="tabs">
        <button v-for="t in tabs" :key="t.key" :class="{ on: tab === t.key }" @click="tab = t.key">
          {{ t.label }}
        </button>
      </div>
      <div class="table">
        <div class="thead">
          <span>宿舍</span><span>学生</span><span>类别</span><span>描述</span><span>状态</span><span>处理人</span><span class="right">时间 / 操作</span>
        </div>
        <div v-if="loading && list.length === 0" class="empty">正在加载…</div>
        <div v-else-if="visible.length === 0" class="empty">没有符合条件的工单</div>
        <div v-for="t in visible" :key="t.id" class="trow">
          <span class="room num">{{ t.room_no }}</span>
          <span class="stu">{{ studentLabel(t) }}</span>
          <span class="cat">{{ categoryText(t.category) }}</span>
          <span class="desc-cell">
            <img v-if="t.photo_url" class="thumb" :src="t.photo_url" alt="报修照片" @click.stop="viewPhoto(t.photo_url)" />
            <span class="desc" :title="t.description">{{ t.description }}</span>
          </span>
          <span><span class="status" :class="t.status">{{ statusText(t.status) }}</span></span>
          <span class="assignee">{{ t.assignee || '—' }}</span>
          <span class="right actions">
            <span class="when">{{ formatTime(t.created_at) }}</span>
            <button v-if="t.status === 'open'" class="btn xs" :disabled="busy === t.id" @click="act(t, 'dispatch')">立即派单</button>
            <button v-if="t.status === 'open'" class="btn xs primary" :disabled="busy === t.id" @click="act(t, 'accept')">接单</button>
            <button v-else-if="t.status === 'accepted'" class="btn xs" :disabled="busy === t.id" @click="act(t, 'start')">开始处理</button>
            <button v-else-if="t.status === 'processing'" class="btn xs ok" :disabled="busy === t.id" @click="act(t, 'done')">完成</button>
            <span v-else-if="t.status === 'done'" class="hint">待学生评价</span>
            <span v-else class="hint">{{ t.rating ? `${t.rating} 星` : '已关闭' }}</span>
          </span>
        </div>
      </div>
    </section>
  </AdminShell>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import AdminShell from '../../components/AdminShell.vue'
import { ElMessage } from '../../utils/feedback'
import http from '../../api/http'

const list = ref<any[]>([])
const stats = ref<any>({})
const loading = ref(true)
const busy = ref<number | null>(null)
const error = ref('')
const tab = ref<'all' | 'open' | 'doing' | 'done'>('all')

const tabs = [
  { key: 'all' as const, label: '全部' },
  { key: 'open' as const, label: '待接单' },
  { key: 'doing' as const, label: '处理中' },
  { key: 'done' as const, label: '已完成' },
]

const visible = computed(() => {
  if (tab.value === 'all') return list.value
  if (tab.value === 'open') return list.value.filter((t) => t.status === 'open')
  if (tab.value === 'doing') return list.value.filter((t) => ['accepted', 'processing'].includes(t.status))
  return list.value.filter((t) => ['done', 'closed'].includes(t.status))
})

function studentLabel(t: any) {
  const name = String(t.student_name || '学生')
  return t.room_no && name.includes(t.room_no) ? '学生' : name
}
function viewPhoto(url: string) {
  window.open(url, '_blank', 'noopener')
}

function categoryText(c: string) {
  return ({ socket: '插座', trip: '跳闸', heat: '发热', other: '其他' } as Record<string, string>)[c] || '其他'
}
function statusText(s: string) {
  return ({
    open: '待接单', accepted: '已接单', processing: '处理中', done: '待评价', closed: '已完成',
  } as Record<string, string>)[s] || s
}
function formatTime(value?: string) {
  if (!value) return ''
  const d = new Date(value)
  return Number.isNaN(d.getTime()) ? '' : d.toLocaleString('zh-CN', {
    month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit', hour12: false,
  })
}

async function load() {
  loading.value = true
  try {
    const [listRes, statsRes]: any[] = await Promise.all([
      http.get('/manager/repairs'),
      http.get('/manager/repairs/stats'),
    ])
    list.value = listRes.data || []
    stats.value = statsRes.data || {}
    error.value = ''
  } catch (e: any) {
    error.value = e?.response?.data?.message || '加载失败，请检查后端是否启动'
  } finally {
    loading.value = false
  }
}

async function act(t: any, action: 'dispatch' | 'accept' | 'start' | 'done') {
  busy.value = t.id
  try {
    const body = action === 'done' ? { note: '现场已处理完毕，请学生确认。' } : undefined
    await http.post(`/manager/repairs/${t.id}/${action}`, body)
    ElMessage.success(
      action === 'dispatch' ? '已自动派单'
        : action === 'accept' ? '已接单'
          : action === 'start' ? '已开始处理' : '已完成，等待学生评价',
    )
    await load()
  } catch (e: any) {
    ElMessage.error(e?.response?.data?.message || '操作失败')
  } finally {
    busy.value = null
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
.page-sub { margin: 4px 0 0; font-size: 12.5px; color: var(--muted); }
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
  justify-content: center;
  cursor: pointer;
  box-shadow: var(--shadow-1);
  white-space: nowrap;
}
.btn:hover { border-color: #c6d3e2; }
.btn.primary { background: var(--accent); border-color: transparent; color: #fff; }
.btn.ok { background: var(--success); border-color: transparent; color: #fff; }
.btn.sm { height: 30px; padding: 0 12px; font-size: 12px; border-radius: 8px; }
.btn.xs { height: 26px; padding: 0 10px; font-size: 11px; border-radius: 7px; box-shadow: none; }
.btn:disabled { opacity: 0.65; cursor: progress; }

.kpis { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 12px; }
.kpi {
  background: #fff;
  border: 1px solid rgba(20, 32, 51, 0.06);
  border-radius: var(--radius-lg);
  padding: 12px 16px;
  box-shadow: var(--shadow-1);
}
.k-label { font-size: 12px; color: var(--muted); }
.k-value {
  margin-top: 4px;
  font-size: 24px;
  line-height: 32px;
  font-weight: 600;
  letter-spacing: -0.4px;
}
.k-value small { font-size: 13px; font-weight: 500; color: var(--faint); }
.trend { font-size: 11px; color: var(--faint); }
.kpi.warn .k-value { color: var(--warning); }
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

.card {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  background: #fff;
  border: 1px solid rgba(20, 32, 51, 0.06);
  border-radius: var(--radius-xl);
  box-shadow: var(--shadow-2);
  overflow: hidden;
}
.tabs {
  display: flex;
  gap: 6px;
  padding: 12px 14px 8px;
  flex-wrap: wrap;
}
.tabs button {
  height: 30px;
  padding: 0 12px;
  border-radius: 8px;
  border: 0;
  background: transparent;
  color: var(--muted);
  font-size: 12.5px;
  cursor: pointer;
}
.tabs button.on { background: var(--accent-soft); color: var(--accent); font-weight: 600; }
.table { flex: 1; overflow-y: auto; padding: 0 8px 10px; }
.thead, .trow {
  display: grid;
  grid-template-columns: 64px 92px 58px minmax(0, 1fr) 76px 88px 210px;
  gap: 8px;
  align-items: center;
  padding: 9px 10px;
  font-size: 11.5px;
}
.thead {
  color: var(--faint);
  font-size: 10.5px;
  border-bottom: 1px solid var(--line-soft);
  position: sticky;
  top: 0;
  background: #fff;
  z-index: 1;
}
.trow { border-bottom: 1px solid var(--line-soft); }
.trow:hover { background: #fbfdff; }
.right { justify-self: end; text-align: right; }
.room { font-weight: 600; font-size: 12.5px; }
.stu { color: var(--ink-2); }
.cat {
  font-size: 10.5px;
  color: var(--accent);
  background: var(--accent-soft);
  border-radius: 5px;
  padding: 1px 6px;
  justify-self: start;
}
.desc-cell { display: flex; align-items: center; gap: 8px; min-width: 0; }
.thumb { width: 28px; height: 28px; flex: none; object-fit: cover; border-radius: 6px; border: 1px solid var(--line-soft); cursor: zoom-in; }
.desc {
  color: var(--muted);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.status {
  font-size: 10px;
  font-weight: 500;
  padding: 1px 6px;
  border-radius: 5px;
  color: var(--warning);
  background: var(--warning-soft);
  white-space: nowrap;
}
.status.accepted, .status.processing { color: var(--accent); background: var(--accent-soft); }
.status.done { color: var(--success); background: var(--success-soft); }
.status.closed { color: var(--info); background: var(--info-soft); }
.assignee { color: var(--ink-2); }
.actions { display: flex; align-items: center; justify-content: flex-end; gap: 8px; }
.when { font-size: 10.5px; color: var(--faint); }
.hint { font-size: 10.5px; color: var(--faint); }
.empty { padding: 40px 8px; text-align: center; font-size: 12px; color: var(--faint); }

@media (max-width: 1180px) {
  .thead, .trow { grid-template-columns: 56px 80px 54px minmax(0, 1fr) 70px 76px 180px; }
  .kpis { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
@media (max-width: 860px) {
  .thead { display: none; }
  .trow {
    grid-template-columns: 56px minmax(0, 1fr) 80px;
    grid-template-areas:
      'room stu status'
      'cat desc desc'
      'when assignee actions';
    row-gap: 5px;
  }
  .room { grid-area: room; }
  .stu { grid-area: stu; }
  .cat { grid-area: cat; }
  .desc-cell { display: flex; align-items: center; gap: 8px; min-width: 0; }
.thumb { width: 28px; height: 28px; flex: none; object-fit: cover; border-radius: 6px; border: 1px solid var(--line-soft); cursor: zoom-in; }
.desc { grid-area: desc; white-space: normal; }
  .status { grid-area: status; justify-self: end; }
  .assignee { grid-area: assignee; }
  .actions { grid-area: actions; }
  .when { display: none; }
}

/* ---- 深蓝色工作台适配 ---- */
.btn {
  background: rgba(255, 255, 255, .06);
  border-color: rgba(122, 180, 240, .20);
  color: #dbeaff;
  box-shadow: none;
}
.btn:hover { border-color: rgba(140, 200, 255, .40); color: #fff; }
.btn.primary { background: rgba(59, 141, 255, .9); color: #fff; }
.btn.ok { background: rgba(74, 222, 128, .85); color: #06210f; }
.kpi {
  background: linear-gradient(160deg, rgba(23, 54, 89, .96), rgba(14, 38, 66, .98));
  border-color: rgba(122, 180, 240, .16);
  box-shadow: none;
}
.card {
  background: linear-gradient(160deg, rgba(23, 54, 89, .96), rgba(14, 38, 66, .98));
  border-color: rgba(122, 180, 240, .16);
  box-shadow: none;
}
.thead { background: transparent; }
.trow:hover { background: rgba(77, 157, 255, .12); }
.tabs button { color: #a8c3de; }
.tabs button.on { background: rgba(77, 157, 255, .22); color: #8cc4ff; }

/* ---- 深蓝色工作台适配 ---- */
.btn {
  background: rgba(255, 255, 255, .06);
  border-color: rgba(122, 180, 240, .20);
  color: #dbeaff;
  box-shadow: none;
}
.btn:hover { border-color: rgba(140, 200, 255, .40); color: #fff; }
.btn.primary { background: rgba(59, 141, 255, .9); color: #fff; }
.btn.ok { background: rgba(74, 222, 128, .85); color: #06210f; }
.kpi {
  background: linear-gradient(160deg, rgba(23, 54, 89, .96), rgba(14, 38, 66, .98));
  border-color: rgba(122, 180, 240, .16);
  box-shadow: none;
}
.card {
  background: linear-gradient(160deg, rgba(23, 54, 89, .96), rgba(14, 38, 66, .98));
  border-color: rgba(122, 180, 240, .16);
  box-shadow: none;
}
.thead { background: transparent; }
.trow:hover { background: rgba(77, 157, 255, .12); }
.tabs button { color: #a8c3de; }
.tabs button.on { background: rgba(77, 157, 255, .22); color: #8cc4ff; }
</style>
