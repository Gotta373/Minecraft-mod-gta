package com.maniaccity.phone;

import com.maniaccity.TestVisitor;
import com.maniaccity.car.Cars;
import com.maniaccity.data.CityData;
import com.maniaccity.data.CityInfo;
import com.maniaccity.data.HighwayData;
import com.maniaccity.data.PlayerData;
import com.maniaccity.entity.CarEntity;
import com.maniaccity.garage.GarageService;
import com.maniaccity.mechanic.PropertyMechanic;
import com.maniaccity.mechanic.SocialMechanic;
import com.maniaccity.registry.ModBlocks;
import com.maniaccity.registry.ModEntities;
import com.maniaccity.registry.ModItems;
import com.maniaccity.util.Economy;
import com.maniaccity.world.Canvas;
import com.maniaccity.world.CityBuilder;
import com.maniaccity.world.CityLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("maniaccity")
@PrefixGameTestTemplate(false)
public class CityLife156Tests {
    private static final String JOB = "maniaccity:fuel_hauler";

    @GameTest(template="plot", batch="hauling156", timeoutTicks=220)
    public static void assignedTankerReturnsForPay(GameTestHelper t) {
        var level = t.getLevel();
        var base = t.absolutePos(new BlockPos(6, 20, 6));
        var stop = base.east(150);
        // The visitor does not create the player chunk tickets a real driver brings to the station.
        var chunks = java.util.stream.Stream.of(stop, stop.east(3), stop.south(4)).map(ChunkPos::new).distinct().toList();
        var forced = chunks.stream().filter(c -> level.setChunkForced(c.x, c.z, true)).toList();
        t.startSequence().thenWaitUntil(() -> t.assertTrue(level.isPositionEntityTicking(stop)
            && level.isPositionEntityTicking(stop.south(4)), "destination is not tracking parked vehicles"))
            .thenExecute(() -> {
                try { driveContract(t, base, stop); }
                finally { for (var c : forced) level.setChunkForced(c.x, c.z, false); }
            }).thenSucceed();
    }

    private static void driveContract(GameTestHelper t, BlockPos base, BlockPos stop) {
        var level = t.getLevel();
        var town = new CityInfo("minecraft:overworld", 0, 0, base.getY(), 156);
        var g = CityLayout.of(town).garage();
        town = new CityInfo(town.dim(), base.getX()-g[0]-4, base.getZ()-g[1]-15, base.getY(), town.seed());
        var cities = CityData.get(level.getServer()).cities;
        var roads = HighwayData.get(level.getServer()).roads;
        var road = new HighwayData.Highway();
        road.dim = town.dim(); road.ax = town.ox(); road.az = town.oz(); road.bx = road.ax+550; road.bz=road.az;
        road.stops.put(1, stop);
        var p = new TestVisitor(level, "Hauler", base);
        var data = PlayerData.get(level.getServer());
        float oldStock = data.fuelStock;
        cities.add(0, town);
        try {
            var clip = new BoundingBox(base.getX()-4, base.getY()-1, base.getZ()-2,
                base.getX()+4, base.getY()+4, base.getZ()+2);
            var canvas = new Canvas(level, clip, town);
            CityBuilder.fuelStation(canvas); canvas.flush();
            t.assertTrue(CityJobs.start(p, JOB) == 0, "issued a waybill for another pump at the same station");
            roads.add(road);
            data.fuelStock = 0;
            long before = Economy.balance(p);
            t.assertTrue(CityJobs.start(p, JOB) == 1, "no highway waybill");
            var car = level.getEntitiesOfClass(CarEntity.class, new AABB(base).inflate(22),
                c -> c.isShiftLoan() && p.getUUID().equals(c.getOwner())).get(0);
            float diesel = car.getFuel();
            car.setEngine(true);
            pump(level, p, base.west());
            t.assertTrue(car.getCisternFuel() == 0, "loaded with engine running");
            car.setEngine(false);
            pump(level, p, base.west());
            t.assertTrue(car.getCisternFuel() == 1000 && car.getFuel() == diesel, "load or engine tank incorrect");
            p.stand(stop);
            var dispenser = stop.east(3);
            level.setBlockAndUpdate(dispenser, ModBlocks.FUEL_PUMP.get().defaultBlockState());
            var decoy = ModEntities.CAR.get().create(level);
            decoy.setModel(Cars.byId(Cars.FUEL_TANKER)); decoy.setOwner(p.getUUID()); park(decoy, stop);
            decoy.addCisternFuel(1000); level.addFreshEntity(decoy);
            pump(level, p, dispenser);
            t.assertTrue(decoy.getCisternFuel() == 1000 && car.getCisternFuel() == 1000 && data.fuelStock == 0,
                "accepted a substitute tanker");
            decoy.discard();
            park(car, stop);
            t.assertTrue(level.getEntity(car.getUUID()) == car, "assigned truck not tracked at destination");
            level.removeBlock(dispenser, false);
            t.assertTrue(CityJobs.check(p) == 0 && car.getCisternFuel() == 1000, "unloaded without a pump");
            level.setBlockAndUpdate(dispenser, ModBlocks.FUEL_PUMP.get().defaultBlockState());
            pump(level, p, dispenser);
            t.assertTrue(car.getCisternFuel() == 0 && data.fuelStock == 1000 && Economy.balance(p) == before,
                "invalid delivery: cargo=" + car.getCisternFuel() + ", stock=" + data.fuelStock
                + ", balance delta=" + (Economy.balance(p)-before) + ", HUD=" + p.prompts.get("job_target"));
            p.stand(base);
            t.assertTrue(CityJobs.check(p) == 0, "closed the contract without returning the truck");
            park(car, base); pump(level, p, base.west());
            t.assertTrue(car.isRemoved() && !CityJobs.active(p) && Economy.balance(p) == before+605,
                "wrong settlement for a 300-block round trip");
            t.assertTrue(CityJobs.check(p) == 0 && Economy.balance(p) == before+605, "paid twice");
        } finally {
            if (CityJobs.active(p)) CityJobs.cancel(p);
            cities.remove(town); roads.remove(road); data.fuelStock = oldStock;
        }
    }

