<template>
  <div class="es">
    <div class="filters">
      <button v-for="f in filters" :key="f.key" :class="{ on: type === f.key }" @click="setType(f.key)">
        {{ f.label }}
      </button>
      <span class="unread-pill" v-if="unread > 0">{{ unread }} 条未读</span>
      <button class="read-all" v-if="unread > 0" @click="readAll" :disabled="busy">{{ busy ? '处理中…' : '全部标为已读' }}</button>
    </div>

    <div v-if="error" class="state-banner" role="alert">
      <span>事件加载失败：{{ error }}</span>
      <button class="retry" @click="load">重试</button>
    </div>

    <div v-if="loading && items.length === 0" class="empty">正在加载事件流…</div>
    <div v-else-if="items.length === 0" class="empty">
      <strong>暂无事件</strong>
      <p>告警、申诉、分闸等处置动态会实时出现在这里。</p>
    </div>

    <div v-else class="list">
      <button v-for="item in items" :key="item.id" class="item" :class="{ unread: !item.is_read }" @click="open(item)">
        <span class="ic" :class="iconClass(item.type)">
          <svg viewBox="0 0 24 24" fill="none">
            <template v-if="item.type === 'alert'">
              <path d="M12 3.2 21 19H3L12 3.2Z" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" />
              <path d="M12 9v4.2" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" />
              <circle cx="12" cy="16.2" r="1" fill="currentColor" />
            </template>
            <template v-else-if="item.type === 'appeal'">
              <path d="M5 4h14v16H5z" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" />
              <path d="M8.5 9h7M8.5 13h5" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" />
            </template>
            <template v-else-if="item.type === 'ticket'">
              <path d="M14.5 6.5a3.5 3.5 0 0 0 4.7 4.7L21 13l-8 8-1.8-1.8a3.5 3.5 0 0 0-4.7-4.7L4.7 12.7 3 11l8-8 1.8 1.8Z" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" />
            </template>
            <template v-else-if="item.type === 'learning'">
              <path d="M12 3 4.8 7.2v5.1c0 4.2 2.9 7.2 7.2 8.7 4.3-1.5 7.2-4.5 7.2-8.7V7.2L12 3Z" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" />
              <path d="m9 12 2 2 4-4" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" />
            </template>
            <template v-else>
              <circle cx="12" cy="12" r="8.5" stroke="currentColor" stroke-width="1.7" />
              <path d="M12 7.5V12l3 2" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" />
            </template>
          </svg>
        </span>
        <span class="body">
          <span class="b-top">
            <span class="ttl">{{ item.title }}</span>
            <span class="tm">{{ formatTime(item.created_at) }}</span>
          </span>
          <span v-if="item.body" class="desc">{{ item.body }}</span>
          <span class="tag" :class="iconClass(item.type)">{{ typeText(item.type) }}</span>
        </span>
        <span class="chev">
          <svg viewBox="0 0 24 24" fill="none"><path d="M9 5.5 15.5 12 9 18.5" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" /></svg>
        </span>
      </button>
    </div>

    <div v-if="nextCursor" class="more-row">
      <button class="more-btn" :disabled="loadingMore" @click="loadMore">
        {{ loadingMore ? '加载中…' : '加载更多' }}
      </button>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import http from '../../api/http'

const router = useRouter()
const items = ref<any[]>([])
const nextCursor = ref<number | null>(null)
const loading = ref(true)
const loadingMore = ref(false)
const error = ref('')
const type = ref('all')
const unread = ref(0)
const busy = ref(false)

const filters = [
  { key: 'all', label: '全部' },
  { key: 'alert', label: '告警' },
  { key: 'appeal', label: '申诉' },
  { key: 'ticket', label: '报修' },
  { key: 'learning', label: '学习' },
]

