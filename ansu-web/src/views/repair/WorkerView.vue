<template>
  <div class="w-page">
    <header class="w-head">
      <div class="w-id">
        <h1>我的工单</h1>
        <p>只显示派给你的工单；开始处理、完成后学生会收到通知。</p>
      </div>
      <div class="w-actions">
        <span class="who">{{ userName }}</span>
        <button class="btn" :disabled="loading" @click="load">刷新</button>
        <button class="link" @click="switchRole">退出登录</button>
      </div>
    </header>

    <div class="stats">
      <div class="stat"><span>待开始</span><b class="num">{{ counts.accepted }}</b></div>
      <div class="stat work"><span>处理中</span><b class="num">{{ counts.processing }}</b></div>
      <div class="stat done"><span>已完成</span><b class="num">{{ counts.done }}</b></div>
    </div>

    <div class="tabs">
      <button v-for="t in tabs" :key="t.key" :class="{ on: tab === t.key }" @click="tab = t.key">
        {{ t.label }}<i v-if="t.key !== 'all'">{{ counts[t.key] || 0 }}</i>
      </button>
    </div>

    <div v-if="error" class="banner">
      <span>{{ error }}</span>
      <button class="btn sm" @click="load">重试</button>
    </div>

    <section class="list">
      <div v-if="loading && tickets.length === 0" class="empty">正在加载…</div>
      <div v-else-if="visible.length === 0" class="empty">这里还没有工单</div>
      <article v-for="t in visible" :key="t.id" class="ticket" :class="t.status">
        <div class="t-top">
          <span class="room num">{{ t.room_no }}</span>
          <span class="cat">{{ categoryText(t.category) }}</span>
          <span class="status" :class="t.status">{{ statusText(t.status) }}</span>
          <span class="when">{{ fmt(t.created_at) }}</span>
        </div>
        <p class="desc">{{ t.description }}</p>
        <img v-if="t.photo_url" class="photo" :src="t.photo_url" alt="报修照片" @click="openPhoto(t.photo_url)" />
        <div class="t-foot">
          <span class="who">{{ t.student_name }}</span>
          <span class="spacer" />
          <button v-if="t.status === 'accepted'" class="btn primary" :disabled="busy === t.id" @click="act(t, 'start')">
            开始处理
          </button>
          <button v-else-if="t.status === 'processing'" class="btn ok" :disabled="busy === t.id" @click="act(t, 'done')">
            完成维修
          </button>
          <span v-else class="hint">等待学生评价</span>
        </div>
      </article>
    </section>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import http from '../../api/http'
import { ElMessage } from '../../utils/feedback'

const router = useRouter()
const userName = (() => {
  try {
    return JSON.parse(localStorage.getItem('ansu_user') || '{}').display_name || '维修工'
  } catch {
    return '维修工'
  }
})()

function switchRole() {
  localStorage.removeItem('ansu_token')
  localStorage.removeItem('ansu_user')
  router.push('/login')
}

const tickets = ref<any[]>([])
const loading = ref(true)
const busy = ref<number | null>(null)
const error = ref('')
const tab = ref<'all' | 'accepted' | 'processing' | 'done'>('all')
const tabs = [
  { key: 'all', label: '全部' },
  { key: 'accepted', label: '待开始' },
  { key: 'processing', label: '处理中' },
  { key: 'done', label: '已完成' },
] as const

const counts = computed(() => ({
  accepted: tickets.value.filter((t) => t.status === 'accepted').length,
  processing: tickets.value.filter((t) => t.status === 'processing').length,
  done: tickets.value.filter((t) => t.status === 'done').length,
}))
const visible = computed(() =>
  tab.value === 'all' ? tickets.value : tickets.value.filter((t) => t.status === tab.value),
)

function categoryText(c: string) {
  return ({ socket: '插座', trip: '跳闸', heat: '发热', other: '其他' } as Record<string, string>)[c] || c
}
function statusText(s: string) {
  return ({ accepted: '待开始', processing: '处理中', done: '已完成' } as Record<string, string>)[s] || s
}
function fmt(value?: string) {
  if (!value) return ''
  const d = new Date(value)
  return Number.isNaN(d.getTime()) ? '' : d.toLocaleString('zh-CN', {
    month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit', hour12: false,
  })
}
function openPhoto(url: string) {
  window.open(url, '_blank', 'noopener')
}

async function load() {
  loading.value = true
  try {
    const res: any = await http.get('/repair/tickets')
    tickets.value = res.data || []
    error.value = ''
  } catch (e: any) {
    error.value = e?.response?.data?.message || '加载失败'
  } finally {
    loading.value = false
  }
}

