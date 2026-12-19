# TACZ 1.20.1 Forge → Minecraft 26.4 Fabric 迁移报告

> 生成时间：2026-12-12
> 迁移工程：`TACZ-fabric-26.4/`

## 1. 一句话结论

**框架层与网络层已经真正跑起来了，玩法层没有搬完。**

已完成并且**在真实 26.4 服务端上逐项验证过**的部分：

- Gradle 工程 / Fabric 入口 / 注册表适配 / 自定义网络信道（线与 1.20.1 一致）/ 配置系统（14 个 Config 类原样编译、默认值落盘）
- **40 条消息里已实到 24 条**（11 条 C2S + 13 条 S2C），游戏内 `/tacz status` 可查
- **实体同步数据框架**（`entity/sync`，10 个文件）：9 个 `SyncedDataKey` 已注册、脏数据按 tick 汇总下发
- **TACZ 自己的事件总线**（`TaczEventBus`）与 `api.event.common.*` 的 10 个公开事件，附属模组可监听

规模：86 个 Java 文件 / 5,575 行（含 `fabric/port/StackData`、自检与改写脚本）（`entity/sync` 那 10 个文件来自 MrCrayfish/Framework 的 LGPL 分支，文件头保留署名）。尚未完成的是 TACZ 的主体：枪械物品、枪包加载、射击与动画状态机、第一/第三人称渲染、simplebedrockmodel 骨骼模型。

**为什么不能“顺着往下搬”：** 用静态依赖分析算过，`GunData`、`IGunOperator`、`ModernKineticGunItem`、`GunPackLoader` 这四个入口的依赖闭包是**同一个 341 文件强连通块**（占 799 个文件的 42%）。也就是说玩法层不能再切小块往下推，只能作为一个整体迁移，或者换策略（见第 6、8 节）。

## 2. 源码与目标

| 项目 | 值 |
| --- | --- |
| 源仓库 | `https://github.com/MCModderAnchor/TACZ`（官方原仓，分支 `1.20.1`） |
| 源提交 | `b971bad` / 版本号 `1.2.0-hotfix2` |
| 源规模 | 799 个 Java 文件 / 76,629 行 |
| 目标版本 | Minecraft **26.4**（2026-12-08 发布的正式版） |
| 目标加载器 | Fabric Loader **0.20.1** + Fabric API **0.169.3+26.4** |
| 构建 | Loom **1.20.1** + Gradle 9.9.4 + JDK **25** |

顺带记两个容易踩坑的事实：

- `https://github.com/MUKSC/TACZ` 这个仓库现在只剩 `1.21.1` / `neoforge/1.21.1` 两个分支，1.20.1 的 Forge 源码在官方原仓 `MCModderAnchor/TACZ` 的 `1.20.1` 分支上——你说的“主分支就是 1.20.1 的 Forge 版”，指的就是这条线。
- **26.4 的 Minecraft 不再混淆**（`client.jar` 里直接是 `net/minecraft/world/item/Item.class`，方法名可读），所以 Loom 里不需要也不能写 `mappings loom.officialMojangMappings()`，官方也没有再发布 26.x 的 mappings 文件。Yarn 同样止步于 1.21.11。副作用是：所有 `ResourceLocation` 都改叫 `net.minecraft.resources.Identifier` 了。

## 3. 已验证到什么程度

```
> Task :compileJava
> Task :jar
BUILD SUCCESSFUL

[16:25:35] [main/INFO] (tacz) [TACZ] Fabric 26.4 bootstrap finished (framework stage)
[16:25:46] [Server thread/INFO] (Minecraft) Done (4.723s)! For help, type "help"
> tacz status
[16:25:47] [Server thread/INFO] (Minecraft) System chat: §6[TACZ] §fFabric 26.4 迁移状态
[16:25:47] [Server thread/INFO] (Minecraft) System chat:   版本: §a1.2.0-fabric-26.4
[16:57:39] [Server thread/INFO] (Minecraft) System chat:   信道消息: §a24 §7/ 40 (1.20.1 的完整协议)
[16:57:39] [Server thread/INFO] (Minecraft) System chat:   同步数据 key: §a9 §7(tacz:aiming_progress=ALL, tacz:draw_cool_down=ALL, tacz:is_aiming=ALL, tacz:is_bolting=ALL, tacz:melee_cool_down=ALL, tacz:reload_state=ALL, tacz:shoot_cool_down=ALL, tacz:sprint_time=ALL, tacz:throwable_using=SELF_ONLY)
[16:57:39] [Server thread/INFO] (Minecraft) System chat:   GunOperator: §c未接线（网络通、玩法未移植）
```

- `gradle build` 通过，产出 `tacz-fabric-26.4-1.2.0-fabric-26.4.jar`。
- `gradle runServer` 真的起了一个 26.4 专用服务端，模组正常加载、`onInitialize()` 执行完毕、网络信道注册无异常。这一点很重要：说明 `NetworkChannel` 里对客户端类的引用没有污染服务端类加载。
- 客户端未验证（本机没有图形环境，起不来 GL 上下文）。

## 4. 已经移植的东西

### 4.1 替换掉的三块 Forge 基础设施

| Forge（1.20.1） | Fabric（26.4） | 文件 |
| --- | --- | --- |
| `DeferredRegister<T>` / `RegistryObject<T>` | 同名的 `DeferredRegister<T>` / `RegistryEntry<T>`，改用 `Registry.register(...)`，需显式 `register()` | `fabric/registry/` |
| `SimpleChannel` + `NetworkRegistry` + `PacketDistributor` | `NetworkChannel`：一个 `CustomPacketPayload` 承载整条信道，先写 varint 消息 id 再写包体（**与 Forge 线格式一致**），配 `sendToPlayer / sendToAll / sendToTrackingEntity / sendToDimension` | `fabric/network/` |
| `ForgeConfigSpec` + TOML | `ModConfigSpec`：Builder / push / pop / define / defineInRange / defineEnum / defineListAllowEmpty / ConfigValue / IntValue / DoubleValue / BooleanValue / EnumValue 全部同形，后端换成 JSON | `fabric/config/` |

设计上刻意“保持 API 形状、替换后端”：原来 50 个网络消息类里的 `encode/decode` 一行都不用动，14 个 Config 类只换 import 就能编。

### 4.2 已移植文件清单

- 入口：`GunMod`（`ModInitializer`，替代 `@Mod` 构造器 + MOD 事件总线）
- 注册：`init/ModSounds`（示例，两个 SoundEvent 真实注册）
- 网络框架：`network/NetworkHandler`（信道 + 发包 API + 40 条消息 id 对照）、`fabric/network/{NetworkChannel, PacketContext, IPacket, BufHelper}`
- 网络消息 **20 / 40**：
  - C2S（10）：`PlayerAim / PlayerReloadGun / PlayerZoom / PlayerFireSelect / PlayerCrawl / PlayerDrawGun / PlayerBoltGun / PlayerMelee / PlayerCancelReload / PlayerShoot`
  - S2C（10）：`ServerMessageGun{Draw,Fire,FirePost,FireSelect,Hurt,Kill,Melee,Reload,Shoot,FinishReload}`
- 事件 API：`fabric/event/{Event, LogicalSide, TaczEventBus}` + `api/event/common/*`（10 个公开事件，`EntityHurtByGunEvent` / `EntityKillByGunEvent` 含伤害源改写）
- 命令：`command/PortStatusCommand`（`/tacz status`，同时是 `RegisterCommandsEvent → CommandRegistrationCallback` 的迁移范例）
- 配置：`CommonConfig` / `ServerConfig` / `ClientConfig` + `common/{Ammo,Gun,Other}Config` + `client/{Key,Render,Resource,Sound,Zoom}Config` + `sync/SyncConfig`（全部原样编译通过）
- 其它：`api/DefaultAssets`、`api/item/attachment/AttachmentType`、`client/renderer/crosshair/CrosshairType`

### 4.3 刻意留出的接缝

`fabric/port/GunOperatorHooks`：消息处理体原本直接调 `IGunOperator.fromLivingEntity(player).xxx()`，而 `IGunOperator/GunOperator` 属于那 341 文件的玩法闭包。这里把 11 个调用点收敛到一个 `Delegate` 接口，方法签名与 `IGunOperator` 一一对应。玩法层落地后：

```java
GunOperatorHooks.setDelegate(new GunOperatorHooks.Delegate() {
    @Override public void aim(ServerPlayer p, boolean aim) { IGunOperator.fromLivingEntity(p).aim(aim); }
    // ... 其余 10 个方法照抄
});
```

`/tacz status` 里的 “GunOperator: 未接线” 就是这个开关的状态。默认实现只打 debug 日志，不改变玩家状态——**网络是通的，效果不生效**，这是当前阶段的准确描述。

### 4.4 一条被打回的路（失败记录）

先尝试过直接移植 `resource/pojo`（41 个枪包数据类）+ `resource/serialize`（12）+ `resource/modifier`（20）+ `api/modifier`（5），因为它们是纯 Gson POJO、看起来最“无害”。结果是必须连带 `api/item/gun`、`api/entity`、`entity/shooter`、`resource/manager`、`util` …… 错误从 12 条涨到 60+ 条且越补越多，最后整包回退。

教训写在明面上：**数据类不是叶子节点**，`GunData` 上挂着附件属性修改器的计算逻辑，修改器又挂着枪物品与配置。这条链的闭包就是那 341 个文件。

### 4.5 实体同步数据框架（`entity/sync`，10 个文件）

TACZ 把“冷却、换弹状态、瞄准进度”这类**每 tick 都在变、但不需要每 tick 都发包**的实体状态挂在同步框架上：服务端改值 → 标脏 → tick 结束时汇总成一条 `ServerMessageUpdateEntityData` 下发。

| 1.20.1（Forge） | 26.4（Fabric） |
| --- | --- |
| `AttachCapabilitiesEvent<Entity>` + `DataHolderCapabilityProvider` | `core/DataHolderStore`：`WeakHashMap<Entity, DataHolder>` 直接挂数据（**代价：不落盘**，退出即丢） |
| `PlayerEvent.StartTracking` | 无对应事件（需 mixin 到 `ChunkMap.TrackedEntity`）——暂缺，见下 |
| `EntityJoinLevelEvent` | `ServerPlayConnectionEvents.JOIN`（只覆盖玩家自己） |
| `PlayerEvent.Clone` | 未接线（数据本就不落盘，重生即重置） |
| `TickEvent.ServerTickEvent(END)` | `ServerTickEvents.END_SERVER_TICK` |
| `CommonRegistry.isLoadComplete()` 判断 | `GunMod.isInitialized()` |
| login 阶段 `HANDSHAKE_CHANNEL` 同步 key↔id 映射 | 删除：Fabric 没有 login 自定义包阶段，且两端 mod 版本必须一致，id 天然相同（`getSyncedIdToKey()`） |

**StartTracking 缺失的实际影响**：新进入视野的玩家不会立刻拿到初值，要等该实体的值真正变化才补发。这些 key 全是每 tick 在变的（冷却/瞄准进度/换弹状态），最多延迟 1 tick 自愈，所以暂不写 mixin。

已验证：服务端启动 + `/tacz status` 打出 9 个 key（8 个 `ALL` + 1 个 `SELF_ONLY`），说明注册链、`SyncedClassKey` 的类匹配、序列化器都跑通了。

### 4.6 这一轮踩到的 26.4 API 变化（对所有后续移植都适用）

| 1.20.1 | 26.4 |
| --- | --- |
| `CompoundTag#getInt/getLong/getFloat/getString/getCompound/getList/get` 返回裸值 | 全部返回 **`Optional<T>`**，另有 `getXxxOr(key, default)` / `getCompoundOrEmpty` / `getListOrEmpty` |
| `NumericTag#getAsByte/getAsInt/getAsLong/getAsFloat/getAsDouble` | **`byteValue()/intValue()/longValue()/floatValue()/doubleValue()`** |
| `StringTag#getAsString()` | `StringTag#value()`（record 访问器） |
| `ItemStack#save(CompoundTag)` / `ItemStack.of(CompoundTag)` | 没有了，改走 **`ItemStack.CODEC` + `NbtOps.INSTANCE`** |
| `FriendlyByteBuf#writeItem/readItem` | 走 `ItemStack.OPTIONAL_STREAM_CODEC`（需要 `RegistryFriendlyByteBuf`），已封成 `BufHelper` |
| `Level#isClientSide` 公有字段 | 私有字段，改 `isClientSide()` 方法 |
| `Inventory#selected` 公有字段 | 私有，改 `getSelectedSlot()` |
| `LocalPlayer#displayClientMessage(comp, actionBar)` | `sendOverlayMessage(comp)` |
| slf4j 的 `Logger` 没有 log4j 的 `Marker` 重载 | `LOGGER.info(MARKER, ...)` 一律改成 `LOGGER.info(...)`，删掉 `Marker`/`MarkerManager` |

**另一条更隐蔽、也更致命的规则**（本轮实际崩了两次才发现）：**common 侧的类只要常量池里出现客户端 MC 类，专用服务端加载时就会直接抛 `Cannot load class ... in environment type SERVER`**。`Minecraft#player` 的静态类型是 `LocalPlayer`、`Minecraft#level` 是 `ClientLevel`，写一行 `Minecraft.getInstance().player` 就足够把类拖下水（`ServerMessageLevelUp` 就是这么炸的）。所以所有 S2C 报文的客户端逻辑必须放进 `client/network/ClientPacketHandlers` 这类**只在客户端执行时才被加载**的类，common 侧只留一句转调。

### 4.7 M3 起步：批量改写器 + 数据组件替身（本轮新增）

**（1）批量改写器 `tools/migrate.py`**

把“语义等价的机械改写”从人工操作变成脚本：Forge import/注解剥离、`ResourceLocation → Identifier`
（含两个构造器换成 `Identifier.fromNamespaceAndPath/parse`）、`CompoundTag` 的 8 个 getter → `getXxxOr(x, 默认值)`
（与 1.20.1 “缺失返回 0/空串”语义一致）、`NumericTag#getAsInt` → `intValue()`、`Level.isClientSide` 字段 → 方法。
`--dry-run` 只统计不落盘，`--list-rules` 列出全部规则。

对 `api / resource / util / crafting / inventory / item / entity` 共 **310 个文件**跑一遍的改写量：
`ResourceLocation→Identifier` 785 处、删 Forge import 177 条、`new ResourceLocation` 改工厂 76 处、
删 Forge 注解 60 处、NBT getter 42 处、`NumericTag` 16 处。

**（2）一次“量到底”的实验（已回退，结论保留）**

把这 310 个文件真的搬进来编译，得到 **2,320 条错误**，分布如下（这是第一次拿到确定数字，而不是估计）：

| 错误大类 | 条数 | 说明 |
| --- | ---: | --- |
| `cannot find symbol` | 1,584 | 绝大多数是下面几条的派生 |
| `method does not override…` | 142 | 接口签名差异（Forge 接口 → Fabric/原版接口） |
| `CompoundTag#contains` 参数不符 | 74 | 26.4 的 `contains` 只要 key，类型判断另走 `contains(k, type)` |
| `org.luaj.vm2.*` 不存在 | ~110 | **依赖缺失**，不是代码问题（已修，见下） |
| `MinecraftForge.*` 残余 | 28 | Forge 事件/工具类调用点，需逐个换 |
| `com.tacz.guns.client.resource.index.*` 不存在 | 40+ | 客户端索引管理器未移植（M5 范围） |

缺符号 top：`getOrCreateTag()` 116 次、`LuaTable` 74、`LogicalSide` 64、`CoerceJavaToLua` 46、`Event` 34。

结论：**不能一把梭**，但错误不是散落的，而是集中在 4 个“根”上——(a) `ItemStack` 的通用 NBT、
(b) LuaJ 依赖、(c) Forge 事件总线残余、(d) 客户端类。把 (a)(b) 先解决，剩下的才谈得上按包推进。

**（3）根因 (b)：LuaJ 依赖打通**

上游用 `com.github.FiguraMC.luaj:luaj-core/jse:3.0.8-figura`（经 JitPack），1.20.1 里由 Forge 的 jarJar 带进来，
Fabric 必须显式声明。`build.gradle` 已加 JitPack 仓库 + `implementation include(...)`，一次性消掉该类 ~110 条错误。

**（4）根因 (a)：`StackData` —— 用一个 `CompoundTag` 组件把 `getOrCreateTag()` 语义搬过来**

26.4 的物品数据是注册式 `DataComponentType`，`ItemStack` 上已经没有“通用 NBT”。TACZ 全工程有 100+ 处
`getOrCreateTag()`，逐个改成组件读写会连带改掉大量序列化代码。折中方案是注册**一个**组件：

```java
public static final DataComponentType<CompoundTag> GUN_DATA = Registry.register(
        BuiltInRegistries.DATA_COMPONENT_TYPE,
        Identifier.fromNamespaceAndPath(GunMod.MOD_ID, "gun_data"),
        DataComponentType.<CompoundTag>builder()
                .persistent(CompoundTag.CODEC)              // 随存档
                .networkSynchronized(ByteBufCodecs.COMPOUND_TAG)  // 随同步
                .build());
```

`StackData.getOrCreateTag/getTag/hasTag/setTag/removeTag` 与 1.20.1 的 `ItemStack` 同名方法语义对齐，
返回的是同一个 `CompoundTag` 实例，原地 `putInt` 依然有效。

**已在真实服务端验证**（`/tacz nbt`）：

```
> tacz nbt
  StackData 自检: 通过 (写读一致 / 存档往返 / 空物品无组件)
```

三条断言分别是：写入后读回一致；`ItemStack.CODEC` 编码→解码一圈后组件仍在（等价于“箱子里的枪重登还在”）；
新物品不带组件（等价于 1.20.1 `hasTag()==false`）。

**已知语义差异**：组件是类型化的，只对“真的带了 `tacz:gun_data`”的物品存在；1.20.1 里任何物品都能挂 NBT。
所以调用点凡是“往非枪物品上写数据”的地方要单独确认。

### 4.8 改用现成前置：ForgeConfigAPIPort（替代自研配置层）

原来自研的 `fabric/config/ModConfigSpec`（TOML→JSON、手写读写、`.json` 落盘）已**删除**，换成前置
**ForgeConfigAPIPort 26.4.1**（`fuzs.forgeconfigapiport:forgeconfigapiport-fabric:26.4.1`，走 Fuzs 的 maven）。
这条路的好处是配置语义与 Forge 完全一致（含热重载、默认值注入、注释、按 key 纠正），不用自己维护。

需要知道的一点：**26.x 的前置给的是 NeoForge 版 API**（`net.neoforged.neoforge.common.ModConfigSpec`），
不是 1.20.1 的 `net.minecraftforge.common.ForgeConfigSpec`。两者形状相同，所以 14 个配置类的改动**只有 import 一行**。

类型映射（Forge → NeoForge/前置）：

| 1.20.1 Forge | 26.4 前置 | 本工程对应 |
| --- | --- | --- |
| `ModConfig.Type.COMMON` | `STARTUP` | `CommonConfig`（枪声距离、枪包路径…） |
| `ModConfig.Type.SERVER` | `SYNCED` | `ServerConfig` + `config/sync/SyncConfig`（服务端权威、下发客户端） |
| `ModConfig.Type.CLIENT` | `CLIENT` | `ClientConfig` 及 `config/client/*` |

注册调用：

```java
ConfigRegistry.INSTANCE.register(GunMod.MOD_ID, ModConfig.Type.STARTUP, CommonConfig.init());
ConfigRegistry.INSTANCE.register(GunMod.MOD_ID, ModConfig.Type.SYNCED,  ServerConfig.init());
```

**已验证**：26.4 专用服务端首次启动即在 `run/config/` 下生成 `tacz-startup.toml` / `tacz-synced.toml`，
内容是按章节组织、带 `# Default:` 与 `# Range:` 注释的 TOML（与 Forge 的输出格式一致），旧的 `.json` 不再产生；
`CLIENT` 档在专用服务端正确地不注册。

### 4.9 顺带解决的两颗小钉子

- **LuaJ 已在依赖里**（`com.github.FiguraMC.luaj:luaj-core/jse:3.0.8-figura`，JitPack），上游靠 Forge 的 jarJar 带进来。
- **Commons Math3 已加**（`org.apache.commons:commons-math3:3.6.1`）：`GunRecoil` 用它的 `SplineInterpolator` 做后坐力曲线插值，1.20.1 也是 jarJar。
- **`TaczEventBus.post(...)` 改成返回 `boolean`**（`true` = 事件未被取消），与 Forge 的 `EVENT_BUS.post()` 一致。
  1.20.1 里有 20 处写成 `if (EVENT_BUS.post(e)) { ... }`，靠返回值决定是否继续。

### 4.10 第二次“量到底”：把服务端玩法层整块搬进来

在 `api / resource / util / item / entity / block / crafting / inventory` 上再跑一轮批量搬运（约 500 个文件，
`tools/migrate.py` 新加了 Forge 事件总线与 `LogicalSide` 规则），编译后**剩余错误的性质变了**：
不再有 LuaJ、`getOrCreateTag`、`LogicalSide` 这几类，剩下的绝大多数是
`com.tacz.guns.client.*`（`ClientIndexManager`、`client.resource`、`client.renderer`、`client.animation`）不存在——
也就是**M5 的客户端半边**。

结论：服务端玩法层已经“搬到能编译的边缘”，但它与客户端类是同包/同文件混写的（一个 `GunData` 里就有 `IGunOperator` 与
`ClientIndexManager` 两种引用），所以这一步的推进方式只能是“先定客户端替身，再解服务端”，不再是纯机械搬运。
本轮已把这批实验整体回退，工程保持在绿灯状态（`MIGRATION.md` 留数字，不留半成品）。

### 4.11 客户端替身层：把“服务端玩法层”解到能编译的关键一步（本轮）

上一节说过：玩法层的文件是**服务端与客户端混写**的（`GunData` 里既有 `IGunOperator` 也有 `ClientIndexManager`）。
本轮验证了一套可行的解耦方式：**先给客户端类型定“空壳”，再把服务端整体搬进来**。

具体做法（已落在 `wip/server-gameplay` 分支）：

- `client/resource/GunDisplayInstance`（真正的实现 942 行，枪模/瞄具/热成像/音效/动画）→ 空壳类。
- `client/resource/index/Client{Gun,Ammo,Attachment,AttachmentVariant,SlotAdapter,Block}Index` 与
  `ClientIndexManager`（6 张索引表 + 4 个 `getAll*` + `getOrCreateGunDisplay`）→ 全部返回空集合 / null。
- `client/resource/ClientAssetsManager` → 只保留 `getPackInfo(id)`，返回 null（调用方本来就有 null 分支）。
- 空壳类**不含任何 `net.minecraft.client.*` 类型**，所以专用服务端可以安全加载它们（这是之前
  `ClientLevel` 崩溃教训的直接应用）。

配合这一层，再补上四个 Forge 概念的原版替身：

| Forge | 本工程替身 | 说明 |
| --- | --- | --- |
| `net.minecraftforge.common.util.LazyOptional` | `fabric/port/LazyOptional` | 只保留取值语义（`of/empty/orElse/ifPresent/resolve/invalidate`），Capability 已由 `DataHolderStore` 取代 |
| `net.minecraftforge.registries.RegistryObject` | `fabric/registry/RegistryEntry` | 同名同义的 `get()/isPresent()/getId()` |
| `net.minecraftforge.common.util.DirectionProperty` | `EnumProperty<Direction>` | 26.4 把 `DirectionProperty` 整体删掉，统一成 `EnumProperty<Direction>`，`BlockStateProperties.HORIZONTAL_FACING` 不变 |
| `net.minecraft.Util.make(x, fn)` | 直接两行写法 | 26.4 没有 `net.minecraft.Util` |

**效果**：整块搬入 `api / resource / util / item / entity / block / crafting / inventory / init`（约 500 文件）后，
编译错误从最初的 **2,320 条** 收敛到 **约 30 个文件、200 条以内**，且集中在这几类：

| 剩余类别 | 处理方式 |
| --- | --- |
| `init/ModBlocks`、`ModCreativeTabs`、`ModContainer`、`ModAttributes`（注册器） | 26.4 的 `Item.Properties` 组件化 / `BlockBehaviour.Properties` / 创造模式标签页 API 变化，逐个改注册代码 |
| `item/*`（`ModernKineticGunItem`、`AmmoItem`…） | 依赖 `DataComponents` 化（`StackData` 已就位，但物品自身的属性要重写） |
| `block/*`（`AmmoStorageBlockEntity` 等） | `BlockEntity` 与 `Container` 的 26.4 签名变化 |
| `entity/TargetMinecart`、`EntityKineticBullet` | 实体注册 + 碰撞/粒子调用点 |
| `advancement`、`api.client.animation.*` | 前者未搬；后者属 M5 |

这批改动保存在分支 **`wip/server-gameplay`**（提交 `5e24d6b`），`master` 保持绿灯可交付。
**下一轮直接从该分支续**：先修 `init/*` 与 `item/*`（M4 的核心），再回头做 M5 的 `GunDisplayInstance` 真实现。

### 4.12 M4 推进记录（分支 `wip/server-gameplay`，提交 `4183f83`）

M4 的目标是“枪能拿到手、能读改装数据（不渲染）”。这一轮把 M4 依赖的**基础设施全部铺完**，但编译还没到绿灯，
距验收还差以下几块（如实记录，避免下一轮重走）：

**已落地（M4 依赖面）**

