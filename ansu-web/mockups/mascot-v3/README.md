# 小安 · SVG v3（UI 适配版）

## 文件

| 文件 | 用途 |
|---|---|
| `ansu-mascot-v3.svg` | 原始 512×512 版本，保留完整画布与光晕 |
| `ansu-mascot-v3-ui.svg` | UI 版：裁掉空白、去掉自带光晕，320×480 |
| `ansu-mascot-v3-head.svg` | 启动器版：只保留头部，320×270 |
| `ansu-mascot-v3.png` | 原始透明预览 |

## 适配改动

- 画布从 `0 0 512 512` 裁到 `96 24 320 480`，去掉四周空白；
- 移除自带蓝色光晕（容器已有光晕），避免双重发光；
- 保留投影，但和主体拆开：主体 `m-float` 浮动，投影保持贴地；
- 眼睛拆成 `m-eye-l` / `m-eye-r`，可独立眨眼；
- 嘴巴 `m-mouth`、天线 `m-antenna` 可单独做说话/呼吸；
- 新增 `viewBox 96 30 320 270` 的头部版，用于 58px 启动器，避免整身缩得太小；
- 颜色未改：米白 `#f4efe6`、藏青 `#17324f`、青色 `#7cdcff`、橙色 `#f2a35c`，与 `tokens.css` 同源。

## 使用

`assistant-widget-v2.html` 里是**内联 SVG**，因此可以用 CSS 控制：

```css
.m-float { animation: mfloat 5.2s ease-in-out infinite; }
.m-eye   { animation: mblink 5.6s infinite; }
.m-antenna { animation: mant 2.8s ease-in-out infinite; }
@media (prefers-reduced-motion: reduce) {
  .m-float, .m-eye, .m-antenna { animation: none; }
}
```

启动器用 `<img src="ansu-mascot-v3-head.svg">`；需要暂停动画时直接移除内联 SVG 或加 `data-reduced="true"`。

## 许可

原始 SVG 由项目内生成，不含第三方角色、贴图或字体；可随项目商用。
