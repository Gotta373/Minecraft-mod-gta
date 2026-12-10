package com.maniaccity.data;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;

import javax.annotation.Nullable;
import java.util.UUID;

/** A court case against an arrested player or citizen. */
public class Trial {
    public static final int PENDING = 0, HEARING = 1, DONE = 2;
    public static final int LAWYER_NONE = 0, LAWYER_PUBLIC = 1, LAWYER_PRIVATE = 2;
    public static final int PLEA_NONE = 0, PLEA_GUILTY = 1, PLEA_NOT_GUILTY = 2;

    public UUID defendant;
    public boolean isPlayer;
    public String name = "";
    /** Citizen only: used to put an acquitted citizen back into town. */
    public String professionId = "maniaccity:civilian";
    @Nullable public BlockPos home;
    @Nullable public CityInfo forceCity;
    public boolean maniac;

    /** Suspicion at the moment of arrest: how strong the case against them is. */
    public float strength;
    public int city = -1;
    public long due;
    public int stage = PENDING;
    public int lawyer = LAWYER_NONE;
    public int plea = PLEA_NONE;
    public boolean bribed;
    public boolean bribeFailed;
    public boolean startRequested;

    public int step;
    public long nextStepAt;
    public boolean guilty;
    public long sentence;

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putUUID("Defendant", defendant);
        t.putBoolean("IsPlayer", isPlayer);
        t.putString("Name", name);
        t.putString("Profession", professionId);
        if (home != null) t.put("Home", NbtUtils.writeBlockPos(home));
        if (forceCity != null) t.put("ForceCity",forceCity.save());
        t.putBoolean("Maniac", maniac);
        t.putFloat("Strength", strength);
        t.putInt("City", city);
        t.putLong("Due", due);
        t.putInt("Stage", stage);
        t.putInt("Lawyer", lawyer);
        t.putInt("Plea", plea);
        t.putBoolean("Bribed", bribed);
        t.putBoolean("BribeFailed", bribeFailed);
        t.putBoolean("StartRequested", startRequested);
        t.putInt("Step", step);
        t.putLong("NextStepAt", nextStepAt);
        t.putBoolean("Guilty", guilty);
        t.putLong("Sentence", sentence);
        return t;
    }

    public static Trial load(CompoundTag t) {
        Trial tr = new Trial(t.getUUID("Defendant"));
        tr.isPlayer = t.getBoolean("IsPlayer");
        tr.name = t.getString("Name");
        tr.professionId = t.getString("Profession");
        tr.home = t.contains("Home") ? NbtUtils.readBlockPos(t.getCompound("Home")) : null;
        if (t.contains("ForceCity")) tr.forceCity = CityInfo.load(t.getCompound("ForceCity"));
        tr.maniac = t.getBoolean("Maniac");
        tr.strength = t.getFloat("Strength");
        tr.city = t.getInt("City");
        tr.due = t.getLong("Due");
        tr.stage = t.getInt("Stage");
        tr.lawyer = t.getInt("Lawyer");
        tr.plea = t.getInt("Plea");
        tr.bribed = t.getBoolean("Bribed");
        tr.bribeFailed = t.getBoolean("BribeFailed");
        tr.startRequested = t.getBoolean("StartRequested");
        tr.step = t.getInt("Step");
        tr.nextStepAt = t.getLong("NextStepAt");
        tr.guilty = t.getBoolean("Guilty");
        tr.sentence = t.getLong("Sentence");
        return tr;
    }

    public Trial(UUID defendant) {
        this.defendant = defendant;
    }
}
