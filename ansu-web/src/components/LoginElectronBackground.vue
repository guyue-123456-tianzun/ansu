<template>
  <div class="electron-bg" aria-hidden="true">
    <svg viewBox="0 0 1920 1080" preserveAspectRatio="xMidYMid slice">
      <defs>
        <radialGradient id="ebDeep" cx="18%" cy="8%" r="90%">
          <stop offset="0%" stop-color="#1d5fbd" />
          <stop offset="52%" stop-color="#0a2c60" />
          <stop offset="100%" stop-color="#04152e" />
        </radialGradient>
        <radialGradient id="ebCyan" cx="50%" cy="50%" r="50%">
          <stop offset="0%" stop-color="#6fd0ff" stop-opacity=".32" />
          <stop offset="100%" stop-color="#6fd0ff" stop-opacity="0" />
        </radialGradient>
        <linearGradient id="ebFlow" x1="0" y1="0" x2="1" y2="0">
          <stop offset="0%" stop-color="#6fd0ff" stop-opacity=".05" />
          <stop offset="45%" stop-color="#8fdcff" stop-opacity=".38" />
          <stop offset="100%" stop-color="#6fd0ff" stop-opacity=".04" />
        </linearGradient>
        <filter id="ebGlow" x="-200%" y="-200%" width="500%" height="500%">
          <feGaussianBlur stdDeviation="4" result="b" />
          <feMerge><feMergeNode in="b" /><feMergeNode in="SourceGraphic" /></feMerge>
        </filter>
      </defs>

      <rect width="1920" height="1080" fill="url(#ebDeep)" />
      <circle cx="250" cy="180" r="520" fill="url(#ebCyan)" opacity=".55" />
      <circle cx="1540" cy="900" r="460" fill="url(#ebCyan)" opacity=".35" />

      <g class="flows" fill="none" stroke="url(#ebFlow)" stroke-linecap="round" opacity=".9">
        <path class="flow f1" d="M-120 760 C 330 700, 610 520, 980 560 S 1520 420, 2040 300" />
        <path class="flow f2" d="M-120 620 C 300 560, 700 700, 1100 520 S 1700 360, 2040 420" />
        <path class="flow f3" d="M-120 900 C 400 840, 800 760, 1200 820 S 1700 700, 2040 760" />
        <path class="flow f4" d="M-120 320 C 380 390, 720 240, 1100 340 S 1640 220, 2040 280" />
        <path class="flow f5" d="M1080 1080 C 1220 920, 1380 820, 1620 700 S 1880 420, 2040 360" />
        <path class="flow f6" d="M1080 -60 C 1240 120, 1440 220, 1660 360 S 1920 620, 2040 700" />
      </g>

      <g class="electrons" fill="#9fe8ff" filter="url(#ebGlow)">
        <circle r="4" opacity="1">
          <animateMotion dur="14s" repeatCount="indefinite" begin="-2s"
            path="M-120 760 C 330 700, 610 520, 980 560 S 1520 420, 2040 300" />
        </circle>
        <circle r="3" opacity=".85">
          <animateMotion dur="18s" repeatCount="indefinite" begin="-9s"
            path="M-120 760 C 330 700, 610 520, 980 560 S 1520 420, 2040 300" />
        </circle>
        <circle r="3.6" opacity="1">
          <animateMotion dur="16s" repeatCount="indefinite" begin="-5s"
            path="M-120 620 C 300 560, 700 700, 1100 520 S 1700 360, 2040 420" />
        </circle>
        <circle r="2.8" opacity=".8">
          <animateMotion dur="22s" repeatCount="indefinite" begin="-14s"
            path="M-120 620 C 300 560, 700 700, 1100 520 S 1700 360, 2040 420" />
        </circle>
        <circle r="4.2" opacity="1">
          <animateMotion dur="17s" repeatCount="indefinite" begin="-8s"
            path="M-120 900 C 400 840, 800 760, 1200 820 S 1700 700, 2040 760" />
        </circle>
        <circle r="2.8" opacity=".75">
          <animateMotion dur="24s" repeatCount="indefinite" begin="-17s"
            path="M-120 900 C 400 840, 800 760, 1200 820 S 1700 700, 2040 760" />
        </circle>
        <circle r="3.8" opacity="1">
          <animateMotion dur="19s" repeatCount="indefinite" begin="-11s"
            path="M-120 320 C 380 390, 720 240, 1100 340 S 1640 220, 2040 280" />
        </circle>
        <circle r="2.6" opacity=".7">
          <animateMotion dur="27s" repeatCount="indefinite" begin="-3s"
            path="M-120 320 C 380 390, 720 240, 1100 340 S 1640 220, 2040 280" />
        </circle>
        <circle r="3.6" opacity="1">
          <animateMotion dur="15s" repeatCount="indefinite" begin="-4s"
            path="M1080 1080 C 1220 920, 1380 820, 1620 700 S 1880 420, 2040 360" />
        </circle>
        <circle r="2.8" opacity=".75">
          <animateMotion dur="21s" repeatCount="indefinite" begin="-12s"
            path="M1080 1080 C 1220 920, 1380 820, 1620 700 S 1880 420, 2040 360" />
        </circle>
        <circle r="3.6" opacity=".95">
          <animateMotion dur="17s" repeatCount="indefinite" begin="-7s"
            path="M1080 -60 C 1240 120, 1440 220, 1660 360 S 1920 620, 2040 700" />
        </circle>
      </g>

      <g class="nodes" fill="#8fdcff">
        <circle cx="300" cy="716" r="2" opacity=".45" />
        <circle cx="980" cy="560" r="2.4" opacity=".55" />
        <circle cx="1510" cy="405" r="1.8" opacity=".4" />
        <circle cx="1100" cy="520" r="2" opacity=".5" />
        <circle cx="1200" cy="820" r="2" opacity=".4" />
      </g>
    </svg>
    <canvas ref="canvasEl" class="electron-canvas" />
    <div class="vignette" />
  </div>
