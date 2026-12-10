package com.maniaccity.command;

import com.maniaccity.ManiacCity;
import com.maniaccity.Tuning;
import com.maniaccity.data.CityData;
import com.maniaccity.data.CityInfo;
import com.maniaccity.data.GrowthData;
import com.maniaccity.mechanic.Government;
import com.maniaccity.mechanic.GrowthMechanic;
import com.maniaccity.util.Economy;
import com.maniaccity.world.CityProfile;
import com.maniaccity.world.PlotBuilder;
import com.maniaccity.civic.Civic;
import com.maniaccity.civic.CivicData;
import com.maniaccity.civic.CivicService;
import com.maniaccity.civic.Elections;
import com.maniaccity.civic.Rules;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;

/**
 * /city: status for everyone; the ruler or an operator governs: tax, embezzle, resign, map (opens the visual construction
 * editor); /city civic opens the town hall window (operators: election, set).
 */
@Mod.EventBusSubscriber(modid = ManiacCity.MODID)
public final class CityCommand {
    private CityCommand() {}

    private static final List<String> STATS = List.of("respect", "poor", "middle", "rich", "health", "roads", "housing", "order", "economy",
        "unrest", "corruption", "approval", "ghetto", "liquidity");

    @SubscribeEvent
    public static void onRegister(RegisterCommandsEvent event) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("city")
            .executes(c -> status(c.getSource()))
            .then(Commands.literal("status").executes(c -> status(c.getSource())))
            .then(Commands.literal("mug")
                .then(Commands.literal("pay").executes(c -> mug(c.getSource(), true)))
                .then(Commands.literal("refuse").executes(c -> mug(c.getSource(), false))))
            .then(Commands.literal("map").executes(c -> openMap(c.getSource())))
            .then(Commands.literal("tax").then(Commands.argument("percent", IntegerArgumentType.integer(0, 40))
                .executes(c -> tax(c.getSource(), IntegerArgumentType.getInteger(c, "percent")))))
            .then(Commands.literal("embezzle")
                .then(Commands.argument("amount", LongArgumentType.longArg(1))
                    .executes(c -> embezzle(c.getSource(), LongArgumentType.getLong(c, "amount")))))
            .then(Commands.literal("resign").executes(c -> resign(c.getSource())))
            .then(Commands.literal("civic")
                .executes(c -> civicOpen(c.getSource()))
                .then(Commands.literal("status").executes(c -> civicStatus(c.getSource())))
                .then(Commands.literal("election").requires(src -> src.hasPermission(2))
                    .then(Commands.argument("what", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(List.of("start", "vote", "end"), b))
                        .executes(c -> civicElection(c.getSource(), StringArgumentType.getString(c, "what")))))
                .then(Commands.literal("set").requires(src -> src.hasPermission(2))
                    .then(Commands.argument("stat", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(STATS, b))
                        .then(Commands.argument("value", FloatArgumentType.floatArg(0.0F, 100.0F))
                            .executes(c -> civicSet(c.getSource(), StringArgumentType.getString(c, "stat"), FloatArgumentType.getFloat(c, "value")))))));
        event.getDispatcher().register(root);
    }

    private record Ctx(ServerPlayer p, ServerLevel level, CityInfo info, GrowthData gd, GrowthData.Growth g) {}

    private static Ctx ctx(CommandSourceStack src) {
        if (!(src.getEntity() instanceof ServerPlayer p)) return null;
        ServerLevel level = p.serverLevel();
        CityInfo info = Government.cityAt(level, p.position(), 300.0D);
        if (info == null) {
            p.sendSystemMessage(Component.translatable("msg.maniaccity.city_none"));
            return null;
        }
        GrowthData gd = GrowthData.get(p.server);
        return new Ctx(p, level, info, gd, gd.of(info));
    }

    private static Ctx govern(CommandSourceStack src) {
        Ctx c = ctx(src);
        if (c == null) return null;
        if (!Government.canGovern(c.g, c.p)) {
            c.p.sendSystemMessage(Component.translatable("msg.maniaccity.city_notruler"));
            return null;
        }
        return c;
    }

    private static int mug(CommandSourceStack src, boolean pay) {
        if (!(src.getEntity() instanceof ServerPlayer sp)) return 0;
        return com.maniaccity.entity.goal.RobGoal.respond(sp, pay) ? 1 : 0;
    }

    private static int status(CommandSourceStack src) {
        Ctx c = ctx(src);
        if (c == null) return 0;
        Government.status(c.p, c.info, c.g, CityProfile.of(c.info));
        c.p.sendSystemMessage(Component.translatable(CityProfile.of(c.info).skyline
            ? "msg.maniaccity.city_skyline_yes" : "msg.maniaccity.city_skyline_no"));
        return 1;
    }

    private static int tax(CommandSourceStack src, int percent) {
        Ctx c = govern(src);
        if (c == null) return 0;
        CivicData.City cv = Civic.city(c.p.server, c.info);
        for (int i = 0; i < 3; i++) cv.taxClass[i] = Math.min(i == 0 ? 30 : 40, percent);
        c.g.tax = Rules.avgTax(cv);
        CivicData.get(c.p.server).setDirty();
        c.gd.setDirty();
        c.p.sendSystemMessage(Component.translatable("msg.maniaccity.city_tax", percent));
        return 1;
    }

    private static int openMap(CommandSourceStack src) {
        Ctx c = govern(src);
        if (c == null) return 0;
        CivicService.openPlanner(c.p);
        return 1;
    }

    private static int embezzle(CommandSourceStack src, long amount) {
        Ctx c = govern(src);
        if (c == null) return 0;
        if (!Government.isRuler(c.g, c.p)) {
            c.p.sendSystemMessage(Component.translatable("msg.maniaccity.city_notruler"));
            return 0;
        }
        if (amount > c.g.treasury) {
            c.p.sendSystemMessage(Component.translatable("msg.maniaccity.city_nomoney", amount));
            return 0;
        }
        c.g.treasury -= amount;
        Economy.addDirty(c.p, amount);
        CityData.get(c.p.server).addSuspicion(c.p.getUUID(), amount / 100.0F);
        CivicData.City cv = Civic.city(c.p.server, c.info);
        cv.corruption = Math.min(100.0F, cv.corruption + amount / 250.0F);
        CivicData.get(c.p.server).setDirty();
        c.gd.setDirty();
        c.p.sendSystemMessage(Component.translatable("msg.maniaccity.city_embezzled", amount));
        return 1;
    }

    private static int resign(CommandSourceStack src) {
        Ctx c = ctx(src);
        if (c == null) return 0;
        if (!Government.isRuler(c.g, c.p)) {
            c.p.sendSystemMessage(Component.translatable("msg.maniaccity.city_notruler"));
            return 0;
        }
        Government.resign(c.p, c.level, c.gd, c.g);
        return 1;
    }

    // ---------------------------------------------------------------- civic life

    private static int civicOpen(CommandSourceStack src) {
        Ctx c = ctx(src);
        if (c == null) return 0;
        CivicService.open(c.p, "");
        return 1;
    }

    private static int civicStatus(CommandSourceStack src) {
        Ctx c = ctx(src);
        if (c == null) return 0;
        CivicData.City cv = Civic.city(c.p.server, c.info);
        CivicData.Person pe = Civic.person(c.p.server, c.p.getUUID());
        c.p.sendSystemMessage(Component.translatable("civic.cmd.city", Civic.cityName(c.info), Math.round(cv.health), Math.round(cv.roads), Math.round(cv.housing),
            Math.round(cv.order), Math.round(cv.economy), Math.round(cv.unrest), Math.round(cv.corruption), Math.round(cv.approval), Math.round(cv.ghetto)));
        c.p.sendSystemMessage(Component.translatable("civic.cmd.classes", Math.round(cv.poor * 100), Math.round(cv.middle * 100), Math.round(cv.rich * 100),
            Math.round(cv.liquidity), cv.election.phase, cv.nextElection + 1));
        c.p.sendSystemMessage(Component.translatable("civic.cmd.me", pe.city.isEmpty() ? "-" : pe.city.equals(Civic.key(c.info)) ? Civic.cityName(c.info) : "?",
            Math.round(pe.respect), Math.round(pe.rep[0]), Math.round(pe.rep[1]), Math.round(pe.rep[2]), Math.round(Civic.popularity(cv, pe))));
        return 1;
    }

    private static int civicElection(CommandSourceStack src, String what) {
        Ctx c = ctx(src);
        if (c == null) return 0;
        Elections.force(c.p.server, c.level, c.info, what);
        c.p.sendSystemMessage(Component.translatable("civic.cmd.done"));
        return 1;
    }

    private static int civicSet(CommandSourceStack src, String stat, float v) {
        Ctx c = ctx(src);
        if (c == null) return 0;
        CivicData.City cv = Civic.city(c.p.server, c.info);
        CivicData.Person pe = Civic.person(c.p.server, c.p.getUUID());
        switch (stat) {
            case "respect" -> pe.respect = v;
            case "poor" -> pe.rep[0] = v;
            case "middle" -> pe.rep[1] = v;
            case "rich" -> pe.rep[2] = v;
            case "health" -> cv.health = v;
            case "roads" -> cv.roads = v;
            case "housing" -> cv.housing = v;
            case "order" -> cv.order = v;
            case "economy" -> cv.economy = v;
            case "unrest" -> cv.unrest = v;
            case "corruption" -> cv.corruption = v;
            case "approval" -> cv.approval = v;
            case "ghetto" -> cv.ghetto = v;
            case "liquidity" -> cv.liquidity = v;
            default -> {
                c.p.sendSystemMessage(Component.translatable("msg.maniaccity.city_badarg"));
                return 0;
            }
        }
        CivicData.get(c.p.server).setDirty();
        c.p.sendSystemMessage(Component.translatable("civic.cmd.done"));
        return 1;
    }
}
