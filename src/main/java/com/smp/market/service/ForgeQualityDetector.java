package com.smp.market.service;

import com.smp.market.config.MarketConfig;
import com.smp.market.model.ForgeQuality;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtString;
import net.minecraft.text.Text;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

public final class ForgeQualityDetector {
    public static final String PRIMARY_TAG = "SmpForgeQuality";
    private static final Pattern FORMATTING_CODES = Pattern.compile("(?i)§[0-9A-FK-OR]");
    private static final Pattern DIACRITICS = Pattern.compile("\\p{InCombiningDiacriticalMarks}+");
    private static final List<String> NESTED_COMPOUNDS = List.of("smp_forge", "SmpForge", "ForgeData", "forge");

    private ForgeQualityDetector() {}

    public static ForgeQuality detect(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.hasNbt()) {
            return ForgeQuality.STANDARD;
        }
        NbtCompound nbt = stack.getNbt();
        if (nbt == null) {
            return ForgeQuality.STANDARD;
        }

        MarketConfig cfg = MarketConfig.get();

        // 1. Check structured root NBT keys
        ForgeQuality q = readQualityFromCompound(nbt, cfg.qualityNbtKeys);
        if (q != null) {
            return q;
        }

        // 2. Check common nested forge compounds
        for (String nestedKey : NESTED_COMPOUNDS) {
            if (nbt.contains(nestedKey, NbtElement.COMPOUND_TYPE)) {
                q = readQualityFromCompound(nbt.getCompound(nestedKey), cfg.qualityNbtKeys);
                if (q != null) {
                    return q;
                }
            }
        }

        // 3. Check display.Lore (cannot be spoofed via vanilla Anvil renaming)
        if (cfg.loreDetectionEnabled && nbt.contains("display", NbtElement.COMPOUND_TYPE)) {
            NbtCompound display = nbt.getCompound("display");
            if (display.contains("Lore", NbtElement.LIST_TYPE)) {
                NbtList lore = display.getList("Lore", NbtElement.STRING_TYPE);
                for (int i = 0; i < lore.size(); i++) {
                    String plain = extractPlainText(lore.getString(i));
                    ForgeQuality parsed = parseTextKeyword(plain);
                    if (parsed != null) {
                        return parsed;
                    }
                }
            }
            // Optional display.Name fallback ONLY when explicitly enabled in config (default false = anti-anvil exploit)
            if (cfg.allowDisplayNameFallback && display.contains("Name", NbtElement.STRING_TYPE)) {
                String plain = extractPlainText(display.getString("Name"));
                ForgeQuality parsed = parseTextKeyword(plain);
                if (parsed != null) {
                    return parsed;
                }
            }
        }

        return ForgeQuality.STANDARD;
    }

    private static ForgeQuality readQualityFromCompound(NbtCompound compound, List<String> keys) {
        if (compound == null || keys == null) {
            return null;
        }
        for (String key : keys) {
            if (key != null && compound.contains(key, NbtElement.STRING_TYPE)) {
                ForgeQuality parsed = parseToken(compound.getString(key));
                if (parsed != null) {
                    return parsed;
                }
            }
        }
        return null;
    }

    private static ForgeQuality parseToken(String raw) {
        String norm = normalize(raw);
        if (norm.isEmpty()) {
            return null;
        }
        if (norm.equals("legendary") || norm.equals("huyen_thoai") || norm.equals("huyen thoai") || norm.equals("ht")) {
            return ForgeQuality.LEGENDARY;
        }
        if (norm.equals("fine") || norm.equals("tinh_xao") || norm.equals("tinh xao") || norm.equals("masterwork")) {
            return ForgeQuality.FINE;
        }
        if (norm.equals("defect") || norm.equals("flawed") || norm.equals("loi") || norm.equals("phe_pham") || norm.equals("hong")) {
            return ForgeQuality.DEFECT;
        }
        if (norm.equals("standard") || norm.equals("chuan") || norm.equals("common") || norm.equals("normal")) {
            return ForgeQuality.STANDARD;
        }
        return null;
    }

    private static ForgeQuality parseTextKeyword(String plain) {
        String norm = normalize(plain);
        if (norm.isEmpty()) {
            return null;
        }
        if (norm.contains("huyen thoai") || norm.contains("legendary")) {
            return ForgeQuality.LEGENDARY;
        }
        if (norm.contains("tinh xao") || norm.contains("masterwork") || norm.contains("pham chat: fine")) {
            return ForgeQuality.FINE;
        }
        if (norm.contains("phe pham") || norm.contains("pham chat: loi") || norm.contains("chat luong: loi") || norm.contains("flawed") || norm.contains("defect")) {
            return ForgeQuality.DEFECT;
        }
        return null;
    }

    private static String extractPlainText(String rawJsonOrString) {
        if (rawJsonOrString == null || rawJsonOrString.isEmpty()) {
            return "";
        }
        String trimmed = rawJsonOrString.trim();
        if (trimmed.startsWith("{") || trimmed.startsWith("[") || trimmed.startsWith("\"")) {
            try {
                Text parsed = Text.Serializer.fromJson(trimmed);
                if (parsed != null) {
                    return parsed.getString();
                }
            } catch (Exception ignored) {
                return trimmed;
            }
        }
        return trimmed;
    }

    private static String normalize(String input) {
        if (input == null) {
            return "";
        }
        String noColor = FORMATTING_CODES.matcher(input).replaceAll("");
        String replaced = noColor.replace('đ', 'd').replace('Đ', 'D');
        String decomposed = Normalizer.normalize(replaced, Normalizer.Form.NFD);
        return DIACRITICS.matcher(decomposed).replaceAll("").trim().toLowerCase(Locale.ROOT);
    }

    public static void applyQualityTag(ItemStack stack, ForgeQuality quality) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        NbtCompound nbt = stack.getOrCreateNbt();
        nbt.putString(PRIMARY_TAG, quality.id.toUpperCase(Locale.ROOT));

        NbtCompound display = nbt.getCompound("display");
        NbtList lore = new NbtList();
        String loreLine = switch (quality) {
            case LEGENDARY -> "§6★ Phẩm chất: Huyền thoại";
            case FINE -> "§b✦ Phẩm chất: Tinh xảo";
            case DEFECT -> "§c✖ Phẩm chất: Lỗi";
            case STANDARD -> "§7• Phẩm chất: Chuẩn";
        };
        lore.add(NbtString.of(Text.Serializer.toJson(Text.literal(loreLine))));
        display.put("Lore", lore);
        nbt.put("display", display);
    }

    public static void clearQualityTag(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.hasNbt()) {
            return;
        }
        NbtCompound nbt = stack.getNbt();
        if (nbt == null) {
            return;
        }
        nbt.remove(PRIMARY_TAG);
        if (nbt.contains("display", NbtElement.COMPOUND_TYPE)) {
            NbtCompound display = nbt.getCompound("display");
            if (display.contains("Lore", NbtElement.LIST_TYPE)) {
                NbtList lore = display.getList("Lore", NbtElement.STRING_TYPE);
                NbtList kept = new NbtList();
                for (int i = 0; i < lore.size(); i++) {
                    String plain = normalize(extractPlainText(lore.getString(i)));
                    if (!plain.contains("pham chat:")) {
                        kept.add(lore.get(i));
                    }
                }
                if (kept.isEmpty()) {
                    display.remove("Lore");
                } else {
                    display.put("Lore", kept);
                }
            }
        }
    }
}
