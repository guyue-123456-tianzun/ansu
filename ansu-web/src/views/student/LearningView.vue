<template>
  <div class="m-page">
    <header class="m-appbar">
      <button class="icon" aria-label="关闭" @click="router.back()">
        <svg viewBox="0 0 24 24" fill="none"><path d="m6 6 12 12M18 6 6 18" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" /></svg>
      </button>
      <div class="m-title">安全学习</div>
      <span class="timer">
        <svg viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="8.5" stroke="currentColor" stroke-width="1.7" /><path d="M12 7.5V12l3 2" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" /></svg>
        <span class="num">{{ timerText }}</span>
      </span>
    </header>

    <div v-if="error" class="state-banner" role="alert">
      <span>学习任务加载失败：{{ error }}</span>
      <button class="retry" @click="load">重试</button>
    </div>
    <div v-else-if="!task" class="loading">加载中…</div>

    <div v-else class="m-scroll">
      <!-- 结果 -->
      <section v-if="result" class="result-card" :class="{ pass: result.passed }">
        <div class="result-icon">
          <svg v-if="result.passed" viewBox="0 0 24 24" fill="none"><path d="M12 3 4.8 7.2v5.1c0 4.2 2.9 7.2 7.2 8.7 4.3-1.5 7.2-4.5 7.2-8.7V7.2L12 3Z" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" /><path d="m9 12 2 2 4-4" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" /></svg>
          <svg v-else viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="8.5" stroke="currentColor" stroke-width="1.8" /><path d="M12 8v4.5" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" /><circle cx="12" cy="16" r="1" fill="currentColor" /></svg>
        </div>
        <h2>{{ result.passed ? '学习通过' : '未通过' }} · {{ result.score }} 分</h2>
        <p>{{ resultVariant }} 卷 · 第 {{ result.attempt_no }} 次测验</p>
        <p v-if="result.passed">已恢复用电，信用分 {{ result.credit_after }}<template v-if="result.credit_delta">（本次 +{{ result.credit_delta }}）</template>；证书 {{ result.certificate_id || '—' }}</p>
        <p v-else-if="result.next_action === 'reviewing'">已转宿管复核，请等待处理结果。</p>
        <p v-else>再认真看一遍材料，还可以用 B 卷再试一次。</p>

        <div class="review-list">
          <div v-for="item in result.review" :key="item.no" class="review-item" :class="{ wrong: !item.is_correct }">
            <div class="rv-top">
              <span class="rv-no">Q{{ item.no }}</span>
              <span class="rv-stem">{{ item.stem }}</span>
              <span class="rv-flag">{{ item.is_correct ? '✓' : '✗' }}</span>
            </div>
            <div class="rv-line"><b>正确答案</b>{{ letter(item.correct) }}. {{ item.correct_text }}</div>
            <div v-if="!item.is_correct" class="rv-line muted"><b>你的选择</b><template v-if="item.chosen >= 0">{{ letter(item.chosen) }}. {{ item.chosen_text }}</template><template v-else>未作答</template></div>
            <p class="rv-exp">{{ item.explanation }}</p>
            <span class="rv-cite">依据：{{ item.citation }}</span>
          </div>
        </div>

        <div class="result-actions">
          <button v-if="!result.passed && result.next_action === 'retry'" class="btn primary" @click="retry">用 B 卷再试一次</button>
          <button class="btn" @click="router.push('/m/home')">返回宿舍卡</button>
        </div>
      </section>

      <template v-else>
        <!-- 进度 -->
        <div class="prog-head">
          <span class="t">第 <b>{{ current + 1 }}</b> 题 / 共 {{ task.questions.length }} 题</span>
          <span class="s">已完成 {{ answeredCount }} 题</span>
        </div>
        <div class="segs">
          <span
            v-for="(q, i) in task.questions"
            :key="q.no"
            :class="{ done: answers[i] >= 0 && i !== current, now: i === current }"
          />
        </div>

        <!-- 题卡 -->
        <section class="q-card">
          <div class="q-tags">
            <span class="qno">Q{{ current + 1 }}</span>
            <span class="type">单选题</span>
            <span class="paper">{{ task.paper_variant }} 卷</span>
            <span class="pt">
              <svg viewBox="0 0 24 24" fill="none"><path d="M13 2 4.5 13.5H10L9 22l8.5-11.5H12L13 2Z" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round" /></svg>
              通过 +3 信用分
            </span>
          </div>
          <h2 class="q-text">{{ task.questions[current].stem }}</h2>
          <p class="q-sub">第 {{ task.attempt_no }} 次测验 · 80 分通过</p>

          <div class="options">
            <button
              v-for="(option, index) in task.questions[current].options"
              :key="index"
              class="opt"
              :class="{ on: answers[current] === index }"
              @click="answers[current] = index"
            >
              <span class="l">{{ String.fromCharCode(65 + index) }}</span>
              <span class="tx">{{ option }}</span>
              <span class="check">
                <svg v-if="answers[current] === index" viewBox="0 0 24 24" fill="none"><path d="m4.5 12.5 4.5 4.5 10-10" stroke="currentColor" stroke-width="2.6" stroke-linecap="round" stroke-linejoin="round" /></svg>
              </span>
            </button>
          </div>

          <div class="hint-card">
            <div class="ic">
              <svg viewBox="0 0 24 24" fill="none"><path d="M9 18h6M10 21h4" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" /><path d="M12 3a6 6 0 0 0-3.4 10.9c.5.4.8 1 .9 1.6h5c.1-.6.4-1.2.9-1.6A6 6 0 0 0 12 3Z" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round" /></svg>
            </div>
            <div class="tx"><b>提示：</b>{{ materialHint }}</div>
          </div>

          <button class="material-toggle" @click="materialOpen = !materialOpen">
            {{ materialOpen ? '收起学习材料' : '查看学习材料（3 段）' }}
          </button>
        </section>

        <section v-if="materialOpen" class="material-card">
          <div v-for="section in task.material" :key="section.title" class="material-item">
            <h4>{{ section.title }}</h4>
            <p>{{ section.content }}</p>
          </div>
        </section>

        <p class="foot-note">答对 4 题及以上可恢复用电并 +3 信用分 · 本月已加 {{ task.month_credit?.awarded ?? 0 }}/{{ task.month_credit?.cap ?? 6 }}</p>
      </template>
    </div>

    <div v-if="task && !result" class="bottom">
      <div class="row">
        <span>已答 {{ answeredCount }} / {{ task.questions.length }} · 还剩 {{ timerText }}</span>
        <b>{{ answers[current] >= 0 ? '已选择' : '请选择答案' }}</b>
      </div>
      <button class="btn primary" :disabled="submitting" @click="primaryAction">
        {{ primaryLabel }}
      </button>
    </div>

    <el-dialog v-model="confirmOpen" title="确认提交" width="86%">
      <p class="confirm-text">还有 {{ task ? task.questions.length - answeredCount : 0 }} 题未作答，未答题目按错误计分。确定提交吗？</p>
      <template #footer>
        <el-button @click="confirmOpen = false">继续作答</el-button>
        <el-button type="primary" :loading="submitting" @click="submit">确认提交</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElDialog } from 'element-plus'
