package com.maniaccity.util;

import com.maniaccity.data.PlayerData;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Balances in the phone bank account; physical notes go through the same deposit path. */
public final class Economy {
    private Economy() {}

    public static long balance(ServerPlayer p) {
        return PlayerData.get(p.server).profile(p.getUUID()).money;
    }

    public static String display(long dollars,int cents){
        return "$"+dollars+(cents==0?"":"."+(cents<10?"0":"")+cents);
    }
    public static void writeBalance(ServerPlayer p,net.minecraft.nbt.CompoundTag tag){
        var a=PlayerData.get(p.server).profile(p.getUUID());tag.putLong("money",a.money);tag.putInt("cents",a.cents);
    }
    public static String display(net.minecraft.nbt.CompoundTag tag){return display(tag.getLong("money"),tag.getInt("cents"));}
    public static void depositCents(ServerPlayer p,int cents){
        if(cents<=0)return;
        var data=PlayerData.get(p.server);var account=data.profile(p.getUUID());
        long total=(long)account.cents+cents;
        account.money+=total/100;account.cents=(int)(total%100);data.setDirty();
    }

    public static boolean has(ServerPlayer p, long amount) {
        return balance(p) >= amount;
    }

    public static void add(ServerPlayer p, long amount) {
        PlayerData d = PlayerData.get(p.server);
        d.profile(p.getUUID()).money += amount;
        d.setDirty();
        p.displayClientMessage(Component.translatable("msg.maniaccity.money_plus", amount), true);
    }

    /** Honest income: paid out and declared for tax. */
    public static void addIncome(ServerPlayer p, long amount) {
        add(p, amount);
        PlayerData d = PlayerData.get(p.server);
        d.profile(p.getUUID()).taxable += amount;
        d.setDirty();
    }

    public static long dirty(ServerPlayer p) {
        return PlayerData.get(p.server).profile(p.getUUID()).dirty;
    }

    /** Crime proceeds. */
    public static void addDirty(ServerPlayer p, long amount) {
        PlayerData d = PlayerData.get(p.server);
        d.profile(p.getUUID()).dirty += amount;
        d.setDirty();
        p.displayClientMessage(Component.translatable("msg.maniaccity.dirty_plus", amount), true);
    }

    public static boolean takeDirty(ServerPlayer p, long amount) {
        PlayerData d = PlayerData.get(p.server);
        PlayerData.Profile pr = d.profile(p.getUUID());
        if (pr.dirty < amount) return false;
        pr.dirty -= amount;
        d.setDirty();
        return true;
    }

    /** Charges the player; returns false (and charges nothing) when they cannot afford it. */
    public static boolean take(ServerPlayer p, long amount) {
        PlayerData d = PlayerData.get(p.server);
        PlayerData.Profile pr = d.profile(p.getUUID());
        if (pr.money < amount) {
            p.displayClientMessage(Component.translatable("msg.maniaccity.no_money", amount), true);
            return false;
        }
        pr.money -= amount;
        d.setDirty();
        return true;
    }

    /** Takes up to {@code amount}, e.g. a hospital bill. Returns what was actually taken. */
    public static long takeUpTo(ServerPlayer p, long amount) {
        PlayerData d = PlayerData.get(p.server);
        PlayerData.Profile pr = d.profile(p.getUUID());
        long taken = Math.min(pr.money, amount);
        pr.money -= taken;
        d.setDirty();
        return taken;
    }
}
