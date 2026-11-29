<template>
  <div class="login">
    <!-- 左：品牌叙事 -->
    <section class="brand-panel">
      <div class="brand-row">
        <div class="logo">
          <svg viewBox="0 0 24 24" fill="none">
            <path d="M12 2.5 20 6v5.4c0 5-3.4 8.6-8 10.1-4.6-1.5-8-5.1-8-10.1V6l8-3.5Z" stroke="#fff" stroke-width="1.5" stroke-linejoin="round" />
            <path d="M12.6 7.4 9.2 12.6h2.6l-.7 4 3.7-5.5h-2.6l.4-3.7Z" fill="#7cc9f2" />
          </svg>
        </div>
        <div>
          <div class="name">安宿</div>
          <div class="en">ANSU · CAMPUS ENERGY SAFETY</div>
        </div>
      </div>

      <div class="hero">
        <span class="eyebrow">
          <svg width="13" height="13" viewBox="0 0 24 24" fill="none">
            <path d="M12 3v3M12 18v3M3 12h3M18 12h3M5.6 5.6l2.1 2.1M16.3 16.3l2.1 2.1M18.4 5.6l-2.1 2.1M7.7 16.3l-2.1 2.1" stroke="#7cc9f2" stroke-width="1.6" stroke-linecap="round" />
            <circle cx="12" cy="12" r="3.2" stroke="#7cc9f2" stroke-width="1.6" />
          </svg>
          宿舍用电安全共治平台
        </span>
        <h1>让每一度电，<br />都<em>有迹可循</em>。</h1>
        <p>从实时监测、5 秒识别分闸，到证据回溯与安全学习，把一次隐患处置变成一次可复盘的闭环。</p>
      </div>

      <div class="features">
        <div class="feature">
          <div class="fi">
            <svg viewBox="0 0 24 24" fill="none"><path d="M3 15.5 8 10l4 4 5-6 4 4" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" /><path d="M3 20h18" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" opacity=".5" /></svg>
          </div>
          <div><b>实时感知每一间宿舍</b><span>功率曲线 5 秒刷新，异常负载即时定位到房间。</span></div>
        </div>
        <div class="feature">
          <div class="fi">
            <svg viewBox="0 0 24 24" fill="none"><path d="M12 3 20 6v5.3c0 4.9-3.3 8.4-8 9.9-4.7-1.5-8-5-8-9.9V6l8-3Z" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" /><path d="m8.8 12 2.2 2.2 4.4-4.4" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" /></svg>
          </div>
          <div><b>危险负载自动撤除</b><span>阻性负载超过阈值，5 秒内分闸并在 30 秒后安全恢复。</span></div>
        </div>
        <div class="feature">
          <div class="fi">
            <svg viewBox="0 0 24 24" fill="none"><path d="M6 3.8h8.4L19 8.4v11.8H6V3.8Z" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" /><path d="M14 3.8v5h5M9 13h6M9 16.5h4" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" /></svg>
          </div>
          <div><b>证据与学习形成闭环</b><span>每一次告警可追溯、可申诉，也能转化为一次安全学习。</span></div>
        </div>
      </div>

      <div class="metrics">
        <div class="metric"><div class="v num">20<i>间</i></div><div class="l">1 号楼宿舍实时接入</div></div>
        <div class="metric"><div class="v num">5<i>秒</i></div><div class="l">异常识别到自动分闸</div></div>
        <div class="metric"><div class="v num">100<i>%</i></div><div class="l">告警处置闭环率</div></div>
      </div>

      <svg class="deco" viewBox="0 0 720 720" fill="none" aria-hidden="true">
        <circle cx="470" cy="300" r="250" stroke="rgba(124,201,242,.10)" stroke-width="1" />
        <circle cx="470" cy="300" r="180" stroke="rgba(124,201,242,.12)" stroke-width="1" />
        <circle cx="470" cy="300" r="110" stroke="rgba(124,201,242,.16)" stroke-width="1" />
        <circle cx="470" cy="300" r="4" fill="#7cc9f2" opacity=".8" />
        <path d="M220 300h250" stroke="rgba(124,201,242,.10)" stroke-width="1" />
        <path d="M470 60v480" stroke="rgba(124,201,242,.10)" stroke-width="1" />
        <path d="M220 300a250 250 0 0 1 63-166" stroke="rgba(124,201,242,.35)" stroke-width="1.5" stroke-linecap="round" />
        <circle cx="283" cy="134" r="3.5" fill="#7cc9f2" />
      </svg>

      <svg class="wave" viewBox="0 0 720 190" fill="none" preserveAspectRatio="none" aria-hidden="true">
        <defs>
          <linearGradient id="wgrad" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0%" stop-color="#38bdf8" stop-opacity=".20" />
            <stop offset="100%" stop-color="#38bdf8" stop-opacity="0" />
          </linearGradient>
        </defs>
        <path d="M0 150 L120 150 L132 150 L138 74 L144 150 L156 150 L190 150 L200 148 L205 112 L210 148 L224 150 L320 150 L332 150 L338 40 L344 150 L356 150 L420 150 L430 147 L436 96 L442 147 L456 150 L560 150 L572 150 L578 22 L584 150 L596 150 L700 150 L720 150 L720 190 L0 190 Z" fill="url(#wgrad)" />
        <path d="M0 150 L120 150 L132 150 L138 74 L144 150 L156 150 L190 150 L200 148 L205 112 L210 148 L224 150 L320 150 L332 150 L338 40 L344 150 L356 150 L420 150 L430 147 L436 96 L442 147 L456 150 L560 150 L572 150 L578 22 L584 150 L596 150 L700 150 L720 150" stroke="rgba(124,201,242,.55)" stroke-width="1.5" />
      </svg>
    </section>

    <!-- 右：表单 -->
    <section class="form-panel">
      <div class="form-wrap">
        <div class="mobile-brand" aria-hidden="true">
          <span class="mb-logo">安</span>
          <span><b>安宿</b><i>ANSU</i></span>
        </div>
        <span class="env"><span class="env-dot" />演示环境 · Demo</span>
        <h2>进入安全大屏</h2>
        <p class="sub">选择你的身份，查看与你相关的用电数据。</p>

        <div class="field">
          <label>登录角色</label>
          <div class="seg" role="radiogroup" aria-label="登录角色" @keydown="onRoleKey">
            <button role="radio" data-role="student" :aria-checked="role === 'student'" :class="{ on: role === 'student' }" @click="selectRole('student')">
              <svg viewBox="0 0 24 24" fill="none"><circle cx="12" cy="8" r="3.4" stroke="currentColor" stroke-width="1.7" /><path d="M5 20c.6-3.6 3.4-5.5 7-5.5s6.4 1.9 7 5.5" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" /></svg>
              学生
            </button>
            <button role="radio" data-role="manager" :aria-checked="role === 'manager'" :class="{ on: role === 'manager' }" @click="selectRole('manager')">
              <svg viewBox="0 0 24 24" fill="none"><path d="M4 20V9.5L12 4l8 5.5V20" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" /><path d="M9 20v-5h6v5" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" /></svg>
              宿管
            </button>
            <button role="radio" data-role="admin" :aria-checked="role === 'admin'" :class="{ on: role === 'admin' }" @click="selectRole('admin')">
              <svg viewBox="0 0 24 24" fill="none"><path d="M12 3 20 6v5.3c0 4.9-3.3 8.4-8 9.9-4.7-1.5-8-5-8-9.9V6l8-3Z" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" /><path d="M9.4 11.8 11.4 14l3.5-4" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" /></svg>
              管理员
            </button>
          </div>
          <div class="more" role="radiogroup" aria-label="其他演示身份" @keydown="onRoleKey">
            <span>其他演示身份</span>
            <button
              v-for="item in moreRoles"
              :key="item.value"
              role="radio"
              :data-role="item.value"
              :aria-checked="role === item.value"
              :class="{ on: role === item.value }"
              @click="selectRole(item.value)"
            >
              {{ item.label }}
            </button>
          </div>
          <p class="role-hint">{{ roleHint }}</p>
        </div>

        <div v-if="role === 'student'" class="field">
          <label for="dorm-input">宿舍号</label>
          <div class="input" :class="{ focus: dormFocused, invalid: dormError }">
            <svg viewBox="0 0 24 24" fill="none"><path d="M4 20V9.5L12 4l8 5.5V20" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" /><path d="M9.5 20v-4.5h5V20" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" /></svg>
            <input
              id="dorm-input"
              v-model="dormId"
              class="val num"
              inputmode="numeric"
              maxlength="4"
              :aria-invalid="!!dormError"
              aria-describedby="dorm-error"
              @focus="dormFocused = true"
              @blur="onDormBlur"
              @input="dormError = ''; loginError = ''"
            />
            <span class="hint">1 号楼</span>
          </div>
          <p v-if="dormError" id="dorm-error" class="field-error" role="alert">{{ dormError }}</p>
        </div>

        <div v-if="loginError" ref="errorBanner" class="state-banner" role="alert" tabindex="-1">
          <span>登录失败：{{ loginError }}</span>
          <button class="retry" :disabled="loading" @click="submit()">重试</button>
        </div>

        <button class="submit" :disabled="loading || !canSubmit" @click="submit()">
          <span v-if="loading" class="spinner" aria-hidden="true" />
          {{ loading ? '正在进入…' : '进入演示' }}
          <svg viewBox="0 0 24 24" fill="none"><path d="M5 12h13M13 6.5 18.5 12 13 17.5" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" /></svg>
        </button>

        <p class="note">演示身份仅用于展示数据与流程，<b>不校验密码</b>；正式版将接入学校统一身份认证。</p>

        <div class="quick">
          <div class="q-label">常用演示入口</div>
          <div class="q-row">
            <button class="q" @click="quick('student')"><span class="q-dot danger" />314 · 分闸中</button>
            <button class="q" @click="quick('manager')"><span class="q-dot info" />宿管 · 申诉复核</button>
            <button class="q" @click="quick('admin')"><span class="q-dot ok" />管理员 · 解锁</button>
          </div>
        </div>
      </div>
      <div class="foot">江西水利电力大学 · 学生社区 · 安宿 v1.0</div>
    </section>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from '../utils/feedback'