import { ElMessage } from '../../utils/feedback'
import http from '../../api/http'

const route = useRoute()
const router = useRouter()
const task = ref<any>(null)
const error = ref('')
const answers = ref<number[]>([-1, -1, -1, -1, -1])
const submitting = ref(false)
const result = ref<any>(null)
const current = ref(0)
const materialOpen = ref(false)
const confirmOpen = ref(false)

const limitS = ref(600)
const leftS = ref(600)
let timer: number | undefined

const answeredCount = computed(() => answers.value.filter((a) => a >= 0).length)
const timerText = computed(() => {
  const s = Math.max(0, leftS.value)
  return `${String(Math.floor(s / 60)).padStart(2, '0')}:${String(s % 60).padStart(2, '0')}`
})
const materialHint = computed(() => {
  const sections = task.value?.material || []
  const section = sections[Math.min(current.value, Math.max(0, sections.length - 1))]
  return section?.content || '认真阅读材料后再作答，注意功率因数与阈值的关系。'
})
const primaryLabel = computed(() => {
  if (current.value < (task.value?.questions.length || 5) - 1) return '下一题'
  return submitting.value ? '提交中…' : '提交答案'
})
const resultVariant = computed(() => result.value?.paper_variant || task.value?.paper_variant || 'A')

function letter(index: number) {
  return index >= 0 ? String.fromCharCode(65 + index) : '—'
}

