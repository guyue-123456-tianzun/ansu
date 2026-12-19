/**
 * 前端打字机：把收到的（或一次性拿到的）回答按自适应节奏逐字显示。
 *
 * 节奏设计（观感黄金比例）：
 * - 目标总时长随字数增长：约 0.9s（短答）→ 1.5~2.2s（常见 80~140 字）→ 最多 3.0s（长答）；
 * - 开头不会慢吞吞：基础速度按预算字数计算，约 40~65 字/秒，首字立即可见；
 * - 网络缓冲积压较多时自动加速追赶，保证“显示时长”与“流式感”平衡；
 * - 句号/问号后停约 85ms，逗号顿号后约 30ms，长答积压时跳过停顿，留有呼吸感又不拖沓。
 *
 * 该工具只管节奏，不管网络；调用方负责在结束时 cancel()/finishStream()。
 */
export type Typer = {
  /** 追加一段新文本（SSE delta） */
  push(chunk: string): void
  /** 一次性给完整文本并开始按节奏显示 */
  playFull(text: string): Promise<void>
  /** 网络中已结束：等待剩余文字全部显示完 */
  finishStream(): Promise<void>
  /** 中止动画（错误、切换会话、组件卸载） */
  cancel(): void
  readonly text: string
  readonly size: number
}

const STRONG_PAUSE = /[。！？!?…]/
const SOFT_PAUSE = /[，、；：,;:]/

export function createTyper(onUpdate: (shown: string) => void): Typer {
  let received = ''
  let shown = 0
  let done = false
  let stopped = false
  let finished = false
  let raf = 0
  let lastTs = 0
  let holdUntil = 0
  let resolveFinish: (() => void) | null = null

  function settle() {
    if (finished) return
    finished = true
    raf = 0
    const resolve = resolveFinish
    resolveFinish = null
    resolve?.()
  }

  function frame(ts: number) {
    raf = 0
    if (stopped || finished) return
    if (!lastTs) lastTs = ts
    const dt = Math.min(50, Math.max(0, ts - lastTs))
    lastTs = ts
    const total = received.length

    if (total > shown && ts >= holdUntil) {
      // 预算总时长：650ms 基础 + 每字 11ms，限制在 0.9s~3.0s
      const budget = Math.min(3000, Math.max(900, 650 + Math.max(total, 48) * 11))
      const baseSpeed = total / budget
      const backlog = total - shown
      // 缓冲积压时追赶（最多 2.8 倍），保证不会显著滞后于网络
      const boost = backlog > 24 ? 1 + Math.min(1.8, (backlog - 24) / 36) : 1
      const before = Math.floor(shown)
      shown = Math.min(total, shown + dt * baseSpeed * boost)
      const after = Math.floor(shown)
      if (after > before) {
        const lastChar = received[after - 1]
        onUpdate(received.slice(0, after))
        // 标点处留呼吸感；积压时不等待
        if (backlog < 18) {
          if (STRONG_PAUSE.test(lastChar)) holdUntil = ts + 85
          else if (SOFT_PAUSE.test(lastChar)) holdUntil = ts + 30
        }
      }
    }

    if (done && Math.floor(shown) >= received.length) {
      if (shown < received.length) {
        shown = received.length
        onUpdate(received)
      }
      settle()
      return
    }
    raf = requestAnimationFrame(frame)
  }

  function ensureLoop() {
    if (!raf && !finished && !stopped) {
      lastTs = 0
      raf = requestAnimationFrame(frame)
    }
  }

  function finishStream(): Promise<void> {
    done = true
    return new Promise<void>((resolve) => {
      if (stopped || finished) {
        resolve()
        return
      }
      if (!received.length) {
        settle()
        resolve()
        return
      }
      if (Math.floor(shown) >= received.length) {
        if (shown < received.length) {
          shown = received.length
          onUpdate(received)
        }
        settle()
        resolve()
        return
      }
      resolveFinish = resolve
      ensureLoop()
    })
  }

  return {
    push(chunk: string) {
      if (stopped) return
      received += chunk
      ensureLoop()
    },
    playFull(text: string) {
      if (stopped) return Promise.resolve()
      received = text
      done = true
      if (shown !== 0) {
        // 正常不会复用实例；防御性复位
        shown = 0
      }
      return finishStream()
    },
    finishStream,
    cancel() {
      stopped = true
      if (raf) cancelAnimationFrame(raf)
      raf = 0
      if (!finished) {
        finished = true
        const resolve = resolveFinish
        resolveFinish = null
        resolve?.()
      }
    },
    get text() {
      return received
    },
    get size() {
      return received.length
    },
  }
}
