package com.smp.market.client;

import com.smp.market.model.ForgeQuality;
import com.smp.market.model.MarketSnapshot;
import com.smp.market.model.NpcRole;
import com.smp.market.network.ModPackets;
import com.smp.market.service.CurrencyBridge;
import com.smp.market.service.MarketService;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

@Environment(EnvType.CLIENT)
public class MarketScreen extends Screen {
    // Dimensions engineered to fit comfortably on 1280x720 at GUI Scale 2 (640x360) and Scale 3 (426x240)
    private static final int PANEL_W = 392;
    private static final int PANEL_H = 224;
    private static final int LIST_X = 10;
    private static final int LIST_Y = 64;
    private static final int LIST_W = 230;
    private static final int LIST_H = 128;
    private static final int ROW_H = 24;
    private static final int VISIBLE_ROWS = 5;

    private static final int CARD_X = 246;
    private static final int CARD_Y = 64;
    private static final int CARD_W = 136;
    private static final int CARD_H = 128;

    // Illuminated Guild Ledger Color Palette (ARGB)
    private static final int COL_WOOD_OUTER = 0xFF23130A;
    private static final int COL_WOOD_MID = 0xFF422717;
    private static final int COL_WOOD_INNER = 0xFF2E1B0F;
    private static final int COL_BRASS = 0xFFD8AA46;
    private static final int COL_BRASS_DARK = 0xFF8C6621;
    private static final int COL_PARCHMENT = 0xFFEEDCBA;
    private static final int COL_PARCHMENT_ALT = 0xFFE6D0A7;
    private static final int COL_VELLUM_CARD = 0xFFE2C99A;
    private static final int COL_RULED_LINE = 0xFFCDB385;
    private static final int COL_INK = 0xFF2B1B11;
    private static final int COL_INK_MUTED = 0xFF6D4E35;
    private static final int COL_WAX = 0xFF8F1D1D;
    private static final int COL_WAX_HOVER = 0xFFB52B2B;
    private static final int COL_EMERALD = 0xFF1F6E3D;
    private static final int COL_GOLD_DARK = 0xFF6D4A08;
    private static final int COL_GOLD_GLOW = 0xFFF2C84B;
    private static final int COL_LEGEND_BG = 0xFF332309;
    private static final int COL_LEGEND_BG_SEL = 0xFF4A330D;
    private static final int COL_ROW_SEL = 0xFFD5B682;
    private static final int COL_ROW_HOVER = 0xFFE3C899;

    private MarketSnapshot snap;
    private boolean buyTab;
    private int filterMode; // 0=all, 1..4=T1..T4 (Garmond) or 1=owned only (Malakor/Margaret), 5=Legendary (Garmond Sell)
    private int scrollOffset = 0;
    private int selectedIndex = 0;
    private String selectedKey = "";
    private int lotQty = 1;

    private boolean draggingScroll = false;
    private long confirmUntilMs = 0L;
    private String confirmKey = "";

    private String localToast = "";
    private byte localToastLevel = 0;
    private long toastUntilMs = 0L;

    public MarketScreen(MarketSnapshot snap) {
        super(Text.literal(snap.role.title));
        this.snap = snap;
        this.buyTab = snap.role.allowsBuyingFromNpc;
        this.filterMode = 0;
        if (snap.toastMessage != null && !snap.toastMessage.isEmpty()) {
            showToast(snap.toastMessage, snap.toastLevel);
        }
    }

    public void applySnapshot(MarketSnapshot updated) {
        this.snap = updated;
        if (!updated.role.allowsBuyingFromNpc) {
            this.buyTab = false;
        }
        if (updated.toastMessage != null && !updated.toastMessage.isEmpty()) {
            showToast(updated.toastMessage, updated.toastLevel);
        }
        this.confirmUntilMs = 0L;
        this.confirmKey = "";
        reconcileSelection();
        clampQty();
    }

