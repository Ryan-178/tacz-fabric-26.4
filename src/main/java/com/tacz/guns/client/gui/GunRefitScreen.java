package com.tacz.guns.client.gui;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IAttachment;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.client.resource.index.ClientAttachmentIndex;
import com.tacz.guns.client.resource.index.ClientIndexManager;
import com.tacz.guns.client.resource.pojo.LaserConfig;
import com.tacz.guns.network.NetworkHandler;
import com.tacz.guns.network.message.ClientMessageInstallVirtualAttachment;
import com.tacz.guns.network.message.ClientMessageLaserColor;
import com.tacz.guns.network.message.ClientMessageRefitGun;
import com.tacz.guns.network.message.ClientMessageSetAttachmentVariant;
import com.tacz.guns.network.message.ClientMessageSetSlotAdapter;
import com.tacz.guns.network.message.ClientMessageUnloadAttachment;
import com.tacz.guns.resource.index.CommonAttachmentIndex;
import com.tacz.guns.util.SlotAdapterHelper;
import com.tacz.guns.util.VariantHelper;
import com.tacz.guns.util.VirtualOemAttachment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 改装台界面。
 *
 * <p>左列六个附件槽（左键卸载、右键切换配件变体），槽位旁的小按钮分别是：</p>
 * <ul>
 *   <li>颜色块（L）：循环切换激光颜色，只在激光配件允许改色时显示；</li>
 *   <li>A：循环切换该槽位的皮轨转接器（适配器）；</li>
 *   <li>V：循环切换配件变体（同右键槽位）。</li>
 * </ul>
 * <p>右列列出背包里能用的配件，以及枪械自带的虚拟 OEM 配件。所有改动只发请求，
 * 由服务端校验后执行并回包刷新。</p>
 */
public class GunRefitScreen extends Screen {
    private static volatile boolean REFRESH_PENDING = false;

    public static void requestRefresh() {
        REFRESH_PENDING = true;
    }

    public static boolean consumeRefresh() {
        boolean pending = REFRESH_PENDING;
        REFRESH_PENDING = false;
        return pending;
    }

    private static final AttachmentType[] TYPES = {
            AttachmentType.SCOPE, AttachmentType.MUZZLE, AttachmentType.STOCK,
            AttachmentType.GRIP, AttachmentType.LASER, AttachmentType.EXTENDED_MAG
    };
    private static final int[] LASER_PALETTE = {
            0xFFFF0000, 0xFF00FF00, 0xFF00FFFF, 0xFFFFFF00,
            0xFFFF00FF, 0xFF0000FF, 0xFFFFFFFF
    };
    private static final int BG = 0xE0101010;
    private static final int BORDER = 0xFF8B8B8B;
    private static final int COLOR_TEXT = 0xFFE0E0E0;
    private static final int COLOR_DIM = 0xFF9A9A9A;
    private static final int COLOR_SLOT = 0xFF2A2A2A;
    private static final int COLOR_SLOT_HOVER = 0xFF3A6EA5;
    private static final int COLOR_BUTTON = 0xFF303030;
    private static final int COLOR_BUTTON_HOVER = 0xFF4A6A8A;
    private static final int SLOT_SIZE = 20;
    private static final int ROW = 26;
    /** 面板尺寸（逻辑像素）：上方留 88 像素给枪模预览，右侧列 7 行 × 26。 */
    private static final int PANEL_W = 420;
    private static final int PANEL_H = 286;
    /** 配件行起始 Y（标题 + 预览区）。 */
    private static final int ROWS_TOP = 96;
    /** 右侧背包/虚拟配件列表的 X 偏移（紧挨预览区右侧）。 */
    private static final int RIGHT_X = 264;

    private static final int KIND_SLOT = 0;
    private static final int KIND_INVENTORY = 1;
    private static final int KIND_LASER = 2;
    private static final int KIND_VARIANT = 3;
    private static final int KIND_ADAPTER = 4;
    private static final int KIND_VIRTUAL = 5;

    private static final class Box {
        final int x;
        final int y;
        final int w;
        final int h;
        final int kind;
        final int arg;
        final int arg2;
        final ItemStack stack;

