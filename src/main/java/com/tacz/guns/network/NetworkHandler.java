package com.tacz.guns.network;

import com.tacz.guns.GunMod;
import com.tacz.guns.fabric.network.NetworkChannel;
import com.tacz.guns.network.message.ClientMessagePlayerAim;
import com.tacz.guns.network.message.ClientMessagePlayerBoltGun;
import com.tacz.guns.network.message.ClientMessagePlayerCancelReload;
import com.tacz.guns.network.message.ClientMessagePlayerCrawl;
import com.tacz.guns.network.message.ClientMessagePlayerDrawGun;
import com.tacz.guns.network.message.ClientMessagePlayerFireSelect;
import com.tacz.guns.network.message.ClientMessagePlayerMelee;
import com.tacz.guns.network.message.ClientMessagePlayerReloadGun;
import com.tacz.guns.network.message.ClientMessagePlayerShoot;
import com.tacz.guns.network.message.ClientMessagePlayerZoom;
import com.tacz.guns.network.message.ClientMessageSyncBaseTimestamp;
import com.tacz.guns.network.message.ServerMessageBulletHitBlock;
import com.tacz.guns.network.message.ServerMessageLevelUp;
import com.tacz.guns.network.message.ServerMessageSyncBaseTimestamp;
import com.tacz.guns.network.message.ServerMessageUpdateEntityData;
import com.tacz.guns.network.message.ClientMessageCraft;
import com.tacz.guns.network.message.ClientMessageRefitGun;
import com.tacz.guns.network.message.ClientMessageUnloadAttachment;
import com.tacz.guns.network.message.ClientMessagePlayerUnloadGun;
import com.tacz.guns.network.message.ClientMessageAmmoStorageClick;
import com.tacz.guns.network.message.ServerMessageCraft;
import com.tacz.guns.network.message.ServerMessageRefreshRefitScreen;
import com.tacz.guns.network.message.ServerMessageSwapItem;
import com.tacz.guns.network.message.ServerMessageSound;
import com.tacz.guns.network.message.ServerMessageGunUnload;
import com.tacz.guns.network.message.ClientMessageAmmoStorageInteract;
import com.tacz.guns.network.message.ClientMessageLaserColor;
import com.tacz.guns.network.message.ClientMessageInstallVirtualAttachment;
import com.tacz.guns.network.message.ClientMessageSetAttachmentVariant;
import com.tacz.guns.network.message.ClientMessageSetSlotAdapter;
import com.tacz.guns.network.message.ServerMessageAmmoStorageContents;
import com.tacz.guns.network.message.ServerMessageSyncGunPack;
import com.tacz.guns.network.message.event.ServerMessageGunDraw;
import com.tacz.guns.network.message.event.ServerMessageGunFinishReload;
import com.tacz.guns.network.message.event.ServerMessageGunFire;
import com.tacz.guns.network.message.event.ServerMessageGunFirePost;
import com.tacz.guns.network.message.event.ServerMessageGunFireSelect;
import com.tacz.guns.network.message.event.ServerMessageGunHurt;
import com.tacz.guns.network.message.event.ServerMessageGunKill;
import com.tacz.guns.network.message.event.ServerMessageGunMelee;
import com.tacz.guns.network.message.event.ServerMessageGunReload;
import com.tacz.guns.network.message.event.ServerMessageGunShoot;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

/**
 * 移植自 1.20.1 的 {@code com.tacz.guns.network.NetworkHandler}。
 *
 * <p>Forge 的 {@code SimpleChannel} + {@code NetworkRegistry.newSimpleChannel} 换成
 * {@link NetworkChannel}（见该类注释：线格式保持一致，仍是“消息 id + 消息体”）。</p>
 *
 * <p><b>本次迁移的完成度：</b>信道框架、发包 API（单发/广播/追踪实体/按维度）已经完整可用；
 * 40 条消息里本次实到了 3 条最简单的 C2S（瞄准、开镜、切换射击模式）作为范式，
 * 其余 37 条在下方用注释保留了原始的注册顺序与 id，逐条照抄即可（见 MIGRATION.md §4）。</p>
 */
