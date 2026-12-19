package com.tacz.guns.client.render;

import com.github.mcmodderanchor.simplebedrockmodel.v1.common.model.BedrockModel;
import com.github.mcmodderanchor.simplebedrockmodel.v1.resource.BedrockModelResourceSet;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3fc;

import java.util.function.Consumer;

/**
 * 26.4 的物品自定义渲染入口。
 *
 * <p>1.20.1 走 {@code BlockEntityWithoutLevelRenderer}（在 26.4 已被删除），
 * 现在改成 {@link SpecialModelRenderer}：物品模型在 {@code ItemStackRenderState} 上挂一层
 * {@code setupSpecialModel(renderer, 参数)}，绘制时由渲染器回调 {@link #submit}。</p>
 *
 * <p>参数是 bedrock 模型 id，绘制时按 id 从 {@link BedrockModelResourceSet} 取已烘焙的模型。</p>
 */
public class BedrockSpecialRenderer implements SpecialModelRenderer<ItemRenderArg> {
    private final Identifier defaultModel;

    public BedrockSpecialRenderer(Identifier defaultModel) {
        this.defaultModel = defaultModel;
    }

    @Override
    public void submit(ItemRenderArg arg, PoseStack poseStack, SubmitNodeCollector collector,
                       int light, int overlay, boolean foil, int outlineColor) {
        // GUI 图标一律用枪包自带的 slot 平面图：TACZ 原本就是 2D 图标，
        // 3D 模型正对着镜头只能看到枪托/镜筒端面，既认不出也填不满格子。
        // 第一人称由 GunFirstPersonRenderer 接管（mixin 会取消原版手部绘制），
        // 这里再画一遍会出「同一把枪/同一个瞄具出现两次」，其中一份还贴在摄像机上。
        if (arg != null && (arg.context() == net.minecraft.world.item.ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
                || arg.context() == net.minecraft.world.item.ItemDisplayContext.FIRST_PERSON_LEFT_HAND)) {
            return;
        }
        if (arg != null && arg.gui() && arg.flatTexture() != null) {
            RenderType flatType = RenderTypes.entityCutout(arg.flatTexture(), false);
            // 26.4 的 GUI 图集坐标：原点是格子左上角，1 单位 = 32 像素，Y 轴朝下（矩阵里 y 缩放为负）。
            // 所以先把顶点挪半格到格子中心，再按 1 单位 = 1 格画，图标才正好铺满且居中。
            poseStack.translate(0.5F, 0.5F, 0.0F);
            poseStack.scale(1.0F, 1.0F, 1.0F);
            BedrockRender.submit(collector, poseStack, flatType,
                    (pose, consumer) -> submitFlatIcon(pose, consumer, light, overlay));
            return;
        }
        // arg 存在但 model 为 null，表示这个物品只有平面图标（无 3D 模型的配件），
        // 必须走下面的平面分支；退到 defaultModel 会把整把枪的模型画进配件格子里。
        Identifier id = arg == null ? defaultModel : arg.model();
        if (id != null) {
            com.tacz.guns.client.model.AnimatedBedrockModel animated =
                    com.tacz.guns.client.model.AnimatedModelCache.get(id);
            if (animated != null) {
                BedrockModel model = animated.getModel();
                RenderType renderType = RenderTypes.entityCutout(textureOf(id), false);
                // GUI/物品展示的坐标系原点在包围盒中心，而 bedrock 模型的原点是作者放枪的位置
                // （通常在握把处）。这里把几何包围盒的中心平移到原点，图标才会正正地落在格子中间。
                net.minecraft.world.phys.AABB box = model.getGeometryBounds();
                poseStack.pushPose();
                // 第三人称分支：不做包围盒居中，枪直接画在手掌坐标系里，
                // 这样枪托贴着手、枪管朝前，F5 观察时不会浮在半空。
                if (arg != null && isThirdPersonHand(arg.context())) {
                    // 第三人称枪械统一由 MixinItemInHandLayer / MixinPlayerItemInHandLayer 接管
                    // （掌心定位 + 视线朝向 + submitThirdPersonGun）。这里直接跳过，
                    // 避免同一条物品渲染链上再套一次原版剑式矩阵、重复画一把枪。
                    poseStack.popPose();
                    return;
                }
                if (box != null) {
                    // 包围盒是像素单位：先 /16 换算成格，再 /2 取中心，所以整体 /32。
                    poseStack.translate(
                            -(float) ((box.minX + box.maxX) / 32.0),
                            -(float) ((box.minY + box.maxY) / 32.0),
                            -(float) ((box.minZ + box.maxZ) / 32.0));
                    if (arg != null && arg.gui()) {
                        // GUI 槽位只有 1 格：把模型最长边缩到 1 格，图标才不会顶出格子。
                        float maxSide = (float) Math.max(box.getXsize(), Math.max(box.getYsize(), box.getZsize())) / 16.0f;
                        if (maxSide > 1.0f) {
                            float k = 1.0f / maxSide;
                            poseStack.scale(k, k, k);
                        }
                    }
                }
                BedrockRender.submit(collector, poseStack, renderType,
                        (pose, consumer) -> model.renderToBuffer(pose, consumer, light, OverlayTexture.NO_OVERLAY));
                // 枪上已装的瞄具/枪口/枪托等跟着枪一起画。
                if (arg != null && arg.stack() != null) {
                    GunAttachmentRenderer.submit(poseStack, collector, arg.stack(), model, light, overlay);
                }
                poseStack.popPose();
                return;
            }
        }
        // 没有 3D 模型的配件：画一张 1x1 的平面图标（原版物品模型就是这么画的）。
        Identifier flat = arg == null ? null : arg.flatTexture();
        if (flat == null) {
            return;
        }
        RenderType renderType = RenderTypes.entityCutout(flat, false);
        BedrockRender.submit(collector, poseStack, renderType,
                (pose, consumer) -> submitFlatIcon(pose, consumer, light, overlay));
    }

