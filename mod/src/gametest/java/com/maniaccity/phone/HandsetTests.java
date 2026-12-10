package com.maniaccity.phone;

import com.maniaccity.data.PlayerData;
import com.maniaccity.library.Jobs;
import com.maniaccity.registry.ModItems;
import com.maniaccity.util.Economy;
import com.mojang.authlib.GameProfile;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.Tag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.*;
import java.util.UUID;

@GameTestHolder("maniaccity")
@PrefixGameTestTemplate(false)
public class HandsetTests {
    @GameTest(template="plot",timeoutTicks=140)
    public static void twoHandsetsOneAccount(GameTestHelper t) {
        var sl=t.getLevel(); var p=new FakePlayer(sl,new GameProfile(UUID.randomUUID(),"Caller"));
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(ModItems.PHONE_PRO.get()));
        p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(ModItems.PHONE_BUTTON.get()));
        var profile=PlayerData.get(sl.getServer()).profile(p.getUUID());
        profile.apps.add("social"); Economy.add(p,137);
        ModItems.PHONE_PRO.get().use(sl,p,InteractionHand.MAIN_HAND);
        var smart=PhoneService.snapshot(p,true,null);
        t.assertTrue(!smart.getBoolean("button") && smart.getInt("tier")==2 && smart.contains("catalog"),"smartphone opened the wrong menu");
        PhoneService.handle(p,"uninstall","social");
        t.assertTrue(!profile.apps.contains("social"),"smartphone app control disabled");
        profile.apps.add("social");
        ModItems.PHONE_BUTTON.get().use(sl,p,InteractionHand.OFF_HAND);
        var keys=PhoneService.snapshot(p,true,null); long before=Economy.balance(p);
        t.assertTrue(keys.getBoolean("button") && keys.getLong("money")==before && !keys.contains("apps") && !keys.contains("catalog")
            && keys.getList("jobs",Tag.TAG_COMPOUND).size()==Jobs.REGISTRY.all().size(),"off-hand keypad balance, menu or jobs wrong");
        PhoneService.handle(p,"uninstall","social");
        t.assertTrue(profile.apps.contains("social"),"keypad allowed an app from the other hand");
        var job=Jobs.ACCOUNTANT; String id=job.id().toString(); int pay=JobService.payFor(profile,job);
        PhoneService.handle(p,"shift",id);
        t.assertTrue(id.equals(profile.shiftJob),"selected shift did not start");
        t.runAfterDelay(job.minTicks()+1,()->{
            JobService.finish(p,id,job.maxScore());
            JobService.finish(p,id,job.maxScore());
            var after=PhoneService.snapshot(p,false,null);
            t.assertTrue(after.getLong("money")==before+pay && after.getLong("cooldown")>0 && profile.jobXp.getOrDefault(id,0)==1,
                "pay not credited exactly once or cooldown missing");
            p.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
            t.assertTrue(PhoneService.snapshot(p,false,null)==null,"removed keypad fell back to the other hand");
            PhoneService.clearPlayer(p.getUUID());
            t.succeed();
        });
    }
}
