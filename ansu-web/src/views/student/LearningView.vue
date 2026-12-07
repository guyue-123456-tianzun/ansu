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
        <button @click="router.push('/m/repairs')">报修</button>
        <button @click="router.push('/m/qa')">问规定</button>
      </nav>
      <div class="right">
        <span class="timer" :class="{ warn: leftS <= 120, danger: leftS <= 60 }" role="timer" aria-live="off" :aria-label="`剩余 ${timerText}`">
          <svg viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="8.5" stroke="currentColor" stroke-width="1.7" /><path d="M12 7.5V12l3 2" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" /></svg>
          <span class="num">{{ timerText }}</span>
        </span>
        <button class="icon" aria-label="关闭" @click="requestClose">
          <svg viewBox="0 0 24 24" fill="none"><path d="m6 6 12 12M18 6 6 18" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" /></svg>
        </button>
      </div>
    </header>

    <div v-if="error" class="state-banner" role="alert">
      <span>学习任务加载失败：{{ error }}</span>
      <button class="retry" @click="load">重试</button>
    </div>
    <div v-else-if="!task" class="loading" role="status" aria-live="polite">加载中…</div>

    <div v-else class="m-scroll">
      <div class="col main-col">
      <!-- 结果 -->
      <section v-if="result" ref="resultEl" class="result-card" :class="{ pass: result.passed }" tabindex="-1">
        <div class="result-icon">
          <svg v-if="result.passed" viewBox="0 0 24 24" fill="none"><path d="M12 3 4.8 7.2v5.1c0 4.2 2.9 7.2 7.2 8.7 4.3-1.5 7.2-4.5 7.2-8.7V7.2L12 3Z" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" /><path d="m9 12 2 2 4-4" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" /></svg>
          <svg v-else viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="8.5" stroke="currentColor" stroke-width="1.8" /><path d="M12 8v4.5" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" /><circle cx="12" cy="16" r="1" fill="currentColor" /></svg>
        </div>
        <h2>{{ result.passed ? '学习通过' : '未通过' }} · {{ result.score }} 分</h2>
        <p>{{ resultVariant }} 卷 · 第 {{ result.attempt_no }} 次测验 · {{ courseName }}</p>
        <p v-if="result.passed && result.restored !== false">已恢复用电，信用分 {{ result.credit_after }}<template v-if="result.credit_delta">（本次 +{{ result.credit_delta }}）</template>；证书 {{ result.certificate_id || '—' }}</p>
        <p v-else-if="result.passed">学习通过，但宿舍当前{{ resultStatusText }}；信用分 {{ result.credit_after }}。证书 {{ result.certificate_id || '—' }}</p>
        <p v-else-if="result.next_action === 'reviewing'">已转宿管复核，请等待处理结果。</p>
        <p v-else>再认真看一遍材料，还可以用 B 卷再试一次。</p>

        <section class="topic-card" aria-label="知识点掌握">
          <div class="topic-head">
            <h3>知识点掌握</h3>
            <span>{{ masteredCount }}/{{ topics.length }} 已掌握</span>
          </div>
          <div v-for="t in topics" :key="t.topic" class="topic-row">
            <div class="topic-line">
              <span class="topic-name">{{ t.topic }}</span>
              <span class="topic-val">
                {{ t.correct }}/{{ t.total }} · {{ t.rate }}%
                <i v-if="t.level === 'weak'" class="lv">薄弱</i>
              </span>
            </div>
            <div
              class="topic-track"
              role="progressbar"
              :aria-valuenow="t.rate"
              aria-valuemin="0"
              aria-valuemax="100"
              :aria-label="`${t.topic} 掌握度 ${t.rate}%`"
            >
              <i :class="t.level" :style="{ width: `${t.rate}%` }" />
            </div>
          </div>
          <p v-if="weakTopics.length" class="topic-tip">建议重点复习：{{ weakTopics.join('、') }}</p>
        </section>

        <section v-if="result.previous" class="compare-card" aria-label="两次测验对比">
          <div class="compare-head">
            <h3>和上次相比</h3>
            <span class="score-delta" :class="deltaClass(result.previous.delta_score)">
              {{ signed(result.previous.delta_score) }} 分
            </span>
          </div>
          <p class="compare-sub">第 {{ result.previous.attempt_no }} 次 {{ result.previous.score }} 分 → 本次 {{ result.score }} 分</p>
          <div v-for="c in result.previous.comparison || []" :key="c.topic" class="compare-row">
            <span class="c-name">{{ c.topic }}</span>
            <span class="c-path">{{ c.before }}% → {{ c.now }}%</span>
            <span class="c-delta" :class="deltaClass(c.delta)">{{ signed(c.delta) }}pp</span>
          </div>
          <p v-if="!(result.previous.comparison || []).length" class="compare-empty">
            上次测验没有保存知识点快照，只能对比总分。
          </p>
        </section>

        <div class="review-filter" v-if="(result.review || []).length > 1">
          <button class="rf" :class="{ on: !onlyWrong }" :aria-pressed="!onlyWrong" @click="onlyWrong = false">全部 {{ result.review.length }}</button>
          <button class="rf" :class="{ on: onlyWrong }" :aria-pressed="onlyWrong" :disabled="wrongCount === 0" @click="onlyWrong = true">
            只看错题 {{ wrongCount }}
          </button>
        </div>

        <div class="review-list">
          <div v-for="item in visibleReview" :key="item.no" class="review-item" :class="{ wrong: !item.is_correct }">
            <div class="rv-top">
              <span class="rv-no">Q{{ item.no }}</span>
              <span class="rv-topic">{{ item.topic }}</span>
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
        <div class="segs" role="group" aria-label="题目导航">
          <button
            v-for="(q, i) in task.questions"
            :key="q.no"
            class="seg"
            :class="{ done: answers[i] >= 0 && i !== current, now: i === current }"
            :aria-label="`第 ${i + 1} 题，${answers[i] >= 0 ? '已答' : '未答'}${i === current ? '，当前题' : ''}`"
            :aria-current="i === current ? 'step' : undefined"
            @click="goTo(i)"
          >{{ i + 1 }}</button>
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
          <p class="q-sub">{{ courseName }} · 第 {{ task.attempt_no }} 次测验 · {{ task.pass_score || 80 }} 分通过</p>

          <div class="options" role="radiogroup" :aria-label="`第 ${current + 1} 题选项`">
            <button
              v-for="(option, index) in task.questions[current].options"
              :key="index"
              class="opt"
              :class="{ on: answers[current] === index }"
              role="radio"
              :aria-checked="answers[current] === index"
              :disabled="submitting"
              @click="choose(index)"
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

        <p class="foot-note">答对 {{ passCount }} 题及以上可恢复用电并 +3 信用分 · 本月已加 {{ task.month_credit?.awarded ?? 0 }}/{{ task.month_credit?.cap ?? 6 }}</p>
      </template>
      </div>

      <aside class="col side-col">
        <section class="mcard task-info">
          <div class="card-h"><h3>本次学习</h3><span class="more">任务详情</span></div>
          <div class="ti-row"><span>课程</span><b>{{ courseName }}</b></div>
          <div class="ti-row"><span>卷别</span><b>{{ resultVariant }} 卷</b></div>
          <div class="ti-row"><span>测验次数</span><b>第 {{ task.attempt_no || 1 }} / {{ task.max_attempts || 2 }} 次</b></div>
          <div class="ti-row"><span>剩余机会</span><b>{{ remainingAttempts }} 次</b></div>
          <div class="ti-row"><span>宿舍状态</span><b :class="dormStatusClass">{{ dormStatusText }}</b></div>
          <div class="ti-row"><span>累计违规</span><b>{{ task.violation_count ?? 0 }} 次</b></div>
        </section>

        <section class="mcard side-material">
          <div class="card-h">
            <h3>学习材料</h3>
            <button class="more link" @click="materialOpen = !materialOpen">{{ materialOpen ? '收起' : '展开' }}</button>
          </div>
          <div v-if="materialOpen" class="side-material-body">
            <div v-for="section in task.material" :key="section.title" class="material-item">
              <h4>{{ section.title }}</h4>
              <p>{{ section.content }}</p>
            </div>
          </div>
          <p v-else class="side-empty">材料按题号给出提示，展开可对照阅读。</p>
        </section>

        <section class="mcard side-tips">
          <div class="card-h"><h3>通过规则</h3></div>
          <ul>
            <li>答对 {{ passCount }} 题及以上（{{ task.pass_score || 80 }} 分）即可通过。</li>
            <li>通过后最多加 3 信用分，每月上限 6 分。</li>
            <li>未在时限内提交会自动交卷，未答按错误计。</li>
          </ul>
        </section>
      </aside>
    </div>

    <div v-if="task && !result" class="bottom">
      <div class="row">
        <span>已答 {{ answeredCount }} / {{ task.questions.length }} · 还剩 {{ timerText }}</span>
        <b>{{ answers[current] >= 0 ? '已选择' : '请选择答案' }}</b>
      </div>
      <div class="nav-row">
        <button class="btn ghost" :disabled="current === 0 || submitting" @click="goTo(current - 1)">上一题</button>
        <button class="btn primary" :disabled="submitting" @click="primaryAction">
          {{ primaryLabel }}
        </button>
      </div>
    </div>

    <el-dialog v-model="leaveOpen" title="退出学习？" width="86%">
      <p class="confirm-text">本次作答已自动保存为草稿，下次进入同一告警的学习会恢复；退出不会提交。</p>
      <template #footer>
        <el-button @click="leaveOpen = false">继续作答</el-button>
        <el-button type="primary" @click="leave">退出</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="confirmOpen" title="确认提交" width="86%">
      <p class="confirm-text">还有 {{ task ? task.questions.length - answeredCount : 0 }} 题未作答，未答题目按错误计分。确定提交吗？</p>
      <template #footer>
        <el-button @click="confirmOpen = false">继续作答</el-button>
        <el-button type="primary" :loading="submitting" @click="submit()">确认提交</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onMounted, onUnmounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElDialog } from 'element-plus'
