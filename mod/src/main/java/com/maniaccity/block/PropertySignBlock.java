package com.maniaccity.block;

import com.maniaccity.Tuning;
import com.maniaccity.data.CityData;
import com.maniaccity.data.CityInfo;
import com.maniaccity.data.PlayerData;
import com.maniaccity.entity.CitizenEntity;
import com.maniaccity.util.Economy;
import com.maniaccity.util.Levels;
import com.maniaccity.world.CityLayout;
import com.maniaccity.world.Skyscrapers;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;

/**
 * "For sale" sign in front of every house. Right click buys the house (the tenants move out, your respawn point
 * becomes the house bed), Shift + right click on your own house sells it back.
 */
public class PropertySignBlock extends Block {
    private static final VoxelShape SHAPE = Block.box(1.0D, 0.0D, 6.0D, 15.0D, 15.0D, 10.0D);

    public PropertySignBlock() {
        super(BlockBehaviour.Properties.of().strength(1.5F, 3.0F).sound(SoundType.WOOD).noOcclusion());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    public static int priceAt(BlockPos pos) {
        return Tuning.HOUSE_PRICE_MIN + Math.floorMod(pos.getX() * 31 + pos.getZ() * 17, 5) * Tuning.HOUSE_PRICE_STEP;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (hand != InteractionHand.MAIN_HAND || !(player instanceof ServerPlayer p) || p.isSpectator() || !(level instanceof ServerLevel sl)) {
            return InteractionResult.CONSUME;
        }
        CityInfo info = cityAt(sl, pos);
        int floor = info == null ? -1 : CityLayout.of(info).skyscraperFloorAt(pos, Skyscrapers.FLAT_SIGN_Y);
        boolean apartment = floor > 0;
        if (apartment && Skyscrapers.residentFloor(floor)) {
            p.displayClientMessage(Component.translatable("msg.maniaccity.apartment_reserved"), true);
            return InteractionResult.CONSUME;
        }
        PlayerData pd = PlayerData.get(sl.getServer());
        String key = PlayerData.propKey(Levels.dimOf(sl), pos);
        PlayerData.Property prop = pd.properties.get(key);
        int price = apartment ? Skyscrapers.apartmentPrice(floor) : priceAt(pos);

        if (prop == null) {
            if (apartment) {
                // Do not sell an unconverted floor in a pre-update building or an entrance with a broken door.
                BlockPos low = pos.below(Skyscrapers.FLAT_SIGN_Y);
                var bottom = sl.getBlockState(low);
                var top = sl.getBlockState(low.above());
                if (!(bottom.getBlock() instanceof DoorBlock) || top.getBlock() != bottom.getBlock()
                    || bottom.getValue(DoorBlock.HALF) != DoubleBlockHalf.LOWER
                    || top.getValue(DoorBlock.HALF) != DoubleBlockHalf.UPPER) {
                    p.displayClientMessage(Component.translatable("msg.maniaccity.apartment_no_door"), true);
                    return InteractionResult.CONSUME;
                }
                if (p.isShiftKeyDown()) {
                    p.displayClientMessage(Component.translatable("msg.maniaccity.apartment_price", floor, price), true);
                    return InteractionResult.CONSUME;
                }
            }
            if (!Economy.take(p, price)) return InteractionResult.CONSUME;
            var initIns = com.maniaccity.mechanic.PropertyMechanic.inspect(sl, pos);
            pd.properties.put(key, new PlayerData.Property(p.getUUID(), p.getGameProfile().getName(),
                initIns == null ? Tuning.PROPERTY_DAILY_INCOME : initIns.rent()));
            pd.setDirty();
            if (apartment) {
                p.sendSystemMessage(Component.translatable("msg.maniaccity.apartment_bought", floor, price));
            } else {
                CityLayout.House house = houseFor(info, pos);
                if (house != null) {
                    evictTenants(sl, info, house);
                    BlockPos bed = CityLayout.of(info).abs(house.x() + 2, 0, house.z() + house.d() - 2);
                    p.setRespawnPosition(sl.dimension(), bed, 0.0F, true, false);
                }
                p.sendSystemMessage(Component.translatable("msg.maniaccity.property_bought", price));
            }
        } else if (prop.owner().equals(p.getUUID())) {
            if (p.isShiftKeyDown()) {
                int back = Math.round(price * Tuning.HOUSE_SELL_RATIO);
                pd.properties.remove(key);
                pd.setDirty();
                Economy.add(p, back);
                p.sendSystemMessage(Component.translatable(apartment ? "msg.maniaccity.apartment_sold" : "msg.maniaccity.property_sold", back));
            } else {
                var ins = com.maniaccity.mechanic.PropertyMechanic.inspect(sl, pos);
                if (ins == null) {
                    p.displayClientMessage(Component.translatable("msg.maniaccity.inspection_cached", prop.cachedRent()), true);
                    return InteractionResult.CONSUME;
                }
                if (ins.rent() != prop.cachedRent()) {
                    pd.properties.put(key, new PlayerData.Property(prop.owner(), prop.ownerName(), ins.rent()));
                    pd.setDirty();
                }
                Component status = Component.translatable("msg.maniaccity.prop_status." + ins.statusKey());
                p.displayClientMessage(Component.translatable(
                    apartment ? "msg.maniaccity.apartment_inspect" : "msg.maniaccity.property_inspect",
                    ins.rent(), ins.comfort(), status), true);
            }
        } else {
            p.displayClientMessage(Component.translatable(apartment ? "msg.maniaccity.apartment_owned" : "msg.maniaccity.property_owned", prop.ownerName()), true);
        }
        return InteractionResult.CONSUME;
    }

    private static CityInfo cityAt(ServerLevel level, BlockPos pos) {
        CityData data = CityData.get(level.getServer());
        for (var c:data.cities) if (c.dim().equals(Levels.dimOf(level))
            && CityLayout.of(c).containsBlock(pos.getX()-c.ox(),pos.getZ()-c.oz())) return c;
        return null;
    }

    private static CityLayout.House houseFor(CityInfo info, BlockPos pos) {
        if (info == null) return null;
        CityLayout layout = CityLayout.of(info);
        for (CityLayout.House h : layout.houses()) {
            if (layout.propertySign(h).equals(pos)) return h;
        }
        return null;
    }

    /** The old residents get a home in another house of the city. */
    private static void evictTenants(ServerLevel level, CityInfo info, CityLayout.House house) {
        CityLayout layout = CityLayout.of(info);
        List<CityLayout.House> others = new ArrayList<>(layout.houses());
        others.remove(house);
        if (others.isEmpty()) return;
        BlockPos min = layout.abs(house.x(), -2, house.z());
        AABB box = new AABB(min.getX(), min.getY(), min.getZ(), min.getX() + house.w(), min.getY() + 24, min.getZ() + house.d()).inflate(1.0D);
        for (CitizenEntity c : level.getEntitiesOfClass(CitizenEntity.class, box)) {
            BlockPos h = c.getHome();
            if (h == null || !box.contains(h.getX() + 0.5D, h.getY() + 0.5D, h.getZ() + 0.5D)) continue;
            CityLayout.House to = others.get(c.getRandom().nextInt(others.size()));
            c.setHome(layout.abs(to.x() + 3, 0, to.z() + 3));
        }
    }
}
