<template>
  <el-config-provider :locale="zhCn">
    <router-view />
    <AssistantWidget v-if="showAssistant" />
  </el-config-provider>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { ElConfigProvider } from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import AssistantWidget from './components/AssistantWidget.vue'

const route = useRoute()
const showAssistant = computed(() => route.path !== '/login')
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
</style>
