package com.smp.market.client;

import com.smp.market.model.DialogueSnapshot;
import com.smp.market.service.CurrencyBridge;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

@Environment(EnvType.CLIENT)
public class ReceptionistScreen extends Screen {
    private static final int PANEL_W = 392;
    private static final int PANEL_H = 224;

    private static final int COL_WOOD_OUTER = 0xFF1A140E;
    private static final int COL_WOOD_MID = 0xFF28342E;
    private static final int COL_WOOD_INNER = 0xFF142B23;
    private static final int COL_EMERALD_DARK = 0xFF17473A;
    private static final int COL_EMERALD = 0xFF1D5949;
    private static final int COL_EMERALD_BRIGHT = 0xFF2B7A63;
    private static final int COL_EMERALD_GLOW = 0xFF60B58F;
    private static final int COL_BRASS = 0xFFE0B354;
    private static final int COL_BRASS_LIGHT = 0xFFE7C57D;
    private static final int COL_BRASS_DARK = 0xFF8C6B28;
    private static final int COL_PARCHMENT = 0xFFEEDCBA;
    private static final int COL_PARCHMENT_BOX = 0xFFF4E8CD;
    private static final int COL_HEADER_BAND = 0xFFD2E0D6;
    private static final int COL_INK = 0xFF202B26;
    private static final int COL_INK_MUTED = 0xFF4B6359;

    private enum Node {
        GREETING,
        QUESTS,
        MARKET_INFO,
        WALLET,
        TIPS
    }

    private record Choice(String label, String hint, Node target, boolean closeAction, boolean primaryStyle) {}

    private final DialogueSnapshot snap;
    private Node currentNode = Node.GREETING;
    private String fullDialogue = "";
    private List<String> wrappedLines = List.of();
    private long nodeEnteredAtMs = 0L;
    private static final int CHARS_PER_SEC = 58;

