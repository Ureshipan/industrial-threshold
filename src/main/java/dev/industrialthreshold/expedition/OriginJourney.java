package dev.industrialthreshold.expedition;

import dev.industrialthreshold.reality.StabilityService;
import dev.industrialthreshold.research.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.network.PacketDistributor;

public final class OriginJourney {
    public static final String POCKET_UNLOCK="industrial_threshold:stable_pocket";
    private static BeyondRoute route(ServerPlayer p) {
        return BeyondRoute.at(p.serverLevel().getSeed(),p.getUUID(),ExpeditionJournal.data(p).getLong("BeyondSerial"));
    }
    private static BlockPos target(ServerPlayer p) {
        var r=route(p);
        return new BlockPos(r.x()+r.dx(),65,r.z()+r.dz());
    }
    public static int slots(ServerPlayer p) {
        var claims=DiscoveryClaims.get(p.serverLevel());
        if (claims.unlocked(POCKET_UNLOCK)) return 3;
        if (claims.unlocked(OriginOperation.VICTORY)) return 2;
        return OriginOperation.ready(p)?1:0;
    }
    public static boolean enter(ServerPlayer p,BlockPos drill,int mode) {
        if (p.level().dimension()!=ThresholdTravel.LEVEL_ONE || mode<0 || mode>=slots(p)
                || p.isPassenger() || p.isVehicle() || p.isSpectator()) return false;
        var level=p.serverLevel().getServer().getLevel(OriginOperation.ORIGIN);
        if (level==null) return false;
        var data=ExpeditionJournal.data(p);
        var route=route(p);
        var dest=switch(mode) {
            case 0 -> OriginOperation.HUB;
            case 1 -> new BlockPos(route.x(),65,route.z());
            default -> FieldPockets.get(level).home(p.getUUID());
        };
        if (!level.getWorldBorder().isWithinBounds(dest)) return false;
        var landing=ThresholdTravel.landingNear(level,dest);
        if (landing.isEmpty()) return false;
        var pos=landing.get();
        p.teleportTo(level,pos.getX()+.5,pos.getY(),pos.getZ()+.5,p.getYRot(),0);
        if (p.level()!=level) return false;
        data.putLong("DeepArrival",pos.asLong());
        data.putLong("DeepBase",drill.asLong());
        data.putInt("OriginMode",mode);
        data.remove("BeyondSurveyed");
        p.sendSystemMessage(objective(p));
        return true;
    }
    public static Component objective(ServerPlayer p) {
        var data=ExpeditionJournal.data(p);
        if (!data.contains("OriginMode")) return Component.translatable("origin.it.external");
        return switch(data.getInt("OriginMode")) {
            case 1 -> {
                if (data.getBoolean("BeyondSurveyed")) {
                    var back=BlockPos.of(data.getLong("DeepArrival"));
                    yield Component.translatable("origin.it.extract",FieldBearing.toward(p,back.getX(),back.getZ()));
                }
                var pos=target(p);
                yield Component.translatable("origin.it.task"+route(p).task(),FieldBearing.toward(p,pos.getX(),pos.getZ()));
            }
            case 2 -> {
                var home=FieldPockets.get(p.serverLevel()).home(p.getUUID());
                yield Component.translatable("origin.it.pocket",FieldBearing.toward(p,home.getX(),home.getZ()));
            }
            default -> DiscoveryClaims.get(p.serverLevel()).unlocked(OriginOperation.VICTORY)
                    ? Component.translatable("origin.it.won") : OriginOperation.get(p.serverLevel()).status();
        };
    }
    public static Component scan(ServerPlayer p) {
        var data=ExpeditionJournal.data(p);
        if (!data.contains("OriginMode")) return objective(p);
        if (data.getInt("OriginMode")==0) return OriginOperation.get(p.serverLevel()).operate(p);
        if (data.getInt("OriginMode")!=1) return objective(p);
        if (p.isShiftKeyDown() && p.getOffhandItem().is(Items.SPIRE_ARMOR_TRIM_SMITHING_TEMPLATE)
                && DiscoveryClaims.get(p.serverLevel()).unlocked(POCKET_UNLOCK)) {
            var pos=p.blockPosition();
            var field=StabilityService.at(p.serverLevel(),pos);
            if (!field.safe() || field.poweredAnchors()==0) return Component.translatable("origin.it.refuge_anchor");
            if (!FieldPockets.get(p.serverLevel()).claim(p.getUUID(),pos))
                return Component.translatable("origin.it.refuge_denied");
            if (!p.isCreative()) p.getOffhandItem().shrink(1);
            return Component.translatable("origin.it.refuge_claimed");
        }
        if (data.getBoolean("BeyondSurveyed")) return objective(p);
        var dest=target(p);
        double dx=p.getX()-dest.getX()-.5, dz=p.getZ()-dest.getZ()-.5;
        PacketDistributor.sendToPlayer(p,new SignalReading(Math.max(1,100-(int)Math.hypot(dx,dz)),
                (int)Math.round(Math.toDegrees(Math.atan2(dx,-dz)))));
        if (!p.blockPosition().closerThan(dest,5)) return objective(p);
        boolean ready=switch(route(p).task()) {
            case 1 -> StabilityService.at(p.serverLevel(),p.blockPosition()).safe();
            case 2 -> p.getOffhandItem().is(Items.COMPASS);
            case 3 -> p.getOffhandItem().is(Items.AMETHYST_SHARD);
            default -> true;
        };
        if (ready) {
            if (route(p).task()==3 && !p.isCreative()) p.getOffhandItem().shrink(1);
            data.putBoolean("BeyondSurveyed",true);
        }
        return objective(p);
    }
    static void returned(ServerPlayer p) {
        var data=ExpeditionJournal.data(p);
        if (data.contains("OriginMode") && data.getInt("OriginMode")==1 && data.getBoolean("BeyondSurveyed")) {
            long serial=data.getLong("BeyondSerial")+1;
            data.putLong("BeyondSerial",serial);
            boolean rare=serial%4==0;
            if (rare) DiscoveryClaims.get(p.serverLevel()).complete(POCKET_UNLOCK,POCKET_UNLOCK);
            var reward=new ItemStack(rare?Items.SPIRE_ARMOR_TRIM_SMITHING_TEMPLATE:Items.AMETHYST_SHARD);
            if (!p.getInventory().add(reward)) p.drop(reward,false);
            p.sendSystemMessage(Component.translatable(rare?"origin.it.rare":"origin.it.reward",serial));
        }
        data.remove("BeyondSurveyed");
        data.remove("OriginMode");
    }
    public static boolean pocket(net.minecraft.server.level.ServerLevel level,BlockPos pos) {
        return level.dimension()==OriginOperation.ORIGIN && DiscoveryClaims.get(level).unlocked(POCKET_UNLOCK)
                && (pos.closerThan(OriginOperation.POCKET,12) || FieldPockets.get(level).contains(pos));
    }
}
