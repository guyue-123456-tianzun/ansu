<template>
  <div class="m-page" :class="{ embedded }">
    <header v-if="!embedded" class="m-appbar">
      <div class="head-left">
        <button class="icon" aria-label="返回" @click="goBack">
          <svg viewBox="0 0 24 24" fill="none"><path d="M14.5 5.5 8 12l6.5 6.5" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round" /></svg>
        </button>
        <div class="m-title">通知</div>
      </div>
      <StudentTopNav active="notifications" :unread="unread" />
      <button class="readall" :disabled="unread === 0 || marking" @click="markAll">
        {{ marking ? '处理中…' : '全部已读' }}
      </button>
    </header>

    <div class="filters">
      <button
        v-for="f in filters"
        :key="f.key"
        :class="{ on: filter === f.key }"
        @click="filter = f.key"
      >
        {{ f.label }}
        <span v-if="f.key === 'unread' && unread" class="n">{{ unread }}</span>
      </button>
    </div>

    <div v-if="error" class="state-banner" role="alert">
      <span>通知加载失败：{{ error }}</span>
      <button class="retry" @click="load">重试</button>
    </div>

    <div class="m-scroll">
      <div v-if="loading && items.length === 0" class="loading">正在加载通知…</div>
      <div v-else-if="visibleItems.length === 0" class="empty">
        <strong>{{ filter === 'unread' ? '没有未读通知' : '暂无通知' }}</strong>
        <p>告警、申诉、学习与锁定处理结果都会出现在这里。</p>
      </div>

      <template v-else>
        <template v-for="group in groups" :key="group.label">
          <div class="group-label">
            <span>{{ group.label }}</span>
            <span>{{ group.items.length }} 条</span>
          </div>
          <div class="list">
            <button
              v-for="item in group.items"
              :key="item.id"
              class="item"
              :class="{ unread: !item.read }"
              @click="open(item)"
            >
              <span class="ic" :class="iconClass(item.type)">
                <svg viewBox="0 0 24 24" fill="none">
                  <template v-if="item.type === 'alert'">
                    <path d="M12 3.2 21 19H3L12 3.2Z" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" />
                    <path d="M12 9v4.2" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" />
                    <circle cx="12" cy="16.2" r="1" fill="currentColor" />
                  </template>
                  <template v-else-if="item.type === 'learning'">
                    <path d="M12 3 4.8 7.2v5.1c0 4.2 2.9 7.2 7.2 8.7 4.3-1.5 7.2-4.5 7.2-8.7V7.2L12 3Z" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" />
                    <path d="m9 12 2 2 4-4" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" />
                  </template>
                  <template v-else-if="item.type === 'appeal'">
                    <path d="M5 4h14v16H5z" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" />
                    <path d="M8.5 9h7M8.5 13h5" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" />
                  </template>
                  <template v-else-if="item.type === 'system'">
                    <rect x="5" y="10.5" width="14" height="9.5" rx="2" stroke="currentColor" stroke-width="1.7" />
                    <path d="M8.5 10.5V8a3.5 3.5 0 0 1 7 0v2.5" stroke="currentColor" stroke-width="1.7" />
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
                  <span v-if="item.status === 'pending'" class="push-chip">待推送</span>
                  <span class="tm">{{ formatTime(item.created_at) }}</span>
                </span>
                <span class="desc">{{ item.body }}</span>
                <span class="tag" :class="tagClass(item.type)">{{ tagText(item) }}</span>
              </span>
              <span class="chev">
                <svg viewBox="0 0 24 24" fill="none"><path d="M9 5.5 15.5 12 9 18.5" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" /></svg>
              </span>
            </button>
          </div>
        </template>
      </template>
      <div v-if="nextCursor" class="more-row">
        <button class="more-btn" :disabled="loadingMore" @click="loadMore">
          {{ loadingMore ? '加载中…' : '加载更多' }}
        </button>
      </div>
      <div class="tail" />
    </div>
    <StudentTabbar v-if="!embedded" active="notifications" :unread="unread" />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import http from '../api/http'
