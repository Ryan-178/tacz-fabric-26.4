package com.tacz.guns.item;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.builder.BlockItemBuilder;
import com.tacz.guns.api.item.nbt.BlockItemDataAccessor;
import com.tacz.guns.client.renderer.item.GunSmithTableItemRenderer;
import com.tacz.guns.client.resource.index.ClientBlockIndex;
import com.tacz.guns.inventory.tooltip.BlockItemTooltip;
import com.tacz.guns.util.ContentPackOrder;
import com.tacz.guns.fabric.registry.ItemProps;
import net.minecraft.client.Minecraft;
import com.tacz.guns.fabric.port.BlockEntityWithoutLevelRenderer;

import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import org.jetbrains.annotations.NotNull;

import javax.annotation.Nonnull;
import java.util.Optional;
import java.util.function.Consumer;
import com.tacz.guns.fabric.port.IClientItemExtensions;

public class GunSmithTableItem extends BlockItem implements BlockItemDataAccessor {
    public GunSmithTableItem(Block block) {
        super(block, (ItemProps.of()).stacksTo(1));
    }

    public static NonNullList<ItemStack> fillItemCategory() {
        NonNullList<ItemStack> stacks = NonNullList.create();
        TimelessAPI.getAllCommonBlockIndex().stream().sorted(ContentPackOrder.byNamespace()).forEach((blockIndex) -> {
            BlockItem blockItem = blockIndex.getValue().getBlock();
            if (!(blockItem instanceof GunSmithTableItem)) {
                return;
            }
            ItemStack stack = BlockItemBuilder.create(blockItem).setId(blockIndex.getKey()).build();
            stacks.add(stack);
        });
        return stacks;
    }

    @Override
    @Nonnull
    public Component getName(@Nonnull ItemStack stack) {
        Identifier blockId = this.getBlockId(stack);
        Optional<ClientBlockIndex> blockIndex = TimelessAPI.getClientBlockIndex(blockId);
        if (blockIndex.isPresent()) {
            return Component.translatable(blockIndex.get().getName());
        }
        return super.getName(stack);
    }

//    @Override
//    @OnlyIn(Dist.CLIENT)
//    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> components, TooltipFlag isAdvanced) {
//        Identifier blockId = this.getBlockId(stack);
//        TimelessAPI.getClientBlockIndex(blockId).ifPresent(index -> {
//            String tooltipKey = index.getTooltipKey();
//            if (tooltipKey != null) {
//                components.add(Component.translatable(tooltipKey).withStyle(ChatFormatting.GRAY));
//            }
//        });
//
//        PackInfo packInfoObject = ClientAssetsManager.INSTANCE.getPackInfo(blockId);
//        if (packInfoObject != null) {
//            MutableComponent component = Component.translatable(packInfoObject.getName()).withStyle(ChatFormatting.BLUE).withStyle(ChatFormatting.ITALIC);
//            components.add(component);
//        }
//    }

    /**
     * 26.4 删掉了 TooltipComponent 的客户端分发注册：
     * {@code ClientTooltipComponent.create(TooltipComponent)} 是 typeSwitch，只认
     * {@code BundleTooltip} / {@code ActivePlayersTooltip}，其余一律抛
     * {@code IllegalArgumentException: Unknown TooltipComponent}。
     * 自定义 tooltip 图形在这条路上已经不可能实现，先统一关掉；
     * 需要展示的信息改走 {@code appendHoverText} 的文本行。
     */
    @Override
    public Optional<TooltipComponent> getTooltipImage(ItemStack pStack) {
        return Optional.empty();
    }
}