function iconClass(t?: string) {
  if (t === 'alert') return 'd'
  if (t === 'appeal') return 'b'
  if (t === 'ticket') return 'w'
  if (t === 'learning') return 's'
  return 'g'
}
function typeText(t?: string) {
  const map: Record<string, string> = { alert: '告警', appeal: '申诉', ticket: '报修', learning: '学习', dorm: '状态', regulation: '规定', quiz: '试卷' }
  return map[t || ''] || '动态'
}
function formatTime(value?: string) {
  if (!value) return ''
  const d = new Date(value)
  if (Number.isNaN(d.getTime())) return value
  const now = new Date()
  const time = d.toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit', hour12: false })
  if (d.toDateString() === now.toDateString()) return time
  const m = String(d.getMonth() + 1).padStart(2, '0')
  const day = String(d.getDate()).padStart(2, '0')
  return `${m}-${day} ${time}`
}
function setType(key: string) {
  type.value = key
  items.value = []
  nextCursor.value = null
  load()
}
async function load() {
  if (items.value.length === 0) loading.value = true
  try {
    const res: any = await http.get('/events', { params: { limit: 20, type: type.value === 'all' ? undefined : type.value } })
    items.value = res.data.items
    nextCursor.value = res.data.has_more ? res.data.next_cursor : null
    error.value = ''
    await loadUnread()
  } catch (e: any) {
    error.value = e?.response?.data?.message || '网络异常，请检查后端是否启动'
  } finally {
    loading.value = false
  }
}
async function loadMore() {
  if (!nextCursor.value || loadingMore.value) return
  loadingMore.value = true
  try {
    const res: any = await http.get('/events', { params: { limit: 20, type: type.value === 'all' ? undefined : type.value, beforeId: nextCursor.value } })
    const known = new Set(items.value.map((i) => i.id))
    items.value = [...items.value, ...(res.data.items || []).filter((i: any) => !known.has(i.id))]
    nextCursor.value = res.data.has_more ? res.data.next_cursor : null
  } catch {
    // 忽略
  } finally {
    loadingMore.value = false
  }
}
async function loadUnread() {
  try {
    const res: any = await http.get('/manager/badges')
    unread.value = res.data?.unread_events || 0
  } catch { /* 忽略 */ }
}

async function readAll() {
  if (busy.value) return
  busy.value = true
  try {
    const res: any = await http.post('/events/read-all')
    unread.value = res.data?.unread || 0
    items.value.forEach((i: any) => { i.is_read = true })
  } catch { /* 忽略 */ } finally { busy.value = false }
}

/** 点击事件跳到对应页面：告警→详情，申诉→申诉工作台并定位，报修→工单列表并高亮。 */
async function open(item: any) {
  if (!item.is_read) {
    item.is_read = true
    if (unread.value > 0) unread.value--
    try { await http.post('/events/read', { eventId: item.id }) } catch { /* 忽略 */ }
  }
  const id = item.ref_id
  if (!id) return
  if (item.type === 'alert') router.push(`/admin/alerts/${id}`)
  else if (item.type === 'appeal') router.push({ path: '/admin/appeals', query: { id: String(id) } })
  else if (item.type === 'ticket') router.push({ path: '/admin/repairs', query: { highlight: String(id) } })
  else if (item.type === 'learning') router.push('/admin/dashboard')
}
onMounted(load)
</script>

