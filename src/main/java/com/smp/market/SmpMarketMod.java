package com.smp.market;

import com.smp.market.command.MarketCommands;
import com.smp.market.config.MarketConfig;
import com.smp.market.entity.ModEntities;
import com.smp.market.item.ModItems;
import com.smp.market.network.ModPackets;
import com.smp.market.service.MarketService;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class SmpMarketMod implements ModInitializer {
    public static final String MOD_ID = "smp_market";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        MarketConfig.load();
        ModEntities.register();
        ModItems.register();
        ModPackets.registerServerReceivers();
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
            MarketCommands.register(dispatcher)
        );
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
            MarketService.clearPlayer(handler.getPlayer().getUuid())
        );
        LOGGER.info(
            "SMP Market v1.2.0 đã sẵn sàng — Thuế bán mặc định: {}% | Whitelist Huyền thoại Garmond: {} món | Corvus: {} loài cá ({} loài T5 miễn thuế) | Elena · Tiếp Tân Hội Quán.",
            MarketConfig.get().sellTaxPercent,
            MarketConfig.get().legendaryWhitelist.size(),
            MarketConfig.get().corvusItems.size(),
            MarketConfig.get().corvusTaxExemptIds.size()
        );
    }
}