import { useAuthStore } from '../stores/auth'

const router = useRouter()
const auth = useAuthStore()

const role = ref('student')
const dormId = ref('314')
const loading = ref(false)
const dormFocused = ref(false)
const dormError = ref('')
const loginError = ref('')
const errorBanner = ref<HTMLElement | null>(null)

const ROLE_HINTS: Record<string, string> = {
  student: '看本宿舍告警、恢复倒计时、安全学习与报修',
  manager: '处理申诉、接报修工单、查看大屏与通知',
  admin: '安全大屏、规定库、出题与数据分析',
  counselor: '重点宿舍、未闭环告警与学习情况，只读',
  repair: '只看派给自己的工单，开始/完成处理',
  guest: '只读大屏与统计，适合评委快速浏览',
}
const roleHint = computed(() => ROLE_HINTS[role.value] || '')
const canSubmit = computed(() => role.value !== 'student' || !validateDorm())

function validateDorm() {
  if (role.value !== 'student') return ''
  const value = dormId.value.trim()
  if (!value) return '请填写宿舍号'
  if (!/^\d{3,4}$/.test(value)) return '宿舍号为 3–4 位数字，例如 314'
  return ''
}

function onDormBlur() {
  dormFocused.value = false
  dormError.value = validateDorm()
}