async function act(t: any, action: 'start' | 'done') {
  busy.value = t.id
  try {
    const body = action === 'done' ? { note: '现场已处理完毕，请学生确认。' } : undefined
    await http.post(`/repair/${t.id}/${action}`, body)
    ElMessage.success(action === 'start' ? '已开始处理' : '已完成，等待学生评价')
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
.w-page { max-width: 820px; margin: 0 auto; padding: 22px 20px 60px; }
.w-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 12px; flex-wrap: wrap; }
.w-id { min-width: 0; }
.w-actions { display: flex; align-items: center; gap: 8px; }
.who { font-size: 11px; color: var(--muted); }
.link { border: 0; background: none; color: var(--accent); font-size: 11.5px; cursor: pointer; padding: 0; }
.w-head h1 { margin: 0; font-size: 22px; font-weight: 600; letter-spacing: -0.4px; }
.w-head p { margin: 4px 0 0; font-size: 12px; color: var(--muted); line-height: 1.5; }
.btn {
  height: 34px; padding: 0 14px; border-radius: 9px; border: 1px solid var(--line);
  background: #fff; color: var(--ink); font-size: 12.5px; cursor: pointer;
}
.btn.sm { height: 28px; padding: 0 10px; font-size: 11.5px; }
.btn.primary { background: var(--accent); border-color: var(--accent); color: #fff; }
.btn.ok { background: var(--success); border-color: var(--success); color: #fff; }
.btn:disabled { opacity: 0.6; cursor: progress; }

.stats { display: grid; grid-template-columns: repeat(3, 1fr); gap: 10px; margin-top: 14px; }
.stat { background: #fff; border: 1px solid var(--line-soft); border-radius: 12px; padding: 10px 14px; }
.stat span { font-size: 11.5px; color: var(--muted); }
.stat b { display: block; margin-top: 2px; font-size: 22px; font-weight: 600; }
.stat.work b { color: var(--warning); }
.stat.done b { color: var(--success); }

.tabs { display: flex; gap: 6px; margin: 16px 0 10px; flex-wrap: wrap; }
.tabs button {
  height: 30px; padding: 0 12px; border-radius: 999px; border: 1px solid var(--line);
  background: #fff; color: var(--ink-2); font-size: 12px; cursor: pointer;
}
.tabs button.on { background: var(--accent-soft); border-color: var(--accent); color: var(--accent); }
.tabs i { font-style: normal; margin-left: 5px; font-size: 10px; color: var(--faint); }

.banner {
  display: flex; justify-content: space-between; align-items: center; gap: 10px;
  padding: 9px 12px; border-radius: 10px; background: var(--danger-soft); color: #8f1111; font-size: 12px;
}
.list { display: flex; flex-direction: column; gap: 10px; margin-top: 6px; }
.empty { padding: 40px 0; text-align: center; color: var(--faint); font-size: 12px; }
.ticket {
  background: #fff; border: 1px solid var(--line-soft); border-left: 3px solid var(--line);
  border-radius: 12px; padding: 12px 14px; box-shadow: var(--shadow-1);
}
.ticket.accepted { border-left-color: var(--accent); }
.ticket.processing { border-left-color: var(--warning); }
.ticket.done { border-left-color: var(--success); }
.t-top { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.room { font-size: 14px; font-weight: 600; }
.cat { font-size: 11px; color: var(--info); background: var(--info-soft); padding: 1px 6px; border-radius: 4px; }
.status { font-size: 10.5px; padding: 1px 6px; border-radius: 4px; }
.status.accepted { background: var(--accent-soft); color: var(--accent); }
.status.processing { background: var(--warning-soft); color: var(--warning); }
.status.done { background: var(--success-soft); color: var(--success); }
.when { margin-left: auto; font-size: 10.5px; color: var(--faint); }
.desc { margin: 8px 0 0; font-size: 13px; line-height: 1.6; color: var(--ink-2); }
.photo { width: 100%; max-height: 180px; object-fit: cover; border-radius: 9px; margin-top: 8px; cursor: zoom-in; }
.t-foot { display: flex; align-items: center; gap: 8px; margin-top: 10px; }
.who { font-size: 11px; color: var(--muted); }
.spacer { flex: 1; }
.hint { font-size: 11px; color: var(--faint); }
@media (max-width: 640px) {
  .w-head { flex-direction: column; align-items: stretch; }
  .w-actions { justify-content: flex-end; }
  .w-head h1 { font-size: 20px; }
}
</style>
