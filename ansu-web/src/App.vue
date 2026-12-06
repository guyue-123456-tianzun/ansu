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
  background-image:
    linear-gradient(180deg, rgba(6, 20, 38, 0.10), rgba(6, 20, 38, 0.20)),
    url('./assets/student-night-bg.png');
  background-size: cover;
  background-position: center top;
  background-repeat: no-repeat;
  background-attachment: fixed;
}
/* 背景图之外的兜底色：任何视口都不露出浏览器白底 */
html:has(body.student-theme) {
  background-color: #0b2545;
}
body.student-theme #app {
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
  background: rgba(248, 252, 255, 0.72);
  border-color: rgba(255, 255, 255, 0.58);
  box-shadow: 0 18px 42px -26px rgba(3, 12, 24, 0.65);
  backdrop-filter: blur(7px);
  -webkit-backdrop-filter: blur(7px);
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