import { ElMessage } from '../utils/feedback'
import { useAuthStore } from '../stores/auth'
import { notificationTypeText } from '../utils/labels'
import StudentTabbar from '../components/StudentTabbar.vue'
import StudentTopNav from '../components/StudentTopNav.vue'

const props = withDefaults(defineProps<{ embedded?: boolean }>(), { embedded: false })
const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const items = ref<any[]>([])
const nextCursor = ref<number | null>(null)
const loadingMore = ref(false)
const unread = ref(0)
const loading = ref(true)
const marking = ref(false)
const error = ref('')
const filter = ref<'all' | 'unread' | 'alert' | 'system'>('all')

const filters = [
  { key: 'all' as const, label: '全部' },
  { key: 'unread' as const, label: '未读' },
  { key: 'alert' as const, label: '告警' },
  { key: 'system' as const, label: '系统' },
]

const isStudent = computed(() => auth.user?.role === 'student')

const visibleItems = computed(() => {
  if (filter.value === 'unread') return items.value.filter((i) => !i.read)
  if (filter.value === 'alert') return items.value.filter((i) => i.type === 'alert')
  if (filter.value === 'system') return items.value.filter((i) => i.type === 'system')
  return items.value
})

const groups = computed(() => {
  const today: any[] = []
  const earlier: any[] = []
  const now = new Date()
  for (const item of visibleItems.value) {
    const d = new Date(item.created_at)
    const sameDay = !Number.isNaN(d.getTime()) && d.toDateString() === now.toDateString()
    ;(sameDay ? today : earlier).push(item)
  }
  const result: { label: string; items: any[] }[] = []
  if (today.length) result.push({ label: '今天', items: today })
  if (earlier.length) result.push({ label: '更早', items: earlier })
  return result
})

function iconClass(type?: string) {
  if (type === 'alert') return 'd'
  if (type === 'learning') return 's'
  if (type === 'system') return 'w'
  return 'b'
}
function tagClass(type?: string) {
  if (type === 'alert') return 'd'
  if (type === 'learning') return 's'
  if (type === 'system') return 'w'
  return 'b'
}
function tagText(item: any) {
  if (item.type === 'alert') return item.read ? '已读' : '需查看'
  if (item.type === 'learning') return '学习记录'
  if (item.type === 'system') return '系统通知'
  return notificationTypeText(item.type)
}

function formatTime(value?: string) {
  if (!value) return ''
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return value
  const now = new Date()
  const time = date.toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit', hour12: false })
  if (date.toDateString() === now.toDateString()) return time
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return `${month}-${day} ${time}`
}

function canJump(item: any) {
  return isStudent.value && item.ref_type === 'alert' && item.ref_id
}

async function load() {
  if (items.value.length === 0) loading.value = true
  try {
    const res: any = await http.get('/notifications', { params: { limit: 20 } })
    items.value = res.data.items
    unread.value = res.data.unread_count
    nextCursor.value = res.data.has_more ? res.data.next_cursor : null
    error.value = ''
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
    const res: any = await http.get('/notifications', {
      params: { limit: 20, beforeId: nextCursor.value },
    })
    const known = new Set(items.value.map((i) => i.id))
    const appended = (res.data.items || []).filter((i: any) => !known.has(i.id))
    items.value = [...items.value, ...appended]
    unread.value = res.data.unread_count
    nextCursor.value = res.data.has_more ? res.data.next_cursor : null
  } catch (e: any) {
    ElMessage.error(e?.response?.data?.message || '加载失败')
  } finally {
    loadingMore.value = false
  }
}

async function open(item: any) {
  if (!item.read) {
    try {
      const res: any = await http.patch(`/notifications/${item.id}`)
      item.read = true
      item.read_at = res.data.read_at
      unread.value = res.data.unread_count
    } catch {
      // 已读失败不阻塞跳转
    }
  }
  if (canJump(item)) router.push(`/m/alerts/${item.ref_id}`)
}

async function markAll() {
  if (unread.value === 0 || marking.value) return
  marking.value = true
  try {
    const res: any = await http.patch('/notifications/read-all')
    items.value = items.value.map((item) => ({ ...item, read: true }))
    unread.value = res.data.unread_count
  } catch (e: any) {
    error.value = e?.response?.data?.message || '标记失败'
  } finally {
    marking.value = false
  }
}