function startTimer() {
  stopTimer()
  leftS.value = limitS.value
  timer = window.setInterval(() => {
    if (leftS.value > 0) leftS.value -= 1
    else stopTimer()
  }, 1000)
}
function stopTimer() {
  if (timer) window.clearInterval(timer)
  timer = undefined
}

async function load() {
  result.value = null
  answers.value = [-1, -1, -1, -1, -1]
  current.value = 0
  try {
    const res: any = await http.get('/student/learning/task', {
      params: { alert_id: route.params.id },
    })
    task.value = res.data
    limitS.value = res.data.time_limit_s || 600
    error.value = ''
    startTimer()
  } catch (e: any) {
    error.value = e?.response?.data?.message || '网络异常，请检查后端是否启动'
  }
}

function primaryAction() {
  if (current.value < (task.value?.questions.length || 5) - 1) {
    if (answers.value[current.value] < 0) {
      ElMessage.warning('请先选择答案')
      return
    }
    current.value += 1
    return
  }
  if (answeredCount.value < (task.value?.questions.length || 5)) {
    confirmOpen.value = true
    return
  }
  submit()
}

async function submit() {
  confirmOpen.value = false
  if (answeredCount.value === 0) {
    ElMessage.warning('至少回答一题')
    return
  }
  submitting.value = true
  try {
    const res: any = await http.post('/student/learning/complete', {
      alertId: Number(route.params.id),
      courseId: task.value.course_id,
      answers: answers.value.map((a) => (a < 0 ? -1 : a)),
      attemptNo: task.value.attempt_no,
    })
    result.value = res.data
    stopTimer()
    window.scrollTo({ top: 0, behavior: 'smooth' })
  } catch (e: any) {
    ElMessage.error(e?.response?.data?.message || '提交失败')
  } finally {
    submitting.value = false
  }
}

async function retry() {
  await load()
}

