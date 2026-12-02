# 安宿助手 · 可检查优化清单（v2）

> 目标：在上一轮 304×304 透明浮层基础上，把「像效果图」推进到「能进项目」。  
> 范围：右下角文本问答助手 + 原创机器人；不含语音输入。  
> 原则：只借鉴 MIT / Apache-2.0 项目的交互模式，不复制受限项目代码或资产。

## 0. 参考对象与许可证

| 项目 | 许可证 | 只借鉴什么 |
|---|---|---|
| TalkingHead | MIT | 待机/眨眼/口型状态机；页面隐藏时暂停渲染 |
| three-vrm | MIT | 表情与骨骼命名方式；低端设备降级 |
| LibreChat | MIT | 消息角色、自动滚动、停止生成、输入区状态 |
| shadcn/ui | MIT | token 化、focus ring、紧凑弹层 |
| Radix Primitives | MIT | Dialog/Popover 的焦点管理与 Esc 行为 |
| Dify / Open WebUI | 自定义限制 | **只看交互形态，不复制代码**；不复用其品牌资产 |

## 1. 视觉风格与现有 UI 一致性

| 检查项 | 现状 | 具体改动 | 验收标准 |
|---|---|---|---|
| 设计 token | v2 已用 `--w-*`，但部分硬编码 | 全部映射 `tokens.css`：`--accent #1d4ed8`、`--ink #142033`、`--muted #55657a`、`--radius-lg 14px`、`--shadow-2` | 组件内除头像外无硬编码色值；grep 检查为 0 |
| 尺寸节奏 | 304 宽、头像 104 | 统一 8px 网格：右/下 24、头像 104、圆角 14、间距 8/12 | 关键 bbox 均为 4 的倍数；与页面卡片圆角一致 |
| 字体层级 | 12 / 11.5 / 9 / 8 | 对齐 token：正文 13、辅助 12、微标签 12（最小 11） | 最小字号 ≥11；正文行高 1.5–1.6 |
| 蓝色用量 | 标题栏 AI、引用、发送、状态点 | 只保留 4 处强调；其余用墨色/灰阶 | 单屏蓝色面积 <8%；截图评审通过 |
| 融入页面 | 透明浮层 + 局部柔光 | 右侧/底部贴 24px 安全边；头像光晕与页面蓝色同源；不加整块白底 | 1440/390 截图无“贴纸感”；不遮主 CTA |

## 2. 角色位置与动效

| 检查项 | 具体改动 | 验收标准 |
|---|---|---|
| 锚点 | 固定 `right:24px; bottom:24px`；移动端 `bottom: calc(16px + env(safe-area-inset-bottom))` | 与视口边距 24±1px；不随页面滚动漂移 |
| 尺寸 | 桌面头像 104px；移动端 96px | 首屏占比 <12%；不遮输入框 |
| 待机 | 上下浮动 5px / 4.8s；头部 ±1.2° | 60fps 下无抖动；关闭面板即停 |
| 眨眼 | 每 4–6s 一次，120ms | 不规律、不机械；`prefers-reduced-motion` 关闭 |
| 说话 | 口型随 TTS 振幅或 viseme；无语音时轻微呼吸 | 无音频时不出现“假说话” |
| 切换 | 展开 180ms `cubic-bezier(.2,.8,.2,1)`；收起 140ms | 无布局跳动；关闭后焦点回到启动按钮 |

## 3. 主题 / 暗色模式

| 检查项 | 具体改动 | 验收标准 |
|---|---|---|
| 主题入口 | `data-theme="light|dark|auto"`；`auto` 读 `prefers-color-scheme` | 切换无需刷新；无白色闪屏（head 内联脚本） |
| 暗色表面 | 气泡 `rgba(12,27,42,.86)`，文字 `#e8f2fb`，强调 `#7cc9f2` | 正文对比 ≥4.5:1；axe 0 |
| 页面联动 | 宿主可传 `theme`；助手不强制改页面主题 | 与页面主题一致；不出现“半暗半亮” |
| 资产 | 机器人材质在暗色下保持可读；光晕降为深蓝 | 暗色截图评审通过 |

## 4. 交互动效与提示

