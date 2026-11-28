package it.qa;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.*;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.level.*;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@Mod("it_soak_probe")
public final class SoakProbe {
    private final List<ServerPlayer> players = new ArrayList<>();
    private final List<EmbeddedChannel> channels = new ArrayList<>();
    private int tick;
    private long start;
    public SoakProbe() { NeoForge.EVENT_BUS.addListener(this::step); }
    private void join(MinecraftServer server, ServerLevel level,int index) {
        var list=server.getPlayerList();
        var profile=new GameProfile(new UUID(700,index),"Probe"+index);
        var cookie=new CommonListenerCookie(profile,0,ClientInformation.createDefault(),false,
                net.neoforged.neoforge.network.connection.ConnectionType.NEOFORGE);
        var link=new Connection(PacketFlow.SERVERBOUND);
        channels.add(new EmbeddedChannel(link));
        net.neoforged.neoforge.network.registration.NetworkRegistry.configureMockConnection(link);
        var player=list.getPlayerForLogin(profile,cookie.clientInformation());
        list.placeNewPlayer(link,player,cookie);
        player.setInvulnerable(true);
        player.setNoGravity(true);
        player.teleportTo(level,4.5+index,65,4.5,0,0);
        players.add(player);
    }
    private void step(ServerTickEvent.Post event) {
        MinecraftServer server=event.getServer();
        var level=server.getLevel(ResourceKey.create(Registries.DIMENSION,ResourceLocation.parse("industrial_threshold:level_0")));
        boolean mod=level!=null;
        if (!mod) level=server.overworld();
        if (++tick==1) {
            for (int i=0;i<2;i++) join(server,level,i);
            if (mod) for (int i=0;i<20;i++) {
                BlockPos pos=new BlockPos(i%5*3,69,i/5*3);
                for (String block:List.of("anchor_i","debug_source")) {
                    level.setBlockAndUpdate(pos,BuiltInRegistries.BLOCK.get(ResourceLocation.parse("industrial_threshold:"+block)).defaultBlockState());
                    pos=pos.above();
                }
            }
            start=System.nanoTime();
        }
        // One explorer holds the anchor room. The second alternates returns and fresh sectors.
        if (tick>=1200 && tick<=37200 && tick%100==0) {
            int x=tick%200==0?4:4+(tick/200)*128;
            long begin=System.nanoTime();
            level.getChunk(x>>4,0);
            players.get(1).teleportTo(level,x+.5,65,4.5,0,0);
            System.out.println("SOAK_GEN "+(System.nanoTime()-begin));
        }
        if (tick%3000==0 && tick<=30000) {
            server.getPlayerList().remove(players.remove(1));
            channels.remove(1).finishAndReleaseAll();
            join(server,level,1);
        }
        for (var channel:channels) {
            Object packet;
            while ((packet=channel.readOutbound())!=null) ReferenceCountUtil.release(packet);
        }
        if (tick%100==0 && tick<=37200) System.out.println("SOAK_SAMPLE "+tick+" "+level.getChunkSource().getLoadedChunksCount()+" "+Arrays.toString(server.getTickTimesNanos()));
        if (tick==400 || tick==1100) System.out.println("SOAK_CLOCK "+tick+" "+System.nanoTime());
        if (tick==1100 || tick==37200) {
            int charged=0;
            if (mod) for (int i=0;i<20;i++) {
                var be=level.getBlockEntity(new BlockPos(i%5*3,69,i/5*3));
                if (be!=null && be.saveWithoutMetadata(level.registryAccess()).getLong("Stored")>0) charged++;
            }
            System.out.println("SOAK_RIG "+tick+" "+server.getPlayerCount()+" "+charged);
            if (server.getPlayerCount()!=2 || charged!=(mod?20:0))
                throw new IllegalStateException("Invalid performance fixture");
        }
        if (tick==37200) {
            System.gc();
            var rt=Runtime.getRuntime();
            System.out.println("SOAK_FINISH "+(System.nanoTime()-start)+" "+(rt.totalMemory()-rt.freeMemory()));
            for (var player:players) server.getPlayerList().remove(player);
            for (var channel:channels) channel.finishAndReleaseAll();
            players.clear();
            channels.clear();
        }
        if (tick==37700) {
            boolean tickets=net.neoforged.neoforge.common.world.chunk.ForcedChunkManager.hasForcedChunks(level);
            System.out.println("SOAK_DRAIN "+server.getPlayerCount()+" "+level.getChunkSource().getLoadedChunksCount()+" "+tickets);
            if (tickets) throw new IllegalStateException("Unexpected chunk ticket");
            server.halt(false);
        }
    }
}
