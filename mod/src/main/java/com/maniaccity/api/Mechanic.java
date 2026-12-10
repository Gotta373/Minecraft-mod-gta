package com.maniaccity.api;

import net.minecraft.server.MinecraftServer;

/**
 * A self-contained gameplay system. Put @SubscribeEvent methods on the implementation
 * (it is registered on the Forge event bus automatically) and/or override onServerTick.
 */
public interface Mechanic extends Identified {
    default void onServerTick(MinecraftServer server, long gameTime) {}
}