function goBack() {
  if (window.history.length > 1) router.back()
  else router.push(route.path.startsWith('/admin') ? '/admin/dashboard' : '/m/home')
}

onMounted(load)
</script>

<style scoped>
.m-page {
  min-height: 100dvh;
  display: flex;
  flex-direction: column;
  background: var(--bg);
}
.m-appbar {
  height: 50px;
  flex: none;
  padding: 0 14px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: #fff;
  border-bottom: 1px solid var(--line-soft);
  position: sticky;
  top: 0;
  z-index: 5;
}
.m-appbar .icon {
  width: 34px;
  height: 34px;
  border: 0;
  background: transparent;
  border-radius: 10px;
  display: grid;
  place-items: center;
  color: var(--ink-2);
  cursor: pointer;
}
.m-appbar .icon svg {
  width: 18px;
  height: 18px;
}
.m-title {
  font-size: 15px;
  font-weight: 600;
}
.readall {
  border: 0;
  background: transparent;
  font-size: 11.5px;
  color: var(--accent);
  font-weight: 500;
  min-height: 34px;
  padding: 0 4px;
  cursor: pointer;
}
.readall:disabled {
  color: var(--faint);
  cursor: not-allowed;
}
.filters {
  padding: 10px 16px 8px;
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
}
.filters button {
  height: 30px;
  padding: 0 12px;
  border-radius: 99px;
  background: #fff;
  border: 1px solid #cfdae6;
  font-size: 12.5px;
  font-weight: 500;
  color: #33415c;
  display: inline-flex;
  align-items: center;
  gap: 5px;
  cursor: pointer;
}
.filters button.on {
  background: var(--navy);
  border-color: var(--navy);
  color: #fff;
  font-weight: 500;
}
.filters .n {
  min-width: 16px;
  height: 16px;
  padding: 0 4px;
  border-radius: 8px;
  background: var(--danger);
  color: #fff;
  font-size: 9.5px;
  display: grid;
  place-items: center;
}
.head-left {
  display: flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
}
.m-scroll {
  flex: 1;
  padding: 0 16px 20px;
  min-width: 0;
}
.group-label {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 2px 7px;
  font-size: 11.5px;
  color: #b6c8e0;
}
.list {
  background: #fff;
  border-radius: 16px;
  border: 1px solid rgba(20, 32, 51, 0.06);
  box-shadow: 0 6px 18px rgba(11, 37, 69, 0.045);
  overflow: hidden;
}
.item {
  display: flex;
  gap: 11px;
  padding: 13px 14px;
  position: relative;
  width: 100%;
  border: 0;
  background: transparent;
  text-align: left;
  cursor: pointer;
}
.item + .item {
  border-top: 1px solid var(--line-soft);
}
.item.unread {
  background: #fbfdff;
}
.item .ic {
  width: 36px;
  height: 36px;
  border-radius: 11px;
  flex: none;
  display: grid;
  place-items: center;
}
.item .ic svg {
  width: 18px;
  height: 18px;
}
.ic.d { background: var(--danger-soft); color: var(--danger); }
.ic.w { background: var(--warning-soft); color: var(--warning); }
.ic.s { background: var(--success-soft); color: var(--success); }
.ic.b { background: var(--accent-soft); color: var(--accent); }
.item .body {
  flex: 1;
  min-width: 0;
  display: block;
}
.b-top {
  display: flex;
  align-items: center;
  gap: 6px;
}
.ttl {
  font-size: 13px;
  font-weight: 600;
  color: #142033;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.item.unread .ttl::after {
  content: '';
  display: inline-block;
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--danger);
  margin-left: 6px;
  vertical-align: 1px;
}
.push-chip {
  font-size: 9px;
  color: var(--warning);
  background: var(--warning-soft);
  border-radius: 4px;
  padding: 0 4px;
  flex: none;
}
.tm {
  margin-left: auto;
  font-size: 11px;
  color: #4d5d74;
  flex: none;
}
.desc {
  margin-top: 4px;
  font-size: 12.5px;
  color: #2f3e56;
  line-height: 1.55;
  overflow: hidden;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
}
.tag {
  display: inline-flex;
  align-items: center;
  height: 19px;
  padding: 0 7px;
  border-radius: 5px;
  font-size: 10.5px;
  font-weight: 600;
  margin-top: 6px;
}
.tag.d { background: var(--danger-soft); color: var(--danger); }
.tag.s { background: var(--success-soft); color: var(--success); }
.tag.b { background: var(--accent-soft); color: var(--accent); }
.tag.w { background: var(--warning-soft); color: var(--warning); }
.chev {
  align-self: center;
  color: #c4cfdc;
  display: grid;
  place-items: center;
}
.chev svg {
  width: 15px;
  height: 15px;
}
.loading,
.empty {
  padding: 48px 8px;
  text-align: center;
  color: var(--muted);
  font-size: 12.5px;
}
.empty strong {
  color: var(--ink);
  font-size: 14px;
}
.empty p {
  margin: 8px 0 0;
}
.state-banner {
  margin: 0 16px 10px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 10px 12px;
  border-radius: var(--radius-md);
  font-size: var(--text-sm);
  background: var(--danger-soft);
  color: #8f1111;
  border: 1px solid #f5c2c2;
}
.retry {
  border: 0;
  background: #fff;
  color: var(--danger);
  border-radius: var(--radius-sm);
  min-height: 32px;
  padding: 0 12px;
}
.more-row {
  display: flex;
  justify-content: center;
  padding: 12px 0 4px;
}
.more-btn {
  height: 34px;
  padding: 0 18px;
  border-radius: 999px;
  border: 1px solid var(--line);
  background: #fff;
  color: var(--ink-2);
  font-size: 12.5px;
  cursor: pointer;
}
.more-btn:disabled { opacity: 0.6; cursor: progress; }
.tail {
  height: 16px;
}