</template>

<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref } from 'vue'

const canvasEl = ref<HTMLCanvasElement | null>(null)
let ctx: CanvasRenderingContext2D | null = null
let raf = 0
let width = 0
let height = 0
let dpr = 1
let motionScale = 1

type Particle = { seed: number; speed: number; lane: number; size: number; phase: number }
const particles: Particle[] = Array.from({ length: 46 }, (_, i) => ({
  seed: Math.random(),
  speed: 0.018 + Math.random() * 0.035,
  lane: Math.random(),
  size: 2 + Math.random() * 3.2,
  phase: Math.random() * Math.PI * 2,
}))

function resize() {
  const canvas = canvasEl.value
  if (!canvas) return
  const rect = canvas.getBoundingClientRect()
  dpr = Math.min(window.devicePixelRatio || 1, 2)
  width = rect.width
  height = rect.height
  canvas.width = Math.max(1, Math.floor(width * dpr))
  canvas.height = Math.max(1, Math.floor(height * dpr))
  ctx = canvas.getContext('2d')
  ctx?.setTransform(dpr, 0, 0, dpr, 0, 0)
}

function point(p: Particle, t: number) {
  const progress = (p.seed + t * p.speed) % 1.08
  const x = progress * width
  const laneY = height * (0.16 + p.lane * 0.68)
  const y = laneY
    + Math.sin(x * 0.0045 + p.phase + t * 0.7) * 38
    + Math.sin(x * 0.0012 + p.phase) * 22
  return { x, y }
}