    private void showToast(String msg, byte level) {
        this.localToast = msg;
        this.localToastLevel = level;
        this.toastUntilMs = System.currentTimeMillis() + (level == 3 ? 5000L : 3500L);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private int px() {
        return (this.width - PANEL_W) / 2;
    }

    private int py() {
        return (this.height - PANEL_H) / 2;
    }

    private List<MarketSnapshot.BuyEntryView> getFilteredBuy() {
        List<MarketSnapshot.BuyEntryView> out = new ArrayList<>();
        if (!snap.role.allowsBuyingFromNpc) {
            return out;
        }
        for (MarketSnapshot.BuyEntryView bv : snap.buyEntries) {
            if ((snap.role == NpcRole.GARMOND && filterMode >= 1 && filterMode <= 4 && bv.tier != filterMode)
                || (snap.role == NpcRole.CORVUS && filterMode >= 1 && filterMode <= 5 && bv.tier != filterMode)) {
                continue;
            }
            out.add(bv);
        }
        return out;
    }

    private List<MarketSnapshot.SellEntryView> getFilteredSell() {
        List<MarketSnapshot.SellEntryView> out = new ArrayList<>();
        for (MarketSnapshot.SellEntryView sv : snap.sellEntries) {
            if (snap.role == NpcRole.GARMOND) {
                if (filterMode >= 1 && filterMode <= 4 && sv.tier != filterMode) {
                    continue;
                }
                if (filterMode == 5 && sv.quality != ForgeQuality.LEGENDARY) {
                    continue;
                }
            } else if (snap.role == NpcRole.CORVUS) {
                if (filterMode >= 1 && filterMode <= 5 && sv.tier != filterMode) {
                    continue;
                }
            } else if (filterMode == 1 && sv.availableItems <= 0) {
                continue;
            }
            out.add(sv);
        }
        return out;
    }

    private int getListSize() {
        return buyTab ? getFilteredBuy().size() : getFilteredSell().size();
    }

    private String makeBuyKey(MarketSnapshot.BuyEntryView bv) {
        return "B|" + bv.itemId;
    }

    private String makeSellKey(MarketSnapshot.SellEntryView sv) {
        return "S|" + sv.itemId + "|" + sv.quality.id;
    }

    private void reconcileSelection() {
        if (buyTab) {
            List<MarketSnapshot.BuyEntryView> list = getFilteredBuy();
            if (list.isEmpty()) {
                selectedIndex = 0;
                scrollOffset = 0;
                return;
            }
            int found = -1;
            for (int i = 0; i < list.size(); i++) {
                if (makeBuyKey(list.get(i)).equals(selectedKey)) {
                    found = i;
                    break;
                }
            }
            selectedIndex = found >= 0 ? found : Math.min(selectedIndex, list.size() - 1);
            selectedKey = makeBuyKey(list.get(selectedIndex));
            clampScroll(list.size());
        } else {
            List<MarketSnapshot.SellEntryView> list = getFilteredSell();
            if (list.isEmpty()) {
                selectedIndex = 0;
                scrollOffset = 0;
                return;
            }
            int found = -1;
            for (int i = 0; i < list.size(); i++) {
                if (makeSellKey(list.get(i)).equals(selectedKey)) {
                    found = i;
                    break;
                }
            }
            selectedIndex = found >= 0 ? found : Math.min(selectedIndex, list.size() - 1);
            selectedKey = makeSellKey(list.get(selectedIndex));
            clampScroll(list.size());
        }
    }

    private void clampScroll(int total) {
        int maxOffset = Math.max(0, total - VISIBLE_ROWS);
        scrollOffset = Math.max(0, Math.min(scrollOffset, maxOffset));
    }

    private int computeMaxLotsForSelection() {
        if (buyTab) {
            List<MarketSnapshot.BuyEntryView> list = getFilteredBuy();
            if (selectedIndex < 0 || selectedIndex >= list.size()) return 1;
            MarketSnapshot.BuyEntryView bv = list.get(selectedIndex);
            if (bv.finalPrice <= 0L) return 1;
            long affordable = snap.totalCopper / bv.finalPrice;
            return (int) Math.max(1L, Math.min(64L, affordable));
        } else {
            List<MarketSnapshot.SellEntryView> list = getFilteredSell();
            if (selectedIndex < 0 || selectedIndex >= list.size()) return 1;
            MarketSnapshot.SellEntryView sv = list.get(selectedIndex);
            return Math.max(1, Math.min(64, sv.maxLots));
        }
    }

    private void clampQty() {
        int max = computeMaxLotsForSelection();
        if (lotQty < 1) lotQty = 1;
        if (lotQty > max) lotQty = max;
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        this.renderBackground(ctx);
        int x = px();
        int y = py();

        // Outer shadow & dark walnut frame with brass trim
        ctx.fill(x - 3, y - 3, x + PANEL_W + 3, y + PANEL_H + 3, 0x99000000);
        ctx.fill(x, y, x + PANEL_W, y + PANEL_H, COL_WOOD_OUTER);
        ctx.fill(x + 2, y + 2, x + PANEL_W - 2, y + PANEL_H - 2, COL_WOOD_MID);
        ctx.drawBorder(x + 1, y + 1, PANEL_W - 2, PANEL_H - 2, COL_BRASS_DARK);
        drawBrassCorners(ctx, x, y, PANEL_W, PANEL_H);

        // Main parchment sheet
        ctx.fill(x + 6, y + 6, x + PANEL_W - 6, y + PANEL_H - 6, COL_PARCHMENT);
        ctx.drawBorder(x + 6, y + 6, PANEL_W - 12, PANEL_H - 12, COL_BRASS_DARK);

        renderHeader(ctx, x, y, mouseX, mouseY);
        renderNavBar(ctx, x, y, mouseX, mouseY);
        renderList(ctx, x, y, mouseX, mouseY);
        renderCard(ctx, x, y, mouseX, mouseY);
        renderFooterOrToast(ctx, x, y);

        super.render(ctx, mouseX, mouseY, delta);
    }

    private void drawBrassCorners(DrawContext ctx, int x, int y, int w, int h) {
        int[][] corners = {
            {x + 2, y + 2}, {x + w - 6, y + 2},
            {x + 2, y + h - 6}, {x + w - 6, y + h - 6}
        };
        for (int[] c : corners) {
            ctx.fill(c[0], c[1], c[0] + 4, c[1] + 4, COL_BRASS);
            ctx.fill(c[0] + 1, c[1] + 1, c[0] + 2, c[1] + 2, 0xFFFFE599);
        }
    }

    private void renderHeader(DrawContext ctx, int x, int y, int mouseX, int mouseY) {
        // Aged header band
        ctx.fill(x + 7, y + 7, x + PANEL_W - 7, y + 38, 0xFFDFC79A);
        ctx.fill(x + 7, y + 38, x + PANEL_W - 7, y + 39, COL_BRASS_DARK);

        // Portrait frame 28x28
        int portX = x + 10;
        int portY = y + 9;
        ctx.fill(portX - 1, portY - 1, portX + 29, portY + 29, COL_WOOD_OUTER);
        ctx.drawTexture(snap.role.portraitTexture, portX, portY, 0, 0, 28, 28, 28, 28);
        ctx.drawBorder(portX - 1, portY - 1, 30, 30, COL_BRASS);

        // NPC Name & subtitle
        ctx.drawText(this.textRenderer, snap.role.title, x + 44, y + 12, COL_INK, false);
        String sub = snap.role.subtitle;
        if (snap.role == NpcRole.GARMOND) {
            sub = "Huyền thoại ×" + snap.legendaryMultiplier + " · thuế " + snap.legendaryTaxPercent + "% (29 trang bị)";
        }
        ctx.drawText(this.textRenderer, trimToWidth(sub, 238), x + 44, y + 24, COL_INK_MUTED, false);

        // Tax Wax Seal Pill
        int taxX = x + 288;
        int taxY = y + 13;
        int taxW = 76;
        int taxH = 17;
        ctx.fill(taxX, taxY, taxX + taxW, taxY + taxH, COL_WAX);
        ctx.drawBorder(taxX, taxY, taxW, taxH, 0xFF5A0E0E);
        String taxTxt = "THUẾ -" + snap.sellTaxPercent + "%";
        int tw = this.textRenderer.getWidth(taxTxt);
        ctx.drawText(this.textRenderer, taxTxt, taxX + (taxW - tw) / 2, taxY + 5, 0xFFFFE5B8, false);

        // Close button
        int cx = x + 368;
        int cy = y + 13;
        boolean hov = isIn(mouseX, mouseY, cx, cy, 16, 17);
        ctx.fill(cx, cy, cx + 16, cy + 17, hov ? COL_WAX_HOVER : COL_WOOD_INNER);
        ctx.drawBorder(cx, cy, 16, 17, COL_BRASS_DARK);
        ctx.drawText(this.textRenderer, "✕", cx + 5, cy + 4, 0xFFF7E7C4, false);
    }

    private void renderNavBar(DrawContext ctx, int x, int y, int mouseX, int mouseY) {
        int ny = y + 42;
        int nh = 18;

        // Tab MUA HÀNG (locked with crimson wax stamp for Margaret)
        int buyX = x + 10;
        int buyW = snap.role.allowsBuyingFromNpc ? 74 : 88;
        if (snap.role.allowsBuyingFromNpc) {
            boolean active = buyTab;
            boolean hov = isIn(mouseX, mouseY, buyX, ny, buyW, nh);
            ctx.fill(buyX, ny, buyX + buyW, ny + nh, active ? COL_WOOD_INNER : (hov ? 0xFFD9BE8E : COL_PARCHMENT_ALT));
            ctx.drawBorder(buyX, ny, buyW, nh, active ? COL_BRASS : COL_BRASS_DARK);
            String label = "⚖ MUA HÀNG";
            int lw = this.textRenderer.getWidth(label);
            ctx.drawText(this.textRenderer, label, buyX + (buyW - lw) / 2, ny + 5, active ? 0xFFFFDF8A : COL_INK, false);
        } else {
            ctx.fill(buyX, ny, buyX + buyW, ny + nh, 0xFF6B1A1A);
            ctx.drawBorder(buyX, ny, buyW, nh, 0xFF420D0D);
            String label = "CHỈ THU MUA";
            int lw = this.textRenderer.getWidth(label);
            ctx.drawText(this.textRenderer, label, buyX + (buyW - lw) / 2, ny + 5, 0xFFFFD8C4, false);
        }

        // Tab BÁN HÀNG
        int sellX = buyX + buyW + 4;
        int sellW = 74;
        boolean sellActive = !buyTab;
        boolean sellHov = isIn(mouseX, mouseY, sellX, ny, sellW, nh);
        ctx.fill(sellX, ny, sellX + sellW, ny + nh, sellActive ? COL_WOOD_INNER : (sellHov ? 0xFFD9BE8E : COL_PARCHMENT_ALT));
        ctx.drawBorder(sellX, ny, sellW, nh, sellActive ? COL_BRASS : COL_BRASS_DARK);
        String sellLbl = "⚜ BÁN HÀNG";
        int slw = this.textRenderer.getWidth(sellLbl);
        ctx.drawText(this.textRenderer, sellLbl, sellX + (sellW - slw) / 2, ny + 5, sellActive ? 0xFFFFDF8A : COL_INK, false);

        // Right-side Filter Pills
        if (snap.role == NpcRole.GARMOND) {
            int[] modes = buyTab ? new int[]{0, 1, 2, 3, 4} : new int[]{0, 1, 2, 3, 4, 5};
            String[] labels = buyTab
                ? new String[]{"Hết", "T1", "T2", "T3", "T4"}
                : new String[]{"Hết", "T1", "T2", "T3", "T4", "★HT"};
            int fx = x + PANEL_W - 10;
            for (int i = labels.length - 1; i >= 0; i--) {
                int w = (modes[i] == 5) ? 28 : 22;
                fx -= w;
                boolean act = filterMode == modes[i];
                int bg = act ? (modes[i] == 5 ? COL_GOLD_DARK : COL_WAX) : COL_PARCHMENT_ALT;
                ctx.fill(fx, ny + 1, fx + w, ny + nh - 1, bg);
                ctx.drawBorder(fx, ny + 1, w, nh - 2, act ? COL_BRASS : COL_RULED_LINE);
                int fw = this.textRenderer.getWidth(labels[i]);
                int tc = act ? 0xFFFFF2C8 : (modes[i] == 5 ? 0xFF8C6206 : COL_INK_MUTED);
                ctx.drawText(this.textRenderer, labels[i], fx + (w - fw) / 2, ny + 5, tc, false);
                fx -= 3;
            }
        } else if (snap.role == NpcRole.CORVUS) {
            int[] modes = {0, 1, 2, 3, 4, 5};
            String[] labels = {"Hết", "T1", "T2", "T3", "T4", "T5"};
            int fx = x + PANEL_W - 10;
            for (int i = labels.length - 1; i >= 0; i--) {
                int w = 22;
                fx -= w;
                boolean act = filterMode == modes[i];
                int bg = act ? (modes[i] == 5 ? COL_GOLD_DARK : COL_WAX) : COL_PARCHMENT_ALT;
                ctx.fill(fx, ny + 1, fx + w, ny + nh - 1, bg);
                ctx.drawBorder(fx, ny + 1, w, nh - 2, act ? COL_BRASS : COL_RULED_LINE);
                int fw = this.textRenderer.getWidth(labels[i]);
                int tc = act ? 0xFFFFF2C8 : (modes[i] == 5 ? 0xFF8C6206 : COL_INK_MUTED);
                ctx.drawText(this.textRenderer, labels[i], fx + (w - fw) / 2, ny + 5, tc, false);
                fx -= 3;
            }
        } else if (!buyTab) {
            // Malakor / Margaret Sell tab: "Tất cả" vs "Có sẵn"
            String[] labels = {"Tất cả", "Có sẵn"};
            int[] widths = {42, 42};
            int fx = x + PANEL_W - 10;
            for (int i = 1; i >= 0; i--) {
                fx -= widths[i];
                boolean act = filterMode == i;
                ctx.fill(fx, ny + 1, fx + widths[i], ny + nh - 1, act ? COL_WAX : COL_PARCHMENT_ALT);
                ctx.drawBorder(fx, ny + 1, widths[i], nh - 2, act ? COL_BRASS : COL_RULED_LINE);
                int fw = this.textRenderer.getWidth(labels[i]);
                ctx.drawText(this.textRenderer, labels[i], fx + (widths[i] - fw) / 2, ny + 5, act ? 0xFFFFE5B8 : COL_INK_MUTED, false);
                fx -= 3;
            }
        } else {
            // Anchor badge on Malakor Buy tab
            String anchor = "1 KC = 100 Đ (1 Vàng)";
            int aw = this.textRenderer.getWidth(anchor) + 10;
            int ax = x + PANEL_W - 10 - aw;
            ctx.fill(ax, ny + 1, ax + aw, ny + nh - 1, 0xFFDFC79A);
            ctx.drawBorder(ax, ny + 1, aw, nh - 2, COL_BRASS_DARK);
            ctx.drawText(this.textRenderer, anchor, ax + 5, ny + 5, COL_INK_MUTED, false);
        }
    }

    private void renderList(DrawContext ctx, int x, int y, int mouseX, int mouseY) {
        int lx = x + LIST_X;
        int ly = y + LIST_Y;
        ctx.fill(lx, ly, lx + LIST_W, ly + LIST_H, 0xFFF2E4C6);
        ctx.drawBorder(lx, ly, LIST_W, LIST_H, COL_BRASS_DARK);

        int total = getListSize();
        if (total == 0) {
            String emptyMsg = buyTab ? "Không có mặt hàng." : "Chưa có vật phẩm phù hợp.";
            int ew = this.textRenderer.getWidth(emptyMsg);
            ctx.drawText(this.textRenderer, emptyMsg, lx + (LIST_W - ew) / 2, ly + LIST_H / 2 - 4, COL_INK_MUTED, false);
            return;
        }

        List<MarketSnapshot.BuyEntryView> buyList = buyTab ? getFilteredBuy() : List.of();
        List<MarketSnapshot.SellEntryView> sellList = buyTab ? List.of() : getFilteredSell();

        int end = Math.min(total, scrollOffset + VISIBLE_ROWS);
        for (int i = scrollOffset; i < end; i++) {
            int rowIdx = i - scrollOffset;
            int rx = lx + 3;
            int ry = ly + 4 + rowIdx * ROW_H;
            int rw = LIST_W - 12;
            int rh = ROW_H - 1;
            boolean sel = (i == selectedIndex);
            boolean hov = isIn(mouseX, mouseY, rx, ry, rw, rh);

            if (buyTab) {
                MarketSnapshot.BuyEntryView bv = buyList.get(i);
                ctx.fill(rx, ry, rx + rw, ry + rh, sel ? COL_ROW_SEL : (hov ? COL_ROW_HOVER : (rowIdx % 2 == 0 ? 0xFFF2E4C6 : 0xFFEBD9B6)));
                if (sel) ctx.drawBorder(rx, ry, rw, rh, COL_BRASS_DARK);
                else ctx.fill(rx, ry + rh - 1, rx + rw, ry + rh, COL_RULED_LINE);

                ItemStack stack = makeStack(bv.itemId, 1);
                ctx.drawItem(stack, rx + 3, ry + 3);

                String priceTxt = CurrencyBridge.formatVi(bv.finalPrice) + " Đ";
                int pw = this.textRenderer.getWidth(priceTxt);
                ctx.drawText(this.textRenderer, priceTxt, rx + rw - pw - 4, ry + 4, bv.finalPrice <= snap.totalCopper ? COL_INK : COL_WAX, false);

                String title = trimToWidth(bv.displayName, rw - pw - 30);
                ctx.drawText(this.textRenderer, title, rx + 22, ry + 3, COL_INK, false);

                String meta = "Lô ×" + bv.lotSize + (bv.tier > 0 ? " · T" + bv.tier : "") + (bv.playerOwnedCount > 0 ? " · Túi: " + bv.playerOwnedCount : "");
                ctx.drawText(this.textRenderer, meta, rx + 22, ry + 13, COL_INK_MUTED, false);
            } else {
                MarketSnapshot.SellEntryView sv = sellList.get(i);
                boolean isLegGlow = sv.legendaryEligible || sv.taxExempt;
                int bg;
                if (isLegGlow) {
                    bg = sel ? COL_LEGEND_BG_SEL : COL_LEGEND_BG;
                } else {
                    bg = sel ? COL_ROW_SEL : (hov ? COL_ROW_HOVER : (rowIdx % 2 == 0 ? 0xFFF2E4C6 : 0xFFEBD9B6));
                }
                ctx.fill(rx, ry, rx + rw, ry + rh, bg);
                if (isLegGlow) {
                    ctx.drawBorder(rx, ry, rw, rh, sel ? 0xFFFFE57F : COL_GOLD_GLOW);
                } else if (sel) {
                    ctx.drawBorder(rx, ry, rw, rh, COL_BRASS_DARK);
                } else {
                    ctx.fill(rx, ry + rh - 1, rx + rw, ry + rh, COL_RULED_LINE);
                }

                ItemStack stack = makeStack(sv.itemId, 1);
                ctx.drawItem(stack, rx + 3, ry + 3);

                String priceTxt = sv.rejected ? "TỪ CHỐI" : (CurrencyBridge.formatVi(sv.unitNetPrice) + " Đ");
                int pw = this.textRenderer.getWidth(priceTxt);
                int priceCol = sv.rejected ? COL_WAX : (isLegGlow ? 0xFFFFE27A : (sv.maxLots > 0 ? COL_EMERALD : COL_INK_MUTED));
                ctx.drawText(this.textRenderer, priceTxt, rx + rw - pw - 4, ry + 4, priceCol, false);

                int nameCol = isLegGlow ? 0xFFFFF0C2 : COL_INK;
                String title = trimToWidth(sv.displayName, rw - pw - 30);
                ctx.drawText(this.textRenderer, title, rx + 22, ry + 3, nameCol, false);

                // Bottom metadata + quality / blocked badge
                int mx = rx + 22;
                if (snap.role.supportsForgeQuality) {
                    String badge;
                    int bBg;
                    int bFg;
                    if (sv.blockedLegendary) {
                        badge = "CẮT ×" + snap.legendaryMultiplier;
                        bBg = 0xFF7D1919;
                        bFg = 0xFFFFD8CC;
                    } else {
                        badge = sv.quality.shortLabel;
                        bBg = sv.quality.bgColor | 0xFF000000;
                        bFg = sv.quality.textColor | 0xFF000000;
                    }
                    int bw = this.textRenderer.getWidth(badge) + 4;
                    ctx.fill(mx, ry + 12, mx + bw, ry + 21, bBg);
                    ctx.drawText(this.textRenderer, badge, mx + 2, ry + 13, bFg, false);
                    mx += bw + 4;
                } else if (sv.taxExempt) {
                    String badge = "MIỄN THUẾ";
                    int bw = this.textRenderer.getWidth(badge) + 4;
                    ctx.fill(mx, ry + 12, mx + bw, ry + 21, COL_GOLD_DARK);
                    ctx.drawText(this.textRenderer, badge, mx + 2, ry + 13, 0xFFFFE57F, false);
                    mx += bw + 4;
                }
                String stock = "×" + sv.lotSize + " · Túi: " + sv.availableItems;
                ctx.drawText(this.textRenderer, trimToWidth(stock, rx + rw - mx - 4), mx, ry + 13, isLegGlow ? 0xFFE3C884 : COL_INK_MUTED, false);
            }
        }

        // Scrollbar
        int sbX = lx + LIST_W - 6;
        int sbY = ly + 4;
        int sbH = LIST_H - 8;
        ctx.fill(sbX, sbY, sbX + 4, sbY + sbH, 0xFFD9C398);
        if (total > VISIBLE_ROWS) {
            int thumbH = Math.max(16, (int) ((VISIBLE_ROWS / (float) total) * sbH));
            int maxOff = total - VISIBLE_ROWS;
            int thumbY = sbY + (int) ((scrollOffset / (float) maxOff) * (sbH - thumbH));
            ctx.fill(sbX, thumbY, sbX + 4, thumbY + thumbH, COL_WOOD_MID);
            ctx.drawBorder(sbX, thumbY, 4, thumbH, COL_BRASS);
        }
    }

    private void renderCard(DrawContext ctx, int x, int y, int mouseX, int mouseY) {
        int cx = x + CARD_X;
        int cy = y + CARD_Y;
        ctx.fill(cx, cy, cx + CARD_W, cy + CARD_H, COL_VELLUM_CARD);
        ctx.drawBorder(cx, cy, CARD_W, CARD_H, COL_BRASS_DARK);

        int total = getListSize();
        if (total == 0) {
            String msg = "Chọn mặt hàng";
            int mw = this.textRenderer.getWidth(msg);
            ctx.drawText(this.textRenderer, msg, cx + (CARD_W - mw) / 2, cy + 56, COL_INK_MUTED, false);
            return;
        }

        if (buyTab) {
            MarketSnapshot.BuyEntryView bv = getFilteredBuy().get(selectedIndex);
            renderCardHeader(ctx, cx, cy, bv.itemId, bv.displayName, "Lô ×" + bv.lotSize + " · Túi: " + bv.playerOwnedCount, false);

            long unitGross = bv.basePrice * lotQty;
            long totalCost = bv.finalPrice * lotQty;
            drawReceiptRow(ctx, cx, cy + 40, "Giá gốc:", CurrencyBridge.formatVi(unitGross) + " Đ", COL_INK);
            String taxStr = bv.buyTaxPercent == 0 ? "0%" : ("+" + bv.buyTaxPercent + "%");
            drawReceiptRow(ctx, cx, cy + 51, "Thuế mua:", taxStr, COL_INK_MUTED);
            ctx.fill(cx + 6, cy + 62, cx + CARD_W - 6, cy + 63, COL_WAX);
            drawReceiptRow(ctx, cx, cy + 66, "Trả:", CurrencyBridge.formatVi(totalCost) + " Đ", totalCost <= snap.totalCopper ? COL_INK : COL_WAX);
            String denom = CurrencyBridge.formatDenomCompact(totalCost);
            int dw = this.textRenderer.getWidth(denom);
            ctx.drawText(this.textRenderer, trimToWidth(denom, CARD_W - 12), cx + CARD_W - 6 - Math.min(dw, CARD_W - 12), cy + 76, COL_INK_MUTED, false);

            int max = computeMaxLotsForSelection();
            renderQtyStepper(ctx, cx, cy + 87, lotQty, max, mouseX, mouseY);

            boolean canAfford = snap.currencyModPresent && totalCost <= snap.totalCopper;
            renderWaxButton(ctx, cx + 6, cy + 106, CARD_W - 12, 18,
                canAfford ? "ĐÓNG ẤN MUA" : (snap.currencyModPresent ? "THIẾU TIỀN" : "THIẾU MOD XU"),
                canAfford ? COL_WAX : 0xFF7D6F5D,
                canAfford ? COL_WAX_HOVER : 0xFF7D6F5D,
                false, canAfford, mouseX, mouseY);
        } else {
            MarketSnapshot.SellEntryView sv = getFilteredSell().get(selectedIndex);
            boolean isGoldCard = sv.legendaryEligible || sv.taxExempt;
            String metaSuffix = snap.role.supportsForgeQuality ? " (" + sv.quality.shortLabel + ")" : (sv.taxExempt ? " (T5)" : "");
            renderCardHeader(ctx, cx, cy, sv.itemId, sv.displayName,
                "×" + sv.lotSize + " · Có: " + sv.availableItems + metaSuffix,
                isGoldCard);

            long gross = sv.unitGrossPrice * lotQty;
            long tax = sv.unitTaxAmount * lotQty;
            long net = sv.unitNetPrice * lotQty;

            drawReceiptRow(ctx, cx, cy + 40, "Giá gốc:", sv.rejected ? "—" : (CurrencyBridge.formatVi(gross) + " Đ"), COL_INK);
            boolean isTaxFree = isGoldCard && sv.taxPercent == 0;
            String taxLabel = isTaxFree ? "MIỄN THUẾ" : (sv.rejected ? "—" : ("-" + CurrencyBridge.formatVi(tax) + " Đ"));
            int taxCol = isTaxFree ? COL_EMERALD : COL_WAX;
            drawReceiptRow(ctx, cx, cy + 51, "Thuế " + sv.taxPercent + "%:", taxLabel, taxCol);
            ctx.fill(cx + 6, cy + 62, cx + CARD_W - 6, cy + 63, isGoldCard ? COL_GOLD_GLOW : COL_WAX);
            drawReceiptRow(ctx, cx, cy + 66, "Nhận:", sv.rejected ? "TỪ CHỐI" : ("+" + CurrencyBridge.formatVi(net) + " Đ"),
                sv.rejected ? COL_WAX : (isGoldCard ? COL_GOLD_DARK : COL_EMERALD));

            String subNote = sv.blockedLegendary
                ? "Bị loại khỏi ×" + snap.legendaryMultiplier
                : (sv.rejected ? "Không thu mua" : CurrencyBridge.formatDenomCompact(net));
            int sw = this.textRenderer.getWidth(subNote);
            ctx.drawText(this.textRenderer, trimToWidth(subNote, CARD_W - 12), cx + CARD_W - 6 - Math.min(sw, CARD_W - 12), cy + 76,
                sv.blockedLegendary ? COL_WAX : COL_INK_MUTED, false);

            int max = computeMaxLotsForSelection();
            renderQtyStepper(ctx, cx, cy + 87, lotQty, max, mouseX, mouseY);

            boolean canSell = snap.currencyModPresent && !sv.rejected && sv.maxLots >= lotQty && sv.availableItems >= sv.lotSize;
            boolean confirming = isConfirming(makeSellKey(sv));
            String btnText;
            int bg;
            int bgHov;
            if (!snap.currencyModPresent) {
                btnText = "THIẾU MOD XU"; bg = 0xFF7D6F5D; bgHov = bg;
            } else if (sv.rejected) {
                btnText = "BỊ TỪ CHỐI"; bg = 0xFF6B1A1A; bgHov = bg;
            } else if (!canSell) {
                btnText = "KHÔNG ĐỦ ĐỒ"; bg = 0xFF7D6F5D; bgHov = bg;
            } else if (sv.legendaryEligible) {
                btnText = confirming ? "XÁC NHẬN ×" + snap.legendaryMultiplier + "?" : "BÁN ★ ×" + snap.legendaryMultiplier;
                bg = confirming ? 0xFFC98F0B : COL_GOLD_DARK;
                bgHov = confirming ? 0xFFE3A81B : 0xFF8C6206;
            } else if (sv.taxExempt) {
                btnText = confirming ? "XÁC NHẬN BÁN?" : "BÁN MIỄN THUẾ";
                bg = confirming ? 0xFFC98F0B : COL_GOLD_DARK;
                bgHov = confirming ? 0xFFE3A81B : 0xFF8C6206;
            } else {
                btnText = "ĐÓNG ẤN BÁN"; bg = COL_WAX; bgHov = COL_WAX_HOVER;
            }
            renderWaxButton(ctx, cx + 6, cy + 106, CARD_W - 12, 18, btnText, bg, bgHov, isGoldCard, canSell, mouseX, mouseY);
        }
    }

    private void renderCardHeader(DrawContext ctx, int cx, int cy, String itemId, String name, String meta, boolean legendary) {
        if (legendary) {
            ctx.fill(cx + 1, cy + 1, cx + CARD_W - 1, cy + 36, COL_LEGEND_BG);
        } else {
            ctx.fill(cx + 1, cy + 1, cx + CARD_W - 1, cy + 36, 0xFFD9BE8E);
        }
        ctx.fill(cx + 4, cy + 36, cx + CARD_W - 4, cy + 37, legendary ? COL_GOLD_GLOW : COL_WAX);

        // Scaled 1.5x real Minecraft ItemStack icon
        ItemStack stack = makeStack(itemId, 1);
        var matrices = ctx.getMatrices();
        matrices.push();
        matrices.translate(cx + 6, cy + 6, 0);
        matrices.scale(1.5f, 1.5f, 1.0f);
        ctx.drawItem(stack, 0, 0);
        matrices.pop();

        ctx.drawText(this.textRenderer, trimToWidth(name, CARD_W - 40), cx + 34, cy + 8, legendary ? 0xFFFFE57F : COL_INK, false);
        ctx.drawText(this.textRenderer, trimToWidth(meta, CARD_W - 40), cx + 34, cy + 20, legendary ? 0xFFE8D19A : COL_INK_MUTED, false);
    }

    private void drawReceiptRow(DrawContext ctx, int cx, int rowY, String left, String right, int rightColor) {
        ctx.drawText(this.textRenderer, left, cx + 7, rowY, COL_INK_MUTED, false);
        int rw = this.textRenderer.getWidth(right);
        ctx.drawText(this.textRenderer, right, cx + CARD_W - 7 - rw, rowY, rightColor, false);
    }

    private void renderQtyStepper(DrawContext ctx, int cx, int qy, int qty, int max, int mouseX, int mouseY) {
        int qx = cx + 6;
        // [-] 20px | qty 42px | [+] 20px | [MAX] 36px (total 124px)
        boolean hMinus = isIn(mouseX, mouseY, qx, qy, 20, 15);
        ctx.fill(qx, qy, qx + 20, qy + 15, hMinus ? COL_ROW_SEL : COL_PARCHMENT);
        ctx.drawBorder(qx, qy, 20, 15, COL_BRASS_DARK);
        ctx.drawText(this.textRenderer, "-", qx + 8, qy + 4, COL_INK, false);

        ctx.fill(qx + 22, qy, qx + 64, qy + 15, 0xFFF7ECD5);
        ctx.drawBorder(qx + 22, qy, 42, 15, COL_BRASS_DARK);
        String qStr = "×" + qty;
        int qw = this.textRenderer.getWidth(qStr);
        ctx.drawText(this.textRenderer, qStr, qx + 22 + (42 - qw) / 2, qy + 4, COL_INK, false);

        boolean hPlus = isIn(mouseX, mouseY, qx + 66, qy, 20, 15);
        ctx.fill(qx + 66, qy, qx + 86, qy + 15, hPlus ? COL_ROW_SEL : COL_PARCHMENT);
        ctx.drawBorder(qx + 66, qy, 20, 15, COL_BRASS_DARK);
        ctx.drawText(this.textRenderer, "+", qx + 74, qy + 4, COL_INK, false);

        boolean hMax = isIn(mouseX, mouseY, qx + 88, qy, 36, 15);
        ctx.fill(qx + 88, qy, qx + 124, qy + 15, hMax ? 0xFFD8B982 : COL_PARCHMENT_ALT);
        ctx.drawBorder(qx + 88, qy, 36, 15, COL_BRASS_DARK);
        String mStr = "MAX";
        int mw = this.textRenderer.getWidth(mStr);
        ctx.drawText(this.textRenderer, mStr, qx + 88 + (36 - mw) / 2, qy + 4, COL_INK, false);
    }

    private void renderWaxButton(DrawContext ctx, int bx, int by, int bw, int bh, String text, int bg, int bgHov, boolean goldRim, boolean enabled, int mouseX, int mouseY) {
        boolean hov = enabled && isIn(mouseX, mouseY, bx, by, bw, bh);
        ctx.fill(bx, by, bx + bw, by + bh, hov ? bgHov : bg);
        ctx.drawBorder(bx, by, bw, bh, goldRim ? COL_GOLD_GLOW : 0xFF420D0D);
        int tw = this.textRenderer.getWidth(text);
        ctx.drawText(this.textRenderer, text, bx + (bw - tw) / 2, by + 5, enabled ? 0xFFFFF0CF : 0xFFDCD2C4, false);
    }

    private void renderFooterOrToast(DrawContext ctx, int x, int y) {
        int fx = x + 10;
        int fy = y + 195;
        int fw = PANEL_W - 20;
        int fh = 20;

        long now = System.currentTimeMillis();
        if (now < toastUntilMs && !localToast.isEmpty()) {
            int bg = switch (localToastLevel) {
                case 3 -> COL_LEGEND_BG;
                case 2 -> 0xFF6B1A1A;
                default -> 0xFF184D2C;
            };
            int rim = switch (localToastLevel) {
                case 3 -> COL_GOLD_GLOW;
                case 2 -> 0xFFE57373;
                default -> 0xFF69C78A;
            };
            ctx.fill(fx, fy, fx + fw, fy + fh, bg);
            ctx.drawBorder(fx, fy, fw, fh, rim);
            String txt = trimToWidth(localToast, fw - 12);
            int tw = this.textRenderer.getWidth(txt);
            ctx.drawText(this.textRenderer, txt, fx + (fw - tw) / 2, fy + 6, 0xFFFFF5DE, false);
            return;
        }

        ctx.fill(fx, fy, fx + fw, fy + fh, COL_WOOD_INNER);
        ctx.drawBorder(fx, fy, fw, fh, COL_BRASS_DARK);

        if (!snap.currencyModPresent) {
            String warn = "⚠ Chưa phát hiện mod tiền tệ smp_currency!";
            int ww = this.textRenderer.getWidth(warn);
            ctx.drawText(this.textRenderer, warn, fx + (fw - ww) / 2, fy + 6, 0xFFFFC266, false);
            return;
        }

        int[] counts = {snap.platinumCount, snap.goldCount, snap.silverCount, snap.copperCount};
        int[] tiers = {3, 2, 1, 0};
        String[] shortTags = {"BK", "V", "B", "Đ"};
        int drawX = fx + 6;
        for (int i = 0; i < 4; i++) {
            ItemStack coin = new ItemStack(CurrencyBridge.getDisplayCoinItem(tiers[i]));
            ctx.drawItem(coin, drawX, fy + 2);
            String txt = CurrencyBridge.formatVi(counts[i]) + shortTags[i];
            ctx.drawText(this.textRenderer, txt, drawX + 18, fy + 6, 0xFFFFE5B8, false);
            drawX += 18 + this.textRenderer.getWidth(txt) + 10;
        }

        String totalStr = "Tổng: " + CurrencyBridge.formatVi(snap.totalCopper) + " Đ";
        int tsw = this.textRenderer.getWidth(totalStr);
        ctx.drawText(this.textRenderer, totalStr, fx + fw - 8 - tsw, fy + 6, COL_GOLD_GLOW, false);
    }

    private boolean isConfirming(String key) {
        return System.currentTimeMillis() < confirmUntilMs && key.equals(confirmKey);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) {
            return super.mouseClicked(mouseX, mouseY, button);
        }
        int x = px();
        int y = py();

        // Close button
        if (isIn(mouseX, mouseY, x + 368, y + 13, 16, 17)) {
            playClick();
            this.close();
            return true;
        }

        // Nav Tabs
        int ny = y + 42;
        int buyX = x + 10;
        int buyW = snap.role.allowsBuyingFromNpc ? 74 : 88;
        if (isIn(mouseX, mouseY, buyX, ny, buyW, 18)) {
            if (snap.role.allowsBuyingFromNpc) {
                if (!buyTab) {
                    buyTab = true;
                    filterMode = 0;
                    scrollOffset = 0;
                    selectedIndex = 0;
                    selectedKey = "";
                    lotQty = 1;
                    reconcileSelection();
                    playSound(SoundEvents.ITEM_BOOK_PAGE_TURN, 1.0f);
                }
            } else {
                playSound(SoundEvents.ENTITY_VILLAGER_NO, 1.0f);
                showToast("Margaret CHỈ THU MUA nông sản, không bán hàng!", (byte) 2);
            }
            return true;
        }

        int sellX = buyX + buyW + 4;
        if (isIn(mouseX, mouseY, sellX, ny, 74, 18)) {
            if (buyTab) {
                buyTab = false;
                filterMode = 0;
                scrollOffset = 0;
                selectedIndex = 0;
                selectedKey = "";
                lotQty = 1;
                reconcileSelection();
                playSound(SoundEvents.ITEM_BOOK_PAGE_TURN, 0.95f);
            }
            return true;
        }

        // Filter Pills
        if (snap.role == NpcRole.GARMOND) {
            int[] modes = buyTab ? new int[]{0, 1, 2, 3, 4} : new int[]{0, 1, 2, 3, 4, 5};
            int fx = x + PANEL_W - 10;
            for (int i = modes.length - 1; i >= 0; i--) {
                int w = (modes[i] == 5) ? 28 : 22;
                fx -= w;
                if (isIn(mouseX, mouseY, fx, ny + 1, w, 16)) {
                    filterMode = modes[i];
                    scrollOffset = 0;
                    selectedIndex = 0;
                    selectedKey = "";
                    lotQty = 1;
                    reconcileSelection();
                    playClick();
                    return true;
                }
                fx -= 3;
            }
        } else if (snap.role == NpcRole.CORVUS) {
            int[] modes = {0, 1, 2, 3, 4, 5};
            int fx = x + PANEL_W - 10;
            for (int i = modes.length - 1; i >= 0; i--) {
                int w = 22;
                fx -= w;
                if (isIn(mouseX, mouseY, fx, ny + 1, w, 16)) {
                    filterMode = modes[i];
                    scrollOffset = 0;
                    selectedIndex = 0;
                    selectedKey = "";
                    lotQty = 1;
                    reconcileSelection();
                    playClick();
                    return true;
                }
                fx -= 3;
            }
        } else if (!buyTab) {
            int fx = x + PANEL_W - 10;
            for (int i = 1; i >= 0; i--) {
                fx -= 42;
                if (isIn(mouseX, mouseY, fx, ny + 1, 42, 16)) {
                    filterMode = i;
                    scrollOffset = 0;
                    selectedIndex = 0;
                    selectedKey = "";
                    lotQty = 1;
                    reconcileSelection();
                    playClick();
                    return true;
                }
                fx -= 3;
            }
        }

        // Scrollbar click
        int total = getListSize();
        int sbX = x + LIST_X + LIST_W - 7;
        int sbY = y + LIST_Y + 4;
        if (total > VISIBLE_ROWS && isIn(mouseX, mouseY, sbX, sbY, 6, LIST_H - 8)) {
            draggingScroll = true;
            updateScrollFromMouse(mouseY, sbY, LIST_H - 8, total);
            return true;
        }

        // List rows click
        int lx = x + LIST_X;
        int ly = y + LIST_Y;
        for (int row = 0; row < VISIBLE_ROWS; row++) {
            int idx = scrollOffset + row;
            if (idx >= total) break;
            int rx = lx + 3;
            int ry = ly + 4 + row * ROW_H;
            if (isIn(mouseX, mouseY, rx, ry, LIST_W - 12, ROW_H - 1)) {
                selectedIndex = idx;
                selectedKey = buyTab ? makeBuyKey(getFilteredBuy().get(idx)) : makeSellKey(getFilteredSell().get(idx));
                lotQty = 1;
                confirmUntilMs = 0L;
                playClick();
                return true;
            }
        }

        // Card controls
        if (total > 0) {
            int cx = x + CARD_X;
            int cy = y + CARD_Y;
            int qx = cx + 6;
            int qy = cy + 87;
            int max = computeMaxLotsForSelection();

            if (isIn(mouseX, mouseY, qx, qy, 20, 15)) {
                if (lotQty > 1) lotQty--;
                playClick();
                return true;
            }
            if (isIn(mouseX, mouseY, qx + 66, qy, 20, 15)) {
                if (lotQty < max) lotQty++;
                playClick();
                return true;
            }
            if (isIn(mouseX, mouseY, qx + 88, qy, 36, 15)) {
                lotQty = max;
                playClick();
                return true;
            }

            // Action CTA Button
            if (isIn(mouseX, mouseY, cx + 6, cy + 106, CARD_W - 12, 18)) {
                handleActionClick();
                return true;
            }
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    private void handleActionClick() {
        if (!snap.currencyModPresent) {
            playSound(SoundEvents.ENTITY_VILLAGER_NO, 1.0f);
            showToast("Chưa cài mod tiền tệ smp_currency!", (byte) 2);
            return;
        }
        if (buyTab) {
            List<MarketSnapshot.BuyEntryView> list = getFilteredBuy();
            if (selectedIndex < 0 || selectedIndex >= list.size()) return;
            MarketSnapshot.BuyEntryView bv = list.get(selectedIndex);
            long totalCost = bv.finalPrice * lotQty;
            if (snap.totalCopper < totalCost) {
                playSound(SoundEvents.ENTITY_VILLAGER_NO, 1.0f);
                showToast("Thiếu " + CurrencyBridge.formatVi(totalCost - snap.totalCopper) + " Đ!", (byte) 2);
                return;
            }
            ClientPlayNetworking.send(ModPackets.TRADE_ACTION,
                ModPackets.buildTradeAction(snap.npcEntityId, true, bv.itemId, "standard", lotQty));
        } else {
            List<MarketSnapshot.SellEntryView> list = getFilteredSell();
            if (selectedIndex < 0 || selectedIndex >= list.size()) return;
            MarketSnapshot.SellEntryView sv = list.get(selectedIndex);
            if (sv.rejected) {
                playSound(SoundEvents.ENTITY_VILLAGER_NO, 1.0f);
                showToast(sv.note, (byte) 2);
                return;
            }
            if (sv.maxLots < lotQty || sv.availableItems < sv.lotSize) {
                playSound(SoundEvents.ENTITY_VILLAGER_NO, 1.0f);
                showToast("Không đủ vật phẩm hợp lệ trong túi!", (byte) 2);
                return;
            }
            String key = makeSellKey(sv);
            if ((sv.legendaryEligible || sv.taxExempt) && snap.requireConfirmationForLegendary && !isConfirming(key)) {
                confirmKey = key;
                confirmUntilMs = System.currentTimeMillis() + 4000L;
                playClick();
                String confirmMsg = sv.taxExempt
                    ? "Bấm thêm lần nữa để chốt bán Boss T5 miễn thuế!"
                    : "Bấm thêm lần nữa để chốt bán Huyền thoại ×" + snap.legendaryMultiplier + "!";
                showToast(confirmMsg, (byte) 3);
                return;
            }
            confirmUntilMs = 0L;
            confirmKey = "";
            ClientPlayNetworking.send(ModPackets.TRADE_ACTION,
                ModPackets.buildTradeAction(snap.npcEntityId, false, sv.itemId, sv.quality.id, lotQty));
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
        int total = getListSize();
        if (total > VISIBLE_ROWS && isIn(mouseX, mouseY, px() + LIST_X, py() + LIST_Y, LIST_W, LIST_H)) {
            int delta = amount > 0 ? -1 : 1;
            scrollOffset = Math.max(0, Math.min(total - VISIBLE_ROWS, scrollOffset + delta));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, amount);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        if (draggingScroll) {
            int total = getListSize();
            updateScrollFromMouse(mouseY, py() + LIST_Y + 4, LIST_H - 8, total);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        draggingScroll = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    private void updateScrollFromMouse(double mouseY, int sbY, int sbH, int total) {
        int maxOff = Math.max(0, total - VISIBLE_ROWS);
        double pct = Math.max(0.0, Math.min(1.0, (mouseY - sbY) / (double) Math.max(1, sbH)));
        scrollOffset = (int) Math.round(pct * maxOff);
    }

    private ItemStack makeStack(String itemId, int count) {
        Item item = MarketService.resolveItem(itemId).orElse(Items.BARRIER);
        return new ItemStack(item, count);
    }

    private String trimToWidth(String text, int maxWidth) {
        if (text == null) return "";
        if (this.textRenderer.getWidth(text) <= maxWidth) {
            return text;
        }
        String ell = "…";
        int ew = this.textRenderer.getWidth(ell);
        String trimmed = text;
        while (trimmed.length() > 1 && this.textRenderer.getWidth(trimmed) + ew > maxWidth) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed + ell;
    }

    private static boolean isIn(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private void playClick() {
        playSound(SoundEvents.UI_BUTTON_CLICK.value(), 1.0f);
    }

    private void playSound(SoundEvent sound, float pitch) {
        if (this.client != null) {
            this.client.getSoundManager().play(PositionedSoundInstance.master(sound, pitch, 0.65f));
        }
    }
}