<style scoped>
.es { min-height: 0; }
.filters { display: flex; gap: 6px; padding: 0 0 12px; flex-wrap: wrap; }
.filters button {
  height: 30px; padding: 0 13px; border-radius: 99px; background: rgba(255, 255, 255, .05);
  border: 1px solid rgba(122, 180, 240, .18); font-size: 12px; color: var(--on-dark-muted); cursor: pointer;
  display: inline-flex; align-items: center; gap: 5px;
}
.filters button.on { background: rgba(77, 157, 255, .22); border-color: rgba(120, 190, 250, .4); color: var(--on-dark); font-weight: 500; }
.state-banner {
  display: flex; align-items: center; justify-content: space-between; gap: 10px;
  padding: 10px 12px; border-radius: 10px; font-size: 12.5px;
  background: rgba(255, 107, 107, .12); color: var(--danger-on-dark); border: 1px solid rgba(255, 107, 107, .3); margin-bottom: 10px;
}
.retry { border: 0; background: transparent; color: var(--danger-on-dark); text-decoration: underline; cursor: pointer; }
.empty { padding: 48px 8px; text-align: center; color: var(--on-dark-muted); font-size: 12.5px; }
.empty strong { color: var(--on-dark); font-size: 14px; }
.empty p { margin: 8px 0 0; }
.list { display: flex; flex-direction: column; gap: 8px; }
.item {
  display: flex; gap: 11px; padding: 13px 14px; position: relative; width: 100%;
  border: 1px solid rgba(122, 180, 240, .14); border-radius: 12px;
  background: linear-gradient(160deg, rgba(23, 54, 89, .92), rgba(14, 38, 66, .94));
  text-align: left; cursor: pointer; transition: border-color .15s, background .15s;
}
.item:hover { border-color: rgba(140, 200, 255, .34); background: linear-gradient(160deg, rgba(30, 66, 104, .96), rgba(18, 46, 78, .98)); }
.item .ic { width: 36px; height: 36px; border-radius: 11px; flex: none; display: grid; place-items: center; }
.item .ic svg { width: 18px; height: 18px; }
.ic.d { background: rgba(255, 107, 107, .16); color: #ff9c9c; }
.ic.w { background: rgba(245, 158, 11, .16); color: var(--warning-on-dark); }
.ic.s { background: rgba(74, 222, 128, .14); color: var(--success-on-dark); }
.ic.b { background: rgba(77, 157, 255, .16); color: var(--accent-on-dark); }
.ic.g { background: rgba(160, 180, 205, .14); color: var(--on-dark-muted); }
.item .body { flex: 1; min-width: 0; display: block; }
.b-top { display: flex; align-items: center; gap: 6px; }
.ttl { font-size: 12.5px; font-weight: 600; color: var(--on-dark); white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.tm { margin-left: auto; font-size: 10px; color: var(--on-dark-muted); flex: none; }
.desc { margin-top: 3px; font-size: 11.5px; color: var(--on-dark-muted); line-height: 1.5; display: block; }
.tag { display: inline-flex; align-items: center; height: 18px; padding: 0 6px; border-radius: 5px; font-size: 9.5px; font-weight: 500; margin-top: 6px; }
.tag.d { background: rgba(255, 107, 107, .16); color: #ff9c9c; }
.tag.b { background: rgba(77, 157, 255, .16); color: var(--accent-on-dark); }
.tag.w { background: rgba(245, 158, 11, .16); color: var(--warning-on-dark); }
.tag.s { background: rgba(74, 222, 128, .14); color: var(--success-on-dark); }
.tag.g { background: rgba(160, 180, 205, .14); color: var(--on-dark-muted); }
.chev { align-self: center; color: #7f9bbd; display: grid; place-items: center; }
.chev svg { width: 15px; height: 15px; }
.more-row { display: flex; justify-content: center; padding: 12px 0 4px; }
.more-btn {
  height: 34px; padding: 0 18px; border-radius: 999px; border: 1px solid rgba(122, 180, 240, .18);
  background: rgba(255, 255, 255, .05); color: var(--on-dark-muted); font-size: 12.5px; cursor: pointer;
}
.more-btn:disabled { opacity: 0.6; cursor: progress; }

.unread-pill { margin-left: auto; font-size: 11px; color: var(--warning-on-dark); background: rgba(245,158,11,.14); padding: 4px 9px; border-radius: 999px; }
.read-all { height: 30px; padding: 0 12px; border-radius: 8px; border: 1px solid rgba(122,180,240,.28); background: rgba(77,157,255,.14); color: var(--accent-on-dark); font-size: 11.5px; cursor: pointer; }
.read-all:hover { background: rgba(77,157,255,.24); color: var(--on-dark); }
.read-all:disabled { opacity: .6; cursor: progress; }
.item.unread { border-color: rgba(120, 190, 250, .34); background: linear-gradient(160deg, rgba(30, 72, 116, .96), rgba(18, 48, 82, .98)); }
.item.unread::before { content: ''; position: absolute; left: 0; top: 10px; bottom: 10px; width: 3px; border-radius: 0 3px 3px 0; background: var(--accent-on-dark); }
.item.unread .ttl { color: var(--on-dark); font-weight: 700; }
.item:not(.unread) { opacity: .72; }
</style>
