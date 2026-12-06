<template>
  <el-config-provider :locale="zhCn">
    <router-view />
    <AssistantWidget v-if="showAssistant" />
  </el-config-provider>
</template>

<script setup lang="ts">
import { computed, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElConfigProvider } from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import AssistantWidget from './components/AssistantWidget.vue'

const route = useRoute()
const showAssistant = computed(() => route.path !== '/login')
const isStudentPage = computed(() => route.path.startsWith('/m/'))

watch(
  isStudentPage,
  (value) => {
    if (value) document.body.classList.add('student-theme')
    else document.body.classList.remove('student-theme')
  },
  { immediate: true },
)
</script>

<style>
html,
body,
#app {
  height: 100%;
  margin: 0;
  font-family: 'PingFang SC', 'Microsoft YaHei', 'Noto Sans SC', sans-serif;
  background: var(--bg);
  color: var(--ink);
}

/* 防御：历史热更新可能残留第二条管理端页签栏，同一容器只显示一条 */
main.console-main > .admin-tabs ~ .admin-tabs,
.console-body > .admin-tabs ~ .admin-tabs {
  display: none;
}

/* 学生端：夜间寝室磨砂背景 + 半透明卡片，避免纯白大底 */
body.student-theme {
  --accent: #3b8dff;
  --accent-soft: rgba(59, 141, 255, 0.16);
  --line: rgba(120, 160, 205, 0.24);
  --line-soft: rgba(120, 160, 205, 0.14);
  background-color: #0b2545;
  background-image: none;
}
/* 壁纸独立成固定层：始终铺满整个视口，不受 body 高度和滚动影响，
   页面再长也不会出现图片提前结束、下面接一块纯色的断层。 */
body.student-theme::before {
  content: '';
  position: fixed;
  inset: 0;
  z-index: 0;
  pointer-events: none;
  background-color: #0b2545;
  background-image:
    linear-gradient(180deg, rgba(6, 20, 38, 0.10), rgba(6, 20, 38, 0.20)),
    url('./assets/student-night-bg.png');
  background-size: cover;
  background-position: center top;
  background-repeat: no-repeat;
}
/* 背景图之外的兜底色：任何视口都不露出浏览器白底 */
html:has(body.student-theme) {
  background-color: #0b2545;
}
body.student-theme #app {
  position: relative;
  z-index: 1;
  background: transparent;
}
body.student-theme .m-page {
  background: transparent;
}
body.student-theme .m-page .mcard,
body.student-theme .m-page .card,
body.student-theme .m-page .q-card,
body.student-theme .m-page .result-card,
body.student-theme .m-page .side-col .mcard {
  /* 与首页 hero 大卡片同一套浅蓝高亮渐变，亮度对齐 */
  background:
    radial-gradient(120% 150% at 100% 0%, rgba(111, 208, 255, 0.22) 0%, rgba(111, 208, 255, 0) 55%),
    linear-gradient(135deg, rgba(250, 253, 255, 0.95) 0%, rgba(234, 244, 255, 0.93) 56%, rgba(223, 238, 255, 0.91) 100%);
  border-color: rgba(214, 231, 251, 0.9);
  box-shadow: 0 18px 40px -30px rgba(29, 78, 216, 0.35);
  backdrop-filter: blur(9px);
  -webkit-backdrop-filter: blur(9px);
}
body.student-theme .m-page .m-appbar,
body.student-theme .m-page .ask-bar {
  --ink: var(--on-dark);
  --ink-2: var(--on-dark);
  --muted: var(--on-dark-muted);
  --faint: var(--on-dark-muted);
  --line: rgba(255, 255, 255, 0.2);
  background: rgba(8, 26, 48, 0.76);
  border-bottom: 1px solid rgba(255, 255, 255, 0.14);
  color: var(--on-dark);
  backdrop-filter: blur(18px);
  -webkit-backdrop-filter: blur(18px);
}
body.student-theme .m-page .m-appbar .icon,
body.student-theme .m-page .m-appbar .icon-btn {
  background: rgba(255, 255, 255, 0.12);
  border-color: rgba(255, 255, 255, 0.22);
  color: var(--on-dark);
}
body.student-theme .m-page .m-appbar .badge {
  border-color: #0b2545;
}
</style>