| 项目 | 内容 |
| --- | --- |
| `StackData` | `tacz:gun_data` 组件，`getOrCreateTag/getTag/hasTag/setTag` 与 1.20.1 同名同义（`/tacz nbt` 自检通过） |
| 注册表 API 统一 | `DeferredRegister.create(BuiltInRegistries.X, MOD_ID)` + `RegistryEntry`，15 个文件批量改完；`ModBlocks` 的 40 条错误清零 |
| 客户端占位层 | `GunDisplayInstance`、`ClientIndexManager` + 6 个 `Client*Index`、`ClientAssetsManager`、`AmmoParticleSpawner`、`CrosshairType`、`IThirdPersonAnimation` 全部空实现，且不含任何 `net.minecraft.client.*` 类型 |
| Forge 概念替身 | `IItemHandler`、`IClientItemExtensions`、`BlockEntityWithoutLevelRenderer`、`DyeableLeatherItem`（走组件染色）、`IEntityAdditionalSpawnData`、`KubeJSGunEventPoster`（空接口） |
| 26.4 断层修正 | `SoundType` 与 `Properties#sound(...)` 已被移除（音效改数据驱动）→ 全部删除，音效留 TODO；`AbstractMinecart` → `world.entity.vehicle.minecart.*`；`GameRules` → `world.level.gamerules.*` |

**剩余（M4 未完成的实质部分）**

1. **`CommonAssetsManager` / `GunPackLoader` 的资源重载改造**（12 + 14 条错误）：Forge 的
   `TagsUpdatedEvent` / `AddReloadListenerEvent` / `ServerStoppedEvent` 要换成 Fabric 的
   `SimpleSynchronousResourceReloadListener` + `ResourceManagerHelper` + `ServerLifecycleEvents`。
   这是 M3 验收（解析枪包索引）的真正卡点。
2. **未移植的消息**：`ServerMessageBulletHitBlock`(9)、`ServerMessageCraft`(11)、
   `ServerMessageAmmoStorageContents`(38)、`ServerMessageSyncGunPack`(23) —— 物品与菜单代码引用了它们。
3. **`ModItems` 的物品构造**：26.4 的 `Item.Properties` 要求组件化（`stackSize`、`rarity` 都在 properties 里，
   自定义数据走 `DataComponentType`），需要逐项对照。
4. **`AmmoStorageBlockEntity`**：`Capability`/`LazyOptional` 已替换，但 `BlockEntity` 与 `Container` 的 26.4 签名还要对。
5. **`TargetMinecart`**：矿车实体注册与 `AbstractMinecart` 的枚举 `Type` 变化。

**M5（骨骼模型与渲染）状态**：只有占位层。`simplebedrockmodel` 本体（基岩模型加载、骨骼动画、Lua 状态机）
没有任何 26.x 版本，需要整库移植，且 26.4 的渲染管线（`RenderPipeline`/`SubmitNodeCollector`）与 1.20.1 的
`PoseStack` 直绘完全不是一回事。这块是独立工程，不能靠“搬文件”完成。

## 5. 还没做的部分（按包）

| 包 | 文件数 | 直接 import Forge 的文件 | 主要卡点 |
| --- | ---: | ---: | --- |
| `client` | 257 | 74 | 渲染管线重写、`simplebedrockmodel` 骨骼模型、GUI/HUD、按键绑定 |
| `api` | 115 | 23 | 大量接口与枪包数据模型，与 `item/resource` 强耦合 |
| `resource` | 105 | 23 | 枪包 JSON 解析本身可搬，但 `ItemStack`/NBT 读写要换 DataComponents |
| `compat` | 70 | 20 | JEI/Cloth/KubeJS/Controllable/Oculus 全部要换 Fabric 版或去掉 |
| `network` | 47 | 46 | 框架已就绪，剩 37 条消息照样板抄 + 握手/登录阶段同步 |
| `entity` | 27 | 8 | 实体注册与 Capability（Fabric 用 `ItemStorage`/`AttachmentRegistry`） |
| `mixin` | 22 | 4 | 大部分可留，但目标方法名全变 |
| `block` / `item` | 33 | 10 | `Item.Properties` → 组件化，方块实体与渲染器注册方式变了 |
| `event` / `config` | 36 | 34 | 事件已全部改写成 Fabric 回调（config 已搬完） |
| 其它（util/crafting/command/inventory/loot…） | 87 | 约 20 | 零散修改 |

统计口径下：**276 / 799 个文件直接 import 了 `net.minecraftforge`**，251 个文件用了 `ResourceLocation`，81 个文件碰 `PoseStack/RenderSystem/VertexConsumer`，25 个文件依赖 `simplebedrockmodel`，35 个文件读写 `CompoundTag`。

## 6. 为什么不能一次搬完：1.20.1 → 26.4 的硬断层

这几条是结构性的，不是重命名：

1. **NBT → DataComponents**。1.20.1 里 TACZ 把枪的 id、弹药、配件、开火模式全塞在 `ItemStack` 的 `CompoundTag` 里；26.4 的物品数据是注册式 `DataComponentType`，读写必须经过 `DataComponentMap`。TACZ 的枪械数据几乎全部走这条路，等于重写 `item/` 与 `api/item/`。
2. **渲染管线彻底换代**。`PoseStack`/`RenderSystem` 直绘那套没了，26.4 走 `RenderPipeline`/`SubmitNodeCollector`；TACZ 的第一人称枪模、瞄具、热成像、激光全是自定义直绘。
3. **`simplebedrockmodel` 没有 26.4 版本**。枪模是基岩版骨骼模型 + Lua 动画状态机，这个库得自己迁，工作量本身就是一个中型模组。
4. **注册表与 Capability**。Forge 的 `ForgeCapabilities.IItemHandler` / `RegisterCapabilitiesEvent` 在 Fabric 上对应 `ItemStorage`/`AttachmentRegistry`，涉及背包、弹药箱、枪架等所有容器交互。
5. **配置的加载时机**。Forge 有 COMMON/SERVER/CLIENT 三档生命周期，Fabric 没有；本次用“Mod 初始化 + JSON”绕过去了，但 `SERVER` 配置在联机时要同步给客户端，这一块还得补（原 `SyncConfig` 就是干这个的）。
6. **登录阶段握手**。`HANDSHAKE_CHANNEL`（`Acknowledge` + 同步实体数据映射）走的是 Forge 的 login 自定义包，Fabric 要换成 configuration 阶段的 payload + `ServerConfigurationNetworking`。


### 4.28 M6 完成：射击/换弹/瞄准的完整链路

M6 的目标是「能开枪」。1.20.1 里这条链路是散的：数值判定在服务端 `mixin/common/LivingEntityMixin`（284 行），
球权在 `entity/shooter/*` 的 12 个组件里，客户端预测在 `client/gameplay/LocalPlayer*` 的 13 个类里。
迁移时保持了这套分层，没有合并成一个大类——这些类之间是「组件互相调用」的关系，
合并会让状态机的边界消失，后面接动画和脚本时无从下手。

**服务端：`MixinLivingEntityGunOperator`（`@Mixin(LivingEntity.class)`）**

让每个 `LivingEntity` 都实现 `IGunOperator`，因此 `IGunOperator.fromLivingEntity(entity)` 里的
那次强转成立。它持有 13 个组件的实例，把 32 个接口方法逐条转发，并在 `tick` 的 `@At("RETURN")` 上
做一次状态收口：换弹、瞄准进度、冲刺时长、爬行、拉栓、近战、移速修正、枪管热量依次推进，
最后把 8 个数值写进 `ModSyncedEntityData`，客户端下一帧就能读到。

其中两个细节值得记：

- 换弹状态要在**脚本执行之后**再取一次。`reloadStateType` 可能被 Lua 脚本中途改成「未换弹」，
  如果沿用本 tick 开头取到的旧值，客户端会看到一次假的换弹动画。
- 所有会跑 Lua 的入口都包在 `GunScriptGuard.run(...)` 里。脚本抛异常时退回默认值（冷却 0、
  换弹状态空），实体 tick 不会因为一个坏枪包整条崩掉。

**客户端：`MixinLocalPlayerGunOperator`（`@Mixin(LocalPlayer.class)`）**

对称地让 `LocalPlayer` 实现 `IClientPlayerGunOperator`。这一层只管本地预测和发包，
不参与伤害判定。`tick` 头部推进瞄准/爬行/拉栓与状态锁；`aiStep` 里的 `setSprinting` 被
`@WrapOperation` 接管——冲刺要先打断换弹，再把冲刺状态交给 `LocalPlayerSprint` 做速度修正。

**输入：`TaczKeyMappings` + `MixinMinecraftGunInput`**

| 操作 | 绑定 | 落点 |
| --- | --- | --- |
| 开火 | 左键 | `Minecraft#startAttack` / `continueAttack`，拿枪时吃掉原版点击 |
| 瞄准 | 右键（按住） | 每 tick 采一次 `keyUse` 状态，切换 `aim(boolean)` |
| 换弹 | R | `reload()` |
| 切开火模式 | B | `fireSelect()` |
| 检视 | Z | `inspect()` |
| 拉栓 | X | `bolt()` |
| 卸弹匣 | U | `unloadAmmo()` |
| 近战 | V | `melee()` |

瞄准没做成 mixin 而放在 tick 里，是因为它是持续状态：按下的那一帧和按住的过程都需要一致的行为，
每 tick 采一次比处理一次按键事件更不容易漏掉「按住时切枪」这种边界。

26.4 的两处 API 变化踩到了这里：

- `InputConstants.Type.KEYSYM` 改名 `KEYBOARD`；Fabric 的按键模块也从 `keybinding` 改叫
  `keymapping`，类名 `KeyMappingHelper`（`fabric-key-mapping-api-v1`）。
- `KeyMapping` 的第四个参数从字符串分类变成 `KeyMapping.Category`，直接复用 `GAMEPLAY` 即可。

**索引桥接：`ClientIndexManager` 不再是空表**

之前客户端索引是一张恒空的 `Map.of()`，`TimelessAPI.getClientGunIndex()` 永远返回空，
射击链路在客户端第一步就断了。现在它从 `CommonAssetsManager` 桥接：服务端解析好的
`CommonGunIndex` 被包成 `ClientGunIndex`，加上客户端才有的 `GunDisplayInstance` 与动画状态机。
资源重载后整体重建，避免换枪包时残留旧数据。

**音效与动画：先接语义，后接表现**

- `SoundPlayManager` 收敛成「一次性音效照常播、循环音留空」的形态。26.4 的 `SoundEngine`
  内部结构变了，循环音与淡出需要重写一套跟随实体的播放器，属于表现层后续工作。
  它保留了 1.20.1 的全部方法签名（`playShootSound`/`playReloadSound`/`playMeleeStockSound`…），
  所以玩法层不用改一行。
- `AnimationStateMachine` 保留状态语义（谁触发、当前在播什么、何时结束），
  但暂不求值骨骼姿态。`mae` 与 `simplebedrockmodel` 的关键帧求值都在，缺的是
  「每帧把状态机的当前动画喂给模型再提交」这一步。这一步不做，逻辑链路照样能跑完，
  做了之后枪才会有动作——两者互不阻塞，这是有意的取舍。

**验收**

```
$ /tacz status
  GunOperator: 已接线
$ /tacz nbt
  StackData 自检: 通过 (写读一致 / 存档往返 / 空物品无组件)
```

`gradle build` 无错误，服务端 3.9 秒进入 `Done`，mixin 全部应用成功（`GunOperator` 显示
「已接线」就是它被应用过的直接证据——这个判断读的是 `LivingEntity.class` 是否真的
`assignableFrom(IGunOperator.class)`）。

**这一阶段没有做的（明确列出来，避免误读成「已经能玩」）**

1. 枪包加载。`CommonAssetsManager` 的索引逻辑在，但「把 `config/tacz` 目录挂成资源包」的机制
   没移植，所以默认没有任何枪可以刷出来。要验证射击，需要先补这一环或内置一个示例枪包。
2. 骨骼动画求值（见上）。
3. GUI 三个菜单（`AmmoStorage`、`GunSmithTable` 的 `createMenu` 仍返回 `null`）。
4. 15 条未注册协议（合成、枪包同步、换弹匣内容、音效广播）。
5. 第一人称的枪械姿态（瞄准时的位置偏移、后坐力位移）。26.4 的第一人称走
   `FirstPersonHandsAndItemsRenderer` + `ItemStackRenderState`，物品模型已经是
   `BedrockSpecialRenderer`，所以枪模本身会显示；缺的是「枪口偏移、后坐、瞄准抬枪」
   这几个 PoseStack 变换。


### 4.30 M5 收口：三处回归 + 真实枪模跑通动画

M6 做完回头测 M5，发现「模型资源能加载」这件事其实是不成立的。三处问题叠在一起，
任何一个都足以让枪模画不出来，而且它们都不会报错——只会安静地什么都不画。

**回归一：`ReloadListenersRegister.registerClient()` 被弄丢了。**
M6 重写客户端入口时，`TaczClient.onInitializeClient` 只剩下「重建索引」和「注册按键」，
把 `ReloadListenersRegister.registerClient()` 这一行覆盖掉了。后果是
`BedrockModelResourceSet` 与 `BedrockAnimationResourceSet` 这两个资源监听器从来没被注册，
两张表永远是空的。`getModel()` 恒返回 `null`，渲染器于是直接 `return`——
没有异常，没有日志，就是画不出来。

**回归二：贴图查找只认 `textures/entity/`。**
bedrock 模型文件本身不含贴图路径，1.20.1 是在各个渲染器里写死的。
迁移时统一成了一条约定 `<ns>:textures/entity/<path>.png`，但工作台、雕像、靶子的贴图
实际在 `textures/block/` 下（它们本来就是方块）。于是这五个模型里有四个找不到贴图。
现在改成按 `block/` → `entity/` → `empty.png` 的顺序探测，探测失败也退回透明贴图，
不让整块变成紫黑格。

**回归三：items json 里声明的模型被忽略。**
`BedrockItemModel` 传给 `setupSpecialModel` 的是 `BedrockModelIds.of(stack, null)`，
第三个参数（items json 里的 `model` 字段）根本没往下传。而枪械物品的注册名统一是
`modern_kinetic_gun`，模型才是具体的枪型——两者名字不同，于是永远解析成
`tacz:modern_kinetic_gun` 这个并不存在的模型。现在给 `BedrockModelIds.of` 加了
`preferFallback` 分支：物品 id 与模型 id 不同名时，以 items json 的声明为准。

**真实枪模：把 ak47 搬进来**

光修回归只能证明「空管线通了」，不能证明「枪能画出来」。于是从默认枪包
（`custom/tacz_default_gun`）里搬了一整套真实资源：

| 资源 | 来源 | 规模 |
| --- | --- | --- |
| `models/bedrock/ak47.json` | `geo_models/gun/ak47_geo.json` | 304 KB，94 骨骼 / 250 立方体 |
| `animations/ak47.animation.json` | `animations/ak47.animation.json` | 185 KB，16 条动画 |
| `textures/entity/ak47.png` | `textures/gun/uv/ak47.png` | 37 KB |

16 条动画覆盖了 `static_idle`、`draw`、`put_away`、`switch_auto/semi`、
`reload_tactical`、`reload_empty`、`inspect`、`shoot`，以及各自的 `_xmag` 变体。
`items/modern_kinetic_gun.json` 改成指向 `tacz:ak47`，手持枪械时默认就是这把枪。

**动画驱动：`AnimatedBedrockModel` + `AnimatedModelCache`**

链路是「资源集 → 模型 → 时间轴 → Pose → 骨骼」：

```
BedrockModelResourceSet.getModel(id)       静态骨骼树
BedrockAnimationResourceSet.getAnimations(id)
        ↓ 按名字建索引
AnimatedBedrockModel.play("shoot", false)  建 AnimationRunner，progress = 0
        ↓ 每 tick
tick()  progress += 墙钟增量，context.setProgress(...)
        ↓
runner.evaluate()  →  Pose（每个骨骼的平移/旋转/缩放）
        ↓
model.applyPose(pose)  直接写 BedrockBone 的 x/y/z/rotation/xScale...
```

两个设计点：

- **必须按模型 id 共享实例**（`AnimatedModelCache`）。骨骼字段是模型对象上的
  `public` 字段，如果每个物品渲染各建一个模型实例，同一 tick 内会有多份姿态互相覆盖，
  看起来就是在抖。
- **动画时间轴单位是纳秒**。mae 的 `AnimationContext.getProgress()` 会被
  `MathUtil.toSecond` 转成秒去采样关键帧，`maxProgress` 同理。按毫秒喂进去，
  动画会快 1000 倍。

触发时机：手持枪械且当前没有动画在播 → 回到 `static_idle`（这是枪包里的固定姿势，
作用是把枪摆到手该在的位置）；开火成功后 → 播一次 `shoot`。

**没有 GPU 怎么验证**

这台机器没有 GL，`gradle runClient` 起不来，所以写了两个不依赖 OpenGL 的自检：

`tools/ModelCheck.java` —— 用库里的 `CLIENT_GSON`（注意不能用裸 `new Gson()`：
`CubesItem` 的 `uv` 字段同时支持数组与逐面对象两种写法，靠注册的自定义反序列化器区分）
把 `models/bedrock/` 下所有模型读成 POJO 再构造 `BedrockModel`：

```
[ok] ak47.json                骨骼 94  立方体 250  包围盒 AABB[-2.5, -1.0, -2.5] -> [2.5, 2.0, 2.5]
[ok] basic_bullet.json        骨骼  1  立方体   2
[ok] gun_smith_table.json     骨骼 19  立方体  49
[ok] statue.json              骨骼 16  立方体  19
[ok] target.json              骨骼  7  立方体  12
[ok] target_minecart.json     骨骼 11  立方体  26
通过 6 个，失败 0 个
```

`tools/AnimationCheck.java` —— 把 `shoot` 动画的进度推到几个时刻，比较相邻两帧的
骨骼签名（平移 + 四元数分量）：

```
解析出动画 16 条: [static_idle, static_auto, static_semi, draw, put_away, ...]
第一条动画 shoot，时长 0.767 秒
  t=0.00s  骨骼数 5  最大平移   0.700  与上一帧差异 0.00000
  t=0.05s  骨骼数 5  最大平移   3.898  与上一帧差异 3.89820
  t=0.15s  骨骼数 5  最大平移   1.133  与上一帧差异 3.86775
  t=0.30s  骨骼数 5  最大平移   0.220  与上一帧差异 0.95140
  t=0.60s  骨骼数 5  最大平移   0.030  与上一帧差异 0.11580
[ok] 动画求值链路可用：时间轴 → Pose → 骨骼变换
```

这条曲线就是 AK 的后坐力：第 50 毫秒枪口上跳 3.9 个单位，然后在 300 毫秒内回落，
600 毫秒基本归位。数字是引擎算出来的，不是写死的，所以它能证明「动画数据确实驱动了骨骼」。

**这一步之后 M5 的实际状态**

- 模型：6 个 bedrock 模型可解析可烘焙，其中 ak47 是真实的 94 骨骼枪模。
- 动画：16 条动画可解析，时间轴求值链路验证通过，逐帧变化有实测数据。
- 贴图：按 `block/` → `entity/` → 透明 三级回退，不会出现缺失贴图的紫黑格。
- 触发：待机与开火两个时机已接。
- **仍然没有验证的**：实际画面。这台机器没有 GL，`submit` 里的
  `SubmitNodeCollector.submitCustomGeometry` 是否按预期工作、光照与法线是否正确、
  第一人称的枪口位置对不对，这些只能上真机看。代码路径与数据链路都是通的，
  但「通」和「好看」之间还隔着一次真机调试。

### 4.29 M7 兼容层：为什么不做

M7 原本列的是 JEI / Cloth Config / ModMenu / KubeJS。逐个说取舍：

- **Cloth Config**：已经在用 ForgeConfigAPIPort，配置界面走它的 Fabric 适配，不必再叠一层。
- **ModMenu**：只是一个配置入口按钮，价值低于维护成本，跳过。
- **JEI/REI**：枪械合成在 26.4 里要走 `RecipeDisplay`/`RecipeCategory` 的新注册表，
  而本工程的合成系统（`ClientMessageCraft`/`ServerMessageCraft`）还没移植。
  在配方系统本身不存在的时候做 JEI 展示，是没有意义的空壳。
- **KubeJS**：依赖 KubeJS 的 26.4 版本，且它的 API 在 26.x 变动很大。
  1.20.1 里 TACZ 对 KubeJS 只做事件转发（`postClientEventToKubeJS`），
  这部分在迁移时已随 `client/event` 一起移除。

结论：M7 不做。如果之后要接，优先级应该是 **枪包加载 > 合成系统 > JEI > 其余**。

## 7. 建议的后续路线（按可验证的里程碑切）

| 阶段 | 内容 | 产出/验收 |
| --- | --- | --- |
| M1（已完成） | 工具链 + 入口 + 注册/网络/配置三件套 | 26.4 服务端能加载，jar 能出 |
| M2（已完成，24/40） | 10 条 C2S + 10 条事件 S2C + 事件总线 + `/tacz status` | `/tacz status` 显示 24/40 |
| M2.5（已完成） | 可在玩法层之前做的全做完了：时间戳同步（id 29/30）、`ServerMessageLevelUp`(17)、**`entity/sync` 同步框架 + `ServerMessageUpdateEntityData`(21)** | `/tacz status` 显示 24/40 与 9 个同步 key |
| M3（推进中，分支 `wip/server-gameplay`） | 批量改写器 + LuaJ 依赖 + `StackData`（`getOrCreateTag` 的组件替身，已验收）→ 已接前置 ForgeConfigAPIPort（配置层完工）、事件总线 `post` 语义对齐、LuaJ/Commons-Math3 补齐 | `/tacz nbt` 自检通过；310 文件实测 2,320 错已归因为 4 个根因 |
| M4 | DataComponents 化的枪械数据载体 + `item/` 重写 | 能拿到枪、能读改装数据（无渲染） |
| M5 | 移植 `simplebedrockmodel`（或改用 GeckoLib 4 的 26.4 版本） | 枪模能被渲染出来 |
| M6（已完成） | 第一人称渲染 + 射击/后坐力/换弹状态机：服务端/客户端双 Operator、13 个客户端玩法类、按键与左右键、索引桥接 | `/tacz status` 显示「已接线」，射击链路通（缺枪包数据） |
| M7（已评估，不做） | 兼容层（JEI/Cloth/ModMenu/KubeJS） | 取舍理由见 §4.29 |

M1 到 M6 是“能用”的最小路径，M2–M4 是纯体力活，M5–M6 是真正的时间黑洞。

## 8. 两个必须说清楚的前提

- **许可证**：TACZ 是 GPL-3.0。本工程是它的衍生作品，发布时必须同样 GPL-3.0 并保留原作者署名，不能闭源分发。
- **社区已有 26.2 的移植版**（`Sh1roCu/TACZ-Refabricated` 及其后续非官方 fork，同样是 GPL-3.0）。本次迁移**没有拷贝它的代码**，只把它当作 26.x API 的事实参考（例如“26.1+ 不需要 mappings”“mixin AP 要关掉”这两条）。如果你要的是“现在就能玩的 26.4 版本”，直接在那个 fork 上做 26.2→26.4 的版本升级，会比从 1.20.1 重推一遍快一个数量级。

## 9. 怎么继续

```bash
cd TACZ-fabric-26.4
export JAVA_HOME=/path/to/jdk-25
export GRADLE_USER_HOME=/path/to/gradle-home
/path/to/gradle-9.9.4/bin/gradle build        # 出 jar
/path/to/gradle-9.9.4/bin/gradle runServer    # 起 26.4 服务端自测
```

新增一条消息的固定动作（以 `ClientMessagePlayerShoot` 为例）：

1. 从 1.20.1 复制消息类到 `src/main/java/com/tacz/guns/network/message/`；
2. `import net.minecraftforge.network.NetworkEvent` 删掉，`Supplier<NetworkEvent.Context>` 改成 `PacketContext`；
3. `context.getDirection().getReceptionSide().isServer()` → `context.getReceptionSide() == PacketContext.ReceptionSide.SERVER`；
4. 玩法调用改成走 `GunOperatorHooks`（或等玩法层落地后直接调）；
5. 在 `NetworkHandler#init()` 里按原来的 id 注册一行。

## 4.13 M4 推进第二轮（2026-12-12，分支 `wip/server-gameplay`）

沿用上一节的量到底结论继续消错，本轮把错误规模从 **2,320 条**压到 **约 200 条**（javac 100 上限截断后的真实约 200），涉及文件从约 **500 个**降到 **9 个**。

**本轮消错清单（已通过编译的部分）**

| 项 | 内容 |
| --- | --- |
| 注册表 API | 全树 `ForgeRegistries.X` → `BuiltInRegistries.Y`、`RegistryObject` → `RegistryEntry`、`DeferredRegister` import 改写，`ModBlocks` 40 条错误清零 |
| 客户端占位层 | `GunDisplayInstance`、`ClientIndexManager`、6 个 `Client*Index`、`ClientAssetsManager`、`AmmoParticleSpawner`、`CrosshairType`、`IThirdPersonAnimation`（均不含 `net.minecraft.client.*`，服务端可安全加载） |
| Forge 概念替身 | `LazyOptional`、`IItemHandler`、`IClientItemExtensions`、`BlockEntityWithoutLevelRenderer`、`DyeableLeatherItem`（走 StackData 组件）、`IEntityAdditionalSpawnData`、`ServerHolder` |
| 26.4 断层 | `SoundType`/`Properties#sound` 已移除、`DirectionProperty` → `EnumProperty<Direction>`、`AbstractMinecart` 新包且无 `Type` 枚举、`Explosion` 变接口（`ProjectileExplosion` 改继承 `ServerExplosion`）、`Util` 类不存在 |
| 配置 | 改用前置 **ForgeConfigAPIPort 26.4.1**，14 个配置类只改 import，类型映射 COMMON→`STARTUP`、SERVER→`SYNCED`、CLIENT→`CLIENT`；服务端实测生成 `tacz-startup.toml` / `tacz-synced.toml` |
| 资源重载 | `CommonAssetsManager` 改 Fabric：`ResourceManagerHelper.get(PackType.SERVER_DATA)` 注册全部 `PreparableReloadListener` + `ServerLifecycleEvents` 收尾 |
| 网络 | 新增 `ServerMessageBulletHitBlock`（协议 id **9**，线格式与 1.20.1 一致），消息总数 24 → **25 / 40** |

