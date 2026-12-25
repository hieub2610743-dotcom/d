package com.smp.market.entity;

import com.smp.market.SmpMarketMod;
import com.smp.market.model.NpcRole;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

public final class ModEntities {
    public static final EntityType<MarketNpcEntity> MALAKOR_NPC = Registry.register(
        Registries.ENTITY_TYPE,
        new Identifier(SmpMarketMod.MOD_ID, "malakor_npc"),
        FabricEntityTypeBuilder.<MarketNpcEntity>create(SpawnGroup.MISC, (type, world) -> new MarketNpcEntity(type, world, NpcRole.MALAKOR))
            .dimensions(EntityDimensions.fixed(0.6f, 1.8f))
            .trackRangeBlocks(48)
            .trackedUpdateRate(3)
            .build()
    );

    public static final EntityType<MarketNpcEntity> GARMOND_NPC = Registry.register(
        Registries.ENTITY_TYPE,
        new Identifier(SmpMarketMod.MOD_ID, "garmond_npc"),
        FabricEntityTypeBuilder.<MarketNpcEntity>create(SpawnGroup.MISC, (type, world) -> new MarketNpcEntity(type, world, NpcRole.GARMOND))
            .dimensions(EntityDimensions.fixed(0.6f, 1.8f))
            .trackRangeBlocks(48)
            .trackedUpdateRate(3)
            .build()
    );

    public static final EntityType<MarketNpcEntity> MARGARET_NPC = Registry.register(
        Registries.ENTITY_TYPE,
        new Identifier(SmpMarketMod.MOD_ID, "margaret_npc"),
        FabricEntityTypeBuilder.<MarketNpcEntity>create(SpawnGroup.MISC, (type, world) -> new MarketNpcEntity(type, world, NpcRole.MARGARET))
            .dimensions(EntityDimensions.fixed(0.6f, 1.8f))
            .trackRangeBlocks(48)
            .trackedUpdateRate(3)
            .build()
    );

    public static final EntityType<MarketNpcEntity> CORVUS_NPC = Registry.register(
        Registries.ENTITY_TYPE,
        new Identifier(SmpMarketMod.MOD_ID, "corvus_npc"),
        FabricEntityTypeBuilder.<MarketNpcEntity>create(SpawnGroup.MISC, (type, world) -> new MarketNpcEntity(type, world, NpcRole.CORVUS))
            .dimensions(EntityDimensions.fixed(0.6f, 1.8f))
            .trackRangeBlocks(48)
            .trackedUpdateRate(3)
            .build()
    );

    public static final EntityType<MarketNpcEntity> ELENA_NPC = Registry.register(
        Registries.ENTITY_TYPE,
        new Identifier(SmpMarketMod.MOD_ID, "elena_npc"),
        FabricEntityTypeBuilder.<MarketNpcEntity>create(SpawnGroup.MISC, (type, world) -> new MarketNpcEntity(type, world, NpcRole.ELENA))
            .dimensions(EntityDimensions.fixed(0.6f, 1.8f))
            .trackRangeBlocks(48)
            .trackedUpdateRate(3)
            .build()
    );

    private ModEntities() {}

    public static EntityType<MarketNpcEntity> byRole(NpcRole role) {
        return switch (role) {
            case MALAKOR -> MALAKOR_NPC;
            case GARMOND -> GARMOND_NPC;
            case MARGARET -> MARGARET_NPC;
            case CORVUS -> CORVUS_NPC;
            case ELENA -> ELENA_NPC;
        };
    }

    public static MarketNpcEntity spawnNpc(ServerWorld world, Vec3d pos, float yawFacingPlayer, NpcRole role, String customTitle) {
        EntityType<MarketNpcEntity> type = byRole(role);
        MarketNpcEntity npc = type.create(world);
        if (npc == null) {
            return null;
        }
        npc.refreshPositionAndAngles(pos.x, pos.y, pos.z, yawFacingPlayer, 0.0f);
        npc.setHeadYaw(yawFacingPlayer);
        npc.setBodyYaw(yawFacingPlayer);
        if (customTitle != null && !customTitle.isBlank()) {
            npc.setCustomName(Text.literal(customTitle));
        } else {
            npc.setCustomName(Text.literal(role.formattedNameTag));
        }
        npc.setCustomNameVisible(true);
        npc.setPersistent();
        world.spawnEntity(npc);
        return npc;
    }

    public static void register() {
        FabricDefaultAttributeRegistry.register(MALAKOR_NPC, MarketNpcEntity.createNpcAttributes());
        FabricDefaultAttributeRegistry.register(GARMOND_NPC, MarketNpcEntity.createNpcAttributes());
        FabricDefaultAttributeRegistry.register(MARGARET_NPC, MarketNpcEntity.createNpcAttributes());
        FabricDefaultAttributeRegistry.register(CORVUS_NPC, MarketNpcEntity.createNpcAttributes());
        FabricDefaultAttributeRegistry.register(ELENA_NPC, MarketNpcEntity.createNpcAttributes());
    }
}
