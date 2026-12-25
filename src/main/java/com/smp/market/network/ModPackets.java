package com.smp.market.network;

import com.smp.market.SmpMarketMod;
import com.smp.market.config.MarketConfig;
import com.smp.market.entity.MarketNpcEntity;
import com.smp.market.model.DialogueSnapshot;
import com.smp.market.model.ForgeQuality;
import com.smp.market.model.MarketSnapshot;
import com.smp.market.model.NpcRole;
import com.smp.market.service.CurrencyBridge;
import com.smp.market.service.MarketService;
import net.minecraft.entity.player.PlayerInventory;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

public final class ModPackets {
    public static final Identifier OPEN_MARKET = new Identifier(SmpMarketMod.MOD_ID, "open_market");
    public static final Identifier REFRESH_MARKET = new Identifier(SmpMarketMod.MOD_ID, "refresh_market");
    public static final Identifier TRADE_ACTION = new Identifier(SmpMarketMod.MOD_ID, "trade_action");
    public static final Identifier OPEN_DIALOGUE = new Identifier(SmpMarketMod.MOD_ID, "open_dialogue");

    private ModPackets() {}

    public static void registerServerReceivers() {
        ServerPlayNetworking.registerGlobalReceiver(TRADE_ACTION, (server, player, handler, buf, responseSender) -> {
            int entityId = buf.readInt();
            boolean isBuy = buf.readBoolean();
            String itemId = buf.readString(128);
            String qualityId = buf.readString(32);
            int lotQty = buf.readInt();
            server.execute(() -> MarketService.handleTrade(player, entityId, isBuy, itemId, qualityId, lotQty));
        });
    }

    public static void sendSnapshot(ServerPlayerEntity player, Identifier channel, MarketSnapshot snap) {
        PacketByteBuf buf = PacketByteBufs.create();
        writeSnapshot(buf, snap);
        ServerPlayNetworking.send(player, channel, buf);
    }

    public static void writeSnapshot(PacketByteBuf buf, MarketSnapshot snap) {
        buf.writeInt(snap.npcEntityId);
        buf.writeString(snap.role.id, 32);
        buf.writeInt(snap.sellTaxPercent);
        buf.writeInt(snap.buyTaxPercent);
        buf.writeInt(snap.legendaryMultiplier);
        buf.writeInt(snap.legendaryTaxPercent);
        buf.writeString(snap.nonEligibleLegendaryMode, 32);
        buf.writeBoolean(snap.requireConfirmationForLegendary);

        buf.writeInt(snap.copperCount);
        buf.writeInt(snap.silverCount);
        buf.writeInt(snap.goldCount);
        buf.writeInt(snap.platinumCount);
        buf.writeLong(snap.totalCopper);
        buf.writeBoolean(snap.currencyModPresent);

        buf.writeString(snap.toastMessage, 256);
        buf.writeByte(snap.toastLevel);

        buf.writeInt(snap.buyEntries.size());
        for (MarketSnapshot.BuyEntryView bv : snap.buyEntries) {
            buf.writeString(bv.itemId, 128);
            buf.writeString(bv.displayName, 96);
            buf.writeInt(bv.lotSize);
            buf.writeLong(bv.basePrice);
            buf.writeInt(bv.buyTaxPercent);
            buf.writeLong(bv.finalPrice);
            buf.writeInt(bv.tier);
            buf.writeString(bv.category, 64);
            buf.writeInt(bv.playerOwnedCount);
        }

        buf.writeInt(snap.sellEntries.size());
        for (MarketSnapshot.SellEntryView sv : snap.sellEntries) {
            buf.writeString(sv.itemId, 128);
            buf.writeString(sv.displayName, 96);
            buf.writeInt(sv.lotSize);
            buf.writeLong(sv.basePrice);
            buf.writeInt(sv.tier);
            buf.writeString(sv.category, 64);
            buf.writeString(sv.quality.id, 32);
            buf.writeBoolean(sv.legendaryEligible);
            buf.writeBoolean(sv.blockedLegendary);
            buf.writeBoolean(sv.rejected);
            buf.writeBoolean(sv.taxExempt);
            buf.writeLong(sv.unitGrossPrice);
            buf.writeInt(sv.taxPercent);
            buf.writeLong(sv.unitTaxAmount);
            buf.writeLong(sv.unitNetPrice);
            buf.writeInt(sv.availableItems);
            buf.writeInt(sv.maxLots);
            buf.writeString(sv.note == null ? "" : sv.note, 160);
        }
    }