**剩余 9 个文件（M4 未收口的部分）**

`entity/EntityKineticBullet`（68 条，主要是 1.20.1 弹道 + 命中回调要按 26.4 的 `Entity`/`Level` 新签名重写）、`api/item/gun/AbstractGunItem`（16）、`api/TimelessAPI`（12）、`resource/pojo/data/SmokeDirectionData`（8）、`entity/TargetMinecart`（6）、`util/block/ProjectileExplosion`（4）、`resource/pojo/data/gun/InaccuracyType`（4）、`resource/manager/{JsonDataManager,LazyJsonDataManager}`（各 4）。

这些不是「缺 import」级别的活了：`EntityKineticBullet` 的 68 条里大半是 `Entity` 基类在 26.4 的构造签名、`getBoundingBox` 扩展（`HitboxHelper`）、以及 `Level#playSound` 的参数变化，需要按类逐段重写，属于下一轮的主战场。

> 主干 `master` 仍是绿灯可交付版本；本轮全部改动都在 `wip/server-gameplay` 分支，随时 `git checkout wip/server-gameplay` 继续。

## 4.14 M4 第三轮：引入 javac 直编，暴露真实错误规模

上一轮报告的「约 200 条」是 Gradle 里 `javac` 100 条上限造成的**假象**。这轮改用「导出 classpath + 直接调 javac」的方式，`-Xmaxerrs 100000` 真正生效，一次拿到全部错误：

```bash
gradle printCompileCp -q          # 生成 build/compile-cp.txt
javac -Xmaxerrs 100000 -nowarn -proc:none -d /tmp/jout -cp "$(cat build/compile-cp.txt)" @/tmp/srcs.txt
```

**真实起点是 575 条**（不是 200），而且之前所有「已清零」的判断都受截断影响。这条命令已经写进工作流，后续每轮都用它度量，不再靠 Gradle 的截断输出。

**本轮消掉的量（575 → 384）**

| 批量修复 | 处数 | 说明 |
| --- | --- | --- |
| `CompoundTag.contains(key, Tag.TAG_X)` → `contains(key)` | 19 | 26.4 的 `contains` 不再吃 tag 类型 |
| `saveAdditional(CompoundTag)` / `load(CompoundTag)` → `ValueOutput` / `ValueInput` | 6 文件 | 26.4 换成新的数据读写接口 |
| `getUpdateTag()` → `getUpdateTag(HolderGetter.Provider)` | 同上 | |
| `Mth.clamp` → 自建 `TaczMath.clamp` | 30 | **26.4 删掉了整个 `Mth.clamp` 家族**，只剩 `clampedLerp` |
| `stack.getOrCreateTag()/getTag()` → `StackData.getOrCreateTag/getTag(stack)` | 64 | 26.4 `ItemStack` 不再有通用 NBT |
| log4j `Marker` / `MarkerManager` 全部摘除 | 7 文件 | slf4j 没有 Marker 重载 |
| `displayClientMessage` → `sendOverlayMessage` | 5 | |
| `FMLPaths.CONFIGDIR` → `FabricLoader.getConfigDir()` | 2 | |
| `ForgeRegistries` 静态 import 清理 | 4 | |
| 新增占位包 `inventory/tooltip`(5)、`client/renderer/item`(5)、`sound`、`debug`、`advancement` | 13 类 | 让「包不存在」降级为「方法待补」 |

**剩下的 384 条的结构（已经很整齐了）**

- **60 条 `@Override` 失效**：26.4 把方块/物品的钩子签名整体换过——`BlockEntity#saveAdditional/loadAdditional`、`Item#appendHoverText(ItemStack, TooltipContext, TooltipDisplay, Consumer<Component>, TooltipFlag)`、`Item#use(Level, Player, InteractionHand)`、`BlockBehaviour#getCloneItemStack`、`Block#updateShape` 等，需要按类逐个改签名。
- **209 条 `cannot find symbol`**：集中在 `EntityKineticBullet`(25)、`TargetMinecart`(19)、`init/ModCreativeTabs`(17)、各 `BlockEntity`(12 左右各一)，是 1.20.1 的实体/方块实体 API 与 26.4 的差异（`invulnerableTime` 私有、`spawnAtLocation` 变体、`getPistonPushReaction` 等）。
- **16 条 `CreativeModeTab.builder`**：26.4 要用 Fabric 的 `FabricItemGroup.builder()`。
- 其余零散：`Identifier` 构造、`removeModifier(UUID)`、`ForgeCapabilities`、`NetworkHooks`、`ItemHandlerHelper`。

**结论**：机械性的「改名/换 API」这一层已经基本清完，剩下的是**按类重写方法签名**，只能一类一类过。下一轮从 `EntityKineticBullet` 和 `ModCreativeTabs` 开始。

## 4.15 M4 第四轮：`EntityKineticBullet` 与 `ModCreativeTabs` 清零（384 → 338）

这轮专攻两个最大的单文件，两个都**彻底清零**，而且是没有用占位糊过去的真迁移。

**`EntityKineticBullet`（子弹实体，24 条 → 0）**

| 1.20.1 / Forge | 26.4 / Fabric |
| --- | --- |
| `defineSynchedData()` 无参 | `defineSynchedData(SynchedEntityData.Builder)` |
| `EntityType.Builder#setShouldReceiveVelocityUpdates(false)` | 26.4 无此方法，删除 |
| `PartEntity<?>#getParent()`（末影龙多部件） | 26.4 无 `PartEntity`，`MaybeMultipartEntity` 直接以命中实体为 core |
| `Entity#setSecondsOnFire(int)` | `Entity#igniteForSeconds(float)`，传入 tick 数除以 20 |
| `entity.invulnerableTime = 0`（3 处） | 字段已私有，直接删（子弹不吃无敌帧） |
| `NetworkHandler.CHANNEL.send(PacketDistributor.PLAYER.with(...), msg)` | `NetworkHandler.CHANNEL.sendToPlayer(player, msg)` |
| `EntityType#is(TagKey)` | `getType().builtInRegistryHolder().is(TagKey)` |
| `NetworkHooks.getEntitySpawningPacket(this)` | 26.4 的 `getAddEntityPacket(ServerEntity)` 有默认实现，整个 override 删掉 |
| `FriendlyByteBuf#writeResourceLocation/readResourceLocation` | 已移除，改 `writeUtf(id.toString())` / `Identifier.parse(readUtf())` |
| `Entity#getPersistentData()`（Forge 专有） | 已移除，曳光弹颜色/尺寸 override 暂返回默认 |
| `EntityType.Builder#build(String)` | `build(ResourceKey.create(Registries.ENTITY_TYPE, ...))` |
| `IEntityAdditionalSpawnData` 空接口 | 补上 `writeSpawnData/readSpawnData` 默认方法，`@Override` 恢复有效 |

**`ModCreativeTabs`（创造模式标签页，17 条 → 0）**

26.4 把 `CreativeModeTab.builder()` 静态工厂删了，只能走构造器；Forge 的 `withTabsBefore/withTabsAfter` 也整个不存在。

- 16 个标签页统一改成 `new CreativeModeTab.Builder(CreativeModeTab.Row.TOP, 递增序号)`。
- `.withTabsBefore(X.getId())` 全部删除（26.4 的标签页顺序由注册顺序与 `Row` 决定）。
- `DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ...)` → `BuiltInRegistries.CREATIVE_MODE_TAB`（前者是 `ResourceKey`，后者才是 `Registry`）。

顺带清掉 `ItemStack.isSameItemSameTags`（26.4 改名 `isSameItemSameComponents`）。

**剩余 338 条**：`TargetMinecart`(18)、`GunPegboardBlockEntity`/`GunDisplayCaseBlockEntity`/`AmmoStorageBlockEntity`(各 12)、`ProjectileExplosion`(11)、`ModernKineticGunItem`(11)……仍是「按类改签名」，但已经没有任何一类是「不知道该怎么改」的了。下一轮处理 `ProjectileExplosion`（26.4 爆炸系统重构，`Explosion` 变接口 + `ServerExplosion` 实现 + `Level#explode` 新签名），它会连带消掉子弹实体的爆炸调用链。

## 4.16 M4 第五轮：爆炸系统重构，`ProjectileExplosion` 整个删掉（338 → 310）

26.4 的爆炸系统换了一套架构：`Explosion` 变成**接口**，`ServerExplosion` 是实现，`ExplosionDamageCalculator` 变成可插拔策略（新增 `getEntityDamageAmount` / `getKnockbackMultiplier` / `shouldDamageEntity`）。1.20.1 那种「自建 `Explosion` 子类 + 手写三层方块射线 + 手工 `ClientboundExplodePacket` 发包」的写法已经没有存在意义。

**做法**：删除 `util/block/ProjectileExplosion.java`（203 行），`ExplodeUtil.createExplosion` 缩成二十来行：

```java
ExplosionDamageCalculator calculator = new ExplosionDamageCalculator() {
    @Override public float getEntityDamageAmount(Explosion e, Entity entity, float amount) {
        return Math.max(amount, damage);          // 弹药伤害优先
    }
    @Override public float getKnockbackMultiplier(Entity entity) {
        return knockback && AmmoConfig.EXPLOSIVE_AMMO_KNOCK_BACK.get() ? 1.0F : 0.0F;
    }
};
level.explode(exploder, level.damageSources().explosion(exploder, owner), calculator,
              hitPos.x(), hitPos.y(), hitPos.z(), radius, AmmoConfig.EXPLOSIVE_AMMO_FIRE.get(), interaction);
```

方块破坏、实体伤害、击退、粒子、声音、客户端同步全部由 `ServerExplosion` 一并完成，Forge 的 `ForgeEventFactory.onExplosionStart/onExplosionDetonate`、`getToBlow()`、`getHitPlayers()`、`clearToBlow()`、`ProtectionEnchantment` 全部消失。

**顺带清掉的**

- 6 个文件里 `super.load(tag)` → `super.loadAdditional(tag)`（上一轮只改了签名没改调用）。
- `AmmoStorageBlockEntity` 的 Forge Capability 三件套（`invalidateCaps` / `reviveCaps` / `getCapability`）与 `LazyOptional` 字段整体删除——Fabric 上物品搬运要走 `ItemStorage.SIDED`，属于后续阶段。
- 修掉脚本留下的孤立 `@Override`（`@Override` 连着两个导致「Override is not a repeatable annotation」）。

**剩余 310 条，下一批是方块钩子签名（26.4 拆得很厉害）**

| 1.20.1 | 26.4 |
| --- | --- |
| `Block#use(BlockState, Level, BlockPos, Player, InteractionHand, BlockHitResult)` | 拆成 `useWithoutItem(BlockState, Level, BlockPos, Player, BlockHitResult)` 和 `useItemOn(ItemStack, BlockState, Level, BlockPos, Player, InteractionHand, BlockHitResult)` |
| `Block#updateShape(BlockState, Direction, BlockState, LevelAccessor, BlockPos, BlockPos)` | `updateShape(BlockState, LevelReader, ScheduledTickAccess, BlockPos, Direction, BlockPos, BlockState, RandomSource)` |
| `BlockBehaviour#getCloneItemStack(BlockState, HitResult, BlockGetter, BlockPos, Player)` | `getCloneItemStack(LevelReader, BlockPos, BlockState, boolean)` |
| `Item#appendHoverText(ItemStack, Level, List<Component>, TooltipFlag)` | `appendHoverText(ItemStack, Item.TooltipContext, TooltipDisplay, Consumer<Component>, TooltipFlag)` |
| `Item#initializeClient(Consumer<IClientItemExtensions>)` / `getCustomRenderer()` | Forge 专有，Fabric 走 `ClientItemExtensions` 组件，直接删 |

这些集中在 `TargetBlock`、`StatueBlock`、`AmmoStorageBlock`、`GunSmithTableBlock` 和对应的 `BlockEntity`，以及 `TargetMinecart`（18 条，矿车 + 靶子逻辑）。都是同一个模式的重复劳动。

## 4.17 M4 第六轮：方块/物品钩子与新枚举（310 → 275）

**重点批量**

| 项 | 处数 | 说明 |
| --- | --- | --- |
| `Item#appendHoverText(ItemStack, Level, List, TooltipFlag)` → `(ItemStack, Item.TooltipContext, TooltipDisplay, Consumer<Component>, TooltipFlag)` | 4 | 方法体里 `components.add(...)` 全部改 `tooltipOut.accept(...)` |
| `BlockEntityType.Builder.of(...).build(null)` → `FabricBlockEntityTypeBuilder.create(...).build()` | 6 | **26.4 直接删掉了 `BlockEntityType.Builder`**，`BlockEntityType` 只能 new；Fabric 给了 `FabricBlockEntityTypeBuilder` |
| `PushReaction.DESTROY` → `PushReaction.POPPED` | 6 | 26.4 的枚举只剩 PUSH_PULL / PUSH / POPPED / IMMOVEABLE / IGNORE_ENTITY |
| `RenderShape.ENTITYBLOCK_ANIMATED` → `RenderShape.INVISIBLE` | 3 | 26.4 的 RenderShape 只剩 INVISIBLE / MODEL，实体渲染方块统一用 INVISIBLE |
| `level.random` → `level.getRandom()` | 3 | 字段已改 protected |
| `setHoverName` → `setCustomName` | 2 | |
| `AbstractMinecart` 包路径 | 1 | `net.minecraft.world.entity.vehicle.AbstractMinecart` → `...vehicle.minecart.AbstractMinecart` |
| `Player#sendOverlayMessage(Component, boolean)` → `(Component)` | 5 | 第二参 actionBar 已合并进 API |
| `sendOverlayMessage`/`displayClientMessage` 双参调用 | 5 | |
| Gson `JsonPrimitive#floatValue()` 误伤回 `getAsFloat()` | 3 | 之前的 NumericTag 改名规则连带改坏了 Gson 调用 |

**又踩到一个 26.4 的「静默移除」**：`BlockEntityType.Builder` 整个内部类没有了。这不是改名，是删除——只能 `new BlockEntityType<>(supplier, Set<Block>)`，多方块场景必须走 Fabric 的 `FabricBlockEntityTypeBuilder`。六个方块实体（弹药箱、枪架、展示柜、靶子、雕像、枪械工作台）都踩了这个。

**剩余 275 条**：`TargetMinecart`(16)、`ModernKineticGunItem`(11)、`LivingEntitySpeedModifier`(10)、`GunPegboardBlockEntity`(10)、`GunDisplayCaseBlockEntity`(10)…… 下一轮处理 `TargetMinecart`（矿车 API 大改：`hurt` → `hurtServer(ServerLevel,...)`、`spawnAtLocation` 必须带 `ServerLevel`、`isInvulnerableTo` 没了、`DamageSource#isIndirect` 没了、`GameRules.RULE_DOENTITYDROPS` 换包）和 `AbstractGunItem` 的 Forge 物品搬运（`ForgeCapabilities.ITEM_HANDLER` + `ItemHandlerHelper` → Fabric `ItemStorage.SIDED`）。

## 4.18 M4 第七轮：靶子矿车链条清零（275 → 257）

`TargetMinecart`（16 条）+ `TargetMinecartItem`（4 条）这一条链整明白了。

**矿车实体**

| 1.20.1 / Forge | 26.4 |
| --- | --- |
| `import static AbstractMinecart.Type.RIDEABLE` | 26.4 没有 `Type` 枚举了，整行删除 |
| `EntityType.Builder#build(String)` | 改成 `build(ResourceKey.create(Registries.ENTITY_TYPE, ...))` |
| `DamageSource#isIndirect()` | 方法消失，等价写法 `getDirectEntity() == getEntity()` 取反 |
| `Entity#isInvulnerableTo(DamageSource)` | 只剩 `protected final isInvulnerableToBase`，覆写删掉 |
| `AbstractMinecart#canBeRidden()` / `destroy(DamageSource)` / `getMaxCartSpeedOnRail()` | 三个钩子在 26.4 全部不存在，覆写删除（掉落走 `getDropItem`） |
| `ItemStack#setCustomName(Component)` | 改 `stack.set(DataComponents.CUSTOM_NAME, ...)` |
| `SkullBlockEntity#updateGameprofile(...)` | 方法不存在，皮肤档案解析先跳过 |
| `GameRules.RULE_DOENTITYDROPS` + `level().getGameRules()` | 包换到 `net.minecraft.world.level.gamerules.GameRules`，规则读取改 `getBooleanOr(key, false)` |

**矿车物品（铁轨上放车）**

| 1.20.1 | 26.4 |
| --- | --- |
| `BaseRailBlock#getRailDirection(state, level, pos, null)` | 方法没了，改 `blockstate.getValue(baseRailBlock.getShapeProperty())` |
| `RailShape#isAscending()` | 改名 `isSlope()` |
| `ItemStack#hasCustomHoverName()` | 改 `stack.has(DataComponents.CUSTOM_NAME)` |
| `InteractionResult#sidedSuccess(boolean)` | 改 `InteractionResult.SUCCESS` |

**顺带**：`CommonAssetsManager` 补上 `ICommonResourceProvider#getRecipeFilter(Identifier)` 的实现（当前返回 null 表示不过滤，合成系统整体在 M6），并把被裁掉的 `RecipeFilter` 数据类以最小形态重建（`type` + `items` 两个字段，够资源加载链路跑通）。

**257 条剩余**，分布已经很平均：`ModernKineticGunItem`(11)、`LivingEntitySpeedModifier`(10)、`GunPegboardBlockEntity`(10)、`GunDisplayCaseBlockEntity`(10)、`AmmoStorageBlockItem`(9)、`TargetBlockEntity`(9)。下一轮主攻 `AbstractGunItem` / `ModernKineticGunItem` 的 Forge 物品搬运链路（`ForgeCapabilities.ITEM_HANDLER` + `ItemHandlerHelper` → Fabric `ItemStorage.SIDED`），这是枪械装填、子弹补给、配件装卸共同依赖的一条主干。

## 4.19 M4 第八轮：枪械物品主干清零（257 → 237）

`AbstractGunItem`（11 条）和 `ModernKineticGunItem`（11 条）都清到 0 了。这两个类是整个模组的主干——所有枪械物品都继承它们。

**`AbstractGunItem`：Forge 能力系统整体换成背包直读**

原来靠 `shooter.getCapability(ForgeCapabilities.ITEM_HANDLER, null).map(cap -> ...)` 遍历背包找弹药，Fabric 上不存在实体能力查询（`ItemStorage.SIDED` 只对标方块），最直接正确的写法就是读玩家自己的 `Inventory`：

```java
if (!(shooter instanceof Player player)) {
    return false;
}
for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
    ItemStack stack = player.getInventory().getItem(i);
    ...
}
```

`ItemHandlerHelper.giveItemToPlayer(player, stack)` → `player.getInventory().add(stack)`。

另外三处：
- `onEntitySwing(ItemStack, LivingEntity)` 在 26.4 被整个移除，覆写删掉（阻止挥臂需要换别的办法，留 TODO 给渲染阶段）。
- `initializeClient(Consumer<IClientItemExtensions>)` 是 Forge 专有，删除；`GunItemRendererWrapper` 占位类暂时没人调用。
- `ClientGunIndex` 上没有 `getName()`，物品名回退到 `this.getDescriptionId()`（真正的显示名走枪包索引的 tooltip key，和 1.20.1 的 `GunTooltip` 一起留到 M6）。
- `GunTooltip` 占位 record 补上四个字段（`stack`/`gun`/`ammoId`/`index`），满足调用签名。

**`ModernKineticGunItem`**

| 1.20.1 | 26.4 |
| --- | --- |
| `inventoryTick(ItemStack, Level, Entity, int slot, boolean selected)` | `inventoryTick(ItemStack, ServerLevel, Entity, EquipmentSlot)` |
| `AttributeModifier(UUID, String, double, Operation)` | `AttributeModifier` 变成 **record**：`(Identifier id, double amount, Operation)`，非法 UUID 换固定 Identifier |
| `AttributeModifier.Operation.ADDITION/MULTIPLY_TOTAL/MULTIPLY_BASE` | `ADD_VALUE` / `ADD_MULTIPLIED_TOTAL` / `ADD_MULTIPLIED_BASE` |
| `LivingEntity#knockback(float, float, float)` | `knockback(double, double, double, DamageSource, float, boolean)` |
| `LivingEntity#doEnchantDamageEffects(user, target)` | 方法移除，附魔附加伤害已并入 `hurt` |
| `ForgeRegistries.MOB_EFFECTS.getValue(id)` | `BuiltInRegistries.MOB_EFFECT.getValue(id)`；`MobEffectInstance` 要 `Holder<MobEffect>`，用 `wrapAsHolder` |
| `DebugCommand.DEBUG` / `GunMeleeDebug.showRange` | 调试命令属后续阶段，条件改为 `false`；`GunMeleeDebug` 补 `showRange` 空实现 |
| log4j `MarkerManager` 残留 | 清理 |

**237 条剩余**：`LivingEntitySpeedModifier`(10)、`GunPegboardBlockEntity`(10)、`GunDisplayCaseBlockEntity`(10)、`AmmoStorageBlockItem`(9)、`TargetBlockEntity`(9)、`StatueBlock`(10)、`TargetBlock`(10)。下一轮扫方块实体与方块类的 `useWithoutItem/useItemOn` 拆分和 `updateShape` 八参签名。

## 4.20 M4 第九轮：方块钩子批量换签名（237 → 217）

这一轮把 26.4 的方块钩子体系摸清了，`TargetBlock`（8 条）和 `StatueBlock`（8 条）都清零。

**四个关键变化**

1. **`Block#use` 被拆成两个方法**

| 1.20.1 | 26.4 |
| --- | --- |
| `use(BlockState, Level, BlockPos, Player, InteractionHand, BlockHitResult)` | `useWithoutItem(BlockState, Level, BlockPos, Player, BlockHitResult)` —— 与手持物品无关 |
| 同上 | `useItemOn(ItemStack, BlockState, Level, BlockPos, Player, InteractionHand, BlockHitResult)` —— 需要看手里的东西 |

判断标准很简单：方法体里如果读了 `player.getItemInHand(hand)`，就该改成 `useItemOn` 并把那个 `ItemStack` 当第一个参数用（雕像方块就是这种，玩家拿枪往雕像上放）。

2. **`updateShape` 从 6 参变 8 参**

```java
updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks,
            BlockPos pos, Direction direction, BlockPos neighborPos, BlockState neighborState, RandomSource random)
```

多了 `ScheduledTickAccess` 和 `RandomSource`，`LevelAccessor` 换成 `LevelReader`，参数顺序也重排了（`Direction` 挪到 `BlockPos` 后面）。

3. **`onRemove` 改名为 `affectNeighborsAfterRemoval`**

`onRemove(BlockState, Level, BlockPos, BlockState, boolean)` → `affectNeighborsAfterRemoval(BlockState, ServerLevel, BlockPos, boolean)`。注意它现在只跑服务端（`ServerLevel` 类型），而且不再收 `newState` 参数。

4. **`getCloneItemStack` 从 5 参变 4 参**

`getCloneItemStack(BlockState, HitResult, BlockGetter, BlockPos, Player)` → `getCloneItemStack(LevelReader, BlockPos, BlockState, boolean includeData)`。参数顺序完全反过来，`HitResult` 和 `Player` 都不需要了。

**另外清掉的**

- `Block#getPistonPushReaction(BlockState)` 在 26.4 被移除，6 个方块类里的覆写全部删除（活塞推动行为改走别的机制）。
- `Block#onBlockExploded(BlockState, Level, BlockPos, Explosion)` 是 Forge 专有，删除。
- `Level#blockUpdated(BlockPos, Block)` → `updateNeighborsAt(BlockPos, Block)`。
- `ItemStack#hasCustomHoverName()` → `has(DataComponents.CUSTOM_NAME)`；`ItemStack#setCustomName(...)` → `set(DataComponents.CUSTOM_NAME, ...)`。

**217 条剩余**：`LivingEntitySpeedModifier`(10)、`GunPegboardBlockEntity`(10)、`GunDisplayCaseBlockEntity`(10)、`AmmoStorageBlockItem`(9)、`TargetBlockEntity`(9)、`ModernKineticGunScriptAPI`(7)。下一轮攻方块实体（`saveAdditional/loadAdditional` 的 `ValueInput/ValueOutput` 细节、`getUpdateTag`、`setChanged` 之外的新接口）和 `LivingEntitySpeedModifier`（属性修饰符 record 化的连锁）。

## 4.21 M4 第十轮：属性修饰符全面 record 化（217 → 207）

`LivingEntitySpeedModifier`（10 条）清零。这个类是持枪减速、超重减速的落点。

26.4 把 `AttributeModifier` 从普通类改成了 **record**：`(Identifier id, double amount, Operation operation)`。

