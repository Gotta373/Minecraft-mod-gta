package com.maniaccity.client;

import com.maniaccity.entity.Skins;
import com.maniaccity.market.MarketTrader;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.resources.ResourceLocation;

public final class MarketTraderRenderer extends HumanoidMobRenderer<MarketTrader,HumanoidModel<MarketTrader>> {
    public MarketTraderRenderer(EntityRendererProvider.Context ctx){super(ctx,new HumanoidModel<>(ctx.bakeLayer(ModelLayers.PLAYER)),.45f);}
    @Override public ResourceLocation getTextureLocation(MarketTrader t){
        int i=t.trade().ordinal();return new ResourceLocation("maniaccity","textures/entity/npc/"+Skins.name(Skins.index(i%3,Skins.BANDIT,i))+".png");
    }
}
