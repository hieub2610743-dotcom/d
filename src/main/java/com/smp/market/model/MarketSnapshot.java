package com.smp.market.model;

import java.util.ArrayList;
import java.util.List;

public class MarketSnapshot {
    public int npcEntityId;
    public NpcRole role;
    public int sellTaxPercent;
    public int buyTaxPercent;
    public int legendaryMultiplier;
    public int legendaryTaxPercent;
    public String nonEligibleLegendaryMode;
    public boolean requireConfirmationForLegendary;

    public int copperCount;
    public int silverCount;
    public int goldCount;
    public int platinumCount;
    public long totalCopper;
    public boolean currencyModPresent;

    public List<BuyEntryView> buyEntries = new ArrayList<>();
    public List<SellEntryView> sellEntries = new ArrayList<>();

    public String toastMessage = "";
    public byte toastLevel = 0; // 0=none, 1=success, 2=error, 3=legendary/tax-exempt

    public static class BuyEntryView {
        public String itemId;
        public String displayName;
        public int lotSize;
        public long basePrice;
        public int buyTaxPercent;
        public long finalPrice;
        public int tier;
        public String category;
        public int playerOwnedCount;
    }

    public static class SellEntryView {
        public String itemId;
        public String displayName;
        public int lotSize;
        public long basePrice;
        public int tier;
        public String category;
        public ForgeQuality quality;
        public boolean legendaryEligible;
        public boolean blockedLegendary;
        public boolean rejected;
        public boolean taxExempt;
        public long unitGrossPrice;
        public int taxPercent;
        public long unitTaxAmount;
        public long unitNetPrice;
        public int availableItems;
        public int maxLots;
        public String note;
    }
}
