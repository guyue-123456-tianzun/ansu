<template>
  <nav class="student-tabbar" aria-label="学生端底部导航">
    <button
      class="tab"
      :class="{ active: active === 'home' }"
      :aria-current="active === 'home' ? 'page' : undefined"
      @click="go('/m/home')"
    >
      <svg viewBox="0 0 24 24" fill="none"><path d="M4 20V9.5L12 4l8 5.5V20" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round" /><path d="M9.5 20v-5h5v5" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round" /></svg>
      首页<span v-if="active === 'home'" class="dot-ind" />
    </button>
    <button
      class="tab"
      :class="{ active: active === 'notifications' }"
      :aria-current="active === 'notifications' ? 'page' : undefined"
      @click="go('/m/notifications')"
    >
      <svg viewBox="0 0 24 24" fill="none"><path d="M6 17h12l-1.4-2.2V10a4.6 4.6 0 0 0-9.2 0v4.8L6 17Z" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" /><path d="M10.2 20a2 2 0 0 0 3.6 0" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" /></svg>
      通知<span v-if="unread" class="tab-badge">{{ unread }}</span>
    </button>
    <button
      class="tab"
      :class="{ active: active === 'repairs' }"
      :aria-current="active === 'repairs' ? 'page' : undefined"
      @click="go('/m/repairs')"
    >
      <svg viewBox="0 0 24 24" fill="none"><path d="M14.5 6.5a3.8 3.8 0 0 0-5.2 4.3L4 16v3h3l5.2-5.3a3.8 3.8 0 0 0 4.3-5.2l-2.2 2.2-2.1-2.1 2.3-2.1Z" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" /></svg>
      报修<span v-if="active === 'repairs'" class="dot-ind" />
    </button>
    <button
      class="tab"
      :class="{ active: active === 'qa' }"
      :aria-current="active === 'qa' ? 'page' : undefined"
      @click="go('/m/qa')"
    >
      <svg viewBox="0 0 24 24" fill="none"><path d="M5 5h14v12H9l-4 3V5Z" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round" /><path d="M9.5 9.5h5M9.5 12.5h3.5" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" /></svg>
      问规定<span v-if="active === 'qa'" class="dot-ind" />
    </button>
    <button
      class="tab"
      :class="{ active: active === 'profile' }"
      :aria-current="active === 'profile' ? 'page' : undefined"
      @click="go('/m/profile')"
    >
      <svg viewBox="0 0 24 24" fill="none"><circle cx="12" cy="8" r="3.4" stroke="currentColor" stroke-width="1.7" /><path d="M5 20c.6-3.6 3.4-5.5 7-5.5s6.4 1.9 7 5.5" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" /></svg>
      我的<span v-if="active === 'profile'" class="dot-ind" />
    </button>
  </nav>
</template>

<script setup lang="ts">
import { useRouter } from 'vue-router'

defineProps<{
  active: 'home' | 'notifications' | 'repairs' | 'qa' | 'profile'
  unread?: number
}>()

const router = useRouter()

function go(path: string) {
  if (router.currentRoute.value.path !== path) {
    router.push(path)
  }
}
</script>

<style scoped>
.student-tabbar {
  position: sticky;
  bottom: 0;
  height: 64px;
  flex: none;
  background: #fff;
  border-top: 1px solid var(--line-soft);
  display: grid;
  grid-template-columns: repeat(5, 1fr);
  padding: 6px 12px 8px;
  z-index: 6;
}
.student-tabbar .tab {
  position: relative;
  border: 0;
  background: transparent;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 2px;
  font-size: 9.5px;
  color: var(--faint);
  cursor: pointer;
}
.student-tabbar .tab svg {
  width: 20px;
  height: 20px;
}
.student-tabbar .tab.active {
  color: var(--accent);
  font-weight: 600;
}
.dot-ind {
  width: 4px;
  height: 4px;
  border-radius: 50%;
  background: var(--accent);
  margin-top: 1px;
}
.tab-badge {
  position: absolute;
  top: -2px;
  right: 16%;
  min-width: 15px;
  height: 15px;
  padding: 0 4px;
  border-radius: 8px;
  background: var(--danger);
  color: #fff;
  font-size: 9px;
  display: grid;
  place-items: center;
}
@media (min-width: 900px) {
  .student-tabbar {
    display: none;
  }
}
</style>
