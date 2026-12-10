package com.maniaccity.mechanic;

import com.maniaccity.api.BaseMechanic;
import com.maniaccity.data.CityData;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.util.Levels;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;

/** Legal businesses make the neighbourhood like their owner a little more every quarter day. */
public class BusinessMechanic extends BaseMechanic {
    public BusinessMechanic() {
        super("business");
    }

    @Override
    public void onServerTick(MinecraftServer server, long now) {
        if (now % 6000 != 0) return;
        CityData data = CityData.get(server);
        for (CityData.BusinessSite site : new ArrayList<>(data.businesses)) {
            if (!site.type().legal() || site.type().trustPerDay() <= 0f) continue;
            ServerLevel level = Levels.find(server, site.dim());
            if (level == null || !level.isLoaded(site.pos())) continue;
            AABB box = new AABB(site.pos()).inflate(48.0D);
            for (CitizenEntity c : level.getEntitiesOfClass(CitizenEntity.class, box, CitizenEntity::isAlive)) {
                c.addTrust(site.owner(), site.type().trustPerDay() / 4f);
            }
            // Occasional bandit raid on owned businesses when owner is nearby
            net.minecraft.server.level.ServerPlayer owner = server.getPlayerList().getPlayer(site.owner());
            if (owner != null && owner.serverLevel() == level && owner.distanceToSqr(site.pos().getX(), site.pos().getY(), site.pos().getZ()) < 90.0D * 90.0D
                && level.random.nextFloat() < 0.25F) {
                SocialMechanic.warnRaid(owner, site.pos());
                for (int i = 0; i < 2; i++) {
                    CitizenEntity b = com.maniaccity.registry.ModEntities.CITIZEN.get().create(level);
                    if (b == null) continue;
                    b.moveTo(site.pos().getX() + 3 + i * 2, site.pos().getY() + 0.1D, site.pos().getZ() + 3, 0.0F, 0.0F);
                    b.finalizeSpawn(level, level.getCurrentDifficultyAt(site.pos()), net.minecraft.world.entity.MobSpawnType.EVENT, null, null);
                    b.setProfession(com.maniaccity.library.Professions.BANDIT);
                    b.setHome(site.pos());
                    level.addFreshEntity(b);
                }
                owner.sendSystemMessage(net.minecraft.network.chat.Component.translatable("msg.maniaccity.business_raid"));
            }
        }
    }
}
