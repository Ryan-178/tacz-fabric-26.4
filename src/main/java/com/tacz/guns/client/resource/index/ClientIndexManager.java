package com.tacz.guns.client.resource.index;

import com.tacz.guns.client.resource.GunDisplayInstance;
import net.minecraft.resources.Identifier;

import java.util.Collection;
import java.util.Map;

/**
 * <b>M5 占位类</b>：客户端资源索引的全局表。
 *
 * <p>服务端代码（{@code TimelessAPI}）只是把这些索引“暴露给附属模组查询”，服务端本来就没有客户端索引，
 * 因此这里全部返回空集合 / null，与 Forge 版在服务端的行为一致。真正的索引在 M5 随资源重载一起实现。</p>
 */
public final class ClientIndexManager {
    public static final Map<Identifier, ClientGunIndex> GUN_INDEX = Map.of();
    public static final Map<Identifier, ClientAmmoIndex> AMMO_INDEX = Map.of();
    public static final Map<Identifier, ClientAttachmentIndex> ATTACHMENT_INDEX = Map.of();
    public static final Map<Identifier, ClientAttachmentVariantIndex> ATTACHMENT_VARIANT_INDEX = Map.of();
    public static final Map<Identifier, ClientSlotAdapterIndex> SLOT_ADAPTER_INDEX = Map.of();
    public static final Map<Identifier, ClientBlockIndex> BLOCK_INDEX = Map.of();

    private ClientIndexManager() {
    }

    public static Collection<ClientGunIndex> getAllGuns() {
        return GUN_INDEX.values();
    }

    public static Collection<ClientAmmoIndex> getAllAmmo() {
        return AMMO_INDEX.values();
    }

    public static Collection<ClientAttachmentIndex> getAllAttachments() {
        return ATTACHMENT_INDEX.values();
    }

    public static Collection<ClientAttachmentVariantIndex> getAllAttachmentVariants() {
        return ATTACHMENT_VARIANT_INDEX.values();
    }

    public static Collection<ClientSlotAdapterIndex> getAllSlotAdapters() {
        return SLOT_ADAPTER_INDEX.values();
    }

    public static GunDisplayInstance getOrCreateGunDisplay(Identifier id) {
        return null;
    }

    public static java.util.Set<java.util.Map.Entry<net.minecraft.resources.Identifier, ClientGunIndex>> getAllGunEntries() {
        return GUN_INDEX.entrySet();
    }

    public static java.util.Set<java.util.Map.Entry<net.minecraft.resources.Identifier, ClientAmmoIndex>> getAllAmmoEntries() {
        return AMMO_INDEX.entrySet();
    }

    public static java.util.Set<java.util.Map.Entry<net.minecraft.resources.Identifier, ClientAttachmentIndex>> getAllAttachmentEntries() {
        return ATTACHMENT_INDEX.entrySet();
    }

    public static java.util.Set<java.util.Map.Entry<net.minecraft.resources.Identifier, ClientAttachmentVariantIndex>> getAllAttachmentVariantEntries() {
        return ATTACHMENT_VARIANT_INDEX.entrySet();
    }

    public static java.util.Set<java.util.Map.Entry<net.minecraft.resources.Identifier, ClientSlotAdapterIndex>> getAllSlotAdapterEntries() {
        return SLOT_ADAPTER_INDEX.entrySet();
    }
}
