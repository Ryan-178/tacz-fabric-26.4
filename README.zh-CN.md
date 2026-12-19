<div align="center">

<img src="src/main/resources/assets/tacz/icon.png" width="160" alt="TACZ Fabric 26.4 图标">

# TACZ · Fabric 26.4

**[TACZ] 非官方移植版** —— *Timeless & Classics Guns: Zero* 的 Minecraft 26.4 / Fabric（Java 25）移植版

[![GitHub stars](https://img.shields.io/github/stars/Ryan-178/tacz-fabric-26.4?style=flat-square&logo=github&label=Stars)](https://github.com/Ryan-178/tacz-fabric-26.4/stargazers)
[![GitHub issues](https://img.shields.io/github/issues/Ryan-178/tacz-fabric-26.4?style=flat-square&logo=github&label=Issues)](https://github.com/Ryan-178/tacz-fabric-26.4/issues)
[![License](https://img.shields.io/badge/License-GPL--3.0-blue?style=flat-square)](LICENSE)
<br>
![Minecraft](https://img.shields.io/badge/Minecraft-26.4-3C8527?style=flat-square)
![Fabric](https://img.shields.io/badge/Loader-Fabric-DBB69B?style=flat-square)
![Java](https://img.shields.io/badge/Java-25-orange?style=flat-square)

[简体中文](README.zh-CN.md) | [English](README.md)

[简介](#简介) · [内容一览](#内容一览) · [操作按键](#操作按键) · [安装方法](#安装方法) · [环境要求](#环境要求) · [已知限制](#已知限制) · [致谢](#致谢)

</div>

---

## 简介

**TACZ · Fabric 26.4** 是 [Timeless & Classics Guns: Zero](https://github.com/MCModderAnchor/TACZ) 的 **Minecraft 26.4 / Fabric** 完整移植版，完整保留上游默认枪包与核心玩法：**70 把枪、25 种弹药、128 个配件**，全部由原版数据包自动转换，在 Minecraft 26.4 与 Java 25 环境下开箱即玩。

- 上游项目：<https://github.com/MCModderAnchor/TACZ>
- 本仓库：<https://github.com/Ryan-178/tacz-fabric-26.4>
- 许可证：[GPL-3.0](LICENSE)

## 内容一览

### 70 把枪 · 25 种弹药 · 128 个配件

| 类别 | 数量 |
| --- | :---: |
| 手枪 | 15 |
| 狙击步枪 | 9 |
| 步枪 | 21 |
| 霰弹枪 | 7 |
| 冲锋枪 | 6 |
| 发射器 | 2 |
| 机枪 | 5 |
| 精确射手步枪 | 5 |

同样支持外部枪包注入——添加方式与原版 TACZ 一致。

### 枪械玩法

- **开火模式：** 全自动、半自动、点射、栓动（开膛、闭膛、手动拉栓）。
- **换弹方式：** 弹匣、逐发装填、背包直读、燃料换弹，并区分空仓换弹与战术换弹动画。
- **战术动作：** 拉栓、卸弹、近战、切枪与射击冷却。
- **弹道系统：** 后坐力、散布、子弹伤害、穿甲、弹道衰减、击退、枪声衰减与消音器。
- **配件系统：** 瞄具（多倍率切换、分划板、镜内遮罩）、枪口、握把、枪托、弹匣、激光、弹药类型等；改装台 GUI 支持整行点击安装、卸下、切换变体。

### 视觉与音效

- 基岩版风格模型与骨骼动画，支持第一人称与第三人称。
- 原版粒子实现的枪口火光与烟雾。
- 抛壳、实体弹壳、命中弹孔与表面特效。
- 枪械、弹药与配件掉落物 3D 渲染。

### 方块与设施

- **枪械合成台**（含配方）、**改装台**、靶子、雕像、枪架、发光枪架、弹药箱、展示柜。
- **三个创造模式页签：** 枪械、弹药、配件——创造模式下伸手即得。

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

## 安装方法

1. 安装 **Minecraft 26.4** 与 **Fabric Loader 0.20.1 或更新版本**（需要 Java 25）。
2. 安装 26.4 对应的 **Fabric API**。
3. 下载最新的 `tacz-fabric-26.4-*.jar` 放进 `mods` 文件夹，或直接用启动器（PCL、HMCL 等）安装。
4. 启动游戏即可游玩。其余依赖库（Forge Config API Port、LuaJ 等）已内置在 jar 中，无需额外下载。

## 环境要求

| 组件 | 版本 |
| --- | --- |
| Minecraft | 26.4 |
| Java | 25 |
| Fabric Loader | ≥ 0.20.1 |
| Fabric API | 0.169.3+26.4 或更新 26.4 版本 |
| Forge Config API Port (Fabric) | 26.4.1（已内置，无需另装） |
| JEI | 可选，仅用于查看配方 |

## 已知限制

- 瞄具 `text_show`（镜内弹药数文字）开镜时不可见：本移植版使用 `ScopeOverlay` 接管开镜画面，未采用上游的模板缓冲镜筒渲染。
- 第一人称换弹 / 检视动画为简化机位。
- 部分方块 GUI 与激光配件渲染尚未逐一实机验证。

## 致谢

- **TACZ Dev Team**：上游模组与全部枪包美术 / 数据资源。
- 开源项目：**simplebedrockmodel**、**LuaJ (FiguraMC fork)**、**ForgeConfigAPIPort**、**Apache Commons Math**、**JEI**。