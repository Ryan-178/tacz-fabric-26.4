package com.github.mcmodderanchor.simplebedrockmodel.v1.common.model;

import com.github.mcmodderanchor.simplebedrockmodel.v1.common.BoneIndexProvider;
import com.github.mcmodderanchor.simplebedrockmodel.v1.common.resource.pojo.*;
import com.google.common.collect.Collections2;
import com.maydaymemory.mae.basic.*;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.AABB;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import javax.annotation.Nullable;
import javax.annotation.ParametersAreNonnullByDefault;
import java.util.*;

public class BedrockModel implements Skeleton, BoneIndexProvider {
    private static final Vector3f NORMAL_SCALE = new Vector3f(1, 1, 1);
    /**
     * 储存 name -> bone 的映射关系
     */
    protected final HashMap<String, BedrockBone> boneMap = new HashMap<>();
    /**
     * 储存 index -> bone 的映射关系
     */
    protected final ArrayList<BedrockBone> boneIndex = new ArrayList<>();
    /**
     * 顶层 bone，没有对应的 name 和 index
     */
    protected final BedrockBone root = new BedrockBone();
    /**
     * 模型的 AABB
     */
    protected AABB renderBoundingBox;
    /** 真实几何包围盒（像素），由 {@link #getGeometryBounds()} 惰性计算。 */
    @Nullable
    private AABB geometryBounds;
    /**
     * 模型默认的 Pose
     */
    private final Pose bindingPose;

    public BedrockModel(BedrockModelPOJO pojo) {
        if (BedrockVersion.isLegacyVersion(pojo)) {
            loadLegacyModel(pojo);
        }
        if (BedrockVersion.isNewVersion(pojo)) {
            loadNewModel(pojo);
        }
        bindingPose = initializeBindingPose();
    }

    protected Pose initializeBindingPose() {
        PoseBuilder poseBuilder = new ArrayPoseBuilder();
        for (int i = 0; i < boneIndex.size(); i++) {
            BedrockBone part = boneIndex.get(i);
            BoneTransform boneTransform = new BoneTransform(
                    i,
                    new Vector3f(part.x, part.y, part.z),
                    new BindRotationView(part.rotation, part.rotationInEuler),
                    NORMAL_SCALE
            );
            poseBuilder.addBoneTransform(boneTransform);
        }
        return poseBuilder.toPose();
    }

    protected void loadNewModel(BedrockModelPOJO pojo) {
        assert pojo.getGeometryModelNew() != null;
        pojo.getGeometryModelNew().deco();

        BonesItem[] bones = pojo.getGeometryModelNew().getBones();
        Description description = pojo.getGeometryModelNew().getDescription();
        if (description != null) {
            // 材质的长度、宽度
            int texWidth = description.getTextureWidth();
            int texHeight = description.getTextureHeight();

            float[] offset = description.getVisibleBoundsOffset();
            float offsetX = offset[0];
            float offsetY = offset[1];
            float offsetZ = offset[2];
            float width = description.getVisibleBoundsWidth() / 2.0f;
            float height = description.getVisibleBoundsHeight() / 2.0f;
            renderBoundingBox = new AABB(offsetX - width, offsetY - height, offsetZ - width, offsetX + width, offsetY + height, offsetZ + width);
            initialWithBoneItems(bones, texWidth, texHeight);
        } else {
            initialWithBoneItems(bones, 0, 0);
        }
    }

    protected void loadLegacyModel(BedrockModelPOJO pojo) {
        assert pojo.getGeometryModelLegacy() != null;
        pojo.getGeometryModelLegacy().deco();

        BonesItem[] bones = pojo.getGeometryModelLegacy().getBones();
        float[] offset = pojo.getGeometryModelLegacy().getVisibleBoundsOffset();
        if (offset != null) {
            // 材质的长度、宽度
            int texWidth = pojo.getGeometryModelLegacy().getTextureWidth();
            int texHeight = pojo.getGeometryModelLegacy().getTextureHeight();

            float offsetX = offset[0];
            float offsetY = offset[1];
            float offsetZ = offset[2];
            float width = pojo.getGeometryModelLegacy().getVisibleBoundsWidth() / 2.0f;
            float height = pojo.getGeometryModelLegacy().getVisibleBoundsHeight() / 2.0f;
            renderBoundingBox = new AABB(offsetX - width, offsetY - height, offsetZ - width, offsetX + width, offsetY + height, offsetZ + width);

            initialWithBoneItems(bones, texWidth, texHeight);
        } else {
            initialWithBoneItems(bones, 0, 0);
        }
    }

