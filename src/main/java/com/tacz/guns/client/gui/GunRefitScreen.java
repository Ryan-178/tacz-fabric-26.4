package com.tacz.guns.client.gui;

import com.tacz.guns.api.item.IAttachment;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.sound.SoundManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * 改装台界面。
 *
 * <p>左边是枪的六个附件槽（瞄具/枪口/枪托/握把/激光/扩容弹匣），右边是背包里能装上去的配件。
 * 点槽位卸载，点配件安装。所有改动都通过 {@code ClientMessageRefitGun} /
 * {@code ClientMessageUnloadAttachment} 交给服务端执行，客户端不直接改 {@link ItemStack}，
 * 所以多人服下也有完整的服务端校验。</p>
 */
public class GunRefitScreen extends Screen {
    /** 服务端说配件变了；界面在下一帧自己重读槽位。 */
    private static volatile boolean REFRESH_PENDING = false;

    /** 由 {@code ServerMessageRefreshRefitScreen} 调用。 */
    public static void requestRefresh() {
        REFRESH_PENDING = true;
    }

    /** 界面每帧取一次，取完清零。 */
    public static boolean consumeRefresh() {
        boolean pending = REFRESH_PENDING;
        REFRESH_PENDING = false;
        return pending;
    }

    private static final AttachmentType[] TYPES = {
            AttachmentType.SCOPE, AttachmentType.MUZZLE, AttachmentType.STOCK,
            AttachmentType.GRIP, AttachmentType.LASER, AttachmentType.EXTENDED_MAG
    };
    private static final int BG = 0xE0101010;
    private static final int BORDER = 0xFF8B8B8B;
    private static final int COLOR_TEXT = 0xFFE0E0E0;
    private static final int COLOR_DIM = 0xFF9A9A9A;
    private static final int COLOR_SLOT = 0xFF2A2A2A;
    private static final int COLOR_SLOT_HOVER = 0xFF3A6EA5;
    private static final int SLOT_SIZE = 20;
    private static final int ROW = 26;

    private int left;
    private int top;
    /** 发出请求后等待服务端回包，期间每隔几帧重建一次点击区域。 */
    private int refreshPending = 0;

    private final List<int[]> slotBoxes = new ArrayList<>();
    private final List<Integer> slotInventoryIndexes = new ArrayList<>();

    public GunRefitScreen() {
        super(Component.translatable("gui.tacz.gun_refit.title"));
    }

