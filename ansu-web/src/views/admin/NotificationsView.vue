<template>
  <AdminShell active="notifications">
    <div class="page-head">
      <div>
        <h1>通知</h1>
        <p class="page-sub">告警、申诉、学习与系统消息，按时间倒序排列。</p>
      </div>
    </div>
    <NotificationView embedded />
  </AdminShell>
</template>

<script setup lang="ts">
import AdminShell from '../../components/AdminShell.vue'
import NotificationView from '../NotificationView.vue'
</script>

<style scoped>
.page-head { flex: none; }
</style>
