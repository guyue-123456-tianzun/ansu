<template>
  <div class="nf">
    <div class="nf-bg" aria-hidden="true" />
    <section class="nf-card">
      <span class="nf-code num">404</span>
      <h1>这个页面走丢了</h1>
      <p>地址可能已经变更，或者当前身份没有访问权限。</p>
      <div class="nf-actions">
        <button class="primary" type="button" @click="goHome">回到{{ homeLabel }}</button>
        <button class="ghost" type="button" @click="router.back()">返回上一页</button>
      </div>
      <p class="nf-foot">安宿 · 学生社区用电安全闭环系统</p>
    </section>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '../stores/auth'

const router = useRouter()
const auth = useAuthStore()

const isStudent = computed(() => auth.user?.role === 'student')
const homePath = computed(() => (isStudent.value ? '/m/home' : '/admin/dashboard'))
const homeLabel = computed(() => (isStudent.value ? '首页' : '安全大屏'))

function goHome() {
  router.push(homePath.value)
}
</script>

<style scoped>
.nf {
  position: relative;
  min-height: 100dvh;
  display: grid;
  place-items: center;
  padding: 24px;
  background: #05121f;
  color: #edf6ff;
  overflow: hidden;
}
.nf-bg {
  position: absolute;
  inset: 0;
  background:
    radial-gradient(900px 520px at 50% 38%, rgba(40, 190, 220, .18), transparent 68%),
    radial-gradient(700px 420px at 82% 88%, rgba(47, 123, 255, .16), transparent 66%),
    linear-gradient(rgba(111, 208, 255, .05) 1px, transparent 1px),
    linear-gradient(90deg, rgba(111, 208, 255, .05) 1px, transparent 1px);
  background-size: auto, auto, 40px 40px, 40px 40px;
}
.nf-card {
  position: relative;
  width: min(460px, 100%);
  padding: 30px 30px 24px;
  border-radius: 18px;
  border: 1px solid rgba(126, 190, 240, .22);
  background: linear-gradient(158deg, rgba(20, 48, 80, .82), rgba(8, 26, 46, .9));
  box-shadow: 0 30px 70px -30px rgba(0, 0, 0, .85), inset 0 1px 0 rgba(255, 255, 255, .08);
  backdrop-filter: blur(18px);
  -webkit-backdrop-filter: blur(18px);
}
.nf-code {
  display: block;
  font-size: 54px;
  line-height: 1;
  font-weight: 700;
  letter-spacing: 2px;
  color: rgba(111, 208, 255, .9);
}
.nf-card h1 {
  margin: 14px 0 8px;
  font-size: 22px;
  letter-spacing: -.3px;
}
.nf-card p {
  margin: 0;
  color: #9fbcd9;
  font-size: 13px;
  line-height: 1.7;
}
.nf-actions {
  display: flex;
  gap: 10px;
  margin-top: 22px;
}
.nf-actions button {
  height: 36px;
  padding: 0 16px;
  border-radius: 9px;
  font-size: 12.5px;
  cursor: pointer;
}
.nf-actions .primary {
  border: 1px solid transparent;
  background: linear-gradient(140deg, #3b8dff, #1d63d6);
  color: #fff;
  box-shadow: 0 12px 28px -16px rgba(59, 141, 255, .9);
}
.nf-actions .primary:hover { background: linear-gradient(140deg, #4d9bff, #236fdd); }
.nf-actions .ghost {
  border: 1px solid rgba(126, 190, 240, .28);
  background: transparent;
  color: #cfe3f8;
}
.nf-actions .ghost:hover { border-color: rgba(140, 200, 255, .5); color: #fff; }
.nf-foot {
  margin-top: 22px;
  padding-top: 14px;
  border-top: 1px solid rgba(126, 190, 240, .14);
  font-size: 10.5px;
  color: #6f8fb2;
  letter-spacing: .3px;
}
@media (max-width: 480px) {
  .nf-card { padding: 24px 20px 20px; }
  .nf-code { font-size: 44px; }
}
</style>
