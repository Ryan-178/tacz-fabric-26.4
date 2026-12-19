package com.tacz.guns.item;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.client.resource.ClientAssetsManager;
import com.tacz.guns.client.resource.pojo.PackInfo;
import com.tacz.guns.api.item.IAttachment;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.api.item.builder.AttachmentItemBuilder;
import com.tacz.guns.api.item.nbt.AttachmentItemDataAccessor;
import com.tacz.guns.client.renderer.item.AttachmentItemRenderer;
import com.tacz.guns.client.resource.index.ClientAttachmentIndex;
import com.tacz.guns.inventory.tooltip.AttachmentItemTooltip;
import com.tacz.guns.resource.index.CommonAttachmentIndex;
import com.tacz.guns.util.ContentPackOrder;
import com.tacz.guns.fabric.registry.ItemProps;
import net.minecraft.client.Minecraft;
import com.tacz.guns.fabric.port.BlockEntityWithoutLevelRenderer;

import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import org.jetbrains.annotations.NotNull;

import javax.annotation.Nonnull;
import java.util.Comparator;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

import static com.tacz.guns.util.datafixer.AttachmentIdFix.updateAttachmentIdInTag;
import com.tacz.guns.fabric.port.IClientItemExtensions;

public class AttachmentItem extends Item implements AttachmentItemDataAccessor {
    public AttachmentItem() {
        super(ItemProps.of().stacksTo(1));
    }

    @Override
    @Nonnull
    public Component getName(@Nonnull ItemStack stack) {
        Identifier attachmentId = this.getAttachmentId(stack);
        Optional<ClientAttachmentIndex> attachmentIndex = TimelessAPI.getClientAttachmentIndex(attachmentId);
        if (attachmentIndex.isPresent()) {
            return Component.translatable(attachmentIndex.get().getName());
        }
        return super.getName(stack);
    }

    private static Comparator<Map.Entry<Identifier, CommonAttachmentIndex>> idNameSort() {
        return ContentPackOrder.<CommonAttachmentIndex>byNamespace().thenComparingInt(m -> m.getValue().getSort());
    }

    public static NonNullList<ItemStack> fillItemCategory(AttachmentType type) {
        NonNullList<ItemStack> stacks = NonNullList.create();
        TimelessAPI.getAllCommonAttachmentIndex().stream().sorted(idNameSort()).forEach(entry -> {
            if (entry.getValue().getPojo().isHidden()) {
                return;
            }
            if (type.equals(entry.getValue().getType())) {
                ItemStack itemStack = AttachmentItemBuilder.create().setId(entry.getKey()).build();
                if (!itemStack.isEmpty()) {
                    stacks.add(itemStack);
                }
            }
        });
        return stacks;
    }

    @Override
    @Nonnull
    public AttachmentType getType(ItemStack attachmentStack) {
        IAttachment iAttachment = IAttachment.getIAttachmentOrNull(attachmentStack);
        if (iAttachment != null) {
            Identifier id = iAttachment.getAttachmentId(attachmentStack);
            return TimelessAPI.getCommonAttachmentIndex(id).map(CommonAttachmentIndex::getType).orElse(AttachmentType.NONE);
        } else {
            return AttachmentType.NONE;
        }
    }

    /**
     * 26.4 删掉了 TooltipComponent 的客户端分发注册：
     * {@code ClientTooltipComponent.create(TooltipComponent)} 是 typeSwitch，只认
     * {@code BundleTooltip} / {@code ActivePlayersTooltip}，其余一律抛
     * {@code IllegalArgumentException: Unknown TooltipComponent}。
     * 自定义 tooltip 图形在这条路上已经不可能实现，先统一关掉；
     * 需要展示的信息改走 {@code appendHoverText} 的文本行。
     */
    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context,
                                net.minecraft.world.item.component.TooltipDisplay display,
                                Consumer<Component> tooltipOut, net.minecraft.world.item.TooltipFlag flag) {
        Identifier id = this.getAttachmentId(stack);
        AttachmentType type = this.getType(stack);
        TimelessAPI.getClientAttachmentIndex(id).ifPresent(index -> {
            String tooltipKey = index.getTooltipKey();
            if (tooltipKey != null) {
                for (String line : net.minecraft.client.resources.language.I18n.get(tooltipKey).split("\n")) {
                    tooltipOut.accept(Component.literal(line).withStyle(net.minecraft.ChatFormatting.GRAY));
                }
            }
            if (type == AttachmentType.SCOPE) {
                float[] zoom = index.getZoom();
                if (zoom != null && zoom.length > 0) {
                    String[] parts = new String[zoom.length];
                    for (int i = 0; i < zoom.length; i++) {
                        parts[i] = "x" + zoom[i];
                    }
                    tooltipOut.accept(Component.translatable("tooltip.tacz.attachment.zoom", String.join(", ", parts))
                            .withStyle(net.minecraft.ChatFormatting.GOLD));
                }
            }
        });
        PackInfo packInfo =
                ClientAssetsManager.INSTANCE.getPackInfo(id);
        if (packInfo != null) {
            tooltipOut.accept(Component.translatable(packInfo.getName())
                    .withStyle(net.minecraft.ChatFormatting.BLUE)
                    .withStyle(net.minecraft.ChatFormatting.ITALIC));
        }
    }

    @Override
    public Optional<TooltipComponent> getTooltipImage(ItemStack stack) {
        return Optional.empty();
    }

}
