package com.tacz.guns.item;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IAmmo;
import com.tacz.guns.api.item.builder.AmmoItemBuilder;
import com.tacz.guns.api.item.nbt.AmmoItemDataAccessor;
import com.tacz.guns.client.renderer.item.AmmoItemRenderer;
import com.tacz.guns.client.resource.ClientAssetsManager;
import com.tacz.guns.client.resource.index.ClientAmmoIndex;
import com.tacz.guns.client.resource.pojo.PackInfo;
import com.tacz.guns.resource.index.CommonAmmoIndex;
import com.tacz.guns.util.ContentPackOrder;
import com.tacz.guns.fabric.registry.ItemProps;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import com.tacz.guns.fabric.port.BlockEntityWithoutLevelRenderer;

import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import org.jetbrains.annotations.Nullable;

import javax.annotation.Nonnull;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import com.tacz.guns.fabric.port.IClientItemExtensions;

public class AmmoItem extends Item implements AmmoItemDataAccessor {
    public AmmoItem() {
        // 26.4 的堆叠上限来自 minecraft:max_stack_size 数据组件，物品默认值必须给足，
        // 否则 /give、配方产物、战利品生成的弹药会退化成「一格一发」。
        // 具体到每一种弹药的真实上限由 setAmmoId 写入组件（见下）。
        super(ItemProps.of().stacksTo(64));
    }

    /** 按弹药类型取堆叠上限（1.20.1 是在 ItemStack 维度重写的）。 */
    public int getMaxStackSize(ItemStack stack) {
        if (stack.getItem() instanceof IAmmo iAmmo) {
            return TimelessAPI.getCommonAmmoIndex(iAmmo.getAmmoId(stack))
                    .map(CommonAmmoIndex::getStackSize).orElse(1);
        }
        return 1;
    }

    @Override
    public void setAmmoId(ItemStack ammo, Identifier ammoId) {
        AmmoItemDataAccessor.super.setAmmoId(ammo, ammoId);
        int stackSize = TimelessAPI.getCommonAmmoIndex(this.getAmmoId(ammo))
                .map(CommonAmmoIndex::getStackSize)
                .filter(size -> size > 0)
                .map(size -> Math.min(size, 64))
                .orElse(64);
        ammo.set(net.minecraft.core.component.DataComponents.MAX_STACK_SIZE, stackSize);
    }

    @Override
    @Nonnull
    public Component getName(@Nonnull ItemStack stack) {
        Identifier ammoId = this.getAmmoId(stack);
        Optional<ClientAmmoIndex> ammoIndex = TimelessAPI.getClientAmmoIndex(ammoId);
        if (ammoIndex.isPresent()) {
            return Component.translatable(ammoIndex.get().getName());
        }
        return super.getName(stack);
    }

    private static Comparator<Map.Entry<Identifier, CommonAmmoIndex>> idNameSort() {
        return ContentPackOrder.<CommonAmmoIndex>byNamespace().thenComparingInt(m -> m.getValue().getSort());
    }

    public static NonNullList<ItemStack> fillItemCategory() {
        NonNullList<ItemStack> stacks = NonNullList.create();
        TimelessAPI.getAllCommonAmmoIndex().stream().sorted(idNameSort()).forEach(entry -> {
            ItemStack itemStack = AmmoItemBuilder.create().setId(entry.getKey()).build();
            if (!itemStack.isEmpty()) {
                if (!itemStack.isEmpty()) {
                    stacks.add(itemStack);
                }
            }
        });
        return stacks;
    }

    @Override
    public void appendHoverText(ItemStack stack, net.minecraft.world.item.Item.TooltipContext context, net.minecraft.world.item.component.TooltipDisplay display, java.util.function.Consumer<Component> tooltipOut, TooltipFlag isAdvanced) {
        Identifier ammoId = this.getAmmoId(stack);
        TimelessAPI.getClientAmmoIndex(ammoId).ifPresent(index -> {
            String tooltipKey = index.getTooltipKey();
            if (tooltipKey != null) {
                tooltipOut.accept(Component.translatable(tooltipKey).withStyle(ChatFormatting.GRAY));
            }
        });

        PackInfo packInfoObject = ClientAssetsManager.INSTANCE.getPackInfo(ammoId);
        if (packInfoObject != null) {
            MutableComponent component = Component.translatable(packInfoObject.getName()).withStyle(ChatFormatting.BLUE).withStyle(ChatFormatting.ITALIC);
            tooltipOut.accept(component);
        }
    }
}
