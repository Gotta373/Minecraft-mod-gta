package com.maniaccity.api;

import com.maniaccity.ManiacCity;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public abstract class BaseDisposal implements DisposalMethod {
    private final ResourceLocation id;

    protected BaseDisposal(String path) {
        this.id = new ResourceLocation(ManiacCity.MODID, path);
    }

    @Override
    public ResourceLocation id() {
        return id;
    }

    protected static void say(ServerPlayer p, String text) {
        p.displayClientMessage(Component.literal(text), true);
    }
}
