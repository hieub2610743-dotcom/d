package com.smp.market.model;

public class MarketEntry {
    public String itemId;
    public String displayName;
    public int lotSize;
    public long basePrice;
    public int tier;
    public String category;

    public MarketEntry() {
        this.itemId = "minecraft:air";
        this.displayName = "";
        this.lotSize = 1;
        this.basePrice = 10L;
        this.tier = 0;
        this.category = "Chung";
    }

    public MarketEntry(String itemId, String displayName, int lotSize, long basePrice, int tier, String category) {
        this.itemId = itemId;
        this.displayName = displayName;
        this.lotSize = Math.max(1, lotSize);
        this.basePrice = Math.max(1L, basePrice);
        this.tier = Math.max(0, tier);
        this.category = category == null ? "Chung" : category;
    }
}