        Box(int x, int y, int w, int h, int kind, int arg, int arg2, ItemStack stack) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            this.kind = kind;
            this.arg = arg;
            this.arg2 = arg2;
            this.stack = stack;
        }
    }

    private static final int RIGHT_ROWS = 7;

    private int left;
    private int top;
    private int refreshPending = 0;
    private int rightScroll = 0;
    private int rightCandidateCount = 0;
    private final List<Box> boxes = new ArrayList<>();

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
        this.left = (this.width - PANEL_W) / 2;
        this.top = (this.height - PANEL_H) / 2;
        rebuildBoxes();
    }

    private void rebuildBoxes() {
        boxes.clear();
        ItemStack gun = gunStack();
        for (int i = 0; i < TYPES.length; i++) {
            int y = this.top + ROWS_TOP + i * ROW;
            boxes.add(new Box(this.left + 12, y, SLOT_SIZE, SLOT_SIZE, KIND_SLOT, i, 0, ItemStack.EMPTY));
            boxes.add(new Box(this.left + 128, y + 2, 16, 16, KIND_LASER, i, 0, ItemStack.EMPTY));
            boxes.add(new Box(this.left + 146, y + 2, 16, 16, KIND_ADAPTER, i, 0, ItemStack.EMPTY));
            boxes.add(new Box(this.left + 164, y + 2, 16, 16, KIND_VARIANT, i, 0, ItemStack.EMPTY));
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || gun.isEmpty()) {
            rightCandidateCount = 0;
            rightScroll = 0;
            return;
        }
        IGun iGun = (IGun) gun.getItem();
        var inventory = minecraft.player.getInventory();
        List<Box> candidates = new ArrayList<>();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!(stack.getItem() instanceof IAttachment attachment)) {
                continue;
            }
            AttachmentType type = attachment.getType(stack);
            if (type == null || type == AttachmentType.NONE || !iGun.allowAttachment(gun, stack)) {
                continue;
            }
            candidates.add(new Box(this.left + RIGHT_X, 0, SLOT_SIZE, SLOT_SIZE,
                    KIND_INVENTORY, slot, 0, stack));
        }
        // 枪械自带的虚拟 OEM 配件。
        Identifier gunId = iGun.getGunId(gun);
        TimelessAPI.getCommonGunIndex(gunId).ifPresent(index -> {
            for (AttachmentType type : TYPES) {
                var builtIn = index.getGunData().getBuiltInAttachments().get(type);
                if (builtIn == null) {
                    continue;
                }
                for (Identifier attachmentId : builtIn.getAttachments()) {
                    if (!VirtualOemAttachment.shouldShowIcon(gunId, attachmentId, type)) {
                        continue;
                    }
                    ItemStack virtualStack = com.tacz.guns.api.item.builder.AttachmentItemBuilder.create()
                            .setId(attachmentId).build();
                    candidates.add(new Box(this.left + RIGHT_X, 0, SLOT_SIZE, SLOT_SIZE,
                            KIND_VIRTUAL, type.ordinal(), 0, virtualStack));
                }
            }
        });
        rightCandidateCount = candidates.size();
        int maxScroll = Math.max(0, rightCandidateCount - RIGHT_ROWS);
        rightScroll = Math.max(0, Math.min(rightScroll, maxScroll));
        int end = Math.min(rightCandidateCount, rightScroll + RIGHT_ROWS);
        for (int i = rightScroll; i < end; i++) {
            Box b = candidates.get(i);
            boxes.add(new Box(b.x, this.top + ROWS_TOP + (i - rightScroll) * ROW, b.w, b.h,
                    b.kind, b.arg, b.arg2, b.stack));
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (mouseX >= this.left + RIGHT_X - 4 && mouseX <= this.left + PANEL_W
                && mouseY >= this.top + ROWS_TOP - 4 && mouseY <= this.top + PANEL_H) {
            int delta = scrollY > 0 ? -1 : (scrollY < 0 ? 1 : 0);
            if (delta != 0) {
                int maxScroll = Math.max(0, rightCandidateCount - RIGHT_ROWS);
                int next = Math.max(0, Math.min(maxScroll, rightScroll + delta));
                if (next != rightScroll) {
                    rightScroll = next;
                    rebuildBoxes();
                }
            }
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        if (consumeRefresh() || refreshPending > 0) {
            if (refreshPending > 0) {
                refreshPending--;
            }
            rebuildBoxes();
        }
        graphics.fill(this.left - 2, this.top - 2,
                this.left + PANEL_W + 2, this.top + PANEL_H + 2, BORDER);
        graphics.fill(this.left, this.top, this.left + PANEL_W, this.top + PANEL_H, BG);
        var font = this.font;
        graphics.text(font, this.title, this.left + 10, this.top + 8, COLOR_TEXT, false);
        graphics.text(font, Component.translatable("gui.tacz.gun_refit.inventory"),
                this.left + RIGHT_X - 2, this.top + 8, COLOR_DIM, false);

        ItemStack gun = gunStack();
        if (gun.isEmpty()) {
            graphics.text(font, Component.translatable("gui.tacz.gun_refit.no_gun"),
                    this.left + 12, this.top + 50, COLOR_DIM, false);
            return;
        }
        IGun iGun = (IGun) gun.getItem();
        double mouseX = graphics.mouseX();
        double mouseY = graphics.mouseY();

        graphics.pose().pushMatrix();
        graphics.pose().translate(this.left + 64, this.top + 58);
        graphics.pose().scale(3.0F, 3.0F);
        graphics.item(gun, -8, -8);
        graphics.pose().popMatrix();
        graphics.text(font, gun.getHoverName(), this.left + 104, this.top + 52, COLOR_TEXT, false);

        for (Box box : boxes) {
            boolean hovered = mouseX >= box.x && mouseX <= box.x + box.w
                    && mouseY >= box.y && mouseY <= box.y + box.h;
            switch (box.kind) {
                case KIND_SLOT -> {
                    AttachmentType type = TYPES[box.arg];
                    ItemStack installed = iGun.getAttachment(gun, type);
                    graphics.fill(box.x, box.y, box.x + box.w, box.y + box.h,
                            hovered ? COLOR_SLOT_HOVER : COLOR_SLOT);
                    if (!installed.isEmpty()) {
                        graphics.item(installed, box.x + 2, box.y + 2);
                    }
                    String label = type.name().toLowerCase() + ": "
                            + (installed.isEmpty() ? "-" : installed.getHoverName().getString());
                    graphics.text(font, fit(font, label, 84), box.x + box.w + 4, box.y + 6,
                            installed.isEmpty() ? COLOR_DIM : COLOR_TEXT, false);
                }
                case KIND_INVENTORY -> {
                    graphics.fill(box.x, box.y, box.x + box.w, box.y + box.h,
                            hovered ? COLOR_SLOT_HOVER : COLOR_SLOT);
                    graphics.item(box.stack, box.x + 2, box.y + 2);
                    graphics.text(font, fit(font, box.stack.getHoverName().getString(), 124),
                            box.x + box.w + 4, box.y + 6, COLOR_TEXT, false);
                }
                case KIND_VIRTUAL -> {
                    graphics.fill(box.x, box.y, box.x + box.w, box.y + box.h,
                            hovered ? COLOR_SLOT_HOVER : COLOR_SLOT);
                    graphics.item(box.stack, box.x + 2, box.y + 2);
                    graphics.text(font, fit(font, box.stack.getHoverName().getString(), 124),
                            box.x + box.w + 4, box.y + 6, COLOR_TEXT, false);
                }
                case KIND_LASER -> {
                    if (TYPES[box.arg] != AttachmentType.LASER) {
                        break;
                    }
                    int color = currentLaserColor(gun, iGun);
                    boolean canEdit = canEditLaser(gun, iGun);
                    if (color != 0) {
                        graphics.fill(box.x, box.y, box.x + box.w, box.y + box.h, 0xFF000000 | (color & 0xFFFFFF));
                        graphics.fill(box.x, box.y, box.x + box.w, box.y + 1, hovered ? 0xFFFFFFFF : 0xFF606060);
                    }
                    if (canEdit) {
                        graphics.text(font, "L", box.x + 5, box.y + 4, COLOR_TEXT, false);
                    }
                }
                case KIND_ADAPTER -> {
                    if (SlotAdapterHelper.getAvailableSlotAdapters(gun, TYPES[box.arg]).isEmpty()) {
                        break;
                    }
                    graphics.fill(box.x, box.y, box.x + box.w, box.y + box.h,
                            hovered ? COLOR_BUTTON_HOVER : COLOR_BUTTON);
                    graphics.text(font, "A", box.x + 5, box.y + 4, COLOR_TEXT, false);
                }
                case KIND_VARIANT -> {
                    graphics.fill(box.x, box.y, box.x + box.w, box.y + box.h,
                            hovered ? COLOR_BUTTON_HOVER : COLOR_BUTTON);
                    graphics.text(font, "V", box.x + 5, box.y + 4, COLOR_TEXT, false);
                }
                default -> { }
            }
        }
        if (rightCandidateCount > RIGHT_ROWS) {
            int trackX = this.left + PANEL_W - 6;
            int trackY = this.top + ROWS_TOP;
            int trackH = RIGHT_ROWS * ROW;
            graphics.fill(trackX, trackY, trackX + 2, trackY + trackH, 0xFF303030);
            int thumbH = Math.max(10, trackH * RIGHT_ROWS / rightCandidateCount);
            int maxScroll = rightCandidateCount - RIGHT_ROWS;
            int thumbY = trackY + (maxScroll <= 0 ? 0 : (trackH - thumbH) * rightScroll / maxScroll);
            graphics.fill(trackX, thumbY, trackX + 2, thumbY + thumbH, 0xFF9A9A9A);
        }
    }

    /** 按像素宽度截断文本并补省略号，避免长配件名压住右侧 A/V 按钮或越出面板。 */
    private static String fit(Font font, String text, int maxWidth) {
        if (font.width(text) <= maxWidth) {
            return text;
        }
        String dots = "...";
        int budget = Math.max(0, maxWidth - font.width(dots));
        return font.plainSubstrByWidth(text, budget) + dots;
    }

    private boolean canEditLaser(ItemStack gun, IGun iGun) {
        ItemStack installed = iGun.getAttachment(gun, AttachmentType.LASER);
        IAttachment attachment = IAttachment.getIAttachmentOrNull(installed);
        if (attachment == null) {
            return false;
        }
        Identifier id = attachment.getAttachmentId(installed);
        return TimelessAPI.getClientAttachmentIndex(id)
                .map(ClientAttachmentIndex::getDisplay)
                .map(d -> d.getLaserConfig())
                .map(LaserConfig::canEdit)
                .orElse(false);
    }

    private int currentLaserColor(ItemStack gun, IGun iGun) {
        ItemStack installed = iGun.getAttachment(gun, AttachmentType.LASER);
        IAttachment attachment = IAttachment.getIAttachmentOrNull(installed);
        if (attachment == null) {
            return 0;
        }
        if (attachment.hasCustomLaserColor(installed)) {
            return attachment.getLaserColor(installed);
        }
        Identifier id = attachment.getAttachmentId(installed);
        return TimelessAPI.getClientAttachmentIndex(id)
                .map(ClientAttachmentIndex::getDisplay)
                .map(d -> d.getLaserConfig())
                .map(LaserConfig::getDefaultColor)
                .orElse(0xFFFF0000);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        for (Box box : boxes) {
            // 右侧候选行整行可点（不只是图标格子）：点到名字也按该配件处理，体验对齐上游列表。
            int hitRight = box.kind == KIND_INVENTORY || box.kind == KIND_VIRTUAL
                    ? box.x + (PANEL_W - RIGHT_X) - 4
                    : box.x + box.w;
            if (mouseX < box.x || mouseX > hitRight || mouseY < box.y || mouseY > box.y + box.h) {
                continue;
            }
            ItemStack gun = gunStack();
            if (gun.isEmpty()) {
                return true;
            }
            IGun iGun = (IGun) gun.getItem();
            int gunSlot = this.minecraft.player == null ? -1 : this.minecraft.player.getInventory().getSelectedSlot();
            switch (box.kind) {
                case KIND_SLOT -> {
                    AttachmentType type = TYPES[box.arg];
                    ItemStack installed = iGun.getAttachment(gun, type);
                    if (event.isRightMouse() && !installed.isEmpty()) {
                        cycleVariant(gunSlot, type, installed);
                    } else if (!event.isRightMouse() && !installed.isEmpty()) {
                        NetworkHandler.sendToServer(new ClientMessageUnloadAttachment(type));
                        refreshPending = 4;
                    }
                    return true;
                }
                case KIND_INVENTORY -> {
                    if (this.minecraft.player == null) {
                        return true;
                    }
                    ItemStack attachment = box.stack;
                    if (attachment.isEmpty() || !(attachment.getItem() instanceof IAttachment) || !iGun.allowAttachment(gun, attachment)) {
                        return true;
                    }
                    AttachmentType type = ((IAttachment) attachment.getItem()).getType(attachment);
                    NetworkHandler.sendToServer(new ClientMessageRefitGun(box.arg, gunSlot, type));
                    refreshPending = 4;
                    return true;
                }
                case KIND_VIRTUAL -> {
                    AttachmentType type = AttachmentType.values()[box.arg];
                    IAttachment iAttachment = IAttachment.getIAttachmentOrNull(box.stack);
                    if (iAttachment == null) {
                        return true;
                    }
                    Identifier id = iAttachment.getAttachmentId(box.stack);
                    NetworkHandler.sendToServer(new ClientMessageInstallVirtualAttachment(gunSlot, type, id));
                    refreshPending = 4;
                    return true;
                }
                case KIND_LASER -> {
                    AttachmentType type = TYPES[box.arg];
                    if (type != AttachmentType.LASER || !canEditLaser(gun, iGun)) {
                        return true;
                    }
                    int current = currentLaserColor(gun, iGun);
                    int nextIndex = 0;
                    for (int i = 0; i < LASER_PALETTE.length; i++) {
                        if ((LASER_PALETTE[i] & 0xFFFFFF) == (current & 0xFFFFFF)) {
                            nextIndex = (i + 1) % LASER_PALETTE.length;
                            break;
                        }
                    }
                    NetworkHandler.sendToServer(new ClientMessageLaserColor(gun, gunSlot, AttachmentType.LASER, LASER_PALETTE[nextIndex]));
                    refreshPending = 4;
                    return true;
                }
                case KIND_VARIANT -> {
                    AttachmentType type = TYPES[box.arg];
                    ItemStack installed = iGun.getAttachment(gun, type);
                    if (!installed.isEmpty()) {
                        cycleVariant(gunSlot, type, installed);
                    }
                    return true;
                }
                case KIND_ADAPTER -> {
                    AttachmentType type = TYPES[box.arg];
                    cycleAdapter(gun, iGun, gunSlot, type);
                    return true;
                }
                default -> { }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    private void cycleVariant(int gunSlot, AttachmentType type, ItemStack installed) {
        IAttachment iAttachment = IAttachment.getIAttachmentOrNull(installed);
        if (iAttachment == null) {
            return;
        }
        Identifier attachmentId = iAttachment.getAttachmentId(installed);
        List<Identifier> variantIds = new ArrayList<>();
        variantIds.add(null); // 默认外观
        for (Map.Entry<Identifier, ?> entry : ClientIndexManager.getAllAttachmentVariantEntries()) {
            var index = (com.tacz.guns.client.resource.index.ClientAttachmentVariantIndex) entry.getValue();
            if (index.appliesTo(attachmentId)) {
                variantIds.add(entry.getKey());
            }
        }
        Identifier current = VariantHelper.getVariant(installed);
        int next = 0;
        for (int i = 0; i < variantIds.size(); i++) {
            Identifier candidate = variantIds.get(i);
            if ((candidate == null && current == null) || (candidate != null && candidate.equals(current))) {
                next = (i + 1) % variantIds.size();
                break;
            }
        }
        NetworkHandler.sendToServer(new ClientMessageSetAttachmentVariant(gunSlot, type, variantIds.get(next)));
        refreshPending = 4;
    }

    private void cycleAdapter(ItemStack gun, IGun iGun, int gunSlot, AttachmentType type) {
        List<Map.Entry<Identifier, com.tacz.guns.resource.index.CommonSlotAdapterIndex>> adapters =
                SlotAdapterHelper.getAvailableSlotAdapters(gun, type);
        if (adapters.isEmpty()) {
            return;
        }
        Identifier current = SlotAdapterHelper.getSlotAdapter(gun, type);
        int next = 0; // 0 表示不挂转接器
        for (int i = 0; i < adapters.size(); i++) {
            if (adapters.get(i).getKey().equals(current)) {
                next = i + 1;
                break;
            }
        }
        Identifier selected = next >= adapters.size() ? null : adapters.get(next).getKey();
        NetworkHandler.sendToServer(new ClientMessageSetSlotAdapter(gunSlot, type, selected));
        refreshPending = 4;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
