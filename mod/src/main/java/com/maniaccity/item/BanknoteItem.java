package com.maniaccity.item;

import net.minecraft.world.item.*;
import net.minecraft.world.entity.player.Player;
import java.util.UUID;

/** Same item, name and denomination for both printings. An unsigned old $5 note is still valid. */
public final class BanknoteItem extends Item {
    public final int cents;
    public BanknoteItem(Properties props,int cents){super(props);this.cents=cents;}
    private static long series(UUID seller){return seller.getLeastSignificantBits() & Long.MAX_VALUE;}
    public static boolean suspect(ItemStack s){return s.getItem() instanceof BanknoteItem && s.hasTag() && s.getTag().getLong("Series")<0;}
    public static boolean issuedBy(ItemStack s,UUID seller){return suspect(s)&&(s.getTag().getLong("Series")&Long.MAX_VALUE)==series(seller);}
    public static ItemStack print(Item item,int n,UUID seller,boolean bad){
        var s=new ItemStack(item,n);s.getOrCreateTag().putLong("Series",bad?series(seller)|Long.MIN_VALUE:0L);return s;
    }
    public static void give(Player p,ItemStack s){if(!p.getInventory().add(s)&&!s.isEmpty())p.drop(s,false);}
}