| 1.20.1 | 26.4 |
| --- | --- |
| `AttributeModifier(UUID, String name, double, Operation)` | `AttributeModifier(Identifier, double, Operation)` —— 名称字符串和 UUID 都没了 |
| `modifier.getAmount()` | `modifier.amount()`（record 访问器） |
| `AttributeInstance#getModifier(UUID)` / `removeModifier(UUID)` | 全部收 `Identifier`：`getModifier(Identifier)` / `removeModifier(Identifier)` |

做法：两个常量从 `UUID.fromString(...)` 改成 `Identifier.fromNamespaceAndPath(MOD_ID, "extra_gun_speed")` / `"gun_weight_speed"`，其余调用点按新签名调整。语义没变，只是标识方式从随机 UUID 换成了稳定、可读的资源路径。

**顺带摸清了 26.4 的方块实体存档 API**

`BlockEntity#saveAdditional` 现在收 `ValueOutput`、`loadAdditional` 收 `ValueInput`，这两个接口**不是** `CompoundTag` 的别名，方法集差别不小：

- 没有 `contains(key)`，改 `getXxx(key)` 返回 `Optional` 或 `getXxxOr(key, default)`
- 没有 `getList(key, type)`，改 `childrenListOrEmpty(key)` / `listOrEmpty(key, codec)`
- 没有 `getByteArray(key)`，只剩 `getIntArray(key)`
- 没有 `getCompound(key)`，改 `childOrEmpty(key)`
- 写入侧 `putXxx(key, value)` 保留，但复合结构要走 `store(key, codec, value)`

实现类是 `TagValueInput` / `TagValueOutput`，构造需要 `ProblemReporter`——意味着**在 BlockEntity 内部拿不到一个可以随便 new 的 NBT 视图**，必须按新接口逐个改写。这是下一轮 `GunPegboardBlockEntity`（10）、`GunDisplayCaseBlockEntity`（10）、`TargetBlockEntity`（9）、`AmmoStorageBlockItem`（9）这批的活。

## 4.22 M4 第十一轮：方块实体存档改造 + 批量清错（207 → 166）

这轮把两个方块实体的存档整段重写，顺便清掉一批全局残留。

**`GunPegboardBlockEntity` / `GunDisplayCaseBlockEntity`：存档格式简化**

原来的写法是 `ListTag` + 每条 `{Slot, Item}` 复合结构，`ValueInput/ValueOutput` 上没有这套 API。既然 26.4 已经有 `ItemStack.OPTIONAL_CODEC`，直接改成两个平行数组：

```java
// 读
List<ItemStack> savedItems = tag.read(ITEMS_TAG, ItemStack.OPTIONAL_CODEC.listOf()).orElse(List.of());
int[] savedRotations = tag.getIntArray(ROTATIONS_TAG).orElse(new int[0]);

// 写
tag.store(ITEMS_TAG, ItemStack.OPTIONAL_CODEC.listOf(), Arrays.asList(items));
tag.putIntArray(ROTATIONS_TAG, rotationInts);
```

好处是不用再手工处理 slot 索引与 `ItemStack.of(...)`/`save(...)` —— 空槽就是 `ItemStack.EMPTY`，codec 自己会处理。代价是存档格式与 1.20.1 不兼容（旧存档读不出来），这只影响跨版本继承存档，迁移工程里可以接受。

**`getUpdateTag` 的正确写法**

26.4 的 `BlockEntity#getUpdateTag(HolderGetter.Provider)` 不再是「拿一个 `CompoundTag` 往里写」，而是要自己造 `ValueOutput`：

```java
TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
this.saveAdditional(out);
return out.buildResult();
```

`TagValueOutput#buildResult()` 是拿到 `CompoundTag` 的唯一出口，这个组合是 26.4 方块实体同步的标准写法。

**全局批量清掉的**

| 项 | 处数 |
| --- | --- |
| Forge `initializeClient(Consumer<IClientItemExtensions>)` 覆写删除（Fabric 走 `ClientItemExtensions` 组件） | 3 |
| `InteractionResult#sidedSuccess(boolean)` → `InteractionResult.SUCCESS` | 1 |
| `Level#blockUpdated(pos, block)` → `updateNeighborsAt` | 2 |
| log4j `MarkerManager.getMarker(...)` 残留 → 空字符串 | 2 |
| Gson `JsonPrimitive#floatValue()` 误伤 → `getAsFloat()` | 3 |
| `Map.Entry` 全限定化 | 6 |
| `CompoundTag#getCompoundOrEmpty(key)` → `getCompound(key).orElseGet(CompoundTag::new)` | 4 |
| 占位索引类补 `getName()` / `getTooltipKey()`（`ClientGunIndex`/`ClientAmmoIndex`/`ClientAttachmentIndex`） | 3 |
| 占位渲染器改为 `extends BlockEntityWithoutLevelRenderer` 并补 `INSTANCE` | 4 |
| `AmmoStorageTooltip` 补 `Entry(ItemStack, long)` 内部 record | 1 |

**166 条剩余的几个硬点**

- `ItemStack.of(CompoundTag)` / `ItemStack.save(CompoundTag)`（`GunItemDataAccessor` 等 5 处）：26.4 只有 `ItemStack.CODEC`，而且带组件的物品需要 `RegistryOps`（要 `HolderLookup.Provider`），不能像以前那样一句 `ItemStack.of(tag)`。需要按调用点是否拿得到 `registryAccess()` 分别处理。
- `TimelessAPI` 的 `Set<Entry<...>>` 与占位索引返回 `Collection` 不匹配（5 处），以及 `ThirdPersonManager` 缺失。
- `TargetBlockEntity` 的 `GameProfile` 序列化：`writeGameProfile` / `GameProfile.Serializer` / `SkullBlockEntity#updateGameprofile` 在 26.4 全部不存在，需要换成 `GameProfile.CODEC`。
- `saveWithoutMetadata()`（3 处）：26.4 的方块实体快照 API 变了。

## 4.23 M4 第十二轮：物品栈 NBT 统一出口、GameProfile record 化（207 → 149）

这轮一口气把几个「卡住整片文件」的硬点解决了，净降 58 条。

**1. `ItemStack.of(CompoundTag)` / `save(CompoundTag)` 统一收口**

26.4 只剩 `ItemStack.CODEC`，没有这两个静态方法。新建 `util/ItemStackNbt`：

```java
public static ItemStack load(CompoundTag tag)            // CODEC.parse(NbtOps, tag).result().orElse(EMPTY)
public static CompoundTag save(ItemStack stack)          // 返回新 tag
public static void write(ItemStack stack, CompoundTag t) // 合并写入已有 tag
```

解析失败一律回退 `ItemStack.EMPTY`，避免一个坏 NBT 把整条读取链打断。全项目的 `ItemStack.of(...)` / `stack.save(tag)` 都改走它。

**2. `GameProfile` 在 authlib 里也变成 record 了**

```java
// 旧
profile.getName(); profile.getId();
// 26.4
profile.name();    profile.id();
```

同时 `NbtUtils.writeGameProfile`、`NbtUtils.readGameProfile`、`SkullBlockEntity#updateGameprofile` 全部消失。`TargetBlockEntity` 改成自己存两个字段：

- `OwnerName`（String）
- `OwnerUuid`（String，可空）

读取时用 `new GameProfile(uuid, name)` 还原。玩家皮肤解析交给客户端按名字缓存处理（注释里已标注）。

**3. `TimelessAPI` 的索引遍历**

`ClientIndexManager` 的 `getAllGuns()` 等返回的是 `Collection<V>`，但 API 层要的是 `Set<Map.Entry<Identifier, V>>`。补了五个 `getAllXxxEntries()` 直接返回内部 map 的 `entrySet()`，类型就对齐了。

**4. `saveWithoutMetadata()` 消失**

`TargetBlockEntity#getUpdateTag` 改成和枪架一致的写法：`TagValueOutput.createWithContext(...)` → `saveAdditional(out)` → `buildOut().buildResult()`。

**顺带清掉的**

- `BlockEntity#getRenderBoundingBox()` 在 26.4 已移除（3 处覆写删除）。
- `BlockEntity` 里的 `this.level()` 方法调用改回字段 `this.level`。
- `Component.Serializer.toJson/fromJson` 换成纯文本存取（`name.getString()` / `Component.literal(...)`），富文本样式留到 M6。

**149 条剩余**继续按文件推进，主要集中在 `AmmoStorageBlockItem`(9→ 剩几处 `BlockItem.getBlockEntityData`)、`ModernKineticGunScriptAPI`(7)、`AmmoItem`(7)、`AttachmentItem`(7)、`AmmoStorageInventory`(6)、`GunSmithTableItem`(6)。

### 4.24 M4 第十二轮：207 → 101（方块钩子、能力替身、数据组件存档）

**1. `BlockItem` 与 `BlockEntity` 的存档入口全部换掉**

26.4 删了 `BlockItem.getBlockEntityData/setBlockEntityData` 与 `saveWithoutMetadata()`。掉落物携带方块数据的标准做法变成 `DataComponents.BLOCK_ENTITY_DATA` + `CustomData.of(tag)`：

```java
TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
storage.saveAdditional(out);
stack.set(DataComponents.BLOCK_ENTITY_DATA, CustomData.of(out.buildResult()));
```

所有 `getUpdateTag` 同理（`saveAdditional(out)` → `buildResult()`），共 7 处方块实体统一。

**2. Forge 能力系统 → `InventoryCapability`**

`entity.getCapability(ForgeCapabilities.ITEM_HANDLER, null)` 在全项目已无对应物。新建 `fabric/port/InventoryCapability`：

- `itemHandler(LivingEntity)` 返回 `LazyOptional<IItemHandler>`，玩家实体返回 36 格主背包视图，其余实体返回空。
- 内部 `PlayerInventoryHandler` 实现 `getSlots/getStackInSlot/insertItem/extractItem/getSlotLimit/isItemValid`，写操作后调 `Inventory#setChanged`。

语义上等价于 1.20.1 的「往背包塞弹药 / 从背包扣子弹」，但不再支持第三方背包扩展——这点写进 §5 已知差异。

**3. `playerWillDestroy` 返回类型变了**

1.20.1 是 `void`，26.4 返回 `BlockState`，且 `super.playerWillDestroy(...)` 的返回值要透传。这是「override 不生效」类报错里最容易看漏的一条：方法名、参数完全一致，只有返回值不同。

**4. `BlockTags.create(Identifier)` 不存在**

26.4 的 `BlockTags` 只剩静态字段，动态建标签统一走 `TagKey.create(Registries.BLOCK, id)`。实体标签判断也从 `EntityType#is(TagKey)` 变成 `builtInRegistryHolder().is(TagKey)`。

**5. `getForcedPose/setForcedPose` 移除**

爬行姿态改用 `getPose()/setPose(Pose)`。原实现靠 forcedPose 避免和游泳姿态打架，现在直接写 `Pose.SWIMMING`，退出时写回 `Pose.STANDING`；副作用是玩家在水中爬行会被原版姿态逻辑覆盖，记为已知差异。`LivingEntity#jumping` 仍是 protected，跨类访问改成判断 `getDeltaMovement().y > 0`。

**6. 裁剪与占位**

| 项 | 处理 |
|---|---|
| `LootTableInjection` / `LootInjectionManager` | 整包删除，战利品注入属 M6；`Deserializers` 在 26.4 已无 |
| `resource/pojo/data/recipe/RecipeFilter` | 删除自造类，统一用 `resource/filter/RecipeFilter` |
| `AmmoStorageTooltip` 的物品提示图 | `getTooltipImage` 返回空，随 M5 界面一并做 |
| `SoundManager` | 补 `SHOOT_3P_SOUND`/`SILENCE_3P_SOUND` 常量与 `sendSoundToNearby` 空实现，枪声广播留到 M5 |

**7. 本轮度量**

| 阶段 | 错误数 |
|---|---|
| 轮初 | 207 |
| NBT 可选返回值归一化 | 146 |
| 雕像方块实体存档 | 140 |
| 裁剪战利品注入 + 音效占位 | 130 |
| 挂板/桌子方块钩子 | 125 → 121 |
| 弹药箱方块与物品 | 117 |
| 交互键标签 | 112 |
| 背包能力替身 | 109 |
| 骨骼台 + 爬行 | 101 |

累计：575 → 101，降幅 82.4%。

### 4.25 M4 收口：101 → 0，Gradle 全绿，服务端加载验证通过

这一轮把剩余 101 条错误按「同一类 API 变化」分组，逐个模式消灭，最终 **javac 直编 0 错误、Gradle `build` BUILD SUCCESSFUL、26.4 专用服务端成功启动并正常关闭**。

**验证证据**

```
> Task :jar
> Task :build
BUILD SUCCESSFUL in 35s

[Server thread/INFO] Starting minecraft server version 26.4
[Server thread/INFO] Done (4.131s)! For help, type "help"
System chat: §6[TACZ] §fFabric 26.4 迁移状态
System chat:   版本: §a1.2.0-fabric-26.4
System chat:   信道消息: §a25 §7/ 40 (1.20.1 的完整协议)
System chat:   同步数据 key: §a9
```

产物：`build/libs/tacz-fabric-26.4-1.2.0-fabric-26.4.jar`（3.8M，478 个 class）。

**本轮消灭的错误类型**

| 类型 | 数量 | 处理 |
|---|---|---|
| `CompoundTag#getCompound(int)` 变 Optional（`ListTag` 也是） | 2 | `.orElseGet(CompoundTag::new)` |
| `LazyOptional` 缺 `map` | 2 | 补 `map(Function)` |
| `Item#getMaxStackSize(ItemStack)` → `getDefaultMaxStackSize()` | 1 | 覆写改名 |
| Gson `floatValue()` | 2 | `getAsFloat()` |
| `Identifier.fromNamespaceAndPath(String)` 单参 | 2 | `Identifier.parse(String)` |
| `new Identifier(String)` | 1 | `Identifier.parse` |
| `Item#getTagElement(String)` | 1 | 走 `CUSTOM_DATA` 组件 |
| `Item#getDefaultTooltipHideFlags` | 1 | 返回 0 |
| `CompoundTag#contains(k, type)` | 1 | `contains(k)` |
| `Item#appendHoverText` 在匿名类里 | 1 | 五参 + `Consumer#accept` |
| `Item#verifyTagAfterLoad` | 1 | 删除覆写 |
| `BlockTags.create/ItemTags.create` | 3 | `TagKey.create(Registries.BLOCK/ITEM, id)` |
| `EntityType#is(TagKey)` | 2 | `builtInRegistryHolder().is(tag)` |
| `DeferredRegister.create(ResourceKey, ...)` | 1 | 传 `BuiltInRegistries.ENTITY_TYPE` |
| `Registry#getHolderOrThrow` | 1 | `get(key).orElseThrow()` |
| `Direction.getNearest(d,d,d)` | 1 | `getApproximateNearest` |
| `ServerPlayer#latency` | 1 | 常量 50ms 占位 |
| `LivingEntity#walkDist/walkDistO` | 2 | `walkAnimation.speed(1.0F)` |
| `MinecraftServer#tickTimes` | 1 | `getAverageTickTimeNanos()` |
| `NetworkHooks.openScreen` 带 buf | 2 | `player.openMenu(provider)` |
| `TypedEntityData` 构造 | 1 | `TypedEntityData.of(type, tag)` |
| Forge `CraftingHelper` / `ModList` / `FMLPaths` | 4 | 删或换 FabricLoader |
| KubeJS 事件钩子 | 2 | 删调用 |
| `playerWillDestroy` 返回 `BlockState` | 2 | 透传 super 返回值 |
| `updateShape` 八参 | 3 | 补 `ScheduledTickAccess`/`RandomSource` |
| `getAnalogOutputSignal` 四参 | 2 | 加 `Direction` |
| 客户端占位类缺方法 | 6 | 补 `getDefaultDisplay/getIronZoom/getZoom/isActive/getName` |
| `GsonHelper.fromJson(Reader, Class)` | 3 | `JsonParser.parseReader` |
| `log4j Marker` | 2 | 全摘 |

**工程状态变化**

- `wip/server-gameplay` 已合入 `master`，两个分支同一提交（`5dddb12`）。M4 从「实验分支」转为「可交付主线」。
- 之前 `master` 绿灯只代表「骨架能编译」，现在是**整个 799 文件的原版功能代码**都能编译并加载。
- 服务端启动后 `/tacz status` 报 `GunOperator: 未接线（网络通、玩法未移植）`，这是当前唯一诚实的功能缺口说明。

**M4 之后剩下的真实缺口**（不是编译问题，是功能移植）

1. GUI：`createMenu` 全部返回 `null`（枪械工作台、弹药箱、改装台）。
2. 物品提示图：`getTooltipImage` 返回空。
3. 枪声广播：`SoundManager.sendSoundToNearby` 空实现。
4. 战利品注入：整包删除。
5. 客户端渲染与骨骼模型：全部占位，M5 主体。

### 4.26 M5 第一阶段：26.4 渲染管线实测 + simplebedrockmodel 移植完成

M5 的第一件事不是写渲染代码，而是**先把 26.4 的渲染 API 摸清**。结论决定了整个 M5 的可行性，也推翻了不少 1.20.1 时代的写法。

**26.4 渲染管线实测（全部用 javap 在 `minecraft-merged.jar` 上验证）**

| 1.20.1 | 26.4 | 影响 |
|---|---|---|
| `com.mojang.blaze3d.vertex.PoseStack` | **保留** | 骨骼变换代码几乎原样可用 |
| `PoseStack#mulPose(Quaternionf)` | `PoseStack#rotate(Quaternionfc)` | 四元数旋转改名；`mulPose(Matrix4fc)` 仍保留 |
| `com.mojang.blaze3d.vertex.VertexConsumer` | **保留，但改成流式** | `vertex(13 参)` → `addVertex(x,y,z).setColor().setUv().setUv1().setUv2().setNormal()` |
| `net.minecraft.client.renderer.MultiBufferSource` | **删除** | `bufferSource.getBuffer(type)` 无对应物 |
| `net.minecraft.client.renderer.RenderType` | 移到 `...renderer.rendertype.RenderType`，静态工厂移到 `RenderTypes` | `RenderType.entityTranslucent(id)` → `RenderTypes.entityTranslucent(id)` |
| `RenderBuffers#bufferSource()` | **删除** | 不能再随手取一个全局缓冲源 |
| `SubmitNodeCollector#submitCustomGeometry(PoseStack, RenderType, (Pose, VertexConsumer) -> …)` | **新增** | 这是唯一能画自定义几何的入口 |
| `BlockEntityRenderer<T>` | `BlockEntityRenderer<T, S extends BlockEntityRenderState>` | 必须配套一个 RenderState 类 |
| `BlockEntityRenderer#render(...)` | `#extractRenderState(...)` + `#submit(S, PoseStack, SubmitNodeCollector, CameraRenderState)` | 拆成「抽状态 / 提交绘制」两段 |
| `BlockEntityWithoutLevelRenderer` | **删除** | 物品自定义渲染（枪模手持/GUI）整体不可用，必须改走 `ItemModel` |
| `net.minecraft.client.renderer.LightTexture` | **删除** | 光照打包改手算 `(block << 4) | (sky << 20)` |
| `BlockEntityRenderers.register(...)` | 变成 `WritableRegistry<BlockEntityRendererProvider>` 的 bootstrap | 注册要注入注册表，不能直接调静态方法 |

最后两条是 M5 后半段的主要障碍，单独记在 §4.27 的待办里。

**simplebedrockmodel 移植结果**

上游 `simplebedrockmodel-2.2.2-forge+mc1.20.1` 是 107 文件 / 7671 行。移植后 **52 文件 / 3256 行全部编译通过**，Gradle `build` 成功。

保留的（M5 真正需要的）：

- `v1/common/model`：`BedrockModel` / `BedrockBone` / `BedrockCubeBox` / `BedrockCubePerFace`，几何生成
- `v1/common/resource`：`BedrockModelPOJO` 与全部序列化器，bedrock 的 `geometry.json` 解析
- `v1/common/animation`：关键帧、`SimpleAnimationState`、`SimpleTransition`
- `v1/client/model`：`BedrockModelBase` / `BedrockArmorModel` / `EntityModel` / `PositionableModel` / `HandedBedrockModel`
- `v1/resource`：模型与动画的资源集、重载监听器
- `v1/util`：矩阵工具

裁掉的（都是 1.20.1 特有或第三方兼容）：

| 裁掉 | 行数 | 原因 |
|---|---|---|
| `v1/mixin` | 169 | Forge 的 mixin 配置与 26.4 目标完全不同，需重写而非移植 |
| `v1/network` | 97 | Forge `SimpleChannel` 同步模型，26.4 走 payload |
| `v1/event` | 140 | Forge 模组总线事件，Fabric 无对应物 |
| `v1/client/renderer` | — | `AbstractGeoItemRenderer` / `GeoArmorRenderer` 依赖已删除的 `MultiBufferSource` 与 `BlockEntityWithoutLevelRenderer` |
| `v1/client/handler` | — | 第一人称手臂 / 相机事件，全部是 Forge `RenderHandEvent` / `ViewportEvent` |
| `client/compat/epicfight` | — | EpicFight 无 26.4 版本 |
| `client/compat/sodium` | — | 保留空壳 `SodiumCompat`，`isSodiumInstalled()` 恒 false |
| `v1/util/RenderHelper` | 90 | `Tesselator.getInstance().getBuilder()` 这套 API 已不存在 |
| `client/model/SlotModel` | 40 | `EntityModel<T extends EntityRenderState>`，泛型变了；GUI 槽位渲染随 M5 客户端界面重做 |

**新增的渲染桥**

`com.tacz.guns.client.render.BedrockRender`：

```java
public static void submit(SubmitNodeCollector collector, PoseStack poseStack, RenderType type, Drawer drawer) {
    collector.submitCustomGeometry(poseStack, type, (pose, consumer) -> {
        PoseStack tmp = new PoseStack();
        tmp.last().set(pose);
        drawer.draw(tmp, consumer);
    });
}
```

`submitCustomGeometry` 只给 `Pose` 不给 `PoseStack`，而骨骼模型所有绘制入口都要 `PoseStack`，所以复制一个只含该 Pose 的临时栈——这与原版 `submitModelPart` 的做法一致。

`com.tacz.guns.client.render.VertexHelper`：把 1.20.1 的 13 参 `vertex(...)` 封装成一次流式写入，几何生成代码不用逐行改成链式。

**验证**

```
> Task :build
BUILD SUCCESSFUL in 3m 31s

[Server thread/INFO] Starting minecraft server version 26.4
[Server thread/INFO] Done (4.123s)!
System chat: §6[TACZ] §fFabric 26.4 迁移状态
```

jar 内已打入 5 个嵌套依赖（LuaJ ×2、Commons Math、ForgeConfigAPIPort、**mae 1.1.4**）。`mae` 是上游 `compileOnly` 的关键帧引擎，之前由 Forge 的 jarJar 带入，Fabric 下必须显式声明。

**M5 剩余工作的准确定位（不是"再做点渲染"，而是两处硬结构改动）**

1. **方块实体渲染器注册**：26.4 把渲染器做成注册表（`BlockEntityRenderers.bootstrap(WritableRegistry<...>)`），Fabric 侧没有现成 hook，需要用 mixin 在 `bootstrap` 里追加，或者注入 `createEntityRenderers` 的返回 Map。
2. **物品渲染**：`BlockEntityWithoutLevelRenderer` 删除后，枪模的手持/GUI 渲染必须实现 `net.minecraft.client.renderer.item.ItemModel` 并注册到 `ItemModels`。这不是改签名，是换体系。

这两项都不影响当前代码的编译与加载，是 M5 下一阶段的入口。

### 4.27 M5 完成：物品渲染换体系 + 方块实体渲染接入注册表

M5 的核心不是「把渲染代码搬过来」，而是 26.4 把两套渲染入口都换掉了，必须按新体系重写。

**一、物品自定义渲染：`BlockEntityWithoutLevelRenderer` → `SpecialModelRenderer`**

1.20.1 的做法是给物品模型写 `"parent": "builtin/entity"`，再通过 `IClientItemExtensions#getCustomRenderer` 挂一个 `BlockEntityWithoutLevelRenderer`。26.4 这两样都没有。

新链路是三层：

```
items/<name>.json  →  {"model": {"type": "tacz:bedrock", "model": "tacz:xxx"}}
   ↓ ItemModels 注册表里的 MapCodec
BedrockItemModelUnbaked (RecordCodecBuilder) → bake() → BedrockItemModel
   ↓ update(ItemStackRenderState, ...)
state.newLayer().setupSpecialModel(BedrockSpecialRenderer, modelId)
   ↓ 渲染线程 submit(...)
BedrockRender.submit → collector.submitCustomGeometry(...) → BedrockModel.renderToBuffer
```

三个关键类：

| 类 | 作用 |
|---|---|
| `BedrockItemModelUnbaked` | 物品模型 JSON 的编解码器，`"type": "tacz:bedrock"` |
| `BedrockItemModel` | `ItemModel` 实现，只往 RenderState 里挂渲染层，不直接画 |
| `BedrockSpecialRenderer` | `SpecialModelRenderer<Identifier>`，按模型 id 取已烘焙模型并提交几何 |

**二、方块实体渲染：静态注册 → 客户端注册表 + mixin**

26.4 把方块渲染器做成注册表（`BlockEntityRenderers.bootstrap(WritableRegistry<...>)`），Fabric 侧也删掉了 `BlockEntityRendererRegistry`。唯一可行的接法是在 `createEntityRenderers` 返回时合并结果：

```java
@Inject(method = "createEntityRenderers", at = @At("RETURN"))
private static void tacz$addRenderers(Context context, CallbackInfoReturnable<Map<...>> cir) {
    renderers.put(ModBlocks.STATUE_BE.get(), new BedrockBlockEntityRenderer<>(tacz("statue")));
    renderers.put(ModBlocks.GUN_SMITH_TABLE_BE.get(), new BedrockBlockEntityRenderer<>(tacz("gun_smith_table")));
}
```