    /**
     * 第三人称枪械的唯一绘制入口：调用方负责把 PoseStack 摆到「手心位置 + 实体朝向」，
     * 这里补上握把锚点和缩放，再画模型本体、配件、枪口火光与抛壳。
     *
     * <p>不经由原版 {@code ItemStackRenderState.submit}，因此不会套上原版剑式手持矩阵，
     * 也不会重复应用模型 JSON 里的 display 变换。</p>
     */
    public static void submitThirdPersonGun(com.mojang.blaze3d.vertex.PoseStack poseStack,
                                            net.minecraft.client.renderer.SubmitNodeCollector collector,
                                            int light, net.minecraft.world.item.ItemStack stack,
                                            net.minecraft.world.entity.LivingEntity owner) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        ItemRenderArg arg = com.tacz.guns.client.render.BedrockModelIds.argOf(stack, null);
        Identifier id = arg == null ? null : arg.model();
        if (id == null) {
            return;
        }
        com.tacz.guns.client.model.AnimatedBedrockModel animated =
                com.tacz.guns.client.model.AnimatedModelCache.get(id);
        if (animated == null) {
            return;
        }
        BedrockModel model = animated.getModel();
        RenderType renderType = RenderTypes.entityCutout(textureOf(id), false);
        com.tacz.guns.client.resource.GunDisplayInstance display =
                com.tacz.guns.api.TimelessAPI.getGunDisplay(stack).orElse(null);
        // display 的 transform.scale.thirdperson（上游默认 0.6）：以握把锚点为原点缩放，
        // 握把始终贴在掌心，枪管长度按枪包作者给的数值缩。
        org.joml.Vector3fc scale = display == null ? DEFAULT_THIRD_PERSON_SCALE : display.getThirdPersonScale();
        poseStack.pushPose();
        poseStack.mulPose(model.getPositioningNodeInverse("thirdperson_hand", new org.joml.Matrix4f()));
        poseStack.scale(scale.x(), scale.y(), scale.z());
        BedrockRender.submit(collector, poseStack, renderType,
                (pose, consumer) -> model.renderToBuffer(pose, consumer, light, OverlayTexture.NO_OVERLAY));
        GunAttachmentRenderer.submit(poseStack, collector, stack, model, light, OverlayTexture.NO_OVERLAY);
        if (display != null && owner != null) {
            GunMuzzleFlash.submitThirdPerson(poseStack, collector, display, model, light, owner);
            if (owner == Minecraft.getInstance().player) {
                com.tacz.guns.api.item.IGun gun = com.tacz.guns.api.item.IGun.getIGunOrNull(stack);
                com.tacz.guns.resource.pojo.data.gun.GunData gunData = gun == null ? null
                        : com.tacz.guns.api.TimelessAPI.getClientGunIndex(gun.getGunId(stack))
                                .map(com.tacz.guns.client.resource.index.ClientGunIndex::getGunData).orElse(null);
                GunShellRenderer.submit(poseStack, collector, display, gunData, model, light, OverlayTexture.NO_OVERLAY);
            }
        }
        poseStack.popPose();
    }

    /** 第三人称未配置 display 缩放时的兜底值，与上游 TACZ 的默认值一致。 */
    private static final org.joml.Vector3fc DEFAULT_THIRD_PERSON_SCALE = new org.joml.Vector3f(0.6F, 0.6F, 0.6F);

    private static boolean isThirdPersonHand(net.minecraft.world.item.ItemDisplayContext context) {
        return context == net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_RIGHT_HAND
                || context == net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
    }

    private static void submitFlatIcon(PoseStack pose, VertexConsumer consumer, int light, int overlay) {
        // GUI 图集原点在格子左下角、1 单位≈1 像素：先把中心移到格子中心，再按 16x16 像素画。
        // 26.4 的自定义几何按四边形读取顶点，这里保持 4 个顶点，顺序 (左下,右下,右上,左上)。
        float z = 0.03F;
        flatVertex(pose, consumer, -0.5F, -0.5F, z, 0.0F, 1.0F, light, overlay);
        flatVertex(pose, consumer, 0.5F, -0.5F, z, 1.0F, 1.0F, light, overlay);
        flatVertex(pose, consumer, 0.5F, 0.5F, z, 1.0F, 0.0F, light, overlay);
        flatVertex(pose, consumer, -0.5F, 0.5F, z, 0.0F, 0.0F, light, overlay);
    }

    private static void flatVertex(PoseStack pose, VertexConsumer consumer, float x, float y, float z,
                                   float u, float v, int light, int overlay) {
        consumer.addVertex(pose.last(), x, y, z).setColor(255, 255, 255, 255)
                .setUv(u, v).setOverlay(overlay).setLight(light).setNormal(0.0F, 0.0F, 1.0F);
    }

    /**
     * 物品的包围盒角点。GUI 用它做缩放和裁剪：不给的话物品可能被当成零尺寸，
     * 表现为「物品栏里是一个点」或者整个不显示。
     */
    @Override
    public void getExtents(Consumer<Vector3fc> consumer) {
        // 26.4 的 getExtents 没有 ItemStack 参数，是「一个 ItemModel 一个包围盒」，
        // 也就是说同一物品的不同 stack 只能共用一套缩放。既然不能逐把枪算，
        // 就统一报一个 1×1×1 的立方体：GUI 会把模型缩放到 16px 的格子大小，
        // 再把几何中心平移进来（见 submit），每把枪/每个配件都能填满格子。
        for (float x : new float[]{-0.5F, 0.5F}) {
            for (float y : new float[]{-0.5F, 0.5F}) {
                for (float z : new float[]{-0.5F, 0.5F}) {
                    consumer.accept(new org.joml.Vector3f(x, y, z));
                }
            }
        }
    }

    @Override
    public ItemRenderArg extractArgument(ItemStack stack) {
        return BedrockModelIds.argOf(stack, defaultModel);
    }

    /**
     * 模型 id 对应的贴图。
     *
     * <p>bedrock 模型文件本身不带贴图路径，1.20.1 是在渲染器里写死的。迁移后统一按约定找：
     * 先找 {@code textures/block/<path>.png}（工作台、雕像、靶子这类方块模型），
     * 再找 {@code textures/entity/<path>.png}（弹药、弹道这类实体模型），
     * 都没有就退回 {@code textures/entity/empty.png}——宁可画成透明，也不要让整块变成紫黑格。</p>
     */
    public static Identifier textureOf(Identifier modelId) {
        // 枪包的约定：模型 geo_models/<dir>/<name>[_geo].json，贴图 textures/<dir>/uv/<name>.png。
        // 例如 block/gun_smith_table -> textures/block/uv/gun_smith_table.png，
        // gun/ak47_geo -> textures/gun/uv/ak47.png。不在这里探测文件是否存在——每帧一次 I/O
        // 不值得，缺图时紫黑格比卡顿更好定位。
        String path = modelId.getPath();
        int slash = path.indexOf('/');
        String dir = slash > 0 ? path.substring(0, slash) : path;
        String name = slash > 0 ? path.substring(slash + 1) : path;
        int slash2 = name.lastIndexOf('/');
        if (slash2 >= 0) {
            name = name.substring(slash2 + 1);
        }
        if (name.endsWith("_geo")) {
            name = name.substring(0, name.length() - 4);
        }
        return Identifier.fromNamespaceAndPath(modelId.getNamespace(), "textures/" + dir + "/uv/" + name + ".png");
    }
}