    protected BedrockCube createCubeBox(float texOffX, float texOffY, float x, float y, float z, float width, float height, float depth,
                                        float delta, boolean mirror, float texWidth, float texHeight) {
        return new BedrockCubeBox(texOffX, texOffY, x, y, z, width, height, depth, delta, mirror, texWidth, texHeight);
    }

    protected BedrockCube createCubePerFace(float x, float y, float z, float width, float height, float depth, float delta,
                                            float texWidth, float texHeight, FaceUVsItem faces) {
        return new BedrockCubePerFace(x, y, z, width, height, depth, delta, texWidth, texHeight, faces);
    }

    @ParametersAreNonnullByDefault
    public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer, int packedLight, int packedOverlay) {
        root.render(poseStack, buffer, packedLight, packedOverlay);
    }

    @ParametersAreNonnullByDefault
    public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
        root.render(poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha);
    }

    public AABB getRenderBoundingBox() {
        return renderBoundingBox;
    }

    /**
     * 由实际方块几何算出来的包围盒（像素单位，未除以 16）。
     *
     * <p>{@code visible_bounds_*} 是作者手写的、通常比模型本身大一圈；
     * GUI 用它做缩放会让枪缩成一个点。这里遍历骨骼与立方体算出真实占用范围，
     * 第一次调用时计算并缓存。</p>
     */
    @Nullable
    public AABB getGeometryBounds() {
        if (geometryBounds == null) {
            geometryBounds = computeGeometryBounds(root);
        }
        return geometryBounds;
    }

    private static AABB computeGeometryBounds(BedrockBone bone) {
        float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, minZ = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE, maxZ = -Float.MAX_VALUE;
        boolean any = false;
        for (BedrockBone child : bone.getChildren()) {
            AABB box = computeGeometryBounds(child);
            if (box != null) {
                minX = Math.min(minX, (float) box.minX);
                minY = Math.min(minY, (float) box.minY);
                minZ = Math.min(minZ, (float) box.minZ);
                maxX = Math.max(maxX, (float) box.maxX);
                maxY = Math.max(maxY, (float) box.maxY);
                maxZ = Math.max(maxZ, (float) box.maxZ);
                any = true;
            }
        }
        for (BedrockCube cube : bone.cubes) {
            float x = bone.x + cube.x();
            float y = bone.y + cube.y();
            float z = bone.z + cube.z();
            minX = Math.min(minX, x);
            minY = Math.min(minY, y);
            minZ = Math.min(minZ, z);
            maxX = Math.max(maxX, x + cube.width());
            maxY = Math.max(maxY, y + cube.height());
            maxZ = Math.max(maxZ, z + cube.depth());
            any = true;
        }
        return any ? new AABB(minX, minY, minZ, maxX, maxY, maxZ) : null;
    }

    public HashMap<String, BedrockBone> getBoneMap() {
        return boneMap;
    }

    @Nullable
    public BedrockBone getBone(String name) {
        return boneMap.get(name);
    }

    /**
     * 求某个定位骨骼（{@code idle_view} / {@code iron_view} …）的<b>逆变换</b>。
     *
     * <p>TACZ 的第一人称不是靠手调 translate/scale 摆出来的：模型里有一个「摄像机骨骼」，
     * 把它的世界变换求逆再乘到 PoseStack 上，枪就正好落在设计者摆好的机位。
     * 这里按上游 {@code getPositioningNodeInverse} 的算法逐级累乘：
     * 从叶子往根走，先乘反向旋转、再乘反向位移；顶层骨骼的 Y 用 {@code 1.5 - y/16}
     * （模型以脚底为原点，眼睛在 1.5 格高）。</p>
     */
    public org.joml.Matrix4f getPositioningNodeInverse(String name, org.joml.Matrix4f dest) {
        dest.identity();
        BedrockBone bone = boneMap.get(name);
        if (bone == null) {
            return dest;
        }
        List<BedrockBone> path = new ArrayList<>();
        for (BedrockBone b = bone; b != null && b != root; b = b.parent) {
            path.add(b);
        }
        for (BedrockBone b : path) {
            dest.rotate(b.rotation.conjugate(new Quaternionf()));
            // 本库渲染骨骼时 Y 不取反（直接 translate(y/16)），所以逆变换也统一用 -y/16；
            // 上游 TACZ 的 y 轴是反的，那边才需要 1.5 - y/16 的补偿。
            dest.translate(-b.x / 16.0F, -b.y / 16.0F, -b.z / 16.0F);
        }
        return dest;
    }

    public ArrayList<BedrockBone> getBoneIndexes() {
        return boneIndex;
    }

    private void convertPivot(BedrockBone root) {
        // 后序遍历，子节点计算完后计算当前节点
        for (BedrockBone child : root.getChildren()) {
            convertPivot(child);
        }
        if (root.parent != null) {
            root.x = root.x - root.parent.x;
            root.y = root.y - root.parent.y;
            root.z = root.z - root.parent.z;
        }
    }

    private void initialWithBoneItems(BonesItem[] bones, int texWidth, int texHeight) {
        if (bones == null) {
            return;
        }
        // 建立 name -> bone 和 index -> bone 的映射，对 BedrockPart 实例进行第一遍初始化
        for (BonesItem bone : bones) {
            BedrockBone part = new BedrockBone();
            float[] pivot = bone.getPivot() != null ? Arrays.copyOf(bone.getPivot(), 3) : null;
            float[] rotation = bone.getRotation() != null ? Arrays.copyOf(bone.getRotation(), 3) : null;
            // 这里先简单的将左手系坐标转换为右手系坐标，待父子关系建立后再转换为相对坐标
            if (pivot != null) {
                part.x = -pivot[0];
                part.y = pivot[1];
                part.z = pivot[2];
            }
            if (rotation != null) {
                rotation[0] = (float) -Math.toRadians(rotation[0]);
                rotation[1] = (float) -Math.toRadians(rotation[1]);
                rotation[2] = (float) Math.toRadians(rotation[2]);
                part.rotation.rotateZYX(rotation[2], rotation[1], rotation[0]);
                part.rotationInEuler.set(rotation);
            }
            part.mirror = bone.isMirror();
            part.index = boneIndex.size();

            boneIndex.add(part);
            boneMap.put(bone.getName(), part);
        }
        // 建立父子关系，塞入 cubes（因为 cube 的 origin 需要依赖绝对坐标的 pivot 计算，因此必须排在计算相对 pivot 之前）
        for (BonesItem bone : bones) {
            BedrockBone part = boneMap.get(bone.getName());
            // 父骨骼的名称，可能为空
            @Nullable String parentName = bone.getParent();
            if (parentName != null) {
                part.parent = boneMap.get(parentName);
                Objects.requireNonNull(part.parent);
                part.parent.addChild(part);
            } else {
                part.parent = root;
                root.addChild(part);
            }
            // 塞入 cubes
            if (bone.getCubes() != null) {
                for (CubesItem cube : bone.getCubes()) {
                    float[] uv = cube.getUv();
                    @Nullable FaceUVsItem faceUv = cube.getFaceUv();
                    float[] size = cube.getSize();
                    float[] origin = Arrays.copyOf(cube.getOrigin(), 3);
                    @Nullable float[] cubeRotation = cube.getRotation() != null ? Arrays.copyOf(cube.getRotation(), 3) : null;
                    @Nullable float[] cubePivot = cube.getPivot() != null ? Arrays.copyOf(cube.getPivot(), 3) : null;
                    boolean mirror = cube.isMirror();
                    float inflate = cube.getInflate();
                    // 先将 origin 的 x 轴坐标处理一下，先加上 size.x 再镜像。
                    origin[0] = -(origin[0] + size[0]);
                    // 初步处理 cubeRotation 和 cubePivot，其中 cubePivot 是从左手系转换为右手系的绝对坐标
                    if (cubeRotation != null) {
                        cubeRotation[0] = (float) -Math.toRadians(cubeRotation[0]);
                        cubeRotation[1] = (float) -Math.toRadians(cubeRotation[1]);
                        cubeRotation[2] = (float) Math.toRadians(cubeRotation[2]);
                    }
                    if (cubePivot != null) {
                        cubePivot[0] = -cubePivot[0];
                    }
                    // 根据情况建立好 BedrockCube 实例
                    BedrockCube cubeInstance;
                    float originX = cubePivot == null ? origin[0] - part.x : origin[0] - cubePivot[0];
                    float originY = cubePivot == null ? origin[1] - part.y : origin[1] - cubePivot[1];
                    float originZ = cubePivot == null ? origin[2] - part.z : origin[2] - cubePivot[2];
                    if (faceUv == null) {
                        cubeInstance = createCubeBox(
                                uv[0], uv[1],
                                originX, originY, originZ,
                                size[0], size[1], size[2],
                                inflate, mirror, texWidth, texHeight
                        );
                    } else {
                        cubeInstance = createCubePerFace(
                                originX, originY, originZ,
                                size[0], size[1], size[2],
                                inflate, texWidth, texHeight, faceUv
                        );
                    }
                    if (cubeRotation == null || cubePivot == null) {
                        // 普通 cube 直接放入 cubes
                        part.cubes.add(cubeInstance);
                    } else {
                        // 带有 pivot 和 rotation 的需要套一层 BedrockPart
                        BedrockBone cubeRenderer = new BedrockBone();
                        cubeRenderer.x = cubePivot[0];
                        cubeRenderer.y = cubePivot[1];
                        cubeRenderer.z = cubePivot[2];
                        cubeRenderer.rotation.rotateZYX(cubeRotation[2], cubeRotation[1], cubeRotation[0]);
                        cubeRenderer.cubes.add(cubeInstance);
                        // 添加进父骨骼中
                        cubeRenderer.parent = part;
                        part.addChild(cubeRenderer);
                    }
                }
            }
        }
        // 将所有相对 pivot 转换为绝对 pivot，使用 DFS 实现
        convertPivot(root);
    }

    @Override
    public Collection<Integer> getChildren(int i) {
        BedrockBone part = boneIndex.get(i);
        return Collections2.transform(part.getChildren(), val -> val.index);
    }

    @Override
    public int getFather(int i) {
        BedrockBone part = boneIndex.get(i);
        if (part.parent == null) {
            return -1;
        }
        return part.parent.index;
    }

    @Override
    public void applyPose(Pose pose) {
        for (BoneTransform boneTransform : pose.getBoneTransforms()) {
            BedrockBone part = boneIndex.get(boneTransform.boneIndex());
            Vector3fc translation = boneTransform.translation();
            Quaternionfc rotation = boneTransform.rotation().asQuaternion();
            Vector3fc scale = boneTransform.scale();
            part.x = translation.x();
            part.y = translation.y();
            part.z = translation.z();
            part.rotation.set(rotation);
            part.xScale = scale.x();
            part.yScale = scale.y();
            part.zScale = scale.z();
        }
    }

    @Override
    public Pose getPose() {
        PoseBuilder poseBuilder = new ArrayPoseBuilder();
        for (BedrockBone part : boneIndex) {
            BoneTransform boneTransform = part.getBoneTransform();
            poseBuilder.addBoneTransform(boneTransform);
        }
        return poseBuilder.toPose();
    }

    @Override
    public Pose getBindPose() {
        return bindingPose;
    }

    @Override
    public int getIndex(String boneName) {
        BedrockBone bone = boneMap.get(boneName);
        return bone == null ? -1 : bone.index;
    }

    private record BindRotationView(Quaternionfc quaternion, Vector3fc euler) implements RotationView {
        private BindRotationView(Quaternionfc quaternion, Vector3fc euler) {
            this.quaternion = new Quaternionf(quaternion);
            this.euler = new Vector3f(euler);
        }

        @Override
        public Vector3fc asEulerAngle() {
            return euler;
        }

        @Override
        public Quaternionfc asQuaternion() {
            return quaternion;
        }
    }
}
