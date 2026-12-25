package com.smp.market.model;

public class DialogueSnapshot {
    public int npcEntityId;
    public NpcRole role;
    public String displayName;

    public int sellTaxPercent;
    public int buyTaxPercent;
    public int legendaryMultiplier;
    public int legendaryTaxPercent;
    public int legendaryWhitelistCount;
    public int corvusTaxExemptCount;
    public int corvusTaxExemptPercent;

    public int copperCount;
    public int silverCount;
    public int goldCount;
    public int platinumCount;
    public long totalCopper;
    public boolean currencyModPresent;
}