public final class NetworkHandler {
    /** 1.20.1 里用于 Forge 的通道版本校验，26.4 上由 Fabric 的 payload 类型注册代替，保留仅作记录。 */
    @SuppressWarnings("unused")
    private static final String PROTOCOL_VERSION = "1.0.14";

    public static final NetworkChannel CHANNEL =
            new NetworkChannel(Identifier.fromNamespaceAndPath(GunMod.MOD_ID, "network"));

    /**
     * 1.20.1 的 HANDSHAKE_CHANNEL 走的是 Forge 的 login 阶段自定义包（Acknowledge / 同步实体数据映射）。
     * 26.4 + Fabric 的等价物是 configuration 阶段的 payload（{@code PayloadTypeRegistry.playC2S()} 的
     * configuration 变体）＋ {@code ServerConfigurationNetworking}。本次未移植，见 MIGRATION.md §4.3。
     */
    public static void init() {
        // ---- C2S：玩家操作 ----
        CHANNEL.registerMessage(1, ClientMessagePlayerAim.class,
                ClientMessagePlayerAim::encode, ClientMessagePlayerAim::decode, ClientMessagePlayerAim::handle,
                NetworkChannel.Direction.PLAY_TO_SERVER);
        CHANNEL.registerMessage(2, ClientMessagePlayerReloadGun.class,
                ClientMessagePlayerReloadGun::encode, ClientMessagePlayerReloadGun::decode, ClientMessagePlayerReloadGun::handle,
                NetworkChannel.Direction.PLAY_TO_SERVER);
        CHANNEL.registerMessage(3, ClientMessagePlayerZoom.class,
                ClientMessagePlayerZoom::encode, ClientMessagePlayerZoom::decode, ClientMessagePlayerZoom::handle,
                NetworkChannel.Direction.PLAY_TO_SERVER);
        CHANNEL.registerMessage(4, ClientMessagePlayerFireSelect.class,
                ClientMessagePlayerFireSelect::encode, ClientMessagePlayerFireSelect::decode,
                ClientMessagePlayerFireSelect::handle, NetworkChannel.Direction.PLAY_TO_SERVER);
        CHANNEL.registerMessage(5, ClientMessagePlayerCrawl.class,
                ClientMessagePlayerCrawl::encode, ClientMessagePlayerCrawl::decode, ClientMessagePlayerCrawl::handle,
                NetworkChannel.Direction.PLAY_TO_SERVER);
        CHANNEL.registerMessage(6, ClientMessagePlayerDrawGun.class,
                ClientMessagePlayerDrawGun::encode, ClientMessagePlayerDrawGun::decode, ClientMessagePlayerDrawGun::handle,
                NetworkChannel.Direction.PLAY_TO_SERVER);
        CHANNEL.registerMessage(9, ServerMessageBulletHitBlock.class,
                ServerMessageBulletHitBlock::encode, ServerMessageBulletHitBlock::decode,
                ServerMessageBulletHitBlock::handle, NetworkChannel.Direction.PLAY_TO_CLIENT);
        CHANNEL.registerMessage(16, ClientMessagePlayerBoltGun.class,
                ClientMessagePlayerBoltGun::encode, ClientMessagePlayerBoltGun::decode, ClientMessagePlayerBoltGun::handle,
                NetworkChannel.Direction.PLAY_TO_SERVER);
        CHANNEL.registerMessage(30, ClientMessageSyncBaseTimestamp.class,
                ClientMessageSyncBaseTimestamp::encode, ClientMessageSyncBaseTimestamp::decode,
                ClientMessageSyncBaseTimestamp::handle, NetworkChannel.Direction.PLAY_TO_SERVER);
        CHANNEL.registerMessage(21, ServerMessageUpdateEntityData.class,
                ServerMessageUpdateEntityData::encode, ServerMessageUpdateEntityData::decode,
                ServerMessageUpdateEntityData::handle, NetworkChannel.Direction.PLAY_TO_CLIENT);
        CHANNEL.registerMessage(22, ClientMessagePlayerMelee.class,
                ClientMessagePlayerMelee::encode, ClientMessagePlayerMelee::decode, ClientMessagePlayerMelee::handle,
                NetworkChannel.Direction.PLAY_TO_SERVER);
        CHANNEL.registerMessage(40, ClientMessagePlayerCancelReload.class,
                ClientMessagePlayerCancelReload::encode, ClientMessagePlayerCancelReload::decode,
                ClientMessagePlayerCancelReload::handle, NetworkChannel.Direction.PLAY_TO_SERVER);
        CHANNEL.registerMessage(41, ClientMessagePlayerShoot.class,
                ClientMessagePlayerShoot::encode, ClientMessagePlayerShoot::decode, ClientMessagePlayerShoot::handle,
                NetworkChannel.Direction.PLAY_TO_SERVER);

        // ---- S2C：枪械事件广播（客户端侧在 TACZ 自己的事件总线上重新 post）----
        CHANNEL.registerMessage(23, ServerMessageGunDraw.class,
                ServerMessageGunDraw::encode, ServerMessageGunDraw::decode, ServerMessageGunDraw::handle,
                NetworkChannel.Direction.PLAY_TO_CLIENT);
        CHANNEL.registerMessage(24, ServerMessageGunFire.class,
                ServerMessageGunFire::encode, ServerMessageGunFire::decode, ServerMessageGunFire::handle,
                NetworkChannel.Direction.PLAY_TO_CLIENT);
        CHANNEL.registerMessage(25, ServerMessageGunFireSelect.class,
                ServerMessageGunFireSelect::encode, ServerMessageGunFireSelect::decode, ServerMessageGunFireSelect::handle,
                NetworkChannel.Direction.PLAY_TO_CLIENT);
        CHANNEL.registerMessage(26, ServerMessageGunMelee.class,
                ServerMessageGunMelee::encode, ServerMessageGunMelee::decode, ServerMessageGunMelee::handle,
                NetworkChannel.Direction.PLAY_TO_CLIENT);
        CHANNEL.registerMessage(27, ServerMessageGunReload.class,
                ServerMessageGunReload::encode, ServerMessageGunReload::decode, ServerMessageGunReload::handle,
                NetworkChannel.Direction.PLAY_TO_CLIENT);
        CHANNEL.registerMessage(28, ServerMessageGunShoot.class,
                ServerMessageGunShoot::encode, ServerMessageGunShoot::decode, ServerMessageGunShoot::handle,
                NetworkChannel.Direction.PLAY_TO_CLIENT);
        CHANNEL.registerMessage(37, ServerMessageGunFinishReload.class,
                ServerMessageGunFinishReload::encode, ServerMessageGunFinishReload::decode,
                ServerMessageGunFinishReload::handle, NetworkChannel.Direction.PLAY_TO_CLIENT);
        CHANNEL.registerMessage(38, ServerMessageGunFirePost.class,
                ServerMessageGunFirePost::encode, ServerMessageGunFirePost::decode, ServerMessageGunFirePost::handle,
                NetworkChannel.Direction.PLAY_TO_CLIENT);
        CHANNEL.registerMessage(17, ServerMessageLevelUp.class,
                ServerMessageLevelUp::encode, ServerMessageLevelUp::decode, ServerMessageLevelUp::handle,
                NetworkChannel.Direction.PLAY_TO_CLIENT);
        CHANNEL.registerMessage(29, ServerMessageSyncBaseTimestamp.class,
                ServerMessageSyncBaseTimestamp::encode, ServerMessageSyncBaseTimestamp::decode,
                ServerMessageSyncBaseTimestamp::handle, NetworkChannel.Direction.PLAY_TO_CLIENT);
        CHANNEL.registerMessage(18, ServerMessageGunHurt.class,
                ServerMessageGunHurt::encode, ServerMessageGunHurt::decode, ServerMessageGunHurt::handle,
                NetworkChannel.Direction.PLAY_TO_CLIENT);
        CHANNEL.registerMessage(19, ServerMessageGunKill.class,
                ServerMessageGunKill::encode, ServerMessageGunKill::decode, ServerMessageGunKill::handle,
                NetworkChannel.Direction.PLAY_TO_CLIENT);

        // ---- 界面 / 合成 / 改装（1.20.1 的 id 9~15，本地因 9 已被占用整体后移）----
        CHANNEL.registerMessage(42, ClientMessageCraft.class,
                ClientMessageCraft::encode, ClientMessageCraft::decode, ClientMessageCraft::handle,
                NetworkChannel.Direction.PLAY_TO_SERVER);
        CHANNEL.registerMessage(43, ServerMessageCraft.class,
                ServerMessageCraft::encode, ServerMessageCraft::decode, ServerMessageCraft::handle,
                NetworkChannel.Direction.PLAY_TO_CLIENT);
        CHANNEL.registerMessage(44, ClientMessageRefitGun.class,
                ClientMessageRefitGun::encode, ClientMessageRefitGun::decode, ClientMessageRefitGun::handle,
                NetworkChannel.Direction.PLAY_TO_SERVER);
        CHANNEL.registerMessage(45, ClientMessageUnloadAttachment.class,
                ClientMessageUnloadAttachment::encode, ClientMessageUnloadAttachment::decode,
                ClientMessageUnloadAttachment::handle, NetworkChannel.Direction.PLAY_TO_SERVER);
        CHANNEL.registerMessage(46, ServerMessageRefreshRefitScreen.class,
                ServerMessageRefreshRefitScreen::encode, ServerMessageRefreshRefitScreen::decode,
                ServerMessageRefreshRefitScreen::handle, NetworkChannel.Direction.PLAY_TO_CLIENT);
        CHANNEL.registerMessage(47, ServerMessageSwapItem.class,
                ServerMessageSwapItem::encode, ServerMessageSwapItem::decode, ServerMessageSwapItem::handle,
                NetworkChannel.Direction.PLAY_TO_CLIENT);

        // ---- 声音与弹药 ----
        CHANNEL.registerMessage(48, ServerMessageSound.class,
                ServerMessageSound::encode, ServerMessageSound::decode, ServerMessageSound::handle,
                NetworkChannel.Direction.PLAY_TO_CLIENT);
        CHANNEL.registerMessage(49, ClientMessagePlayerUnloadGun.class,
                ClientMessagePlayerUnloadGun::encode, ClientMessagePlayerUnloadGun::decode,
                ClientMessagePlayerUnloadGun::handle, NetworkChannel.Direction.PLAY_TO_SERVER);
        CHANNEL.registerMessage(50, ServerMessageGunUnload.class,
                ServerMessageGunUnload::encode, ServerMessageGunUnload::decode, ServerMessageGunUnload::handle,
                NetworkChannel.Direction.PLAY_TO_CLIENT);
        CHANNEL.registerMessage(51, ClientMessageAmmoStorageClick.class,
                ClientMessageAmmoStorageClick::encode, ClientMessageAmmoStorageClick::decode,
                ClientMessageAmmoStorageClick::handle, NetworkChannel.Direction.PLAY_TO_SERVER);

        // ---- 弹药箱 / 改装细节 / 枪包握手 ----
        CHANNEL.registerMessage(52, ClientMessageAmmoStorageInteract.class,
                ClientMessageAmmoStorageInteract::encode, ClientMessageAmmoStorageInteract::decode,
                ClientMessageAmmoStorageInteract::handle, NetworkChannel.Direction.PLAY_TO_SERVER);
        CHANNEL.registerMessage(53, ClientMessageLaserColor.class,
                ClientMessageLaserColor::encode, ClientMessageLaserColor::decode, ClientMessageLaserColor::handle,
                NetworkChannel.Direction.PLAY_TO_SERVER);
        CHANNEL.registerMessage(54, ClientMessageInstallVirtualAttachment.class,
                ClientMessageInstallVirtualAttachment::encode, ClientMessageInstallVirtualAttachment::decode,
                ClientMessageInstallVirtualAttachment::handle, NetworkChannel.Direction.PLAY_TO_SERVER);
        CHANNEL.registerMessage(55, ClientMessageSetAttachmentVariant.class,
                ClientMessageSetAttachmentVariant::encode, ClientMessageSetAttachmentVariant::decode,
                ClientMessageSetAttachmentVariant::handle, NetworkChannel.Direction.PLAY_TO_SERVER);
        CHANNEL.registerMessage(56, ClientMessageSetSlotAdapter.class,
                ClientMessageSetSlotAdapter::encode, ClientMessageSetSlotAdapter::decode,
                ClientMessageSetSlotAdapter::handle, NetworkChannel.Direction.PLAY_TO_SERVER);
        CHANNEL.registerMessage(57, ServerMessageAmmoStorageContents.class,
                ServerMessageAmmoStorageContents::encode, ServerMessageAmmoStorageContents::decode,
                ServerMessageAmmoStorageContents::handle, NetworkChannel.Direction.PLAY_TO_CLIENT);
        CHANNEL.registerMessage(58, ServerMessageSyncGunPack.class,
                ServerMessageSyncGunPack::encode, ServerMessageSyncGunPack::decode,
                ServerMessageSyncGunPack::handle, NetworkChannel.Direction.PLAY_TO_CLIENT);

        CHANNEL.seal();
    }

