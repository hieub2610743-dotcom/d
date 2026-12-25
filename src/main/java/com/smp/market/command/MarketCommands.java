package com.smp.market.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.smp.market.config.MarketConfig;
import com.smp.market.entity.MarketNpcEntity;
import com.smp.market.entity.ModEntities;
import com.smp.market.model.ForgeQuality;
import com.smp.market.model.NpcRole;
import com.smp.market.service.ForgeQualityDetector;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

public final class MarketCommands {
    private MarketCommands() {}

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(
            CommandManager.literal("chomarket")
                .then(CommandManager.literal("info").executes(ctx -> {
                    MarketConfig cfg = MarketConfig.get();
                    ctx.getSource().sendFeedback(() -> Text.literal(
                        "§6[Đại Thương Hội] §fThuế bán: §c" + cfg.sellTaxPercent + "% §7(thực nhận " + (100 - cfg.sellTaxPercent) + "%) §f| "
                        + "Thuế mua: §e" + cfg.buyTaxPercent + "% §f| "
                        + "Huyền thoại (Garmond): §6×" + cfg.legendaryMultiplier + " §f(thuế §a" + cfg.legendaryTaxPercent + "%§f, "
                        + "whitelist §e" + cfg.legendaryWhitelist.size() + " §fmón, chế độ loại: §b" + cfg.nonEligibleLegendaryMode + "§f) | "
                        + "Corvus T5: §b" + cfg.corvusTaxExemptIds.size() + " §floài miễn thuế (thuế §a" + cfg.corvusTaxExemptPercent + "%§f, trả giá gốc)."
                    ), false);
                    return 1;
                }))
                .then(CommandManager.literal("spawn")
                    .requires(src -> src.hasPermissionLevel(2))
                    .then(CommandManager.argument("role", StringArgumentType.word())
                        .suggests((ctx, builder) -> {
                            builder.suggest("malakor");
                            builder.suggest("garmond");
                            builder.suggest("margaret");
                            builder.suggest("corvus");
                            builder.suggest("elena");
                            return builder.buildFuture();
                        })
                        .executes(ctx -> executeSpawn(ctx.getSource(), StringArgumentType.getString(ctx, "role"), null))
                        .then(CommandManager.argument("ten", StringArgumentType.greedyString())
                            .executes(ctx -> executeSpawn(
                                ctx.getSource(),
                                StringArgumentType.getString(ctx, "role"),
                                StringArgumentType.getString(ctx, "ten")
                            ))
                        )
                    )
                )
                .then(CommandManager.literal("remove")
                    .requires(src -> src.hasPermissionLevel(2))
                    .executes(ctx -> executeRemove(ctx.getSource()))
                )
                .then(CommandManager.literal("list")
                    .requires(src -> src.hasPermissionLevel(2))
                    .executes(ctx -> executeList(ctx.getSource()))
                )
                .then(CommandManager.literal("tax")
                    .requires(src -> src.hasPermissionLevel(2))
                    .then(CommandManager.argument("percent", IntegerArgumentType.integer(0, 99))
                        .executes(ctx -> {
                            int pct = IntegerArgumentType.getInteger(ctx, "percent");
                            MarketConfig cfg = MarketConfig.get();
                            cfg.sellTaxPercent = pct;
                            cfg.sanitize();
                            MarketConfig.save();
                            ctx.getSource().sendFeedback(() -> Text.literal(
                                "§a[Thương Hội] Đã cập nhật thuế bán thành §c" + pct + "% §7(thực nhận " + (100 - pct) + "%)."
                            ), true);
                            return 1;
                        })
                    )
                )
                .then(CommandManager.literal("buytax")
                    .requires(src -> src.hasPermissionLevel(2))
                    .then(CommandManager.argument("percent", IntegerArgumentType.integer(0, 100))
                        .executes(ctx -> {
                            int pct = IntegerArgumentType.getInteger(ctx, "percent");
                            MarketConfig cfg = MarketConfig.get();
                            cfg.buyTaxPercent = pct;
                            cfg.sanitize();
                            MarketConfig.save();
                            ctx.getSource().sendFeedback(() -> Text.literal(
                                "§a[Thương Hội] Đã cập nhật thuế mua thành §e" + pct + "%."
                            ), true);
                            return 1;
                        })
                    )
                )
                .then(CommandManager.literal("legmode")
                    .requires(src -> src.hasPermissionLevel(2))
                    .then(CommandManager.argument("mode", StringArgumentType.word())
                        .suggests((ctx, builder) -> {
                            builder.suggest(MarketConfig.MODE_STANDARD_TAXED);
                            builder.suggest(MarketConfig.MODE_REJECT);
                            return builder.buildFuture();
                        })
                        .executes(ctx -> {
                            String mode = StringArgumentType.getString(ctx, "mode").toUpperCase();
                            if (!MarketConfig.MODE_STANDARD_TAXED.equals(mode) && !MarketConfig.MODE_REJECT.equals(mode)) {
                                ctx.getSource().sendError(Text.literal("Chế độ hợp lệ: STANDARD_TAXED hoặc REJECT"));
                                return 0;
                            }
                            MarketConfig cfg = MarketConfig.get();
                            cfg.nonEligibleLegendaryMode = mode;
                            cfg.sanitize();
                            MarketConfig.save();
                            ctx.getSource().sendFeedback(() -> Text.literal(
                                "§a[Thương Hội] Chế độ xử lý Huyền thoại ngoài whitelist: §b" + mode
                            ), true);
                            return 1;
                        })
                    )
                )
                .then(CommandManager.literal("reload")
                    .requires(src -> src.hasPermissionLevel(2))
                    .executes(ctx -> {
                        MarketConfig.load();
                        ctx.getSource().sendFeedback(() -> Text.literal(
                            "§a[Thương Hội] Đã tải lại config/smp_market.json (thuế bán=" + MarketConfig.get().sellTaxPercent + "%, Corvus=" + MarketConfig.get().corvusItems.size() + " loài)."
                        ), true);
                        return 1;
                    })
                )
                .then(CommandManager.literal("setquality")
                    .requires(src -> src.hasPermissionLevel(2))
                    .then(CommandManager.argument("quality", StringArgumentType.word())
                        .suggests((ctx, builder) -> {
                            builder.suggest("legendary");
                            builder.suggest("fine");
                            builder.suggest("standard");
                            builder.suggest("defect");
                            builder.suggest("clear");
                            return builder.buildFuture();
                        })
                        .executes(ctx -> executeSetQuality(ctx.getSource(), StringArgumentType.getString(ctx, "quality")))
                    )
                )
        );
    }

    private static int executeSpawn(ServerCommandSource src, String roleId, String customName) {
        ServerPlayerEntity player = src.getPlayer();
        if (player == null) {
            src.sendError(Text.literal("Lệnh này chỉ dùng trong game."));
            return 0;
        }
        NpcRole role = NpcRole.byId(roleId);
        if (role == null) {
            src.sendError(Text.literal("Vai trò không hợp lệ! Dùng: malakor, garmond, margaret, corvus, elena."));
            return 0;
        }
        float facing = player.getYaw() + 180.0f;
        MarketNpcEntity npc = ModEntities.spawnNpc(player.getServerWorld(), player.getPos(), facing, role, customName);
        if (npc == null) {
            src.sendError(Text.literal("Không thể tạo NPC."));
            return 0;
        }
        src.sendFeedback(() -> Text.literal("§a[Thương Hội] Đã triệu hồi §e" + npc.getCustomName().getString() + "§a tại vị trí hiện tại."), true);
        return 1;
    }

    private static int executeRemove(ServerCommandSource src) {
        ServerPlayerEntity player = src.getPlayer();
        if (player == null) {
            src.sendError(Text.literal("Lệnh này chỉ dùng trong game."));
            return 0;
        }
        ServerWorld world = player.getServerWorld();
        MarketNpcEntity closest = null;
        double bestDistSq = 25.0; // 5 blocks radius
        for (Entity e : world.iterateEntities()) {
            if (e instanceof MarketNpcEntity npc && npc.isAlive()) {
                double d = npc.squaredDistanceTo(player);
                if (d < bestDistSq) {
                    bestDistSq = d;
                    closest = npc;
                }
            }
        }
        if (closest == null) {
            src.sendError(Text.literal("Không tìm thấy NPC Chợ nào trong bán kính 5 block."));
            return 0;
        }
        String name = closest.getCustomName() != null ? closest.getCustomName().getString() : closest.getRole().title;
        closest.discard();
        src.sendFeedback(() -> Text.literal("§e[Thương Hội] Đã xóa NPC: §f" + name), true);
        return 1;
    }

    private static int executeList(ServerCommandSource src) {
        ServerWorld world = src.getWorld();
        List<MarketNpcEntity> found = new ArrayList<>();
        for (Entity e : world.iterateEntities()) {
            if (e instanceof MarketNpcEntity npc && npc.isAlive()) {
                found.add(npc);
            }
        }
        if (found.isEmpty()) {
            src.sendFeedback(() -> Text.literal("§7[Thương Hội] Chưa có NPC Chợ nào đang tải ở chiều không gian này."), false);
            return 0;
        }
        StringBuilder sb = new StringBuilder("§6[Thương Hội] Đang có " + found.size() + " NPC:");
        for (MarketNpcEntity npc : found) {
            sb.append("\n§7- §f").append(npc.getRole().shortName)
              .append(" §7(").append(npc.getBlockX()).append(", ").append(npc.getBlockY()).append(", ").append(npc.getBlockZ()).append(")");
        }
        String out = sb.toString();
        src.sendFeedback(() -> Text.literal(out), false);
        return found.size();
    }

    private static int executeSetQuality(ServerCommandSource src, String qRaw) {
        ServerPlayerEntity player = src.getPlayer();
        if (player == null) {
            src.sendError(Text.literal("Lệnh này chỉ dùng trong game."));
            return 0;
        }
        ItemStack held = player.getMainHandStack();
        if (held.isEmpty()) {
            src.sendError(Text.literal("Hãy cầm vật phẩm cần gắn phẩm chất trên tay chính!"));
            return 0;
        }
        if ("clear".equalsIgnoreCase(qRaw)) {
            ForgeQualityDetector.clearQualityTag(held);
            src.sendFeedback(() -> Text.literal("§e[Thương Hội] Đã xóa nhãn phẩm chất trên vật phẩm."), false);
            return 1;
        }
        String norm = qRaw.trim().toLowerCase();
        if (!norm.equals("legendary") && !norm.equals("fine") && !norm.equals("standard") && !norm.equals("defect")) {
            src.sendError(Text.literal("Phẩm chất hợp lệ: legendary, fine, standard, defect, clear"));
            return 0;
        }
        ForgeQuality q = ForgeQuality.byId(norm);
        ForgeQualityDetector.applyQualityTag(held, q);
        src.sendFeedback(() -> Text.literal("§a[Thương Hội] Đã gắn phẩm chất §e" + q.displayName + " §acho vật phẩm đang cầm."), false);
        return 1;
    }
}
