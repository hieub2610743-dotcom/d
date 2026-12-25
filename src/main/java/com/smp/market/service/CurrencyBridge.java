package com.smp.market.service;

import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

import java.util.Optional;

public final class CurrencyBridge {
    public static final Identifier COPPER_ID = new Identifier("smp_currency", "copper_coin");
    public static final Identifier SILVER_ID = new Identifier("smp_currency", "silver_coin");
    public static final Identifier GOLD_ID = new Identifier("smp_currency", "gold_coin");
    public static final Identifier PLATINUM_ID = new Identifier("smp_currency", "platinum_coin");

    public static final long VAL_COPPER = 1L;
    public static final long VAL_SILVER = 10L;
    public static final long VAL_GOLD = 100L;
    public static final long VAL_PLATINUM = 1000L;

    private CurrencyBridge() {}

    public static Optional<Item> getCoinItem(Identifier id) {
        return Registries.ITEM.getOrEmpty(id).filter(item -> item != Items.AIR);
    }

    public static boolean isCurrencyModPresent() {
        return getCoinItem(COPPER_ID).isPresent()
            && getCoinItem(SILVER_ID).isPresent()
            && getCoinItem(GOLD_ID).isPresent()
            && getCoinItem(PLATINUM_ID).isPresent();
    }

    public static Item getDisplayCoinItem(int tierIndex) {
        Identifier id = switch (tierIndex) {
            case 3 -> PLATINUM_ID;
            case 2 -> GOLD_ID;
            case 1 -> SILVER_ID;
            default -> COPPER_ID;
        };
        Optional<Item> found = getCoinItem(id);
        if (found.isPresent()) {
            return found.get();
        }
        return switch (tierIndex) {
            case 3 -> Items.NETHER_STAR;
            case 2 -> Items.GOLD_NUGGET;
            case 1 -> Items.IRON_NUGGET;
            default -> Items.COPPER_INGOT;
        };
    }

    public static int[] getCoinCounts(PlayerInventory inv) {
        int copper = 0;
        int silver = 0;
        int gold = 0;
        int platinum = 0;

        Item cItem = getCoinItem(COPPER_ID).orElse(null);
        Item sItem = getCoinItem(SILVER_ID).orElse(null);
        Item gItem = getCoinItem(GOLD_ID).orElse(null);
        Item pItem = getCoinItem(PLATINUM_ID).orElse(null);

        for (int i = 0; i < inv.size(); i++) {
            ItemStack stack = inv.getStack(i);
            if (stack.isEmpty()) {
                continue;
            }
            Item item = stack.getItem();
            int count = stack.getCount();
            if (item == cItem) {
                copper += count;
            } else if (item == sItem) {
                silver += count;
            } else if (item == gItem) {
                gold += count;
            } else if (item == pItem) {
                platinum += count;
            }
        }
        return new int[]{copper, silver, gold, platinum};
    }

    public static long getTotalCopper(PlayerInventory inv) {
        int[] c = getCoinCounts(inv);
        return c[0] * VAL_COPPER + c[1] * VAL_SILVER + c[2] * VAL_GOLD + c[3] * VAL_PLATINUM;
    }

    public static boolean chargeCopper(ServerPlayerEntity player, long amount) {
        if (amount <= 0L) {
            return true;
        }
        if (!isCurrencyModPresent()) {
            return false;
        }
        PlayerInventory inv = player.getInventory();
        long total = getTotalCopper(inv);
        if (total < amount) {
            return false;
        }

        Item[] items = {
            getCoinItem(COPPER_ID).orElseThrow(),
            getCoinItem(SILVER_ID).orElseThrow(),
            getCoinItem(GOLD_ID).orElseThrow(),
            getCoinItem(PLATINUM_ID).orElseThrow()
        };
        long[] values = {VAL_COPPER, VAL_SILVER, VAL_GOLD, VAL_PLATINUM};

        long removedValue = 0L;
        for (int tier = 0; tier < 4 && removedValue < amount; tier++) {
            long needed = amount - removedValue;
            long val = values[tier];
            int maxCoinsToTake = (int) ((needed + val - 1L) / val);
            Item target = items[tier];
            int took = removeUpTo(inv, target, maxCoinsToTake);
            removedValue += took * val;
        }

        long change = removedValue - amount;
        if (change > 0L) {
            giveCopper(player, change);
        }
        inv.markDirty();
        return true;
    }

