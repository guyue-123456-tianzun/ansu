import { ref } from 'vue'
import { createTyper, type Typer } from '../utils/typer'

export type Citation = {
  chunk_id?: number | string
  document_title?: string
  article_no?: string | null
  chapter?: string | null
  chunk_no?: number
  snippet?: string
  content?: string
  version?: string | null
  effective_from?: string | null
  effective_to?: string | null
  expired?: boolean
  anchor_index?: number | null
}

export type QaLink = { label: string; path: string }
export type QaStatus = { phase: string; label: string; done: boolean; elapsed_ms: number }
export type QaTrace = {
  query?: string
  expanded_query?: string
  chunks?: number
  model?: string | null
  hit_source?: string
  retried?: boolean
  intent?: string
  [key: string]: unknown
}
export type QaMeta = {
  hit_source?: string
  intent?: string
  citations?: Citation[]
  links?: QaLink[]
  latency_ms?: number
  model?: string | null
  request_id?: string
  trace?: QaTrace
}
export type ChatTurn = { role: 'user' | 'assistant'; content: string }
export type QaDone = { request_id?: string; elapsed_ms?: number }
export type QaHandlers = {
  onStatus?: (status: QaStatus) => void
  onMeta?: (meta: QaMeta) => void
  onDelta?: (text: string) => void
  onDone?: (done: QaDone) => void
}
export type StreamOutcome = 'done' | 'aborted'

type SseBlock = { name: string; data: string }

function parseBlock(block: string): SseBlock | null {
  let name = 'message'
  const dataLines: string[] = []
  for (const line of block.split(/\r?\n/)) {
    if (line.startsWith('event:')) name = line.slice(6).trim()
    else if (line.startsWith('data:')) dataLines.push(line.slice(5).replace(/^ /, ''))
  }
  if (!dataLines.length) return null
  return { name, data: dataLines.join('\n') }
}

function parseJson<T>(raw: string, fallback: T): T {
  try {
    return JSON.parse(raw) as T
  } catch {
    return fallback
  }
}

/**
 * 小安问答 SSE（status / meta / delta / done）解析，浮窗与「问规定」页共用。
 * 服务端一次推完 delta 后即可释放连接；逐字显示节奏由前端打字机按“黄金比例”控制，
 * 打字机输出的增量再交给组件的 onDelta，组件侧无需关心节奏细节。
 * 支持停止生成：abort() 后 start() 返回 'aborted'，调用方保留已输出内容且不触发兜底。
 */
export function useQaStream() {
  const active = ref(false)
  let controller: AbortController | null = null
  let typer: Typer | null = null
  let aborted = false

  async function start(question: string, history: ChatTurn[], handlers: QaHandlers): Promise<StreamOutcome> {
    aborted = false
    active.value = true
    const ctrl = new AbortController()
    controller = ctrl
    const token = localStorage.getItem('ansu_token')

    let emitted = 0
    const current = createTyper((shown) => {
      if (shown.length > emitted) {
        const delta = shown.slice(emitted)
        emitted = shown.length
        handlers.onDelta?.(delta)
      }
    })
    typer = current
    let reader: ReadableStreamDefaultReader<Uint8Array> | null = null

    try {
      const response = await fetch('/api/qa/stream', {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          ...(token ? { Authorization: `Bearer ${token}` } : {}),
        },
        body: JSON.stringify({ question, history }),
        signal: ctrl.signal,
      })
      if (!response.ok || !response.body) {
        throw new Error(`stream ${response.status}`)
      }
      reader = response.body.getReader()
      const decoder = new TextDecoder()
      let buffer = ''
      let finished = false
      while (!finished) {
        const { value, done } = await reader.read()
        if (done) break
        buffer += decoder.decode(value, { stream: true })
        const blocks = buffer.split(/\r?\n\r?\n/)
        buffer = blocks.pop() || ''
        for (const raw of blocks) {
          const event = parseBlock(raw)
          if (!event) continue
          if (event.name === 'status') {
            handlers.onStatus?.(parseJson<QaStatus>(event.data, { phase: '', label: '', done: false, elapsed_ms: 0 }))
          } else if (event.name === 'meta') {
            handlers.onMeta?.(parseJson<QaMeta>(event.data, {}))
          } else if (event.name === 'delta') {
            // 服务端对 delta 做 JSON 编码，避免换行破坏 SSE 分行；兼容旧的纯文本片段
            const parsed = parseJson<string | null>(event.data, null)
            current.push(typeof parsed === 'string' ? parsed : event.data)
          } else if (event.name === 'done') {
            finished = true
            handlers.onDone?.(parseJson<QaDone>(event.data, {}))
            break
          } else if (event.name === 'error') {
            throw new Error(event.data || 'stream error')
          }
        }
      }
      if (aborted) return 'aborted'
      // 收到 done 后立即取消读取器，释放浏览器连接名额（代理可能不会主动断开 SSE）
      try {
        await reader.cancel()
      } catch {
        // ignore
      }
      reader = null
      // 等打字机把已收到的缓冲按节奏显示完，再让调用方结束 loading
      await current.finishStream()
      return aborted ? 'aborted' : 'done'
    } catch (err) {
      current.cancel()
      if (aborted) return 'aborted'
      throw err
    } finally {
      active.value = false
      if (controller === ctrl) controller = null
      if (typer === current) typer = null
      if (reader) {
        try {
          await reader.cancel()
        } catch {
          // ignore
        }
      }
    }
  }

  function abort() {
    aborted = true
    typer?.cancel()
    controller?.abort()
  }

  function isAborted() {
    return aborted
  }

  return { active, start, abort, isAborted }
}