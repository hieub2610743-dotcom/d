package com.smp.market.service;

import com.smp.market.config.MarketConfig;
import com.smp.market.entity.MarketNpcEntity;
import com.smp.market.model.ForgeQuality;
import com.smp.market.model.MarketEntry;
import com.smp.market.model.MarketSnapshot;
import com.smp.market.model.NpcRole;
import com.smp.market.network.ModPackets;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class MarketService {
    private static final Map<UUID, Long> COOLDOWNS = new ConcurrentHashMap<>();

    private MarketService() {}

    public static void clearPlayer(UUID uuid) {
        COOLDOWNS.remove(uuid);
    }

    private static boolean checkAndUpdateCooldown(ServerPlayerEntity player) {
        long now = System.currentTimeMillis();
        long cd = MarketConfig.get().tradeCooldownMs;
        Long prev = COOLDOWNS.get(player.getUuid());
        if (prev != null && now - prev < cd) {
            return false;
        }
        COOLDOWNS.put(player.getUuid(), now);
        return true;
    }

    public static MarketNpcEntity validateNpc(ServerPlayerEntity player, int entityId) {
        Entity entity = player.getServerWorld().getEntityById(entityId);
        if (!(entity instanceof MarketNpcEntity npc) || !npc.isAlive()) {
            return null;
        }
        double maxDist = MarketConfig.get().maxInteractDistance;
        if (player.squaredDistanceTo(npc) > maxDist * maxDist) {
            return null;
        }
        return npc;
    }

    public static Optional<Item> resolveItem(String itemId) {
        Identifier id = Identifier.tryParse(itemId);
        if (id == null) {
            return Optional.empty();
        }
        return Registries.ITEM.getOrEmpty(id).filter(item -> item != Items.AIR);
    }

    public static MarketSnapshot buildSnapshot(ServerPlayerEntity player, MarketNpcEntity npc, String toastMsg, byte toastLevel) {
        MarketConfig cfg = MarketConfig.get();
        NpcRole role = npc.getRole();
        PlayerInventory inv = player.getInventory();

        MarketSnapshot snap = new MarketSnapshot();
        snap.npcEntityId = npc.getId();
        snap.role = role;
        snap.sellTaxPercent = cfg.sellTaxPercent;
        snap.buyTaxPercent = cfg.buyTaxPercent;
        snap.legendaryMultiplier = cfg.legendaryMultiplier;
        snap.legendaryTaxPercent = cfg.legendaryTaxPercent;
        snap.nonEligibleLegendaryMode = cfg.nonEligibleLegendaryMode;
        snap.requireConfirmationForLegendary = cfg.requireConfirmationForLegendary;

        int[] counts = CurrencyBridge.getCoinCounts(inv);
        snap.copperCount = counts[0];
        snap.silverCount = counts[1];
        snap.goldCount = counts[2];
        snap.platinumCount = counts[3];
        snap.totalCopper = CurrencyBridge.getTotalCopper(inv);
        snap.currencyModPresent = CurrencyBridge.isCurrencyModPresent();
        snap.toastMessage = toastMsg == null ? "" : toastMsg;
        snap.toastLevel = toastLevel;

        List<MarketEntry> entries = cfg.getEntriesForRole(role);

        // Build Buy tab entries (empty for Margaret)
        if (role.allowsBuyingFromNpc) {
            for (MarketEntry entry : entries) {
                Optional<Item> opt = resolveItem(entry.itemId);
                if (opt.isEmpty()) {
                    continue;
                }
                Item item = opt.get();
                MarketSnapshot.BuyEntryView bv = new MarketSnapshot.BuyEntryView();
                bv.itemId = entry.itemId;
                bv.displayName = entry.displayName;
                bv.lotSize = entry.lotSize;
                bv.basePrice = entry.basePrice;
                bv.buyTaxPercent = cfg.buyTaxPercent;
                bv.finalPrice = MarketPricing.computeBuyUnitPrice(entry);
                bv.tier = entry.tier;
                bv.category = entry.category;
                bv.playerOwnedCount = countMatchingInMain(inv, item, role.supportsForgeQuality ? ForgeQuality.STANDARD : null);
                snap.buyEntries.add(bv);
            }
        }

        // Build Sell tab entries (Garmond splits per quality found in player's main inventory)
        for (MarketEntry entry : entries) {
            Optional<Item> opt = resolveItem(entry.itemId);
            if (opt.isEmpty()) {
                continue;
            }
            Item item = opt.get();

            if (role.supportsForgeQuality) {
                Map<ForgeQuality, Integer> byQuality = countByQualityInMain(inv, item);
                if (byQuality.isEmpty()) {
                    // Show reference standard row with 0 owned so players can browse buyback prices
                    snap.sellEntries.add(makeSellView(role, entry, ForgeQuality.STANDARD, 0));
                } else {
                    byQuality.entrySet().stream()
                        .sorted(Comparator.comparingInt(e -> -e.getKey().order))
                        .forEach(e -> snap.sellEntries.add(makeSellView(role, entry, e.getKey(), e.getValue())));
                }
            } else {
                int owned = countMatchingInMain(inv, item, null);
                snap.sellEntries.add(makeSellView(role, entry, ForgeQuality.STANDARD, owned));
            }
        }

        return snap;
    }

    private static MarketSnapshot.SellEntryView makeSellView(NpcRole role, MarketEntry entry, ForgeQuality quality, int owned) {
        MarketPricing.SellQuote quote = MarketPricing.computeSellQuote(role, entry, quality);
        MarketSnapshot.SellEntryView sv = new MarketSnapshot.SellEntryView();
        sv.itemId = entry.itemId;
        sv.displayName = entry.displayName;
        sv.lotSize = entry.lotSize;
        sv.basePrice = entry.basePrice;
        sv.tier = entry.tier;
        sv.category = entry.category;
        sv.quality = quality;
        sv.legendaryEligible = quote.legendaryEligible;
        sv.blockedLegendary = quote.blockedLegendary;
        sv.rejected = quote.rejected;
        sv.taxExempt = quote.taxExempt;
        sv.unitGrossPrice = quote.unitGrossPrice;
        sv.taxPercent = quote.taxPercent;
        sv.unitTaxAmount = quote.unitTaxAmount;
        sv.unitNetPrice = quote.unitNetPrice;
        sv.availableItems = owned;
        sv.maxLots = quote.rejected ? 0 : (owned / Math.max(1, entry.lotSize));
        sv.note = quote.note;
        return sv;
    }

    public static void openForPlayer(ServerPlayerEntity player, MarketNpcEntity npc) {
        if (npc.getRole() == NpcRole.ELENA) {
            ModPackets.sendOpenDialogue(player, npc);
            return;
        }
        MarketSnapshot snap = buildSnapshot(player, npc, "", (byte) 0);
        ModPackets.sendSnapshot(player, ModPackets.OPEN_MARKET, snap);
    }

    public static void handleTrade(ServerPlayerEntity player, int entityId, boolean isBuy, String itemId, String qualityId, int lotQty) {
        MarketNpcEntity npc = validateNpc(player, entityId);
        if (npc == null) {
            player.sendMessage(Text.literal("§c[Thương Hội] Thương nhân đã ở quá xa hoặc không còn tồn tại."), true);
            return;
        }
        if (npc.getRole() == NpcRole.ELENA) {
            return;
        }
        if (!checkAndUpdateCooldown(player)) {
            return;
        }
        if (lotQty <= 0 || lotQty > 64) {
            sendRefresh(player, npc, "Số lượng lô không hợp lệ (1–64).", (byte) 2);
            return;
        }
        if (!CurrencyBridge.isCurrencyModPresent()) {
            sendRefresh(player, npc, "Chưa cài mod smp_currency để giao dịch tiền xu!", (byte) 2);
            return;
        }
        MarketConfig cfg = MarketConfig.get();
        NpcRole role = npc.getRole();
        MarketEntry entry = cfg.findEntry(role, itemId);
        if (entry == null) {
            sendRefresh(player, npc, "Vật phẩm không thuộc quầy của " + role.shortName + ".", (byte) 2);
            return;
        }
        Optional<Item> optItem = resolveItem(entry.itemId);
        if (optItem.isEmpty()) {
            sendRefresh(player, npc, "Không tìm thấy ID vật phẩm: " + entry.itemId, (byte) 2);
            return;
        }
        Item item = optItem.get();

        if (isBuy) {
            processBuy(player, npc, entry, item, lotQty);
        } else {
            ForgeQuality requestedQuality = role.supportsForgeQuality ? ForgeQuality.byId(qualityId) : ForgeQuality.STANDARD;
            processSell(player, npc, entry, item, requestedQuality, lotQty);
        }
    }

    private static void processBuy(ServerPlayerEntity player, MarketNpcEntity npc, MarketEntry entry, Item item, int lotQty) {
        if (!npc.getRole().allowsBuyingFromNpc) {
            playFail(player);
            sendRefresh(player, npc, npc.getRole().shortName + " CHỈ THU MUA, không bán hàng!", (byte) 2);
            return;
        }
        long unitPrice = MarketPricing.computeBuyUnitPrice(entry);
        long totalCost = unitPrice * (long) lotQty;
        long totalItems = (long) entry.lotSize * (long) lotQty;

        long balance = CurrencyBridge.getTotalCopper(player.getInventory());
        if (balance < totalCost) {
            playFail(player);
            sendRefresh(player, npc, "Thiếu " + CurrencyBridge.formatVi(totalCost - balance) + " Đ để mua!", (byte) 2);
            return;
        }
        if (!CurrencyBridge.chargeCopper(player, totalCost)) {
            playFail(player);
            sendRefresh(player, npc, "Không thể trừ tiền trong túi đồ.", (byte) 2);
            return;
        }
        boolean dropped = CurrencyBridge.giveItemAmount(player, item, totalItems);
        player.getWorld().playSound(null, player.getBlockPos(), SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, SoundCategory.PLAYERS, 0.7f, 1.15f);
        String msg = "Đã mua ×" + totalItems + " " + entry.displayName + " (-" + CurrencyBridge.formatVi(totalCost) + " Đ)"
            + (dropped ? " · Đồ dư rơi xuống chân." : "");
        sendRefresh(player, npc, msg, (byte) 1);
    }

    private static void processSell(ServerPlayerEntity player, MarketNpcEntity npc, MarketEntry entry, Item item, ForgeQuality quality, int lotQty) {
        NpcRole role = npc.getRole();
        MarketPricing.SellQuote quote = MarketPricing.computeSellQuote(role, entry, quality);
        if (quote.rejected) {
            playFail(player);
            sendRefresh(player, npc, quote.note, (byte) 2);
            return;
        }

        int itemsNeeded = entry.lotSize * lotQty;
        PlayerInventory inv = player.getInventory();
        ForgeQuality filterQuality = role.supportsForgeQuality ? quality : null;
        int owned = countMatchingInMain(inv, item, filterQuality);
        if (owned < itemsNeeded) {
            playFail(player);
            sendRefresh(player, npc, "Bạn chỉ có " + owned + " / " + itemsNeeded + " vật phẩm hợp lệ trong túi.", (byte) 2);
            return;
        }

        int removed = removeMatchingFromMain(inv, item, filterQuality, itemsNeeded);
        if (removed < itemsNeeded) {
            playFail(player);
            sendRefresh(player, npc, "Giao dịch không khớp số lượng.", (byte) 2);
            return;
        }
        inv.markDirty();

        long payout = quote.unitNetPrice * (long) lotQty;
        boolean dropped = CurrencyBridge.giveCopper(player, payout);

        if (quote.legendaryEligible) {
            player.getWorld().playSound(null, player.getBlockPos(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.PLAYERS, 0.85f, 1.0f);
            if (MarketConfig.get().broadcastLegendarySale) {
                MinecraftServer server = player.getServer();
                if (server != null) {
                    Text announce = Text.literal(
                        "§6[ĐẠI THƯƠNG HỘI] §e" + player.getName().getString()
                        + " §fvừa bán §6★ " + entry.displayName + " (Huyền thoại) ×" + itemsNeeded
                        + " §fcho §cGarmond §fvới giá §e" + CurrencyBridge.formatVi(payout) + " Đ §7("
                        + CurrencyBridge.formatDenomCompact(payout) + ")!"
                    );
                    server.getPlayerManager().broadcast(announce, false);
                }
            }
            String msg = "★ ĐẠI PHÁT TÀI! +" + CurrencyBridge.formatVi(payout) + " Đ ("
                + CurrencyBridge.formatDenomCompact(payout) + ")"
                + (dropped ? " · Tiền dư rơi xuống chân." : "");
            sendRefresh(player, npc, msg, (byte) 3);
        } else if (quote.taxExempt) {
            player.getWorld().playSound(null, player.getBlockPos(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.PLAYERS, 0.85f, 1.0f);
            if (MarketConfig.get().broadcastCorvusT5Sale) {
                MinecraftServer server = player.getServer();
                if (server != null) {
                    Text announce = Text.literal(
                        "§b[ĐẠI THƯƠNG HỘI] §e" + player.getName().getString()
                        + " §fvừa bán §6★ " + entry.displayName + " (Boss T5) ×" + itemsNeeded
                        + " §fcho §bCorvus §fvới giá gốc §e" + CurrencyBridge.formatVi(payout) + " Đ §7("
                        + CurrencyBridge.formatDenomCompact(payout) + ")!"
                    );
                    server.getPlayerManager().broadcast(announce, false);
                }
            }
            String msg = "★ ĐÃ BÁN MIỄN THUẾ! +" + CurrencyBridge.formatVi(payout) + " Đ ("
                + CurrencyBridge.formatDenomCompact(payout) + ")"
                + (dropped ? " · Tiền dư rơi xuống chân." : "");
            sendRefresh(player, npc, msg, (byte) 3);
        } else {
            player.getWorld().playSound(null, player.getBlockPos(), SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, SoundCategory.PLAYERS, 0.7f, 0.95f);
            String prefix = quote.blockedLegendary ? "Đã thu giá Chuẩn (-" + quote.taxPercent + "%): " : "Đã bán ×" + itemsNeeded + " " + entry.displayName + ": ";
            String msg = prefix + "+" + CurrencyBridge.formatVi(payout) + " Đ"
                + (dropped ? " · Tiền dư rơi xuống chân." : "");
            sendRefresh(player, npc, msg, (byte) 1);
        }
    }

    private static void sendRefresh(ServerPlayerEntity player, MarketNpcEntity npc, String msg, byte level) {
        MarketSnapshot snap = buildSnapshot(player, npc, msg, level);
        ModPackets.sendSnapshot(player, ModPackets.REFRESH_MARKET, snap);
    }

    private static void playFail(ServerPlayerEntity player) {
        player.getWorld().playSound(null, player.getBlockPos(), SoundEvents.ENTITY_VILLAGER_NO, SoundCategory.PLAYERS, 0.7f, 1.0f);
    }

    public static int countMatchingInMain(PlayerInventory inv, Item target, ForgeQuality requiredQuality) {
        int sum = 0;
        for (int i = 0; i < inv.main.size(); i++) {
            ItemStack stack = inv.main.get(i);
            if (!stack.isEmpty() && stack.getItem() == target) {
                if (requiredQuality == null || ForgeQualityDetector.detect(stack) == requiredQuality) {
                    sum += stack.getCount();
                }
            }
        }
        return sum;
    }

    private static Map<ForgeQuality, Integer> countByQualityInMain(PlayerInventory inv, Item target) {
        Map<ForgeQuality, Integer> map = new EnumMap<>(ForgeQuality.class);
        for (int i = 0; i < inv.main.size(); i++) {
            ItemStack stack = inv.main.get(i);
            if (!stack.isEmpty() && stack.getItem() == target) {
                ForgeQuality q = ForgeQualityDetector.detect(stack);
                map.put(q, map.getOrDefault(q, 0) + stack.getCount());
            }
        }
        return map;
    }

    private static int removeMatchingFromMain(PlayerInventory inv, Item target, ForgeQuality requiredQuality, int maxToRemove) {
        int rem = maxToRemove;
        for (int i = 0; i < inv.main.size() && rem > 0; i++) {
            ItemStack stack = inv.main.get(i);
            if (!stack.isEmpty() && stack.getItem() == target) {
                if (requiredQuality == null || ForgeQualityDetector.detect(stack) == requiredQuality) {
                    int take = Math.min(rem, stack.getCount());
                    stack.decrement(take);
                    rem -= take;
                }
            }
        }
        return maxToRemove - rem;
    }
}