import { ElMessage } from '../../utils/feedback'
import { courseText, countdownText } from '../../utils/labels'
import http from '../../api/http'

const route = useRoute()
const router = useRouter()
const task = ref<any>(null)
const error = ref('')
const answers = ref<number[]>([-1, -1, -1, -1, -1])
const submitting = ref(false)
const result = ref<any>(null)
const resultEl = ref<HTMLElement | null>(null)
const current = ref(0)
const materialOpen = ref(false)
const confirmOpen = ref(false)
const leaveOpen = ref(false)
const onlyWrong = ref(false)

const limitS = ref(600)
const leftS = ref(600)
let timer: number | undefined

const answeredCount = computed(() => answers.value.filter((a) => a >= 0).length)
const wrongCount = computed(() => (result.value?.review || []).filter((i: any) => !i.is_correct).length)
const topics = computed(() => result.value?.topics || [])
const masteredCount = computed(() => topics.value.filter((t: any) => t.level === 'mastered').length)
const weakTopics = computed(() =>
  topics.value.filter((t: any) => t.level === 'weak').map((t: any) => t.topic),
)
const visibleReview = computed(() => {
  const list = result.value?.review || []
  return onlyWrong.value ? list.filter((i: any) => !i.is_correct) : list
})
const draftKey = computed(() => `ansu_learning_draft_${route.params.id}`)
const timerText = computed(() => countdownText(leftS.value))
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
const courseName = computed(() => courseText(task.value?.course_id))
const passCount = computed(() => Math.round(Number(task.value?.pass_score || 80) / 20))
const remainingAttempts = computed(() => {
  const max = Number(task.value?.max_attempts || 2)
  const used = Number(task.value?.attempt_no || 1)
  return Math.max(0, max - used)
})
const dormStatusText = computed(() => {
  const map: Record<string, string> = {
    normal: '正常', warned: '预警中', cut_off: '已断电', recovering: '恢复中', locked: '已锁定',
  }
  const status = task.value?.dorm_status || 'normal'
  return map[status] || status
})
const dormStatusClass = computed(() => (task.value?.dorm_status === 'normal' ? 'ok' : 'warn'))
const resultStatusText = computed(() => {
  const map: Record<string, string> = {
    normal: '用电正常',
    warned: '处于预警状态',
    cut_off: '等待恢复供电',
    recovering: '正在恢复供电',
    locked: '宿舍已锁定，需管理员解锁',
  }
  return map[result.value?.dorm_status || ''] || '状态已更新'
})