    public ReceptionistScreen(DialogueSnapshot snap) {
        super(Text.literal(snap.displayName != null && !snap.displayName.isBlank() ? snap.displayName : snap.role.title));
        this.snap = snap;
        setNode(Node.GREETING, false);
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

    private void setNode(Node node, boolean withSound) {
        this.currentNode = node;
        this.fullDialogue = buildDialogueText(node);
        this.nodeEnteredAtMs = System.currentTimeMillis();
        if (this.textRenderer != null) {
            this.wrappedLines = wrapText(this.fullDialogue, PANEL_W - 40);
        }
        if (withSound) {
            playSound(SoundEvents.ITEM_BOOK_PAGE_TURN, 1.05f);
        }
    }

    @Override
    protected void init() {
        super.init();
        this.wrappedLines = wrapText(this.fullDialogue, PANEL_W - 40);
    }

    private String buildDialogueText(Node node) {
        String playerName = (this.client != null && this.client.player != null)
            ? this.client.player.getName().getString()
            : "mạo hiểm giả";

        return switch (node) {
            case GREETING ->
                "Chào mừng " + playerName + " đến với Lục Bảo Hội Quán!\n"
                + "Tôi là Elena, lễ tân phụ trách tiếp đón và hướng dẫn giao thương. "
                + "Bạn cần xem thông tin bảng nhiệm vụ, tra cứu thuế Đại Thương Hội hay kiểm tra túi xu trước khi lên đường?";
            case QUESTS ->
                "Bảng Ủy Thác đặt ngay cạnh quầy lễ tân.\n"
                + "· Bấm chuột phải vào bảng để nhận hợp đồng săn quái hoặc giao vật phẩm.\n"
                + "· Hoàn thành càng nhiều kèo, điểm danh tiếng tăng và mở khóa thưởng hiếm.\n"
                + "· Có thể gắn tối đa 3 tờ Sắc Lệnh (Decree) vào bảng để lọc chủ đề nhiệm vụ.";
            case MARKET_INFO ->
                "Đại Thương Hội gồm 4 thương nhân (mốc chuẩn: 1 Kim cương = 100 Đồng):\n"
                + "· Malakor (Quặng) · Margaret (Chỉ thu mua nông sản).\n"
                + "· Garmond (Quân giới): Huyền thoại ×" + snap.legendaryMultiplier + " (thuế " + snap.legendaryTaxPercent + "%, "
                + snap.legendaryWhitelistCount + " món whitelist).\n"
                + "· Corvus (Hải sản): T1–T3 lô ×10; " + snap.corvusTaxExemptCount + " Boss T5 thuế "
                + snap.corvusTaxExemptPercent + "% (thuế bán chung " + snap.sellTaxPercent + "%, mua " + snap.buyTaxPercent + "%).";
            case WALLET -> {
                if (!snap.currencyModPresent) {
                    yield "Hệ thống chưa phát hiện mod tiền tệ smp_currency nên chưa thể kiểm tra túi xu.\n"
                        + "Hãy kiểm tra lại thư mục mods của server và máy khách trước khi giao dịch với các thương nhân nhé!";
                }
                yield "Tôi vừa kiểm kê nhanh túi xu hiện tại của bạn:\n"
                    + "· Bạch Kim (BK): " + CurrencyBridge.formatVi(snap.platinumCount) + "  |  Vàng (V): " + CurrencyBridge.formatVi(snap.goldCount) + "\n"
                    + "· Bạc (B): " + CurrencyBridge.formatVi(snap.silverCount) + "  |  Đồng (Đ): " + CurrencyBridge.formatVi(snap.copperCount) + "\n"
                    + "Tổng giá trị: " + CurrencyBridge.formatVi(snap.totalCopper) + " Đ  (1 B = 10 Đ · 1 V = 100 Đ · 1 BK = 1.000 Đ).";
            }
            case TIPS ->
                "Vài kinh nghiệm nhỏ trước khi bạn ra khỏi sảnh Hội Quán:\n"
                + "· Trước khi bán vũ khí/giáp cho Garmond, kiểm tra kỹ dòng Phẩm chất để tránh bán nhầm đồ quý.\n"
                + "· Cá T1–T3 chỉ giao dịch theo lô ×10 tại Corvus — nhớ gom đủ rồi hãy ra quầy.\n"
                + "· Tiền bán vượt sức chứa túi đồ sẽ rơi ngay dưới chân, hãy chừa trống ô khi giao dịch lớn!";
        };
    }

    private List<Choice> getChoices() {
        return switch (currentNode) {
            case GREETING -> List.of(
                new Choice("★ Bảng Nhiệm Vụ", "Cách nhận kèo & lọc Decree", Node.QUESTS, false, false),
                new Choice("⚖ Thương Hội & Thuế", "4 NPC & thuế bán " + snap.sellTaxPercent + "%", Node.MARKET_INFO, false, false),
                new Choice("⚜ Kiểm Tra Túi Tiền", "Xem số dư & tỷ giá xu", Node.WALLET, false, false),
                new Choice("★ Cẩm Nang Mạo Hiểm", "Mẹo giao dịch an toàn", Node.TIPS, false, false)
            );
            case QUESTS -> List.of(
                new Choice("⚖ Thương Hội & Thuế", "Xem 4 NPC giao thương", Node.MARKET_INFO, false, false),
                new Choice("★ Cẩm Nang Mạo Hiểm", "Mẹo nhận & trả đồ", Node.TIPS, false, false),
                new Choice("« Quay lại Chào hỏi", "Về thực đơn chính", Node.GREETING, false, true),
                new Choice("✕ Tạm biệt Elena", "Đóng bảng nói chuyện", Node.GREETING, true, false)
            );
            case MARKET_INFO -> List.of(
                new Choice("⚜ Kiểm Tra Túi Tiền", "Xem số dư hiện có", Node.WALLET, false, false),
                new Choice("★ Bảng Nhiệm Vụ", "Xem cách nhận quest", Node.QUESTS, false, false),
                new Choice("« Quay lại Chào hỏi", "Về thực đơn chính", Node.GREETING, false, true),
                new Choice("✕ Tạm biệt Elena", "Đóng bảng nói chuyện", Node.GREETING, true, false)
            );
            case WALLET -> List.of(
                new Choice("⚖ Thương Hội & Thuế", "Tra cứu mức thuế", Node.MARKET_INFO, false, false),
                new Choice("★ Cẩm Nang Mạo Hiểm", "Mẹo giao dịch lớn", Node.TIPS, false, false),
                new Choice("« Quay lại Chào hỏi", "Về thực đơn chính", Node.GREETING, false, true),
                new Choice("✕ Tạm biệt Elena", "Đóng bảng nói chuyện", Node.GREETING, true, false)
            );
            case TIPS -> List.of(
                new Choice("★ Bảng Nhiệm Vụ", "Hướng dẫn ủy thác", Node.QUESTS, false, false),
                new Choice("⚜ Kiểm Tra Túi Tiền", "Kiểm kê xu trong túi", Node.WALLET, false, false),
                new Choice("« Quay lại Chào hỏi", "Về thực đơn chính", Node.GREETING, false, true),
                new Choice("✕ Tạm biệt Elena", "Đóng bảng nói chuyện", Node.GREETING, true, false)
            );
        };
    }

    private int getRevealedLength() {
        long elapsed = Math.max(0L, System.currentTimeMillis() - nodeEnteredAtMs);
        int len = (int) ((elapsed * CHARS_PER_SEC) / 1000L);
        return Math.min(fullDialogue.length(), len);
    }

    private void revealAll() {
        this.nodeEnteredAtMs = 0L;
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        this.renderBackground(ctx);
        int x = px();
        int y = py();

        ctx.fill(x - 3, y - 3, x + PANEL_W + 3, y + PANEL_H + 3, 0x99000000);
        ctx.fill(x, y, x + PANEL_W, y + PANEL_H, COL_WOOD_OUTER);
        ctx.fill(x + 2, y + 2, x + PANEL_W - 2, y + PANEL_H - 2, COL_WOOD_MID);
        ctx.drawBorder(x + 1, y + 1, PANEL_W - 2, PANEL_H - 2, COL_BRASS_DARK);
        drawBrassCorners(ctx, x, y, PANEL_W, PANEL_H);

        ctx.fill(x + 6, y + 6, x + PANEL_W - 6, y + PANEL_H - 6, COL_PARCHMENT);
        ctx.drawBorder(x + 6, y + 6, PANEL_W - 12, PANEL_H - 12, COL_EMERALD_DARK);

        renderHeader(ctx, x, y, mouseX, mouseY);
        renderDialogueBox(ctx, x, y);
        renderChoices(ctx, x, y, mouseX, mouseY);
        renderFooter(ctx, x, y);

        super.render(ctx, mouseX, mouseY, delta);
    }

    private void drawBrassCorners(DrawContext ctx, int x, int y, int w, int h) {
        int[][] corners = {
            {x + 2, y + 2}, {x + w - 6, y + 2},
            {x + 2, y + h - 6}, {x + w - 6, y + h - 6}
        };
        for (int[] c : corners) {
            ctx.fill(c[0], c[1], c[0] + 4, c[1] + 4, COL_BRASS);
            ctx.fill(c[0] + 1, c[1] + 1, c[0] + 2, c[1] + 2, 0xFFFFEAB0);
        }
    }

    private void renderHeader(DrawContext ctx, int x, int y, int mouseX, int mouseY) {
        ctx.fill(x + 7, y + 7, x + PANEL_W - 7, y + 38, COL_HEADER_BAND);
        ctx.fill(x + 7, y + 38, x + PANEL_W - 7, y + 39, COL_EMERALD_DARK);

        int portX = x + 10;
        int portY = y + 9;
        ctx.fill(portX - 1, portY - 1, portX + 29, portY + 29, COL_EMERALD_DARK);
        ctx.drawTexture(snap.role.portraitTexture, portX, portY, 0, 0, 28, 28, 28, 28);
        ctx.drawBorder(portX - 1, portY - 1, 30, 30, COL_BRASS);

        String title = (snap.displayName != null && !snap.displayName.isBlank()) ? snap.displayName : snap.role.title;
        ctx.drawText(this.textRenderer, trimToWidth(title, 238), x + 44, y + 12, COL_EMERALD_DARK, false);
        ctx.drawText(this.textRenderer, trimToWidth(snap.role.subtitle, 238), x + 44, y + 24, COL_INK_MUTED, false);

        int badgeX = x + 288;
        int badgeY = y + 13;
        int badgeW = 76;
        int badgeH = 17;
        ctx.fill(badgeX, badgeY, badgeX + badgeW, badgeY + badgeH, COL_EMERALD_DARK);
        ctx.drawBorder(badgeX, badgeY, badgeW, badgeH, COL_BRASS);
        String badgeTxt = "⚜ LỤC BẢO";
        int bw = this.textRenderer.getWidth(badgeTxt);
        ctx.drawText(this.textRenderer, badgeTxt, badgeX + (badgeW - bw) / 2, badgeY + 5, COL_BRASS_LIGHT, false);

        int cx = x + 368;
        int cy = y + 13;
        boolean hov = isIn(mouseX, mouseY, cx, cy, 16, 17);
        ctx.fill(cx, cy, cx + 16, cy + 17, hov ? COL_EMERALD_BRIGHT : COL_WOOD_INNER);
        ctx.drawBorder(cx, cy, 16, 17, COL_BRASS_DARK);
        ctx.drawText(this.textRenderer, "✕", cx + 5, cy + 4, 0xFFF7E7C4, false);
    }

    private void renderDialogueBox(DrawContext ctx, int x, int y) {
        int bx = x + 10;
        int by = y + 44;
        int bw = PANEL_W - 20;
        int bh = 84;

        ctx.fill(bx, by, bx + bw, by + bh, COL_PARCHMENT_BOX);
        ctx.drawBorder(bx, by, bw, bh, COL_BRASS_DARK);
        ctx.fill(bx + 1, by + 1, bx + 4, by + bh - 1, COL_EMERALD);

        String topic = switch (currentNode) {
            case GREETING -> "Elena · Lời chào";
            case QUESTS -> "Elena · Bảng Ủy Thác";
            case MARKET_INFO -> "Elena · Đại Thương Hội";
            case WALLET -> "Elena · Kiểm kê Túi Tiền";
            case TIPS -> "Elena · Cẩm Nang";
        };
        int tagW = this.textRenderer.getWidth(topic) + 12;
        ctx.fill(bx + 9, by + 6, bx + 9 + tagW, by + 19, COL_EMERALD_DARK);
        ctx.drawBorder(bx + 9, by + 6, tagW, 13, COL_BRASS);
        ctx.drawText(this.textRenderer, topic, bx + 15, by + 9, COL_BRASS_LIGHT, false);

        ctx.fill(bx + 10, by + 22, bx + bw - 10, by + 23, 0xFFBEBFA9);

        int remaining = getRevealedLength();
        int textY = by + 27;
        for (String line : wrappedLines) {
            if (textY > by + bh - 12 || remaining <= 0) break;
            String draw = line.length() <= remaining ? line : line.substring(0, remaining);
            ctx.drawText(this.textRenderer, draw, bx + 11, textY, COL_INK, false);
            remaining -= (line.length() + 1);
            textY += 11;
        }

        boolean done = getRevealedLength() >= fullDialogue.length();
        if (!done) {
            String hint = "Bấm khung để hiện nhanh";
            int hw = this.textRenderer.getWidth(hint);
            ctx.drawText(this.textRenderer, hint, bx + bw - 10 - hw, by + bh - 11, COL_INK_MUTED, false);
        } else if ((System.currentTimeMillis() / 450L) % 2L == 0L) {
            ctx.drawText(this.textRenderer, "»", bx + bw - 14, by + bh - 11, COL_EMERALD_DARK, false);
        }
    }

    private void renderChoices(DrawContext ctx, int x, int y, int mouseX, int mouseY) {
        List<Choice> choices = getChoices();
        int startX = x + 10;
        int startY = y + 133;
        int btnW = 183;
        int btnH = 25;
        int gapX = 6;
        int gapY = 4;

        for (int i = 0; i < choices.size() && i < 4; i++) {
            Choice ch = choices.get(i);
            int col = i % 2;
            int row = i / 2;
            int bx = startX + col * (btnW + gapX);
            int by = startY + row * (btnH + gapY);
            boolean hov = isIn(mouseX, mouseY, bx, by, btnW, btnH);

            int bg;
            int border;
            int titleCol;
            int hintCol;
            if (ch.primaryStyle()) {
                bg = hov ? COL_EMERALD_BRIGHT : COL_EMERALD_DARK;
                border = hov ? COL_BRASS_LIGHT : COL_BRASS;
                titleCol = 0xFFFFF4D2;
                hintCol = 0xFFCBE8DC;
            } else if (ch.closeAction()) {
                bg = hov ? 0xFF3E352C : 0xFF2E261F;
                border = hov ? COL_BRASS : COL_BRASS_DARK;
                titleCol = 0xFFF2E2C4;
                hintCol = 0xFFC2B29A;
            } else {
                bg = hov ? 0xFFD9EBE0 : 0xFFE6D6B5;
                border = hov ? COL_EMERALD_GLOW : COL_EMERALD_DARK;
                titleCol = COL_EMERALD_DARK;
                hintCol = COL_INK_MUTED;
            }

            ctx.fill(bx, by, bx + btnW, by + btnH, bg);
            ctx.drawBorder(bx, by, btnW, btnH, border);
            ctx.fill(bx + 1, by + 1, bx + 3, by + btnH - 1, hov ? COL_BRASS_LIGHT : border);

            ctx.drawText(this.textRenderer, trimToWidth(ch.label(), btnW - 14), bx + 8, by + 4, titleCol, false);
            ctx.drawText(this.textRenderer, trimToWidth(ch.hint(), btnW - 14), bx + 8, by + 14, hintCol, false);
        }
    }

    private void renderFooter(DrawContext ctx, int x, int y) {
        int fx = x + 10;
        int fy = y + 195;
        int fw = PANEL_W - 20;
        int fh = 20;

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
            drawX += 18 + this.textRenderer.getWidth(txt) + 7;
        }

        String totalStr = "Tổng: " + CurrencyBridge.formatVi(snap.totalCopper) + " Đ";
        int tsw = this.textRenderer.getWidth(totalStr);
        ctx.drawText(this.textRenderer, totalStr, fx + fw - 8 - tsw, fy + 6, COL_BRASS_LIGHT, false);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) {
            return super.mouseClicked(mouseX, mouseY, button);
        }
        int x = px();
        int y = py();