    private static void pump(ServerLevel level, TestVisitor p, BlockPos pos) {
        var state = level.getBlockState(pos);
        state.use(level, p, InteractionHand.MAIN_HAND, p.click(pos).getHitVec());
    }

    private static void park(CarEntity car, BlockPos at) {
        car.moveTo(at.getX()+.5, at.getY(), at.getZ()+4.5, 90, 0);
    }

    @GameTest(template="plot", batch="sms156")
    public static void expiredWitnessDealDoesNotDebit(GameTestHelper t) {
        var sl=t.getLevel(); var at=t.absolutePos(new BlockPos(5, 5, 5));
        var p=new TestVisitor(sl, "Reader", at);
        var pd=PlayerData.get(sl.getServer()); var pr=pd.profile(p.getUUID());
        var witness=ModEntities.CITIZEN.get().create(sl);
        witness.moveTo(at,0,0); sl.addFreshEntity(witness);
        var c=new PlayerData.Contact(witness.getUUID(), "Alex", witness.getProfession().translationKey());
        pr.contacts.put(c.citizen,c);
        String tower=Coverage.key("minecraft:overworld",at)+"#2";
        pd.towers.add(tower);
        try {
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.PHONE_PRO.get()));
            PhoneService.open(p,InteractionHand.MAIN_HAND);
            Economy.add(p,400);
            SocialMechanic.tryWitnessBlackmail(sl,p,witness,15,sl.getGameTime()+100);
            t.assertTrue(c.unread && "blackmail".equals(c.offerKind), "no incoming witness offer");
            long money=Economy.balance(p);
            PhoneService.handle(p,"msg",c.citizen+"|offer_yes");
            t.assertTrue(Economy.balance(p)==money && c.offerKind.isEmpty() && !c.unread
                && c.thread.get(c.thread.size()-1).key().equals("sms.maniaccity.reply.blackmail_over"),
                "stale offer still actionable or debit taken");
        } finally { witness.discard(); pd.towers.remove(tower); PhoneService.clearPlayer(p.getUUID()); }
        t.succeed();
    }

    @GameTest(template="plot", batch="home156")
    public static void furnishingAndCleaningChangeRent(GameTestHelper t) {
        var level = t.getLevel();
        var sign = t.absolutePos(new BlockPos(6, 20, 6));
        var room = sign.east(2);
        var bare = PropertyMechanic.inspect(level, sign);
        level.setBlockAndUpdate(room, Blocks.BOOKSHELF.defaultBlockState());
        level.setBlockAndUpdate(room.above(), Blocks.LANTERN.defaultBlockState());
        var furnished = PropertyMechanic.inspect(level, sign);
        t.assertTrue(furnished.rent() > bare.rent(), "furniture and lighting did not raise rent");
        level.setBlockAndUpdate(room.north(), Blocks.COBWEB.defaultBlockState());
        var dirty = PropertyMechanic.inspect(level, sign);
        t.assertTrue(dirty.rent() < furnished.rent() && dirty.statusKey().equals("dirty"), "mess ignored");
        level.removeBlock(room.north(), false);
        t.assertTrue(PropertyMechanic.inspect(level, sign).rent() == furnished.rent(), "cleaning did not restore rent");
        t.succeed();
    }

    @GameTest(template="plot", batch="garage156")
    public static void garageChangesPaintAndRegistration(GameTestHelper t) {
        var level = t.getLevel();
        var desk = t.absolutePos(new BlockPos(8, 20, 8));
        level.setBlockAndUpdate(desk, ModBlocks.GARAGE_BAY.get().defaultBlockState());
        var p = new TestVisitor(level, "Driver", desk.west());
        var car = ModEntities.CAR.get().create(level);
        car.setModel(Cars.byId(Cars.FUEL_TANKER)); park(car, desk); level.addFreshEntity(car);
        try {
            Economy.add(p, 5000);
            int color = car.bodyRgb();
            var oldPlate = car.plate(); var oldVin = car.vin();
            var act = new CompoundTag();
            act.putString("a", "repaint"); GarageService.handle(p, act);
            t.assertTrue(car.bodyRgb() != color, "paint unchanged");
            act.putString("a", "replate"); GarageService.handle(p, act);
            var copy = ModEntities.CAR.get().create(level);
            copy.load(car.saveWithoutId(new CompoundTag()));
            t.assertTrue(p.getUUID().equals(copy.getOwner()) && !copy.plate().equals(oldPlate) && !copy.vin().equals(oldVin)
                && copy.plate().equals(car.plate()) && copy.vin().equals(car.vin()) && copy.bodyRgb() == car.bodyRgb(),
                "new registration or paint lost on reload");
        } finally { car.discard(); }
        t.succeed();
    }
}