    private static int removeUpTo(PlayerInventory inv, Item target, int maxCount) {
        int remaining = maxCount;
        for (int i = 0; i < inv.size() && remaining > 0; i++) {
            ItemStack stack = inv.getStack(i);
            if (!stack.isEmpty() && stack.getItem() == target) {
                int take = Math.min(remaining, stack.getCount());
                stack.decrement(take);
                remaining -= take;
            }
        }
        return maxCount - remaining;
    }

    public static boolean giveCopper(ServerPlayerEntity player, long amount) {
        if (amount <= 0L) {
            return false;
        }
        if (!isCurrencyModPresent()) {
            return false;
        }
        Item pItem = getCoinItem(PLATINUM_ID).orElseThrow();
        Item gItem = getCoinItem(GOLD_ID).orElseThrow();
        Item sItem = getCoinItem(SILVER_ID).orElseThrow();
        Item cItem = getCoinItem(COPPER_ID).orElseThrow();

        long rem = amount;
        boolean dropped = false;
        long plat = rem / VAL_PLATINUM;
        rem %= VAL_PLATINUM;
        long gold = rem / VAL_GOLD;
        rem %= VAL_GOLD;
        long silver = rem / VAL_SILVER;
        rem %= VAL_SILVER;
        long copper = rem;

        dropped |= giveItemAmount(player, pItem, plat);
        dropped |= giveItemAmount(player, gItem, gold);
        dropped |= giveItemAmount(player, sItem, silver);
        dropped |= giveItemAmount(player, cItem, copper);
        player.getInventory().markDirty();
        return dropped;
    }

    public static boolean giveItemAmount(ServerPlayerEntity player, Item item, long amount) {
        if (amount <= 0L || item == null || item == Items.AIR) {
            return false;
        }
        boolean droppedAny = false;
        int maxStack = Math.max(1, item.getMaxCount());
        long rem = amount;
        while (rem > 0L) {
            int chunk = (int) Math.min(rem, maxStack);
            ItemStack stack = new ItemStack(item, chunk);
            boolean inserted = player.getInventory().insertStack(stack);
            if (!inserted && !stack.isEmpty()) {
                player.dropItem(stack, false);
                droppedAny = true;
            }
            rem -= chunk;
        }
        return droppedAny;
    }

    public static String formatVi(long value) {
        boolean neg = value < 0L;
        String s = Long.toString(Math.abs(value));
        StringBuilder sb = new StringBuilder();
        int len = s.length();
        for (int i = 0; i < len; i++) {
            if (i > 0 && (len - i) % 3 == 0) {
                sb.append('.');
            }
            sb.append(s.charAt(i));
        }
        return neg ? "-" + sb : sb.toString();
    }

    public static String formatDenomCompact(long copperValue) {
        if (copperValue <= 0L) {
            return "0 Đ";
        }
        long rem = copperValue;
        long p = rem / VAL_PLATINUM;
        rem %= VAL_PLATINUM;
        long g = rem / VAL_GOLD;
        rem %= VAL_GOLD;
        long s = rem / VAL_SILVER;
        rem %= VAL_SILVER;
        long c = rem;

        StringBuilder sb = new StringBuilder();
        if (p > 0) appendPart(sb, formatVi(p) + " BK");
        if (g > 0) appendPart(sb, g + " V");
        if (s > 0) appendPart(sb, s + " B");
        if (c > 0) appendPart(sb, c + " Đ");
        return sb.toString();
    }

    private static void appendPart(StringBuilder sb, String part) {
        if (sb.length() > 0) {
            sb.append(" ");
        }
        sb.append(part);
    }
}
