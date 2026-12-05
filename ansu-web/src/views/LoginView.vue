<template>
  <div class="login">
    <LoginElectronBackground />
    <section class="brand-panel">
      <div class="brand-row">
        <div class="logo">
          <svg viewBox="0 0 24 24" fill="none">
            <path d="M3.5 10.6 12 3.8l8.5 6.8" stroke="#d8efff" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" opacity=".9" />
            <path d="M5.4 9.4V20h13.2V9.4" stroke="#d8efff" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" opacity=".9" />
            <path d="M13.2 11 9.9 15h2.4l-.6 3.6 3.4-4.2h-2.4l.5-3.4Z" fill="#8fd2ff" />
          </svg>
        </div>
        <div>
          <div class="name">安宿</div>
        </div>
      </div>

      <div class="hero">
        <span class="eyebrow"><i class="pulse" />宿舍用电安全共治平台</span>
        <h1>让每一度电<br />都<em>有迹可循</em></h1>
        <p>实时感知、分级处置，把一次隐患处置变成可复盘的闭环。</p>
      </div>

    </section>

    <section class="form-panel">
      <div class="mobile-brand">
        <div class="mb-logo">
          <svg viewBox="0 0 24 24" fill="none"><path d="M3.5 10.6 12 3.8l8.5 6.8" stroke="#d8efff" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" opacity=".9" /><path d="M5.4 9.4V20h13.2V9.4" stroke="#d8efff" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" opacity=".9" /><path d="M13.2 11 9.9 15h2.4l-.6 3.6 3.4-4.2h-2.4l.5-3.4Z" fill="#8fd2ff" /></svg>
        </div>
        <div class="mb-text"><b>安宿</b><span>宿舍用电安全共治平台</span></div>
      </div>

      <div class="form-card">
        <div class="step-row">
          <span class="step">身份入口</span>
          <span class="env"><i />安全接入</span>
        </div>
        <h2>进入安宿</h2>
        <p class="sub">选择身份，查看与你相关的用电数据。</p>

        <div class="field">
          <div class="field-label"><label>选择身份</label><span>学生 / 宿管</span></div>
          <div class="role-cards two" role="radiogroup" aria-label="选择身份" @keydown="onRoleKey">
            <button
              type="button"
              role="radio"
              data-role="student"
              :aria-checked="role === 'student'"
              :class="{ on: role === 'student' }"
              @click="selectRole('student')"
            >
              <span class="rc-ic"><svg viewBox="0 0 24 24" fill="none"><circle cx="12" cy="8" r="3.4" stroke="currentColor" stroke-width="1.7" /><path d="M5 20c.6-3.6 3.4-5.5 7-5.5s6.4 1.9 7 5.5" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" /></svg></span>
              <b>学生</b><span>告警 · 学习 · 报修</span>
            </button>
            <button
              type="button"
              role="radio"
              data-role="manager"
              :aria-checked="role === 'manager'"
              :class="{ on: role === 'manager' }"
              @click="selectRole('manager')"
            >
              <span class="rc-ic"><svg viewBox="0 0 24 24" fill="none"><path d="M4 20V9.5L12 4l8 5.5V20" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" /><path d="M9 20v-5h6v5" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" /></svg></span>
              <b>宿管</b><span>申诉 · 工单 · 大屏</span>
            </button>
          </div>
          <p class="role-hint">{{ roleHint }}</p>
        </div>

        <div v-if="role === 'student'" class="field">
          <div class="field-label"><label for="dorm-input">宿舍号</label><span>1 号楼</span></div>
          <div class="input" :class="{ focus: dormFocused, invalid: dormError }">
            <svg viewBox="0 0 24 24" fill="none"><path d="M4 20V9.5L12 4l8 5.5V20" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" /><path d="M9.5 20v-4.5h5V20" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" /></svg>
            <select
              id="dorm-input"
              v-model="dormId"
              class="val"
              :aria-invalid="!!dormError"
              aria-describedby="dorm-error"
              @focus="dormFocused = true"
              @blur="onDormBlur"
              @change="dormError = ''; loginError = ''"
            >
              <option value="" disabled>请选择宿舍</option>
              <option v-for="d in dorms" :key="d.id" :value="String(d.id)">
                {{ d.room_no }} 宿舍
              </option>
            </select>
            <svg class="select-chevron" viewBox="0 0 24 24" fill="none" aria-hidden="true"><path d="m6 9 6 6 6-6" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" /></svg>
          </div>
          <p v-if="dormError" id="dorm-error" class="field-error" role="alert">{{ dormError }}</p>
        </div>

        <div v-if="loginError" ref="errorBanner" class="state-banner" role="alert" tabindex="-1">
          <span>登录失败：{{ loginError }}</span>
          <button class="retry" :disabled="loading" @click="submit()">重试</button>
        </div>

        <button class="submit" :disabled="loading || !canSubmit" @click="submit()">
          <span v-if="loading" class="spinner" aria-hidden="true" />
          {{ loading ? '正在进入…' : '进入安宿' }}
          <svg v-if="!loading" viewBox="0 0 24 24" fill="none"><path d="M5 12h13M13 6.5 18.5 12 13 17.5" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" /></svg>
        </button>

        <p class="note">请使用学校分配的身份进入；如无法登录，请联系宿管或管理员。</p>
      </div>

    </section>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from '../utils/feedback'
