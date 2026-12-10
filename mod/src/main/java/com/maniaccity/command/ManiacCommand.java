package com.maniaccity.command;

import com.maniaccity.ManiacCity;
import com.maniaccity.Tuning;
import com.maniaccity.api.Profession;
import com.maniaccity.data.CityData;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.library.Professions;
import com.maniaccity.registry.ModEntities;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Debug / admin commands (permission level 2):
 *   /maniac status
 *   /maniac wanted set <stars> | clear
 *   /maniac spawn <profession>
 *   /maniac reset            (wipes all evidence, cases, suspicion and pending reports)
 */
@Mod.EventBusSubscriber(modid = ManiacCity.MODID)
public final class ManiacCommand {
    private ManiacCommand() {}

    @SubscribeEvent
    public static void onRegister(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    private static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("maniac").requires(s -> s.hasPermission(2))
            .then(Commands.literal("status").executes(c -> status(c.getSource())))
            .then(Commands.literal("wanted")
                .then(Commands.literal("clear").executes(c -> setStars(c.getSource(), 0)))
                .then(Commands.literal("set").then(Commands.argument("stars", IntegerArgumentType.integer(0, 5))
                    .executes(c -> setStars(c.getSource(), IntegerArgumentType.getInteger(c, "stars"))))))
            .then(Commands.literal("spawn").then(Commands.argument("profession", StringArgumentType.word())
                .suggests((ctx, b) -> SharedSuggestionProvider.suggest(
                    Professions.REGISTRY.all().stream().map(p -> p.id().getPath()), b))
                .executes(c -> spawn(c.getSource(), StringArgumentType.getString(c, "profession")))))
            .then(Commands.literal("reset").executes(c -> reset(c.getSource()))));
    }

    private static int status(CommandSourceStack src) {
        CityData data = CityData.get(src.getServer());
        long open = data.cases.values().stream().filter(x -> !x.closed).count();
        long live = data.evidence.values().stream().filter(x -> !x.destroyed).count();
        String line = "evidence=" + live + " openCases=" + open + " pendingReports=" + data.reports.size()
            + " businesses=" + data.businesses.size();
        if (src.getEntity() instanceof ServerPlayer p) {
            line += " | you: suspicion=" + Math.round(data.suspicionOf(p.getUUID())) + " stars=" + data.stars(p.getUUID());
        }
        String out = line;
        src.sendSuccess(() -> Component.literal(out), false);
        return 1;
    }

    private static int setStars(CommandSourceStack src, int stars) {
        if (!(src.getEntity() instanceof ServerPlayer p)) return 0;
        CityData data = CityData.get(src.getServer());
        float value = stars == 0 ? 0f : Tuning.STAR_THRESHOLDS[stars - 1];
        data.setSuspicion(p.getUUID(), value);
        src.sendSuccess(() -> Component.literal("Stars: " + stars), true);
        return 1;
    }

    private static int spawn(CommandSourceStack src, String name) {
        ResourceLocation rl = ResourceLocation.tryBuild(ManiacCity.MODID, name.toLowerCase(java.util.Locale.ROOT));
        Profession prof = rl == null ? null : Professions.REGISTRY.get(rl);
        if (prof == null) {
            src.sendFailure(Component.literal("Unknown profession: " + name));
            return 0;
        }
        ServerLevel level = src.getLevel();
        CitizenEntity c = ModEntities.CITIZEN.get().create(level);
        if (c == null) return 0;
        c.moveTo(src.getPosition().x, src.getPosition().y, src.getPosition().z, 0.0F, 0.0F);
        c.finalizeSpawn(level, level.getCurrentDifficultyAt(c.blockPosition()), MobSpawnType.COMMAND, null, null);
        c.setProfession(prof);
        level.addFreshEntity(c);
        src.sendSuccess(() -> Component.literal("Spawned " + c.getBaseName() + " (" + name + ")"), true);
        return 1;
    }

    private static int reset(CommandSourceStack src) {
        CityData data = CityData.get(src.getServer());
        data.evidence.clear();
        data.cases.clear();
        data.suspicion.clear();
        data.reports.clear();
        data.setDirty();
        src.sendSuccess(() -> Component.literal("City state reset."), true);
        return 1;
    }
}
