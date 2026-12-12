package com.tacz.guns.fabric.port;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * {@link StackData} 的运行时自检：{@code /tacz nbt}。
 *
 * <p>验三件事，缺一不可：</p>
 * <ol>
 *   <li>写进去的数据能读回来（对象引用语义）；</li>
 *   <li>数据能过 {@code ItemStack.CODEC} 存档（等价于箱子里的枪重登还在）；</li>
 *   <li>没有组件的物品 {@code getTag} 返回 null（等价于 1.20.1 的 {@code hasTag()==false}）。</li>
 * </ol>
 */
public final class StackDataSelfTest {
    private StackDataSelfTest() {
    }

    public static boolean run(CommandSourceStack source) {
        ItemStack stack = new ItemStack(Items.STICK);

        if (StackData.hasTag(stack)) {
            return fail(source, "新建物品不该带 gun_data 组件");
        }
        CompoundTag tag = StackData.getOrCreateTag(stack);
        tag.putString("GunId", "tacz:ak47");
        tag.putInt("AmmoCount", 30);

        boolean readBack = StackData.hasTag(stack)
                && "tacz:ak47".equals(StackData.getTag(stack).getStringOr("GunId", ""))
                && StackData.getTag(stack).getIntOr("AmmoCount", -1) == 30;
        if (!readBack) {
            return fail(source, "写入后读不回（引用语义失败）");
        }

        // 存档往返：ItemStack.CODEC 编成 NBT 再解回来，组件必须还在
        var encoded = ItemStack.CODEC.encodeStart(NbtOps.INSTANCE, stack).result();
        if (encoded.isEmpty()) {
            return fail(source, "ItemStack.CODEC 编码失败");
        }
        ItemStack decoded = ItemStack.CODEC.parse(NbtOps.INSTANCE, encoded.get()).result().orElse(ItemStack.EMPTY);
        boolean roundTrip = !decoded.isEmpty()
                && StackData.hasTag(decoded)
                && "tacz:ak47".equals(StackData.getTag(decoded).getStringOr("GunId", ""))
                && StackData.getTag(decoded).getIntOr("AmmoCount", -1) == 30;
        if (!roundTrip) {
            return fail(source, "存档往返后组件丢失");
        }

        source.sendSuccess(() -> Component.literal("  StackData 自检: §a通过 §7(写读一致 / 存档往返 / 空物品无组件)"), false);
        return true;
    }

    private static boolean fail(CommandSourceStack source, String why) {
        source.sendSuccess(() -> Component.literal("  StackData 自检: §c失败 §7- " + why), false);
        return false;
    }
}