import { useAuthStore } from '../stores/auth'
import http from '../api/http'
import LoginElectronBackground from '../components/LoginElectronBackground.vue'

const router = useRouter()
const auth = useAuthStore()

const role = ref('student')
const dormId = ref('314')
const loading = ref(false)
const dormFocused = ref(false)
const dormError = ref('')
const loginError = ref('')
const errorBanner = ref<HTMLElement | null>(null)
const dorms = ref<Array<{ id: number; room_no: string }>>([])

async function loadDorms() {
  try {
    const res: any = await http.get('/auth/dorms')
    dorms.value = res.data || []
    if (!dorms.value.some((d) => String(d.id) === dormId.value)) {
      dormId.value = dorms.value.length ? String(dorms.value[0].id) : ''
    }
  } catch {
    dorms.value = [
      { id: 314, room_no: '314' },
      { id: 315, room_no: '315' },
    ]
  }
}

const ROLE_HINTS: Record<string, string> = {
  student: '查看本宿舍告警、恢复进度、安全学习与报修',
  manager: '处理申诉、接报修工单、查看安全大屏',
}
const roleHint = computed(() => ROLE_HINTS[role.value] || '')
const canSubmit = computed(() => role.value !== 'student' || !validateDorm())

function validateDorm() {
  if (role.value !== 'student') return ''
  const value = dormId.value.trim()
  if (!value) return '请选择宿舍'
  if (dorms.value.length && !dorms.value.some((d) => String(d.id) === value)) {
    return '该宿舍暂无学生身份'
  }
  return ''
}

function onDormBlur() {
  dormFocused.value = false
  dormError.value = validateDorm()
}

const ROLE_ORDER = ['student', 'manager']
async function onRoleKey(event: KeyboardEvent) {
  const keys = ['ArrowRight', 'ArrowLeft', 'ArrowDown', 'ArrowUp', 'Home', 'End']
  if (!keys.includes(event.key)) return
  const target = event.target as HTMLElement | null
  const current = target?.dataset?.role
  if (!current) return
  event.preventDefault()
  const index = ROLE_ORDER.indexOf(current)
  let next = index
  if (event.key === 'ArrowRight' || event.key === 'ArrowDown') next = (index + 1) % ROLE_ORDER.length
  if (event.key === 'ArrowLeft' || event.key === 'ArrowUp') next = (index - 1 + ROLE_ORDER.length) % ROLE_ORDER.length
  if (event.key === 'Home') next = 0
  if (event.key === 'End') next = ROLE_ORDER.length - 1
  selectRole(ROLE_ORDER[next])
  await nextTick()
  const btn = document.querySelector(`[data-role="${ROLE_ORDER[next]}"]`) as HTMLElement | null
  btn?.focus()
}

function selectRole(next: string) {
  role.value = next
  loginError.value = ''
  dormError.value = next === 'student' ? validateDorm() : ''
}

onMounted(() => {
  // 每次打开登录页都从干净会话开始：启动后一定先看到登录界面
  auth.logout()
  loadDorms()
})

