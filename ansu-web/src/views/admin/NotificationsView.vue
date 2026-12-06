<template>
  <AdminShell active="notifications">
    <div class="page-head">
      <div>
        <h1>通知中心</h1>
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
