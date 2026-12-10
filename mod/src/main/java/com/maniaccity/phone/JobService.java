package com.maniaccity.phone;

import com.maniaccity.Tuning;
import com.maniaccity.data.PlayerData;
import com.maniaccity.library.Jobs;
import com.maniaccity.net.Net;
import com.maniaccity.util.Economy;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** Starts and settles a work shift (a mini-game played on the client, validated here). */
public final class JobService {
    private JobService() {}

    public static int level(PlayerData.Profile pr, Jobs.Job job) {
        return pr.jobXp.getOrDefault(job.id().toString(), 0) / Tuning.SHIFTS_PER_LEVEL;
    }

    public static int payFor(PlayerData.Profile pr, Jobs.Job job) {
        return (int) Math.round(job.pay() * (1.0 + 0.2 * Math.min(10, level(pr, job))));
    }

    private static Jobs.Job find(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl == null ? null : Jobs.REGISTRY.get(rl);
    }

    public static void start(ServerPlayer p, String jobId) {
        if (CityJobs.handles(jobId)) { CityJobs.start(p, jobId); return; }
        if (CityJobs.active(p)) { CityJobs.status(p); return; }
        Jobs.Job job = find(jobId);
        if (job == null) return;
        PlayerData pd = PlayerData.get(p.server);
        PlayerData.Profile pr = pd.profile(p.getUUID());
        long now = p.level().getGameTime();
        long wait = pr.lastShift > 0L ? pr.lastShift + Tuning.SHIFT_COOLDOWN_TICKS - now : 0L;
        if (wait > 0) {
            p.displayClientMessage(Component.translatable("msg.maniaccity.shift_wait", wait / 20 + 1), true);
            return;
        }
        pr.shiftJob = job.id().toString();
        pr.shiftStart = now;
        CompoundTag t = new CompoundTag();
        t.putString("job", pr.shiftJob);
        t.putString("game", job.game());
        t.putInt("max", job.maxScore());
        t.putInt("seed", p.getRandom().nextInt());
        Net.send(p, "game", t);
    }

    public static void finish(ServerPlayer p, String jobId, int score) {
        PlayerData pd = PlayerData.get(p.server);
        PlayerData.Profile pr = pd.profile(p.getUUID());
        Jobs.Job job = find(jobId);
        if (job == null || pr.shiftJob == null || !pr.shiftJob.equals(jobId)) return;
        long now = p.level().getGameTime();
        pr.shiftJob = null;
        if (now - pr.shiftStart < job.minTicks()) {
            p.displayClientMessage(Component.translatable("msg.maniaccity.shift_cheat"), true);
            return;
        }
        int s = Math.max(0, Math.min(job.maxScore(), score));
        pr.lastShift = now;
        int pay = (int) Math.round(payFor(pr, job) * (s / (double) job.maxScore()));
        if (s * 2 >= job.maxScore()) {
            com.maniaccity.civic.Civic.help(p, com.maniaccity.civic.Civic.MIDDLE, 0.5F, 1.5F);
            int before = level(pr, job);
            pr.jobXp.merge(job.id().toString(), 1, Integer::sum);
            if (level(pr, job) > before) p.sendSystemMessage(Component.translatable("msg.maniaccity.job_levelup",
                Component.translatable(job.translationKey()), level(pr, job)));
        }
        pd.setDirty();
        if (pay > 0) Economy.addIncome(p, pay);
        p.sendSystemMessage(Component.translatable("msg.maniaccity.shift_done", Component.translatable(job.translationKey()), s, job.maxScore(), pay));
        PhoneService.send(p);
    }
}