| 检查项 | 具体改动 | 验收标准 |
|---|---|---|
| 启动器 | 58px 圆钮 + 在线点 + hover/focus 才显示“有问题？问小安” | 默认不打扰；点击展开；`aria-expanded` 正确 |
| 输入 | 空输入发送禁用；Enter 发送、Shift+Enter 换行 | 禁用态可见；键盘可完成一次问答 |
| 等待 | 三点 typing + “正在查规定…”；>8s 显示“仍在检索” | 不出现空白等待；可取消 |
| 引用 | 引用条可点开原文片段；Esc 关闭 | 焦点顺序正确；关闭后回到引用条 |
| 快捷问题 | hover 上浮 1px、边框变蓝；点击填入输入框 | 不直接发送，给用户可编辑机会 |
| 关闭 | 右上角「收起」；Esc 先退全屏，再按一次收起 | 全屏/普通两种状态行为明确；焦点返回启动器 |
| 全屏 | 顶栏「全屏」调用浏览器全屏 API，`document.documentElement.requestFullscreen()`；整个系统进入全屏；Esc 退出 | 不再放大助手面板；`fullscreenchange` 同步按钮文案；axe 0 |

## 5. 配置化能力

组件接口建议（Vue）：

```ts
interface AssistantConfig {
  position: 'bottom-right' | 'bottom-left'
  theme: 'light' | 'dark' | 'auto'
  width: number            // 默认 304
  gap: number              // 默认 24
  avatar: string           // GLB / PNG
  greeting: string
  suggestions: string[]
  endpoint: string         // 默认 /api/assistant/chat
  enableVoice: boolean     // 本期 false
  enableCitations: boolean // 默认 true
  zIndex: number           // 默认 50
}
```

| 检查项 | 验收标准 |
|---|---|
| CSS 变量 | `--w-accent`、`--w-width`、`--w-gap`、`--w-radius` 可覆盖 |
| 文案 | greeting / suggestions / disclaimer 全部可配置，不写死在模板 |
| 位置 | 改 `position` 后左右镜像，无需改 CSS |
| 功能开关 | `enableVoice=false` 时不出现麦克风；`enableCitations=false` 时隐藏引用 |
| 默认值 | 不传配置也能正常渲染；TypeScript 类型完整 |

## 6. 性能与可访问性

| 检查项 | 具体改动 | 验收标准 |
|---|---|---|
| 懒加载 | 首次点开才加载 Three.js + GLB；hover/idle 预取 | 首屏不加载 three；助手 chunk 独立 |
| 模型预算 | GLB 330KB、无贴图、4 材质 | ≤350KB；gzip 后 ≤250KB |
| 渲染 | DPR 上限 2；`document.hidden` 或面板关闭时停 RAF | 关闭后 CPU 占用降至 0–1%；FPS ≥50 桌面 / ≥30 手机 |
| 缓存 | GLB `Cache-Control: public, max-age=31536000, immutable` | 二次打开 <100ms（本地） |
| 语义 | `role="log"` + `aria-live="polite"`；头像 `alt=""`；按钮有 `aria-label` | axe 0；读屏能听到新回答 |
| 焦点 | 展开聚焦输入框；Esc 关闭；焦点环 2px | 全键盘可完成问答；焦点不丢失 |
| 目标 | 启动器 58、发送 30、快捷 26（次要），主操作 ≥44 | 移动端点击不误触；WCAG 2.5.8 通过 |
| 减弱动效 | `prefers-reduced-motion` 关闭浮动/旋转/过渡 | 静态截图无动画残留 |

## 7. 原型验收记录（v2）

```
亮色展开   304 × 315，axe 0
暗色展开   304 × 315，axe 0
收起态     58px 启动器，无横幅提示
主题        ?theme=light / dark 可切
状态        ?state=closed 可复现收起
```

v2 默认使用 SVG（6KB），GLB 330KB 作为 3D 备选；两者同源，可按场景切换。

截图：

- `docs/ui/screenshots-p3/assistant/03-assistant-v2-light.png`
- `04-assistant-v2-dark.png`
- `05-assistant-v2-closed.png`

## 8. 实施顺序

| 阶段 | 内容 | 预估 |
|---|---|---|
| P0 | 现有 Vue 页面接入组件壳、亮色展开/收起、接 `/ai/qa` 文本 | 2 天 |
| P1 | 暗色 token、引用展开、typing/停止、快捷问题 | 1–2 天 |
| P2 | GLB 懒加载、待机/眨眼/口型、性能与 axe 回归 | 2 天 |

## 9. 许可证守门

- 只用 MIT / Apache-2.0 依赖；Dify、Open WebUI 仅参考交互，不复制代码/品牌；
- 不使用 Live2D、Wav2Lip、SadTalker、LivePortrait 等受限模型/资产；
- 机器人 `ansu-mascot.glb` 为项目内程序化生成，无第三方模型/贴图；
- Three.js 仅作运行时依赖，保留 MIT 声明。
