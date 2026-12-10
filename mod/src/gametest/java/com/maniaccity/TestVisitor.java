package com.maniaccity;

import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.*;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundCustomPayloadPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.*;
import net.minecraft.core.Direction;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import java.util.*;

/** A headless visitor: reads the same prompts as the client and uses the normal server teleport. */
public final class TestVisitor extends FakePlayer {
    public final Map<String,CompoundTag> prompts=new HashMap<>();
    public TestVisitor(ServerLevel sl,String name,BlockPos at) {
        super(sl,new GameProfile(UUID.randomUUID(),name));
        var wire=new Connection(PacketFlow.SERVERBOUND) {
            @Override public void send(Packet<?> packet) { send(packet,null); }
            @Override public void send(Packet<?> packet,PacketSendListener listener) {
                if (packet instanceof ClientboundCustomPayloadPacket msg && msg.getIdentifier().toString().equals("maniaccity:main")) {
                    var buf=msg.getData();
                    try { buf.readVarInt(); prompts.put(buf.readUtf(64),buf.readNbt()); }
                    finally { buf.release(); }
                }
            }
        };
        connection=new ServerGamePacketListenerImpl(sl.getServer(),wire,this);
        stand(at);
    }
    public void stand(BlockPos p) { moveTo(p.getX()+.5,p.getY(),p.getZ()+.5,0,0); }
    public PlayerInteractEvent.RightClickBlock click(BlockPos p) {
        return new PlayerInteractEvent.RightClickBlock(this,InteractionHand.MAIN_HAND,p,
            new BlockHitResult(Vec3.atCenterOf(p),Direction.NORTH,p,false));
    }
}