onMounted(load)
onUnmounted(stopTimer)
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
.timer {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  height: 26px;
  padding: 0 9px;
  border-radius: 99px;
  background: var(--info-soft);
  color: var(--ink-2);
  font-size: 11px;
  font-weight: 500;
}
.timer svg {
  width: 13px;
  height: 13px;
  color: var(--muted);
}
.m-scroll {
  flex: 1;
  overflow-y: auto;
  padding: 14px 16px 20px;
  min-width: 0;
}
.loading {
  padding: 40px 0;
  text-align: center;
  color: var(--muted);
  font-size: 13px;
}
.state-banner {
  margin: 12px 16px;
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

.prog-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.prog-head .t {
  font-size: 11.5px;
  color: var(--muted);
}
.prog-head .t b {
  color: var(--ink);
  font-weight: 600;
}
.prog-head .s {
  font-size: 10.5px;
  color: var(--faint);
}
.segs {
  margin-top: 8px;
  display: flex;
  gap: 5px;
}
.segs span {
  flex: 1;
  height: 5px;
  border-radius: 99px;
  background: #e3eaf3;
  transition: background 0.2s ease;
}
.segs span.done {
  background: #7fa6f2;
}
.segs span.now {
  background: var(--accent);
}

.q-card {
  margin-top: 14px;
  border-radius: 18px;
  background: #fff;
  border: 1px solid rgba(20, 32, 51, 0.06);
  box-shadow: 0 8px 24px rgba(11, 37, 69, 0.055);
  padding: 17px 17px 12px;
  position: relative;
  overflow: hidden;
}
.q-card::after {
  content: '';
  position: absolute;
  right: -40px;
  top: -50px;
  width: 130px;
  height: 130px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(29, 78, 216, 0.06), transparent 68%);
  pointer-events: none;
}
.q-tags {
  display: flex;
  align-items: center;
  gap: 7px;
}
.qno {
  height: 22px;
  padding: 0 8px;
  border-radius: 6px;
  background: var(--accent);
  color: #fff;
  font-size: 11px;
  font-weight: 700;
  display: inline-flex;
  align-items: center;
}
.type {
  height: 22px;
  padding: 0 8px;
  border-radius: 6px;
  background: var(--accent-soft);
  color: var(--accent);
  font-size: 10.5px;
  font-weight: 500;
  display: inline-flex;
  align-items: center;
}
.paper {
  height: 22px;
  padding: 0 8px;
  border-radius: 6px;
  background: #f1f5f9;
  color: var(--ink-2);
  font-size: 10.5px;
  font-weight: 600;
  display: inline-flex;
  align-items: center;
  letter-spacing: 0.3px;
}
.pt {
  margin-left: auto;
  font-size: 10.5px;
  color: var(--faint);
  display: flex;
  align-items: center;
  gap: 3px;
}
.pt svg {
  width: 11px;
  height: 11px;
  color: #d97706;
}
.q-text {
  margin: 12px 0 0;
  font-size: 18px;
  line-height: 1.55;
  font-weight: 600;
  letter-spacing: -0.2px;
}
.q-sub {
  margin: 6px 0 0;
  font-size: 11px;
  color: var(--faint);
}
.options {
  margin-top: 12px;
  display: flex;
  flex-direction: column;
  gap: 9px;
}
.opt {
  display: flex;
  align-items: center;
  gap: 11px;
  padding: 12px 13px;
  border-radius: 13px;
  background: #fff;
  border: 1.5px solid var(--line);
  box-shadow: var(--shadow-1);
  cursor: pointer;
  text-align: left;
  width: 100%;
}
.opt .l {
  width: 26px;
  height: 26px;
  border-radius: 8px;
  flex: none;
  display: grid;
  place-items: center;
  font-size: 12px;
  font-weight: 600;
  background: #f2f5f9;
  color: var(--muted);
}
.opt .tx {
  font-size: 13px;
  color: var(--ink-2);
  line-height: 1.4;
}
.opt .check {
  margin-left: auto;
  width: 18px;
  height: 18px;
  border-radius: 50%;
  border: 1.5px solid #cdd8e5;
  flex: none;
  display: grid;
  place-items: center;
}
.opt .check svg {
  width: 11px;
  height: 11px;
}
.opt.on {
  border-color: var(--accent);
  background: #f7faff;
  box-shadow: 0 6px 18px rgba(29, 78, 216, 0.1);
}
.opt.on .l {
  background: var(--accent);
  color: #fff;
}
.opt.on .tx {
  color: var(--ink);
  font-weight: 500;
}
.opt.on .check {
  border-color: var(--accent);
  background: var(--accent);
}
.hint-card {
  margin-top: 12px;
  border-radius: 14px;
  background: #eef6ff;
  border: 1px solid #dcebfb;
  padding: 11px 13px;
  display: flex;
  gap: 9px;
}
.hint-card .ic {
  width: 26px;
  height: 26px;
  border-radius: 8px;
  background: #fff;
  color: var(--accent);
  display: grid;
  place-items: center;
  flex: none;
  box-shadow: var(--shadow-1);
}
.hint-card .ic svg {
  width: 14px;
  height: 14px;
}
.hint-card .tx {
  font-size: 11px;
  line-height: 1.6;
  color: var(--ink-2);
}
.hint-card .tx b {
  color: var(--accent);
  font-weight: 600;
}
.material-toggle {
  margin-top: 10px;
  width: 100%;
  height: 34px;
  border-radius: 9px;
  border: 1px dashed var(--line);
  background: #fbfdff;
  color: var(--ink-2);
  font-size: 11.5px;
  cursor: pointer;
}
.material-card {
  margin-top: 10px;
  border-radius: 16px;
  background: #fff;
  border: 1px solid rgba(20, 32, 51, 0.06);
  padding: 14px 16px;
}
.material-item + .material-item {
  margin-top: 10px;
  padding-top: 10px;
  border-top: 1px solid var(--line-soft);
}
.material-item h4 {
  margin: 0;
  font-size: 12px;
  color: var(--accent);
}
.material-item p {
  margin: 4px 0 0;
  font-size: 11.5px;
  line-height: 1.7;
  color: var(--muted);
}
.foot-note {
  margin: 14px 0 0;
  text-align: center;
  font-size: 10.5px;
  color: var(--faint);
}

