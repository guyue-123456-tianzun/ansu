<template>
  <div class="c-page">
    <header class="c-head">
      <div>
        <h1>辅导员工作台</h1>
        <p>重点宿舍与教育数据，只读；处置动作仍由宿管/管理员执行。</p>
      </div>
      <div class="c-actions">
        <span class="who">{{ userName }}</span>
        <button class="btn" :disabled="loading" @click="load">刷新</button>
        <button class="link" @click="switchRole">切换角色</button>
      </div>
    </header>

    <div v-if="error" class="banner"><span>{{ error }}</span><button class="btn sm" @click="load">重试</button></div>

    <div class="kpis">
      <div class="kpi"><span>重点宿舍</span><b class="num">{{ stats.focus_dorms ?? 0 }}</b><em>信用 &lt; 80 或有违规</em></div>
      <div class="kpi warn"><span>未闭环告警</span><b class="num">{{ stats.open_alerts ?? 0 }}</b><em>待处置</em></div>
      <div class="kpi"><span>待复核申诉</span><b class="num">{{ stats.pending_appeals ?? 0 }}</b><em>需要宿管处理</em></div>
      <div class="kpi ok"><span>学习通过（80+）</span><b class="num">{{ stats.learning_passed ?? 0 }}</b><em>80 分及以上</em></div>
    </div>

    <section class="card">
      <div class="card-head"><h3>重点宿舍</h3><span>按信用分升序、违规次数降序</span></div>
      <div class="table">
        <div class="thead">
          <span>宿舍</span><span class="right">信用分</span><span class="right">违规</span>
          <span class="right">未闭环告警</span><span class="right">报修中</span><span>状态</span>
        </div>
        <div v-if="loading && rows.length === 0" class="empty">正在加载…</div>
        <div v-else-if="rows.length === 0" class="empty">暂无需要重点关注的宿舍</div>
        <div v-for="d in rows" :key="d.room_no" class="trow">
          <span class="room num">{{ d.room_no }}</span>
          <span class="right num" :class="{ danger: d.credit_score < 80 }">{{ d.credit_score }}</span>
          <span class="right num">{{ d.violation_count }}</span>
          <span class="right num">{{ d.open_alerts }}</span>
          <span class="right num">{{ d.open_repairs }}</span>
          <span><span class="tag" :class="{ locked: d.lock_until }">{{ d.lock_until ? '已锁定' : '正常' }}</span></span>
        </div>
      </div>
    </section>

    <p class="note">说明：信用分低于 80 或有过违规的宿舍会进入列表；锁定状态由三次违规规则触发，解锁需管理员操作。</p>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import http from '../../api/http'

const router = useRouter()
const userName = (() => {
  try {
    return JSON.parse(localStorage.getItem('ansu_user') || '{}').display_name || '辅导员'
  } catch {
    return '辅导员'
  }
})()

function switchRole() {
  localStorage.removeItem('ansu_token')
  localStorage.removeItem('ansu_user')
  router.push('/login')
}

const stats = ref<any>({})
const rows = ref<any[]>([])
const loading = ref(true)
const error = ref('')

async function load() {
  loading.value = true
  try {
    const res: any = await http.get('/counselor/overview')
    stats.value = res.data.stats || {}
    rows.value = res.data.focus_dorms || []
    error.value = ''
  } catch (e: any) {
    error.value = e?.response?.data?.message || '加载失败'
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.c-page { max-width: 1080px; margin: 0 auto; padding: 24px 22px 60px; }
.c-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 12px; flex-wrap: wrap; }
.c-actions { display: flex; align-items: center; gap: 8px; }
.who { font-size: 11px; color: var(--muted); }
.link { border: 0; background: none; color: var(--accent); font-size: 11.5px; cursor: pointer; padding: 0; }
.c-head h1 { margin: 0; font-size: 24px; font-weight: 600; letter-spacing: -0.5px; }
.c-head p { margin: 4px 0 0; font-size: 12.5px; color: var(--muted); }
.btn {
  height: 34px; padding: 0 14px; border-radius: 9px; border: 1px solid var(--line);
  background: #fff; color: var(--ink); font-size: 12.5px; cursor: pointer;
}
.btn.sm { height: 28px; padding: 0 10px; font-size: 11.5px; }
.banner {
  margin-top: 12px; display: flex; justify-content: space-between; align-items: center;
  padding: 9px 12px; border-radius: 10px; background: var(--danger-soft); color: #8f1111; font-size: 12px;
}
.kpis { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 12px; margin-top: 16px; }
.kpi { background: #fff; border: 1px solid var(--line-soft); border-radius: 14px; padding: 12px 16px; }
.kpi span { font-size: 11.5px; color: var(--muted); }
.kpi b { display: block; margin-top: 3px; font-size: 24px; font-weight: 600; }
.kpi em { font-style: normal; font-size: 10.5px; color: var(--faint); }
.kpi.warn b { color: var(--warning); }
.kpi.ok b { color: var(--success); }
.card {
  margin-top: 16px; background: #fff; border: 1px solid var(--line-soft); border-radius: 16px;
  padding: 14px 16px; box-shadow: var(--shadow-1);
}
.card-head { display: flex; align-items: center; justify-content: space-between; }
.card-head h3 { margin: 0; font-size: 14px; font-weight: 600; }
.card-head span { font-size: 11px; color: var(--faint); }
.table { margin-top: 8px; }
.thead, .trow {
  display: grid; grid-template-columns: 1fr 90px 70px 110px 80px 80px; gap: 8px;
  align-items: center; padding: 9px 4px; font-size: 12px;
}
.thead { color: var(--faint); font-size: 10.5px; border-bottom: 1px solid var(--line-soft); }
.trow { border-bottom: 1px solid var(--line-soft); }
.trow:last-child { border-bottom: 0; }
.right { justify-self: end; text-align: right; }
.room { font-weight: 600; }
.danger { color: var(--danger); font-weight: 600; }
.tag { font-size: 10px; padding: 1px 6px; border-radius: 4px; background: var(--success-soft); color: var(--success); }
.tag.locked { background: var(--danger-soft); color: var(--danger); }
.empty { padding: 30px 4px; text-align: center; color: var(--faint); font-size: 12px; }
.note { margin: 12px 0 0; font-size: 10.5px; color: var(--faint); line-height: 1.6; }
@media (max-width: 900px) {
  .kpis { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .thead, .trow { grid-template-columns: 1fr 64px 52px 84px 60px; }
  .thead span:nth-child(6), .trow span:nth-child(6) { display: none; }
}
</style>
