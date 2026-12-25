package com.smp.market.service;

import com.smp.market.config.MarketConfig;
import com.smp.market.model.ForgeQuality;
import com.smp.market.model.MarketEntry;
import com.smp.market.model.NpcRole;

public final class MarketPricing {
    private MarketPricing() {}

    public static class SellQuote {
        public final long unitGrossPrice;
        public final int taxPercent;
        public final long unitTaxAmount;
        public final long unitNetPrice;
        public final boolean legendaryEligible;
        public final boolean blockedLegendary;
        public final boolean rejected;
        public final boolean taxExempt;
        public final String note;

        public SellQuote(
            long unitGrossPrice,
            int taxPercent,
            long unitTaxAmount,
            long unitNetPrice,
            boolean legendaryEligible,
            boolean blockedLegendary,
            boolean rejected,
            boolean taxExempt,
            String note
        ) {
            this.unitGrossPrice = unitGrossPrice;
            this.taxPercent = taxPercent;
            this.unitTaxAmount = unitTaxAmount;
            this.unitNetPrice = unitNetPrice;
            this.legendaryEligible = legendaryEligible;
            this.blockedLegendary = blockedLegendary;
            this.rejected = rejected;
            this.taxExempt = taxExempt;
            this.note = note;
        }
    }

    public static long computeBuyUnitPrice(MarketEntry entry) {
        MarketConfig cfg = MarketConfig.get();
        long tax = Math.round(entry.basePrice * (cfg.buyTaxPercent / 100.0));
        return Math.max(1L, entry.basePrice + tax);
    }

    public static SellQuote computeSellQuote(NpcRole role, MarketEntry entry, ForgeQuality quality) {
        MarketConfig cfg = MarketConfig.get();

        // Corvus (Fishmonger): no quality splitting; T5 Boss fish are tax-exempt and pay exact base price
        if (role == NpcRole.CORVUS) {
            boolean exempt = cfg.isCorvusTaxExempt(entry);
            int taxPct = exempt ? cfg.corvusTaxExemptPercent : cfg.sellTaxPercent;
            long gross = entry.basePrice;
            long taxAmt = Math.round(gross * (taxPct / 100.0));
            long net = Math.max(1L, gross - taxAmt);
            String note = exempt
                ? (taxPct == 0 ? "Cá Boss T5 · MIỄN THUẾ (giá gốc)!" : "Cá Boss T5 · Thuế ưu đãi -" + taxPct + "%")
                : "Giá chuẩn · Thuế -" + taxPct + "%";
            return new SellQuote(gross, taxPct, taxAmt, net, false, false, false, exempt, note);
        }

        ForgeQuality q = (role.supportsForgeQuality && quality != null) ? quality : ForgeQuality.STANDARD;

        if (q == ForgeQuality.LEGENDARY) {
            boolean eligible = cfg.isLegendaryWhitelisted(entry);
            if (eligible) {
                long gross = entry.basePrice * (long) cfg.legendaryMultiplier;
                int taxPct = cfg.legendaryTaxPercent;
                long taxAmt = Math.round(gross * (taxPct / 100.0));
                long net = Math.max(1L, gross - taxAmt);
                String note = taxPct == 0
                    ? "Thưởng Huyền thoại ×" + cfg.legendaryMultiplier + " · MIỄN THUẾ!"
                    : "Thưởng Huyền thoại ×" + cfg.legendaryMultiplier + " · Thuế -" + taxPct + "%";
                return new SellQuote(gross, taxPct, taxAmt, net, true, false, false, false, note);
            } else {
                if (MarketConfig.MODE_REJECT.equalsIgnoreCase(cfg.nonEligibleLegendaryMode)) {
                    return new SellQuote(0L, cfg.sellTaxPercent, 0L, 0L, false, true, true, false,
                        "Tiện ích/trạm rèn bị loại khỏi thu mua Huyền thoại.");
                }
                long gross = entry.basePrice;
                int taxPct = cfg.sellTaxPercent;
                long taxAmt = Math.round(gross * (taxPct / 100.0));
                long net = Math.max(1L, gross - taxAmt);
                return new SellQuote(gross, taxPct, taxAmt, net, false, true, false, false,
                    "Bị loại khỏi ×" + cfg.legendaryMultiplier + " — hạ về giá Chuẩn (-" + taxPct + "% thuế).");
            }
        }

        double mult = switch (q) {
            case DEFECT -> cfg.defectMultiplier;
            case FINE -> cfg.fineMultiplier;
            default -> 1.0;
        };
        long gross = Math.max(1L, Math.round(entry.basePrice * mult));
        int taxPct = cfg.sellTaxPercent;
        long taxAmt = Math.round(gross * (taxPct / 100.0));
        long net = Math.max(1L, gross - taxAmt);
        String note = switch (q) {
            case DEFECT -> "Phẩm chất Lỗi (×" + fmtMult(cfg.defectMultiplier) + ") · Thuế -" + taxPct + "%";
            case FINE -> "Phẩm chất Tinh xảo (×" + fmtMult(cfg.fineMultiplier) + ") · Thuế -" + taxPct + "%";
            default -> "Giá chuẩn · Thuế -" + taxPct + "%";
        };
        return new SellQuote(gross, taxPct, taxAmt, net, false, false, false, false, note);
    }

    private static String fmtMult(double d) {
        return String.format(java.util.Locale.US, "%.2f", d);
    }
}
