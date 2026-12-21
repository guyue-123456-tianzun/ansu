<template>
  <nav class="student-topnav" aria-label="学生端导航">
    <button
      :class="{ on: active === 'home' }"
      :aria-current="active === 'home' ? 'page' : undefined"
      @click="go('/m/home')"
    >
      首页
    </button>
    <button
      :class="{ on: active === 'notifications' }"
      :aria-current="active === 'notifications' ? 'page' : undefined"
      @click="go('/m/notifications')"
    >
      通知<span v-if="unread" class="nav-badge">{{ unread }}</span>
    </button>
    <button
      :class="{ on: active === 'repairs' }"
      :aria-current="active === 'repairs' ? 'page' : undefined"
      @click="go('/m/repairs')"
    >
      报修
    </button>
    <button
      :class="{ on: active === 'qa' }"
      :aria-current="active === 'qa' ? 'page' : undefined"
      @click="go('/m/qa')"
    >
      问规定
    </button>
    <button
      :class="{ on: active === 'profile' }"
      :aria-current="active === 'profile' ? 'page' : undefined"
      @click="go('/m/profile')"
    >
      我的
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
.student-topnav {
  display: none;
  align-items: center;
  gap: 4px;
  margin-left: 30px;
  margin-right: auto;
}
.student-topnav button {
  position: relative;
  height: 32px;
  padding: 0 13px;
  border: 0;
  border-radius: 8px;
  background: transparent;
  color: var(--muted);
  font-size: 12px;
  cursor: pointer;
}
.student-topnav button:hover {
  color: var(--ink);
  background: var(--accent-soft);
}
.student-topnav button.on {
  color: var(--accent);
  background: var(--accent-soft);
  font-weight: 600;
}
.nav-badge {
  position: absolute;
  top: 2px;
  right: 5px;
  min-width: 13px;
  height: 13px;
  padding: 0 3px;
  border-radius: 7px;
  background: var(--danger);
  color: #fff;
  font-size: 8px;
  font-weight: 600;
  display: grid;
  place-items: center;
  line-height: 1;
}
@media (min-width: 900px) {
  .student-topnav {
    display: flex;
  }
}
</style>
