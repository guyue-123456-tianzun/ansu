import { ref } from 'vue'
import http from '../api/http'

export type QaCapability = { key: string; title: string; desc: string; example?: string }
export type QaStarter = { title: string; q: string }
export type QaCatalogData = {
  greeting: string
  capabilities: QaCapability[]
  starters: QaStarter[]
  suggestions: string[]
}

export const DEFAULT_CATALOG: QaCatalogData = {
  greeting: '我是小安。用电、申诉、报修、本宿舍状态都可以问我，回答会附上规定依据。',
  capabilities: [
    { key: 'regulation', title: '查规定', desc: '违规电器、处罚依据、信用恢复', example: '热得快算违规吗？' },
    { key: 'status', title: '看本宿舍状态', desc: '信用分、告警、锁定与报修进度', example: '我的信用分还剩多少？' },
    { key: 'disposal', title: '看处置', desc: '为什么跳闸、多久恢复、怎么申诉', example: '跳闸了怎么办？' },
    { key: 'repair', title: '去报修', desc: '插座、线路故障与工单进度', example: '插座坏了怎么报修？' },
  ],
  starters: [
    { title: '违规判定', q: '热得快算违规吗？' },
    { title: '断电恢复', q: '跳闸了怎么办？' },
    { title: '本宿舍状态', q: '我的信用分还剩多少？' },
    { title: '报修流程', q: '插座坏了怎么报修？' },
  ],
  suggestions: ['热得快算违规吗？', '跳闸了怎么办？', '我的信用分还剩多少？'],
}

/**
 * 能力目录：后端 /qa/capabilities 是唯一来源（与能力自述模板、域外拒答同源），
 * 接口不可用时回退到内置默认值。
 */
export function useQaCatalog() {
  const catalog = ref<QaCatalogData>({
    ...DEFAULT_CATALOG,
    capabilities: [...DEFAULT_CATALOG.capabilities],
    starters: [...DEFAULT_CATALOG.starters],
    suggestions: [...DEFAULT_CATALOG.suggestions],
  })

  async function load() {
    // 登录页阶段没有令牌，直接跳过，避免未登录就请求受保护接口产生 401
    if (!localStorage.getItem('ansu_token')) return
    try {
      const res: any = await http.get('/qa/capabilities')
      const data = res?.data
      if (data && Array.isArray(data.capabilities) && data.capabilities.length) {
        catalog.value = {
          greeting: data.greeting || DEFAULT_CATALOG.greeting,
          capabilities: data.capabilities,
          starters: Array.isArray(data.starters) && data.starters.length ? data.starters : DEFAULT_CATALOG.starters,
          suggestions:
            Array.isArray(data.suggestions) && data.suggestions.length ? data.suggestions : DEFAULT_CATALOG.suggestions,
        }
      }
    } catch {
      // 目录接口不可用时继续用内置默认值
    }
  }

  return { catalog, load }
}