        if (isIn(mouseX, mouseY, x + 368, y + 13, 16, 17)) {
            playClick();
            this.close();
            return true;
        }

        if (isIn(mouseX, mouseY, x + 10, y + 44, PANEL_W - 20, 84)) {
            if (getRevealedLength() < fullDialogue.length()) {
                revealAll();
                playClick();
                return true;
            }
        }

        List<Choice> choices = getChoices();
        int startX = x + 10;
        int startY = y + 133;
        int btnW = 183;
        int btnH = 25;
        int gapX = 6;
        int gapY = 4;

        for (int i = 0; i < choices.size() && i < 4; i++) {
            int col = i % 2;
            int row = i / 2;
            int bx = startX + col * (btnW + gapX);
            int by = startY + row * (btnH + gapY);
            if (isIn(mouseX, mouseY, bx, by, btnW, btnH)) {
                Choice ch = choices.get(i);
                if (ch.closeAction()) {
                    playClick();
                    this.close();
                } else {
                    setNode(ch.target(), true);
                }
                return true;
            }
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    private List<String> wrapText(String raw, int maxWidth) {
        List<String> out = new ArrayList<>();
        if (raw == null || raw.isEmpty()) return out;
        String[] paragraphs = raw.split("\n");
        for (String para : paragraphs) {
            if (para.isEmpty()) {
                out.add("");
                continue;
            }
            String[] words = para.split(" ");
            StringBuilder line = new StringBuilder();
            for (String w : words) {
                String candidate = line.isEmpty() ? w : line + " " + w;
                if (this.textRenderer.getWidth(candidate) <= maxWidth) {
                    line.setLength(0);
                    line.append(candidate);
                } else {
                    if (!line.isEmpty()) {
                        out.add(line.toString());
                        line.setLength(0);
                    }
                    line.append(w);
                }
            }
            if (!line.isEmpty()) {
                out.add(line.toString());
            }
        }
        return out;
    }

    private String trimToWidth(String text, int maxWidth) {
        if (text == null) return "";
        if (this.textRenderer.getWidth(text) <= maxWidth) return text;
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
