package com.tacz.guns.debug;

import com.tacz.guns.GunMod;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.GunTabType;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.api.item.builder.AttachmentItemBuilder;
import com.tacz.guns.api.item.builder.GunItemBuilder;
import com.tacz.guns.item.AmmoItem;
import com.tacz.guns.item.AttachmentItem;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;
import java.util.Map;

/**
 * 创造栏自检（服务端启动后执行）。
 *
 * <p>{@code ItemStack} 的构造要求物品的 components 已经绑定，这个时机在客户端标题界面
 * 还不成立（{@code Components not bound yet}），所以检查放在服务端启动完成之后。
 * 它验证的是「索引里 70 把枪能不能真的拼成物品」——{@code GunItemBuilder.build()}
 * 在 item_type 缺失或物品没注册时返回 {@link ItemStack#EMPTY}，而创造栏只是安静地少一行，
 * 日志里完全看不出来。</p>
 */
public final class CreativeSelfCheck {
    private CreativeSelfCheck() {
    }

    public static void run() {
        try {
            StringBuilder detail = new StringBuilder();
            int total = 0;
            int empty = 0;
            for (GunTabType type : GunTabType.values()) {
                int count = 0;
                for (Map.Entry<net.minecraft.resources.Identifier, com.tacz.guns.resource.index.CommonGunIndex> entry
                        : TimelessAPI.getAllCommonGunIndex()) {
                    if (!type.name().toLowerCase(Locale.US).equals(entry.getValue().getType())) {
                        continue;
                    }
                    ItemStack stack = GunItemBuilder.create().setId(entry.getKey()).build();
                    if (stack.isEmpty()) {
                        if (empty < 3) {
                            GunMod.LOGGER.warn("枪 {} 构建为空: itemType={} 注册项={} pojo={}", entry.getKey(),
                                    entry.getValue().getPojo().getItemType(),
                                    com.tacz.guns.api.item.gun.GunItemManager.getGunItemRegistryObject(
                                            entry.getValue().getPojo().getItemType()),
                                    entry.getValue().getPojo().getClass().getName());
                        }
                        empty++;
                    } else {
                        count++;
                    }
                }
                total += count;
                detail.append(type.name().toLowerCase(Locale.US)).append('=').append(count).append(' ');
            }
            int ammo = 0;
            for (ItemStack stack : AmmoItem.fillItemCategory()) {
                if (!stack.isEmpty()) {
                    ammo++;
                }
            }
            int attachments = 0;
            for (AttachmentType type : AttachmentType.values()) {
                for (ItemStack stack : AttachmentItem.fillItemCategory(type)) {
                    if (!stack.isEmpty()) {
                        attachments++;
                    }
                }
            }
            GunMod.LOGGER.info("创造栏自检: 枪={}（构建失败 {}）[{}] 弹药={} 配件={}",
                    total, empty, detail.toString().trim(), ammo, attachments);
            if (empty > 0) {
                GunMod.LOGGER.warn("有 {} 把枪构建成空物品，创造栏里不会出现", empty);
            }
            GunMod.LOGGER.info("配件构造器抽查: {}", AttachmentItemBuilder.create()
                    .setId(net.minecraft.resources.Identifier.fromNamespaceAndPath(GunMod.MOD_ID, "scope_acog_ta31"))
                    .build().isEmpty() ? "空（异常）" : "正常");
        } catch (Throwable t) {
            GunMod.LOGGER.warn("创造栏自检失败", t);
        }
    }
}