    public static MarketSnapshot readSnapshot(PacketByteBuf buf) {
        MarketSnapshot snap = new MarketSnapshot();
        snap.npcEntityId = buf.readInt();
        NpcRole parsedRole = NpcRole.byId(buf.readString(32));
        snap.role = parsedRole == null ? NpcRole.MALAKOR : parsedRole;
        snap.sellTaxPercent = buf.readInt();
        snap.buyTaxPercent = buf.readInt();
        snap.legendaryMultiplier = buf.readInt();
        snap.legendaryTaxPercent = buf.readInt();
        snap.nonEligibleLegendaryMode = buf.readString(32);
        snap.requireConfirmationForLegendary = buf.readBoolean();

        snap.copperCount = buf.readInt();
        snap.silverCount = buf.readInt();
        snap.goldCount = buf.readInt();
        snap.platinumCount = buf.readInt();
        snap.totalCopper = buf.readLong();
        snap.currencyModPresent = buf.readBoolean();

        snap.toastMessage = buf.readString(256);
        snap.toastLevel = buf.readByte();

        int buyCount = buf.readInt();
        for (int i = 0; i < buyCount; i++) {
            MarketSnapshot.BuyEntryView bv = new MarketSnapshot.BuyEntryView();
            bv.itemId = buf.readString(128);
            bv.displayName = buf.readString(96);
            bv.lotSize = buf.readInt();
            bv.basePrice = buf.readLong();
            bv.buyTaxPercent = buf.readInt();
            bv.finalPrice = buf.readLong();
            bv.tier = buf.readInt();
            bv.category = buf.readString(64);
            bv.playerOwnedCount = buf.readInt();
            snap.buyEntries.add(bv);
        }

        int sellCount = buf.readInt();
        for (int i = 0; i < sellCount; i++) {
            MarketSnapshot.SellEntryView sv = new MarketSnapshot.SellEntryView();
            sv.itemId = buf.readString(128);
            sv.displayName = buf.readString(96);
            sv.lotSize = buf.readInt();
            sv.basePrice = buf.readLong();
            sv.tier = buf.readInt();
            sv.category = buf.readString(64);
            sv.quality = ForgeQuality.byId(buf.readString(32));
            sv.legendaryEligible = buf.readBoolean();
            sv.blockedLegendary = buf.readBoolean();
            sv.rejected = buf.readBoolean();
            sv.taxExempt = buf.readBoolean();
            sv.unitGrossPrice = buf.readLong();
            sv.taxPercent = buf.readInt();
            sv.unitTaxAmount = buf.readLong();
            sv.unitNetPrice = buf.readLong();
            sv.availableItems = buf.readInt();
            sv.maxLots = buf.readInt();
            sv.note = buf.readString(160);
            snap.sellEntries.add(sv);
        }
        return snap;
    }

    public static PacketByteBuf buildTradeAction(int entityId, boolean isBuy, String itemId, String qualityId, int lotQty) {
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeInt(entityId);
        buf.writeBoolean(isBuy);
        buf.writeString(itemId == null ? "" : itemId, 128);
        buf.writeString(qualityId == null ? "standard" : qualityId, 32);
        buf.writeInt(lotQty);
        return buf;
    }

    public static void sendOpenDialogue(ServerPlayerEntity player, MarketNpcEntity npc) {
        MarketConfig cfg = MarketConfig.get();
        PlayerInventory inv = player.getInventory();
        int[] counts = CurrencyBridge.getCoinCounts(inv);

        DialogueSnapshot snap = new DialogueSnapshot();
        snap.npcEntityId = npc.getId();
        snap.role = npc.getRole();
        snap.displayName = npc.hasCustomName() && npc.getCustomName() != null
            ? npc.getCustomName().getString()
            : npc.getRole().title;
        snap.sellTaxPercent = cfg.sellTaxPercent;
        snap.buyTaxPercent = cfg.buyTaxPercent;
        snap.legendaryMultiplier = cfg.legendaryMultiplier;
        snap.legendaryTaxPercent = cfg.legendaryTaxPercent;
        snap.legendaryWhitelistCount = cfg.legendaryWhitelist.size();
        snap.corvusTaxExemptCount = cfg.corvusTaxExemptIds.size();
        snap.corvusTaxExemptPercent = cfg.corvusTaxExemptPercent;
        snap.copperCount = counts[0];
        snap.silverCount = counts[1];
        snap.goldCount = counts[2];
        snap.platinumCount = counts[3];
        snap.totalCopper = CurrencyBridge.getTotalCopper(inv);
        snap.currencyModPresent = CurrencyBridge.isCurrencyModPresent();

        PacketByteBuf buf = PacketByteBufs.create();
        writeDialogueSnapshot(buf, snap);
        ServerPlayNetworking.send(player, OPEN_DIALOGUE, buf);
    }

    public static void writeDialogueSnapshot(PacketByteBuf buf, DialogueSnapshot snap) {
        buf.writeInt(snap.npcEntityId);
        buf.writeString(snap.role.id, 32);
        buf.writeString(snap.displayName == null ? "" : snap.displayName, 96);
        buf.writeInt(snap.sellTaxPercent);
        buf.writeInt(snap.buyTaxPercent);
        buf.writeInt(snap.legendaryMultiplier);
        buf.writeInt(snap.legendaryTaxPercent);
        buf.writeInt(snap.legendaryWhitelistCount);
        buf.writeInt(snap.corvusTaxExemptCount);
        buf.writeInt(snap.corvusTaxExemptPercent);
        buf.writeInt(snap.copperCount);
        buf.writeInt(snap.silverCount);
        buf.writeInt(snap.goldCount);
        buf.writeInt(snap.platinumCount);
        buf.writeLong(snap.totalCopper);
        buf.writeBoolean(snap.currencyModPresent);
    }

    public static DialogueSnapshot readDialogueSnapshot(PacketByteBuf buf) {
        DialogueSnapshot snap = new DialogueSnapshot();
        snap.npcEntityId = buf.readInt();
        NpcRole parsedRole = NpcRole.byId(buf.readString(32));
        snap.role = parsedRole == null ? NpcRole.ELENA : parsedRole;
        snap.displayName = buf.readString(96);
        snap.sellTaxPercent = buf.readInt();
        snap.buyTaxPercent = buf.readInt();
        snap.legendaryMultiplier = buf.readInt();
        snap.legendaryTaxPercent = buf.readInt();
        snap.legendaryWhitelistCount = buf.readInt();
        snap.corvusTaxExemptCount = buf.readInt();
        snap.corvusTaxExemptPercent = buf.readInt();
        snap.copperCount = buf.readInt();
        snap.silverCount = buf.readInt();
        snap.goldCount = buf.readInt();
        snap.platinumCount = buf.readInt();
        snap.totalCopper = buf.readLong();
        snap.currencyModPresent = buf.readBoolean();
        return snap;
    }
}
