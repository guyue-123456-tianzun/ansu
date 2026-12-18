<template>
  <div class="m-page">
    <header class="m-appbar">
      <div class="brand">
        <div class="logo">
          <svg viewBox="0 0 24 24" fill="none">
            <path d="M3.5 10.6 12 3.8l8.5 6.8" stroke="#fff" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" />
            <path d="M5.4 9.4V20h13.2V9.4" stroke="#fff" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" />
            <path d="M13.2 11 9.9 15h2.4l-.6 3.6 3.4-4.2h-2.4l.5-3.4Z" fill="#7cc9f2" />
          </svg>
        </div>
        <div>
          <div class="t">安宿</div>
          <div class="s">学生端</div>
        </div>
      </div>
      <nav class="desk-nav" aria-label="学生端导航">
        <button @click="router.push('/m/home')">首页</button>
        <button @click="router.push('/m/notifications')">通知</button>
        <button class="on" @click="router.push('/m/repairs')">报修</button>
        <button @click="router.push('/m/qa')">问规定</button>
      </nav>
      <div class="right">
        <button class="icon" aria-label="返回" @click="router.back()">
          <svg viewBox="0 0 24 24" fill="none"><path d="M14.5 5.5 8 12l6.5 6.5" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round" /></svg>
        </button>
      </div>
    </header>

    <div class="m-scroll">
      <section class="card form-card">
        <h3>报修新问题</h3>
        <p class="sub">插座、跳闸、设备发热都可以提交，宿管接单后会通知你。</p>
        <div class="cats">
          <button v-for="c in categories" :key="c.value" :class="{ on: form.category === c.value }" @click="form.category = c.value">
            {{ c.label }}
          </button>
        </div>
        <textarea v-model="form.description" rows="3" maxlength="500" placeholder="描述一下问题，例如：书桌旁插座发烫、有焦味" />
        <div class="photo-row">
          <label class="photo-pick">
            <input type="file" accept="image/jpeg,image/png,image/webp" hidden @change="onPick" />
            <span>{{ photoFile ? '重新选择照片' : '＋ 添加照片（可选）' }}</span>
          </label>
          <span class="photo-hint">jpg/png/webp，≤5MB</span>
          <div v-if="photoPreview" class="photo-preview">
            <img :src="photoPreview" alt="报修照片预览" />
            <button class="photo-remove" aria-label="移除照片" @click="clearPhoto">×</button>
          </div>
        </div>
        <button class="submit" :disabled="submitting" @click="submit">
          {{ submitting ? '提交中…' : '提交报修' }}
        </button>
      </section>

      <div v-if="error" class="state-banner" role="alert">
        <span>{{ error }}</span>
        <button class="retry" @click="load">重试</button>
      </div>

      <section class="list">
        <div class="list-head">
          <h3>我的工单</h3>
          <span>{{ tickets.length }} 个</span>
        </div>
        <div v-if="loading && tickets.length === 0" class="empty" role="status" aria-live="polite">正在加载…</div>
        <div v-else-if="tickets.length === 0" class="empty">还没有报修记录</div>
        <article v-for="t in tickets" :key="t.id" class="ticket">
          <div class="t-top">
            <span class="cat">{{ categoryText(t.category) }}</span>
            <span class="status" :class="t.status">{{ statusText(t.status) }}</span>
            <span class="when">{{ formatTime(t.created_at) }}</span>
          </div>
          <p class="desc">{{ t.description }}</p>
          <img v-if="t.photo_url" class="t-photo" :src="t.photo_url" alt="报修照片" @click="viewPhoto(t.photo_url)" />
          <div class="t-foot">
            <span>{{ t.assignee ? `处理人：${t.assignee}` : '等待接单' }}</span>
            <button v-if="canAttach(t)" class="photo-add" @click="pickPhoto(t.id)">{{ t.photo_url ? '更换照片' : '补充照片' }}</button>
            <span v-if="t.status === 'done'" class="rate-hint">维修已完成，请评价</span>
            <span v-else-if="t.status === 'closed' && t.rating" class="stars">{{ '★'.repeat(t.rating) }}</span>
          </div>
          <div v-if="t.status === 'done'" class="rate-row">
            <button v-for="n in 5" :key="n" class="star" :class="{ on: (ratingDraft[t.id] || 0) >= n }" @click="ratingDraft[t.id] = n">★</button>
            <input v-model="ratingComment[t.id]" class="rate-input" placeholder="补充说明（可选）" />
            <button class="rate-submit" @click="rate(t)">提交评价</button>
          </div>
        </article>
      </section>
      <div class="tail" />
    </div>
    <input ref="photoInput" type="file" accept="image/jpeg,image/png,image/webp" hidden @change="uploadPhoto" />
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import http from '../../api/http'
import { ElMessage } from '../../utils/feedback'
import { repairCategoryText, repairStatusText } from '../../utils/labels'