    // ------------------------------------------------------------------
    // 与原 Forge 版保持同名的发送入口，方便调用方零改动迁移
    // ------------------------------------------------------------------

    public static void sendToClientPlayer(Object message, ServerPlayer player) {
        CHANNEL.sendToPlayer(player, message);
    }

    public static void sendToTrackingEntityAndSelf(Entity centerEntity, Object message) {
        CHANNEL.sendToTrackingEntityAndSelf(centerEntity, message);
    }

    public static void sendToTrackingEntity(Object message, Entity centerEntity) {
        CHANNEL.sendToTrackingEntity(centerEntity, message);
    }

    public static void sendToAllPlayers(MinecraftServer server, Object message) {
        CHANNEL.sendToAll(server, message);
    }

    public static void sendToDimension(Object message, Entity centerEntity) {
        Level level = centerEntity.level();
        CHANNEL.sendToDimension(level, message);
    }

    /** 客户端 → 服务端。Forge 版是 {@code CHANNEL.sendToServer(msg)}。 */
    public static void sendToServer(Object message) {
        CHANNEL.sendToServer(message);
    }

    /**
     * 把一条枪声广播给附近的玩家。
     *
     * <p>1.20.1 里由 {@code SoundManager} 自己遍历区块玩家逐个发包；26.4 的消息通道只保留
     * 一条通用音效消息，所以这里直接复用现有的跟踪实体广播。</p>
     */
    public static void sendSoundToNearby(net.minecraft.world.entity.LivingEntity shooter, int distance,
                                         net.minecraft.resources.Identifier gunId,
                                         net.minecraft.resources.Identifier gunDisplayId,
                                         String soundId, float volume, float pitch) {
        // 射击事件本身已经通过 ServerMessageGunShoot 广播给跟踪实体，那条消息在客户端侧
        // 会走本地音效路径；这里再补一条专用声音包，让「只跟踪位置、不跟踪枪」的远处玩家
        // 也能听到枪响（距离衰减由 GunSoundInstance 自己按 attenuationDistance 算）。
        if (!(shooter instanceof net.minecraft.server.level.ServerPlayer)) {
            return;
        }
        ServerMessageSound message = new ServerMessageSound(shooter.getId(), gunId, gunDisplayId,
                soundId, volume, pitch, distance);
        CHANNEL.sendToTrackingEntity(shooter, message);
    }

    private NetworkHandler() {
    }
}