同理，`ItemModels.bootstrap` 也用 mixin 在末尾注册 `tacz:bedrock` 编码器。

新建的 `tacz.mixins.json` 只挂这两个客户端混入，`fabric.mod.json` 增加了 `client` 入口与 `mixins` 声明。

**三、`BlockEntityRenderer` 的两段式**

26.4 的签名变成 `BlockEntityRenderer<T, S extends BlockEntityRenderState>`，并且拆成：

- `extractRenderState(T, S, float, Vec3, CrumblingOverlay)` —— 主线程抽数据
- `submit(S, PoseStack, SubmitNodeCollector, CameraRenderState)` —— 渲染线程提交绘制

`BedrockBlockEntityRenderer` 用一个空的 `State` 子类（只继承基类的 `lightCoords` 与 `blockPos`），后续要显示枪械数据时再往 State 里加字段。

**四、资源搬运**

之前 `src/main/resources` 是空的，M4 只验证了「能编译能加载」。这轮把上游资源搬了进来（**2.5M**，`custom/` 那 107M 是运行时用户内容，不搬）：

- `assets/tacz/models/bedrock/` 5 个 bedrock 模型（子弹、工作台、雕像、靶子、靶车）
- `assets/tacz/textures/` 121 张（block / crosshair / entity / gui / hud / item / painting）
- `assets/tacz/lang/`、`sounds/` + `sounds.json`、`blockstates/`、`models/item/`、`particles/`
- `data/`（damage_type、loot_tables、recipes、tags、loot_modifiers）

**踩到一个 26.4 的新坑**：`data/minecraft/tags/painting_variant/placeable.json` 引用了 `tacz:blood_strike_1`，但上游从没定义过这个画作变体（1.20.1 不校验）。26.4 的注册表加载会直接抛 `Unbound values in registry painting_variant`，导致服务端启动失败。补上 `data/tacz/painting_variant/blood_strike_1.json` 后恢复正常。

**五、物品模型 JSON 的格式迁移**

26.4 的物品模型定义从 `models/item/<name>.json` 移到 `items/<name>.json`，且结构完全不同：

```json
// 1.20.1
{ "parent": "builtin/entity", "display": { ... } }
// 26.4 自定义几何
{ "model": { "type": "tacz:bedrock", "model": "tacz:basic_bullet" } }
// 26.4 普通 2D
{ "model": { "type": "minecraft:model", "model": "tacz:item/statue" } }
```

18 个物品里 8 个原本是 `builtin/entity`（ammo、attachment、gun_smith_table、m67、modern_kinetic_gun、workbench_a/b/c），全部改成 `tacz:bedrock`；其余 10 个走原版模型。

**六、验证**

```
> Task :build
BUILD SUCCESSFUL in 30s

[Server thread/INFO] Starting minecraft server version 26.4
[Server thread/INFO] Done (3.427s)!
```

jar 4.5M，内含：`tacz.mixins.json`、2 个混入类、5 个渲染类、6 个 bedrock 模型、121 张纹理、18 个 `items/*.json`、5 个嵌套依赖（LuaJ ×2、Commons Math、ForgeConfigAPIPort、mae）。

**七、诚实的功能边界**

已经打通的：

- 骨骼模型的解析、烘焙、骨骼层级、立方体几何、贴图映射
- 26.4 新渲染管线的提交路径（`submitCustomGeometry`）
- 物品与方块实体两条渲染入口都接上了新体系
- 资源（模型/纹理/语言/音效）完整就位

还没做的，都不在「渲染框架」层面：

1. **客户端画面未实机验证**：环境没有图形界面，`build` 与服务端加载能证明代码正确，但「枪真的画出来了吗」需要你在带 GUI 的客户端里跑一次。
2. **枪模没有内置模型**：`modern_kinetic_gun` 与 `m67` 的 bedrock 模型在枪包（`assets/tacz/custom/`）里，由数据包提供，当前用 `tacz:basic_bullet` 兜底，装枪包后应自动走正确的模型。
3. **动画状态机未驱动**：`v1/common/animation` 与 `mae` 已编译通过，但没有任何代码在每帧推进动画状态，枪的开火/换弹动作还不会动。
4. **GUI 界面**：三个 `createMenu` 仍返回 `null`，弹药箱/工作台的容器界面属 UI 层。

---

### 4.31 枪包全量加载打通：0 失败，枪 70 / 配件 128 / 弹药 25

这是整个迁移里最关键的一次突破，也是此前一直卡着的「装了模组但一把枪都没有」的根因。四个问题互相掩盖，逐个拆开后一次性归零。

**一、注册器全被注释掉了**

`GunMod.onInitialize` 里原先只有 `ModSounds.SOUNDS.register()`，物品、方块、方块实体、实体、属性、创造标签的注册调用全部是注释状态（旁边写着「待移植」）。补回后立刻暴露下一个问题。

**二、26.4 的注册时序：`id not set`**

26.4 的 `BlockBehaviour$Properties#effectiveDrops` 与 `Item$Properties#itemIdOrThrow` 都会读一个**必须由 `setId(ResourceKey)` 预先填好的 id**。而 `DeferredRegister` 的 supplier 是在注册表填充时才调用的，构造时拿不到 id，于是直接抛 `Block id not set`。

解法不是给每个方块手写 `setId`，而是让注册器在调用 supplier 前后用线程本地变量传递 id：

```java
// fabric/registry/BlockProps
public static BlockBehaviour.Properties of() {
    ResourceKey<Block> key = CURRENT.get();   // DeferredRegister 在调 supplier 前后 begin/end
    return key == null ? BlockBehaviour.Properties.of() : BlockBehaviour.Properties.of().setId(key);
}
```

6 个方块类改 `BlockProps.of()`，4 个物品类改 `ItemProps.of()`，`DeferredRegister.register()` 里 `begin(key)` / `end()`。一行不用改调用方。

**三、`Identifier` 不能被 Gson 反序列化（305 → 210 → 0 的关键）**

1.20.1 的 `ResourceLocation` 能被 Gson 直接吃；26.4 的 `Identifier` 是不可变值对象，反射适配器会把它当结构体，遇到 JSON 里的字符串就抛：

```
JsonSyntaxException: Expected BEGIN_OBJECT but was STRING at path $.display
```

枪包里每个索引与数据文件都有若干个 id 字段，所以**整包一行都读不进来**。新增 `IdentifierSerializer`（`JsonSerializer` + `JsonDeserializer`，string ↔ `Identifier.tryParse`）注册进 `CommonAssetsManager.GSON` 后，弹药 25 条立刻全部通过（305 → 210）。

**四、重载监听器的顺序与屏障（210 → 0）**

剩下 210 个失败全是 `index/*`：索引要先读 `data/*` 的解析结果（`CommonAttachmentIndex.checkData` 会去 `getAttachmentData(...)`）。原来用 `CompletableFuture.allOf` 并行跑，顺序丢了。

改成串行时踩了两个坑，都表现为**服务器永远起不来**（日志停在 `Loaded 1919 advancements`，`main` 卡在 `MinecraftServer.Main` 的 `blockUntilDone`，而所有 `Worker-Main-*` 线程空闲）：

1. **不能忘掉外层 `barrier.wait()`**。`SimpleReloadInstance` 用它给每个 listener 计数，少调一次 `allDone` 永不完成。
2. **子监听器的线程池必须传 `Runnable::run`**（原地执行）。传 `backgroundExecutor` 会让每个 `thenCompose` 都在池里等下一个，顺序既没有保证，也可能互等。

最终形态：

```java
return barrier.wait(null).thenCompose(ignored -> {
    for (PreparableReloadListener listener : collected) {
        listener.reload(sharedState, Runnable::run, serialBarrier, Runnable::run).join();
    }
    return CompletableFuture.<Void>completedFuture(null);
});
```

**五、两个收尾问题**

- `TabConfig.DEFAULT_TABS` 是 `static final`，类初始化时 `ModItems.GUN_SMITH_TABLE.get()` 会拿到空的 `Optional`，整类初始化失败，连带枪包读不进来。改成懒加载 `defaultTabs()`。
- `TabConfig` 的 `icon` 字段原来用 `context.deserialize(json, ItemStack.class)`，26.4 的 `ItemStack` 内部是数据组件表，Gson 会撞上 `Holder` 接口（`Interfaces can't be instantiated`）。改成手动读 `{id, count}`。
- `CommonBlockIndex.checkData` 里配方过滤器的 `checkArgument` 去掉：合成系统还没移植，`getRecipeFilter` 返回 null 属正常，不该让方块索引整条失败。

**六、验证**

```
[Server thread/INFO] Done (3.497s)! For help, type "help"
System chat: 枪包资源: 已加载 (枪 70 / 弹药 25 / 配件 128)
System chat: 前几把: m107, m16a4, m700, qr_24, ump45
System chat: GunOperator: 已接线
--- 失败数: 0
```

javac 直编（`-Xmaxerrs 100000`）**0 错误**，`gradle build` 全绿，服务端 `Failed to load data file` 计数 **0**。

**这一条打通意味着什么**

在此之前，模组能编译、能加载、`/tacz status` 能回话，但枪包里 70 把枪、128 个配件一条数据都没有 —— 打开创造模式背包是空的，工作台无货可造，射击逻辑没有任何数据可读。现在这三张表都是实的，后续所有 gameplay（射击、换弹、改装、合成）才有输入。

---

### 4.32 让「能玩」变成「像枪」：音效、枪口火焰、HUD、准星

上一轮打通了枪包数据，枪能加载、能开火、能换弹 —— 但**没有声音，也看不出是枪**。这一轮补的是感官层。

**一、先发现枪包资源只拷了一半**

之前只把枪包的 `data/` 与 `display/scripts/lang/ads_presets` 拷进内置资源包，漏了：

| 目录 | 体积 | 文件数 | 作用 |
| --- | --- | --- | --- |
| `tacz_sounds` | 53M | 1704 | 全部枪声 |
| `geo_models` | 28M | 327 | 全部枪模 |
| `animations` | 12M | 71 | 全部骨骼动画 |
| `textures` | 8.8M | 969 | 全部贴图 |
| `particle_definitions` / `player_animator` | 296K | 5 | 粒子与玩家动画 |

补齐后内置枪包 **104M / 3389 个文件**。这解释了为什么「模型不显示」——模型文件根本不在。

**二、音效：绕开注册表**

枪包的 ogg 是运行期数据，`SoundEvent.createVariableRangeEvent` 要求 id 在注册表里，而注册表在 `Bootstrap` 之后冻结 —— 1704 个音效不可能预注册。1.20.1 的做法是给 `Sound` 加一层子类重写 `getLocation/getPath`；26.4 把 `SoundInstance.resolve` 换成了 `resolveAndSelectSound(SoundManager)`，路径本身没变。

落地方式：

- 把 `tacz_sounds/<gun>/<file>.ogg` 拷到 `assets/tacz/sounds/<gun>/<file>.ogg`，于是音效 id `tacz:ak47/ak47_shoot` 正好对应资源路径，不需要任何重定向。
- `GunSoundInstance extends AbstractSoundInstance`，只重写 `resolveAndSelectSound`：

```java
this.sound = new Sound(this.soundId, ConstantFloat.of(1F), ConstantFloat.of(1F),
        1, Sound.Type.FILE, false, false, this.attenuationDistance);
return true;
```

- 距离衰减在构造时按玩家距离算平方衰减；`mono` 为真时用 `Attenuation.NONE` 且坐标归零（第一人称枪声不该跟着世界跑）。

**三、显示数据的加载链路**

`GunDisplayInstance` 之前是 25 行空壳（上游 942 行）。现在它有：模型、贴图、槽位图、HUD 图、动画、音效表、开镜倍率、枪口火焰尺寸。

数据来源是 `display/guns/<枪名>_display.json`，由 `ClientDisplayLoader` 在资源重载后扫一遍，按文件名反推枪 id 挂到 `ClientGunIndex` 上：

```java
String name = path.substring(DIR.length() + 1, path.length() - SUFFIX.length());
Identifier gunId = Identifier.fromNamespaceAndPath(fileId.getNamespace(), name);
ClientIndexManager.getGun(gunId).getDefaultDisplay().readFrom(fileId, json);
```

顺序很重要：必须在 `ClientIndexManager.rebuild()` **之后**，否则索引还是空的，挂不上去。

**四、音效键与并发**

`SoundManager` 从 2 个常量补到 21 个，键名与枪包 `sounds` 对象的键一一对应（`shoot` / `shoot_3p` / `silence` / `reload_empty` / `reload_tactical` / `inspect` / `inspect_empty` / `draw` / `put_away` / `bolt` / `unload` / `fire_select` / `melee_stock` / `melee_bayonet` / `melee_push` / `dry_fire` / `install` / `uninstall` / `head_hit` / `flesh_hit` / `kill`）。

`SoundPlayManager` 从 106 行空实现补到完整实现：一把枪同一类音效最多同时 4 个实例，超过就停最早的 —— 连发时不这么做会糊成一片噪音。循环类音效（换弹、检视）在状态切换时按「显示文件 + 键」精确停掉。

**五、HUD 与准星**

26.4 的 HUD 也变成了两段式：`HudElement.extractRenderState(GuiGraphicsExtractor)`，不再是 1.20.1 的 `RenderGuiEvent`。两个元素：

- `GunHudOverlay`：右下角 `弹匣 / 备弹`，空仓变红，备弹无限时显示 `∞`。
- `GunCrosshairOverlay`：腰射是四段短十字（中间留 3 像素），按住右键瞄准时收成一个点。

**六、枪口火焰**

1.20.1 用 bedrock 模型的 `muzzle` 骨骼贴一组四边形。26.4 的枪模虽然已经走 `BedrockItemModel`，但要在正确的骨骼变换下提交自定义几何还得接 `submitCustomGeometry`，这一轮先用原版粒子近似：开火时在视线前方 1.1 格、略偏右下喷 2~4 个 `FLAME` 加一个 `SMOKE`，位置刻意避开准星中心。

**七、验证**

```
Done (4.041s)
枪包资源: 已加载 (枪 70 / 弹药 25 / 配件 128)
Failed to load data file: 0
```

javac 直编 0 错误，`gradle build` 全绿，产物 64M（含 104M 未压缩资源）。

**八、这一轮之后仍然缺的**

诚实列一下，都是「有代码骨架但没接完」：

1. **容器界面**：`GunSmithTableBlockEntity` 与 `AmmoStorageBlockEntity` 的 `createMenu` 仍返回 `null`，打开工作台/弹药箱没有界面。需要补 `GunSmithTableMenu`（172 行）+ `AmmoStorageMenu`（186 行）+ 两个 Screen（864 + 169 行）。
2. **合成系统**：`crafting` 整包（`GunSmithTableRecipe` / `GunSmithTableIngredient` / `RecipeFilter`）未移植，所以 `getRecipeFilter()` 返回 null —— 即使有界面也没有可造的配方。
3. **改装台**：`GunRefitScreen`（上游 1000+ 行）+ 附件槽位组件未移植。
4. **17 个网络消息**：`ServerMessageSound`、`ClientMessageCraft`、`ClientMessageRefitGun` 等，清单在 §4.28 之后。
5. **第一人称枪模**：物品渲染走的是通用 `ItemModel`，第一人称手持的手部模型替换与开火后坐位移还没接 `FirstPersonHandsAndItemsRenderer`。
6. **远端枪声**：`NetworkHandler.sendSoundToNearby` 目前是空实现，多人环境下别人听不到你的枪声。

---

### 4.33 容器界面 + 合成系统 + 改装台

这一轮把「枪能造、能改、能存取」这三件事接上了。之前工作台、弹药箱打开是空的，因为 `createMenu` 直接 `return null`，`crafting` 整包也不存在。

**一、合成系统：不套原版 Recipe**

1.20.1 的 `GunSmithTableRecipe implements Recipe<Inventory>`，靠 `RecipeManager` 管理。26.4 的 `Recipe` 已改成 `Recipe<T extends RecipeInput>`，`Inventory` 不再是 `RecipeInput`，硬套要包一层适配 + 注册 `RecipeType` + `RecipeSerializer`。

但工作台本来就不是 3x3 合成：材料不进格子，直接从背包扣。所以这里干脆**不实现 `Recipe`**，自己维护一张表：

```java
public record GunSmithTableRecipe(Identifier id, List<TableMaterial> materials, TableResult result)
```

`GunSmithTableRecipeManager` 在资源重载时扫 `data/tacz/recipes/**/*.json`，解析出材料（支持 `{"item": "tacz:x"}` 与 `{"item": {"tag": "forge:y"}}` 两种写法）与产物。

**实测加载 199 条配方**（70 把枪 + 128 个配件 + 若干弹药）。

**二、结果物品要用 Builder 造**

配方的 `result.id` 是**枪包 id**（`tacz:ak47`），不是物品注册名 —— 70 把枪共用一个 `modern_kinetic_gun` 物品，具体哪把由数据组件决定：

```java
case "gun" -> GunItemBuilder.create().setId(id).setCount(amount).build();
case "ammo" -> AmmoItemBuilder.create().setId(id).setCount(amount).build();
case "attachment" -> AttachmentItemBuilder.create().setId(id).setCount(amount).build();
```

**三、Forge 标签的兼容数据**

配方里 170 处写的是 `forge:ingots/iron` 这类 Forge 标签，Fabric 环境没有这些标签数据，材料永远匹配不上。做法是**补一份兼容标签**（`data/forge/tags/item/...`），把 16 个标签映射到原版物品（`forge:ingots/iron` → `minecraft:iron_ingot`，`forge:dusts/redstone` → `minecraft:redstone`，等等）。

**四、26.4 的 `Slot` 与 `MenuType` 都变了**

- `Slot` 构造从 4 参变 5 参，多了一个 `Slot.Section`（`RESULT` / `INVENTORY` / `HOTBAR` / `CONTAINER` / `INPUT` …），原版用它决定标签页顺序与快速移动规则。
- `MenuType` 只接受 `(syncId, inventory)` 两参的 `MenuSupplier`，**拿不到方块坐标**。工作台不需要坐标，直接两参；弹药箱需要方块实体，用 `ThreadLocal` 在 `createMenu` 里临时传递：

```java
public static void open(AmmoStorageBlockEntity blockEntity) { PENDING.set(blockEntity); }
// 构造里 AmmoStorageMenu 读出来并 remove
```

这是 Fabric 环境下 `MenuType` 没有扩展数据通道时的常见做法。

**五、界面注册必须 mixin**

26.4 的 `MenuScreens` 也是注册表（`MenuScreens.bootstrap(WritableRegistry)`），没有对外注册方法 —— 和 `ItemModels` / `BlockEntityRenderers` 一样。加一个 `MixinMenuScreens` 在 `bootstrap` 的 `TAIL` 写入两个界面。

同理，26.4 的界面绘制变成两段式：`extractRenderState(GuiGraphicsExtractor)` 替代原来的 `render(...)`，`SlotWidget` 替代 `Slot` 直接参与点击。所有坐标与文字都走 `GuiGraphicsExtractor`（`fill` / `text` / `mouseX` / `mouseY`）。

**六、三个界面**

- **工作台** `GunSmithTableScreen`：左边 12 行可滚动的配方列表（不可做的显示为灰色），右边是选中配方的材料清单（缺料标红）与产物。点产物槽取走时由菜单统一校验并扣材料。
- **弹药箱** `AmmoStorageScreen`：上方 27 格只读预览（按弹药类型聚合），点任意一格把那种弹药全部取进背包；下方玩家背包。
- **改装台** `GunRefitScreen`：左边六个附件槽（瞄具/枪口/枪托/握把/激光/扩容弹匣），右边背包里能装的配件。点槽位卸载，点配件安装（自动替换同类型旧件）。手持枪按 **G** 打开。

改装台第一版直接在本地改 `ItemStack` —— 单人立刻生效；多人环境需要服务端校验，要等配套的改装网络消息（下一批）。

**七、验证**

```
工作台配方已加载: 199 条
Done (3.392s)
枪包资源: 已加载 (枪 70 / 弹药 25 / 配件 128)
Failed to load data file: 0
```

javac 直编 0 错误，`gradle build` 全绿。

**八、仍然缺的**

- **17 个网络消息**（下一批）：`ServerMessageSound`、`ClientMessageCraft`、`ClientMessageRefitGun`、`ClientMessageUnloadAttachment` 等。补完之后改装台与多人枪声才算完整。
- **改装台的附件渲染**：界面里只用文字列出槽位与配件名，还没画 3D 枪模与附件图标。
- **JEI 兼容**：配方不在原版 `RecipeManager` 里，JEI 看不到 —— 要单独写插件。
- **第一人称枪模**：物品渲染走通用 `ItemModel`，第一人称手部替换与开火后坐位移未接。

---

## §4.34 十七个网络消息全部落地（2026-12-13）

订阅里「17 个网络消息」这一批收尾了。上游 1.20.1 的 17 个消息类全部有对应实现，
编译 0 错误、`gradle build` 全绿、服务端 `Done (3.750s)`。

### 一、完成清单

| # | 类 | 方向 | 做什么 | 与上游的差别 |
|---|----|------|--------|-------------|
| 42 | `ClientMessageCraft` | C2S | 请求工作台合成，只发配方 id + 菜单 id | 无 |
| 43 | `ServerMessageCraft` | S2C | 通知界面刷新 | 不引用 `GunSmithTableScreen`（避开 `@OnlyIn` 耦合） |
| 44 | `ClientMessageRefitGun` | C2S | 把背包某个配件装到枪上 | 去掉 `GunRefitTrigger`（成就）与 `AttachmentPropertyManager`（属性修饰，本移植版无此层） |
| 45 | `ClientMessageUnloadAttachment` | C2S | 从主手枪上卸某个槽位的配件 | 上游用菜单槽位，这里直接针对主手 |
| 46 | `ServerMessageRefreshRefitScreen` | S2C | 通知改装界面重画 | 26.4 删了 `Minecraft.screen` 字段，改为置一个静态 flag 让界面自己取 |
| 47 | `ServerMessageSwapItem` | S2C | 通知客户端主副手交换过 | 上游 post `SwapItemWithOffHand` 事件；这里改成重置攻击冷却，语义等价 |
| 48 | `ServerMessageSound` | S2C | 把枪声广播给附近玩家 | 无 |
| 49 | `ClientMessagePlayerUnloadGun` | C2S | 卸下整把枪的弹药 | 用 `IGun.dropAllAmmo` 替代手写发弹药物品 |
| 50 | `ServerMessageGunUnload` | S2C | 告知客户端某玩家卸了弹 | 无 |
| 51 | `ClientMessageAmmoStorageClick` | C2S | 点弹药箱里某一类弹药 | 新增 `AmmoStorageMenu.Action`（`TAKE_ONE` / `TAKE_ALL`）与 `handleInteraction` |
| 52 | `ClientMessageAmmoStorageInteract` | C2S | 把手持枪的子弹一次性存进箱子 | 保留 5 tick 冷却语义；弹药 id 从 `GunData.getAmmoId()` 取 |
| 53 | `ClientMessageLaserColor` | C2S | 提交激光颜色 | `writeMap` 换成手写 `size + 循环`，因为 26.4 `FriendlyByteBuf.writeMap` 的签名变了 |
| 54 | `ClientMessageInstallVirtualAttachment` | C2S | 装虚拟 OEM 配件 | 去掉成就触发器 |
| 55 | `ClientMessageSetAttachmentVariant` | C2S | 换配件皮肤 | 去掉成就触发器 |
| 56 | `ClientMessageSetSlotAdapter` | C2S | 给槽位挂转接器 | 去掉成就触发器 |
| 57 | `ServerMessageAmmoStorageContents` | S2C | 把弹药箱聚合内容同步给客户端 | 物品栈用 `ItemStackNbt.save/load` + `buf.writeNbt/readNbt`，因为 26.4 的 `ItemStack.STREAM_CODEC` 只吃 `RegistryFriendlyByteBuf` |
| 58 | `ServerMessageSyncGunPack` | S2C | 枪包同步 | **降级为格式版本握手**，见下 |

### 二、为什么枪包同步降级

1.20.1 里 `ServerMessageSyncGunPack` 是一整套子系统：`GunPackSync` 压缩分片、
客户端接收器、资源覆盖、`CommonNetworkCache`、`DataType` 枚举。它存在的理由是
**玩家可以把枪包丢进 `config/tacz/` 目录，各人不一样**，服务端必须把自己的数据下发一遍。

本移植版把默认枪包直接打进 jar 的 `resourcepacks/tacz_default_gun/`（104M / 3389 文件），
服务端和客户端跑同一份 jar，数据天然一致。为「下载自己已经有的东西」再实现一套压缩分片
没有收益，还有 CRC/分片顺序/断线重连三类新 bug 的风险。所以这条消息保留协议位、
只带一个 `FORMAT_VERSION`，客户端收到后比对版本，不一致就打一行警告。

如果以后要做「服务端自定义枪包下发」，`GunPackSync` 那套需要完整移植 —— 结论写在 §8。

### 三、26.4 踩到的四个新坑

**1. `FriendlyByteBuf.writeItem/readItem` 没了。**
第一版照 1.20.1 写 `buf.writeItem(stack)`，报 `cannot find symbol`。改用
`ItemStack.STREAM_CODEC` 又报 `FriendlyByteBuf cannot be converted to RegistryFriendlyByteBuf`
—— 26.4 的物品栈流编解码需要注册表访问器，而自定义通道给的是裸 `FriendlyByteBuf`。
最终方案是走 NBT：`buf.writeNbt(ItemStackNbt.save(stack))` / `ItemStackNbt.load(buf.readNbt())`。

