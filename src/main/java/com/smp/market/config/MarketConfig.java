package com.smp.market.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.smp.market.SmpMarketMod;
import com.smp.market.model.MarketEntry;
import com.smp.market.model.NpcRole;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class MarketConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Path CONFIG_PATH = FabricLoader.getInstance().getConfigDir().resolve("smp_market.json");

    public static final String MODE_STANDARD_TAXED = "STANDARD_TAXED";
    public static final String MODE_REJECT = "REJECT";

    public int sellTaxPercent = 90;
    public int buyTaxPercent = 0;
    public int legendaryMultiplier = 100;
    public int legendaryTaxPercent = 0;
    public double defectMultiplier = 0.60;
    public double fineMultiplier = 1.25;
    public String nonEligibleLegendaryMode = MODE_STANDARD_TAXED;
    public int minLegendaryTier = 1;
    public double maxInteractDistance = 8.0;
    public int tradeCooldownMs = 200;
    public boolean requireConfirmationForLegendary = true;
    public boolean broadcastLegendarySale = true;
    public boolean loreDetectionEnabled = true;
    public boolean allowDisplayNameFallback = false;

    // Corvus (Fishmonger) v1.1.0 settings: T5 Boss fish pay exact base price with 0% sell tax
    public int corvusTaxExemptPercent = 0;
    public boolean broadcastCorvusT5Sale = true;

    public List<String> qualityNbtKeys = new ArrayList<>(Arrays.asList(
        "SmpForgeQuality",
        "ForgeQuality",
        "forge_quality",
        "quality",
        "Quality",
        "grade",
        "Grade"
    ));

    public List<String> legendaryWhitelist = new ArrayList<>(defaultLegendaryWhitelist());
    public List<String> corvusTaxExemptIds = new ArrayList<>(defaultCorvusTaxExemptIds());
    public List<MarketEntry> malakorItems = new ArrayList<>(defaultMalakorItems());
    public List<MarketEntry> garmondItems = new ArrayList<>(defaultGarmondItems());
    public List<MarketEntry> margaretItems = new ArrayList<>(defaultMargaretItems());
    public List<MarketEntry> corvusItems = new ArrayList<>(defaultCorvusItems());

    private transient Set<String> cachedWhitelist = Collections.emptySet();
    private transient Set<String> cachedCorvusTaxExempt = Collections.emptySet();

    private static MarketConfig INSTANCE;

    public static MarketConfig get() {
        if (INSTANCE == null) {
            load();
        }
        return INSTANCE;
    }

    public static void load() {
        if (Files.exists(CONFIG_PATH)) {
            try {
                String raw = Files.readString(CONFIG_PATH, StandardCharsets.UTF_8);
                boolean needsMigrationSave = false;
                try {
                    JsonElement parsed = JsonParser.parseString(raw);
                    if (parsed != null && parsed.isJsonObject()) {
                        JsonObject obj = parsed.getAsJsonObject();
                        if (!obj.has("corvusItems")
                            || !obj.has("corvusTaxExemptIds")
                            || !obj.has("corvusTaxExemptPercent")
                            || !obj.has("broadcastCorvusT5Sale")) {
                            needsMigrationSave = true;
                        }
                    }
                } catch (Exception ignored) {
                    // Handled by fromJson below
                }

                MarketConfig loaded = GSON.fromJson(raw, MarketConfig.class);
                if (loaded != null) {
                    loaded.sanitize();
                    INSTANCE = loaded;
                    if (needsMigrationSave) {
                        save();
                        SmpMarketMod.LOGGER.info("Đã nâng cấp smp_market.json với cấu hình NPC Corvus ({} loài cá, {} loài T5 miễn thuế).",
                            loaded.corvusItems.size(), loaded.cachedCorvusTaxExempt.size());
                    } else {
                        SmpMarketMod.LOGGER.info("Đã tải cấu hình smp_market.json (thuế bán={}%, whitelist Huyền thoại={} món, Corvus={} loài cá).",
                            loaded.sellTaxPercent, loaded.cachedWhitelist.size(), loaded.corvusItems.size());
                    }
                    return;
                }
            } catch (Exception e) {
                SmpMarketMod.LOGGER.error("Không đọc được smp_market.json, dùng cấu hình mặc định.", e);
            }
        }
        INSTANCE = new MarketConfig();
        INSTANCE.sanitize();
        save();
    }

    public static void save() {
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            try (Writer writer = Files.newBufferedWriter(CONFIG_PATH, StandardCharsets.UTF_8)) {
                GSON.toJson(INSTANCE, writer);
            }
        } catch (IOException e) {
            SmpMarketMod.LOGGER.error("Không lưu được smp_market.json", e);
        }
    }

    public void sanitize() {
        sellTaxPercent = clamp(sellTaxPercent, 0, 99);
        buyTaxPercent = clamp(buyTaxPercent, 0, 100);
        legendaryMultiplier = Math.max(1, legendaryMultiplier);
        legendaryTaxPercent = clamp(legendaryTaxPercent, 0, 99);
        corvusTaxExemptPercent = clamp(corvusTaxExemptPercent, 0, 99);
        if (defectMultiplier <= 0.05 || defectMultiplier > 1.0) {
            defectMultiplier = 0.60;
        }
        if (fineMultiplier < 1.0 || fineMultiplier > 10.0) {
            fineMultiplier = 1.25;
        }
        if (!MODE_REJECT.equalsIgnoreCase(nonEligibleLegendaryMode)) {
            nonEligibleLegendaryMode = MODE_STANDARD_TAXED;
        } else {
            nonEligibleLegendaryMode = MODE_REJECT;
        }
        minLegendaryTier = clamp(minLegendaryTier, 1, 4);
        maxInteractDistance = Math.max(4.0, Math.min(16.0, maxInteractDistance));
        tradeCooldownMs = clamp(tradeCooldownMs, 50, 5000);

        if (qualityNbtKeys == null || qualityNbtKeys.isEmpty()) {
            qualityNbtKeys = new ArrayList<>(Arrays.asList("SmpForgeQuality", "ForgeQuality", "forge_quality", "quality", "Quality"));
        }
        if (legendaryWhitelist == null) {
            legendaryWhitelist = new ArrayList<>(defaultLegendaryWhitelist());
        }
        if (corvusTaxExemptIds == null) {
            corvusTaxExemptIds = new ArrayList<>(defaultCorvusTaxExemptIds());
        }
        if (malakorItems == null || malakorItems.isEmpty()) {
            malakorItems = new ArrayList<>(defaultMalakorItems());
        }
        if (garmondItems == null || garmondItems.isEmpty()) {
            garmondItems = new ArrayList<>(defaultGarmondItems());
        }
        if (margaretItems == null || margaretItems.isEmpty()) {
            margaretItems = new ArrayList<>(defaultMargaretItems());
        }
        if (corvusItems == null || corvusItems.isEmpty()) {
            corvusItems = new ArrayList<>(defaultCorvusItems());
        }

        Set<String> wl = new LinkedHashSet<>();
        for (String s : legendaryWhitelist) {
            if (s != null && !s.isBlank()) {
                wl.add(s.trim().toLowerCase(Locale.ROOT));
            }
        }
        cachedWhitelist = Collections.unmodifiableSet(wl);

        Set<String> exempt = new LinkedHashSet<>();
        for (String s : corvusTaxExemptIds) {
            if (s != null && !s.isBlank()) {
                exempt.add(s.trim().toLowerCase(Locale.ROOT));
            }
        }
        cachedCorvusTaxExempt = Collections.unmodifiableSet(exempt);
    }

    public boolean isLegendaryWhitelisted(MarketEntry entry) {
        if (entry == null || entry.itemId == null) {
            return false;
        }
        if (entry.tier < minLegendaryTier) {
            return false;
        }
        return cachedWhitelist.contains(entry.itemId.trim().toLowerCase(Locale.ROOT));
    }

    public boolean isCorvusTaxExempt(MarketEntry entry) {
        if (entry == null || entry.itemId == null) {
            return false;
        }
        return cachedCorvusTaxExempt.contains(entry.itemId.trim().toLowerCase(Locale.ROOT));
    }

    public List<MarketEntry> getEntriesForRole(NpcRole role) {
        return switch (role) {
            case MALAKOR -> malakorItems;
            case GARMOND -> garmondItems;
            case MARGARET -> margaretItems;
            case CORVUS -> corvusItems;
            case ELENA -> Collections.emptyList();
        };
    }

    public MarketEntry findEntry(NpcRole role, String itemId) {
        if (itemId == null) {
            return null;
        }
        for (MarketEntry entry : getEntriesForRole(role)) {
            if (itemId.equalsIgnoreCase(entry.itemId)) {
                return entry;
            }
        }
        return null;
    }

    private static int clamp(int val, int min, int max) {
        return Math.max(min, Math.min(max, val));
    }

    public static List<String> defaultLegendaryWhitelist() {
        return List.of(
            // T1 (1)
            "minecraft:shield",
            // T2 (10)
            "minecraft:iron_shovel",
            "minecraft:iron_hoe",
            "minecraft:iron_sword",
            "minecraft:iron_pickaxe",
            "minecraft:iron_axe",
            "minecraft:crossbow",
            "minecraft:iron_boots",
            "minecraft:iron_helmet",
            "minecraft:iron_leggings",
            "minecraft:iron_chestplate",
            // T3 (9)
            "minecraft:diamond_shovel",
            "minecraft:diamond_hoe",
            "minecraft:diamond_sword",
            "minecraft:diamond_pickaxe",
            "minecraft:diamond_axe",
            "minecraft:diamond_boots",
            "minecraft:diamond_helmet",
            "minecraft:diamond_leggings",
            "minecraft:diamond_chestplate",
            // T4 (9)
            "minecraft:netherite_shovel",
            "minecraft:netherite_hoe",
            "minecraft:netherite_sword",
            "minecraft:netherite_pickaxe",
            "minecraft:netherite_axe",
            "minecraft:netherite_boots",
            "minecraft:netherite_helmet",
            "minecraft:netherite_leggings",
            "minecraft:netherite_chestplate"
        );
    }

    public static List<String> defaultCorvusTaxExemptIds() {
        return List.of(
            "smp_fishing:crimson_dragonfish",
            "smp_fishing:golden_coral_king",
            "smp_fishing:glacial_narwhal",
            "smp_fishing:thunderbolt_leviathan",
            "smp_fishing:abyssal_ancient_fish"
        );
    }

    public static List<MarketEntry> defaultMalakorItems() {
        return List.of(
            new MarketEntry("minecraft:coal", "Than đá", 10, 20L, 0, "Khoáng sản"),
            new MarketEntry("minecraft:raw_copper", "Quặng đồng thô", 10, 20L, 0, "Khoáng sản"),
            new MarketEntry("minecraft:copper_ingot", "Thỏi đồng", 10, 30L, 0, "Khoáng sản"),
            new MarketEntry("minecraft:redstone", "Đá đỏ", 10, 30L, 0, "Khoáng sản"),
            new MarketEntry("minecraft:lapis_lazuli", "Lưu ly", 10, 40L, 0, "Khoáng sản"),
            new MarketEntry("minecraft:quartz", "Thạch anh Nether", 10, 50L, 0, "Khoáng sản"),
            new MarketEntry("minecraft:raw_iron", "Quặng sắt thô", 5, 60L, 0, "Khoáng sản"),
            new MarketEntry("minecraft:iron_ingot", "Thỏi sắt", 1, 20L, 0, "Kim loại"),
            new MarketEntry("minecraft:raw_gold", "Quặng vàng thô", 2, 50L, 0, "Khoáng sản"),
            new MarketEntry("minecraft:gold_ingot", "Thỏi vàng", 1, 30L, 0, "Kim loại"),
            new MarketEntry("minecraft:amethyst_shard", "Mảnh thạch anh tím", 4, 40L, 0, "Đá quý"),
            new MarketEntry("minecraft:emerald", "Ngọc lục bảo", 1, 40L, 0, "Đá quý"),
            new MarketEntry("minecraft:diamond", "Kim cương (Mốc chuẩn)", 1, 100L, 0, "Đá quý"),
            new MarketEntry("minecraft:ancient_debris", "Mảnh Cổ Đại", 1, 450L, 0, "Netherite"),
            new MarketEntry("minecraft:netherite_scrap", "Vụn Netherite", 1, 500L, 0, "Netherite"),
            new MarketEntry("minecraft:netherite_ingot", "Thỏi Netherite", 1, 2200L, 0, "Netherite")
        );
    }

    public static List<MarketEntry> defaultGarmondItems() {
        return List.of(
            // T1 (3: 1 whitelisted shield + 2 excluded utility)
            new MarketEntry("minecraft:flint_and_steel", "Dụng cụ đánh lửa", 1, 30L, 1, "Tiện ích"),
            new MarketEntry("minecraft:shears", "Kéo sắt", 1, 40L, 1, "Tiện ích"),
            new MarketEntry("minecraft:shield", "Khiên gỗ viền sắt", 1, 40L, 1, "Khiên"),
            // T2 (13: 10 whitelisted combat/tools/armor + 3 excluded stations)
            new MarketEntry("minecraft:iron_shovel", "Xẻng sắt", 1, 30L, 2, "Công cụ"),
            new MarketEntry("minecraft:iron_hoe", "Cuốc đất sắt", 1, 50L, 2, "Công cụ"),
            new MarketEntry("minecraft:iron_sword", "Kiếm sắt", 1, 50L, 2, "Vũ khí"),
            new MarketEntry("minecraft:smithing_table", "Bàn rèn", 1, 60L, 2, "Trạm rèn"),
            new MarketEntry("minecraft:iron_pickaxe", "Cúp sắt", 1, 70L, 2, "Công cụ"),
            new MarketEntry("minecraft:iron_axe", "Rìu sắt", 1, 70L, 2, "Công cụ"),
            new MarketEntry("minecraft:crossbow", "Nỏ chiến", 1, 80L, 2, "Vũ khí"),
            new MarketEntry("minecraft:iron_boots", "Ủng sắt", 1, 90L, 2, "Giáp"),
            new MarketEntry("minecraft:iron_helmet", "Mũ sắt", 1, 120L, 2, "Giáp"),
            new MarketEntry("minecraft:blast_furnace", "Lò nung cao cấp", 1, 120L, 2, "Trạm rèn"),
            new MarketEntry("minecraft:iron_leggings", "Quần sắt", 1, 160L, 2, "Giáp"),
            new MarketEntry("minecraft:iron_chestplate", "Giáp ngực sắt", 1, 180L, 2, "Giáp"),
            new MarketEntry("minecraft:anvil", "Đe rèn", 1, 650L, 2, "Trạm rèn"),
            // T3 (9: all whitelisted)
            new MarketEntry("minecraft:diamond_shovel", "Xẻng kim cương", 1, 130L, 3, "Công cụ"),
            new MarketEntry("minecraft:diamond_hoe", "Cuốc đất kim cương", 1, 240L, 3, "Công cụ"),
            new MarketEntry("minecraft:diamond_sword", "Kiếm kim cương", 1, 260L, 3, "Vũ khí"),
            new MarketEntry("minecraft:diamond_pickaxe", "Cúp kim cương", 1, 360L, 3, "Công cụ"),
            new MarketEntry("minecraft:diamond_axe", "Rìu kim cương", 1, 360L, 3, "Công cụ"),
            new MarketEntry("minecraft:diamond_boots", "Ủng kim cương", 1, 480L, 3, "Giáp"),
            new MarketEntry("minecraft:diamond_helmet", "Mũ kim cương", 1, 600L, 3, "Giáp"),
            new MarketEntry("minecraft:diamond_leggings", "Quần kim cương", 1, 840L, 3, "Giáp"),
            new MarketEntry("minecraft:diamond_chestplate", "Giáp ngực kim cương", 1, 960L, 3, "Giáp"),
            // T4 (9: all whitelisted)
            new MarketEntry("minecraft:netherite_shovel", "Xẻng Netherite", 1, 2600L, 4, "Công cụ"),
            new MarketEntry("minecraft:netherite_hoe", "Cuốc đất Netherite", 1, 2700L, 4, "Công cụ"),
            new MarketEntry("minecraft:netherite_sword", "Kiếm Netherite", 1, 2800L, 4, "Vũ khí"),
            new MarketEntry("minecraft:netherite_pickaxe", "Cúp Netherite", 1, 2900L, 4, "Công cụ"),
            new MarketEntry("minecraft:netherite_axe", "Rìu Netherite", 1, 2900L, 4, "Công cụ"),
            new MarketEntry("minecraft:netherite_boots", "Ủng Netherite", 1, 3000L, 4, "Giáp"),
            new MarketEntry("minecraft:netherite_helmet", "Mũ Netherite", 1, 3100L, 4, "Giáp"),
            new MarketEntry("minecraft:netherite_leggings", "Quần Netherite", 1, 3400L, 4, "Giáp"),
            new MarketEntry("minecraft:netherite_chestplate", "Giáp ngực Netherite", 1, 3600L, 4, "Giáp")
        );
    }

    public static List<MarketEntry> defaultMargaretItems() {
        return List.of(
            new MarketEntry("minecraft:wheat", "Lúa mì", 16, 20L, 0, "Cây trồng"),
            new MarketEntry("minecraft:carrot", "Cà rốt", 16, 20L, 0, "Cây trồng"),
            new MarketEntry("minecraft:potato", "Khoai tây", 16, 20L, 0, "Cây trồng"),
            new MarketEntry("minecraft:beetroot", "Củ dền", 16, 20L, 0, "Cây trồng"),
            new MarketEntry("minecraft:sugar_cane", "Mía", 16, 20L, 0, "Cây trồng"),
            new MarketEntry("minecraft:sweet_berries", "Quả mọng ngọt", 16, 20L, 0, "Cây trồng"),
            new MarketEntry("minecraft:melon_slice", "Miếng dưa hấu", 32, 20L, 0, "Cây trồng"),
            new MarketEntry("minecraft:pumpkin", "Bí ngô", 16, 30L, 0, "Cây trồng"),
            new MarketEntry("minecraft:cocoa_beans", "Hạt ca cao", 16, 30L, 0, "Cây trồng"),
            new MarketEntry("minecraft:baked_potato", "Khoai tây nướng", 16, 30L, 0, "Chế biến"),
            new MarketEntry("minecraft:bread", "Bánh mì", 8, 30L, 0, "Chế biến"),
            new MarketEntry("minecraft:hay_block", "Kiện rơm", 4, 40L, 0, "Cây trồng"),
            new MarketEntry("minecraft:honey_bottle", "Chai mật ong", 4, 50L, 0, "Chế biến"),
            new MarketEntry("minecraft:pumpkin_pie", "Bánh bí ngô", 4, 50L, 0, "Chế biến"),
            new MarketEntry("minecraft:cake", "Bánh kem", 1, 50L, 0, "Chế biến"),
            new MarketEntry("minecraft:golden_carrot", "Cà rốt vàng", 4, 100L, 0, "Cao cấp"),
            new MarketEntry("minecraft:golden_apple", "Táo vàng", 1, 250L, 0, "Cao cấp")
        );
    }

    public static List<MarketEntry> defaultCorvusItems() {
        return List.of(
            // T1 · Thường (lô ×10, thuế bán 90% -> 1–2 Đ/lô)
            new MarketEntry("smp_fishing:climbing_perch", "Cá Rô Đồng", 10, 10L, 1, "Cá thường"),
            new MarketEntry("smp_fishing:river_carp", "Cá Chép Sông", 10, 10L, 1, "Cá thường"),
            new MarketEntry("smp_fishing:flagtail_fish", "Cá Đuôi Cờ", 10, 20L, 1, "Cá thường"),
            new MarketEntry("smp_fishing:silver_herring", "Cá Trích Bạc", 10, 20L, 1, "Cá thường"),
            // T2 · Hiếm (lô ×10, thuế bán 90% -> 2–3 Đ/lô)
            new MarketEntry("smp_fishing:bluewing_flying_fish", "Cá Chuồn Cánh Xanh", 10, 20L, 2, "Cá hiếm"),
            new MarketEntry("smp_fishing:ebony_snakehead", "Cá Lóc Mun", 10, 20L, 2, "Cá hiếm"),
            new MarketEntry("smp_fishing:spotted_grouper", "Cá Mú Đốm", 10, 20L, 2, "Cá hiếm"),
            new MarketEntry("smp_fishing:electric_eel", "Cá Chình Điện", 10, 30L, 2, "Cá hiếm"),
            new MarketEntry("smp_fishing:mud_lanternfish", "Cá Đèn Lồng Bùn", 10, 30L, 2, "Cá hiếm"),
            // T3 · Sử thi (lô ×10, thuế bán 90% -> 3–4 Đ/lô)
            new MarketEntry("smp_fishing:bluefin_tuna", "Cá Ngừ Vây Xanh", 10, 30L, 3, "Cá sử thi"),
            new MarketEntry("smp_fishing:glow_cavefish", "Cá Hang Phát Quang", 10, 30L, 3, "Cá sử thi"),
            new MarketEntry("smp_fishing:venom_stingray", "Cá Đuối Gai Độc", 10, 30L, 3, "Cá sử thi"),
            new MarketEntry("smp_fishing:frost_cod", "Cá Tuyết Băng Giá", 10, 40L, 3, "Cá sử thi"),
            new MarketEntry("smp_fishing:silver_swordfish", "Cá Kiếm Bạc", 10, 40L, 3, "Cá sử thi"),
            // T4 · Cổ đại (lẻ ×1, thuế bán 90% -> 85–115 Đ)
            new MarketEntry("smp_fishing:golden_arowana", "Cá Rồng Hoàng Kim", 1, 850L, 4, "Cá cổ đại"),
            new MarketEntry("smp_fishing:sawshark", "Cá Mập Mỏ Cưa", 1, 920L, 4, "Cá cổ đại"),
            new MarketEntry("smp_fishing:obsidian_eel", "Lươn Hắc Diện", 1, 980L, 4, "Cá cổ đại"),
            new MarketEntry("smp_fishing:storm_behemoth", "Thủy Quái Mùa Bão", 1, 1150L, 4, "Cá cổ đại"),
            // T5 · Boss Huyền thoại (lẻ ×1, MIỄN THUẾ bán 0% — trả đúng giá gốc)
            new MarketEntry("smp_fishing:crimson_dragonfish", "Long Ngư Xích Huyết", 1, 225000L, 5, "Boss Thủy Quái"),
            new MarketEntry("smp_fishing:golden_coral_king", "Hoàng Kim San Hô Vương", 1, 230000L, 5, "Boss Thủy Quái"),
            new MarketEntry("smp_fishing:glacial_narwhal", "Kỳ Lân Băng Hà", 1, 240000L, 5, "Boss Thủy Quái"),
            new MarketEntry("smp_fishing:thunderbolt_leviathan", "Thủy Lôi Leviathan", 1, 275000L, 5, "Boss Thủy Quái"),
            new MarketEntry("smp_fishing:abyssal_ancient_fish", "U Minh Cổ Ngư", 1, 300000L, 5, "Boss Thủy Quái")
        );
    }
}
