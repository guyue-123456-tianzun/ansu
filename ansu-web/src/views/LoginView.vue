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
  min-height: 100dvh;
  display: grid;
  grid-template-columns: minmax(0, 1.04fr) minmax(0, 0.96fr);
  background: #f4f7fb;
}
.brand-panel {
  position: relative;
  overflow: hidden;
  display: flex;
  flex-direction: column;
  padding: 42px 54px 32px;
  color: #e8f3ff;
  background:
    radial-gradient(900px 520px at 6% -10%, #16476d 0%, rgba(10, 30, 48, 0) 62%),
    linear-gradient(160deg, #0a2036 0%, #0b2742 48%, #071625 100%);
}
.brand-panel::after {
  content: '';
  position: absolute;
  inset: 0;
  background-image: linear-gradient(rgba(255, 255, 255, 0.035) 1px, transparent 1px), linear-gradient(90deg, rgba(255, 255, 255, 0.035) 1px, transparent 1px);
  background-size: 44px 44px;
  mask-image: radial-gradient(circle at 30% 30%, #000 0%, transparent 72%);
  pointer-events: none;
}
.brand-row {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: center;
  gap: 11px;
}
.logo {
  width: 38px;
  height: 38px;
  border-radius: 11px;
  background: linear-gradient(150deg, rgba(124, 201, 242, 0.22), rgba(124, 201, 242, 0.06));
  border: 1px solid rgba(124, 201, 242, 0.28);
  display: grid;
  place-items: center;
}
.logo svg {
  width: 24px;
  height: 24px;
}
.name {
  font-size: 16px;
  font-weight: 650;
  letter-spacing: 1px;
}
.en {
  margin-top: 1px;
  font-size: 8.5px;
  letter-spacing: 2.2px;
  color: rgba(200, 226, 248, 0.5);
}
.hero {
  position: relative;
  z-index: 1;
  margin-top: 58px;
  max-width: 470px;
}
.eyebrow {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  font-size: 10.5px;
  letter-spacing: 1.6px;
  color: #8fd0f5;
}
.pulse {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #4ade80;
  box-shadow: 0 0 0 4px rgba(74, 222, 128, 0.12);
}
.pulse.cyan {
  background: #62c8ff;
  box-shadow: 0 0 0 4px rgba(98, 200, 255, 0.12);
}
.hero h1 {
  margin: 16px 0 0;
  font-size: clamp(36px, 3.8vw, 50px);
  line-height: 1.18;
  font-weight: 650;
  letter-spacing: -1.4px;
}
.hero h1 em {
  font-style: normal;
  color: #7cc9f2;
}
.hero p {
  margin: 16px 0 0;
  max-width: 400px;
  font-size: 13px;
  line-height: 1.8;
  color: rgba(205, 228, 248, 0.68);
}
.glass {
  position: relative;
  z-index: 1;
  margin-top: 30px;
  max-width: 470px;
  padding: 15px 18px 10px;
  border-radius: 18px;
  background: rgba(255, 255, 255, 0.055);
  border: 1px solid rgba(160, 210, 245, 0.16);
  backdrop-filter: blur(12px);
}
.glass-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.live {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  font-size: 10px;
  letter-spacing: 0.8px;
  color: rgba(210, 233, 250, 0.72);
}
.glass-tag {
  font-size: 10px;
  color: rgba(200, 226, 248, 0.45);
}
.glass-metrics {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  margin-top: 12px;
}
.glass-metrics div {
  padding-left: 14px;
  border-left: 1px solid rgba(160, 210, 245, 0.14);
}
.glass-metrics div:first-child {
  padding-left: 0;
  border-left: 0;
}
.glass-metrics b {
  display: block;
  font-size: 22px;
  font-weight: 600;
  letter-spacing: -0.5px;
}
.glass-metrics b i {
  font-style: normal;
  font-size: 10px;
  margin-left: 1px;
  color: rgba(200, 226, 248, 0.55);
}
.glass-metrics span {
  display: block;
  margin-top: 2px;
  font-size: 9.5px;
  color: rgba(200, 226, 248, 0.5);
}
.glass-wave {
  display: block;
  width: 100%;
  height: 42px;
  margin-top: 8px;
}
.features {
  position: relative;
  z-index: 1;
  display: grid;
  gap: 14px;
  margin-top: 28px;
  max-width: 470px;
}
.feature {
  display: flex;
  gap: 12px;
}
.fi {
  width: 30px;
  height: 30px;
  flex: none;
  border-radius: 9px;
  display: grid;
  place-items: center;
  color: #8fd0f5;
  background: rgba(124, 201, 242, 0.1);
  border: 1px solid rgba(124, 201, 242, 0.16);
}
.fi svg {
  width: 15px;
  height: 15px;
}
.feature b {
  display: block;
  font-size: 12px;
  font-weight: 550;
}
.feature span {
  display: block;
  margin-top: 3px;
  font-size: 10.5px;
  line-height: 1.6;
  color: rgba(200, 226, 248, 0.55);
}
.brand-foot {
  position: relative;
  z-index: 1;
  margin-top: auto;
  padding-top: 24px;
  font-size: 9.5px;
  letter-spacing: 0.4px;
  color: rgba(200, 226, 248, 0.35);
}
.deco {
  position: absolute;
  right: -140px;
  bottom: -160px;
  width: 620px;
  height: 620px;
  pointer-events: none;
}
.form-panel {
  position: relative;
  display: flex;
  flex-direction: column;
  justify-content: center;
  padding: 40px clamp(24px, 4.5vw, 72px);
  background:
    radial-gradient(700px 460px at 88% 4%, #e6f0ff 0%, rgba(246, 249, 253, 0) 62%),
    #f6f9fd;
}
.form-card {
  width: 100%;
  max-width: 436px;
  margin: 0 auto;
  padding: 28px;
  border-radius: 22px;
  background: #fff;
  border: 1px solid rgba(15, 42, 74, 0.07);
  box-shadow: 0 24px 64px rgba(11, 37, 69, 0.1);
}
.step-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.step {
  font-size: 9.5px;
  letter-spacing: 2px;
  color: var(--accent);
  font-weight: 600;
}
.env {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  height: 22px;
  padding: 0 8px;
  border-radius: 999px;
  background: #f2f6fb;
  color: var(--muted);
  font-size: 9.5px;
}
.env i {
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: var(--success);
}
.form-card h2 {
  margin: 14px 0 0;
  font-size: 27px;
  line-height: 1.25;
  letter-spacing: -0.8px;
  font-weight: 650;
}
.sub {
  margin: 6px 0 0;
  font-size: 12px;
  line-height: 1.6;
  color: var(--muted);
}
.field {
  margin-top: 20px;
}
.field-label {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  margin-bottom: 8px;
}
.field-label label {
  font-size: 11.5px;
  font-weight: 600;
  color: var(--ink-2);
}
.field-label span {
  font-size: 9.5px;
  color: var(--faint);
}
.role-cards {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 8px;
}
.role-cards button {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 3px;
  padding: 11px 10px;
  border-radius: 13px;
  border: 1px solid var(--line);
  background: #fbfdff;
  text-align: left;
  cursor: pointer;
  transition: border-color 0.18s ease, background 0.18s ease, box-shadow 0.18s ease, transform 0.12s ease;
}
.role-cards button:hover {
  border-color: #b9cdea;
  background: #fff;
}
.role-cards button:active {
  transform: scale(0.985);
}
.role-cards button:focus-visible,
.more button:focus-visible,
.submit:focus-visible,
.input input:focus-visible,
.q:focus-visible,
.retry:focus-visible {
  outline: 2px solid var(--accent);
  outline-offset: 2px;
}
.role-cards button.on {
  border-color: var(--accent);
  background: #f4f8ff;
  box-shadow: 0 8px 20px rgba(29, 78, 216, 0.1);
}
.rc-ic {
  width: 26px;
  height: 26px;
  border-radius: 8px;
  display: grid;
  place-items: center;
  background: #eef3fa;
  color: var(--muted);
}
.rc-ic svg {
  width: 14px;
  height: 14px;
}
.role-cards button.on .rc-ic {
  background: var(--accent);
  color: #fff;
}
.role-cards b {
  margin-top: 3px;
  font-size: 12px;
  font-weight: 600;
  color: var(--ink);
}
.role-cards button > span:last-child {
  font-size: 9px;
  line-height: 1.35;
  color: var(--faint);
}
.more {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
  margin-top: 9px;
  font-size: 10px;
  color: var(--faint);
}
.more > span {
  margin-right: 2px;
}
.more button {
  height: 28px;
  padding: 0 10px;
  border-radius: 999px;
  border: 1px solid var(--line);
  background: #fff;
  color: var(--ink-2);
  font-size: 10.5px;
  cursor: pointer;
}
.more button.on {
  border-color: var(--accent);
  color: var(--accent);
  background: var(--accent-soft);
}
.role-hint {
  margin: 8px 0 0;
  min-height: 16px;
  font-size: 10.5px;
  line-height: 1.5;
  color: var(--faint);
}
.input {
  display: flex;
  align-items: center;
  gap: 9px;
  height: 48px;
  padding: 0 13px;
  border-radius: 12px;
  border: 1px solid var(--line);
  background: #fbfdff;
  color: var(--faint);
  transition: border-color 0.18s ease, box-shadow 0.18s ease;
}
.input.focus {
  border-color: var(--accent);
  box-shadow: 0 0 0 3px rgba(29, 78, 216, 0.1);
}
.input.invalid {
  border-color: var(--danger);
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
  font-size: 16px;
  font-weight: 600;
  letter-spacing: 1px;
  color: var(--ink);
}
.input .hint {
  font-size: 10.5px;
  color: var(--faint);
}
.field-error {
  margin: 6px 0 0;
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
.submit {
  margin-top: 22px;
  width: 100%;
  height: 50px;
  border: 0;
  border-radius: 13px;
  background: #1d4ed8;
  color: #fff;
  font-size: 14px;
  font-weight: 600;
  letter-spacing: 0.3px;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  box-shadow: 0 10px 22px rgba(29, 78, 216, 0.22);
  transition: background 0.18s ease, transform 0.12s ease, box-shadow 0.18s ease;
}
.submit:hover:not(:disabled) {
  background: #1a45c2;
  box-shadow: 0 12px 26px rgba(29, 78, 216, 0.28);
}
.submit:active:not(:disabled) {
  transform: translateY(1px);
}
.submit:disabled {
  opacity: 0.55;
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
  border: 2px solid rgba(255, 255, 255, 0.45);
  border-top-color: #fff;
  animation: spin 0.8s linear infinite;
}
@keyframes spin {
  to { transform: rotate(360deg); }
}
.note {
  margin: 14px 0 0;
  font-size: 10.5px;
  line-height: 1.7;
  color: var(--faint);
}
.note b {
  color: var(--ink-2);
  font-weight: 600;
}
.quick {
  margin-top: 18px;
  padding-top: 14px;
  border-top: 1px solid var(--line-soft);
}
.q-label {
  font-size: 9.5px;
  letter-spacing: 1px;
  color: var(--faint);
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
  height: 28px;
  padding: 0 9px;
  border-radius: 999px;
  border: 1px solid var(--line);
  background: #fff;
  color: var(--ink-2);
  font-size: 10px;
  cursor: pointer;
}
.q:hover {
  border-color: #b9cdea;
  background: #f8fbff;
}
.q-dot {
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: var(--muted);
}
.q-dot.danger { background: var(--danger); }
.q-dot.info { background: var(--info); }
.q-dot.ok { background: var(--success); }
.foot {
  margin: 18px auto 0;
  font-size: 9.5px;
  color: var(--faint);
  text-align: center;
}
.mobile-brand {
  display: none;
  align-items: center;
  gap: 11px;
}
.mb-logo {
  width: 40px;
  height: 40px;
  border-radius: 12px;
  background: rgba(255, 255, 255, 0.12);
  border: 1px solid rgba(255, 255, 255, 0.2);
  display: grid;
  place-items: center;
}
.mb-logo svg {
  width: 24px;
  height: 24px;
}
.mb-text b {
  display: block;
  font-size: 16px;
  letter-spacing: 1px;
}
.mb-text span {
  display: block;
  margin-top: 2px;
  font-size: 9.5px;
  letter-spacing: 0.5px;
  color: rgba(220, 236, 252, 0.7);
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
    background: #f6f9fd;
  }
  .mobile-brand {
    display: flex;
    margin: 0 -16px 0;
    padding: 24px 20px 58px;
    color: #fff;
    background:
      radial-gradient(500px 260px at 12% -20%, #17486f 0%, rgba(10, 30, 48, 0) 70%),
      linear-gradient(150deg, #0a2036, #0b2742 60%, #071625);
  }
  .form-card {
    margin-top: -38px;
    padding: 22px 18px;
    border-radius: 20px;
  }
  .foot {
    color: var(--faint);
  }
}
@media (max-width: 420px) {
  .role-cards button {
    padding: 10px 8px;
  }
  .role-cards button > span:last-child {
    font-size: 8.5px;
  }
  .form-card h2 {
    font-size: 25px;
  }
}
@media (prefers-reduced-motion: reduce) {
  .role-cards button,
  .submit,
  .spinner {
    transition: none !important;
    animation: none !important;
  }
}
</style>
