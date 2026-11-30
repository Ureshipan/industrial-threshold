package dev.industrialthreshold.expedition;

import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.research.DiscoveryClaims;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.item.Items;

public enum DeepSurvey {
    PIPES(2,"warehouse_communications"), STATION(3,"signature_2"), POOLS(37,"architect"), HILLS(94,"deep_cartography");
    public final int number;
    public final ResourceKey<Level> dimension;
    final String prerequisite;
    DeepSurvey(int number,String prerequisite) {
        this.number = number;
        this.prerequisite = "industrial_threshold:"+prerequisite;
        dimension = ResourceKey.create(Registries.DIMENSION,ResourceLocation.fromNamespaceAndPath(IndustrialThreshold.ID,"level_"+number));
    }
    public static DeepSurvey of(ResourceKey<Level> key) {
        for (var site : values()) if (site.dimension == key) return site;
        return null;
    }
    public static boolean daylight(net.minecraft.server.level.ServerLevel hills) {
        return Math.floorMod(hills.getDayTime(), 24000L) < 12000;
    }

    public boolean available(ServerPlayer player) { return DiscoveryClaims.get(player.serverLevel()).unlocked(prerequisite); }

    public boolean depart(ServerPlayer player, BlockPos drill) {
        var target = player.serverLevel().getServer().getLevel(dimension);
        if (player.level().dimension() != ThresholdTravel.LEVEL_ONE || !available(player) || target == null
                || player.isPassenger() || player.isVehicle() || player.isSpectator()) return false;
        var address = new BlockPos((drill.getX() & ~31)+4,65,(drill.getZ() & ~31)+4);
        if (!target.getWorldBorder().isWithinBounds(address)) return false;
        if (this == HILLS) {
            target.getChunkAt(address);
            address = target.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,address);
        }
        var landing = ThresholdTravel.landingNear(target,address);
        if (landing.isEmpty()) return false;
        var pos = landing.get();
        player.teleportTo(target,pos.getX()+.5,pos.getY(),pos.getZ()+.5,player.getYRot(),0);
        if (player.level() != target) return false;
        var archive = ExpeditionJournal.data(player);
        archive.putLong("DeepBase",drill.asLong());
        archive.putLong("DeepArrival",pos.asLong());
        player.sendSystemMessage(objective(player));
        return true;
    }

    public static boolean back(ServerPlayer player) {
        var data = ExpeditionJournal.data(player);
        boolean origin=player.level().dimension()==OriginOperation.ORIGIN;
        if ((!origin && of(player.level().dimension()) == null) || !data.contains("DeepArrival") || !data.contains("DeepBase")
                || player.isPassenger() || player.isVehicle() || !player.blockPosition().closerThan(BlockPos.of(data.getLong("DeepArrival")),6)) return false;
        if (!player.serverLevel().getEntitiesOfClass(dev.industrialthreshold.entity.SurveyContact.class,
                player.getBoundingBox().inflate(8), mob -> mob.getType() == IndustrialThreshold.ARCHITECT.get()).isEmpty()) return false;
        var target = player.serverLevel().getServer().getLevel(ThresholdTravel.LEVEL_ONE);
        if (target == null) return false;
        var landing = ThresholdTravel.landingNear(target,BlockPos.of(data.getLong("DeepBase")).above());
        if (landing.isEmpty()) return false;
        var pos = landing.get();
        player.teleportTo(target,pos.getX()+.5,pos.getY(),pos.getZ()+.5,player.getYRot(),0);
        if (player.level() != target) return false;
        if (origin) OriginJourney.returned(player);
        data.remove("DeepBase");
        data.remove("DeepArrival");
        return true;
    }

    public Component objective(ServerPlayer p) {
        var data = ExpeditionJournal.data(p);
        var start = BlockPos.of(data.getLong("DeepArrival"));
        var claims = DiscoveryClaims.get(p.serverLevel());
        if (this == STATION && claims.unlocked("industrial_threshold:signature_3") && !claims.unlocked("industrial_threshold:architect"))
            return Component.translatable("deep.it.contact");
        if (claims.unlocked("industrial_threshold:signature_"+number))
            return Component.translatable("deep.it.recorded",number,FieldBearing.toward(p,start.getX(),start.getZ()));
        if (this == PIPES && PipeSurvey.omitsPipes(p)) return Component.translatable("pipe.it.legacy");
        return Component.translatable("deep.it.goal_"+number);
    }

    public Component scan(ServerPlayer p) {
        var claims = DiscoveryClaims.get(p.serverLevel());
        var data = ExpeditionJournal.data(p);
        if (!available(p) || !data.contains("DeepArrival")) return Component.translatable("deep.it.locked");
        var start = BlockPos.of(data.getLong("DeepArrival"));
        if (Math.max(Math.abs(p.getBlockX()-start.getX()),Math.abs(p.getBlockZ()-start.getZ())) < 32)
            return objective(p);
        String result = "industrial_threshold:signature_"+number;
        if (claims.unlocked(result) && (this != STATION || claims.unlocked("industrial_threshold:architect")))
            return Component.translatable("deep.it.recorded",number,FieldBearing.toward(p,start.getX(),start.getZ()));
        if (this == PIPES && !PipeSurvey.inRange(p)) return PipeSurvey.readRelay(p);
        boolean ready = switch (this) {
            case PIPES -> p.getOffhandItem().is(Items.WATER_BUCKET);
            case STATION -> dev.industrialthreshold.machine.SuppressorEntity.covers(p.serverLevel(),p.position());
            case POOLS -> p.serverLevel().getFluidState(p.blockPosition()).is(net.minecraft.tags.FluidTags.WATER) && BlockPos.withinManhattanStream(p.blockPosition(),3,2,3)
                    .filter(pos -> p.serverLevel().isLoaded(pos))
                    .anyMatch(pos -> p.serverLevel().getBlockEntity(pos) instanceof dev.industrialthreshold.machine.SurveyRelay.Node pump
                            && pump.sampleWater(p.serverLevel()));
            case HILLS -> daylight(p.serverLevel());
        };
        if (!ready) return objective(p);
        if (this == STATION && !claims.unlocked("industrial_threshold:architect")) {
            dev.industrialthreshold.entity.SurveyContact.encounter(p, true);
        }
        if (claims.complete(result,result) && this == PIPES && !p.isCreative())
            p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND,new net.minecraft.world.item.ItemStack(Items.BUCKET));
        return objective(p);
    }
}