const ROLE_ORDER = ['student', 'manager', 'admin', 'counselor', 'repair', 'guest']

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

const moreRoles = [
  { label: '辅导员', value: 'counselor' },
  { label: '维修工', value: 'repair' },
  { label: '访客', value: 'guest' },
]

async function submit(target?: string) {
  if (loading.value) return
  loginError.value = ''
  if (role.value === 'student') {
    dormError.value = validateDorm()
    if (dormError.value) return
  }
  loading.value = true
  try {
    const user = await auth.loginDemo(
      role.value,
      role.value === 'student' ? Number(dormId.value.trim()) : undefined,
    )
    ElMessage.success(`已进入：${user.display_name}`)
    const path = target
      || (user.role === 'student' ? '/m/home'
        : user.role === 'manager' ? '/admin/appeals'
          : user.role === 'repair' ? '/repair/workbench'
            : user.role === 'counselor' ? '/counselor/overview'
              : '/admin/dashboard')
    await router.push(path)
  } catch (error: any) {
    loginError.value = error?.response?.data?.message || '演示身份切换失败，请检查后端是否启动'
    await nextTick()
    errorBanner.value?.focus()
  } finally {
    loading.value = false
  }
}

async function quick(kind: 'student' | 'manager' | 'admin') {
  selectRole(kind)
  if (kind === 'student') dormId.value = '314'
  await submit(kind === 'student' ? '/m/home' : kind === 'manager' ? '/admin/appeals' : '/admin/dashboard')
}
</script>

