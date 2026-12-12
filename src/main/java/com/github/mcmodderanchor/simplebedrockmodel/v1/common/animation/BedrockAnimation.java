package com.github.mcmodderanchor.simplebedrockmodel.v1.common.animation;

import com.github.mcmodderanchor.simplebedrockmodel.v1.common.BoneIndexProvider;
import com.github.mcmodderanchor.simplebedrockmodel.v1.common.ResourceLocationKeyframe;
import com.github.mcmodderanchor.simplebedrockmodel.v1.common.resource.pojo.*;
import com.maydaymemory.mae.basic.*;
import it.unimi.dsi.fastutil.doubles.Double2ObjectMap;
import net.minecraft.resources.Identifier;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class BedrockAnimation extends BasicAnimation {
    private static final float DEGREE_TO_ANGLE = (float) (Math.PI / 180);
    public static final String SOUND_CHANNEL_NAME = "sound_effects";

    private float specifiedEndTimeS = -1;

    public BedrockAnimation(String name) {
        super(name, new ZYXBoneTransformFactory(), ArrayPoseBuilder::new);
    }

    public void setSpecifiedEndTimeS(float specifiedEndTimeS) {
        this.specifiedEndTimeS = specifiedEndTimeS;
    }

    public float getSpecifiedEndTimeS() {
        return specifiedEndTimeS;
    }

    public static BedrockAnimation createAnimation(String name, BedrockAnimationPOJO pojo, @Nullable BoneIndexProvider indexProvider) {
        BedrockAnimation animation = new BedrockAnimation(name);
        if (pojo.getBones() != null && indexProvider != null) {
            for (Map.Entry<String, AnimationBone> entry : pojo.getBones().entrySet()) {
                int boneIndex = indexProvider.getIndex(entry.getKey());
                AnimationBone bone = entry.getValue();
                if (boneIndex >= 0) {
                    // 这里导出成基岩版模型之后位移 x 轴会逆转（yz 平面对称变成左手系等效位移），现在我们逆转回来
                    ArrayInterpolatableChannel<Vector3fc> translationChannel = parseChannel(bone.getPosition(), -1, 1, 1);
                    // 这里导出成基岩版模型之后旋转会 z 轴对称变成左手系等效旋转，现在我们逆转回来
                    ArrayInterpolatableChannel<Rotation> rotationChannel = parseRotationChannel(bone.getRotation(), -1, -1, 1);
                    ArrayInterpolatableChannel<Vector3fc> scaleChannel = parseChannel(bone.getScale(), 1, 1, 1);
                    animation.setTranslationChannel(boneIndex, translationChannel);
                    animation.setRotationChannel(boneIndex, rotationChannel);
                    animation.setScaleChannel(boneIndex, scaleChannel);
                }
            }
        }
        SoundEffectKeyframes soundEffects = pojo.getSoundEffects();
        if (soundEffects != null) {
            ArrayList<Keyframe<Identifier>> keyframes = new ArrayList<>();
            for (Double2ObjectMap.Entry<Identifier> entry : soundEffects.getKeyframes().double2ObjectEntrySet()) {
                keyframes.add(new ResourceLocationKeyframe((float) entry.getDoubleKey(), entry.getValue()));
            }
            animation.setClipChannel(SOUND_CHANNEL_NAME, new ArrayClipChannel<>(keyframes));
        }
        float animationLength = (float) pojo.getAnimationLength();
        animation.setSpecifiedEndTimeS(animationLength);
        return animation;
    }

    public static List<BedrockAnimation> createAnimation(BedrockAnimationFile pojo, @Nullable BoneIndexProvider indexProvider) {
        List<BedrockAnimation> animations = new ArrayList<>();
        if (pojo.getAnimations() != null) {
            for (Map.Entry<String, BedrockAnimationPOJO> entry : pojo.getAnimations().entrySet()) {
                animations.add(createAnimation(entry.getKey(), entry.getValue(), indexProvider));
            }
        }
        return animations;
    }

    private static ArrayInterpolatableChannel<Rotation> parseRotationChannel(AnimationKeyframes keyframes,
                                                                             float x, float y, float z) {
        if (keyframes == null) {
            return null;
        }
        ArrayList<InterpolatableKeyframe<Rotation>> array = new ArrayList<>();
        keyframes.getKeyframes().forEach((timeS, keyframe) -> {
            array.add(parseRotationKeyframe((float) (double)timeS, keyframe, x, y, z));
        });
        return new ArrayInterpolatableChannel<>(array);
    }

    private static RotationKeyframe parseRotationKeyframe(float timeS, AnimationKeyframes.Keyframe keyframe,
                                                          float x, float y, float z) {
        Interpolator<Vector3fc> interpolator;
        Vector3f pre, post;
        if (keyframe.getData() != null) {
            pre = post = keyframe.getData();
        } else {
            pre = keyframe.getPre() == null ? keyframe.getPost() : keyframe.getPre();
            post = keyframe.getPost() == null ? keyframe.getPre() : keyframe.getPost();
        }
        Vector3f preTransformed = new Vector3f(pre).mul(x, y, z).mul(DEGREE_TO_ANGLE);
        Vector3f postTransformed;
        if (pre == post) {
            postTransformed = preTransformed;
        } else {
            postTransformed = new Vector3f(post).mul(x, y, z).mul(DEGREE_TO_ANGLE);
        }
        if ("catmullrom".equals(keyframe.getLerpMode())) {
            interpolator = Vector3fCubicSplineInterpolator.INSTANCE;
        } else {
            interpolator = Vector3fLinearInterpolator.INSTANCE;
        }
        return new RotationKeyframe(
                timeS,
                new Rotation(preTransformed),
                new Rotation(postTransformed),
                new EulerAnglesRotationInterpolator(interpolator));
    }

    private static ArrayInterpolatableChannel<Vector3fc> parseChannel(AnimationKeyframes keyframes,
                                                                      float x, float y, float z) {
        if (keyframes == null) {
            return null;
        }
        ArrayList<InterpolatableKeyframe<Vector3fc>> array = new ArrayList<>();
        keyframes.getKeyframes().forEach((timeS, keyframe) -> {
            array.add(parseKeyframe((float)(double)timeS, keyframe, x, y, z));
        });
        return new ArrayInterpolatableChannel<>(array);
    }


    private static Vector3fKeyframe parseKeyframe(float timeS, AnimationKeyframes.Keyframe keyframe,
                                                  float x, float y, float z) {
        Interpolator<Vector3fc> interpolator;
        Vector3f pre, post;
        if (keyframe.getData() != null) {
            pre = post = keyframe.getData();
        } else {
            pre = keyframe.getPre() == null ? keyframe.getPost() : keyframe.getPre();
            post = keyframe.getPost() == null ? keyframe.getPre() : keyframe.getPost();
        }
        Vector3f preTransformed = new Vector3f(pre).mul(x, y, z);
        Vector3f postTransformed;
        if (pre == post) {
            postTransformed = preTransformed;
        } else {
            postTransformed = new Vector3f(post).mul(x, y, z);
        }
        if ("catmullrom".equals(keyframe.getLerpMode())) {
            interpolator = Vector3fCubicSplineInterpolator.INSTANCE;
        } else {
            interpolator = Vector3fLinearInterpolator.INSTANCE;
        }
        return new Vector3fKeyframe(timeS, preTransformed, postTransformed, interpolator);
    }
}
