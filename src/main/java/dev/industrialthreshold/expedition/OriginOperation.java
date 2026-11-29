package dev.industrialthreshold.expedition;

import dev.industrialthreshold.core.*;
import dev.industrialthreshold.energy.EnergyPrices;
import dev.industrialthreshold.machine.SurveyDrill;
import dev.industrialthreshold.reality.StabilityService;
import dev.industrialthreshold.research.DiscoveryClaims;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.common.world.chunk.*;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

public final class OriginOperation extends SavedData {
    public static final ResourceKey<Level> ORIGIN=ResourceKey.create(Registries.DIMENSION,ResourceLocation.parse("industrial_threshold:origin"));
    public static final String VICTORY="industrial_threshold:origin";
    static final BlockPos HUB=new BlockPos(4,65,4);
    static final BlockPos POCKET=new BlockPos(-28,65,-28);
    private static final List<DeepSurvey> SITES=List.of(DeepSurvey.PIPES,DeepSurvey.STATION,DeepSurvey.POOLS);
    public static final TicketController TICKETS=new TicketController(ResourceLocation.parse("industrial_threshold:origin_operation"),
            (level,helper)->List.copyOf(helper.getBlockTickets().keySet()).forEach(helper::removeAllTickets));
    private final BlockPos[] nodes=new BlockPos[3];
    private int legacyMask;
    private OriginCycle cycle=new OriginCycle(0,0,0);
    private boolean running;
    private int missing;
    private String reason="energy";
    private UUID echo;
    private CompoundTag unsupported;
    private final ServerBossEvent meter=new ServerBossEvent(Component.translatable("origin.it.progress",0),
            net.minecraft.world.BossEvent.BossBarColor.BLUE,net.minecraft.world.BossEvent.BossBarOverlay.NOTCHED_12);