<style scoped>
.login {
  display: grid;
  grid-template-columns: 1.18fr 1fr;
  min-height: 100dvh;
  background: #fbfcfe;
}

/* ---------- 左：品牌 ---------- */
.brand-panel {
  position: relative;
  overflow: hidden;
  padding: 56px 6%;
  color: #fff;
  display: flex;
  flex-direction: column;
  background: radial-gradient(120% 120% at 8% 0%, #17497e 0%, #0b2545 46%, #071a33 100%);
}
.brand-panel::after {
  content: '';
  position: absolute;
  inset: 0;
  background-image: radial-gradient(rgba(255, 255, 255, 0.1) 1px, transparent 1px);
  background-size: 26px 26px;
  opacity: 0.5;
  -webkit-mask-image: radial-gradient(70% 60% at 30% 30%, #000 0%, transparent 78%);
  mask-image: radial-gradient(70% 60% at 30% 30%, #000 0%, transparent 78%);
}
.brand-row {
  display: flex;
  align-items: center;
  gap: 12px;
  position: relative;
  z-index: 2;
}
.logo {
  width: 38px;
  height: 38px;
  border-radius: 12px;
  display: grid;
  place-items: center;
  background: rgba(255, 255, 255, 0.12);
  box-shadow: inset 0 0 0 1px rgba(255, 255, 255, 0.18), 0 8px 24px rgba(0, 0, 0, 0.2);
  flex: none;
}
.logo svg {
  width: 22px;
  height: 22px;
}
.brand-row .name {
  font-size: 17px;
  font-weight: 600;
  letter-spacing: 0.4px;
}
.brand-row .en {
  font-size: 10px;
  letter-spacing: 3.6px;
  color: rgba(255, 255, 255, 0.5);
  margin-top: 1px;
}

.hero {
  position: relative;
  z-index: 2;
  margin-top: 86px;
  max-width: 540px;
}
.eyebrow {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  height: 28px;
  padding: 0 12px;
  border-radius: 99px;
  background: rgba(56, 189, 248, 0.1);
  border: 1px solid rgba(56, 189, 248, 0.22);
  color: #9bd8f7;
  font-size: 12px;
  letter-spacing: 0.3px;
}
.hero h1 {
  margin: 22px 0 0;
  font-size: clamp(34px, 3.4vw, 46px);
  line-height: 1.24;
  font-weight: 600;
  letter-spacing: -1.2px;
}
.hero h1 em {
  font-style: normal;
  color: #6fc3f0;
}
.hero p {
  margin: 18px 0 0;
  max-width: 440px;
  font-size: 15px;
  line-height: 1.75;
  color: rgba(255, 255, 255, 0.62);
}

.features {
  position: relative;
  z-index: 2;
  margin-top: 46px;
  display: flex;
  flex-direction: column;
  gap: 18px;
}
.feature {
  display: flex;
  align-items: flex-start;
  gap: 14px;
}
.fi {
  width: 38px;
  height: 38px;
  border-radius: 11px;
  flex: none;
  display: grid;
  place-items: center;
  background: rgba(255, 255, 255, 0.07);
  border: 1px solid rgba(255, 255, 255, 0.1);
  color: #8fd0f5;
}
.fi svg {
  width: 19px;
  height: 19px;
}
.feature b {
  display: block;
  font-size: 14px;
  font-weight: 600;
  letter-spacing: 0.1px;
}
.feature span {
  display: block;
  margin-top: 2px;
  font-size: 12.5px;
  color: rgba(255, 255, 255, 0.5);
  line-height: 1.6;
}

.metrics {
  position: relative;
  z-index: 2;
  margin-top: auto;
  padding-top: 26px;
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  border-top: 1px solid rgba(255, 255, 255, 0.1);
}
.metric {
  padding-right: 18px;
}
.metric + .metric {
  border-left: 1px solid rgba(255, 255, 255, 0.1);
  padding-left: 26px;
}
.metric .v {
  font-size: 30px;
  font-weight: 600;
  letter-spacing: -1px;
  line-height: 1.1;
}
.metric .v i {
  font-style: normal;
  font-size: 14px;
  font-weight: 500;
  color: rgba(255, 255, 255, 0.5);
  margin-left: 3px;
}
.metric .l {
  margin-top: 7px;
  font-size: 12px;
  color: rgba(255, 255, 255, 0.45);
}
.deco {
  position: absolute;
  z-index: 1;
  right: -160px;
  top: 120px;
  width: 720px;
  height: 720px;
  opacity: 0.9;
  pointer-events: none;
}
.wave {
  position: absolute;
  left: 0;
  right: 0;
  bottom: 118px;
  z-index: 1;
  height: 190px;
  opacity: 0.55;
  pointer-events: none;
}

/* ---------- 右：表单 ---------- */
.form-panel {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 48px 24px;
  background: #fbfcfe;
}
.form-panel::before {
  content: '';
  position: absolute;
  inset: 0;
  background: radial-gradient(60% 50% at 70% 20%, rgba(29, 78, 216, 0.05), transparent 70%);
}
.form-wrap {
  position: relative;
  width: min(372px, 100%);
}
.env {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 11.5px;
  color: var(--muted);
  background: #fff;
  border: 1px solid var(--line);
  border-radius: 99px;
  padding: 4px 10px;
}
.env-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--success);
  box-shadow: 0 0 0 3px rgba(21, 128, 61, 0.13);
}
.form-wrap h2 {
  margin: 22px 0 0;
  font-size: 28px;
  line-height: 1.3;
  font-weight: 600;
  letter-spacing: -0.6px;
}
.sub {
  margin: 8px 0 0;
  font-size: 13px;
  color: var(--muted);
}
.field {
  margin-top: 26px;
}
.field label {
  display: block;
  font-size: 12px;
  font-weight: 500;
  color: var(--ink-2);
  margin-bottom: 8px;
}
.seg {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 4px;
  background: #eef2f7;
  border-radius: 12px;
  padding: 4px;
}
.seg button {
  height: 44px;
  border: 0;
  border-radius: 9px;
  background: transparent;
  color: var(--ink-2);
  font-size: 13px;
  font-weight: 500;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  cursor: pointer;
  transition: background 0.18s ease, color 0.18s ease, box-shadow 0.18s ease;
}
.seg button:focus-visible,
.more button:focus-visible,
.submit:focus-visible,
.input input:focus-visible {
  outline: 2px solid var(--accent);
  outline-offset: 2px;
}
.seg button svg {
  width: 15px;
  height: 15px;
  opacity: 0.7;
}
.seg button.on {
  background: #fff;
  color: var(--accent);
  box-shadow: 0 2px 6px rgba(11, 37, 69, 0.1);
  font-weight: 600;
}
.seg button.on svg {
  opacity: 1;
}
.more {
  margin-top: 10px;
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  font-size: 11.5px;
  color: var(--faint);
}
.more button {
  border: 1px solid var(--line);
  background: #fff;
  color: var(--ink-2);
  border-radius: 999px;
  padding: 3px 10px;
  font-size: 12px;
  cursor: pointer;
}
.more button.on {
  border-color: var(--accent);
  color: var(--accent);
  background: var(--accent-soft);
}
.more button {
  min-height: 32px;
}
.role-hint {
  margin: 8px 0 0;
  min-height: 17px;
  font-size: 11px;
  line-height: 1.5;
  color: var(--faint);
}
.field-error {
  margin: 6px 0 0;
  font-size: 11px;
  color: var(--danger);
}
.state-banner {
  margin-top: 16px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 10px 12px;
  border-radius: var(--radius-md);
  background: var(--danger-soft);
  border: 1px solid #f5c2c2;
  color: #8f1111;
  font-size: var(--text-sm);
  line-height: 1.5;
}
.state-banner:focus-visible {
  outline: 2px solid var(--danger);
  outline-offset: 2px;
}
.retry {
  flex: none;
  min-height: 30px;
  padding: 0 12px;
  border: 0;
  border-radius: var(--radius-sm);
  background: #fff;
  color: var(--danger);
  font-size: 11.5px;
  cursor: pointer;
}
.retry:disabled {
  opacity: 0.6;
  cursor: progress;
}
.retry:focus-visible {
  outline: 2px solid var(--danger);
  outline-offset: 2px;
}
.spinner {
  width: 14px;
  height: 14px;
  border-radius: 50%;
  border: 2px solid rgba(255, 255, 255, 0.45);
  border-top-color: #fff;
  animation: spin 0.8s linear infinite;
}
@keyframes spin {
  to { transform: rotate(360deg); }
}
.mobile-brand {
  display: none;
  align-items: center;
  gap: 9px;
  margin-bottom: 16px;
}
.mb-logo {
  width: 34px;
  height: 34px;
  border-radius: 10px;
  background: #0f2a4a;
  color: #fff;
  display: grid;
  place-items: center;
  font-size: 16px;
  font-weight: 700;
}
.mobile-brand b {
  display: block;
  font-size: 14px;
  letter-spacing: 0.5px;
}
.mobile-brand i {
  display: block;
  font-style: normal;
  font-size: 9px;
  letter-spacing: 2px;
  color: var(--faint);
}
@media (prefers-reduced-motion: reduce) {
  .seg button,
  .spinner {
    transition: none !important;
    animation: none !important;
  }
}

.input {
  height: 48px;
  border-radius: 12px;
  background: #fff;
  border: 1px solid var(--line);
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 0 14px;
  box-shadow: var(--shadow-1);
}
.input.focus {
  border-color: var(--accent);
  box-shadow: 0 0 0 3px rgba(29, 78, 216, 0.12);
}
.input svg {
  width: 17px;
  height: 17px;
  color: var(--faint);
  flex: none;
}
.input .val {
  flex: 1;
  min-width: 0;
  border: 0;
  outline: 0;
  background: transparent;
  font-size: 15px;
  font-weight: 600;
  letter-spacing: 0.3px;
  color: var(--ink);
}
.input .hint {
  font-size: 11.5px;
  color: var(--faint);
}

.submit {
  margin-top: 26px;
  width: 100%;
  height: 50px;
  border: 0;
  border-radius: 12px;
  background: linear-gradient(180deg, #2b62ea, #1d4ed8);
  color: #fff;
  font-size: 15px;
  font-weight: 600;
  letter-spacing: 0.2px;
  cursor: pointer;
  box-shadow: 0 12px 26px rgba(29, 78, 216, 0.26);
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
}
.submit:disabled {
  opacity: 0.72;
  cursor: progress;
}
.submit svg {
  width: 17px;
  height: 17px;
}

.note {
  margin: 16px 0 0;
  font-size: 11.5px;
  line-height: 1.7;
  color: var(--faint);
}
.note b {
  color: var(--ink-2);
  font-weight: 500;
}

.quick {
  margin-top: 26px;
  padding-top: 20px;
  border-top: 1px dashed var(--line);
}
.q-label {
  font-size: 11.5px;
  color: var(--faint);
}
.q-row {
  margin-top: 10px;
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}
.q {
  font-size: 12px;
  color: var(--ink-2);
  background: #fff;
  border: 1px solid var(--line);
  border-radius: 999px;
  padding: 5px 11px;
  display: inline-flex;
  gap: 6px;
  align-items: center;
  cursor: pointer;
}
.q:hover {
  border-color: #c6d3e2;
}
.q-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
}
.q-dot.danger { background: var(--danger); }
.q-dot.info { background: var(--info); }
.q-dot.ok { background: var(--success); }

.foot {
  position: absolute;
  bottom: 26px;
  left: 0;
  right: 0;
  text-align: center;
  font-size: 11px;
  color: #9aa7b6;
  letter-spacing: 0.2px;
}

/* ---------- 响应式 ---------- */
@media (max-width: 1080px) {
  .login {
    grid-template-columns: 1fr;
  }
  .brand-panel {
    display: none;
  }
  .form-panel {
    min-height: 100dvh;
    padding: 32px 20px 72px;
  }
  .mobile-brand {
    display: flex;
  }
}
@media (max-width: 480px) {
  .form-wrap h2 {
    font-size: 24px;
  }
  .seg button {
    font-size: 12px;
  }
}
</style>
