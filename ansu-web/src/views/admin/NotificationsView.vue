<template>
  <AdminShell active="notifications">
    <div class="page-head">
      <div>
        <h1>通知</h1>
        <p class="page-sub">事件流展示全局处置动态，我的通知是个人收件箱。</p>
      </div>
    </div>

    <div class="seg" role="tablist" aria-label="通知视图切换">
      <button
        role="tab"
        :aria-selected="tab === 'events'"
        :class="{ on: tab === 'events' }"
        @click="tab = 'events'"
      >事件流</button>
      <button
        role="tab"
        :aria-selected="tab === 'mine'"
        :class="{ on: tab === 'mine' }"
        @click="tab = 'mine'"
      >我的通知</button>
    </div>

    <EventStreamView v-if="tab === 'events'" />
    <NotificationView v-else embedded />
  </AdminShell>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import AdminShell from '../../components/AdminShell.vue'
import EventStreamView from './EventStreamView.vue'
import NotificationView from '../NotificationView.vue'

const tab = ref<'events' | 'mine'>('events')
</script>

<style scoped>
.page-head { flex: none; }
.seg {
  flex: none;
  display: inline-flex;
  gap: 4px;
  padding: 3px;
  border: 1px solid rgba(122, 180, 240, .16);
  border-radius: 10px;
  background: rgba(255, 255, 255, .04);
}
.seg button {
  height: 30px;
  padding: 0 16px;
  border: 0;
  border-radius: 8px;
  background: transparent;
  color: #a8c3de;
  font-size: 12.5px;
  cursor: pointer;
}
.seg button.on {
  background: rgba(77, 157, 255, .22);
  color: #eaf5ff;
  font-weight: 500;
}
</style>