async function submit() {
  if (loading.value) return
  loginError.value = ''
  if (role.value === 'student') {
    dormError.value = validateDorm()
    if (dormError.value) return
  }
  loading.value = true
  try {
    const user = await auth.loginByRole(role.value,
      role.value === 'student' ? Number(dormId.value.trim()) : undefined)
    ElMessage.success(`欢迎，${user.display_name}`)
    await router.push(user.role === 'manager' ? '/admin/dashboard' : '/m/home')
  } catch (error: any) {
    loginError.value = error?.response?.data?.message || '登录失败，请检查身份或稍后重试'
    await nextTick()
    errorBanner.value?.focus()
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login {
  --ink: #0b1f3a;
  --ink-2: #334b6b;
  --muted: #566f8e;
  --faint: #647c99;
  --line: #dfe9f8;
  --blue: #1769ff;
  --blue-deep: #0f57d8;
  --blue-soft: #f0f6ff;
  --cyan: #6fd0ff;
  --danger: #b4232a;
  position: relative;
  overflow: hidden;
  min-height: 100dvh;
  display: grid;
  grid-template-columns: minmax(0, 1.04fr) minmax(0, 0.96fr);
  background: #04152e;
}

/* ---------- 左侧：深电蓝品牌区 ---------- */
.brand-panel {
  position: relative;
  overflow: hidden;
  display: flex;
  flex-direction: column;
  padding: 52px 72px 30px 72px;
  color: #eaf4ff;
  background: linear-gradient(90deg, rgba(3, 15, 32, 0.30) 0%, rgba(3, 15, 32, 0.12) 55%, rgba(3, 15, 32, 0) 100%);
  border-right: none;
  z-index: 1;
}
.brand-panel::before {
  content: '';
  position: absolute;
  inset: 0;
  background-image:
    linear-gradient(to right, rgba(140, 200, 255, 0.085) 1px, transparent 1px),
    linear-gradient(to bottom, rgba(140, 200, 255, 0.085) 1px, transparent 1px);
  background-size: 72px 72px;
  opacity: 0.45;
  -webkit-mask-image: linear-gradient(180deg, rgba(0, 0, 0, 0.9), rgba(0, 0, 0, 0.25) 82%, transparent);
  mask-image: linear-gradient(180deg, rgba(0, 0, 0, 0.9), rgba(0, 0, 0, 0.25) 82%, transparent);
  pointer-events: none;
}
.brand-panel::after {
  display: none;
}
.brand-row {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: center;
  gap: 12px;
}
.logo {
  width: 44px;
  height: 44px;
  border-radius: 13px;
  display: grid;
  place-items: center;
  background: rgba(255, 255, 255, 0.1);
  border: 1px solid rgba(160, 215, 255, 0.34);
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, 0.18);
}
.logo svg {
  width: 22px;
  height: 22px;
}
.name {
  font-size: 19px;
  font-weight: 600;
  letter-spacing: 2px;
  color: #f4faff;
}
.hero {
  position: relative;
  z-index: 1;
  margin-top: clamp(96px, 13vh, 150px);
  max-width: 580px;
}
.eyebrow {
  display: inline-flex;
  align-items: center;
  gap: 9px;
  font-size: 12px;
  font-weight: 600;
  color: #8fd2ff;
}
.pulse {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--cyan);
  box-shadow: 0 0 0 4px rgba(111, 208, 255, 0.16), 0 0 12px rgba(111, 208, 255, 0.8);
}
.pulse.cyan {
  background: #4ade80;
  box-shadow: 0 0 0 4px rgba(74, 222, 128, 0.16);
}
.hero h1 {
  margin: 18px 0 0;
  font-size: clamp(44px, 4.1vw, 60px);
  line-height: 1.18;
  font-weight: 600;
  letter-spacing: -1.5px;
  color: #f6fbff;
}
.hero h1 em {
  font-style: normal;
  color: var(--cyan);
}
.hero p {
  margin: 22px 0 0;
  max-width: 470px;
  font-size: 15px;
  line-height: 1.95;
  color: rgba(214, 234, 255, 0.78);
}


