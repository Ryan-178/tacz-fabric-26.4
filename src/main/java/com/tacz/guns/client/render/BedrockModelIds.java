package com.tacz.guns.client.render;

import com.tacz.guns.fabric.port.StackData;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/**
 * 物品到 bedrock 模型的映射。
 *
 * <p>1.20.1 里模型 id 存在物品 NBT 的 {@code GunId} / {@code BlockId} 上，
 * 由各自的渲染器读取。这里统一成一个入口：先看 {@code BedrockModel} 标签，
 * 再回落到注册名同名模型，最后用调用方给的默认值。</p>
 */
public final class BedrockModelIds {
    public static final String TAG = "BedrockModel";

    private BedrockModelIds() {
    }

    /**
     * 物品 → 模型 id 的正式入口：优先用枪包 display json 里写的 {@code "model"}。
     *
     * <p>枪是 {@code display/guns/<枪名>_display.json}，弹药是 {@code display/ammo/<弹药名>_display.json}，
     * 配件是 {@code display/attachments/<配件名>_display.json}。枪的 display 挂在枪索引上，
     * 其余走 {@link com.tacz.guns.client.resource.index.ClientIndexManager} 的通用表。</p>
     *
     * <p>这条路必须排在「items json 里声明的默认模型」前面：{@code modern_kinetic_gun} 一个物品
     * 对应 70 把枪，默认模型只能是其中一把，不能拿来当所有枪的外形。</p>
     */
    public static Identifier ofItem(ItemStack stack, Identifier fallback) {
        if (stack == null || stack.isEmpty()) {
            return fallback;
        }
        if (stack.getItem() instanceof com.tacz.guns.api.item.IGun) {
            com.tacz.guns.client.resource.GunDisplayInstance display =
                    com.tacz.guns.api.TimelessAPI.getGunDisplay(stack).orElse(null);
            if (display != null && display.getModel() != null) {
                return display.getModel();
            }
        }
        if (stack.getItem() instanceof com.tacz.guns.api.item.IAmmo ammo) {
            Identifier id = com.tacz.guns.client.resource.index.ClientIndexManager.getDisplayModel(ammo.getAmmoId(stack));
            if (id != null) {
                return id;
            }
        }
        if (stack.getItem() instanceof com.tacz.guns.api.item.IAttachment attachment) {
            Identifier id = com.tacz.guns.client.resource.index.ClientIndexManager.getDisplayModel(attachment.getAttachmentId(stack));
            if (id != null) {
                return id;
            }
        }
        if (stack.getItem() instanceof net.minecraft.world.item.BlockItem blockItem) {
            Identifier blockId = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem());
            Identifier id = com.tacz.guns.client.resource.index.ClientIndexManager.getDisplayModel(blockId);
            if (id != null) {
                return id;
            }
        }
        return of(stack, fallback, false);
    }

    /**
     * 物品渲染参数的正式入口：3D 模型优先，没有 3D 模型的配件退回槽位平面图。
     *
     * <p>{@code tacz:attachment} 是个抽象物品，130 个配件共用它；没模型的配件如果走
     * 「注册名同名模型」兜底，会全部落到同一个不存在的 {@code tacz:attachment} 上，
     * 表现就是创造栏里一片同样的图标。</p>
     */
    public static com.tacz.guns.client.render.ItemRenderArg argOf(ItemStack stack, net.minecraft.resources.Identifier fallback) {
        if (stack == null || stack.isEmpty()) {
            return new com.tacz.guns.client.render.ItemRenderArg(fallback, null, false, null);
        }
        net.minecraft.resources.Identifier flat = null;
        net.minecraft.resources.Identifier model = null;
        if (stack.getItem() instanceof com.tacz.guns.api.item.IGun) {
            com.tacz.guns.client.resource.GunDisplayInstance display =
                    com.tacz.guns.api.TimelessAPI.getGunDisplay(stack).orElse(null);
            if (display != null) {
                model = display.getModel();
                // 枪的槽位图原始内容是 64x64 里的一条细长枪身，直接画会细到看不见。
                // 构建期已把每张 slot 图裁到内容框、补成正方形并放大到 64x64 存进 slot_icon，
                // 这里改用那份居中方形图，图标才像 TACZ 那样饱满。
                flat = toTextureFile(identifierOf(display.getSlotTexture(), "gun/slot/", "gun/slot_icon/"));
            }
        } else if (stack.getItem() instanceof com.tacz.guns.api.item.IAmmo ammo) {
            net.minecraft.resources.Identifier id = ammo.getAmmoId(stack);
            model = com.tacz.guns.client.resource.index.ClientIndexManager.getDisplayModel(id);
            flat = toTextureFile(com.tacz.guns.client.resource.index.ClientIndexManager.getDisplaySlot(id));
        } else if (stack.getItem() instanceof com.tacz.guns.api.item.IAttachment attachment) {
            net.minecraft.resources.Identifier id = attachment.getAttachmentId(stack);
            model = com.tacz.guns.client.resource.index.ClientIndexManager.getDisplayModel(id);
            flat = toTextureFile(com.tacz.guns.client.resource.index.ClientIndexManager.getDisplaySlot(id));
            if (flat == null && id != null) {
                flat = toTextureFile(net.minecraft.resources.Identifier.fromNamespaceAndPath(
                        id.getNamespace(), "attachment/slot/" + id.getPath()));
            }
        } else if (stack.getItem() instanceof net.minecraft.world.item.BlockItem) {
            net.minecraft.resources.Identifier blockId = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem());
            model = com.tacz.guns.client.resource.index.ClientIndexManager.getDisplayModel(blockId);
            flat = toTextureFile(com.tacz.guns.client.resource.index.ClientIndexManager.getDisplaySlot(blockId));
        }
        if (model == null) {
            model = ofItem(stack, fallback);
        }
        if (flat == null) {
            flat = toTextureFile(textureOf(stack));
        }
        return new com.tacz.guns.client.render.ItemRenderArg(model, flat, false, stack);
    }

    /** display 里写的贴图 id（{@code tacz:gun/uv/ak47}），没有就返回 null。 */
    public static Identifier textureOf(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        if (stack.getItem() instanceof com.tacz.guns.api.item.IGun) {
            return com.tacz.guns.api.TimelessAPI.getGunDisplay(stack)
                    .map(com.tacz.guns.client.resource.GunDisplayInstance::getTexture).orElse(null);
        }
        if (stack.getItem() instanceof com.tacz.guns.api.item.IAmmo ammo) {
            return com.tacz.guns.client.resource.index.ClientIndexManager.getDisplayTexture(ammo.getAmmoId(stack));
        }
        if (stack.getItem() instanceof com.tacz.guns.api.item.IAttachment attachment) {
            return com.tacz.guns.client.resource.index.ClientIndexManager.getDisplayTexture(attachment.getAttachmentId(stack));
        }
        if (stack.getItem() instanceof net.minecraft.world.item.BlockItem) {
            return com.tacz.guns.client.resource.index.ClientIndexManager.getDisplayTexture(
                    net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()));
        }
        return null;
    }

    /** display 的贴图 id 是相对 {@code textures/} 的路径，要补前缀和后缀才是真正的文件。 */
    /** 把 {@code tacz:gun/slot/ak47} 之类的路径前缀换成另一套目录。 */
    private static Identifier identifierOf(Identifier id, String fromPrefix, String toPrefix) {
        if (id == null) {
            return null;
        }
        String path = id.getPath();
        if (path.startsWith(fromPrefix)) {
            return Identifier.fromNamespaceAndPath(id.getNamespace(), toPrefix + path.substring(fromPrefix.length()));
        }
        return id;
    }

    public static Identifier toTextureFile(Identifier textureId) {
        if (textureId == null) {
            return null;
        }
        String path = textureId.getPath();
        if (path.startsWith("textures/")) {
            return textureId;
        }
        return Identifier.fromNamespaceAndPath(textureId.getNamespace(),
                "textures/" + path + (path.endsWith(".png") ? "" : ".png"));
    }

    public static Identifier of(ItemStack stack, Identifier fallback) {
        return of(stack, fallback, false);
    }

    /**
     * @param preferFallback 为 true 时，items json 里声明的模型优先于「注册名同名模型」。
     *                       物品 id 与模型 id 不同名时必须用这个分支（例如枪械物品统一叫
     *                       {@code modern_kinetic_gun}，模型才是具体枪型）。
     */
    public static Identifier of(ItemStack stack, Identifier fallback, boolean preferFallback) {
        CompoundTag tag = StackData.getTag(stack);
        if (tag != null) {
            String explicit = tag.getStringOr(TAG, "");
            if (!explicit.isEmpty()) {
                Identifier parsed = Identifier.tryParse(explicit);
                if (parsed != null) {
                    return parsed;
                }
            }
        }
        if (preferFallback && fallback != null) {
            return fallback;
        }
        Identifier registryName = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (registryName != null) {
            return Identifier.fromNamespaceAndPath(registryName.getNamespace(), registryName.getPath());
        }
        return fallback;
    }
}