@media (min-width: 900px) {
  .m-appbar,
  .filters,
  .m-scroll {
    width: 100%;
    max-width: 760px;
    margin: 0 auto;
  }
  .m-scroll {
    padding: 0 20px;
  }
  .m-page {
    background: var(--bg);
  }
}

.m-page.embedded {
  min-height: 0;
  background: transparent;
}
.m-page.embedded .m-scroll {
  padding: 0;
  max-width: none;
  margin: 0;
  display: block;
  width: auto;
}
.m-page.embedded .filters {
  padding: 0 0 12px;
  max-width: none;
  margin: 0;
  width: auto;
}
.m-page.embedded .m-scroll {
  padding-bottom: 0;
}

/* ---- 深色管理端（embedded）适配 ---- */
.m-page.embedded .filters button {
  background: rgba(255, 255, 255, .05);
  border-color: rgba(122, 180, 240, .18);
  color: #a8c3de;
}
.m-page.embedded .filters button.on {
  background: rgba(77, 157, 255, .22);
  border-color: rgba(120, 190, 250, .4);
  color: #eaf5ff;
}
.m-page.embedded .list {
  background: transparent;
  border: 0;
  box-shadow: none;
  gap: 8px;
  display: flex;
  flex-direction: column;
}
.m-page.embedded .item {
  border: 1px solid rgba(122, 180, 240, .14);
  border-radius: 12px;
  background: linear-gradient(160deg, rgba(23, 54, 89, .92), rgba(14, 38, 66, .94));
}
.m-page.embedded .item.unread {
  background: linear-gradient(160deg, rgba(30, 66, 104, .96), rgba(18, 46, 78, .98));
  border-color: rgba(120, 190, 250, .32);
}
.m-page.embedded .item + .item { border-top: 0; }
.m-page.embedded .ttl { color: #eaf3ff; }
.m-page.embedded .desc { color: #a8c3de; }
.m-page.embedded .tm { color: #8fabca; }
.m-page.embedded .chev { color: #7f9bbd; }
.m-page.embedded .empty strong { color: #eaf3ff; }
.m-page.embedded .empty { color: #8fabca; }
.m-page.embedded .more-btn {
  background: rgba(255, 255, 255, .05);
  border-color: rgba(122, 180, 240, .18);
  color: #b6cbe1;
}
</style>
