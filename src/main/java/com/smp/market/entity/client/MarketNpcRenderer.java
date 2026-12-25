package com.smp.market.entity.client;

import com.smp.market.entity.MarketNpcEntity;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.entity.BipedEntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.util.Identifier;

@Environment(EnvType.CLIENT)
public class MarketNpcRenderer extends BipedEntityRenderer<MarketNpcEntity, PlayerEntityModel<MarketNpcEntity>> {
    public MarketNpcRenderer(EntityRendererFactory.Context ctx) {
        this(ctx, false);
    }

    public MarketNpcRenderer(EntityRendererFactory.Context ctx, boolean slim) {
        super(
            ctx,
            new PlayerEntityModel<>(ctx.getPart(slim ? EntityModelLayers.PLAYER_SLIM : EntityModelLayers.PLAYER), slim),
            0.5f
        );
    }

    @Override
    public Identifier getTexture(MarketNpcEntity entity) {
        return entity.getRole().skinTexture;
    }
}