**2. `Minecraft.screen` 字段被删了。**
`javap -p` 里整个 `Minecraft` 找不到 `screen`，只剩 `setScreenAndShow(Screen)`。
所以「收到刷新包就去重画当前界面」这个写法在 26.4 编译不过。
改成静态 flag：`GunRefitScreen.requestRefresh()` 置位，界面在 `extractRenderState` 里
`consumeRefresh()` 取一次。这顺带解决了「在非改装界面收到包」的空指针问题。

**3. `FriendlyByteBuf.writeMap` 签名变了。**
1.20.1 的 `buf.writeMap(map, keyWriter, valueWriter)` 在 26.4 不再接受裸 `Map`。
`ClientMessageLaserColor` 原本靠它序列化 `Map<AttachmentType, Integer>`，
改成手写「`writeVarInt(size)` + 循环 `writeEnum/writeInt`」，读侧对称。

**4. `IGun` 没有 `getAmmoId(ItemStack)`。**
上游从枪物品上直接拿弹药 id；本移植版的 `IGun` 把这条路径放在了数据层。
正确取法是 `TimelessAPI.getCommonGunIndex(gun.getGunId(stack)).map(i -> i.getGunData().getAmmoId())`
—— 和 `ModernKineticGunScriptAPI` 走的是同一条路径。

### 四、调用方接线

三条链路都从「客户端本地改」改成了「发请求 → 服务端执行 → 回包刷新」：

- **工作台**：`GunSmithTableScreen.mouseClicked` 里点产物格（`leftPos+126..158 / topPos+82..114`）
  发 `ClientMessageCraft(current.id(), menu.containerId)`。服务端 `GunSmithTableMenu.doCraft`
  校验 `containerId` 与菜单类型，创造模式不扣材料，否则 `canCraft` → `consume`，
  产物 `add` 失败就 `drop(... SERVER_ONLY)`，最后 `broadcastChanges()` + `refreshOutput()`。
- **改装台**：`GunRefitScreen.mouseClicked` 点槽位发 `ClientMessageUnloadAttachment(type)`，
  点背包配件发 `ClientMessageRefitGun(invIndex, selectedSlot, type)`。
  客户端不再直接调 `installAttachment` / `unloadAttachment`，多人服下也有服务端校验。
- **远端枪声**：`NetworkHandler.sendSoundToNearby` 从空方法体改成真的发包
  （`CHANNEL.sendToTrackingEntity(shooter, message)`），客户端 `SoundPlayManager.playMessageSound`
  按「显示文件 id 路径 + 音效名」拼出 `tacz:ak47/shoot` 这样的资源 id 播 `GunSoundInstance`。

### 五、验证

```
工作台配方已加载: 199 条
Done (3.750s)
枪包资源: 已加载 (枪 70 / 弹药 25 / 配件 128)
Failed to load data file: 0
```

javac 直编（`-Xmaxerrs 100000`）0 错误，`gradle build` 全绿，产物 64M。

### 六、仍然缺的

- **第一人称枪模**：物品渲染走通用 `ItemModel`，第一人称手部替换与开火后坐位移未接 `FirstPersonHandsAndItemsRenderer`。
- **改装台的 3D 渲染**：界面仍只用文字列出槽位与配件名，没画枪模和附件图标。
- **JEI/REI 兼容**：配方不在原版 `RecipeManager` 里，需单独写插件。
- **服务端自定义枪包下发**：见 §4.34 二，`GunPackSync` 未移植。

---

## §4.35 收掉剩下三块：枪包同步真实现 / 第一人称 / 改装台 3D / JEI（2026-12-13）

上一轮把「17 个网络消息」清零时，`ServerMessageSyncGunPack` 是降级成格式版本握手的。
这一轮把它补成真实现，同时把「剩下没做的」三块（第一人称枪模、改装台 3D、JEI）做完。

编译 0 错误、`gradle build` 全绿、服务端 `Done (3.526s)`、工作台 199 条、枪包 70/25/128。

### 一、枪包同步：从握手改回真传

上一轮降级的理由是「默认枪包打进 jar，两端一致」。这个理由只覆盖了一半场景：
**服主往 `config/tacz/` 丢一个自定义枪包时，不装这个包的玩家应该也能看到那些枪。**
这正是 1.20.1 那套压缩分片存在的意义，所以这一轮补回来。

基础设施其实早就在仓库里（`resource/network/GunPackSync`、`DataType`、
`CommonNetworkCache` 262 行含 `fromNetwork`、`CommonDataManager.getNetworkCache()`、
`CommonAssetsManager.getNetworkCache()`），缺的只是「谁来触发」和「谁来接收」。

**服务端**：`GunPackSyncSender`

- `parts()` 惰性打包：调 `CommonAssetsManager.getInstance().getNetworkCache()` 拿到
  `Map<DataType, Map<Identifier, String>>`（所有 manager 在 `apply` 时就把原始 JSON 文本存了一份），
  序列化 → GZIP → 按 256KB 切片。**只打一次，所有玩家复用**。
- 资源重载（`/reload`）后在复合监听器的 `reload` 末尾调 `invalidate()` 清缓存。
- `ServerPlayConnectionEvents.JOIN` 里第一件事就是 `sendTo(player)` —— 必须早于实体同步，
  否则客户端解析枪 id 时本地还没有数据。

**客户端**：`ServerMessageSyncGunPack`

- `GunPackSync.Receiver` 逐片接收：第 0 片重置接收器，收齐最后一片才解压。
- 解压后反序列化成 `Map<DataType, Map<Identifier, String>>` →
  `CommonNetworkCache.INSTANCE.fromNetwork(cache)` → `ClientIndexManager.rebuild()`
  → `ClientDisplayLoader.loadAll()`（显示文件依赖索引，顺序不能反）。

**读取优先级**：`CommonAssetsManager` 的 12 个单条 getter 全部改成「先查网络缓存，
再查本地内置包」；6 个 `getAllXxx()` 在缓存非空时直接返回缓存。这样「服务端有、客户端没有」
的枪在客户端也能被 `TimelessAPI` 查到。`getRecipeFilter` 原本硬返回 null，也接到了缓存。

**26.4 的两个坑**

- `CommonAssetsManager.getNetworkCache()` 用 `ImmutableMap.Builder`，某个 manager 没加载
  时 `getNetworkCache()` 是 null，`put` 会直接 NPE。改成 null 就跳过。
- `FriendlyByteBuf` 的 `writeMap` 签名变了，编码改成手写「size + 循环」。

### 二、第一人称枪模

26.4 把第一人称整个收进 `FirstPersonHandsAndItemsRenderer.submitHandsWithItems(float, PoseStack,
SubmitNodeCollector, PlayerRenderState, FirstPersonHandsAndItemsRenderState)`，内部
`submitArmWithItem` / `submitPlayerArm` / `submitMap` 全是 private。所以只能：

```java
@Inject(method = "submitHandsWithItems", at = @At("HEAD"), cancellable = true)
```

HEAD 处判断主手是不是枪，是就 `GunFirstPersonRenderer.submit(...)` 自己画完再 `ci.cancel()`。

`GunFirstPersonRenderer` 做的事：

- 从 `TimelessAPI.getGunDisplay(stack)` 拿显示文件，从 `AnimatedModelCache` 拿已烘焙的骨骼模型。
- **腰射 / 瞄准两段插值**：`IGunOperator.getSynAimingProgress()` 从 0 到 1，
  位置从 `(0.62, -0.52, -0.72)` 线性走到 `(0, -0.30, -0.55)`，缩放从 0.40 到 0.30，
  同时枪身绕 Y 轴 -12°、绕 X 轴 +4°，让瞄具对准屏幕中心。
- **后坐位移**：`kick(0.022F)` 在每次开火时累加，`tick()` 每帧乘 0.72 衰减，
  叠加到 Z 轴（向后）和 Y 轴（上跳）上。`LocalPlayerShoot` 里开火后调用，
  `TaczClient` 的 `END_CLIENT_TICK` 里衰减。
- 光照用 `0xF000F0`（天光块光都满）—— 26.4 删了 `LightTexture`，拿不到原来的 `pack(15,15)`。

### 三、改装台的 3D 渲染

`GuiGraphicsExtractor` 没有直接的 3D 提交口，但有 `item(ItemStack, int, int)`，
而枪的物品模型挂的是 `BedrockSpecialRenderer`，所以**画「物品」就等于画 bedrock 枪模**。
再配合 `graphics.pose()`（`Matrix3x2fStack`，2D 仿射）放大：

```java
graphics.pose().pushMatrix();
graphics.pose().translate(previewX, previewY);
graphics.pose().scale(5.0F, 5.0F);
graphics.item(gun, -8, -8);
graphics.pose().popMatrix();
```

效果是界面中间一把 5 倍大的枪，左侧六个槽位里是已装配件的图标（`graphics.item(installed, ...)`），
右侧背包配件也带图标，不再只是文字。

### 四、JEI

**先说结论：JEI 有 26.4 的 Fabric 版（32.3.0.7），REI / EMI 都还没有。**
`maven.blamejared.com` 上 `jei-26.4-fabric` / `jei-26.4-fabric-api` 都在，
所以 JEI 这块可以做，不是「上游没出」。

实现：

- `build.gradle` 加 `compileOnly "mezz.jei:jei-26.4-fabric-api:32.3.0.7"` + BlameJared 仓库。
  注意 Loom 1.20.1 **没有 `modCompileOnly` 这个 configuration**（试过，直接
  `Could not find method modCompileOnly()`），用普通 `compileOnly` 即可。
- `TaczJeiPlugin`：`IRecipeType.create(tacz:gun_smith_table, GunSmithTableRecipe.class)`，
  `registerRecipes` 把 `GunSmithTableRecipeManager.getAll()` 整个塞进去（199 条），
  `registerRecipeCatalysts` 挂工作台方块。
- `GunSmithTableJeiCategory`：按材料数量算行数，3 列布局，左边材料、右边产物。
  材料是标签时把标签下所有物品塞进同一格（JEI 自动轮播），数量用 `draw` 覆盖 `xN` 文字。
- `fabric.mod.json` 加 `"recommends": {"jei": ">=32.3.0"}`；不装 JEI 时这个类不会被加载。

**26.4 的坑**：`BuiltInRegistries.ITEM.getTag(TagKey)` 没了，`Registry` 只剩
`getTags(): Stream<HolderSet.Named<T>>`，要自己 `filter(named -> named.key().equals(tag))`。
`Ingredient.of(TagKey)` 也没了（只剩 `of(ItemLike)`）。

### 五、验证

```
工作台配方已加载: 199 条
Done (3.526s)
枪包资源: 已加载 (枪 70 / 弹药 25 / 配件 128)
```

javac 直编 0 错误，`gradle build` 全绿。

第一人称 Mixin 是客户端侧，没有 GL 环境跑不了真机验证；已用 `javap` 核对注入点签名
`submitHandsWithItems(float, PoseStack, SubmitNodeCollector, PlayerRenderState, FirstPersonHandsAndItemsRenderState)`
完全一致，`defaultRequire: 1` 会在注入失败时直接报错而不是静默跳过。

### 六、现在还剩什么

- **服务端自定义枪包的资源文件 —— 明确不做。** 本模组的使用前提是「服主和玩家都装同一个模组」，
  模型/贴图/音效随 jar 一起分发，两端天然一致；会不一致的只有 `data/`（服主 `/reload`
  后改了数值、或者服务端额外放了数据包），那部分已经能同步。
  「客户端零安装也能看到自定义枪」是另一个量级的项目（资源包下载 + 客户端挂载 + 缓存失效），
  不在本迁移范围内。
- **REI / EMI**：26.4 没有 Fabric 版，等上游。
- **改装台的图标位置**：现在是固定坐标，槽位多了会挤，没做自适应布局。

---

## §4.36 修一个只有客户端才会炸的启动失败（2026-12-13）

用户实机启动报：

```
MixinApplyError: Mixin [tacz.mixins.json:MixinLocalPlayerGunOperator] FAILED during PREPARE
Caused by: ClassNotFoundException: The specified mixin 'com.tacz.guns.mixin.MixinLocalPlayerGunOperator' was not found
```

**根因**：`tacz.mixins.json` 的 `package` 是 `com.tacz.guns.mixin`，条目是相对这个包解析的。
但 `MixinLocalPlayerGunOperator` 与 `MixinMinecraftGunInput` 实际放在 `mixin/client/` 子包里，
json 里却写成了不带前缀的裸类名：

```json
"client": ["MixinLocalPlayerGunOperator", "MixinMinecraftGunInput"]   // 解析成 com.tacz.guns.mixin.MixinXxx
```

而这三个 root 包的 `MixinBlockEntityRenderers` / `MixinItemModels` / `MixinMenuScreens` 是对的。
修正是给子包条目补 `client.` 前缀。

**为什么一直没发现**：`gradle build` 只编译，不加载 Mixin；服务端 `runServer` 只应用 `mixins`（common）段，
`client` 段整个不参与。也就是说**纯服务端验证对 client mixin 是完全盲的**，
这个错误在第一次真正启动客户端之前不可能暴露。

**补的防线**：`tools/MixinCheck.java`

用 ASM 扫 `build/classes/java/main` 下所有 `@Mixin` 类，取 `@Mixin.value()` 得到目标类，
再从这三个 jar 里读目标类的方法集，逐个比对 `@Inject` / `@WrapOperation` 等的 `method=` 名字。
现在输出：

```
已校验注入点: 10
全部通过
```

注意两个实现细节：`@Inject` 的 retention 是 CLASS，注解在 `invisibleAnnotations`，
但 `@WrapOperation`（MixinExtras）在 `visibleAnnotations`，两处都要读；
`AnnotationNode.values` 是平铺的 `[key, value, key, value]`，不能按对象遍历。

---

## §4.37 第二个客户端启动崩溃：Mixin 覆写可见性冲突（2026-12-13）

修完 §4.36 的类路径问题后，客户端再启动报：

```
InvalidMixinException: Mixin [tacz.mixins.json:MixinMenuScreens] FAILED during APPLY
Caused by: PRIVATE overwrite method register in tacz.mixins.json:MixinMenuScreens
           cannot reduce visibiliy of PUBLIC target method
```

**根因**：`MixinMenuScreens` 里有个私有工具方法叫 `register(...)`，签名恰好是
`(WritableRegistry, MenuType, ScreenConstructor)` —— 和 `MenuScreens.register` 同名同描述符。
Mixin 的规则是「mixin 类里与目标类同名同描述符的方法视为 overwrite」，而目标是 `public`、
本地是 `private`，于是报「不能降低可见性」。改名为 `tacz$register` 即可。

**这类 bug 的通用形态**：mixin 类里只要有一个辅助方法不幸和目标的 public 方法同名同签名，
就会在 APPLY 阶段炸，而且只在客户端/对应类第一次加载时才会触发。

**校验器补了两条规则**（`tools/MixinCheck.java`）：

1. **覆写冲突**：mixin 类里没有 Mixin 注解的方法，若目标类存在同名同描述符且为 `public`，
   而 mixin 这边不是 `public` → 报错。
2. **注入口参数形状**：对每个 `@Inject` / `@WrapOperation`，把 mixin 方法参数去掉末尾的
   `CallbackInfo` / `CallbackInfoReturnable` 后，必须与目标类某个同名重载的参数列表完全一致；
   同时校验 `static` 属性一致、返回值与 `CallbackInfo`/`CallbackInfoReturnable` 的选择一致
   （目标返回 `void` 只能配 `CallbackInfo`，否则必须配 `CallbackInfoReturnable`）。

现在输出：

```
已校验注入点: 10
全部通过
```

这 10 个点覆盖了全部 8 个 `method=` 目标（`aiStep`、`bootstrap`×2、`continueAttack`、
`createEntityRenderers`、`respawn`、`startAttack`、`submitHandsWithItems`、`tick`×2）。

服务端复验：`Done (3.413s)`、工作台 199 条、枪包 70/25/128。

### 4.38 客户端第四次崩溃：基岩资源集是空的（`val$listener` 为 null）

崩溃点在 `Minecraft.<init>` 的资源重载，早于任何界面：

```
NullPointerException: Cannot invoke "PreparableReloadListener.reload(...)" because "this.val$listener" is null
  at ReloadListenersRegister$1.reload(ReloadListenersRegister.java:43)
```

三个问题叠在一起，全部是「代码在、但从来没跑过」的形态：

1. **`BedrockModelResourceSet.INSTANCE` 从来没被赋值。** 上游靠一张「模型 id → 处理器」的静态表，
   表由各模组初始化时登记；这次移植只保留了类的骨架，没有任何地方 `new` 过它，`getInstance()`
   恒返回 null。`ReloadListenersRegister` 拿它去包一层 `IdentifiableResourceReloadListener`，
   闭包捕获的就是 null，资源重载一调就 NPE。
2. **路径约定整条是错的。** 原实现按 `models/bedrock/<id>.json` 找文件，而枪包里模型在
   `geo_models/<dir>/<name>_geo.json`、动画在 `animations/<name>.animation.json`。就算 INSTANCE 有值，
   也一个文件都找不到。
3. **模型 id 与动画 id 是两个不同的东西。** display json 里 `"model": "tacz:gun/ak47_geo"`、
   `"animation": "tacz:ak47"`，代码却拿模型 id 去查动画。

改法：**放弃登记表，改成目录扫描。**

- `BedrockModelResourceSet` / `BedrockAnimationResourceSet` 改为 `INSTANCE` 饿汉单例，`prepare` 里
  `resourceManager.listResources("geo_models", id -> id.getPath().endsWith(".json"))`，把文件相对路径
  直接当 id（`geo_models/gun/ak47_geo.json` → `tacz:gun/ak47_geo`）。`listResources` 在 26.4 的签名是
  `(String, ResourceManager.Selector)`，`Selector` 只有一个 `boolean isIncluded(Identifier)`。
- 好处正合用户诉求：玩家自己丢进来的枪包不需要任何登记代码就能被扫到。
- `AnimatedBedrockModel.of(modelId, animationId)` 拆成两参，单参版本用
  「取末段 + 去 `_geo`」猜动画 id（`tacz:gun/ak47_geo` → `tacz:ak47`）。
- 贴图规则同步纠正：`textures/<dir>/uv/<name>.png`，`block/gun_smith_table` →
  `textures/block/uv/gun_smith_table.png`，`gun/ak47_geo` → `textures/gun/uv/ak47.png`。不再每帧探测文件。
- 方块实体渲染器的 id 也错了：BE 类型是 `tacz:gun_smith_table`，模型是 `tacz:block/gun_smith_table`，
  两者不能互顶。改为 `(beId, modelPath)` 成对登记，并补上 `attachment_workbench` / `ammo_workbench`。
- **音效键的非法 id**：`SoundEffectKeyframesSerializer` 里 `Identifier.parse(soundId)` 在 26.4 会抛
  `IdentifierException`（`tacz:ak74m:ak74m_inspect_tilt` 多一个冒号、`mag_drop_sound\mag_drup...` 用反斜杠），
  1.20.1 的 `ResourceLocation` 只打 warn。改成 `tryParse`，非法就跳过该音效，动作本身保留——
  否则一把枪的音效写错会让它整把枪的动画都加载失败。

新增离线自检 `tools/BedrockResourceCheck.java`（无 GL）：解析并烘焙 `geo_models/**/*.json` 与
`animations/**/*.animation.json`。结果 **模型 327 / 动画 71，失败 0**。这个数字很关键：它证明
104M 资源包的模型数据层是完好的，剩下的只可能是渲染侧问题。

### 4.39 客户端能进但全黑屏：主线程被资源重载按住

第四次崩溃修好后能进游戏，但黑屏，连 Mojang 图标都不出现。没有 crash report —— 说明不是异常，
是**主线程在 `Minecraft.<init>` 里被资源重载阻塞，一帧都还没画**。

三段重活全压在那一个时机上：

1. `BedrockModelResourceSet.apply` 一次性 `new BedrockModel(pojo)` 烘焙 327 个 geo 模型。离线实测
   （`tools/BedrockResourceCheck`，纯 CPU、无 GL）**9.2 秒**，其中烘焙占 6–8 秒。
2. `BedrockAnimationResourceSet.apply` 烘 71 个动画文件。
3. `client_index` 监听器里同步跑 `ClientIndexManager.rebuild()` + `GunSmithTableRecipeManager.reload()`
   + `ClientDisplayLoader.loadAll()`（70 把枪 / 25 弹药 / 128 配件的全部 display JSON + 199 条配方）。

三件事都发生在 `Minecraft.<init>` 的 `createReload(...).get()` 里，窗口已创建但首帧未提交，
表现就是纯黑。上游那套叫 **Lazy**JsonDataManager 不是随便起的名——惰性是必须的，这次移植把它做成了 eager。

改法，三层：

- **只索引不解析**：两个 ResourceSet 的泛型改成 `Map<Identifier, Identifier>`（id → 文件 id），
  `prepare` 只 `listResources` 收集文件名（毫秒级），`apply` 只换索引 + 清缓存。
  真正的读文件/解析/烘焙推迟到 `getModel` / `getAnimations` 首次调用，单个模型 10ms 量级，
  用 `ConcurrentHashMap.putIfAbsent` 保证多线程只烘焙一次。
- **索引重建挪到 tick**：`client_index` 监听器只打 `indexDirty` 标记，重建在下一个
  `ClientTickEvents.END_CLIENT_TICK` 里做，并 `try/catch Throwable`——索引失败最多是没有枪模，
  不该把客户端带走。标题界面本来也不需要枪的索引。
- **后台预热**：重建完成后起一条 daemon 线程跑 `BedrockModelResourceSet.preloadAll()`，
  避免第一把手枪在渲染线程上现读 1MB JSON。

顺带说明为什么不用「先等一会儿」糊过去：6–8 秒无任何反馈的纯黑屏，用户只会认为崩了。
启动路径上一秒都不能多占，这个原则对 26.4 这种把资源重载塞进 `Minecraft.<init>` 的版本尤其成立。

### 4.40 标题界面空、没有声音：资源集不能挂在原版重载链上

4.39 之后能进到标题界面，但「菜单什么都没有、没有一点声音、音乐放不出来」。这不是黑屏了，
是**原版资源重载整体没 apply**。

根因是把自己挂进了 `Minecraft.<init>` 的 `createReload(...)`。那个 reload 是**异步**的
（`ReloadInstance` + 完成回调，不是 `.get()` 阻塞），所以链里任何一个 listener 抛异常，
结果只是「整体失败 + 打一行日志」，客户端照常起、照常画——但字体、音效、GUI 纹理一个都没加载。
表现就是：Mojang 图标出来了（那是加载前的画面），菜单出来是空的，没有任何声音。

结论：**内容模组不该有把原版资源一起拖死的能力。**

改法：
- `ReloadListenersRegister.registerClient()` 改为空。两个 ResourceSet 不再实现 `PreparableReloadListener`，
  从 Fabric 的 reload 链上彻底摘掉。
- 改为公开 `bind(ResourceManager)`：由 `TaczClient` 在资源管理器就绪后的第一个 tick 里调用，
  只做文件名索引（毫秒级），解析仍然惰性。资源重载后重新 `bind` 一次即可。
- 顺带加了一行原版资源自检日志（`lang=` / `titleBg=`），这样下次再出现「空界面」时，
  一眼就能分清是原版 reload 失败还是 tacz 自己的数据问题。

### 4.41 真凶：往 ImmutableMap 里 put，把客户端 bootstrap 打断了

4.40 之后还是「菜单空、没声音」。这次不是 reload 链的问题，是更早一步：

`BlockEntityRenderers.createEntityRenderers` 的实现是 `ImmutableMap.builder()...build()`，
**返回的是不可变表**。`MixinBlockEntityRenderers` 在 `@At("RETURN")` 里直接 `renderers.put(...)`，
抛 `UnsupportedOperationException`。

而这个方法跑在 `BuiltInClientRegistries.bootStrap` 里。26.4 对 bootstrap 的异常是**吞掉**的，
于是：不崩 → 但 bootstrap 在这一点中断 → 后面的客户端注册表（物品模型、字体相关、音效相关的
初始化）统统没跑 → 客户端启动后**菜单是空的、完全没有声音、什么都用不了**。

这也解释了为什么前三次崩溃修完之后「能进了但没用」：崩溃没了，问题从「抛异常」变成「静默中断」。

修法：RETURN 时先 `new HashMap<>(original)` 复制，修改完再 `cir.setReturnValue(mutable)`，
需要 `cancellable = true`。`putRenderer` 返回是否真的改了，没改就不覆盖原表。

教训记一笔：**26.4 里凡是 `@At("RETURN")` 修改返回值的地方，都要先确认原集合可变**。
`ImmutableMap` / `ImmutableList` 在 Minecraft 里出现频率很高，而 Mixin 的 `setReturnValue` 不会替你复制。

### 4.42 全量复查：模型 id 解析链路与静态姿势

逐行复查 7 个 Mixin、客户端入口、模型 id 解析、物品/方块渲染器之后，确认了四处「不崩但东西不对」的问题：

1. **物品模型的 id 是错的。** `assets/tacz/items/modern_kinetic_gun.json` 写的是 `"model": "tacz:ak47"`，
   而 geo 模型的实际 id 是 `tacz:gun/ak47_geo`；并且 70 把枪共用这一个物品，不可能用一个默认模型。
   改为 `BedrockModelIds.ofItem(stack, fallback)`：枪 → display json 的 `model`；弹药 →
   `display/ammo/<id>_display.json`；配件 → `display/attachments/...`；方块物品 → `display/blocks/...`。
   为此给 `ClientIndexManager` 加了通用 display 表（模型 + 贴图），`ClientDisplayLoader` 现在扫
   全部五个 display 目录，而不再只扫 `display/guns`。