/* ---------- 右侧：白色表单区 ---------- */
.form-panel {
  position: relative;
  display: flex;
  flex-direction: column;
  justify-content: center;
  padding: 36px clamp(24px, 3.4vw, 48px);
  z-index: 1;
  background: transparent;
}
.form-card {
  position: relative;
  z-index: 2;
  width: 100%;
  max-width: 452px;
  margin: 0 auto;
  padding: 34px 34px 28px;
  border-radius: 20px;
  background: rgba(255, 255, 255, 0.94);
  border: 1px solid rgba(255, 255, 255, 0.9);
  backdrop-filter: blur(24px) saturate(140%);
  -webkit-backdrop-filter: blur(24px) saturate(140%);
  box-shadow:
    0 42px 80px -38px rgba(4, 20, 44, 0.55),
    0 8px 24px -18px rgba(23, 105, 255, 0.25),
    inset 0 1px 0 rgba(255, 255, 255, 0.8);
}
.step-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.step {
  font-size: 9.5px;
  letter-spacing: 0.4px;
  color: var(--muted);
}
.env {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 22px;
  padding: 0 9px;
  border-radius: 999px;
  background: #eef6ff;
  color: #1d4ed8;
  font-size: 9.5px;
}
.env i {
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: #16a34a;
}
.form-card h2 {
  margin: 14px 0 0;
  font-size: 31px;
  line-height: 1.22;
  letter-spacing: -0.9px;
  font-weight: 600;
  color: #12315a;
}
.sub {
  margin: 8px 0 0;
  font-size: 13px;
  line-height: 1.65;
  color: #5b7390;
}
.field {
  margin-top: 24px;
}
.field-label {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  margin-bottom: 9px;
}
.field-label label {
  font-size: 12px;
  font-weight: 600;
  letter-spacing: 0.2px;
  color: #2c4a72;
}
.field-label span {
  font-size: 9.5px;
  color: #7a8fa8;
}
.role-cards {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 8px;
}
.role-cards.two {
  grid-template-columns: repeat(2, 1fr);
}
.role-cards button {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  min-height: 92px;
  padding: 14px 14px 13px;
  border-radius: 12px;
  border: 1px solid #e2eaf7;
  background: #fbfdff;
  text-align: left;
  cursor: pointer;
  font-family: inherit;
  color: inherit;
  transition: background 0.16s ease, border-color 0.16s ease, box-shadow 0.16s ease;
}
.role-cards button:hover {
  border-color: #b9d3f7;
  background: #f7fbff;
}
.role-cards button:active {
  transform: none;
}
.role-cards button:focus-visible,
.more button:focus-visible,
.submit:focus-visible,
.q:focus-visible,
.retry:focus-visible {
  outline: 2px solid var(--blue);
  outline-offset: 2px;
}
.role-cards button.on {
  background: linear-gradient(180deg, #1769ff, #0f57d8);
  border-color: var(--blue);
  box-shadow: 0 8px 18px -10px rgba(23, 105, 255, 0.8);
}
.role-cards button.on:hover {
  background: linear-gradient(180deg, #1769ff, #0f57d8);
  border-color: var(--blue);
}
.rc-ic {
  width: 18px;
  height: 18px;
  display: grid;
  place-items: center;
  color: #6f89a8;
}
.rc-ic svg {
  width: 18px;
  height: 18px;
}
.role-cards button.on .rc-ic {
  color: #d9ecff;
}
.role-cards b {
  margin-top: 10px;
  font-size: 14px;
  font-weight: 600;
  color: #16304f;
}
.role-cards button.on b {
  color: #fff;
}
.role-cards button > span:last-child {
  margin-top: 2px;
  font-size: 10.5px;
  line-height: 1.45;
  color: var(--muted);
}
.role-cards button.on > span:last-child {
  color: #fff;
}
.more {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
  margin-top: 10px;
}
.more > span {
  margin-right: 3px;
  font-size: 9.5px;
  color: var(--muted);
}
.more button {
  height: 26px;
  padding: 0 10px;
  border-radius: 999px;
  border: 1px solid #e2eaf7;
  background: #fff;
  color: var(--ink-2);
  font-size: 10px;
  font-family: inherit;
  cursor: pointer;
  transition: background 0.16s ease, border-color 0.16s ease;
}
.more button:hover {
  background: #f5f9ff;
}
.more button.on {
  border-color: var(--blue);
  color: var(--blue-deep);
  background: var(--blue-soft);
}
.role-hint {
  margin: 10px 0 0;
  min-height: 15px;
  font-size: 10.5px;
  line-height: 1.5;
  color: #6b829d;
}
.input {
  display: flex;
  align-items: center;
  gap: 10px;
  height: 46px;
  padding: 0 14px;
  border-radius: 10px;
  border: 1px solid #dfe9f8;
  background: #f8fbff;
  color: #6f89a8;
  transition: border-color 0.16s ease, box-shadow 0.16s ease;
}
.input:focus-within {
  border-color: var(--blue);
  box-shadow: 0 0 0 3px rgba(23, 105, 255, 0.12);
}
.input.invalid {
  border-color: #dc2626;
  box-shadow: 0 0 0 3px rgba(220, 38, 38, 0.1);
}
.input svg {
  width: 16px;
  height: 16px;
}
.input input {
  flex: 1;
  min-width: 0;
  border: 0;
  outline: 0;
  background: transparent;
  font-family: 'Cascadia Mono', Consolas, ui-monospace, monospace;
  font-size: 17px;
  font-weight: 500;
  letter-spacing: 2px;
  color: var(--ink);
}
.input select {
  flex: 1;
  min-width: 0;
  border: 0;
  outline: 0;
  background: transparent;
  color: var(--ink);
  font-family: 'PingFang SC', 'Microsoft YaHei', sans-serif;
  font-size: 14px;
  font-weight: 500;
  appearance: none;
  cursor: pointer;
}
.input select option { color: #10233f; background: #fff; }
.input .select-chevron {
  flex: none;
  width: 15px;
  height: 15px;
  color: #7d93ad;
  pointer-events: none;
}
.input .select-chevron {
  flex: none;
  width: 15px;
  height: 15px;
  color: #7d93ad;
  pointer-events: none;
}
.input input::placeholder {
  color: var(--muted);
}
.input input.username {
  font-family: 'PingFang SC', 'Microsoft YaHei', sans-serif;
  font-size: 14px;
  font-weight: 500;
  letter-spacing: 0.3px;
}
.pw-toggle {
  flex: none;
  width: 28px;
  height: 28px;
  border: 0;
  border-radius: 6px;
  background: transparent;
  color: var(--muted);
  display: grid;
  place-items: center;
  cursor: pointer;
}
.pw-toggle:hover {
  color: var(--blue);
  background: rgba(23, 105, 255, 0.08);
}
.pw-toggle svg {
  width: 16px;
  height: 16px;
}
.input input.username {
  font-family: 'PingFang SC', 'Microsoft YaHei', sans-serif;
  font-size: 14px;
  font-weight: 500;
  letter-spacing: 0.3px;
}
.pw-toggle {
  flex: none;
  width: 28px;
  height: 28px;
  border: 0;
  border-radius: 6px;
  background: transparent;
  color: var(--muted);
  display: grid;
  place-items: center;
  cursor: pointer;
}
.pw-toggle:hover {
  color: var(--blue);
  background: rgba(23, 105, 255, 0.08);
}
.pw-toggle svg {
  width: 16px;
  height: 16px;
}
.input .hint {
  font-size: 9.5px;
  color: var(--muted);
}
.field-error {
  margin: 7px 0 0;
  font-size: 10.5px;
  color: var(--danger);
}
.state-banner {
  margin-top: 16px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 10px 12px;
  border-radius: 8px;
  background: #fff5f5;
  border: 1px solid #f3c9c9;
  color: #a01d1d;
  font-size: 11.5px;
  line-height: 1.5;
}
.state-banner:focus-visible {
  outline: 2px solid #dc2626;
  outline-offset: 2px;
}
.retry {
  flex: none;
  min-height: 28px;
  padding: 0 10px;
  border: 1px solid #f3c9c9;
  border-radius: 6px;
  background: #fff;
  color: #a01d1d;
  font-size: 10.5px;
  font-family: inherit;
  cursor: pointer;
}
.retry:disabled {
  opacity: 0.6;
  cursor: progress;
}
.submit {
  margin-top: 24px;
  width: 100%;
  height: 50px;
  border: 0;
  border-radius: 10px;
  background: var(--blue);
  color: #fff;
  font-size: 15px;
  font-weight: 600;
  letter-spacing: 0.5px;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  box-shadow: 0 12px 24px -12px rgba(23, 105, 255, 0.75);
  transition: background 0.16s ease;
}
.submit:hover:not(:disabled) {
  background: var(--blue-deep);
}
.submit:active:not(:disabled) {
  transform: translateY(1px);
}
.submit:disabled {
  opacity: 0.45;
  cursor: not-allowed;
  box-shadow: none;
}
.submit svg {
  width: 16px;
  height: 16px;
}
.spinner {
  width: 14px;
  height: 14px;
  border-radius: 50%;
  border: 2px solid rgba(255, 255, 255, 0.4);
  border-top-color: #fff;
  animation: spin 0.8s linear infinite;
}
@keyframes spin {
  to { transform: rotate(360deg); }
}
.note {
  margin: 15px 0 0;
  font-size: 11px;
  line-height: 1.7;
  color: #6b829d;
}
.note b {
  color: var(--ink-2);
  font-weight: 600;
}
.quick {
  margin-top: 18px;
  padding-top: 14px;
  border-top: 1px solid #e6eefb;
}
.q-label {
  font-size: 9.5px;
  color: #7a8fa8;
}
.q-row {
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
  margin-top: 8px;
}
.q {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 27px;
  padding: 0 10px;
  border-radius: 7px;
  border: 1px solid #e6eefb;
  background: #f7faff;
  color: var(--ink-2);
  font-size: 9.5px;
  font-family: inherit;
  cursor: pointer;
  transition: background 0.16s ease;
}
.q:hover {
  background: #eff6ff;
}
.q-dot {
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: #647c99;
}
.q-dot.danger { background: #e5484d; }
.q-dot.info { background: var(--blue); }
.q-dot.ok { background: #16a34a; }
.foot {
  margin: 16px auto 0;
  font-size: 9.5px;
  color: var(--muted);
  text-align: center;
}

/* ---------- 移动端品牌头 ---------- */
.mobile-brand {
  display: none;
  position: relative;
  overflow: hidden;
  align-items: center;
  gap: 11px;
}
.mb-logo {
  width: 38px;
  height: 38px;
  border-radius: 10px;
  display: grid;
  place-items: center;
  background: rgba(255, 255, 255, 0.1);
  border: 1px solid rgba(160, 215, 255, 0.34);
}
.mb-logo svg {
  width: 22px;
  height: 22px;
}
.mb-text b {
  display: block;
  font-size: 15px;
  letter-spacing: 1.5px;
  color: #f4faff;
}
.mb-text span {
  display: block;
  margin-top: 3px;
  font-size: 8.5px;
  letter-spacing: 0.6px;
  color: #dfeeff;
}

@media (max-width: 1080px) {
  .login {
    grid-template-columns: 1fr;
  }
  .brand-panel {
    display: none;
  }
  .form-panel {
    min-height: 100dvh;
    justify-content: flex-start;
    padding: 0 16px 28px;
    background: transparent;
  }
  .mobile-brand {
    display: flex;
    margin: 0 -16px 0;
    padding: 24px 20px 56px;
    background:
      radial-gradient(600px 300px at 20% -40%, #1d64cf 0%, rgba(29, 100, 207, 0) 70%),
      linear-gradient(158deg, #0f3f8c 0%, #071e46 100%);
  }
  .mobile-brand::after {
    content: '';
    position: absolute;
    inset: 0;
    background-image:
      linear-gradient(to right, rgba(140, 200, 255, 0.08) 1px, transparent 1px),
      linear-gradient(to bottom, rgba(140, 200, 255, 0.08) 1px, transparent 1px);
    background-size: 56px 56px;
    -webkit-mask-image: linear-gradient(180deg, #000, transparent 92%);
    mask-image: linear-gradient(180deg, #000, transparent 92%);
    pointer-events: none;
  }
  .mobile-brand > * {
    position: relative;
    z-index: 1;
  }
  .form-card {
    margin-top: -34px;
    padding: 24px 20px;
    border-radius: 16px;
    box-shadow: 0 24px 50px -34px rgba(11, 37, 69, 0.42);
  }
}
@media (max-width: 768px) {
  .form-card {
    max-width: 480px;
    padding: 24px 18px;
  }
}
@media (max-width: 420px) {
  .role-cards button {
    padding: 10px 8px;
  }
  .role-cards button > span:last-child {
    font-size: 9px;
  }
  .form-card h2 {
    font-size: 25px;
  }
}
@media (prefers-reduced-motion: reduce) {
  .role-cards button,
  .more button,
  .submit,
  .input,
  .q,
  .spinner {
    transition: none !important;
    animation: none !important;
  }
}
</style>