const router = useRouter()
const categories = [
  { value: 'socket', label: '插座' },
  { value: 'trip', label: '跳闸' },
  { value: 'heat', label: '发热' },
  { value: 'other', label: '其他' },
]
const form = reactive({ category: 'socket', description: '' })
const photoFile = ref<File | null>(null)
const photoPreview = ref('')
const photoInput = ref<HTMLInputElement | null>(null)
const pendingTicket = ref<number | null>(null)
const tickets = ref<any[]>([])
const loading = ref(true)
const submitting = ref(false)
const error = ref('')
const ratingDraft = reactive<Record<number, number>>({})
const ratingComment = reactive<Record<number, string>>({})

function categoryText(c: string) {
  return repairCategoryText(c)
}
function statusText(s: string) {
  return repairStatusText(s)
}
function formatTime(value?: string) {
  if (!value) return ''
  const d = new Date(value)
  if (Number.isNaN(d.getTime())) return value
  return d.toLocaleString('zh-CN', { month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit', hour12: false })
}

async function load() {
  loading.value = true
  try {
    const res: any = await http.get('/student/repairs')
    tickets.value = res.data || []
    error.value = ''
  } catch (e: any) {
    error.value = e?.response?.data?.message || '加载失败，请检查后端是否启动'
  } finally {
    loading.value = false
  }
}

function onPick(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  input.value = ''
  if (!file) return
  if (!['image/jpeg', 'image/png', 'image/webp'].includes(file.type)) {
    ElMessage.warning('只支持 jpg / png / webp')
    return
  }
  if (file.size > 5 * 1024 * 1024) {
    ElMessage.warning('图片不能超过 5MB')
    return
  }
  clearPhoto()
  photoFile.value = file
  photoPreview.value = URL.createObjectURL(file)
}

function clearPhoto() {
  if (photoPreview.value) {
    URL.revokeObjectURL(photoPreview.value)
  }
  photoPreview.value = ''
  photoFile.value = null
}

function canAttach(t: any) {
  return ['open', 'accepted'].includes(t.status)
}

function pickPhoto(ticketId: number) {
  pendingTicket.value = ticketId
  photoInput.value?.click()
}

async function uploadPhoto(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  input.value = ''
  const ticketId = pendingTicket.value
  if (!file || !ticketId) return
  if (!['image/jpeg', 'image/png', 'image/webp'].includes(file.type)) {
    ElMessage.warning('只支持 jpg / png / webp')
    return
  }
  if (file.size > 5 * 1024 * 1024) {
    ElMessage.warning('图片不能超过 5MB')
    return
  }
  const fd = new FormData()
  fd.append('file', file)
  try {
    await http.post(`/student/repairs/${ticketId}/photo`, fd)
    ElMessage.success('照片已上传')
    await load()
  } catch (e: any) {
    ElMessage.error(e?.response?.data?.message || '上传失败')
  } finally {
    pendingTicket.value = null
  }
}

function viewPhoto(url: string) {
  window.open(url, '_blank', 'noopener')
}

async function submit() {
  const text = form.description.trim()
  if (text.length < 5) {
    ElMessage.warning('请至少写 5 个字描述问题')
    return
  }
  submitting.value = true
  try {
    const res: any = await http.post('/student/repairs', { category: form.category, description: text })
    const ticketId = res?.data?.id
    if (photoFile.value && ticketId) {
      const fd = new FormData()
      fd.append('file', photoFile.value)
      try {
        await http.post(`/student/repairs/${ticketId}/photo`, fd)
      } catch (uploadError: any) {
        ElMessage.warning(uploadError?.response?.data?.message || '工单已提交，但照片上传失败')
      }
    }
    ElMessage.success('已提交，宿管会尽快接单')
    form.description = ''
    clearPhoto()
    await load()
  } catch (e: any) {
    ElMessage.error(e?.response?.data?.message || '提交失败')
  } finally {
    submitting.value = false
  }
}

async function rate(t: any) {
  try {
    await http.post(`/student/repairs/${t.id}/rate`, {
      rating: ratingDraft[t.id] || 5,
      comment: ratingComment[t.id] || '',
    })
    ElMessage.success('评价已提交，工单关闭')
    await load()
  } catch (e: any) {
    ElMessage.error(e?.response?.data?.message || '评价失败')
  }
}

onMounted(load)
</script>

<style scoped>
.m-page {
  height: 100dvh;
  overflow: hidden;
  display: flex;
  flex-direction: column;
  background: var(--bg);
}
.m-appbar {
  height: 52px;
  flex: none;
  padding: 0 16px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: rgba(242, 245, 249, 0.92);
  position: sticky;
  top: 0;
  z-index: 5;
  backdrop-filter: blur(8px);
}
.brand { display: flex; align-items: center; gap: 9px; }
.logo {
  width: 30px; height: 30px; border-radius: 9px; display: grid; place-items: center;
  background: linear-gradient(145deg, var(--navy-3), var(--navy));
  box-shadow: 0 6px 16px rgba(11, 37, 69, .28); flex: none;
}
.logo svg { width: 17px; height: 17px; }
.brand .t { font-size: 15px; font-weight: 600; letter-spacing: .2px; }
.brand .s { font-size: 9.5px; color: var(--faint); letter-spacing: .5px; margin-top: -2px; }
.desk-nav { display: none; }
.right { display: flex; align-items: center; gap: 8px; }
.m-appbar .icon {
  width: 32px; height: 32px; border: 1px solid var(--line); background: #fff;
  border-radius: 9px; display: grid; place-items: center; color: var(--ink-2); cursor: pointer;
}
.m-appbar .icon svg { width: 17px; height: 17px; }
.m-scroll { flex: 1; overflow-y: auto; padding: 12px 16px 24px; }
.card {
  background: #fff;
  border: 1px solid rgba(20, 32, 51, 0.06);
  border-radius: 18px;
  box-shadow: 0 6px 18px rgba(11, 37, 69, 0.045);
}
.form-card { padding: 16px; }
.photo-row { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; margin-top: 10px; }
.photo-pick {
  display: inline-flex; align-items: center; height: 34px; padding: 0 12px; border-radius: 9px;
  border: 1px dashed #c6d3e2; background: #fbfdff; color: var(--accent); font-size: 12px; cursor: pointer;
}
.photo-pick:active { background: var(--accent-soft); }
.photo-hint { font-size: 11px; color: var(--muted); }
.photo-preview { position: relative; width: 56px; height: 56px; }
.photo-preview img { width: 100%; height: 100%; object-fit: cover; border-radius: 8px; border: 1px solid var(--line); }
.photo-remove {
  position: absolute; top: -6px; right: -6px; width: 18px; height: 18px; border-radius: 50%;
  border: 0; background: rgba(15, 23, 42, 0.75); color: #fff; font-size: 12px; line-height: 1; cursor: pointer;
}
.photo-add {
  margin-left: auto; height: 24px; padding: 0 8px; border-radius: 6px; border: 1px solid var(--line);
  background: #fff; color: var(--accent); font-size: 10.5px; cursor: pointer;
}
.photo-add {
  margin-left: auto; height: 24px; padding: 0 8px; border-radius: 6px; border: 1px solid var(--line);
  background: #fff; color: var(--accent); font-size: 10.5px; cursor: pointer;
}
.t-photo { display: block; width: 100%; max-height: 150px; object-fit: cover; border-radius: 9px; margin-top: 8px; border: 1px solid var(--line-soft); cursor: zoom-in; }

.form-card h3 { margin: 0; font-size: 15px; font-weight: 600; }
.sub { margin: 5px 0 0; font-size: 11.5px; color: var(--muted); line-height: 1.6; }
.cats { margin-top: 12px; display: flex; gap: 8px; flex-wrap: wrap; }
.cats button {
  height: 30px;
  padding: 0 12px;
  border-radius: 999px;
  border: 1px solid var(--line);
  background: #fff;
  color: var(--ink-2);
  font-size: 12px;
  cursor: pointer;
}
.cats button.on {
  border-color: var(--accent);
  background: var(--accent-soft);
  color: var(--accent);
  font-weight: 600;
}
textarea {
  margin-top: 10px;
  width: 100%;
  border: 1px solid var(--line);
  border-radius: 11px;
  padding: 10px 12px;
  font-size: 12.5px;
  line-height: 1.65;
  color: var(--ink);
  resize: vertical;
  outline: 0;
}
textarea:focus {
  border-color: var(--accent);
  box-shadow: 0 0 0 3px rgba(29, 78, 216, 0.1);
}
textarea::placeholder {
  color: #5f6f86;
  opacity: 1;
}
.submit {
  margin-top: 12px;
  width: 100%;
  height: 44px;
  border: 0;
  border-radius: 12px;
  background: var(--accent);
  color: #fff;
  font-size: 14px;
  font-weight: 600;
  cursor: pointer;
  box-shadow: 0 8px 20px rgba(29, 78, 216, 0.22);
}
.submit:disabled { opacity: 0.7; cursor: progress; }

.state-banner {
  margin-top: 10px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 10px 12px;
  border-radius: var(--radius-md);
  font-size: 12px;
  background: var(--danger-soft);
  color: #8f1111;
  border: 1px solid #f5c2c2;
}
.retry {
  border: 0;
  background: #fff;
  color: var(--danger);
  border-radius: 6px;
  height: 30px;
  padding: 0 12px;
}

.list { margin-top: 16px; }
.list-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 2px 8px;
}
.list-head h3 { margin: 0; font-size: 13.5px; font-weight: 600; }
.list-head span { font-size: 11.5px; color: var(--muted); }
.ticket {
  background: #fff;
  border: 1px solid rgba(20, 32, 51, 0.06);
  border-radius: 16px;
  padding: 13px 14px;
  box-shadow: 0 6px 18px rgba(11, 37, 69, 0.045);
}
.ticket + .ticket { margin-top: 10px; }
.t-top { display: flex; align-items: center; gap: 8px; }
.cat {
  font-size: 10.5px;
  font-weight: 600;
  color: var(--accent);
  background: var(--accent-soft);
  border-radius: 5px;
  padding: 1px 6px;
}
.status {
  font-size: 10px;
  font-weight: 500;
  padding: 1px 6px;
  border-radius: 5px;
  color: var(--warning);
  background: var(--warning-soft);
}
.status.accepted, .status.processing { color: var(--accent); background: var(--accent-soft); }
.status.done { color: var(--success); background: var(--success-soft); }
.status.closed { color: var(--info); background: var(--info-soft); }
.when { margin-left: auto; font-size: 11px; color: var(--muted); }
.desc { margin: 8px 0 0; font-size: 12.5px; line-height: 1.65; color: var(--ink-2); }
.t-foot {
  margin-top: 8px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 11.5px;
  color: var(--muted);
}
.rate-hint { color: var(--success); }
.stars { color: #d97706; letter-spacing: 2px; }
.rate-row {
  margin-top: 9px;
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
  border-top: 1px dashed var(--line-soft);
  padding-top: 9px;
}
.star {
  border: 0;
  background: transparent;
  font-size: 18px;
  color: #dbe4ee;
  cursor: pointer;
  padding: 0 1px;
  line-height: 1;
}
.star.on { color: #d97706; }
.rate-input {
  flex: 1;
  min-width: 100px;
  height: 30px;
  border: 1px solid var(--line);
  border-radius: 8px;
  padding: 0 9px;
  font-size: 11.5px;
  outline: 0;
}
.rate-submit {
  height: 30px;
  padding: 0 12px;
  border: 0;
  border-radius: 8px;
  background: var(--success);
  color: #fff;
  font-size: 11.5px;
  cursor: pointer;
}
.rate-submit:disabled { opacity: 0.55; cursor: not-allowed; }
.empty {
  padding: 28px 8px;
  text-align: center;
  font-size: 13px;
  font-weight: 500;
  color: #33415c;
  letter-spacing: 0.2px;
}
.tail { height: 12px; }

@media (min-width: 900px) {
  .m-page { height: auto; min-height: 100dvh; overflow: visible; }
  .m-appbar { padding: 0 32px; }
  .desk-nav {
    display: flex; align-items: center; gap: 4px; margin-left: 30px; margin-right: auto;
  }
  .desk-nav button {
    height: 32px; padding: 0 13px; border: 0; border-radius: 8px; background: transparent;
    color: var(--muted); font-size: 12px; cursor: pointer;
  }
  .desk-nav button:hover { color: var(--ink); background: var(--accent-soft); }
  .desk-nav button.on { color: var(--accent); background: var(--accent-soft); font-weight: 600; }
  .m-appbar, .m-scroll { width: 100%; max-width: 1360px; margin: 0 auto; }
  .m-scroll { overflow: visible; padding: 24px 32px 40px; }
}
@media (max-width: 899px) {
  .desk-nav { display: none; }
}
</style>
