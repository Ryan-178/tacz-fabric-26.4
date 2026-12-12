package com.tacz.guns.client.resource.index;

import com.tacz.guns.api.client.animation.statemachine.AnimationStateMachine;
import com.tacz.guns.client.resource.GunDisplayInstance;
import com.tacz.guns.resource.index.CommonGunIndex;
import com.tacz.guns.resource.pojo.data.gun.BulletData;
import com.tacz.guns.resource.pojo.data.gun.GunData;
import net.minecraft.resources.Identifier;

/**
 * 客户端枪械索引：服务端 {@link CommonGunIndex} 的客户端视图。
 *
 * <p>枪械的数值（射速、后坐力、弹匣）本来就由服务端索引持有，客户端不该再解析一遍 JSON；
 * 这里只做「加上客户端才有的东西」——显示实例与动画状态机。</p>
 */
public class ClientGunIndex {
    private final Identifier id;
    private final CommonGunIndex common;
    private final GunDisplayInstance defaultDisplay = new GunDisplayInstance();
    private final AnimationStateMachine<?> animationStateMachine = new AnimationStateMachine<>();

    public ClientGunIndex(Identifier id, CommonGunIndex common) {
        this.id = id;
        this.common = common;
        this.animationStateMachine.initialize();
    }

    public Identifier getId() {
        return id;
    }

    /** 服务端索引；理论上不会为 null（构建时保证），调用方仍应判空。 */
    public CommonGunIndex getCommon() {
        return common;
    }

    public GunData getGunData() {
        return common == null ? null : common.getGunData();
    }

    public BulletData getBulletData() {
        return common == null ? null : common.getBulletData();
    }

    public String getType() {
        return common == null ? "" : common.getType();
    }

    public String getName() {
        return id == null ? "" : id.getPath();
    }

    /** 供 tooltip 使用的本地化键；枪包里没有单独字段时退回物品描述键。 */
    public String getTooltipKey() {
        return "tooltip.tacz." + getName();
    }

    public GunDisplayInstance getDefaultDisplay() {
        return defaultDisplay;
    }

    public AnimationStateMachine<?> getAnimationStateMachine() {
        return animationStateMachine;
    }
}
