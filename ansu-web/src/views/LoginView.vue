<template>
  <div class="login">
    <LoginElectronBackground />
    <section class="brand-panel">
      <div class="brand-row">
        <div class="logo">
          <svg viewBox="0 0 24 24" fill="none">
            <path d="M12 2.6 19.6 6v5.2c0 4.8-3.2 8.3-7.6 9.8-4.4-1.5-7.6-5-7.6-9.8V6L12 2.6Z" stroke="#d8efff" stroke-width="1.4" stroke-linejoin="round" opacity=".9" />
            <path d="M12.7 7.2 9 12.7h2.7l-.8 4.2 3.9-5.7h-2.7l.6-4Z" fill="#8fd2ff" />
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
          <span class="glass-tag">1 号楼 · 20 间宿舍</span>
        </div>
        <div class="glass-metrics">
          <div><b class="num">20</b><span>间宿舍</span></div>
          <div><b class="num">5<i>s</i></b><span>识别到分闸</span></div>
          <div><b class="num">100<i>%</i></b><span>处置闭环</span></div>
        </div>
        <svg class="glass-wave" viewBox="0 0 520 80" fill="none" preserveAspectRatio="none" aria-hidden="true">
          <defs>
            <linearGradient id="gw" x1="0" y1="0" x2="0" y2="1">
              <stop offset="0%" stop-color="#6fd0ff" stop-opacity=".32" />
              <stop offset="100%" stop-color="#6fd0ff" stop-opacity="0" />
            </linearGradient>
          </defs>
          <line x1="0" y1="34" x2="520" y2="34" stroke="#8fbde7" stroke-width="1" stroke-dasharray="4 5" opacity=".42" vector-effect="non-scaling-stroke" />
          <path d="M0 67 L42 66 L74 67 L104 64 L136 66 L172 65 L206 67 L240 66 L268 67 L292 65 L300 20 L308 67 L338 66 L372 67 L406 66 L442 67 L478 65 L520 66 L520 80 L0 80 Z" fill="url(#gw)" />
          <path d="M0 67 L42 66 L74 67 L104 64 L136 66 L172 65 L206 67 L240 66 L268 67 L292 65 L300 20 L308 67 L338 66 L372 67 L406 66 L442 67 L478 65 L520 66" stroke="#6fd0ff" stroke-width="1.6" stroke-linejoin="round" vector-effect="non-scaling-stroke" />
          <line x1="300" y1="20" x2="300" y2="67" stroke="#6fd0ff" stroke-width="1" stroke-dasharray="3 4" opacity=".4" vector-effect="non-scaling-stroke" />
          <path class="wave-scan" d="M0 67 L42 66 L74 67 L104 64 L136 66 L172 65 L206 67 L240 66 L268 67 L292 65 L300 20 L308 67 L338 66 L372 67 L406 66 L442 67 L478 65 L520 66" stroke="#bfe9ff" stroke-width="2" stroke-dasharray="5 16" fill="none" opacity=".85" vector-effect="non-scaling-stroke" />
          <circle class="wave-pulse" cx="300" cy="20" r="4" fill="none" stroke="#9adcff" stroke-width="1.5">
            <animate attributeName="r" values="3;9;3" dur="1.8s" repeatCount="indefinite" />
            <animate attributeName="opacity" values=".9;0;.9" dur="1.8s" repeatCount="indefinite" />
          </circle>
          <circle class="wave-runner" r="3" fill="#d9f4ff">
            <animateMotion dur="5.5s" repeatCount="indefinite"
              path="M0 67 L42 66 L74 67 L104 64 L136 66 L172 65 L206 67 L240 66 L268 67 L292 65 L300 20 L308 67 L338 66 L372 67 L406 66 L442 67 L478 65 L520 66" />
          </circle>
          <circle cx="300" cy="20" r="2.6" fill="#9adcff" />
        </svg>
        <div class="glass-cap"><span>负载曲线 · 最近 30 分钟</span><span>虚线为触发阈值</span></div>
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
    </section>

    <section class="form-panel">
      <div class="mobile-brand">
        <div class="mb-logo">
          <svg viewBox="0 0 24 24" fill="none"><path d="M12 2.6 19.6 6v5.2c0 4.8-3.2 8.3-7.6 9.8-4.4-1.5-7.6-5-7.6-9.8V6L12 2.6Z" stroke="#d8efff" stroke-width="1.4" stroke-linejoin="round" opacity=".9" /><path d="M12.7 7.2 9 12.7h2.7l-.8 4.2 3.9-5.7h-2.7l.6-4Z" fill="#8fd2ff" /></svg>
        </div>
        <div class="mb-text"><b>安宿</b><span>宿舍用电安全共治平台</span></div>
      </div>

      <div class="form-card">
        <div class="step-row">
          <span class="step">演示入口</span>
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
  padding: 46px 72px 28px 64px;
  color: #eaf4ff;
  background: linear-gradient(90deg, rgba(3, 15, 32, 0.30) 0%, rgba(3, 15, 32, 0.06) 58%, rgba(3, 15, 32, 0) 100%);
  border-right: 1px solid rgba(160, 210, 255, 0.12);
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
  width: 38px;
  height: 38px;
  border-radius: 11px;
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
  font-size: 16px;
  font-weight: 600;
  letter-spacing: 2px;
  color: #f4faff;
}
.en {
  margin-top: 3px;
  font-size: 8.5px;
  letter-spacing: 2.4px;
  font-weight: 500;
  color: #dfeeff;
}
.hero {
  position: relative;
  z-index: 1;
  margin-top: 66px;
  max-width: 512px;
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
  font-size: clamp(36px, 3.4vw, 48px);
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
  margin: 18px 0 0;
  max-width: 400px;
  font-size: 13.5px;
  line-height: 1.95;
  color: rgba(214, 234, 255, 0.78);
}