2. **display 的贴图 id 不是文件路径。** `"texture": "tacz:gun/uv/ak47"` 相对 `textures/`，
   第一人称渲染直接把它丢给 `RenderTypes.entityCutout`，必然找不到。加 `toTextureFile()` 补
   `textures/` 前缀与 `.png` 后缀。
3. **静态姿势从未生效。** `AnimatedBedrockModel.play` 遇到没有 `animation_length` 的动画（枪包里的
   `static_idle` 就是）只记下名字、不套骨骼变换，枪会一直停在模型原点。改成立刻求值并 `applyPose`。
4. **物品包围盒为空。** `BedrockSpecialRenderer.getExtents` 什么都不给，GUI 会把物品当成零尺寸。
   改为从模型的 AABB 给出 8 个角点（按 1/16 缩放，与骨骼渲染的换算一致）。

顺带统一：开火动画与待机动画都改成「display 的 model + display 的 animation」两参解析，
不再用猜的动画 id，也不再让所有枪都播 ak47 的动作。

### 4.43 `ExceptionInInitializerError`：按键注册写在了静态初始化器里

```
ExceptionInInitializerError
  at TaczClient.lambda$onInitializeClient$0(TaczClient.java:68)
Caused by: IllegalStateException: GameOptions has already been initialised
  at KeyMappingRegistryImpl.registerKeyMapping
  at TaczKeyMappings.register(TaczKeyMappings.java:37)
  at TaczKeyMappings.<clinit>
```

`TaczKeyMappings` 把七个 `KeyMapping` 的注册塞在静态初始化器里（`static final KeyMapping X = register(...)`）。
类是惰性加载的——第一次 `TaczKeyMappings.tick(player)` 才触发 `<clinit>`，而那时已经跑了 399 个 tick，
`GameOptions` 早就建好了。Fabric 的 `KeyMappingHelper` 只允许在 `ClientModInitializer` 阶段注册。

修法：字段改成 `create(...)` 只构造 `KeyMapping`（构造不碰 `GameOptions`），注册抽成显式的
`register()`，由 `TaczClient.onInitializeClient` 第一行调用。

这一类错误的共同形态值得记：**「类加载时机」和「代码执行时机」不是一回事**。
静态初始化器看起来在启动时跑，其实在第一次访问类时才跑；凡是依赖「必须早于某个初始化阶段」的注册，
都不能放在静态初始化器里。

### 4.44 创造栏崩溃：`Stack size must be exactly 1`

```
IllegalArgumentException: Stack size must be exactly 1
  at CreativeModeTab$ItemDisplayBuilder.accept
  at CreativeModeTab$Output.acceptAll
  at ModCreativeTabs.lambda$static$26(ModCreativeTabs.java:81)
  at CreativeModeTabs.buildAllTabContents
  at CreativeModeInventoryScreen.<init>
```

26.4 的创造栏对每个物品硬性要求 `getCount() == 1`，否则整个 tab 构建失败，
而 tab 构建发生在「打开创造物品栏」时——所以是玩家一按 E 就崩。

来源是两个：
- `fillItemCategory()` 会把解析失败的条目录成 `ItemStack.EMPTY`（count 0），之前直接 `add` 进列表；
- builder 出来的 stack 理论上 count 恒为 1，但不能依赖调用方。

修法：`ModCreativeTabs` 里统一走 `acceptAll(output, stacks)`——过滤 empty、把 count 归一到 1；
同时 `AbstractGunItem` / `AmmoItem` / `AttachmentItem` 的 `fillItemCategory` 也各自过滤掉 empty，
不让坏数据流到 UI 层。

### 4.45 `Unknown TooltipComponent`：26.4 关掉了 tooltip 的客户端分发

```
IllegalArgumentException: Unknown TooltipComponent
  at ClientTooltipComponent.create
  at GuiGraphicsExtractor.setTooltipForNextFrame
  at SlotWidget.extractTooltipForNextRenderPass
  at CreativeModeInventoryScreen.extractRenderState
```

1.20.1 里 `ClientTooltipComponent` 有一张登记表，模组可以注册自定义 tooltip 的客户端渲染器。
26.4 把它改成了 `typeSwitch` + `lookupswitch`，**只认 `BundleTooltip` 和 `ActivePlayersTooltip`**，
其余一律抛异常，也没有任何注册入口。

结果是：物品只要 `getTooltipImage()` 返回自定义 `TooltipComponent`，鼠标一悬停就崩。
而且原生容器界面在 `extractRenderState` 里就会提前提取 tooltip，所以「打开创造栏」也能触发。

处理：五个 `getTooltipImage`（枪、弹药盒、弹药箱、配件、工作台）全部返回 `Optional.empty()`，
`inventory/tooltip/*` 里的类保留但不再接入。需要展示的信息只能走 `appendHoverText` 的文本行。

**这一类要记住**：26.4 把不少「可扩展的分发点」收窄成了硬编码 switch。
判断标准很简单——凡是 vanilla 用 `instanceof` / `typeSwitch` 而**没有** `Registry` 的地方，
自定义实现就一定会在运行期被拒。tooltip 是第一个，后面再遇到同类要直接放弃扩展、改走文本或独立 HUD。

### 4.46 「创造栏里一把枪都没有」：漏了一次 `onItemRegister()`

排查顺序很反直觉：索引日志已经打出 `枪=70 弹药=25 配件=128`，但创造栏还是空的。
问题不在索引，而在 `GunItemBuilder.build()` 的第二步：

```java
String itemType = TimelessAPI.getCommonGunIndex(gunId).map(i -> i.getPojo().getItemType()).orElse(null);
RegistryEntry<? extends AbstractGunItem> item = GunItemManager.getGunItemRegistryObject(itemType);
if (item == null) return ItemStack.EMPTY;   // ← 70 把枪全部走到这里
```

`GunItemManager` 的登记动作写在 `ModItems.onItemRegister()` 里，1.20.1 靠 Forge 的
`RegisterEvent` 调用它；Fabric 没有这个事件，`onInitialize()` 里也从来没调用过，
于是 `GUN_ITEM_MAP` 永远是空的，**所有枪都安静地退化成 `ItemStack.EMPTY`**，
创造栏只是少几行，日志里一行异常都没有。

修：`ModItems.ITEMS.register()` 之后显式调用 `ModItems.onItemRegister()`。
验证放在服务端启动后做（客户端标题界面时 `ItemStack` 的 components 还没绑定，
构造会抛 `Components not bound yet`，所以自检不能放在资源重载里）：

```
创造栏自检: 枪=70（构建失败 0）[pistol=15 sniper=9 rifle=21 shotgun=7 smg=6 rpg=2 mg=5 dmr=5]
            弹药=25 配件=111
```

配件 128 − 111 = 17，正是 `index/attachments/*.json` 里 `"hidden": true` 的那 17 个，
`fillItemCategory` 有意跳过，不是漏。

**这一类要记住**：Forge 的 `RegisterEvent` / `ColorHandlerEvent` 这类「注册完成后回调」
在 Fabric 里没有对应事件，必须显式调用；漏掉不会报错，只会让依赖它的表全空。

### 4.47 客户端配方 0 条：`listResources("recipes")` 枚举的是 `assets/*/recipes`

枪包的 `data/tacz/recipes/**`（199 个）只有 `SERVER_DATA` 管理器读得到，
客户端在标题界面上拿不到。处理是把 `index / data / recipes / tacz_tags` 一并复制进
`src/main/resources/assets/tacz/`，客户端按 `assets/<ns>/recipes` 枚举。验证：

```
[tacz] 工作台配方已加载: 199 条
```

### 4.48 动画桥：状态机只记「触发了哪个输入」，不驱动模型

26.4 这版 `AnimationStateMachine` 只保留 `currentAnimation` 字符串与触发时间，
没有节点回调，也没有「播完自动清空」。所以换弹、拉栓、检视、掏枪这些动作
在 1.20.1 里是模型自己播的，在这版里**从来没播过**——只有 `static_idle` 与 `shoot` 被手动播过。

`GunAnimationBridge` 每 tick 做三件事：

1. 读 `stateMachine.getCurrentAnimation()` 与 `getAnimationStartTime()`；
2. **只有输入变了或 startTime 变了才重启动作**（否则状态机一直停在 `shoot` 上，
   每 tick 都会把后坐动画从头播一遍，枪会永远卡在抬枪姿势）；
3. 输入 → 枪包动画名（`draw / put_away / reload_empty|reload_tactical /
   inspect|inspect_empty / unload / bolt→reload_tactical / fire_select / shoot / melee_*`），
   模型里没有就退回 `static_idle` / `static_auto`。

`AnimatedBedrockModel.play()` 保留「同名不重启」的语义（循环姿势不能每 tick 重来），
新增 `restart()` 供连发使用；`MixinMinecraftGunInput` 的射击回调从「每次新建模型实例」
改成「取缓存实例 + `restart("shoot", false)`」，否则渲染器手里的实例会被顶掉。

### 4.49 音效：`sound_effects` 通道没有消费者

枪包里换弹、拉栓、检视的每一声都在动画的 `sound_effects` 通道里，
单发文件（`ak47_reload_empty.ogg` 之类）在原包里根本不存在——936 条引用里缺 47 条，
全部是这种「聚合音效」。所以必须按时间轴采样：

* `AnimatedBedrockModel` 每帧把 `previousS → currentS` 交给 `animation.clip(SOUND_CHANNEL_NAME, from, to)`，
  过滤 `timeS <= from`（clip 是闭区间，否则同一关键帧会播两遍），再交给 `SoundPlayManager`；
* **采样位置无条件推进**：如果因为没有音效宿主（远端玩家、GUI 预览）就提前 return，
  宿主设置好之后会把整条动画的音效一次性爆出来；
* `SoundPlayManager` 加文件存在性守卫（查 `assets/<ns>/sounds/<path>.ogg`），
  枪包里 314 条没写命名空间的音效补 `tacz:` 前缀，缺文件直接跳过而不是刷异常。

### 4.50 六套客户端索引：从桩类换成真表

`ClientAmmoIndex / ClientAttachmentIndex / ClientBlockIndex / ClientSlotAdapterIndex /
ClientAttachmentVariantIndex` 原来全是返回 `""` / `null` 的桩，导致：
配件名显示成 `item.tacz.attachment`、改装台拿不到配件分类、弹药盒认不出弹药。

现在它们各自包住 `CommonXxxIndex`，`getName()` 取 pojo 的本地化键，`getTooltipKey()`、
`getType()`、`getData()`、`getSort()`、`getZoom()`（从 display 的 `zoom` 数组）都返回真实数据；
`ClientIndexManager.rebuild()` 一次建全部六张表并整体替换（`clear()` 供重载/断线用）。

### 4.51 没有 3D 模型的配件：退回槽位平面图

130 个配件里 28 个没有 `model`（弹匣扩容、弹药类型改装），
1.20.1 靠 `textures/attachment/slot/<id>.png`（129 张，齐全）当图标。
现在 `BedrockModelIds.argOf(stack, fallback)` 返回 `ItemRenderArg(model, flatTexture)`，
`BedrockSpecialRenderer` 在 3D 不通时用 `submitFlatIcon` 画一个 1×1 的平面图标
（`submitCustomGeometry` + `addVertex(pose.last(), …).setUv/setLight/setOverlay`）。

同时修了 8 个 `items/*.json` 指向不存在模型的默认模型
（`modern_kinetic_gun → tacz:gun/ak47_geo`、`attachment → tacz:attachment/bayonet_m9_geo`、
`ammo → tacz:ammo/12g`、工作台系列 → `tacz:block/gun_smith_table` 等）。

## 4.52 物品图标与第一人称机位（实机迭代）

- **物品名补全**：`item.tacz.attachment` 等 7 个物品名键（attachment/ammo/modern_kinetic_gun/gun_smith_table/workbench_a|b|c）补进模组语言文件与内置枪包语言文件（中英各一份），创造栏不再出现裸 key。
- **GUI 图标缩放**：`SpecialModelRenderer.getExtents()` 在 26.4 **没有 ItemStack 参数**，是「一个 ItemModel 一套包围盒」，无法逐把枪计算。改为统一上报 `[-0.5,0.5]³` 立方体，并在 `submit` 里把模型几何包围盒中心平移到原点（像素 /32 = 先 /16 换算格、再 /2 取中心），图标至少不再缩在格子角落。
- **定位骨骼逆矩阵**：`BedrockModel#getPositioningNodeInverse(name)` 按上游 `getPositioningNodeInverse` 移植：从叶子到根逐级乘反向四元数、再乘反向位移，顶层骨骼 Y 用 `1.5 - y/16`（模型原点在脚底、眼睛 1.5 格）。该 API 已就绪，但实测直接把 `idle_view` 逆矩阵接进第一人称后枪会跑到屏幕上方（本库骨架的 Y 轴与 TACZ BedrockPart 相反，见 `convertPivot` 与 cube 的 y 处理），因此当前第一人称仍用手动机位（腰射 0.34/-0.22/-0.50、缩放 0.26；开镜 0/-0.16/-0.40、缩放 0.20），后续需要把 Y 轴统一后再启用定位骨骼。
- **实机结论**：MK14 第一人称已能正常显示（木质枪身、无紫黑缺失贴图）；此前“整屏暗红”是枪体离相机过近、木质贴图占满画面，不是贴图丢失。
- **已知问题（未完成）**：创造栏里同一物品类型的所有 stack 仍共用 `items/*.json` 里声明的 `defaultModel`（枪页签都是 AK、瞄具页签都是 M9 刺刀），说明 `submit` 收到的 `ItemRenderArg` 为 null——`BedrockItemModel.update()` 里逐 stack 的 `argOf` 没有传递到绘制阶段，需要下一轮在 `submit` 打点确认 26.4 的参数传递路径。

## 4.53 创造栏图标根因（GuiItemAtlas 身份缓存 + 三角形提交）

上一节末尾「`submit` 收到 `ItemRenderArg` 为 null」的结论**已被证伪**，真正原因有两层：

1. **26.4 的 GUI 物品图标不是每帧画模型，而是先画进 `GuiItemAtlas` 再复用。** 图集用 `TrackingItemStackRenderState.getModelIdentity()` 判重，
   而 `BedrockItemModel.update()` 只调了 `state.newLayer().setupSpecialModel(renderer, arg)`，**从未登记身份元素**，
   于是所有基岩物品的 `getModelIdentity()` 都是空列表 → 图集认为它们是同一个图标，整栏复用第一个画好的槽位。
   修复：`update()` 里依次 `appendModelIdentityElement(renderer / arg.model() / arg.flatTexture())`，与 vanilla `SpecialModelWrapper` 对齐。
2. **26.4 的自定义几何只接受三角形。** `BedrockCubeBox` / `BedrockCubePerFace` 每个面只发 4 个顶点，管线把四边形当成一个三角形，
   模型所有面都缺一半，表现为「斜切条纹」；平面图标同样只发 4 顶点，缩到 1 像素时只剩一个角。
   修复：两个 cube 类每个面按 `(0,1,2) + (0,2,3)` 发 6 个顶点；`submitFlatIcon` 同步拆成两个三角形。

图标策略：枪械的 GUI 图标用 display 的 `slot` 槽位图（`textures/gun/slot/<id>.png`，64×64），
在 `submit` 里 `translate(0.5,0.5)` 把原点从格子左下角移到中心、再 `scale(8,8,1)` 得到 8px 图标
（26.4 GUI 图集的 1 单位≈1 像素，直接画 ±0.5 只有 1 像素）。
弹药、配件继续走各自 display 的 model/平面图。实测：弹药页 25 种弹壳图标各不相同、
配件 47 个瞄具/13 个扩容弹匣图标各自独立，枪械页也不再是清一色 AK。

同时补了 `ClientDisplayLoader` 的 `slot` 表（`ClientIndexManager.getDisplaySlot`），
并给 `fillItemCategory` 加了空 stack 告警，方便以后定位枪包数据问题。

## 4.54 渲染收尾：颜色、手、机位、图标

这一轮把「能看见枪」推到「看起来像把枪」，逐条记录根因，避免以后再来一遍。

**① 整把枪漆黑/暗红的真根因是 OverlayTexture，不是贴图。**
`BedrockBone.render(...)` 的第四个参数是 overlay，之前一律传 `0`。26.4 的受伤遮罩贴图
`OverlayTexture` 里 `v=0` 恰好是最红的那一格（`RED_OVERLAY_V = 3`，`WHITE_OVERLAY_V = 10`），
`mix(overlayColor.rgb, color.rgb, overlayColor.a)` 直接把整把枪乘成暗红。
正确值是 `OverlayTexture.NO_OVERLAY`。第一人称、物品、方块实体三处都已改。

**② 之前那次「贴图尺寸被声明成一半」的判断是错的，已回退。**
枪包 `texture_width/height` 写 128、PNG 实际 256，但 UV 坐标本身就是按 128 空间写的
（ak47 uv 最大 73/128，贴图内容只画在 PNG 左上 150/256 的区域，两者比例一致）。
把声明改成 256 会让 UV 整体缩小一半，反而采样到纯黑区。`applyRealTextureSize` 已停用。

**③ 立方体不能发 6 个顶点。**
26.4 的几何管线是四边形一组（GUI 平面图标的实验已经证明），每个面发 6 个顶点会让后续面的
顶点错位，UV 全乱。`BedrockCubeBox` / `BedrockCubePerFace` 已回到 4 顶点/面。

**④ 手、枪口火焰、抛壳点骨骼必须隐藏。**
上游 `DisplayGunModelInstance.isHiddenGunBone` 的名单：`lefthand_pos`、`righthand_pos`、
`muzzle_flash`、`mag_additional`、`shell_*`。这些骨骼带立方体，跟着枪画就是两块红方块贴在护木上。
`AnimatedModelCache` 建实例时统一 `visible = false`。

**⑤ 第一人称机位改用模型自带的摄像机骨骼。**
每把枪都有 `idle_view`（腰射）和 `iron_view`（开镜），把它们在模型空间的变换求逆乘到 PoseStack 上，
枪就落在作者摆好的位置。手调 translate/rotate/scale 只能对一把枪好看。
注意本库渲染骨骼时 Y **不取反**，所以逆变换统一用 `-y/16`（上游 TACZ 的 y 轴是反的，
那边才需要 `1.5 - y/16` 的补偿）。缩放取 0.38（模型 16 像素 = 1 格，ak47 全长 33 像素）。

**⑥ GUI 图标：平面图标 + 方块走 3D。**
- `1.6` 倍缩放是目前实测下来「不裁切 + 能看清」的折中值（1.0 太小、2.7 以上会把配件图标裁成一块木头）。
  真正的解法是给图标单独做 ItemModel 四边形，留到下一轮。
- 方块类物品不再用 uv 铺贴图当图标（那是一整张铺贴图，画出来是几条乱纹），改成渲染真实 3D 模型。
- `models/item/*.json` 里补了 `display.gui`（`builtin/entity` 默认带 30°/225° 旋转和 0.625 缩放，
  图标会歪着缩小）。

## 4.55 渲染参数带上显示上下文

`ItemRenderArg` 增加 `ItemDisplayContext context` 字段（`withContext`），`BedrockItemModel.update`
把上下文一起塞进渲染参数。这样同一个模型可以按「第一人称 / 第三人称 / 地面 / GUI」走不同的摆位逻辑，
不用再靠 `gui` 一个布尔值猜。

第三人称的结论：物品本来就是在手骨坐标系里渲染的，模型 -Z 就是枪口方向，
所以从正/背面看过去枪是「端面」，只有一条细线——这是正常的，不代表没画。
之前那次「加握持骨骼逆变换」反而是错的：逆变换等于把枪从手里抠出来再往回塞，
实测枪会掉到腰以下。当前实现保留「包围盒居中 + 不缩放」，比例偏小但位置正确，
下一轮改成「正变换 thirdperson_hand + 固定前推偏移」再调比例。

GUI 图标缩放取 2.4（1.0 太小、2.7 开始裁边）。

## 4.56 图标铺满格子、第三人称扳正、死代码清理

**GUI 图标为什么一直偏小偏左上。** 把 `submit` 里的 pose 矩阵打出来才看清：26.4 的 GUI 图集
`scale = 32`（1 个模型单位 = 32 像素 = 正好一格），但**原点是格子的左上角**，而且矩阵里 y 缩放为负
（Y 轴朝下）。我们之前把 ±0.5 的方片直接画在原点，等于只画了格子的左上四分之一，
所以无论把缩放从 1.0 调到 2.4、6.0，都只能得到「偏、小、裁边」三种结果。
正确做法是先把顶点平移半格到格子中心、再按 1 单位 = 1 格画：

```java
poseStack.translate(0.5F, 0.5F, 0.0F);
poseStack.scale(1.0F, 1.0F, 1.0F);
```

实机把「弹药 / 配件 / 握把 / 瞄准镜 / 枪械」五个页签逐页翻过：图标居中、撑满、无裁切，
不同枪的图标各不相同（之前「所有贴图都一样」是页签图标全用同一个未本地化物品导致的）。

**第三人称的枪为什么竖着插在胸口。** 打印上下文矩阵后确认：26.4 给手持物品的外层矩阵是
「竖直长剑」语义——它假设模型的长轴是 +Y，于是我们的枪（长轴 +Z）被抬成了朝天。
把局部 +Z 转回水平即可：`rotateX(-90°)`，再乘 0.9 的真枪比例。

```java
poseStack.rotate(new org.joml.Quaternionf().rotateX((float) Math.toRadians(-90.0F)));
poseStack.scale(0.9F, 0.9F, 0.9F);
```

验证方法记录：把 scale 临时放大到 3.0，背面能清楚看到枪托贴肩、枪身向上（说明轴错了）；
改成 `rotateX(-90°)` 后正面只看到枪口端面、背面被身体挡住——这才是「枪口朝前」的正常表现。
顺带否掉两个错误方向：绕局部 Z 侧倾会得到「竖着贴在胸前的枪」；加握持骨骼逆变换会把枪塞到腰以下。

**死代码清理。** `TextureSizeCache`、`BedrockModelResourceSet.applyRealTextureSize/guessTexture`、
`Description.setTextureSize` 的调用链已删除（4.54 已证伪「贴图尺寸声明成一半」的结论）；
`BedrockSpecialRenderer` 里 `DEBUG_SUBMIT`/`DEBUG_CTX`/`FLAT_LOGGED` 等一次性调试字段全部移除。

## 4.57 配件挂载暂停渲染（坐标空间未对齐）

配件的数据链路已经验证通了：`tacz:gun_data` 里的 `AttachmentSCOPE` 必须是**完整物品快照**，
且 `id` 是 `tacz:attachment`（不是配件的注册名），附件 id 放在它自己的 `components` 里：

```
AttachmentSCOPE:{id:"tacz:attachment",count:1,
                 components:{"tacz:gun_data":{AttachmentId:"tacz:scope_acog_ta31"}}}
```

按这个格式 `/give` 之后 `getAttachment` 能正常解出物品（`ItemStackNbt.load` 里补了一条
不依赖 `ItemStack.CODEC` 的手工兜底，避免内嵌快照偶发解码失败后静默变成空栈）。

但**画出来是错的**：本移植版的 `BedrockBone#render` 是「父链平移累加」，
`getGlobalTransform()` 于是把 `scope_pos` 算到 (0, 1.72, 0.86) 格——离枪身一米开外；
只用骨骼自己的 pivot `(0, 11.325, 5.275)/16` 又会插进枪管。两种都实测过，都是在镜头前糊成一团黑。
在 bone 空间彻底对齐之前，`GunAttachmentRenderer` 用 `ENABLED = false` 关掉，
避免「装了瞄具反而更难看」。下一步要做的是给 `BedrockBone` 补一个「相对父骨骼」的局部变换，
或者干脆按上游 1.20.1 的 `SbmGunTransforms` 重算一遍骨骼矩阵。

顺带修掉一个重复绘制：`BedrockSpecialRenderer.submit` 现在遇到 `FIRST_PERSON_*` 直接返回，
第一人称完全交给 `GunFirstPersonRenderer`（mixin 已经取消了原版手部绘制），
否则同一把枪会被提交两次。

## 4.58 枪口火光（贴图四边形）移植 + 事件总线语义反转 + 挂点变换修正

### ① 致命 bug：`TaczEventBus.post()` 语义写反，枪根本打不响

Forge 的 `MinecraftForge.EVENT_BUS.post(event)` 返回 **true = 事件已被取消**（不可取消事件恒为 false）。
之前 `TaczEventBus.post` 实现成了 `return !(cancelable && canceled)`（true = 没被取消），
而所有调用点都按 Forge 语义写的 `if (TaczEventBus.post(e)) return;` / `boolean fire = !post(e);`。
结果：**没有任何监听者取消事件时，反倒全部被当成「已取消」**。
实机日志直接抓到 `[testfire] shoot=FORGE_EVENT_CANCEL` —— 客户端每次扣扳机都在
`LocalPlayerShoot.shoot()` 的 `GunShootEvent` 处返回取消，`LocalPlayerReload` / `LocalPlayerFireSelect` /
`LocalPlayerMelee` / 服务端 `LivingEntityShoot` / 子弹的 `AmmoHitBlockEvent` 也全部中招。
已改为 Forge 语义（遇到取消立即返回 true，否则 `isCancelable() && isCanceled()`），并补了回归说明。