function deltaClass(value: number) {
  return value > 0 ? 'up' : value < 0 ? 'down' : 'flat'
}

function signed(value: number) {
  return `${value > 0 ? '+' : ''}${value}`
}

function letter(index: number) {
  return index >= 0 ? String.fromCharCode(65 + index) : '—'
}

function startTimer() {
  stopTimer()
  leftS.value = limitS.value
  timer = window.setInterval(() => {
    if (leftS.value > 0) {
      leftS.value -= 1
      if (leftS.value === 0) {
        stopTimer()
        autoSubmit()
      }
    } else {
      stopTimer()
    }
  }, 1000)
}

function autoSubmit() {
  if (result.value || submitting.value) return
  ElMessage.warning('时间到，已自动提交')
  submit(true)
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
    restoreDraft()
    startTimer()
  } catch (e: any) {
    error.value = e?.response?.data?.message || '网络异常，请检查后端是否启动'
  }
}

function goTo(index: number) {
  const total = task.value?.questions.length || 0
  if (index < 0 || index >= total || submitting.value) return
  current.value = index
  saveDraft()
}

function choose(index: number) {
  if (submitting.value) return
  answers.value[current.value] = index
  saveDraft()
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

async function submit(force = false) {
  confirmOpen.value = false
  if (!force && answeredCount.value === 0) {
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
    clearDraft()
    window.scrollTo({ top: 0, behavior: 'smooth' })
    await nextTick()
    resultEl.value?.focus()
  } catch (e: any) {
    saveDraft()
    ElMessage.error(e?.response?.data?.message || '提交失败，答案已保留')
  } finally {
    submitting.value = false
  }
}

async function retry() {
  await load()
}

function saveDraft() {
  if (!task.value || result.value) return
  try {
    localStorage.setItem(draftKey.value, JSON.stringify({
      answers: answers.value.slice(),
      current: current.value,
      variant: task.value.paper_variant,
      attempt: task.value.attempt_no,
      savedAt: Date.now(),
    }))
  } catch {
    // 隐私模式禁用 localStorage 时静默
  }
}

function clearDraft() {
  try {
    localStorage.removeItem(draftKey.value)
  } catch {
    // ignore
  }
}

function restoreDraft() {
  let raw: string | null = null
  try {
    raw = localStorage.getItem(draftKey.value)
  } catch {
    return
  }
  if (!raw) return
  try {
    const draft = JSON.parse(raw)
    if (!Array.isArray(draft.answers) || draft.answers.length !== 5) return
    if (draft.variant !== task.value.paper_variant || draft.attempt !== task.value.attempt_no) return
    if (Date.now() - Number(draft.savedAt || 0) > 2 * 60 * 60 * 1000) {
      clearDraft()
      return
    }
    const restored = draft.answers.map((a: number) => (a >= 0 && a < 4 ? a : -1))
    if (!restored.some((a: number) => a >= 0) && !Number(draft.current)) return
    answers.value = restored
    current.value = Math.min(Math.max(0, Number(draft.current) || 0), (task.value.questions.length || 5) - 1)
    ElMessage.success('已恢复上次作答')
  } catch {
    clearDraft()
  }
}

function requestClose() {
  if (result.value || answeredCount.value === 0) {
    router.back()
    return
  }
  saveDraft()
  leaveOpen.value = true
}

function leave() {
  leaveOpen.value = false
  router.back()
}

function onKeydown(event: KeyboardEvent) {
  if (result.value || confirmOpen.value || leaveOpen.value) return
  const target = event.target as HTMLElement | null
  if (target && (target.tagName === 'INPUT' || target.tagName === 'TEXTAREA' || target.isContentEditable)) return
  if (event.key >= '1' && event.key <= '4') {
    event.preventDefault()
    choose(Number(event.key) - 1)
    return
  }
  if (event.key === 'ArrowRight') {
    event.preventDefault()
    goTo(current.value + 1)
    return
  }
  if (event.key === 'ArrowLeft') {
    event.preventDefault()
    goTo(current.value - 1)
    return
  }
  if (event.key === 'Enter') {
    if (target?.closest && target.closest('.opt')) return
    event.preventDefault()
    primaryAction()
  }
}

function onBeforeUnload(event: BeforeUnloadEvent) {
  if (!result.value && answeredCount.value > 0) {
    event.preventDefault()
    event.returnValue = ''
  }
}

onMounted(() => {
  load()
  window.addEventListener('keydown', onKeydown)
  window.addEventListener('beforeunload', onBeforeUnload)
})
onUnmounted(() => {
  stopTimer()
  window.removeEventListener('keydown', onKeydown)
  window.removeEventListener('beforeunload', onBeforeUnload)
})
</script>

<style scoped>
.m-page {
  height: 100dvh;
  width: 100%;
  max-width: 100%;
  overflow: hidden;
  overflow-x: hidden;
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
.brand {
  display: flex;
  align-items: center;
  gap: 9px;
}
.logo {
  width: 30px;
  height: 30px;
  border-radius: 9px;
  display: grid;
  place-items: center;
  background: linear-gradient(145deg, var(--navy-3), var(--navy));
  box-shadow: 0 6px 16px rgba(11, 37, 69, 0.28);
  flex: none;
}
.logo svg {
  width: 17px;
  height: 17px;
}
.brand .t {
  font-size: 15px;
  font-weight: 600;
  letter-spacing: 0.2px;
}
.brand .s {
  font-size: 9.5px;
  color: var(--faint);
  letter-spacing: 0.5px;
  margin-top: -2px;
}
.desk-nav {
  display: none;
}
.right {
  display: flex;
  align-items: center;
  gap: 8px;
}
.m-appbar .icon {
  width: 32px;
  height: 32px;
  border: 1px solid var(--line);
  background: #fff;
  border-radius: 9px;
  display: grid;
  place-items: center;
  color: var(--ink-2);
  cursor: pointer;
}
.m-appbar .icon svg {
  width: 16px;
  height: 16px;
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
.timer.warn {
  background: var(--warning-soft);
  color: var(--warning);
}
.timer.danger {
  background: var(--danger-soft);
  color: var(--danger);
  animation: timer-pulse 1.6s ease-in-out infinite;
}
.timer svg {
  width: 13px;
  height: 13px;
  color: var(--muted);
}
.m-scroll {
  flex: 1;
  width: 100%;
  max-width: 100%;
  overflow-y: auto;
  overflow-x: hidden;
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
  gap: 8px;
}
.seg {
  width: 44px;
  height: 44px;
  border-radius: 12px;
  border: 1px solid var(--line);
  background: #fff;
  color: var(--ink-2);
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
  transition: background 0.18s ease, border-color 0.18s ease, color 0.18s ease, transform 0.12s ease;
}
.seg:hover {
  border-color: #c6d6ee;
}
.seg:active {
  transform: scale(0.97);
}
.seg:focus-visible {
  outline: 2px solid var(--accent);
  outline-offset: 2px;
}
.seg.done {
  background: var(--accent-soft);
  border-color: #c7d7fb;
  color: var(--accent);
}
.seg.now {
  background: var(--accent);
  border-color: var(--accent);
  color: #fff;
  box-shadow: 0 6px 14px rgba(29, 78, 216, 0.22);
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
  overflow-wrap: anywhere;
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
  min-height: 52px;
  padding: 12px 13px;
  border-radius: 13px;
  background: #fff;
  border: 1.5px solid var(--line);
  box-shadow: var(--shadow-1);
  cursor: pointer;
  text-align: left;
  width: 100%;
  transition: border-color 0.18s ease, background 0.18s ease, box-shadow 0.18s ease, transform 0.12s ease;
}
.opt:hover {
  border-color: #c6d6ee;
  background: #fcfdff;
}
.opt:active {
  transform: scale(0.995);
}
.opt:focus-visible {
  outline: 2px solid var(--accent);
  outline-offset: 2px;
}
.opt:disabled {
  opacity: 0.6;
  cursor: not-allowed;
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
  min-width: 0;
  overflow-wrap: anywhere;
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
.nav-row {
  display: flex;
  gap: 10px;
}
.nav-row {
  display: flex;
  gap: 10px;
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
.btn.ghost {
  flex: 0 0 96px;
  width: 96px;
  background: #fff;
  color: var(--ink-2);
}
.btn.primary {
  flex: 1;
  background: var(--accent);
  border-color: transparent;
  color: #fff;
  box-shadow: 0 8px 20px rgba(29, 78, 216, 0.24);
}
.btn:disabled {
  opacity: 0.7;
}

.result-card {
  animation: result-rise 0.24s ease-out;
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
.topic-card {
  margin-top: 16px;
  text-align: left;
  background: #fbfdff;
  border: 1px solid var(--line-soft);
  border-radius: 14px;
  padding: 14px;
}
.topic-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.topic-head h3 {
  margin: 0;
  font-size: 13px;
  font-weight: 600;
}
.topic-head span {
  font-size: 10.5px;
  color: var(--faint);
}
.topic-row {
  margin-top: 10px;
}
.topic-line {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  font-size: 11.5px;
}
.topic-name {
  color: var(--ink-2);
}
.topic-val {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  color: var(--faint);
  font-variant-numeric: tabular-nums;
}
.lv {
  font-style: normal;
  font-size: 9px;
  line-height: 1;
  padding: 2px 4px;
  border-radius: 4px;
  color: var(--danger);
  background: var(--danger-soft);
}
.topic-track {
  margin-top: 5px;
  height: 6px;
  border-radius: 99px;
  background: #e8eef6;
  overflow: hidden;
}
.topic-track i {
  display: block;
  height: 100%;
  border-radius: 99px;
  transition: width 0.24s ease;
}
.topic-track i.mastered {
  background: var(--success);
}
.topic-track i.improving {
  background: var(--warning);
}
.topic-track i.weak {
  background: var(--danger);
}
.topic-tip {
  margin: 10px 0 0;
  font-size: 10.5px;
  color: var(--danger);
}
.rv-topic {
  flex: none;
  margin-top: 2px;
  font-size: 9.5px;
  color: var(--accent);
  background: var(--accent-soft);
  border-radius: 4px;
  padding: 1px 5px;
}
.topic-card {
  margin-top: 16px;
  text-align: left;
  background: #fbfdff;
  border: 1px solid var(--line-soft);
  border-radius: 14px;
  padding: 14px;
}
.topic-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.topic-head h3 {
  margin: 0;
  font-size: 13px;
  font-weight: 600;
}
.topic-head span {
  font-size: 10.5px;
  color: var(--faint);
}
.topic-row {
  margin-top: 10px;
}
.topic-line {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  font-size: 11.5px;
}
.topic-name {
  color: var(--ink-2);
}
.topic-val {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  color: var(--faint);
  font-variant-numeric: tabular-nums;
}
.lv {
  font-style: normal;
  font-size: 9px;
  line-height: 1;
  padding: 2px 4px;
  border-radius: 4px;
  color: var(--danger);
  background: var(--danger-soft);
}
.topic-track {
  margin-top: 5px;
  height: 6px;
  border-radius: 99px;
  background: #e8eef6;
  overflow: hidden;
}
.topic-track i {
  display: block;
  height: 100%;
  border-radius: 99px;
  transition: width 0.24s ease;
}
.topic-track i.mastered {
  background: var(--success);
}
.topic-track i.improving {
  background: var(--warning);
}
.topic-track i.weak {
  background: var(--danger);
}
.topic-tip {
  margin: 10px 0 0;
  font-size: 10.5px;
  color: var(--danger);
}
.rv-topic {
  flex: none;
  margin-top: 2px;
  font-size: 9.5px;
  color: var(--accent);
  background: var(--accent-soft);
  border-radius: 4px;
  padding: 1px 5px;
}
.compare-card {
  margin-top: 12px;
  text-align: left;
  background: #fff;
  border: 1px solid var(--line-soft);
  border-radius: 14px;
  padding: 14px;
}
.compare-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.compare-head h3 {
  margin: 0;
  font-size: 13px;
  font-weight: 600;
}
.score-delta {
  font-size: 11px;
  font-weight: 600;
  padding: 2px 8px;
  border-radius: 999px;
}
.compare-sub {
  margin: 6px 0 0;
  font-size: 10.5px;
  color: var(--faint);
}
.compare-row {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 9px;
  font-size: 11.5px;
}
.c-name {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  color: var(--ink-2);
}
.c-path {
  color: var(--faint);
  font-variant-numeric: tabular-nums;
}
.c-delta {
  font-size: 10px;
  padding: 1px 5px;
  border-radius: 4px;
}
.score-delta.up,
.c-delta.up {
  color: var(--success);
  background: var(--success-soft);
}
.score-delta.down,
.c-delta.down {
  color: var(--danger);
  background: var(--danger-soft);
}
.score-delta.flat,
.c-delta.flat {
  color: var(--muted);
  background: #f1f5f9;
}
.compare-empty {
  margin: 8px 0 0;
  font-size: 10.5px;
  color: var(--faint);
}
.review-filter {
  margin-top: 16px;
  display: flex;
  gap: 6px;
  justify-content: center;
}
.rf {
  height: 30px;
  padding: 0 12px;
  border-radius: 999px;
  border: 1px solid var(--line);
  background: #fff;
  color: var(--muted);
  font-size: 11.5px;
  cursor: pointer;
}
.rf.on {
  background: var(--accent-soft);
  border-color: var(--accent);
  color: var(--accent);
}
.rf:disabled {
  opacity: 0.45;
  cursor: not-allowed;
}
.topic-card {
  margin-top: 16px;
  text-align: left;
  background: #fbfdff;
  border: 1px solid var(--line-soft);
  border-radius: 14px;
  padding: 14px;
}
.topic-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.topic-head h3 {
  margin: 0;
  font-size: 13px;
  font-weight: 600;
}
.topic-head span {
  font-size: 10.5px;
  color: var(--faint);
}
.topic-row {
  margin-top: 10px;
}
.topic-line {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  font-size: 11.5px;
}
.topic-name {
  color: var(--ink-2);
}
.topic-val {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  color: var(--faint);
  font-variant-numeric: tabular-nums;
}
.lv {
  font-style: normal;
  font-size: 9px;
  line-height: 1;
  padding: 2px 4px;
  border-radius: 4px;
  color: var(--danger);
  background: var(--danger-soft);
}
.topic-track {
  margin-top: 5px;
  height: 6px;
  border-radius: 99px;
  background: #e8eef6;
  overflow: hidden;
}
.topic-track i {
  display: block;
  height: 100%;
  border-radius: 99px;
  transition: width 0.24s ease;
}
.topic-track i.mastered {
  background: var(--success);
}
.topic-track i.improving {
  background: var(--warning);
}
.topic-track i.weak {
  background: var(--danger);
}
.topic-tip {
  margin: 10px 0 0;
  font-size: 10.5px;
  color: var(--danger);
}
.rv-topic {
  flex: none;
  margin-top: 2px;
  font-size: 9.5px;
  color: var(--accent);
  background: var(--accent-soft);
  border-radius: 4px;
  padding: 1px 5px;
}
.topic-card {
  margin-top: 16px;
  text-align: left;
  background: #fbfdff;
  border: 1px solid var(--line-soft);
  border-radius: 14px;
  padding: 14px;
}
.topic-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.topic-head h3 {
  margin: 0;
  font-size: 13px;
  font-weight: 600;
}
.topic-head span {
  font-size: 10.5px;
  color: var(--faint);
}
.topic-row {
  margin-top: 10px;
}
.topic-line {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  font-size: 11.5px;
}
.topic-name {
  color: var(--ink-2);
}
.topic-val {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  color: var(--faint);
  font-variant-numeric: tabular-nums;
}
.lv {
  font-style: normal;
  font-size: 9px;
  line-height: 1;
  padding: 2px 4px;
  border-radius: 4px;
  color: var(--danger);
  background: var(--danger-soft);
}
.topic-track {
  margin-top: 5px;
  height: 6px;
  border-radius: 99px;
  background: #e8eef6;
  overflow: hidden;
}
.topic-track i {
  display: block;
  height: 100%;
  border-radius: 99px;
  transition: width 0.24s ease;
}
.topic-track i.mastered {
  background: var(--success);
}
.topic-track i.improving {
  background: var(--warning);
}
.topic-track i.weak {
  background: var(--danger);
}
.topic-tip {
  margin: 10px 0 0;
  font-size: 10.5px;
  color: var(--danger);
}
.rv-topic {
  flex: none;
  margin-top: 2px;
  font-size: 9.5px;
  color: var(--accent);
  background: var(--accent-soft);
  border-radius: 4px;
  padding: 1px 5px;
}
.compare-card {
  margin-top: 12px;
  text-align: left;
  background: #fff;
  border: 1px solid var(--line-soft);
  border-radius: 14px;
  padding: 14px;
}
.compare-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.compare-head h3 {
  margin: 0;
  font-size: 13px;
  font-weight: 600;
}
.score-delta {
  font-size: 11px;
  font-weight: 600;
  padding: 2px 8px;
  border-radius: 999px;
}
.compare-sub {
  margin: 6px 0 0;
  font-size: 10.5px;
  color: var(--faint);
}
.compare-row {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 9px;
  font-size: 11.5px;
}
.c-name {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  color: var(--ink-2);
}
.c-path {
  color: var(--faint);
  font-variant-numeric: tabular-nums;
}
.c-delta {
  font-size: 10px;
  padding: 1px 5px;
  border-radius: 4px;
}
.score-delta.up,
.c-delta.up {
  color: var(--success);
  background: var(--success-soft);
}
.score-delta.down,
.c-delta.down {
  color: var(--danger);
  background: var(--danger-soft);
}
.score-delta.flat,
.c-delta.flat {
  color: var(--muted);
  background: #f1f5f9;
}
.compare-empty {
  margin: 8px 0 0;
  font-size: 10.5px;
  color: var(--faint);
}
.review-filter {
  margin-top: 16px;
  display: flex;
  gap: 6px;
  justify-content: center;
}
.rf {
  height: 30px;
  padding: 0 12px;
  border-radius: 999px;
  border: 1px solid var(--line);
  background: #fff;
  color: var(--muted);
  font-size: 11.5px;
  cursor: pointer;
}
.rf.on {
  background: var(--accent-soft);
  border-color: var(--accent);
  color: var(--accent);
}
.rf:disabled {
  opacity: 0.45;
  cursor: not-allowed;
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

@keyframes result-rise {
  from { opacity: 0; transform: translateY(6px); }
  to { opacity: 1; transform: translateY(0); }
}
@keyframes timer-pulse {
  0%, 100% { opacity: 1; }
  50% { opacity: 0.72; }
}
@media (prefers-reduced-motion: reduce) {
  .seg, .opt, .timer.danger, .result-card, .topic-track i, .score-delta, .c-delta {
    animation: none !important;
    transition: none !important;
  }
}

@keyframes result-rise {
  from { opacity: 0; transform: translateY(6px); }
  to { opacity: 1; transform: translateY(0); }
}
@keyframes timer-pulse {
  0%, 100% { opacity: 1; }
  50% { opacity: 0.72; }
}
@media (prefers-reduced-motion: reduce) {
  .seg, .opt, .timer.danger, .result-card, .topic-track i, .score-delta, .c-delta {
    animation: none !important;
    transition: none !important;
  }
}

.col {
  display: flex;
  flex-direction: column;
  min-width: 0;
}
.side-col {
  margin-top: 12px;
}
.side-col .mcard {
  margin-top: 0;
  margin-bottom: 10px;
  border-radius: 16px;
  padding: 13px 15px;
  background: #fff;
  border: 1px solid rgba(20, 32, 51, 0.06);
  box-shadow: 0 6px 18px rgba(11, 37, 69, 0.045);
}
.side-col .card-h {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8px;
}
.side-col .card-h h3 {
  margin: 0;
  font-size: 13.5px;
  font-weight: 600;
}
.side-col .card-h .more {
  font-size: 12px;
  color: #46536b;
}
.side-col .card-h .link {
  border: 0;
  background: transparent;
  color: var(--accent);
  cursor: pointer;
}
.ti-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  min-height: 30px;
  border-bottom: 1px solid var(--line-soft);
  font-size: 12.5px;
}
.ti-row:last-child {
  border-bottom: 0;
}
.ti-row span {
  /* 固定深色：此卡片是浅色渐变底，若依赖 --muted 继承，
     在深色壁纸主题下可能拿到浅色值 */
  color: #46536b;
}
.ti-row b {
  color: var(--ink);
  font-weight: 600;
}
.ti-row b.ok {
  color: var(--success);
}
.ti-row b.warn {
  color: var(--warning);
}
.side-material-body .material-item h4 {
  margin: 8px 0 4px;
  font-size: 12px;
  font-weight: 600;
}
.side-material-body .material-item p,
.side-empty {
  margin: 0;
  font-size: 12px;
  line-height: 1.65;
  color: #46536b;
}
.side-tips ul {
  margin: 0;
  padding-left: 18px;
  color: #46536b;
  font-size: 12px;
  line-height: 1.8;
}
.side-tips li {
  margin: 0;
}

@media (min-width: 900px) {
  .m-page {
    height: auto;
    min-height: 100dvh;
    overflow: visible;
  }
  .m-appbar {
    padding: 0 32px;
  }
  .desk-nav {
    display: flex;
    align-items: center;
    gap: 4px;
    margin-left: 30px;
    margin-right: auto;
  }
  .desk-nav button {
    height: 32px;
    padding: 0 13px;
    border: 0;
    border-radius: 8px;
    background: transparent;
    color: var(--muted);
    font-size: 12px;
    cursor: pointer;
  }
  .desk-nav button:hover {
    color: var(--ink);
    background: var(--accent-soft);
  }
  .m-scroll {
    display: grid;
    grid-template-columns: minmax(0, 1.25fr) minmax(0, 0.75fr);
    gap: 16px;
    align-items: start;
    width: 100%;
    max-width: 1360px;
    margin: 0 auto;
    padding: 24px 32px 0;
    overflow: visible;
  }
  .side-col {
    margin-top: 0;
  }
  .bottom {
    width: 100%;
    max-width: 1360px;
    margin: 0 auto;
    background: transparent;
    border-top: 0;
    box-shadow: none;
    padding: 16px 32px 28px;
  }
  .btn.ghost {
    flex: 0 0 120px;
    width: 120px;
  }
  .result-actions {
    max-width: 420px;
    margin: 18px 0 0;
  }
}
@media (max-width: 899px) {
  .desk-nav {
    display: none;
  }
}
</style>