.bottom {
  position: static;
  flex: none;
  background: #fff;
  border-top: 1px solid var(--line-soft);
  padding: 11px 16px 16px;
  box-shadow: 0 -8px 24px rgba(11, 37, 69, 0.05);
  z-index: 6;
}
.bottom .row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 9px;
  font-size: 10.5px;
  color: var(--faint);
}
.bottom .row b {
  color: var(--success);
  font-weight: 600;
}
.btn {
  width: 100%;
  height: 48px;
  border-radius: 13px;
  border: 1px solid var(--line);
  background: #fff;
  color: var(--ink);
  font-size: 15px;
  font-weight: 600;
  cursor: pointer;
}
.btn.primary {
  background: var(--accent);
  border-color: transparent;
  color: #fff;
  box-shadow: 0 8px 20px rgba(29, 78, 216, 0.24);
}
.btn:disabled {
  opacity: 0.7;
}

.result-card {
  margin-top: 18px;
  border-radius: 18px;
  background: #fff;
  border: 1px solid rgba(20, 32, 51, 0.06);
  box-shadow: var(--shadow-2);
  padding: 26px 20px;
  text-align: center;
}
.result-icon {
  width: 56px;
  height: 56px;
  border-radius: 18px;
  margin: 0 auto;
  display: grid;
  place-items: center;
  background: var(--danger-soft);
  color: var(--danger);
}
.result-card.pass .result-icon {
  background: var(--success-soft);
  color: var(--success);
}
.result-icon svg {
  width: 28px;
  height: 28px;
}
.result-card h2 {
  margin: 14px 0 0;
  font-size: 19px;
}
.result-card p {
  margin: 8px 0 0;
  font-size: 12.5px;
  color: var(--muted);
  line-height: 1.6;
}
.result-actions {
  margin-top: 18px;
  display: flex;
  gap: 10px;
}
.review-list {
  margin-top: 18px;
  text-align: left;
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.review-item {
  border: 1px solid var(--line-soft);
  border-radius: 12px;
  padding: 11px 12px;
  background: #fbfefc;
}
.review-item.wrong {
  background: #fffbfb;
  border-color: #f3cfcf;
}
.rv-top {
  display: flex;
  align-items: flex-start;
  gap: 7px;
}
.rv-no {
  flex: none;
  font-size: 10px;
  font-weight: 700;
  color: var(--ink-2);
  background: #f1f5f9;
  border-radius: 5px;
  padding: 1px 6px;
  margin-top: 2px;
}
.review-item.wrong .rv-no {
  color: var(--danger);
  background: var(--danger-soft);
}
.rv-stem {
  flex: 1;
  font-size: 12px;
  line-height: 1.5;
  font-weight: 600;
  color: var(--ink);
}
.rv-flag {
  flex: none;
  font-size: 13px;
  font-weight: 700;
  color: var(--success);
}
.review-item.wrong .rv-flag {
  color: var(--danger);
}
.rv-line {
  margin-top: 6px;
  font-size: 11px;
  color: var(--ink-2);
  display: flex;
  gap: 6px;
}
.rv-line.muted {
  color: var(--muted);
}
.rv-line b {
  font-weight: 600;
  color: var(--faint);
  flex: none;
}
.rv-exp {
  margin: 6px 0 0;
  font-size: 11px;
  line-height: 1.6;
  color: var(--muted);
}
.rv-cite {
  display: inline-block;
  margin-top: 6px;
  font-size: 10px;
  color: var(--accent);
  background: var(--accent-soft);
  border-radius: 5px;
  padding: 1px 6px;
}
.result-actions .btn {
  flex: 1;
}
.confirm-text {
  margin: 0;
  font-size: 13px;
  line-height: 1.7;
  color: var(--ink-2);
}

@media (min-width: 900px) {
  .m-page {
    height: auto;
    min-height: 100dvh;
    overflow: visible;
  }
  .m-scroll {
    overflow: visible;
  }
  .m-appbar {
    max-width: 860px;
    width: 100%;
    margin: 0 auto;
  }
  .m-scroll {
    width: 100%;
    max-width: 860px;
    margin: 0 auto;
    padding: 24px 20px 0;
  }
  .bottom {
    max-width: 860px;
    width: 100%;
    margin: 0 auto;
    background: transparent;
    border-top: 0;
    box-shadow: none;
    padding: 16px 20px 28px;
  }
  .bottom .row {
    max-width: 780px;
    margin: 0 auto 9px;
  }
  .bottom .btn {
    max-width: 780px;
    margin: 0 auto;
    display: block;
  }
  .result-actions {
    max-width: 420px;
    margin: 18px auto 0;
  }
}
</style>