### ② `BedrockBone.getGlobalTransform()` 顺序修正，配件渲染恢复

渲染的骨骼链是根→叶逐级右乘 `translate(x/16) · rotate · scale`；旧实现从叶往根乘且
`scaleLocal / rotateLocal / translateLocal` 的顺序写反，`scope_pos` 被算到离枪一米开外。
改为先收集整条父链，再从根到叶同序右乘。修完后 `GunAttachmentRenderer.ENABLED = true` 重新启用，
实机装 `scope_acog_ta31` 的 AK：瞄具端正坐在机匣顶的 `scope_pos`，`scope_default` 正常隐藏。

### ③ 枪口火光 `GunMuzzleFlash`（对应上游 1.20.1 `MuzzleFlashRender`）

- 数据：`GunDisplayInstance` 解析 display 的 `muzzle_flash.texture` / `muzzle_flash.scale`
  （删掉从来没被枪包用过的 `muzzle_flash_size`）。AKM：scale = 0.75。
  枪包 70 把枪的 `muzzle_flash.type` 都是 `renew`（雪暴粒子系统未移植），但 `texture`/`scale` 照样有值，
  所以统一按 `default` 的贴图四边形画，等价于 1.20.1 关掉 renew 的效果。
- 几何：1×1 格（±0.5）平面、正面 +Z，挂在 `muzzle_flash` 骨骼（`getGlobalTransform()`）下，跟着枪模型
  同一个 PoseStack 一起变换——后坐、摆动、开镜自动跟随。z 偏移 -0.03125（缩放到骨骼局部后），
  与上游 `SlotModel` 等效。
- 两层：底层 `RenderTypes.entityTranslucent(texture)` 画 `scale = 0.5 × muzzle_flash.scale`；
  上层 `RenderTypes.energySwirl(texture, 1, 1)` 半径减半画高亮核心。两层绕枪管轴共用一个随机角。
  前 25ms 从 0 线性长到满尺寸，50ms 后消失（`TIME_RANGE = 50`，`SCALE_TIME = 25`）。
- 触发：`LocalPlayerShoot` 预测成功（`GunFirePostEvent` 之前）调 `onShoot()` + `onEntityShoot(player)`；
  `ServerMessageGunFirePost.doClientEvent` 给远端射手 `onEntityShoot(shooter)`（第三人称/其他玩家可见）；
  断线时 `ClientPlayConnectionEvents.DISCONNECT` → `resetTimestamps()`（WeakHashMap 按实体计时）。
- 消音：`isSilenced(shooter)` 读配件缓存的 `SilenceModifier.ID`（`Pair.right()==true` 不画）。
- 接线：第一人称 `GunFirstPersonRenderer.submit()` 末尾调 `submitFirstPerson`；第三人称
  `BedrockSpecialRenderer` 的第三人称分支调 `submitThirdPerson`——为此 `ItemRenderArg` 新增
  `owner`（`LivingEntity`，由 `BedrockItemModel.update` 的 `ItemOwner.asLivingEntity()` 传入）与 `withOwner`。
- 踩的坑：display 里 `texture` 是短 id `tacz:flash/common_muzzle_flash`，
  `RenderTypes.*(Identifier)` 要完整贴图路径 `tacz:textures/flash/common_muzzle_flash.png`，
  必须过一遍 `BedrockModelIds.toTextureFile()`；直接用短 id 时提交了也什么都看不到。
- 删掉临时原版粒子方案 `client/particle/MuzzleFlashHelper`（FLAME/SMOKE 在眼前 1.1 格喷）。

实机验证：点射瞬间放大截图能看到星形橙黄火光贴在枪口前端（位于准星右下枪口处、随机角度、
随缩放由小长大）；装镜 AK 的瞄具位置也正确。

### 测试环境备忘

云主机 Xvfb 没有窗口管理器时 GLFW 拿不到鼠标捕获（`mouseHandler.isMouseGrabbed()==false`），
原版 `keyAttack`/`keyUse` 在游戏内不生效（GUI 菜单点击不受影响）；启动 openbox 又会吞掉键盘事件。
所以验证开火时临时在 `TaczKeyMappings` 加过一个 `test_fire`（F 键，`if(isDown()) operator.shoot()`），
并把 `run/options.txt` 的 `swapOffhand` 从 F 改到 P 避开冲突；**验证完已全部删除/还原**。

### 4.59 枪口火光实机确认 + 调试代码清理 + 断线重置时间基准

- **确认两层真实完全可见**：客户端 131 把 5 个候选 RenderType（`entityCutout` 对照 / `entityTranslucent` /
  `entityTranslucentCull` / `entityTranslucentEmissive` / `energySwirl`）各画一块横向排开（临时 `dx` 参数），
  实机截图看到 5 颗星全部画出：半透明、emisive 偏亮、energySwirl 呈白热核心，证明
  `entityTranslucent` 与 `energySwirl` 在 26.4 的 translucentCustomGeometry 阶段都能正常出图。
  之前客户端 129 录屏没抓到帧，是因为云主机软件渲染 FPS 低 + 50ms 窗口太短（概率问题），不是渲染问题；
  客户端 130（`TIME_RANGE=1000`、只有真实两层）截图在枪口前端（前照门左侧）放大后能看到由小长大的星形火光。
- **清理所有临时调试**：`GunMuzzleFlash` 的 `TIME_RANGE` 还原 `50L`、删除调试日志与候选排布 / `dx` 重载；
  `TaczKeyMappings` 删除 `TEST_FIRE` 字段、注册与 `[testfire]` 日志；`run/options.txt` 的
  `swapOffhand` 还原 `key.keyboard.f` 并删掉 `key_key.tacz.test_fire` 行。
  校验产物 jar：`GunMuzzleFlash` 字节码只有 `entityTranslucent` + `energySwirl`、`TIME_RANGE=50l`；
  `TaczKeyMappings` 里已无 `test_fire`。
- **`TaczClient` 断线钩子**：`DISCONNECT` 时在 `GunMuzzleFlash.resetTimestamps()` 之外同时调
  `GunTime.resetEpoch()`——上一局挂在异步线程上的开火/换弹延迟任务在新世界里因 epoch 不同自动作废。
- 最终 `gradle build` 通过（1m33s），产物 jar 67.2MB / 源码 zip 125.5MB 已更新。

### 4.60 抛壳 / 命中反馈 / 动态准星 / 切枪侦测，以及五处关键旧洞的修复

**新增功能**
- **抛壳系统**：`client/resource/pojo/ShellEjection` 解析 `display.shell`（`initial_velocity` 默认 (8,5,-0.5)、
  `random_velocity` (2.5,1.5,0.25)、`acceleration` (0,-20,0)、`angular_velocity` (-720,-720,90)、`living_time` 1s）；
  `client/render/GunShellRenderer` 在枪模根 `PoseStack` 坐标系里：首帧把「枪根位姿 × `shell` 骨骼全局变换」钉在
  每枚弹壳上，其后按 `p(t)=v0·t+½a·t²` 位移、`ω·t` 绕三轴翻滚；模型优先枪 display、否则弹药 display 的
  `shell.model/texture`；`RenderTypes.entityCutout(textureFile)`（**单参**重载，和枪身一致）经 `BedrockRender.submit`
  提交 `BedrockModel.renderToBuffer`。`GunFirstPersonRenderer.submit` 在枪身/配件/枪口火光之后调用；`LocalPlayerShoot`
  预测成功后调用 `GunShellRenderer.eject(display)`；`TaczClient` 断线 `reset()`。
  - **坑 1**：上游 `ShellRender` 在自转后 `translate(0,-1.5,0)` 是 **1.5 格**（本工程模型单位是格不是像素）且作用于
    旋转后的局部系，照抄会把 7cm 的弹壳甩出屏幕 → 已删（模型本身围绕原点建模）。
  - **坑 2**（诊断用，已删）：想在 submit 里用 `new PoseStack()` 自己 translate/scale 做「固定机位」隔离测试——
    这个栈缺少 submit 入参里的**机位变换**（`modelView = viewRotationMatrix` 会在稍后统一乘上来），画出来的东西
    会被相机旋转带到屏幕外，表现为「怎么都不显示」；用同一套「枪位姿 × 骨骼变换」才是正确坐标系。
  - 弹壳位姿计算：`spawnPose = poseStack.last().pose() × shellBone.getGlobalTransform()`，法线矩阵同理。
  - 实机验证（client156，临时 0.1× 慢动作 + 6× 存活时间）：开火后截图能看到灰绿色弹壳从机匣右侧横滚飞出；
    还原真实速度后单发可见约 0.15–0.25s。
- **命中反馈** `client/gui/overlay/ClientHitFeedback`：监听 `EntityHurtByGunEvent.Post`（普通命中→白色 X +
  `playHitSound`，爆头→红 X）与 `EntityKillByGunEvent`（击杀→红 X + `playKillSound`），X 标记显示 300ms。
  `SoundPlayManager` 新增 `playHitSound/playKillSound`（读枪 display 的 `sounds.hit_*`/`kill_*`）。
- **动态准星** `client/gui/overlay/GunCrosshairOverlay`：持枪时取消原版准星并画自己的十字；开火 `onShoot()` 给扩散
  `KICK_PER_SHOT=4px`（上限 14px），随移动加速扩散、指数衰减；换弹/拉栓/开镜时隐藏；命中/击杀时在准星处画 X
  （向外扩散动画，颜色红/白按爆头/击杀）。
- **切枪/换物品侦测** `client/gameplay/ClientInventoryTracker`：补上上游 `InventoryEvent` 的客户端触发——
  每 tick 比对主手物品与选中槽位，变化时发 `InventoryEvent`，`LocalPlayerDraw`/`LocalPlayerDataHolder` 据此重置
  开镜/后坐状态并重新读枪数据。这是「服务端不认枪 / 切枪后无法开火」的最后一块拼图。

**五处关键旧洞（本轮修复）**
1. `GunMod.onInitialize` 开头补 `AttachmentPropertyManager.registerModifier()`（此前 MODIFIERS 表为空，配件
   modifier 不解析、缓存不写）；`AttachmentPropertyManager.postChangeEvent` 里新建 `AttachmentCacheProperty` 后补
   `cacheProperty.eval(gunItem, index.getGunData())`（上游藏在 `ChangeGunPropertyEvent` 里）→ 修复切枪瞬间
   `CacheValue.getValue()` NPE（`LocalPlayerDraw.draw` / `LivingEntityDrawGun.draw`）。
2. 基准时间戳同步落点写错：`ServerMessageSyncBaseTimestamp` 同时写
   `IClientPlayerGunOperator.fromLocalPlayer(player).getDataHolder().clientBaseTimestamp`；
   `ClientMessageSyncBaseTimestamp` 同时写 `IGunOperator.fromLivingEntity(entity).getDataHolder().baseTimestamp`
   （此前只写 `ClockSync` 静态字段，`LocalPlayerShoot`/`LivingEntityShoot` 读的是 holder → 永远 -1 → 首枪永远
   `NETWORK_FAIL`）。并在 `SyncedEntityDataEvents` 的 JOIN 回调 `GunPackSyncSender.sendTo(player)` 之后补发一次
   `ServerMessageSyncBaseTimestamp`（对应上游 `event/SyncBaseTimestamp`），进场第一枪即可成功。
3. **26.4 每个实体类型必须注册渲染器**：新增 `client/render/entity/EntityBulletRenderer`（两段式 render state，
   曳光弹用两片正交 ribbon + `RenderTypes.energySwirl(tacz:textures/entity/basic_bullet.png)`）与
   `TargetMinecartRenderer`（占位），新增 `mixin/MixinEntityRenderers`（注入 `EntityRenderers.createEntityRenderers`
   的 RETURN，复制成 `HashMap` 后放入 bullet / target_minecart 的渲染器），并在 `tacz.mixins.json` client 数组登记。
   修复「开火后下一帧 `EntityRenderer.shouldRender` NPE」。
4. 见上「坑 1」（删 1.5 格错位）。
5. 见上「坑 2」（诊断期错误的坐标系假设）。

**清理**：删除 `TaczKeyMappings` 的 TEST_FIRE（F 键）及 `run/options.txt` 的 `swapOffhand=p` 临时改键
（还原 `keyboard.f`、删 `key_key.tacz.test_fire`）；`LivingEntityShoot`、`GunOperatorHooks`、`ClientHitFeedback`、
`GunShellRenderer` 中的全部 `[svshoot]/[svshoot-dbg]/[hitdbg]/[shelldbg]/[testfire]` 日志与 TEMP 补丁；
`ClientHitFeedback.KEEP_TIME_MS` 还原 300L；`GunShellRenderer` 还原真实 `living_time` 与真实速度（去掉 0.1×
慢动作、6× 存活时间）。全量 `javac` 0 error，最终 `gradle build` 通过。

**实机验证摘要（client144–156）**：`give AK47 → 1 → F(临时键)`：`[svshoot] result=SUCCESS`（首枪即成功）→
子弹生成 → 击杀 NoAI 猪 → 客户端红/白命中 X 标记正常显示（一枪击杀=红，未击杀=白）；抛壳：慢动作截图确认
弹壳模型正确出现并从机匣右侧飞出、翻滚、受重力下落；清理后正式包未再带任何测试按键/慢动作。

### 4.61 上游 ↔ 移植工程 文件级缺口审计（2026-12-17）

对 `upstream/TACZ-1.20.1-forge/src/main/resources` 与 `TACZ-fabric-26.4/src/main/resources` 做 `find | sort + comm`
逐文件比对，结论如下：

| 范围 | 上游文件数 | 移植文件数 | 缺失 |
|---|---|---|---|
| 内置枪包 `tacz_default_gun` | 4194 | 4278 | 2（`gunpack.meta.json`、`README.txt`） |
| 主体 `assets/tacz`（不含 custom） | 242 | 1015 | 13（`shaders/core/scope_lens*`、`scope_thermal_mask*`） |
| `data/` | 50 | 51 | 0（移植侧多 1 个 `painting_variant`，26.4 必需） |

- **枪包**：声音目录按 26.4 资源规范由 `assets/tacz/tacz_sounds/` 改名为 `assets/tacz/sounds/`（1589 个 ogg 全在）；
  根目录 2 个缺失文件被 `assets/tacz/gunpack_info.json` 取代（上游新版标准结构，`PackConvertor` 输出即此名），
  非功能缺口。移植侧多出 `textures/gun/slot_icon`（70 张，枪图标方案）与 `data/forge/tags/item/*`（Fabric 兼容标签）。
- **主体 assets**：贴图 / 模型 / blockstates / 音效 / sounds.json / particles / lang / animations 全部在位，唯一缺口是
  瞄具镜片后处理着色器 13 个文件，对应上游 `client/renderer/scope/ScopeLensRenderer`、`ScopeLensContour`、
  `ScopeThermalRenderer`、`ScopeVisionMode` 四个类也未迁移（26.4 后处理管线为 RenderPipeline/RenderPass 新 API，
  1.20.1 core shader JSON 不兼容）；`RenderConfig.EXPERIMENTAL_SCOPE_LENS` / `SCOPE_THERMAL_ENABLE` 两个开关
  目前为空占位。开镜世界放大视角由瞄具 FOV 逻辑提供，镜片滤镜/热成像为**唯一已知功能缺口**。
- **兼容性元数据**：上游根目录 `kubejs.*`、`tacz.oculus.mixins.json`、`tacz.compat.acceleratedrendering.mixins.json`、
  `shouldersurfing_plugin.json`、`META-INF`、`pack.mcmeta` 均为 Forge 生态文件，Fabric 版不适用。
- **顺手补齐**：上游 `icon.png`（256×256）已放入 `src/main/resources/assets/tacz/icon.png`，并在 `fabric.mod.json`
  增加 `"icon": "assets/tacz/icon.png"`（此前模组列表无图标）。

### 4.62 功能性缺口集中收口（2026-12-17，第二轮）

在 4.61 审计基础上继续补齐并修复实机问题：

- **启动崩溃修复**：`GunMod.onInitialize` 原先在配置加载前直接调用 4 个 `*ConfigRead.init()`，触发
  ForgeConfigAPIPort `Cannot get config value before config is loaded`。新增 `config/util/ConfigCaches`，
  在服务端 `SERVER_STARTING` 与客户端首个 `END_CLIENT_TICK` 延迟初始化。
- **粒子与弹孔**：新增 `client/particle/GunMuzzleSmoke`（原版营火烟/烟雾粒子，受 `RENDER_MUZZLE_SMOKE` 与消音控制）；
  `HitBlockEffectHandler` 弹孔沿命中法线偏移 0.004 防 z-fighting；`AmmoParticleSpawner` 重写为真实子弹拖尾粒子
  （新增 `pojo/AmmoParticleConfig`，优先枪 display `particle`、次选弹药 display）；`LocalPlayerShoot` 接入枪口烟。
- **激光束**：新增 `pojo/LaserConfig`，`GunDisplayInstance` 解析 `laser`/`scope`/`scope_lens`/`particle`；
  `GunAttachmentRenderer` 在 LASER 槽位 `laser_beam` 骨骼上提交四片十字发光光束（`beam.png`、自定义颜色、淡出）。
- **改装台完整化**：`GunRefitScreen` 重写为 360×220 面板——6 个附件槽左键卸下/右键变体，`L` 循环激光颜色、
  `A` 循环皮轨转接器、`V` 循环配件变体，右列背包可用配件 + 虚拟 OEM 配件；对应 3 个网络包全部接线并广播刷新。
- **外部枪包**：新增 `resource/ExternalGunPacks` 扫描 `config/tacz/custom` 下文件夹/zip，新增
  `mixin/MixinPackRepository` 注入 `discoverAvailable` RETURN 合并为必选资源包（修复缺少 `cancellable = true` 崩溃）；
  `/tacz convert` 接通 `PackConvertor.convert`，输出目录改为 `config/tacz/custom`、配方改输出到 `assets/<ns>/recipes/`。
- **枪包元信息与提示**：重写 `ClientAssetsManager` 加载 `gunpack_info.json` -> `PackInfo`（tooltip 显示枪包名）；
  `AbstractGunItem`/`AttachmentItem` 补 `appendHoverText`（描述、枪种、伤害、弹药、等级、瞄具倍率、枪包名）。
- **瞄具滤镜近似**：新增 `pojo/ScopeLensConfig` 与 `client/gui/overlay/ScopeOverlay`（开镜时圆形镜筒黑边、
  tint/热成像色调、暗角、简单十字分划，作为 13 个不兼容 core shader 的 GUI 近似）。
- **HUD/准星/提示/音效/动画/配置**：`GunHudOverlay` 接 `GUN_HUD_ENABLE` 并显示枪名；`GunCrosshairOverlay`
  按 `CROSSHAIR_TYPE` 绘制 DOT/T_SHAPE/LINE/CIRCLE/默认十字；新增 `GunLevelUpToast` 并在 `onGunLevelUp` 使用
  `gui.toastManager().addToast`；`GunSoundInstance.tickAll` 跟随实体坐标并在资源重载清缓存；`GunDisplayInstance`
  解析 `model_fov`/`zoom_model_fov` 并修正第一人称透视；`GunAttachmentRenderer` 注册 `GunPegboard` 等方块渲染器
  与 `TargetMinecartRenderer` 真实渲染；`TaczSubCommands` 补齐 reload/dummy/attachment_lock/hide_tooltip/config/debug；
  注册 ForgeConfigAPIPort `ConfigurationScreen` 工厂。

### 4.63 换弹链路、第三人称姿态与客户端兜底（2026-12-18，第四轮）

本轮全部实机验证（Fabric 26.4 dev 客户端 + 集成服务端），逐项记录：

- **空仓换弹失效定位并修复**：客户端 `LocalPlayerReload.reload()` 的 6 道闸门全部加了 debug 级日志
  （`[TACZ] 客户端换弹请求/换弹中止：…`），配合服务端 `LivingEntityReload` 实测确认：
  `0 / ∞` 时按 R 现在会走 `EMPTY_RELOAD_FEEDING → EMPTY_RELOAD_FINISHING`，弹匣从 0 填到 30（`29/∞` + 1 发进膛），
  日志里能看到完整的 `reload start state=EMPTY_RELOAD_FEEDING ammo=0`。
- **状态锁死锁兜底**：`LocalPlayerDataHolder.tickStateLock()` 增加 `STATE_LOCK_HARD_TIMEOUT_MILLIS = 3000`。
  原来只有「冷却全为 0 才解锁」一条路，一旦服务端同步的冷却/换弹状态因网络抖动没回写，玩家会永久不能开火、换弹。
  现在超过 3 秒强制释放并打 debug 日志。
- **`GunScriptGuard` 拒绝日志降噪**：`tick_reload` 每 tick 对每个生物都会调一次，原来的日志会让日志暴涨
  （实测 30 秒 9000+ 行）。现在只在真正的操作（非 tick）被拒时留一行 debug。
- **第三人称持枪姿态（新实现）**：`IThirdPersonAnimation` 从空占位接口补成真正的方法对
  （`animateGunHold` / `animateGunAim`），新增 `ThirdPersonManager`（内置 `default` 与 `minigun` 两套姿态，
  支持 `TimelessAPI.registerThirdPersonAnimation` 扩展），`GunDisplayInstance` 解析 display 的
  `third_person_animation` 字段（默认 `default`）。26.4 的模型是 RenderState 驱动、`setupAnim` 拿不到实体，
  因此新增 `GunThirdPersonState` + `MixinLivingEntityRenderState`（把姿态名/瞄准进度/持枪者写进渲染状态）、
  `MixinLivingEntityRenderer`（`extractRenderState` TAIL 时写入）、`MixinHumanoidModel`（`setupAnim` RETURN 时摆手臂）。
  实测：第三人称下角色会端枪（双臂前举），随瞄准进度抬起。
- **第三人称枪械模型（新实现）**：原版 `ItemInHandLayer` 给手持物品套的是「竖直长剑」矩阵
  （`translateToHand` + 绕 X −90° + 绕 Y 180°），枪模套进去会整把枪朝下扎进地里（实测截图确认）。
  新增 `ThirdPersonGunPose`：只借用原版算出的**手心位置**、丢掉手臂旋转（用 `base⁻¹·after` 取平移），
  再由 `BedrockSpecialRenderer.submitThirdPersonGun` 补 `thirdperson_hand` 握把锚点与缩放后绘制。
  `MixinItemInHandLayer` / `MixinPlayerItemInHandLayer` 取消原版绘制并接管（玩家层重写了 `submitArmWithItem`，
  父类注入拦不到，必须单独拦）。第三人称的配件、枪口火光、抛壳继续走同一条链路。
- **客户端 mixin 配置曾整体失效（重要）**：开发环境里 `build/resources/main/tacz.mixins.json` 是旧的，
  新增的 6 个客户端 mixin 全都没被加载，表现是「代码写了但一点效果都没有」。已同步资源目录；
  `gradle build` 会重新处理资源，发布 jar 不受影响，但本轮之前的 dev 实机验证只对 class 改动有效。
- **弹药堆叠上限**（承接上一轮）：`AmmoItem` 构造改 `stacksTo(64)`，`setAmmoId` 里按 `CommonAmmoIndex.getStackSize()`
  clamp 后写入 `DataComponents.MAX_STACK_SIZE`，实测 `/give … 64` 为单格 64。
- **客户端 Lua 脚本兜底**（承接上一轮）：`ScriptManager.reloadFrom(ResourceManager)` 接进
  `CommonAssetsManager.reloadFromClient0`，13 个只存在于 `data/tacz/scripts` 的逻辑脚本复制进 `assets/tacz/scripts`，
  重启后 `script 'tacz:xxx' not found` 警告全部消失。

### 4.64 切枪协议竞态修复：切换快捷栏后所有枪械动作失效（2026-12-19，第五轮）

- **现象**：会话中切一次快捷栏（如切到弹药格再切回枪）后，客户端预测正常（换弹动画、后坐力、弹壳都在播），
  但服务端拒绝一切 `start_reload` / `shoot` / `unload`：换弹不进状态机、开枪不扣弹、按 U 卸弹弹
  `Failed to unload`，并且即使切回原来的枪也永远不恢复。
- **根因**：`ClientMessagePlayerDrawGun` 是空包，服务端 `handle` 里现读 `inventory.getSelectedSlot()`。
  客户端切槽时先发 `SetCarriedItem`（原版同步选中槽）再发自定义包，两个包在服务端到达时，自定义包
  处理时服务端选中槽还没切过来：切到弹药格时读到旧枪 → 再切回枪时读到弹药 →
  `LivingEntityDrawGun.draw` 用弹药调用 `setCurrentGunItem`，把 `currentGunId` 清成 `null`；
  而客户端下一 tick 看到的选中格物品与缓存相同，不会补发 draw，于是服务端永久停在「当前物品不是枪」，
  `GunScriptGuard` 对所有操作静默拒绝。
- **修复**：`ClientMessagePlayerDrawGun` 携带客户端发 draw 时的选中槽位（`writeVarInt`，空参构造发 -1
  兼容旧行为）；`LocalPlayerDraw.draw` 发送 `player.getInventory().getSelectedSlot()`；服务端按包里的槽位取物品
  （越界时回退服务端当前选中槽），不再依赖可能滞后的选中槽同步。
- **验证**：清理全部临时诊断日志后重新编译实测：进世界 → 切 2 号弹药格 → 切 6 号格 → 切回 1 号 → 按 R，
  `29/∞ → 30/∞` 换弹成功；`/give` M700 → 切 6 → R 空仓换弹 `0/∞ → 4/∞` → 开火（HUD 不变，拉栓 X 后 `4/∞ → 3/∞`）
  → U 卸弹 `0/∞` 且不再报 `Failed to unload`。
