package com.maniaccity.api;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;

/** What the player right-clicked: either an entity or a block, with the main-hand stack. */
public record DisposalContext(ServerPlayer player, ServerLevel level, ItemStack stack,
                              @Nullable Entity entity, @Nullable BlockPos block) {}
