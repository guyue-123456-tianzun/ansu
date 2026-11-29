<template>
  <div class="login">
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
        <span class="eyebrow"><i class="pulse" />宿舍用电安全共治平台</span>
        <h1>让每一度电，<br />都<em>有迹可循</em>。</h1>
        <p>实时感知、5 秒识别分闸，把一次隐患处置变成可复盘的闭环。</p>
      </div>

      <div class="glass">
        <div class="glass-head">
          <span class="live"><i class="pulse cyan" />实时监测中</span>
          <span class="glass-tag">1 号楼</span>
        </div>
        <div class="glass-metrics">
          <div><b class="num">20</b><span>间宿舍</span></div>
          <div><b class="num">5<i>s</i></b><span>识别到分闸</span></div>
          <div><b class="num">100<i>%</i></b><span>处置闭环</span></div>
        </div>
        <svg class="glass-wave" viewBox="0 0 420 56" fill="none" preserveAspectRatio="none" aria-hidden="true">
          <defs>
            <linearGradient id="gw" x1="0" y1="0" x2="0" y2="1">
              <stop offset="0%" stop-color="#62c8ff" stop-opacity=".3" />
              <stop offset="100%" stop-color="#62c8ff" stop-opacity="0" />
            </linearGradient>
          </defs>
          <path d="M0 46 L120 46 L132 46 L138 30 L144 46 L156 46 L210 46 L222 44 L228 18 L234 44 L246 46 L320 46 L332 46 L338 36 L344 46 L356 46 L420 46 L420 56 L0 56 Z" fill="url(#gw)" />
          <path d="M0 46 L120 46 L132 46 L138 30 L144 46 L156 46 L210 46 L222 44 L228 18 L234 44 L246 46 L320 46 L332 46 L338 36 L344 46 L356 46 L420 46" stroke="#7cc9f2" stroke-width="1.3" opacity=".65" />
        </svg>
      </div>

      <div class="features">
        <div class="feature">
          <span class="fi">
            <svg viewBox="0 0 24 24" fill="none"><path d="M3 15.5 8 10l4 4 5-6 4 4" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" /><path d="M3 20h18" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" opacity=".5" /></svg>
          </span>
          <div><b>异常负载自动撤除</b><span>阻性超过阈值 5 秒内分闸，30 秒后安全恢复。</span></div>
        </div>
        <div class="feature">
          <span class="fi">
            <svg viewBox="0 0 24 24" fill="none"><path d="M6 3.8h8.4L19 8.4v11.8H6V3.8Z" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" /><path d="M14 3.8v5h5M9 13h6M9 16.5h4" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" /></svg>
          </span>
          <div><b>证据与学习形成闭环</b><span>告警可追溯、可申诉，也能转化为一次安全学习。</span></div>
        </div>
        <div class="feature">
          <span class="fi">
            <svg viewBox="0 0 24 24" fill="none"><circle cx="8" cy="9" r="2.6" stroke="currentColor" stroke-width="1.7" /><circle cx="16.5" cy="10.5" r="2.2" stroke="currentColor" stroke-width="1.7" /><path d="M3 19c.5-2.8 2.5-4.3 5-4.3s4.5 1.5 5 4.3M13 19c.3-2.2 1.8-3.5 3.7-3.5 2 0 3.5 1.3 3.8 3.5" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" /></svg>
          </span>
          <div><b>三方协同处置</b><span>宿管复核、维修接单、辅导员关注，职责清晰不越位。</span></div>
        </div>
      </div>

      <div class="brand-foot">江西水利电力大学 · 学生社区 · 安宿 v1.0</div>

      <svg class="deco" viewBox="0 0 720 720" fill="none" aria-hidden="true">
        <circle cx="520" cy="260" r="260" stroke="rgba(124,201,242,.08)" stroke-width="1" />
        <circle cx="520" cy="260" r="170" stroke="rgba(124,201,242,.1)" stroke-width="1" />
        <path d="M250 260h270M520 20v480" stroke="rgba(124,201,242,.06)" stroke-width="1" />
      </svg>
    </section>

    <section class="form-panel">
      <div class="mobile-brand">
        <div class="mb-logo">
          <svg viewBox="0 0 24 24" fill="none"><path d="M12 2.5 20 6v5.4c0 5-3.4 8.6-8 10.1-4.6-1.5-8-5.1-8-10.1V6l8-3.5Z" stroke="#fff" stroke-width="1.5" stroke-linejoin="round" /><path d="M12.6 7.4 9.2 12.6h2.6l-.7 4 3.7-5.5h-2.6l.4-3.7Z" fill="#7cc9f2" /></svg>
        </div>
        <div class="mb-text"><b>安宿</b><span>宿舍用电安全共治平台</span></div>
      </div>

      <div class="form-card">
        <div class="step-row">
          <span class="step">DEMO ACCESS · 01</span>
          <span class="env"><i />演示环境</span>
        </div>
        <h2>进入安宿</h2>
        <p class="sub">选择身份，查看与你相关的用电数据。</p>

        <div class="field">
          <div class="field-label"><label>登录身份</label><span>6 个演示角色</span></div>
          <div class="role-cards" role="radiogroup" aria-label="登录角色" @keydown="onRoleKey">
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
            <button
              type="button"
              role="radio"
              data-role="admin"
              :aria-checked="role === 'admin'"
              :class="{ on: role === 'admin' }"
              @click="selectRole('admin')"
            >
              <span class="rc-ic"><svg viewBox="0 0 24 24" fill="none"><path d="M12 3 20 6v5.3c0 4.9-3.3 8.4-8 9.9-4.7-1.5-8-5-8-9.9V6l8-3Z" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" /><path d="M9.4 11.8 11.4 14l3.5-4" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" /></svg></span>
              <b>管理员</b><span>规定 · 出题 · 数据</span>
            </button>
          </div>
          <div class="more" role="radiogroup" aria-label="其他演示身份" @keydown="onRoleKey">
            <span>其他身份</span>
            <button
              v-for="item in moreRoles"
              :key="item.value"
              type="button"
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
          <div class="field-label"><label for="dorm-input">宿舍号</label><span>1 号楼</span></div>
          <div class="input" :class="{ focus: dormFocused, invalid: dormError }">
            <svg viewBox="0 0 24 24" fill="none"><path d="M4 20V9.5L12 4l8 5.5V20" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" /><path d="M9.5 20v-4.5h5V20" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" /></svg>
            <input
              id="dorm-input"
              v-model="dormId"
              class="val num"
              inputmode="numeric"
              maxlength="4"
              placeholder="314"
              :aria-invalid="!!dormError"
              aria-describedby="dorm-error"
              @focus="dormFocused = true"
              @blur="onDormBlur"
              @input="dormError = ''; loginError = ''"
            />
            <span class="hint">间</span>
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
          <svg v-if="!loading" viewBox="0 0 24 24" fill="none"><path d="M5 12h13M13 6.5 18.5 12 13 17.5" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" /></svg>
        </button>

        <p class="note">演示身份仅用于展示数据与流程，<b>不校验密码</b>；正式版将接入学校统一身份认证。</p>

        <div class="quick">
          <div class="q-label">快速进入</div>
          <div class="q-row">
            <button class="q" @click="quick('student')"><i class="q-dot danger" />314 · 分闸中</button>
            <button class="q" @click="quick('manager')"><i class="q-dot info" />宿管 · 申诉复核</button>
            <button class="q" @click="quick('admin')"><i class="q-dot ok" />管理员 · 解锁</button>
          </div>
        </div>
      </div>

      <div class="foot">安宿 v1.0 · 仅用于教学演示</div>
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
  --brand-ink: #0f1a21;
  --paper: #f2efe8;
  --surface: #fbf9f4;
  --line-dark: rgba(255, 255, 255, 0.13);
  --line-ink: rgba(20, 32, 40, 0.14);
  --orange: #c2410c;
  --orange-deep: #9a3412;
  min-height: 100dvh;
  display: grid;
  grid-template-columns: minmax(0, 1.02fr) minmax(0, 0.98fr);
  background: var(--paper);
}
.brand-panel {
  position: relative;
  overflow: hidden;
  display: flex;
  flex-direction: column;
  padding: 46px 56px 30px;
  color: #edf3f6;
  background: var(--brand-ink);
  border-right: 1px solid rgba(0, 0, 0, 0.25);
}
.brand-panel::before {
  content: 'ANSU';
  position: absolute;
  left: -14px;
  bottom: -54px;
  font-family: Georgia, 'Times New Roman', serif;
  font-size: 226px;
  line-height: 1;
  letter-spacing: -12px;
  color: rgba(255, 255, 255, 0.035);
  pointer-events: none;
}
.brand-panel::after {
  content: '';
  position: absolute;
  left: 0;
  top: 0;
  width: 4px;
  height: 100%;
  background: var(--orange);
}
.deco {
  display: none;
}
.brand-row {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: center;
  gap: 11px;
}
.logo {
  width: 34px;
  height: 34px;
  border-radius: 7px;
  background: transparent;
  border: 1px solid rgba(255, 255, 255, 0.26);
  display: grid;
  place-items: center;
}
.logo svg {
  width: 22px;
  height: 22px;
}
.name {
  font-size: 15px;
  font-weight: 600;
  letter-spacing: 1.5px;
}
.en {
  margin-top: 2px;
  font-family: Consolas, ui-monospace, monospace;
  font-size: 8px;
  letter-spacing: 2px;
  color: rgba(237, 243, 246, 0.7);
}
.hero {
  position: relative;
  z-index: 1;
  margin-top: 66px;
  max-width: 460px;
}
.eyebrow {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  font-family: Consolas, ui-monospace, monospace;
  font-size: 10px;
  letter-spacing: 1.4px;
  color: #f0a06a;
}
.pulse {
  width: 6px;
  height: 6px;
  background: var(--orange);
  box-shadow: none;
  border-radius: 1px;
}
.pulse.cyan {
  background: var(--orange);
  box-shadow: none;
}
.hero h1 {
  margin: 18px 0 0;
  font-size: clamp(36px, 3.7vw, 48px);
  line-height: 1.2;
  font-weight: 600;
  letter-spacing: -1.6px;
  color: #f2f7f9;
}
.hero h1 em {
  font-style: normal;
  color: #f0a06a;
  box-shadow: inset 0 -0.28em 0 rgba(194, 65, 12, 0.18);
}
.hero p {
  margin: 18px 0 0;
  max-width: 380px;
  font-size: 12.5px;
  line-height: 1.85;
  color: rgba(237, 243, 246, 0.7);
}
.glass {
  position: relative;
  z-index: 1;
  margin-top: 34px;
  max-width: 460px;
  padding: 16px 0 10px;
  border-radius: 0;
  background: transparent;
  border-top: 1px solid var(--line-dark);
  border-bottom: 1px solid var(--line-dark);
  backdrop-filter: none;
}
.glass-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.live {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  font-family: Consolas, ui-monospace, monospace;
  font-size: 9.5px;
  letter-spacing: 1px;
  color: rgba(237, 243, 246, 0.68);
}
.glass-tag {
  font-family: Consolas, ui-monospace, monospace;
  font-size: 9px;
  color: rgba(237, 243, 246, 0.68);
}
.glass-metrics {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  margin-top: 14px;
}
.glass-metrics div {
  padding-left: 16px;
  border-left: 1px solid var(--line-dark);
}
.glass-metrics div:first-child {
  padding-left: 0;
  border-left: 0;
}
.glass-metrics b {
  display: block;
  font-family: Consolas, ui-monospace, monospace;
  font-size: 26px;
  font-weight: 500;
  letter-spacing: -0.5px;
  color: #f2f7f9;
}
.glass-metrics b i {
  font-style: normal;
  font-size: 10px;
  margin-left: 2px;
  color: rgba(237, 243, 246, 0.62);
}
.glass-metrics span {
  display: block;
  margin-top: 3px;
  font-size: 9.5px;
  color: rgba(237, 243, 246, 0.62);
}
.glass-wave {
  display: block;
  width: 100%;
  height: 40px;
  margin-top: 10px;
}
.glass-wave path:first-of-type {
  display: none;
}
.glass-wave path:last-of-type {
  stroke: rgba(240, 160, 106, 0.55);
}
.features {
  position: relative;
  z-index: 1;
  display: grid;
  gap: 0;
  margin-top: 24px;
  max-width: 460px;
  counter-reset: feature;
}
.feature {
  position: relative;
  display: flex;
  gap: 0;
  padding: 13px 0 13px 30px;
  border-top: 1px solid rgba(255, 255, 255, 0.07);
}
.feature:first-child {
  border-top: 0;
}
.feature::before {
  counter-increment: feature;
  content: '0' counter(feature);
  position: absolute;
  left: 0;
  top: 15px;
  font-family: Consolas, ui-monospace, monospace;
  font-size: 9.5px;
  color: var(--orange);
}
.fi {
  display: none;
}
.feature b {
  display: block;
  font-size: 12px;
  font-weight: 500;
  color: rgba(242, 247, 249, 0.88);
}
.feature span {
  display: block;
  margin-top: 4px;
  font-size: 10.5px;
  line-height: 1.65;
  color: rgba(237, 243, 246, 0.66);
}
.brand-foot {
  position: relative;
  z-index: 1;
  margin-top: auto;
  padding-top: 26px;
  font-family: Consolas, ui-monospace, monospace;
  font-size: 9px;
  letter-spacing: 0.6px;
  color: rgba(237, 243, 246, 0.68);
}
.form-panel {
  position: relative;
  display: flex;
  flex-direction: column;
  justify-content: center;
  padding: 44px clamp(24px, 4.5vw, 72px);
  background-color: var(--paper);
  background-image: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='140' height='140'%3E%3Cfilter id='n'%3E%3CfeTurbulence type='fractalNoise' baseFrequency='.85' numOctaves='2'/%3E%3C/filter%3E%3Crect width='140' height='140' filter='url(%23n)' opacity='.028'/%3E%3C/svg%3E");
}
.form-card {
  width: 100%;
  max-width: 432px;
  margin: 0 auto;
  padding: 30px;
  border-radius: 10px;
  background: var(--surface);
  border: 1px solid var(--line-ink);
  box-shadow: 0 1px 0 rgba(20, 32, 40, 0.04);
}
.step-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.step {
  font-family: Consolas, ui-monospace, monospace;
  font-size: 9px;
  letter-spacing: 1.8px;
  color: var(--orange);
  font-weight: 600;
}
.env {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  height: 21px;
  padding: 0 7px;
  border-radius: 3px;
  background: #e9e4d8;
  color: #46525a;
  font-size: 9px;
}
.env i {
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: #0f766e;
}
.form-card h2 {
  margin: 16px 0 0;
  font-size: 28px;
  line-height: 1.25;
  letter-spacing: -1px;
  font-weight: 600;
  color: #15212a;
}
.sub {
  margin: 7px 0 0;
  font-size: 12px;
  line-height: 1.6;
  color: #46525a;
}
.field {
  margin-top: 22px;
}
.field-label {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  margin-bottom: 8px;
}
.field-label label {
  font-size: 11px;
  font-weight: 600;
  letter-spacing: 0.3px;
  color: #15212a;
}
.field-label span {
  font-family: Consolas, ui-monospace, monospace;
  font-size: 9px;
  color: #5f6d76;
}
.role-cards {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 6px;
}
.role-cards button {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 2px;
  padding: 11px 10px 10px;
  border-radius: 6px;
  border: 1px solid var(--line-ink);
  background: transparent;
  text-align: left;
  cursor: pointer;
  transition: background 0.16s ease, border-color 0.16s ease, color 0.16s ease;
}
.role-cards button:hover {
  border-color: #8a949a;
  background: #f6f2ea;
}
.role-cards button:active {
  transform: none;
}
.role-cards button:focus-visible,
.more button:focus-visible,
.submit:focus-visible,
.input input:focus-visible,
.q:focus-visible,
.retry:focus-visible {
  outline: 2px solid var(--orange);
  outline-offset: 2px;
}
.role-cards button.on {
  background: #15222b;
  border-color: #15222b;
}
.rc-ic {
  width: 22px;
  height: 22px;
  border-radius: 0;
  display: grid;
  place-items: center;
  background: transparent;
  color: #46525a;
}
.rc-ic svg {
  width: 15px;
  height: 15px;
}
.role-cards button.on .rc-ic {
  background: transparent;
  color: #f0a06a;
}
.role-cards b {
  margin-top: 5px;
  font-size: 12px;
  font-weight: 600;
  color: #15212a;
}
.role-cards button.on b {
  color: #f7f3ea;
}
.role-cards button > span:last-child {
  font-size: 8.8px;
  line-height: 1.35;
  color: #5f6d76;
}
.role-cards button.on > span:last-child {
  color: rgba(247, 243, 234, 0.75);
}
.more {
  display: flex;
  align-items: center;
  gap: 5px;
  flex-wrap: wrap;
  margin-top: 9px;
  font-family: Consolas, ui-monospace, monospace;
  font-size: 9px;
  color: #5f6d76;
}
.more > span {
  margin-right: 2px;
}
.more button {
  height: 26px;
  padding: 0 9px;
  border-radius: 3px;
  border: 1px solid transparent;
  background: #efeae0;
  color: #3f4d56;
  font-size: 10px;
  cursor: pointer;
}
.more button:hover {
  background: #e7e0d2;
}
.more button.on {
  border-color: #15222b;
  color: #15222b;
  background: transparent;
}
.role-hint {
  margin: 9px 0 0;
  min-height: 16px;
  font-size: 10.5px;
  line-height: 1.5;
  color: #5f6d76;
}
.input {
  display: flex;
  align-items: center;
  gap: 9px;
  height: 44px;
  padding: 0;
  border-radius: 0;
  border: 0;
  border-bottom: 1px solid var(--line-ink);
  background: transparent;
  color: #5f6d76;
  transition: border-color 0.16s ease;
}
.input.focus {
  border-bottom-color: var(--orange);
  box-shadow: none;
}
.input.invalid {
  border-bottom-color: #b91c1c;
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
  font-family: Consolas, ui-monospace, monospace;
  font-size: 18px;
  font-weight: 500;
  letter-spacing: 2px;
  color: #15212a;
}
.input input::placeholder {
  color: #8b969d;
}
.input .hint {
  font-family: Consolas, ui-monospace, monospace;
  font-size: 9px;
  color: #5f6d76;
}
.field-error {
  margin: 7px 0 0;
  font-size: 10.5px;
  color: #b91c1c;
}
.state-banner {
  margin-top: 16px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 10px 12px;
  border-radius: 6px;
  background: #fbeeee;
  border: 1px solid #e7c4c4;
  color: #8f1111;
  font-size: 11.5px;
  line-height: 1.5;
}
.state-banner:focus-visible {
  outline: 2px solid #b91c1c;
  outline-offset: 2px;
}
.retry {
  flex: none;
  min-height: 28px;
  padding: 0 10px;
  border: 1px solid #e7c4c4;
  border-radius: 4px;
  background: #fff;
  color: #8f1111;
  font-size: 10.5px;
  cursor: pointer;
}
.retry:disabled {
  opacity: 0.6;
  cursor: progress;
}
.submit {
  margin-top: 24px;
  width: 100%;
  height: 48px;
  border: 0;
  border-radius: 6px;
  background: var(--orange);
  color: #fff;
  font-size: 14px;
  font-weight: 600;
  letter-spacing: 0.4px;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  box-shadow: none;
  transition: background 0.16s ease;
}
.submit:hover:not(:disabled) {
  background: var(--orange-deep);
}
.submit:active:not(:disabled) {
  transform: translateY(1px);
}
.submit:disabled {
  opacity: 0.45;
  cursor: not-allowed;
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
  font-size: 10px;
  line-height: 1.7;
  color: #5f6d76;
}
.note b {
  color: #3f4d56;
  font-weight: 600;
}
.quick {
  margin-top: 20px;
  padding-top: 14px;
  border-top: 1px solid rgba(20, 32, 40, 0.1);
}
.q-label {
  font-family: Consolas, ui-monospace, monospace;
  font-size: 9px;
  letter-spacing: 1px;
  color: #5f6d76;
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
  gap: 5px;
  height: 27px;
  padding: 0 9px;
  border-radius: 3px;
  border: 1px solid transparent;
  background: #efeae0;
  color: #3f4d56;
  font-size: 9.5px;
  cursor: pointer;
}
.q:hover {
  background: #e7e0d2;
}
.q-dot {
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: #5f6d76;
}
.q-dot.danger { background: #b91c1c; }
.q-dot.info { background: #1d4ed8; }
.q-dot.ok { background: #0f766e; }
.foot {
  margin: 18px auto 0;
  font-family: Consolas, ui-monospace, monospace;
  font-size: 9px;
  color: #5f6d76;
  text-align: center;
}
.mobile-brand {
  display: none;
  align-items: center;
  gap: 11px;
}
.mb-logo {
  width: 38px;
  height: 38px;
  border-radius: 7px;
  background: transparent;
  border: 1px solid rgba(255, 255, 255, 0.3);
  display: grid;
  place-items: center;
}
.mb-logo svg {
  width: 23px;
  height: 23px;
}
.mb-text b {
  display: block;
  font-size: 15px;
  letter-spacing: 1.5px;
}
.mb-text span {
  display: block;
  margin-top: 2px;
  font-family: Consolas, ui-monospace, monospace;
  font-size: 8.5px;
  letter-spacing: 0.6px;
  color: rgba(237, 243, 246, 0.68);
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
    background-color: var(--paper);
  }
  .mobile-brand {
    display: flex;
    margin: 0 -16px 0;
    padding: 24px 20px 56px;
    color: #edf3f6;
    background: var(--brand-ink);
    border-left: 4px solid var(--orange);
  }
  .form-card {
    margin-top: -34px;
    padding: 24px 18px;
    border-radius: 8px;
    box-shadow: none;
  }
}
@media (max-width: 420px) {
  .role-cards button {
    padding: 10px 8px;
  }
  .role-cards button > span:last-child {
    font-size: 8.4px;
  }
  .form-card h2 {
    font-size: 25px;
  }
}
@media (prefers-reduced-motion: reduce) {
  .role-cards button,
  .submit,
  .input,
  .spinner {
    transition: none !important;
    animation: none !important;
  }
}
</style>