    public static OriginOperation get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
                new Factory<>(OriginOperation::new,OriginOperation::load),"industrial_threshold_origin");
    }
    public static int cost() { return EnergyPrices.scaled(1_000_000,EnergyConfig.Device.ORIGIN.factor()); }
    public static boolean socket(Level level) { var site=DeepSurvey.of(level.dimension()); return site!=null && SITES.contains(site); }
    public static boolean ready(ServerPlayer player) { return DiscoveryClaims.get(player.serverLevel()).unlocked("industrial_threshold:signature_94"); }

    public Component bind(ServerPlayer player,BlockPos pos) {
        if (unsupported!=null) return status();
        int slot=SITES.indexOf(DeepSurvey.of(player.level().dimension()));
        if (running || !ready(player) || slot<0) return Component.translatable("origin.it.locked");
        if (!frame(player.serverLevel(),pos)) return Component.translatable("origin.it.frame");
        if (industrialCore(player.serverLevel(),pos)) legacyMask &= ~(1 << slot);
        nodes[slot]=pos.immutable();
        setDirty();
        return Component.translatable("origin.it.bound",SITES.get(slot).number,count(),cost());
    }
    public static boolean frame(ServerLevel level,BlockPos pos) {
        if (industrialCore(level,pos)) return coilPairs(level,pos) > 0;
        int slot = SITES.indexOf(DeepSurvey.of(level.dimension()));
        if (slot < 0) return false;
        var archive = get(level);
        return (archive.legacyMask & (1 << slot)) != 0 && pos.equals(archive.nodes[slot])
                && (level.getBlockState(pos.below()).is(Blocks.WAXED_CUT_COPPER) || level.getBlockState(pos.below()).is(Blocks.CUT_COPPER))
                && level.getBlockState(pos.above()).is(Blocks.LIGHTNING_ROD);
    }

    private static boolean industrialCore(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos.below()).is(IndustrialThreshold.BUS.get())
                && level.getBlockState(pos.above()).is(IndustrialThreshold.CROWN.get());
    }

    public static int coilPairs(ServerLevel level, BlockPos drill) {
        int best = 0;
        for (var axis : List.of(Direction.EAST, Direction.SOUTH)) {
            int pairs = 0;
            for (int i = 1; i <= 3; i++) {
                if (!coil(level,drill.relative(axis,i)) || !coil(level,drill.relative(axis.getOpposite(),i))) break;
                pairs++;
            }
            best = Math.max(best,pairs);
        }
        return best;
    }

    private static boolean coil(ServerLevel level, BlockPos pos) {
        return level.hasChunkAt(pos) && industrialCore(level,pos) && level.getBlockState(pos).is(IndustrialThreshold.COIL.get());
    }

    public int count() { int n=0; for (var pos:nodes) if (pos!=null) n++; return n; }
    public int progress() { return cycle.ticks(); }
    public boolean active() { return running; }
    public boolean interference() { return cycle.interference(); }

    public Component status() {
        if (unsupported!=null) return Component.translatable("origin.it.archive_error");
        if (count()<3) return Component.translatable("origin.it.setup",count(),cost());
        if (!running) return Component.translatable("origin.it.start",progress()/20);
        if (cycle.interference()) return Component.translatable("origin.it.fault",cycle.switches()+1);
        if (missing!=0) return Component.translatable("origin.it.missing",missing,Component.translatable("origin.it."+reason),progress()/20);
        return Component.translatable("origin.it.progress",progress()/20);
    }

    public Component useConsole(ServerPlayer player, BlockPos console) {
        var flight = ExpeditionJournal.data(player);
        if (!flight.contains("OriginMode") || flight.getInt("OriginMode") != 0) return status();
        BlockPos selected = !running ? HUB : cycle.switches()==0 ? HUB.east(8) : HUB.south(8);
        return selected.north().equals(console) ? operate(player) : status();
    }

    public Component operate(ServerPlayer player) {
        if (player.level().dimension()!=ORIGIN || !ready(player) || count()!=3) return status();
        if (progress()==OriginCycle.DURATION) DiscoveryClaims.get(player.serverLevel()).complete(VICTORY,VICTORY);
        if (DiscoveryClaims.get(player.serverLevel()).unlocked(VICTORY)) return Component.translatable("origin.it.won");
        BlockPos panel=cycle.switches()==0 ? HUB.east(8) : HUB.south(8);
        if (running && interference() && player.blockPosition().closerThan(panel,4)) {
            cycle.reroute();
            removeEcho(player.serverLevel());
            setDirty();
            return status();
        }
        if (!running && player.blockPosition().closerThan(HUB,6)) {
            tickets(player.getServer(),true);
            running=true;
        }
        return status();
    }
    private void tickets(MinecraftServer server,boolean add) {
        for (int i=0;i<nodes.length;i++) {
            var level=server.getLevel(SITES.get(i).dimension);
            BlockPos pos=nodes[i];
            if (level!=null && pos!=null && (!add || !level.isOutsideBuildHeight(pos) && level.getWorldBorder().isWithinBounds(pos))) TICKETS.forceChunk(level,pos,pos.getX()>>4,pos.getZ()>>4,add,true);
        }
    }
    private void removeEcho(ServerLevel level) {
        if (echo!=null && level.getEntity(echo) instanceof AreaEffectCloud cloud) cloud.discard();
        echo=null;
    }
    private void interrupt(ServerLevel level) {
        var pos=cycle.switches()==0 ? HUB.east(8) : HUB.south(8);
        if (level.getGameTime()%20==0) {
            for (int i=1;i<=8;i++) {
                double x=HUB.getX()+.5+(pos.getX()-HUB.getX())*i/8.0;
                double z=HUB.getZ()+.5+(pos.getZ()-HUB.getZ())*i/8.0;
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK,x,65.2,z,2,.05,.04,.05,.015);
            }
        }
        if (echo!=null && level.getEntity(echo)!=null) return;
        var cloud=new AreaEffectCloud(level,pos.getX()+.5,pos.getY()+1,pos.getZ()+.5);
        cloud.setParticle(ParticleTypes.REVERSE_PORTAL);
        cloud.setRadius(1.7f);
        cloud.setDuration(100);
        cloud.setWaitTime(0);
        cloud.setCustomName(Component.translatable("origin.it.echo"));
        cloud.setCustomNameVisible(true);
        if (level.addFreshEntity(cloud)) echo=cloud.getUUID();
    }
    public static void tick(ServerTickEvent.Post event) {
        var level=event.getServer().getLevel(ORIGIN);
        if (level==null) return;
        var op=get(level);
        if (op.running) op.advance(level);
    }
    private void advance(ServerLevel origin) {
        var viewers=origin.players().stream().filter(p->!p.isSpectator() && p.isAlive() && p.blockPosition().closerThan(HUB,32)).toList();
        if (viewers.isEmpty() || progress()==OriginCycle.DURATION) {
            tickets(origin.getServer(),false);
            removeEcho(origin);
            running=false;
            meter.removeAllPlayers();
            return;
        }
        if (interference()) interrupt(origin);
        else {
            var drives=new SurveyDrill.Drive[3];
            int[] prices=new int[3];
            missing=0;
            for (int i=0;i<3;i++) {
                var level=origin.getServer().getLevel(SITES.get(i).dimension);
                var pos=nodes[i];
                prices[i]=cost();
                if (cycle.switches()>0 && i==cycle.switches()-1 && progress()<cycle.switches()*800+200)
                    prices[i]+=Math.max(1,cost()/4);
                if (level==null || !level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof SurveyDrill.Drive drive)
                        || !frame(level,pos)) {
                    reason="frame_short";
                    missing=SITES.get(i).number;
                    break;
                }
                boolean stable=StabilityService.at(level,pos).safe();
                if (!stable || drive.originEnergy()<prices[i]) {
                    reason=stable?"energy":"stability";
                    missing=SITES.get(i).number;
                    break;
                }
                drives[i]=drive;
            }
            if (missing==0) for (int i=0;i<3;i++) drives[i].payOriginTick(prices[i]);
            cycle.advance(missing==0);
            setDirty();
        }
        if (progress()==OriginCycle.DURATION) {
            DiscoveryClaims.get(origin).complete(VICTORY,VICTORY);
            viewers.forEach(p->p.sendSystemMessage(Component.translatable("origin.it.won")));
            tickets(origin.getServer(),false);
            running=false;
            meter.removeAllPlayers();
        } else if (origin.getGameTime()%10==0) {
            for (var p:List.copyOf(meter.getPlayers())) if (!viewers.contains(p)) meter.removePlayer(p);
            viewers.forEach(meter::addPlayer);
            meter.setName(Component.translatable("origin.it.progress",progress()/20));
            meter.setProgress((float)progress()/OriginCycle.DURATION);
            meter.setColor(interference()?net.minecraft.world.BossEvent.BossBarColor.PURPLE:
                    missing!=0?net.minecraft.world.BossEvent.BossBarColor.RED:net.minecraft.world.BossEvent.BossBarColor.BLUE);
            if ((interference() || missing!=0) && origin.getGameTime()%40==0)
                viewers.forEach(p->p.displayClientMessage(status(),true));
        }
    }
    static OriginOperation load(CompoundTag tag,HolderLookup.Provider lookup) {
        var op=new OriginOperation();
        boolean valid=!tag.contains("SchemaVersion") || tag.contains("SchemaVersion",Tag.TAG_INT) && tag.getInt("SchemaVersion")==1;
        for (String key:List.of("Ticks","Switches","Outage")) valid &= tag.contains(key,Tag.TAG_INT);
        valid &= tag.getInt("Ticks")>=0 && tag.getInt("Ticks")<=OriginCycle.DURATION && tag.getInt("Switches")>=0
                && tag.getInt("Switches")<=2 && tag.getInt("Outage")>=0 && tag.getInt("Outage")<=100;
        for (int i=0;i<3;i++) valid &= !tag.contains("Node"+i) || tag.contains("Node"+i,Tag.TAG_LONG);
        if (!valid) {
            op.unsupported=tag.copy();
            com.mojang.logging.LogUtils.getLogger().error("Unrecognized Origin checkpoint. Operation disabled; original data retained.");
            return op;
        }
        for (int i=0;i<3;i++) if (tag.contains("Node"+i,Tag.TAG_LONG)) op.nodes[i]=BlockPos.of(tag.getLong("Node"+i));
        op.legacyMask = tag.contains("LegacyNodes",Tag.TAG_INT) ? tag.getInt("LegacyNodes") & 7 : 7;
        op.cycle=new OriginCycle(tag.getInt("Ticks"),tag.getInt("Switches"),tag.getInt("Outage"));
        return op;
    }
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider lookup) {
        if (unsupported!=null) return unsupported.copy();
        tag.putInt("SchemaVersion",1);
        tag.putInt("LegacyNodes",legacyMask);
        for (int i=0;i<3;i++) if (nodes[i]!=null) tag.putLong("Node"+i,nodes[i].asLong());
        tag.putInt("Ticks",progress());tag.putInt("Switches",cycle.switches());tag.putInt("Outage",cycle.outage());
        return tag;
    }
}
