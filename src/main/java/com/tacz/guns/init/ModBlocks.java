package com.tacz.guns.init;

import com.tacz.guns.GunMod;
import com.tacz.guns.block.*;
import com.tacz.guns.block.entity.*;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import com.tacz.guns.fabric.registry.DeferredRegister;
import com.tacz.guns.fabric.registry.RegistryEntry;
import net.minecraft.core.registries.BuiltInRegistries;

public class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(BuiltInRegistries.BLOCK, GunMod.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> TILE_ENTITIES = DeferredRegister.create(BuiltInRegistries.BLOCK_ENTITY_TYPE, GunMod.MOD_ID);

    // 旧方块就让他独占一个了
    public static RegistryEntry<Block> GUN_SMITH_TABLE = BLOCKS.register("gun_smith_table", GunSmithTableBlockB::new);
    public static RegistryEntry<Block> WORKBENCH_111 = BLOCKS.register("workbench_a", GunSmithTableBlockA::new);
    public static RegistryEntry<Block> WORKBENCH_211 = BLOCKS.register("workbench_b", GunSmithTableBlockB::new);
    public static RegistryEntry<Block> WORKBENCH_121 = BLOCKS.register("workbench_c", GunSmithTableBlockC::new);

    public static RegistryEntry<Block> TARGET = BLOCKS.register("target", TargetBlock::new);
    public static RegistryEntry<Block> STATUE = BLOCKS.register("statue", StatueBlock::new);
    public static RegistryEntry<Block> GUN_PEGBOARD = BLOCKS.register("gun_pegboard", GunPegboardBlock::new);
    public static RegistryEntry<Block> GLOW_GUN_PEGBOARD = BLOCKS.register("glow_gun_pegboard", () -> new GunPegboardBlock(true));
    public static RegistryEntry<Block> AMMO_STORAGE = BLOCKS.register("ammo_storage", () -> new AmmoStorageBlock(AmmoStorageBlock.IRON_CAPACITY_STACKS));
    public static RegistryEntry<Block> AMMO_STORAGE_GOLD = BLOCKS.register("ammo_storage_gold", () -> new AmmoStorageBlock(AmmoStorageBlock.GOLD_CAPACITY_STACKS));
    public static RegistryEntry<Block> AMMO_STORAGE_DIAMOND = BLOCKS.register("ammo_storage_diamond", () -> new AmmoStorageBlock(AmmoStorageBlock.DIAMOND_CAPACITY_STACKS));
    public static RegistryEntry<Block> GUN_DISPLAY_CASE = BLOCKS.register("gun_display_case", GunDisplayCaseBlock::new);

    public static RegistryEntry<BlockEntityType<GunSmithTableBlockEntity>> GUN_SMITH_TABLE_BE = TILE_ENTITIES.register("gun_smith_table", () -> GunSmithTableBlockEntity.TYPE);
    public static RegistryEntry<BlockEntityType<TargetBlockEntity>> TARGET_BE = TILE_ENTITIES.register("target", () -> TargetBlockEntity.TYPE);
    public static RegistryEntry<BlockEntityType<StatueBlockEntity>> STATUE_BE = TILE_ENTITIES.register("statue", () -> StatueBlockEntity.TYPE);
    public static RegistryEntry<BlockEntityType<GunPegboardBlockEntity>> GUN_PEGBOARD_BE = TILE_ENTITIES.register("gun_pegboard", () -> GunPegboardBlockEntity.TYPE);
    public static RegistryEntry<BlockEntityType<AmmoStorageBlockEntity>> AMMO_STORAGE_BE = TILE_ENTITIES.register("ammo_storage", () -> AmmoStorageBlockEntity.TYPE);
    public static RegistryEntry<BlockEntityType<GunDisplayCaseBlockEntity>> GUN_DISPLAY_CASE_BE = TILE_ENTITIES.register("gun_display_case", () -> GunDisplayCaseBlockEntity.TYPE);
    public static final TagKey<Block> BULLET_IGNORE_BLOCKS = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BLOCK, Identifier.fromNamespaceAndPath(GunMod.MOD_ID, "bullet_ignore"));
}
