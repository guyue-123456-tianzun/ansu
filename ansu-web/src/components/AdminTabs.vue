<template>
  <div v-if="tabs.length" class="admin-tabs">
    <nav ref="strip" class="strip" aria-label="已打开页面">
      <div
        v-for="tab in tabs"
        :key="tab.path"
        class="tab"
        :class="{ on: tab.path === route.path, pinned: tab.pinned }"
      >
        <button
          class="tab-main"
          type="button"
          :aria-current="tab.path === route.path ? 'page' : undefined"
          @click="go(tab.path)"
        >
          <i v-if="tab.pinned" class="pin" aria-hidden="true" />
          <span class="label">{{ tab.title }}</span>
        </button>
        <button
          v-if="!tab.pinned"
          class="x"
          type="button"
          :aria-label="`关闭 ${tab.title}`"
          @click.stop="close(tab.path)"
        >
          ×
        </button>
      </div>
    </nav>
    <button v-if="tabs.length > 2" class="more" type="button" @click="closeOthers">关闭其他</button>
  </div>
</template>

<script setup lang="ts">
import { nextTick, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

type Tab = { path: string; title: string; pinned?: boolean }

const STORAGE_KEY = 'ansu_admin_tabs'
const HOME: Tab = { path: '/admin/dashboard', title: '安全大屏', pinned: true }
const MAX_TABS = 8

const route = useRoute()
const router = useRouter()
const strip = ref<HTMLElement | null>(null)
const tabs = ref<Tab[]>(load())

function load(): Tab[] {
  try {
    const raw = sessionStorage.getItem(STORAGE_KEY)
    const list = raw ? (JSON.parse(raw) as Tab[]) : []
    const valid = Array.isArray(list)
      ? list.filter((t) => t && typeof t.path === 'string' && t.path.startsWith('/admin') && typeof t.title === 'string')
      : []
    return [HOME, ...valid.filter((t) => t.path !== HOME.path)]
  } catch {
    return [HOME]
  }
}

function persist() {
  try {
    sessionStorage.setItem(STORAGE_KEY, JSON.stringify(tabs.value))
  } catch {
    /* 隐私模式下忽略 */
  }
}

function go(path: string) {
  if (path !== route.path) router.push(path)
}

function close(path: string) {
  const index = tabs.value.findIndex((t) => t.path === path)
  if (index < 0) return
  const wasActive = tabs.value[index].path === route.path
  tabs.value.splice(index, 1)
  persist()
  if (!wasActive) return
  const next = tabs.value[index] ?? tabs.value[index - 1] ?? HOME
  router.push(next.path)
}

function closeOthers() {
  const current = tabs.value.find((t) => t.path === route.path) ?? HOME
  tabs.value = [HOME, ...(current.path === HOME.path ? [] : [current])]
  persist()
  if (current.path !== route.path) router.push(current.path)
}

function titleOf(path: string): string {
  const resolved = router.resolve(path)
  return (resolved.meta?.title as string) || '管理端'
}

function sync() {
  if (!route.path.startsWith('/admin')) return
  const path = route.path
  if (tabs.value.some((t) => t.path === path)) return

  // 告警详情只保留一个页签，避免连续点开多条告警后堆满
  if (path.startsWith('/admin/alerts/')) {
    tabs.value = tabs.value.filter((t) => !t.path.startsWith('/admin/alerts/'))
  }
  tabs.value.push({ path, title: titleOf(path) })
  while (tabs.value.length > MAX_TABS) {
    const removable = tabs.value.findIndex((t) => !t.pinned)
    if (removable < 0) break
    tabs.value.splice(removable, 1)
  }
  persist()
  nextTick(() => {
    const el = strip.value?.querySelector('.tab.on') as HTMLElement | null
    el?.scrollIntoView({ block: 'nearest', inline: 'nearest' })
  })
}

function normalizeTitles() {
  let changed = false
  tabs.value = tabs.value.map((tab) => {
    const title = titleOf(tab.path)
    if (title && title !== tab.title) {
      changed = true
      return { ...tab, title }
    }
    return tab
  })
  if (changed) persist()
}

normalizeTitles()

watch(() => route.path, sync, { immediate: true })
</script>

<style scoped>
.admin-tabs {
  flex: none;
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 7px 24px 0;
  background: rgba(11, 35, 58, .52);
  border-bottom: 1px solid rgba(111, 180, 255, .12);
  backdrop-filter: blur(14px);
  -webkit-backdrop-filter: blur(14px);
}
.strip {
  display: flex;
  align-items: flex-end;
  gap: 5px;
  overflow-x: auto;
  scrollbar-width: none;
}
.strip::-webkit-scrollbar { display: none; }
.tab {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  height: 27px;
  padding: 0 6px 0 9px;
  border: 1px solid rgba(111, 180, 255, .14);
  border-bottom-color: transparent;
  border-radius: 8px 8px 0 0;
  background: rgba(255, 255, 255, .06);
  color: #b6cee6;
  font-size: 11px;
  white-space: nowrap;
  transition: color .15s, background .15s, border-color .15s;
}
.tab-main {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 100%;
  padding: 0;
  border: 0;
  background: transparent;
  color: inherit;
  font: inherit;
  cursor: pointer;
}
.tab-main:focus-visible { outline: 2px solid #4d9dff; outline-offset: 1px; border-radius: 5px; }
.tab:hover { color: #d6e9ff; background: rgba(77, 157, 255, .10); }
.tab.on {
  background: rgba(77, 157, 255, .22);
  border-color: rgba(120, 190, 250, .38);
  border-bottom-color: transparent;
  color: #eaf5ff;
}
.pin {
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: #6fd0ff;
  box-shadow: 0 0 0 3px rgba(111, 208, 255, .14);
}
.x {
  width: 15px;
  height: 15px;
  padding: 0;
  border: 0;
  border-radius: 4px;
  background: transparent;
  color: inherit;
  opacity: .55;
  font-size: 13px;
  line-height: 1;
  cursor: pointer;
}
.x:hover { opacity: 1; background: rgba(255, 255, 255, .12); }
.more {
  margin-left: auto;
  flex: none;
  height: 24px;
  padding: 0 9px;
  border: 1px solid rgba(111, 180, 255, .16);
  border-radius: 6px;
  background: transparent;
  color: #8fabca;
  font-size: 10px;
  cursor: pointer;
}
.more:hover { color: #d6e9ff; border-color: rgba(140, 200, 255, .36); }
@media (max-width: 680px) {
  .admin-tabs { padding: 6px 12px 0; }
  .more { display: none; }
}
</style>