/* 监测条 */
.glass {
  position: relative;
  z-index: 1;
  margin-top: 34px;
  max-width: 512px;
  padding: 16px 0 12px;
  border-top: 1px solid rgba(160, 210, 255, 0.22);
  border-bottom: 1px solid rgba(160, 210, 255, 0.16);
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
  font-size: 10.5px;
  font-weight: 600;
  color: #9ddcff;
}
.glass-tag {
  font-size: 10px;
  color: rgba(200, 226, 255, 0.72);
}
.glass-metrics {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  margin-top: 12px;
}
.glass-metrics div {
  padding-left: 18px;
  border-left: 1px solid rgba(160, 210, 255, 0.16);
}
.glass-metrics div:first-child {
  padding-left: 0;
  border-left: 0;
}
.glass-metrics b {
  display: block;
  font-family: 'Cascadia Mono', Consolas, ui-monospace, monospace;
  font-size: 27px;
  font-weight: 500;
  letter-spacing: -0.8px;
  color: #fff;
  font-variant-numeric: tabular-nums;
}
.glass-metrics b i {
  font-style: normal;
  font-size: 10px;
  margin-left: 3px;
  color: rgba(200, 226, 255, 0.62);
}
.glass-metrics span {
  display: block;
  margin-top: 3px;
  font-size: 10px;
  color: rgba(200, 226, 255, 0.68);
}
.glass-wave {
  display: block;
  width: 100%;
  height: 80px;
  margin-top: 8px;
}
.wave-runner {
  filter: drop-shadow(0 0 5px #7cdcff);
}
.wave-scan {
  animation: wave-dash 2.6s linear infinite;
}
@keyframes wave-dash {
  to { stroke-dashoffset: -84; }
}
.glass-cap {
  display: flex;
  justify-content: space-between;
  margin-top: 3px;
  font-size: 9.5px;
  color: rgba(190, 220, 255, 0.72);
}

/* 能力行 */
.features {
  position: relative;
  z-index: 1;
  margin-top: 24px;
  max-width: 512px;
}
.feature {
  display: grid;
  grid-template-columns: 22px 1fr;
  gap: 13px;
  padding: 12px 0;
  border-top: 1px solid rgba(160, 210, 255, 0.13);
}
.feature:first-child {
  border-top: 0;
  padding-top: 2px;
}
.fi {
  display: block;
  color: #7fd2ff;
  margin-top: 1px;
}
.fi svg {
  width: 18px;
  height: 18px;
}
.feature b {
  display: block;
  font-size: 12.5px;
  font-weight: 600;
  color: rgba(244, 250, 255, 0.94);
}
.feature span {
  display: block;
  margin-top: 4px;
  font-size: 11.5px;
  line-height: 1.7;
  color: rgba(206, 228, 255, 0.72);
}
.brand-foot {
  position: relative;
  z-index: 1;
  margin-top: auto;
  padding-top: 20px;
  font-size: 10px;
  letter-spacing: 0.3px;
  color: rgba(196, 222, 255, 0.72);
}

/* ---------- 右侧：白色表单区 ---------- */
.form-panel {
  position: relative;
  display: flex;
  flex-direction: column;
  justify-content: center;
  padding: 36px clamp(24px, 3.4vw, 48px);
  z-index: 1;
  background: rgba(244, 249, 255, 0.42);
  backdrop-filter: blur(22px) saturate(125%);
  -webkit-backdrop-filter: blur(22px) saturate(125%);
}
.form-card {
  position: relative;
  z-index: 2;
  width: 100%;
  max-width: 434px;
  margin: 0 auto;
  padding: 30px 32px 26px;
  border-radius: 18px;
  background: rgba(255, 255, 255, 0.55);
  border: 1px solid rgba(255, 255, 255, 0.62);
  backdrop-filter: blur(30px) saturate(150%);
  -webkit-backdrop-filter: blur(30px) saturate(150%);
  box-shadow:
    0 34px 70px -34px rgba(4, 20, 44, 0.45),
    inset 0 1px 0 rgba(255, 255, 255, 0.65);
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
  font-size: 28px;
  line-height: 1.25;
  letter-spacing: -0.9px;
  font-weight: 600;
  color: var(--ink);
}
.sub {
  margin: 7px 0 0;
  font-size: 12px;
  line-height: 1.65;
  color: var(--muted);
}
.field {
  margin-top: 22px;
}
.field-label {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  margin-bottom: 9px;
}
.field-label label {
  font-size: 11.5px;
  font-weight: 600;
  letter-spacing: 0.2px;
  color: var(--ink);
}
.field-label span {
  font-size: 9.5px;
  color: var(--muted);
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
  padding: 12px 12px 11px;
  border-radius: 11px;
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
  margin-top: 9px;
  font-size: 12.5px;
  font-weight: 600;
  color: #16304f;
}
.role-cards button.on b {
  color: #fff;
}
.role-cards button > span:last-child {
  margin-top: 2px;
  font-size: 9.5px;
  line-height: 1.4;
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
  color: var(--muted);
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
.input.focus {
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
.input input::placeholder {
  color: var(--muted);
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
  margin-top: 22px;
  width: 100%;
  height: 48px;
  border: 0;
  border-radius: 10px;
  background: var(--blue);
  color: #fff;
  font-size: 14px;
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
  margin: 14px 0 0;
  font-size: 10px;
  line-height: 1.75;
  color: var(--muted);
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
  color: var(--muted);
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

/* ---------- 整页深蓝：登录卡深色磨砂嵌入背景 ---------- */
.form-panel {
  background: radial-gradient(700px 520px at 48% 42%, rgba(29, 100, 207, 0.22), rgba(4, 21, 46, 0.12) 70%);
  backdrop-filter: blur(18px) saturate(120%);
  -webkit-backdrop-filter: blur(18px) saturate(120%);
}
.form-card {
  --ink: #eaf4ff;
  --ink-2: #cddff5;
  --muted: #9db8d8;
  --faint: #89a6c8;
  --line: rgba(160, 210, 255, 0.22);
  --blue-soft: rgba(111, 208, 255, 0.14);
  background: rgba(8, 30, 58, 0.58);
  border: 1px solid rgba(160, 215, 255, 0.24);
  backdrop-filter: blur(30px) saturate(150%);
  -webkit-backdrop-filter: blur(30px) saturate(150%);
  box-shadow:
    0 34px 80px -30px rgba(0, 0, 0, 0.55),
    inset 0 1px 0 rgba(255, 255, 255, 0.1);
}
.env {
  background: rgba(111, 208, 255, 0.14);
  color: #bfe9ff;
}
.role-cards button,
.more button,
.q {
  background: rgba(255, 255, 255, 0.07);
  border-color: rgba(160, 210, 255, 0.22);
  color: var(--ink-2);
}
.role-cards button:hover,
.more button:hover,
.q:hover {
  background: rgba(255, 255, 255, 0.13);
  border-color: rgba(160, 210, 255, 0.48);
}
.role-cards b {
  color: #eaf4ff;
}
.rc-ic {
  color: #8fd2ff;
}
.more button.on {
  background: rgba(111, 208, 255, 0.18);
  border-color: rgba(111, 208, 255, 0.45);
  color: #bfe9ff;
}
.input {
  background: rgba(255, 255, 255, 0.08);
  border-color: rgba(160, 210, 255, 0.26);
  color: var(--ink);
}
.input svg {
  color: #8fd2ff;
}
.field-error {
  color: #fca5a5;
}
.state-banner {
  background: rgba(153, 27, 27, 0.2);
  border-color: rgba(248, 113, 113, 0.35);
  color: #fecaca;
}
.retry {
  background: rgba(255, 255, 255, 0.08);
  border-color: rgba(248, 113, 113, 0.4);
  color: #fecaca;
}
.quick {
  border-top-color: rgba(160, 210, 255, 0.18);
}
.q-dot {
  background: #8fd2ff;
}

/* ---------- 整页深蓝：登录卡深色磨砂嵌入背景 ---------- */
.form-panel {
  background: radial-gradient(700px 520px at 48% 42%, rgba(29, 100, 207, 0.22), rgba(4, 21, 46, 0.12) 70%);
  backdrop-filter: blur(18px) saturate(120%);
  -webkit-backdrop-filter: blur(18px) saturate(120%);
}
.form-card {
  --ink: #eaf4ff;
  --ink-2: #cddff5;
  --muted: #9db8d8;
  --faint: #89a6c8;
  --line: rgba(160, 210, 255, 0.22);
  --blue-soft: rgba(111, 208, 255, 0.14);
  background: rgba(8, 30, 58, 0.58);
  border: 1px solid rgba(160, 215, 255, 0.24);
  backdrop-filter: blur(30px) saturate(150%);
  -webkit-backdrop-filter: blur(30px) saturate(150%);
  box-shadow:
    0 34px 80px -30px rgba(0, 0, 0, 0.55),
    inset 0 1px 0 rgba(255, 255, 255, 0.1);
}
.env {
  background: rgba(111, 208, 255, 0.14);
  color: #bfe9ff;
}
.role-cards button,
.more button,
.q {
  background: rgba(255, 255, 255, 0.07);
  border-color: rgba(160, 210, 255, 0.22);
  color: var(--ink-2);
}
.role-cards button:hover,
.more button:hover,
.q:hover {
  background: rgba(255, 255, 255, 0.13);
  border-color: rgba(160, 210, 255, 0.48);
}
.role-cards b {
  color: #eaf4ff;
}
.rc-ic {
  color: #8fd2ff;
}
.more button.on {
  background: rgba(111, 208, 255, 0.18);
  border-color: rgba(111, 208, 255, 0.45);
  color: #bfe9ff;
}
.input {
  background: rgba(255, 255, 255, 0.08);
  border-color: rgba(160, 210, 255, 0.26);
  color: var(--ink);
}
.input svg {
  color: #8fd2ff;
}
.field-error {
  color: #fca5a5;
}
.state-banner {
  background: rgba(153, 27, 27, 0.2);
  border-color: rgba(248, 113, 113, 0.35);
  color: #fecaca;
}
.retry {
  background: rgba(255, 255, 255, 0.08);
  border-color: rgba(248, 113, 113, 0.4);
  color: #fecaca;
}
.quick {
  border-top-color: rgba(160, 210, 255, 0.18);
}
.q-dot {
  background: #8fd2ff;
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
    background: rgba(4, 21, 46, 0.18);
    backdrop-filter: blur(16px) saturate(120%);
    -webkit-backdrop-filter: blur(16px) saturate(120%);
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
  .wave-runner, .wave-pulse, .wave-scan { display: none; }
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