function draw(t: number) {
  if (!ctx) return
  ctx.clearRect(0, 0, width, height)
  ctx.globalCompositeOperation = 'lighter'

  for (let lane = 0; lane < 4; lane += 1) {
    const base = height * (0.2 + lane * 0.2)
    ctx.beginPath()
    for (let x = -40; x <= width + 40; x += 16) {
      const y = base
        + Math.sin(x * 0.0038 + lane * 1.7) * 48
        + Math.sin(x * 0.0011 + lane) * 18
      if (x === -40) ctx.moveTo(x, y)
      else ctx.lineTo(x, y)
    }
    ctx.strokeStyle = 'rgba(111,208,255,.12)'
    ctx.lineWidth = 1
    ctx.stroke()

    ctx.setLineDash([90, 240])
    ctx.lineDashOffset = -(t * 120 + lane * 90)
    ctx.strokeStyle = 'rgba(170,238,255,.36)'
    ctx.lineWidth = 2
    ctx.stroke()
    ctx.setLineDash([])
  }

  for (const p of particles) {
    const { x, y } = point(p, t)
    ctx.shadowBlur = 18
    ctx.shadowColor = 'rgba(124,220,255,.9)'
    ctx.fillStyle = 'rgba(225,249,255,.96)'
    for (let k = 5; k >= 1; k -= 1) {
      const q = point(p, t - k * 0.006)
      ctx.globalAlpha = 0.24 * (1 - k / 6)
      ctx.beginPath()
      ctx.arc(q.x, q.y, Math.max(1, p.size * (1 - k / 8)), 0, Math.PI * 2)
      ctx.fill()
    }
    ctx.globalAlpha = 1
    ctx.beginPath()
    ctx.arc(x, y, p.size, 0, Math.PI * 2)
    ctx.fill()
  }

  ctx.shadowBlur = 0
  ctx.globalCompositeOperation = 'source-over'
}

function loop(now: number) {
  draw((now / 1000) * motionScale)
  raf = requestAnimationFrame(loop)
}

onMounted(() => {
  resize()
  // 尊重“减少动态效果”，但不停帧：降到 0.55 倍速，保证仍能看出电子在流动
  motionScale = window.matchMedia('(prefers-reduced-motion: reduce)').matches ? 0.55 : 1
  raf = requestAnimationFrame(loop)
  window.addEventListener('resize', resize)
})

onBeforeUnmount(() => {
  cancelAnimationFrame(raf)
  window.removeEventListener('resize', resize)
})
</script>

<style scoped>
.electron-bg {
  position: absolute;
  inset: 0;
  overflow: hidden;
  background: #04152e;
  z-index: 0;
  pointer-events: none;
}
.electron-bg svg {
  position: relative;
  z-index: 0;
  width: 100%;
  height: 100%;
  display: block;
}
.electron-canvas {
  position: absolute;
  inset: 0;
  z-index: 1;
  width: 100%;
  height: 100%;
  pointer-events: none;
}
.flow {
  stroke-width: 1.8;
  stroke-dasharray: 4 15;
  animation: eb-flow 14s linear infinite;
}
.f2 {
  stroke-width: 2;
  animation-duration: 24s;
  animation-direction: reverse;
  opacity: 0.75;
}
.f3 {
  animation-duration: 30s;
  opacity: 0.55;
}
.f4 {
  stroke-width: 1.4;
  animation-duration: 22s;
  opacity: 0.45;
}
.f5 {
  stroke-width: 2;
  animation-duration: 26s;
  animation-direction: reverse;
  opacity: 0.7;
}
.f6 {
  stroke-width: 1.6;
  animation-duration: 20s;
  opacity: 0.6;
}
@keyframes eb-flow {
  to {
    stroke-dashoffset: -400;
  }
}
.electrons {
  animation: eb-glow 2.4s ease-in-out infinite;
}
@keyframes eb-glow {
  0%, 100% { opacity: 1; }
  50% { opacity: 0.72; }
}
.vignette {
  position: absolute;
  inset: 0;
  z-index: 2;
  z-index: 2;
  background:
    linear-gradient(90deg, rgba(3, 16, 34, 0.72) 0%, rgba(4, 18, 38, 0.35) 48%, rgba(4, 18, 38, 0.1) 72%, rgba(4, 18, 38, 0.3) 100%),
    radial-gradient(900px 700px at 12% 0%, transparent 40%, rgba(3, 14, 30, 0.25) 100%);
  pointer-events: none;
}
@media (prefers-reduced-motion: reduce) {
  .flow {
    animation: none;
  }
  .electrons, .nodes {
    display: none;
  }
}
</style>
