package com.tacz.guns.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.tacz.guns.GunMod;
import com.tacz.guns.fabric.port.GunOperatorHooks;
import com.tacz.guns.network.NetworkHandler;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/**
 * {@code /tacz status}：把“迁移到哪一步”直接打到游戏里。
 *
 * <p>它同时是 Forge {@code RegisterCommandsEvent} 在 Fabric 上的替代范例
 * （{@link CommandRegistrationCallback}），后续 {@code command} 包里其余 10 个命令可以照此迁移。</p>
 */
public final class PortStatusCommand {
    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                dispatcher.register(build()));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> build() {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("tacz")
                .then(Commands.literal("status").executes(context -> {
                    CommandSourceStack source = context.getSource();
                    source.sendSuccess(() -> Component.literal("§6[TACZ] §fFabric 26.4 迁移状态"), false);
                    source.sendSuccess(() -> Component.literal("  版本: §a" + GunMod.VERSION), false);
                    source.sendSuccess(() -> Component.literal("  信道消息: §a" + NetworkHandler.CHANNEL.getMessageCount()
                            + " §7/ 40 (1.20.1 的完整协议)"), false);
                    var syncedKeys = com.tacz.guns.entity.sync.core.SyncedEntityData.instance().getKeys();
                    source.sendSuccess(() -> Component.literal("  同步数据 key: §a" + syncedKeys.size()
                            + " §7(" + syncedKeys.stream()
                            .map(k -> k.id() + "=" + k.syncMode())
                            .sorted()
                            .reduce((a, b) -> a + ", " + b).orElse("") + ")"), false);
                    var assets = com.tacz.guns.resource.CommonAssetsManager.getInstance();
                    int guns = assets == null ? 0 : assets.getAllGuns().size();
                    int ammos = assets == null ? 0 : assets.getAllAmmos().size();
                    int attachments = assets == null ? 0 : assets.getAllAttachments().size();
                    source.sendSuccess(() -> Component.literal("  枪包资源: " + (assets == null ? "§c未加载" : "§a已加载")
                            + " §7(枪 " + guns + " / 弹药 " + ammos + " / 配件 " + attachments + ")"), false);
                    var firstGun = assets == null ? java.util.List.<String>of() : assets.getAllGuns().stream()
                            .limit(5).map(e -> e.getKey().getPath()).sorted().toList();
                    if (!firstGun.isEmpty()) {
                        source.sendSuccess(() -> Component.literal("  前几把: §7" + String.join(", ", firstGun)), false);
                    }
                    source.sendSuccess(() -> Component.literal(GunOperatorHooks.isWired()
                            ? "  GunOperator: §a已接线"
                            : "  GunOperator: §c未接线（网络通、玩法未移植）"), false);
                    return 1;
                }))
                .then(Commands.literal("nbt").executes(context -> {
                    CommandSourceStack source = context.getSource();
                    boolean ok = com.tacz.guns.fabric.port.StackDataSelfTest.run(source);
                    return ok ? 1 : 0;
                }));
        TaczSubCommands.attach(root);
        return root;
    }

    private PortStatusCommand() {
    }
}
