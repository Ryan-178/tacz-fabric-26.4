<div align="center">

<img src="src/main/resources/assets/tacz/icon.png" width="160" alt="TACZ Fabric 26.4 icon">

# TACZ · Fabric 26.4

**Timeless & Classics Guns: Zero** 从 Minecraft 1.20.1 / Forge 到 Minecraft 26.4 / Fabric（Java 25）的完整移植版

[![GitHub stars](https://img.shields.io/github/stars/Ryan-178/tacz-fabric-26.4?style=flat-square&logo=github&label=Stars)](https://github.com/Ryan-178/tacz-fabric-26.4/stargazers)
[![GitHub issues](https://img.shields.io/github/issues/Ryan-178/tacz-fabric-26.4?style=flat-square&logo=github&label=Issues)](https://github.com/Ryan-178/tacz-fabric-26.4/issues)
[![License](https://img.shields.io/badge/License-GPL--3.0-blue?style=flat-square)](LICENSE)
<br>
![Minecraft](https://img.shields.io/badge/Minecraft-26.4-3C8527?style=flat-square)
![Fabric](https://img.shields.io/badge/Loader-Fabric-DBB69B?style=flat-square)
![Java](https://img.shields.io/badge/Java-25-orange?style=flat-square)

[功能](#功能) · [操作按键](#操作按键) · [环境要求](#环境要求) · [构建](#构建) · [已知限制](#已知限制) · [MIGRATION.md](MIGRATION.md)

</div>

---

## 简介

**TACZ · Fabric 26.4** 是 [Timeless & Classics Guns: Zero](https://github.com/MCModderAnchor/TACZ)（作者 TACZ Dev Team）的 Minecraft 26.4 Fabric 移植版，完整保留上游默认枪包与核心玩法：70 把枪、25 种弹药、128 个配件，全部由上游数据包自动转换，可直接在 Minecraft 26.4 / Java 25 / Fabric 环境下运行。

- 上游项目：<https://github.com/MCModderAnchor/TACZ>
- 本仓库：<https://github.com/Ryan-178/tacz-fabric-26.4>
- 许可证：[GPL-3.0](LICENSE)
- 逐轮迁移与实机验证记录：[MIGRATION.md](MIGRATION.md)

## 功能

- **内置枪包**：70 把枪（手枪 15 / 狙击 9 / 步枪 21 / 霰弹 7 / 冲锋枪 6 / 发射器 2 / 机枪 5 / 精确射手 5）、25 种弹药、128 个配件（含变体与槽位适配器），支持外部枪包注入。
- **枪械系统**：全自动 / 半自动 / 点射 / 栓动（开膛、闭膛、手动拉栓）、弹匣 / 逐发 / 背包直读 / 燃料换弹、空仓与战术换弹状态机、拉栓、卸弹、近战、切枪与射击冷却、后坐力、散布、子弹伤害 / 穿甲 / 弹道衰减 / 击退、枪声衰减与消音。
- **配件系统**：瞄具（多倍率切换、分划板、镜内遮罩）、枪口、握把、枪托、弹匣、激光、弹药类型等；改装台 GUI（`G` 键）支持整行点击安装 / 卸下 / 变体切换。
- **渲染**：基岩版模型 + 骨骼动画（第一人称与第三人称）、开镜 `ScopeOverlay`、枪口火光与烟雾原版粒子、抛壳与实体弹壳、命中弹孔与表面特效、枪械 / 弹药 / 配件 3D 物品渲染、方块实体渲染。
- **方块与物品**：枪械合成台（含配方）、改装台、靶子、雕像、枪架 / 发光枪架、弹药箱、展示柜；创造模式 3 个页签（枪 / 弹药 / 配件）。
- **网络与同步**：Fabric 自定义信道承载全部 C2S / S2C 消息（含进服枪包同步），与上游消息线格式一一对应。

## 操作按键

| 按键 | 功能 |
| :---: | --- |
| `R` | 换弹 |
| `B` | 切换开火模式 |
| `Z` | 检视枪械 |
| `X` | 拉栓 |
| `U` | 卸弹 |
| `V` | 近战 |
| `C` | 匍匐 |
| `G` | 改装界面 |
| `N` | 切换瞄具倍率 |
| `O` | 交互键 |

## 环境要求

| 组件 | 版本 |
| --- | --- |
| Minecraft | 26.4 |
| Java | 25 |
| Fabric Loader | ≥ 0.20.1 |
| Fabric API | 0.169.3+26.4 或更新 26.4 版本 |
| Forge Config API Port (Fabric) | 26.4.1（已内置，无需另装） |
| JEI | 可选，仅用于查看配方 |

## 构建

```bash
export JAVA_HOME=/path/to/jdk-25
gradle build
# 产物：build/libs/tacz-fabric-26.4-1.2.0-fabric-26.4.jar
```

把构建产物或 Release 里的 jar 放进 `.minecraft/mods/`（PCL / HMCL 等启动器可直接安装），同时安装 Fabric API 即可游玩。

## 目录结构

```
src/main/java/com/tacz/guns/
├── GunMod.java                 Fabric 入口
├── fabric/                     注册表 / 网络信道 / 配置 / 平台适配层
├── network/                    全部网络消息（C2S + S2C）
├── api/                        对外 API 与事件
├── entity/shooter/             射击 / 换弹 / 拉栓 / 瞄准 / 后坐力状态机
├── item/                       枪 / 弹药 / 配件物品与脚本 API
├── client/                     客户端输入、渲染、GUI、音效、资源索引
├── block/ · crafting/ · resource/ · mixin/ · command/ · config/
src/main/resources/
├── assets/tacz/                贴图、模型、语言、索引与数据
├── resourcepacks/tacz_default_gun/  内置默认枪包（数据自动转换自上游）
└── tacz.mixins.json
tools/                          上游数据转换脚本
```

## 已知限制

- 瞄具 `text_show`（镜内弹药数文字）：本移植版使用 `ScopeOverlay` 接管开镜画面，未采用上游的模板缓冲镜筒渲染，因此开镜时镜内文字不可见。
- 第一人称换弹 / 检视等动画为简化机位（未实现上游 constraint / camera 骨骼动画乘数）。
- 部分方块 GUI / 交互与激光配件渲染尚未逐一实机验证。

## 致谢

- **TACZ Dev Team**：上游模组与全部枪包美术 / 数据资源。
- **simplebedrockmodel**、**LuaJ (FiguraMC fork)**、**ForgeConfigAPIPort**、**Apache Commons Math**、**JEI** 等开源项目。