    private ItemStack gunStack() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = minecraft.player.getMainHandItem();
        return stack.getItem() instanceof IGun ? stack : ItemStack.EMPTY;
    }

    @Override
    protected void init() {
        this.left = (this.width - 320) / 2;
        this.top = (this.height - 200) / 2;
        rebuildSlotBoxes();
    }

    /** 重新计算两侧的点击区域（槽位 + 背包配件）。 */
    private void rebuildSlotBoxes() {
        slotBoxes.clear();
        slotInventoryIndexes.clear();
        Minecraft minecraft = Minecraft.getInstance();
        IGun gun = (IGun) gunStack().getItem();
        // 左列：六个固定槽位
        for (int i = 0; i < TYPES.length; i++) {
            slotBoxes.add(new int[]{this.left + 12, this.top + 28 + i * ROW, SLOT_SIZE, SLOT_SIZE});
            slotInventoryIndexes.add(-1 - i);
        }
        if (minecraft.player == null) {
            return;
        }
        // 右列：背包里所有兼容配件
        var inventory = minecraft.player.getInventory();
        int shown = 0;
        for (int slot = 0; slot < inventory.getContainerSize() && shown < 24; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!(stack.getItem() instanceof IAttachment attachment)) {
                continue;
            }
            AttachmentType type = attachment.getType(stack);
            if (type == null || type == AttachmentType.NONE) {
                continue;
            }
            slotBoxes.add(new int[]{this.left + 168, this.top + 28 + shown * ROW, SLOT_SIZE, SLOT_SIZE});
            slotInventoryIndexes.add(slot);
            shown++;
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        if (consumeRefresh() || refreshPending > 0) {
            if (refreshPending > 0) {
                refreshPending--;
            }
            rebuildSlotBoxes();
        }
        graphics.fill(this.left - 2, this.top - 2,
                this.left + 322, this.top + 202, BORDER);
        graphics.fill(this.left, this.top, this.left + 320, this.top + 200, BG);
        var font = this.font;
        graphics.text(font, this.title, this.left + 10, this.top + 8, COLOR_TEXT, false);
        graphics.text(font, Component.translatable("gui.tacz.gun_refit.inventory"),
                this.left + 166, this.top + 8, COLOR_DIM, false);

        ItemStack gun = gunStack();
        if (gun.isEmpty()) {
            graphics.text(font, Component.translatable("gui.tacz.gun_refit.no_gun"),
                    this.left + 12, this.top + 30, COLOR_DIM, false);
            return;
        }
        IGun iGun = (IGun) gun.getItem();
        double mouseX = graphics.mouseX();
        double mouseY = graphics.mouseY();

        // 中间：手持枪的放大图标。物品绘制会走 ItemModel -> BedrockSpecialRenderer，
        // 所以这里放大 5 倍画出来的就是那把枪的 bedrock 模型，而不是一个通用占位图标。
        int previewX = this.left + 60;
        int previewY = this.top + 60;
        graphics.pose().pushMatrix();
        graphics.pose().translate(previewX, previewY);
        graphics.pose().scale(5.0F, 5.0F);
        graphics.item(gun, -8, -8);
        graphics.pose().popMatrix();

        for (int i = 0; i < slotBoxes.size(); i++) {
            int[] box = slotBoxes.get(i);
            int invIndex = slotInventoryIndexes.get(i);
            boolean hovered = mouseX >= box[0] && mouseX <= box[0] + box[2]
                    && mouseY >= box[1] && mouseY <= box[1] + box[3];
            graphics.fill(box[0], box[1], box[0] + box[2], box[1] + box[3],
                    hovered ? COLOR_SLOT_HOVER : COLOR_SLOT);
            if (invIndex < 0) {
                // 槽位：画已装配件图标，右侧写名字
                AttachmentType type = TYPES[-1 - invIndex];
                ItemStack installed = iGun.getAttachment(gun, type);
                if (!installed.isEmpty()) {
                    graphics.item(installed, box[0] + 2, box[1] + 2);
                }
                String label = type.name().toLowerCase() + ": "
                        + (installed.isEmpty() ? "-" : installed.getHoverName().getString());
                graphics.text(font, label, box[0] + box[2] + 6, box[1] + 4,
                        installed.isEmpty() ? COLOR_DIM : COLOR_TEXT, false);
            } else if (this.minecraft.player != null) {
                ItemStack stack = this.minecraft.player.getInventory().getItem(invIndex);
                graphics.item(stack, box[0] + 2, box[1] + 2);
                graphics.text(font, stack.getHoverName(), box[0] + box[2] + 6, box[1] + 4, COLOR_TEXT, false);
            }
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        for (int i = 0; i < slotBoxes.size(); i++) {
            int[] box = slotBoxes.get(i);
            if (mouseX < box[0] || mouseX > box[0] + box[2] || mouseY < box[1] || mouseY > box[1] + box[3]) {
                continue;
            }
            int invIndex = slotInventoryIndexes.get(i);
            ItemStack gun = gunStack();
            if (gun.isEmpty()) {
                return true;
            }
            IGun iGun = (IGun) gun.getItem();
            if (invIndex < 0) {
                AttachmentType type = TYPES[-1 - invIndex];
                if (!iGun.getAttachment(gun, type).isEmpty()) {
                    // 交给服务端卸，客户端只发请求。
                    com.tacz.guns.network.NetworkHandler.sendToServer(
                            new com.tacz.guns.network.message.ClientMessageUnloadAttachment(type));
                    refreshPending = 4;
                }
                return true;
            }
            if (this.minecraft.player == null) {
                return true;
            }
            ItemStack attachment = this.minecraft.player.getInventory().getItem(invIndex);
            if (attachment.isEmpty() || !(attachment.getItem() instanceof IAttachment)) {
                return true;
            }
            if (!iGun.allowAttachment(gun, attachment)) {
                return true;
            }
            // 同类型旧件的替换由服务端在 ClientMessageRefitGun 里完成。
            AttachmentType type = ((IAttachment) attachment.getItem()).getType(attachment);
            com.tacz.guns.network.NetworkHandler.sendToServer(new com.tacz.guns.network.message.ClientMessageRefitGun(
                    invIndex, this.minecraft.player.getInventory().getSelectedSlot(), type));
            refreshPending = 4;
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
