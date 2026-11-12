<template>
  <div class="page">
    <div class="container">
      <header class="topbar">
        <button class="back" @click="goBack">← 返回</button>
        <strong>通知</strong>
        <span class="spacer" />
        <span class="muted">{{ unread }} 条未读</span>
        <button class="read-all" :disabled="unread === 0 || marking" @click="markAll">
          {{ marking ? '处理中…' : '全部已读' }}
        </button>
      </header>

      <div v-if="error" class="state-banner error" role="alert">
        <span>通知加载失败：{{ error }}</span>
        <button class="retry" @click="load">重试</button>
      </div>
      <div v-else-if="loading && items.length === 0" class="loading">正在加载通知…</div>
      <div v-else-if="items.length === 0" class="empty">
        <strong>暂无通知</strong>
        <p>告警、申诉、学习与锁定处理结果都会出现在这里。</p>
      </div>

      <ul v-else class="list">
        <li
          v-for="item in items"
          :key="item.id"
          class="item"
          :class="{ unread: !item.read }"
          role="button"
          tabindex="0"
          :aria-label="`${notificationTypeText(item.type)}：${item.title}${item.read ? '' : '（未读）'}`"
          @click="open(item)"
          @keydown.enter="open(item)"
          @keydown.space.prevent="open(item)"
        >
          <div class="item-head">
            <span class="type" :class="item.type">{{ notificationTypeText(item.type) }}</span>
            <span class="title">{{ item.title }}</span>
            <span v-if="!item.read" class="dot" aria-hidden="true" />
          </div>
          <p class="body">{{ item.body }}</p>
          <div class="meta">
            <span>{{ formatTime(item.created_at) }}</span>
            <span v-if="canJump(item)" class="jump">查看证据 →</span>
          </div>
        </li>
      </ul>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import http from '../api/http'
import { useAuthStore } from '../stores/auth'
import { notificationTypeText } from '../utils/labels'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const items = ref<any[]>([])
const unread = ref(0)
const loading = ref(true)
const marking = ref(false)
const error = ref('')

const isStudent = computed(() => auth.user?.role === 'student')

function formatTime(value?: string) {
  if (!value) return ''
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return value
  const now = new Date()
  const sameDay = date.toDateString() === now.toDateString()
  const time = date.toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit', hour12: false })
  if (sameDay) return `今天 ${time}`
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
    const res: any = await http.get('/notifications', { params: { limit: 30 } })
    items.value = res.data.items
    unread.value = res.data.unread_count
    error.value = ''
  } catch (e: any) {
    error.value = e?.response?.data?.message || '网络异常，请检查后端是否启动'
  } finally {
    loading.value = false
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
  if (canJump(item)) {
    router.push(`/m/alerts/${item.ref_id}`)
  }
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
.page {
  width: 100%;
  min-height: 100%;
  padding: 16px;
}
@media (min-width: 900px) {
  .page { padding: 24px 32px; }
}
.container {
  width: 100%;
  max-width: 900px;
  margin: 0 auto;
}
.topbar {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 14px;
}
.topbar strong { font-size: 15px; }
.spacer { flex: 1; }
.muted { color: var(--muted); font-size: 12px; }
.back {
  border: 0;
  background: #fff;
  border-radius: 10px;
  padding: 8px 10px;
  color: var(--navy);
  min-height: 40px;
  cursor: pointer;
}
.read-all {
  border: 1px solid #dbe4ee;
  background: #fff;
  color: var(--navy);
  border-radius: 10px;
  padding: 0 12px;
  min-height: 40px;
  font-size: 13px;
  cursor: pointer;
}
.read-all:disabled {
  color: #9aa8b8;
  cursor: not-allowed;
}
.state-banner {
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
  margin-bottom: 12px;
}
.retry {
  border: 0;
  background: #fff;
  color: var(--danger);
  border-radius: var(--radius-sm);
  min-height: 36px;
  padding: 0 12px;
}
.loading,
.empty {
  padding: 40px 8px;
  text-align: center;
  color: var(--muted);
  font-size: 13px;
}
.empty strong { color: var(--ink); font-size: 14px; }
.empty p { margin: 8px 0 0; }
.list {
  list-style: none;
  padding: 0;
  margin: 0;
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.item {
  background: #fff;
  border-radius: 14px;
  padding: 14px 16px;
  box-shadow: 0 8px 24px rgba(11, 37, 69, 0.06);
  border-left: 3px solid transparent;
  cursor: pointer;
}
.item.unread {
  border-left-color: var(--accent-strong, #0369a1);
}
.item:focus-visible {
  outline: 2px solid var(--accent-strong, #0369a1);
  outline-offset: 2px;
}
.item-head {
  display: flex;
  align-items: center;
  gap: 8px;
}
.type {
  font-size: 11px;
  padding: 2px 7px;
  border-radius: 6px;
  background: #eef4fb;
  color: #0369a1;
  white-space: nowrap;
}
.type.alert { background: #fef2f2; color: #b91c1c; }
.type.appeal { background: #fff7ed; color: #b45309; }
.type.learning { background: #f0fdf4; color: #15803d; }
.type.system { background: #f1f5f9; color: #475569; }
.title {
  font-size: 14px;
  font-weight: 700;
  color: var(--ink);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #dc2626;
  margin-left: auto;
  flex: none;
}
.body {
  margin: 8px 0 0;
  font-size: 13px;
  line-height: 1.7;
  color: var(--ink-2);
  max-width: 68ch;
}
.meta {
  margin-top: 8px;
  display: flex;
  justify-content: space-between;
  font-size: 12px;
  color: var(--muted);
}
.jump { color: var(--accent-strong, #0369a1); }
</style>
