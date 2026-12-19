# TACZ · Fabric 26.4（Timeless & Classics Guns: Zero）

**Timeless & Classics Guns: Zero（TACZ）从 Minecraft 1.20.1 Forge 迁移到 Minecraft 26.4 / Fabric（Java 25）的完整移植版。**

- 上游项目：<https://github.com/MCModderAnchor/TACZ>（作者 TACZ Dev Team，GPL-3.0）
- 本仓库：<https://github.com/Ryan-178/tacz-fabric-26.4>
- 许可证：GPL-3.0（见 [LICENSE](LICENSE)）
- 迁移记录与逐轮验证日志：见 [MIGRATION.md](MIGRATION.md)

## 已实现功能

- **内置枪包**：70 把枪（手枪 15 / 狙击 9 / 步枪 21 / 霰弹 7 / 冲锋枪 6 / 发射器 2 / 机枪 5 / 精确射手 5）、25 种弹药、128 个配件（含变体与槽位适配器），全部由上游数据包自动转换，支持外部枪包热注入。
- **枪械系统**：全自动 / 半自动 / 点射 / 栓动（开膛、闭膛、手动拉栓）、弹匣 / 逐发 / 背包直读 / 燃料换弹、空仓与战术换弹状态机、拉栓、卸弹、近战枪托、切枪冷却、射击冷却、后坐力、散布、子弹伤害 / 穿甲 / 弹道衰减 / 击退、枪声衰减与消音。
- **配件系统**：瞄具（多倍率切换、分划板、镜内遮罩）、枪口、握把、枪托、弹匣、激光、弹药类型等；改装台 GUI（`G` 键，支持整行点击安装 / 卸下 / 变体切换）。
- **渲染**：基岩版模型 + 骨骼动画（第一人称与第三人称）、瞄具开镜 `ScopeOverlay`、枪口火光 / 烟雾原版粒子、抛壳与实体弹壳、命中弹孔与表面特效、枪械 / 弹药 / 配件 3D 物品渲染与方块渲染。
- **方块与物品**：枪械合成台（含配方）、改装台、靶子、雕像、枪架 / 发光枪架、弹药箱、展示柜；创造模式 3 个页签（枪 / 弹药 / 配件）。
- **网络与数据同步**：Fabric 自定义信道承载全部 C2S / S2C 消息（含枪包同步），40+ 条消息与上游线格式一一对应。

## 环境要求

| 组件 | 版本 |
| --- | --- |
| Minecraft | 26.4 |
| Java | 25 |
| Fabric Loader | ≥ 0.20.1 |
| Fabric API | 0.169.3+26.4 |
| ForgeConfigAPIPort (Fabric) | 26.4.1 |

## 构建

```bash
export JAVA_HOME=/path/to/jdk-25
gradle build
# 产物：build/libs/tacz-fabric-26.4-1.2.0-fabric-26.4.jar
```

也可直接用 PCL / HMCL 等启动器安装构建产物到 `mods/` 目录。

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

- TACZ Dev Team：上游模组与全部枪包美术 / 数据资源。
- simplebedrockmodel、LuaJ（FiguraMC fork）、ForgeConfigAPIPort、Apache Commons Math、JEI 等开源项目。
