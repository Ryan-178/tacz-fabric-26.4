package com.tacz.guns.item;

import com.tacz.guns.block.entity.GunPegboardBlockEntity;
import com.tacz.guns.block.GunPegboardBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import com.tacz.guns.fabric.port.DyeableLeatherItem;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class GunPegboardItem extends BlockItem implements DyeableLeatherItem {
    public GunPegboardItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        ItemStack stack = context.getItemInHand();
        int color = hasCustomColor(stack) ? getColor(stack) : -1;
        boolean inheritedColor = false;
        BlockPos placedPos = context.getClickedPos();
        BlockPos targetPos = placedPos.relative(context.getClickedFace().getOpposite());
        boolean linking = !context.replacingClickedOnBlock()
                && context.getPlayer() != null && !context.getPlayer().isShiftKeyDown()
                && context.getLevel().getBlockState(targetPos).getBlock() instanceof GunPegboardBlock;
        if (color < 0 && linking && context.getLevel().getBlockEntity(targetPos) instanceof GunPegboardBlockEntity target) {
            color = target.getColor();
            inheritedColor = color >= 0;
        }
        InteractionResult result = super.place(context);
        if (result.consumesAction() && context.getLevel().getBlockEntity(placedPos) instanceof GunPegboardBlockEntity pegboard
                && pegboard.getBlockState().is(getBlock())) {
            pegboard.setColor(color, inheritedColor);
        }
        return result;
    }

    @Override
    public void appendHoverText(ItemStack stack, net.minecraft.world.item.Item.TooltipContext context, net.minecraft.world.item.component.TooltipDisplay display, java.util.function.Consumer<Component> tooltipOut, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, tooltipOut, flag);
        tooltipOut.accept(Component.translatable("tooltip.tacz.gun_pegboard.dye").withStyle(ChatFormatting.GRAY));
        tooltipOut.accept(Component.translatable("tooltip.tacz.gun_pegboard.link_color").withStyle(ChatFormatting.GRAY));
    }
}
