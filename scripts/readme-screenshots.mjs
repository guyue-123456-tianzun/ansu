/**
 * README 截图脚本：对运行中的 main 服务逐页截图到 docs/ui/screenshots-readme/。
 *
 * 用法（在仓库根目录）：
 *   npm install playwright-core --registry=https://registry.npmmirror.com   # 可装在临时目录
 *   PLAYWRIGHT_CORE=<playwright-core 的绝对路径或包名> node scripts/readme-screenshots.mjs [输出目录]
 *   SHOTS=04,08 node scripts/readme-screenshots.mjs                          # 只重拍部分
 *
 * 前置：后端 8080 已启动（scripts/start-ansu.ps1 -NoBrowser），且前端为生产包（dist 与源码版本一致）。
 * 环境变量：ANSU_WEB（默认 http://127.0.0.1:8080）、CHROME_PATH、ANSU_PASSWORD（默认 Ansu@2026）。
 * 截完请更新 docs/ui/screenshots-readme/MANIFEST.md 的时间、提交号与哈希。
 * 依赖账号：student314（314 宿舍）、manager01；告警详情用告警 #144（若演示库重置需改 ALERT_ID）。
 */
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const { chromium } = await import(process.env.PLAYWRIGHT_CORE || 'playwright-core')

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..')
const BASE = process.env.ANSU_WEB || 'http://127.0.0.1:8080'
const CHROME = process.env.CHROME_PATH || 'C:/Program Files/Google/Chrome/Application/chrome.exe'
const PWD = process.env.ANSU_PASSWORD || 'Ansu@2026'
const ALERT = process.env.ALERT_ID || '144'
const OUT = process.argv[2] ? path.resolve(process.argv[2]) : path.join(ROOT, 'docs/ui/screenshots-readme')
fs.mkdirSync(OUT, { recursive: true })

async function login(username) {
  const r = await fetch(BASE + '/api/auth/login', {
    method: 'POST', headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ username, password: PWD }),
  })
  const j = await r.json()
  if (!j.data?.token) throw new Error('login failed: ' + username + ' ' + JSON.stringify(j).slice(0, 120))
  return j.data
}

const only = (process.env.SHOTS || '').split(',').filter(Boolean)
const want = (file) => !only.length || only.some((x) => file.startsWith(x))

const student = await login('student314')
const manager = await login('manager01')
const browser = await chromium.launch({ executablePath: CHROME, headless: true })
const manifest = []

async function shot({ file, route, vp = [1440, 900], auth = null, hideAssistant = true, wait = 1800, before = null }) {
  if (!want(file)) return
  const ctx = await browser.newContext({ viewport: { width: vp[0], height: vp[1] }, deviceScaleFactor: 1, locale: 'zh-CN' })
  if (auth) {
    await ctx.addInitScript(({ t, user, closed }) => {
      localStorage.setItem('ansu_token', t)
      localStorage.setItem('ansu_user', JSON.stringify(user))
      if (closed) localStorage.setItem('ansu_assistant_closed', '1')
      else localStorage.removeItem('ansu_assistant_closed')
    }, { t: auth.token, user: auth.user, closed: hideAssistant })
  }
  const page = await ctx.newPage()
  const errors = []
  page.on('pageerror', (e) => errors.push(String(e).slice(0, 160)))
  await page.goto(BASE + route, { waitUntil: 'networkidle', timeout: 30000 }).catch((e) => errors.push('nav: ' + String(e).slice(0, 120)))
  await page.waitForTimeout(wait)
  if (before) await before(page)
  await page.screenshot({ path: path.join(OUT, file) })
  manifest.push({ file, route, viewport: `${vp[0]}x${vp[1]}`, role: auth?.user?.role || 'anonymous', errors })
  console.log('saved', file, errors.length ? 'ERR=' + errors.join(' | ') : 'ok')
  await ctx.close()
}

const assistantAsk = async (page) => {
  await page.locator('.aw-launcher').click()
  await page.waitForSelector('#ansu-assistant-panel', { timeout: 8000 })
  await page.waitForTimeout(400)
  await page.locator('.aw-starters button').first().click()
  await page.waitForSelector('.aw-msg.bot .aw-text', { timeout: 10000 }).catch(() => {})
  await page.waitForTimeout(1800)
}

const qaAsk = async (page) => {
  await page.locator('.starter').first().click()
  await page.waitForSelector('.answer .a-text', { timeout: 10000 }).catch(() => {})
  await page.waitForTimeout(1600)
}

await shot({ file: '01-login.png', route: '/login' })
await shot({ file: '02-student-home.png', route: '/m/home', auth: student })
await shot({ file: '03-student-home-mobile.png', route: '/m/home', vp: [390, 844], auth: student, wait: 2000 })
await shot({ file: '04-admin-dashboard.png', route: '/admin/dashboard', vp: [1600, 900], auth: manager, wait: 2200 })
await shot({ file: '05-admin-alert-detail.png', route: `/admin/alerts/${ALERT}`, auth: manager, wait: 2200 })
await shot({ file: '06-student-alert-detail.png', route: `/m/alerts/${ALERT}`, auth: student, wait: 2200 })
await shot({ file: '07-student-learning.png', route: `/m/learning/${ALERT}`, auth: student, wait: 1800 })
await shot({ file: '08-student-qa.png', route: '/m/qa', auth: student, wait: 1500, before: qaAsk })
await shot({ file: '09-assistant.png', route: '/m/home', auth: student, hideAssistant: false, wait: 1600, before: assistantAsk })
await shot({ file: '10-admin-appeals.png', route: '/admin/appeals', auth: manager })
await shot({ file: '11-admin-regulations.png', route: '/admin/regulations', auth: manager })
await shot({ file: '12-admin-quiz.png', route: '/admin/quizzes', auth: manager })
await shot({ file: '13-admin-analytics.png', route: '/admin/analytics', auth: manager, wait: 2200 })
await shot({ file: '14-admin-briefings.png', route: '/admin/briefings', auth: manager })

console.log('done', manifest.length, 'shots')
await browser.close()