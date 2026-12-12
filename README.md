# TACZ · Fabric 26.4 迁移工程

Timeless & Classics Guns: Zero（TACZ）从 **1.20.1 / Forge** 迁移到 **Minecraft 26.4 / Fabric** 的工程骨架。

> 现状：**框架层 + 网络层 + 实体数据同步框架已完成并在 26.4 专用服务端验证**（40 条消息实到 24 条，9 个同步 key 已注册）；
> 枪械玩法与渲染尚未移植。游戏内用 `/tacz status` 查看当前进度。
> 完整说明、失败记录与路线图见 [MIGRATION.md](MIGRATION.md)。

## 环境

| 组件 | 版本 |
| --- | --- |
| Minecraft | 26.4（官方未混淆，无 mappings） |
| Fabric Loader | 0.20.1 |
| Fabric API | 0.169.3+26.4 |
| 前置 | ForgeConfigAPIPort 26.4.1（配置）、LuaJ（脚本）、Commons-Math3（后坐力曲线） |
| Loom | 1.20.1 |
| Gradle | 9.9.4 |
| JDK | 25 |

## 构建 / 自测

```bash
export JAVA_HOME=/path/to/jdk-25
gradle build        # -> build/libs/tacz-fabric-26.4-1.2.0-fabric-26.4.jar
gradle runServer    # 起一个 26.4 专用服务端验证加载
```

## 目录

```
src/main/java/com/tacz/guns/
├── GunMod.java                 Fabric 入口（替代 @Mod 构造器 + MOD 事件总线）
├── fabric/registry/            DeferredRegister / RegistryEntry —— 替代 Forge 同名类
├── fabric/network/             NetworkChannel / PacketContext —— 替代 SimpleChannel
├── fabric/config/              ModConfigRegistry —— 转发给前置 ForgeConfigAPIPort（NeoForge 版 ModConfigSpec）
├── fabric/port/                GunOperatorHooks（玩法接缝）/ StackData（ItemStack 数据组件替身）
├── network/                    信道注册 + 24 条消息（11 C2S / 13 S2C）
├── api/event/common/           10 个对外公开的枪械事件
├── fabric/event/               Event / LogicalSide / TaczEventBus —— 替代 Forge 事件总线
├── entity/sync/                实体同步数据框架（MrCrayfish/Framework 的 LGPL 分支移植）
│                               WeakHashMap 取代 Forge Capability，消息 id 21 负责下发
├── event/SyncedEntityDataEvents 同步框架的服务端驱动（JOIN + END_SERVER_TICK）
├── client/network/             客户端侧报文落点（不能写在 common，见 MIGRATION.md §6.7）
├── command/                    /tacz status（含同步 key 列表）
├── config/                    14 个原样移植的配置类
├── init/ModSounds.java         注册器用法示例
└── api/, client/               零散移植（DefaultAssets、CrosshairType）
```

## 工具

```bash
python3 tools/migrate.py --dry-run     # 统计机械改写量
python3 tools/migrate.py --packages resource api   # 批量搬运并改写
```

## 许可证

上游 TACZ 为 **GPL-3.0**，本工程作为其衍生作品同样以 GPL-3.0 分发，保留原作者署名。
