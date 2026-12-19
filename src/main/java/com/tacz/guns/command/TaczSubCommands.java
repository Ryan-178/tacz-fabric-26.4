package com.tacz.guns.command;

import net.minecraft.commands.arguments.BooleanArgument;
import net.minecraft.commands.arguments.IntegerArgument;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.builder.GunItemBuilder;
import com.tacz.guns.block.GunPegboardBlock;
import com.tacz.guns.block.entity.GunPegboardBlockEntity;
import com.tacz.guns.resource.index.CommonGunIndex;
import com.tacz.guns.config.sync.SyncConfig;
import com.tacz.guns.config.util.GunPegboardItemConfigRead;
import com.tacz.guns.fabric.port.ServerHolder;
import com.tacz.guns.init.ModBlocks;
import com.tacz.guns.item.GunTooltipPart;
import com.tacz.guns.resource.CommonAssetsManager;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * {@code /tacz} 的全部子命令（对齐上游 1.20.1 的 command/sub）。
 *
 * <p>1.20.1 用 Forge 的 {@code RegisterCommandsEvent}，Fabric 走
 * {@code CommandRegistrationCallback}，在 {@link PortStatusCommand#register()} 里统一挂载。</p>
 */
public final class TaczSubCommands {
    private TaczSubCommands() {
    }

    public static void attach(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.then(reload());
        root.then(dummy());
        root.then(attachmentLock());
        root.then(hideTooltipPart());
        root.then(config());
        root.then(debug());
        root.then(overwrite());
        root.then(packs());
        root.then(convert());
    }

    private static LiteralArgumentBuilder<CommandSourceStack> reload() {
        return Commands.literal("reload").executes(context -> {
            long start = System.nanoTime();
            MinecraftServer server = context.getSource().getServer();
            if (server != null) {
                CommonAssetsManager.reloadAllPack();
            } else {
                net.minecraft.client.Minecraft.getInstance().reloadResourcePacks();
            }
            double ms = (System.nanoTime() - start) / 1_000_000.0;
            context.getSource().sendSystemMessage(Component.translatable("commands.tacz.reload.success", String.format(java.util.Locale.ROOT, "%.3f", ms)));
            return 1;
        });
    }

    private static LiteralArgumentBuilder<CommandSourceStack> dummy() {
        return Commands.literal("dummy")
                .then(Commands.argument("target", EntityArgument.entities())
                        .then(Commands.argument("dummyAmount", IntegerArgument.integer(0))
                                .executes(context -> setDummy(context))));
    }

    private static int setDummy(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        int amount = IntegerArgument.getInteger(context, "dummyAmount");
        int count = 0;
        for (Entity entity : EntityArgument.getEntities(context, "target")) {
            if (entity instanceof LivingEntity living) {
                ItemStack stack = living.getMainHandItem();
                if (stack.getItem() instanceof IGun gun) {
                    gun.setDummyAmmoAmount(stack, amount);
                    count++;
                }
            }
        }
        int result = count;
        context.getSource().sendSuccess(() -> Component.literal("[TACZ] 已为 " + result + " 把枪设置假人弹药量 " + amount), false);
        return count;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> attachmentLock() {
        return Commands.literal("attachment_lock")
                .then(Commands.argument("target", EntityArgument.entities())
                        .then(Commands.argument("AttachmentLock", BooleanArgument.bool())
                                .executes(context -> setAttachmentLock(context))));
    }

    private static int setAttachmentLock(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        boolean locked = BooleanArgument.getBool(context, "AttachmentLock");
        int count = 0;
        for (Entity entity : EntityArgument.getEntities(context, "target")) {
            if (entity instanceof LivingEntity living) {
                ItemStack stack = living.getMainHandItem();
                if (stack.getItem() instanceof IGun gun) {
                    gun.setAttachmentLock(stack, locked);
                    count++;
                }
            }
        }
        int result = count;
        context.getSource().sendSuccess(() -> Component.literal("[TACZ] 已为 " + result + " 把枪" + (locked ? "锁定" : "解锁") + "配件"), false);
        return count;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> hideTooltipPart() {
        return Commands.literal("hide_tooltip_part")
                .then(Commands.argument("target", EntityArgument.entities())
                        .then(Commands.argument("mask", IntegerArgument.integer(0))
                                .executes(context -> setHideTooltip(context))));
    }

    private static int setHideTooltip(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        int mask = IntegerArgument.getInteger(context, "mask");
        int count = 0;
        for (Entity entity : EntityArgument.getEntities(context, "target")) {
            if (entity instanceof LivingEntity living) {
                ItemStack stack = living.getMainHandItem();
                if (stack.getItem() instanceof IGun) {
                    GunTooltipPart.setHideFlags(stack, mask);
                    count++;
                }
            }
        }
        int result = count;
        context.getSource().sendSuccess(() -> Component.literal("[TACZ] 已设置 " + result + " 把枪的隐藏提示部位掩码为 " + mask), false);
        return count;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> config() {
        return Commands.literal("config")
                .then(Commands.literal("defaultTableLimit")
                        .then(Commands.argument("state", BooleanArgument.bool()).executes(context -> {
                            boolean state = BooleanArgument.getBool(context, "state");
                            SyncConfig.ENABLE_TABLE_FILTER.set(state);
                            context.getSource().sendSystemMessage(Component.translatable(
                                    "commands.tacz.config.default_table_limit." + (state ? "enabled" : "disabled")));
                            return 1;
                        })))
                .then(Commands.literal("serverShootNetworkCheck")
                        .then(Commands.argument("state", BooleanArgument.bool()).executes(context -> {
                            boolean state = BooleanArgument.getBool(context, "state");
                            SyncConfig.SERVER_SHOOT_NETWORK_V.set(state);
                            context.getSource().sendSystemMessage(Component.translatable(
                                    "commands.tacz.config.server_shoot_network_check." + (state ? "enabled" : "disabled")));
                            return 1;
                        })))
                .then(Commands.literal("serverShootCooldownCheck")
                        .then(Commands.argument("state", BooleanArgument.bool()).executes(context -> {
                            boolean state = BooleanArgument.getBool(context, "state");
                            SyncConfig.SERVER_SHOOT_COOLDOWN_V.set(state);
                            context.getSource().sendSystemMessage(Component.translatable(
                                    "commands.tacz.config.server_shoot_cooldown_check." + (state ? "enabled" : "disabled")));
                            return 1;
                        })));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> debug() {
        return Commands.literal("debug")
                .then(Commands.argument("enable", BooleanArgument.bool()).executes(context -> {
                    boolean enable = BooleanArgument.getBool(context, "enable");
                    context.getSource().sendSuccess(() -> Component.literal(enable
                            ? "TacZ Debug Mode is Turn On" : "TacZ Debug Mode is Turn Off"), false);
                    return 1;
                }))
                .then(pegboardStress());
    }

    private static LiteralArgumentBuilder<CommandSourceStack> pegboardStress() {
        LiteralArgumentBuilder<CommandSourceStack> countNode = Commands.literal("pegboard")
                .then(Commands.argument("count", IntegerArgument.integer(1, 16384))
                        .then(Commands.literal("same")
                                .executes(context -> stress(context, true, false))
                                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                        .executes(context -> stress(context, true, true))))
                        .then(Commands.literal("different")
                                .executes(context -> stress(context, false, false))
                                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                        .executes(context -> stress(context, false, true)))));
        return countNode;
    }

    private static final int[] DISPLAY_SLOTS = {1, 3, 9, 11};

    private static int stress(CommandContext<CommandSourceStack> context, boolean same, boolean hasPos)
            throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerLevel level = source.getLevel();
        int requested = IntegerArgument.getInteger(context, "count");
        List<ItemStack> guns = TimelessAPI.getAllCommonGunIndex().stream()
                .sorted(Comparator.comparingInt((Map.Entry<Identifier, CommonGunIndex> e) -> e.getValue().getSort())
                        .thenComparing(e -> e.getKey().toString()))
                .map(e -> GunItemBuilder.create()
                        .setId(e.getKey())
                        .setFireMode(e.getValue().getGunData().getFireModeSet().get(0))
                        .build())
                .filter(stack -> !stack.isEmpty())
                .toList();
        if (guns.isEmpty()) {
            source.sendFailure(Component.translatable("commands.tacz.debug.pegboard.no_guns"));
            return 0;
        }
        int boardCount = (requested + DISPLAY_SLOTS.length - 1) / DISPLAY_SLOTS.length;
        int columns = Math.min(32, boardCount);
        Direction forward = Direction.fromYRot(source.getRotation().y);
        Direction right = forward.getClockWise();
        Direction facing = forward.getOpposite();
        BlockPos origin = hasPos ? BlockPosArgument.getBlockPos(context, "pos")
                : BlockPos.containing(source.getPosition()).relative(forward, 4).above().relative(right, -(columns - 1) / 2);
        List<BlockPos> positions = new ArrayList<>(boardCount);
        for (int i = 0; i < boardCount; i++) {
            BlockPos pos = origin.relative(right, i % columns).above(i / columns);
            if (pos.getY() < level.getMinY() || pos.getY() >= level.getMaxY() || !level.isLoaded(pos)
                    || !level.getBlockState(pos).isAir()) {
                source.sendFailure(Component.translatable("commands.tacz.debug.pegboard.blocked", pos.toShortString()));
                return 0;
            }
            positions.add(pos);
        }
        BlockState state = ModBlocks.GUN_PEGBOARD.get().defaultBlockState().setValue(GunPegboardBlock.FACING, facing);
        int placed = 0;
        for (int board = 0; board < boardCount; board++) {
            BlockPos pos = positions.get(board);
            if (!level.setBlock(pos, state, Block.UPDATE_CLIENTS)
                    || !(level.getBlockEntity(pos) instanceof GunPegboardBlockEntity pegboard)) {
                int p = placed;
                source.sendFailure(Component.translatable("commands.tacz.debug.pegboard.failed", p, pos.toShortString()));
                return placed;
            }
            int slots = Math.min(DISPLAY_SLOTS.length, requested - placed);
            Map<Integer, ItemStack> contents = new LinkedHashMap<>(slots);
            for (int slot = 0; slot < slots; slot++) {
                contents.put(DISPLAY_SLOTS[slot], guns.get(same ? 0 : (placed + slot) % guns.size()));
            }
            if (!pegboard.setItems(contents)) {
                int p = placed;
                source.sendFailure(Component.translatable("commands.tacz.debug.pegboard.failed", p, pos.toShortString()));
                return placed;
            }
            placed += slots;
        }
        int placedCount = placed;
        int distinct = same ? 1 : Math.min(requested, guns.size());
        source.sendSuccess(() -> Component.translatable("commands.tacz.debug.pegboard.success",
                placedCount, boardCount, distinct, origin.toShortString()), false);
        return placed;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> overwrite() {
        // 26.4 内置枪包固定挂在资源包列表里，不存在 1.20.1 那种「解压到 config 再覆盖」的流程；
        // 这里保留命令与提示，避免旧脚本调用时报未知命令。
        return Commands.literal("overwrite")
                .then(Commands.argument("enable", BooleanArgument.bool()).executes(context -> {
                    boolean enable = BooleanArgument.getBool(context, "enable");
                    context.getSource().sendSystemMessage(Component.translatable(enable
                            ? "commands.tacz.reload.overwrite_on" : "commands.tacz.reload.overwrite_off"));
                    return 1;
                }));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> packs() {
        return Commands.literal("packs").executes(context -> {
            CommandSourceStack source = context.getSource();
            CommonAssetsManager assets = CommonAssetsManager.getInstance();
            if (assets == null) {
                source.sendFailure(Component.literal("[TACZ] 枪包尚未加载"));
                return 0;
            }
            source.sendSuccess(() -> Component.literal("§6[TACZ] §f已加载枪包资源：枪 " + assets.getAllGuns().size()
                    + " / 弹药 " + assets.getAllAmmos().size()
                    + " / 配件 " + assets.getAllAttachments().size()), false);
            return 1;
        });
    }

    private static LiteralArgumentBuilder<CommandSourceStack> convert() {
        return Commands.literal("convert").executes(context -> {
            // 把 config/tacz/custom 里的 1.20.1 旧格式 zip 枪包转换为 26.4 资源包结构，
            // 输出同样落在 custom 目录并自动作为必选资源包加载。
            com.tacz.guns.resource.PackConvertor.convert(context.getSource());
            return 1;
        });
    }
}