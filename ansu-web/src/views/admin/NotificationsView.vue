<template>
  <AdminShell active="notifications">
    <div class="admin-page-head">
      <div>
        <h1>通知</h1>
        <p>告警、申诉、学习与系统消息，按时间倒序排列。</p>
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
.admin-page-head { flex: none; }
.admin-page-head h1 { margin: 0; font-size: 24px; line-height: 32px; letter-spacing: -.4px; }
.admin-page-head p { margin: 4px 0 0; color: var(--muted); font-size: 12px; }
</style>
