# 小安 · 原创 3D 助手形象

## 文件

| 文件 | 用途 |
|---|---|
| `ansu-mascot.glb` | 可交付模型（330KB，无贴图，4 个材质） |
| `mascot-render.png` | 透明背景渲染图，可直接当静态立绘 |
| `avatar-3d-custom.png` | 助手卡片用的头像版本 |

建模源文件：`../mascot-builder.html`（Three.js 程序化建模 + GLTFExporter）。

## 版权

- 不含任何第三方模型、贴图、骨骼或动画资产；
- 由本项目脚本从几何体生成，版权归项目方所有；
- 运行依赖 Three.js（MIT），仅作为渲染库，不包含其示例资产。

## 节点名（运行时动画用）

`Head`、`EyeL`、`EyeR`、`Mouth`、`AntennaTip`、`ArmL`、`ArmR`、`HandL`、`HandR`、`ChestPlate`、`BadgeBolt`。

## 建议动画

- 待机：整体上下浮动 + 轻微左右转；
- 眨眼：`EyeL/EyeR.scale.y` 在 1.15 与 0.08 间插值；
- 说话：`Mouth.scale.y` 随音频振幅或正弦变化；
- 天线：`AntennaTip` 的 emissiveIntensity 呼吸。

## 集成

```js
const gltf = await new GLTFLoader().loadAsync('/avatars/ansu-mascot.glb')
scene.add(gltf.scene)
const mouth = gltf.scene.getObjectByName('Mouth')
```

模型面数低、无纹理，移动端可直接跑；建议首次点开助手时再加载。
