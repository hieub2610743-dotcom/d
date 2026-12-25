package com.smp.market.client;

import com.smp.market.entity.ModEntities;
import com.smp.market.entity.client.MarketNpcRenderer;
import com.smp.market.model.DialogueSnapshot;
import com.smp.market.model.MarketSnapshot;
import com.smp.market.network.ModPackets;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

@Environment(EnvType.CLIENT)
public class SmpMarketClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        EntityRendererRegistry.register(ModEntities.MALAKOR_NPC, MarketNpcRenderer::new);
        EntityRendererRegistry.register(ModEntities.GARMOND_NPC, MarketNpcRenderer::new);
        EntityRendererRegistry.register(ModEntities.MARGARET_NPC, MarketNpcRenderer::new);
        EntityRendererRegistry.register(ModEntities.CORVUS_NPC, MarketNpcRenderer::new);
        EntityRendererRegistry.register(ModEntities.ELENA_NPC, ctx -> new MarketNpcRenderer(ctx, true));

        ClientPlayNetworking.registerGlobalReceiver(ModPackets.OPEN_MARKET, (client, handler, buf, responseSender) -> {
            MarketSnapshot snap = ModPackets.readSnapshot(buf);
            client.execute(() -> client.setScreen(new MarketScreen(snap)));
        });

        ClientPlayNetworking.registerGlobalReceiver(ModPackets.REFRESH_MARKET, (client, handler, buf, responseSender) -> {
            MarketSnapshot snap = ModPackets.readSnapshot(buf);
            client.execute(() -> {
                if (client.currentScreen instanceof MarketScreen screen) {
                    screen.applySnapshot(snap);
                }
            });
        });

        ClientPlayNetworking.registerGlobalReceiver(ModPackets.OPEN_DIALOGUE, (client, handler, buf, responseSender) -> {
            DialogueSnapshot snap = ModPackets.readDialogueSnapshot(buf);
            client.execute(() -> client.setScreen(new ReceptionistScreen(snap)));
        });
    }
}
