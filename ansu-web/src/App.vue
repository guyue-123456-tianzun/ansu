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
  font-family: var(--font-sans);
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
  /* 卡片之外的页面级文字（标题、说明、空状态）在深色壁纸上用浅色 */
  --ink: #eaf2ff;
  --ink-2: #c2d4ec;
  --muted: #9db3cf;
  --faint: #8098b8;
  color: var(--ink);
}
body.student-theme .m-page .mcard,
body.student-theme .m-page .card,
body.student-theme .m-page .q-card,
body.student-theme .m-page .result-card,
body.student-theme .m-page .starter,
body.student-theme .m-page .tips,
body.student-theme .m-page .hint-card,
body.student-theme .m-page .side-col .mcard {
  /* 与首页 hero 大卡片同一套浅蓝高亮渐变，亮度对齐。
     文字比全局浅色上下文再深一档：侧栏字号偏小（11.5–12px），
     青灰在浅蓝渐变上容易显脏。 */
  --ink: #142033;
  --ink-2: #33415c;
  --muted: #46536b;
  --faint: #55657a;
  background:
    radial-gradient(120% 150% at 100% 0%, rgba(111, 208, 255, 0.22) 0%, rgba(111, 208, 255, 0) 55%),
    linear-gradient(135deg, rgba(250, 253, 255, 0.95) 0%, rgba(234, 244, 255, 0.93) 56%, rgba(223, 238, 255, 0.91) 100%);
  border-color: rgba(214, 231, 251, 0.9);
  box-shadow: 0 18px 40px -30px rgba(29, 78, 216, 0.35);
  color: var(--ink);
  backdrop-filter: blur(9px);
  -webkit-backdrop-filter: blur(9px);
}
/* 承载白底/浅色底的容器统一声明为「浅色上下文」：字色变量恢复深色。
   凡是内部有 background:#fff 的块，都要挂到这里，否则会继承深色壁纸的浅色变量，
   表现为白底浅字、看不清。 */
body.student-theme .m-page .hero,
body.student-theme .m-page .alert-card,
body.student-theme .m-page .material-card,
body.student-theme .m-page .topic-card,
body.student-theme .m-page .compare-card,
body.student-theme .m-page .review-item,
body.student-theme .m-page .sig-card,
body.student-theme .m-page .ev-card,
body.student-theme .m-page .explain,
body.student-theme .m-page .bottom,
body.student-theme .m-page .btn,
body.student-theme .m-page .seg,
body.student-theme .m-page .chips button,
body.student-theme .m-page .cats button,
body.student-theme .m-page .answer,
body.student-theme .m-page .chart-empty,
body.student-theme .m-page .photo-add {
  --ink: #142033;
  --ink-2: #33415c;
  --muted: #4a5a72;
  --faint: #5a6a7f;
}
/* 底部标签栏：深色玻璃上浅色字。
   注意：只作用于 .m-tabbar。部分页面（告警详情、安全学习）的 .bottom
   是白底操作栏，若一并套用浅色字会出现白底白字，故排除在外。 */
/* 白底列表/工单卡片（通知列表、报修工单）：显式恢复深色字，避免继承壁纸浅色变量 */
body.student-theme .m-page .list,
body.student-theme .m-page .ticket,
body.student-theme .m-page .form-card,
body.student-theme .m-page .profile-card,
body.student-theme .m-page .menu-card {
  --ink: #142033;
  --ink-2: #33415c;
  --muted: #3f4f66;
  --faint: #4d5d74;
  color: var(--ink);
}
body.student-theme .m-page .m-tabbar {
  --ink: var(--on-dark);
  --ink-2: var(--on-dark);
  --muted: var(--on-dark-muted);
  --faint: var(--on-dark-muted);
  background: rgba(8, 26, 48, 0.9);
  border-color: rgba(150, 190, 235, 0.16);
  color: var(--on-dark);
}

/* 白底操作栏（.bottom 且自身为白底）：保持深色字，避免被页面级浅色变量污染 */
body.student-theme .m-page .bottom {
  --ink: #142033;
  --ink-2: #43536a;
  --muted: #55657a;
  --faint: #5a6a7f;
  color: var(--ink);
}
/* 弹出面板保持白底深字，避免浅色字落到白底上 */
body.student-theme .m-page .sheet {
  --ink: #142033;
  --ink-2: #43536a;
  --muted: #55657a;
  --faint: #5a6a7f;
  background: #fff;
}
body.student-theme .m-page .m-appbar,
body.student-theme .m-page .ask-bar {
  --ink: var(--on-dark);
  --ink-2: var(--on-dark);
  --muted: var(--on-dark-muted);
  --faint: var(--on-dark-muted);
  --line: rgba(255, 255, 255, 0.2);
  background: rgba(8, 26, 48, 0.78);
  color: var(--on-dark);
  backdrop-filter: blur(18px);
  -webkit-backdrop-filter: blur(18px);
}
body.student-theme .m-page .m-appbar {
  border-bottom: 1px solid rgba(255, 255, 255, 0.14);
}
body.student-theme .m-page .ask-bar {
  border-top: 1px solid rgba(255, 255, 255, 0.14);
}
/* .ghost 是用于让标题居中的空占位，不能套用可见的背景与边框 */
body.student-theme .m-page .m-appbar .icon:not(.ghost),
body.student-theme .m-page .m-appbar .icon-btn {
  background: rgba(255, 255, 255, 0.12);
  border-color: rgba(255, 255, 255, 0.22);
  color: var(--on-dark);
}
body.student-theme .m-page .m-appbar .icon.ghost {
  background: transparent;
  border-color: transparent;
  color: transparent;
}
body.student-theme .m-page .m-appbar .badge {
  border-color: #0b2545;
}
/* 顶栏头像：深色玻璃底，避免浅色圆底上浅色字看不清 */
body.student-theme .m-page .m-appbar .avatar,
body.student-theme .m-page .m-appbar .avatar.lg {
  background: rgba(255, 255, 255, 0.14);
  border: 1px solid rgba(255, 255, 255, 0.24);
  color: var(--on-dark);
}
/* 桌面导航：hover / 当前项统一用低透明蓝，替换掉残留的白底 */
body.student-theme .m-page .desk-nav button:hover,
body.student-theme .m-page .desk-nav button.on {
  background: rgba(108, 176, 255, 0.18);
  color: var(--accent-on-dark);
}
</style>
