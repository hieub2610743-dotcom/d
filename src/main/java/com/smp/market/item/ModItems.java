package com.smp.market.item;

import com.smp.market.SmpMarketMod;
import com.smp.market.entity.ModEntities;
import net.fabricmc.fabric.api.item.v1.FabricItemSettings;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public final class ModItems {
    public static final Item MALAKOR_SPAWN_EGG = register(
        "malakor_spawn_egg",
        new SpawnEggItem(ModEntities.MALAKOR_NPC, 0x1A2D36, 0x38D6C4, new FabricItemSettings())
    );

    public static final Item GARMOND_SPAWN_EGG = register(
        "garmond_spawn_egg",
        new SpawnEggItem(ModEntities.GARMOND_NPC, 0x6E1A1A, 0xD8AA46, new FabricItemSettings())
    );

    public static final Item MARGARET_SPAWN_EGG = register(
        "margaret_spawn_egg",
        new SpawnEggItem(ModEntities.MARGARET_NPC, 0x446338, 0xE5B84B, new FabricItemSettings())
    );

    public static final Item CORVUS_SPAWN_EGG = register(
        "corvus_spawn_egg",
        new SpawnEggItem(ModEntities.CORVUS_NPC, 0x123447, 0x36BAF2, new FabricItemSettings())
    );

    public static final Item ELENA_SPAWN_EGG = register(
        "elena_spawn_egg",
        new SpawnEggItem(ModEntities.ELENA_NPC, 0x17473A, 0xE7C57D, new FabricItemSettings())
    );

    public static final ItemGroup MARKET_TAB = Registry.register(
        Registries.ITEM_GROUP,
        new Identifier(SmpMarketMod.MOD_ID, "market_tab"),
        FabricItemGroup.builder()
            .displayName(Text.translatable("itemGroup.smp_market.market_tab"))
            .icon(() -> new ItemStack(GARMOND_SPAWN_EGG))
            .entries((context, entries) -> {
                entries.add(MALAKOR_SPAWN_EGG);
                entries.add(GARMOND_SPAWN_EGG);
                entries.add(MARGARET_SPAWN_EGG);
                entries.add(CORVUS_SPAWN_EGG);
                entries.add(ELENA_SPAWN_EGG);
            })
            .build()
    );

    private ModItems() {}

    private static Item register(String name, Item item) {
        return Registry.register(Registries.ITEM, new Identifier(SmpMarketMod.MOD_ID, name), item);
    }

    public static void register() {
        // Static fields initialize registrations
    }
}
