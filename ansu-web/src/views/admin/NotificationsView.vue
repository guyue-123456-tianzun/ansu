<template>
  <AdminShell active="notifications">
    <div class="page-head">
      <div>
        <h1>通知中心</h1>
        <p class="page-sub">全楼处置事件流：告警、申诉、报修与学习动态，按时间倒序。点击条目可跳到对应页面。</p>
      </div>
    </div>

    <EventStreamView />
  </AdminShell>
</template>

<script setup lang="ts">
import AdminShell from '../../components/AdminShell.vue'
import EventStreamView from './EventStreamView.vue'
</script>

<style scoped>
.page-head { flex: none; }
</style>
