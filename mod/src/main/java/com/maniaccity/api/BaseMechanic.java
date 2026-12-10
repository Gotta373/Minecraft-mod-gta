package com.maniaccity.api;

import com.maniaccity.ManiacCity;
import net.minecraft.resources.ResourceLocation;

public abstract class BaseMechanic implements Mechanic {
    private final ResourceLocation id;

    protected BaseMechanic(String path) {
        this.id = new ResourceLocation(ManiacCity.MODID, path);
    }

    @Override
    public ResourceLocation id() {
        return id;
    }
}
