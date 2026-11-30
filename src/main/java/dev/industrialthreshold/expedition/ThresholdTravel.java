package dev.industrialthreshold.expedition;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.machine.ThresholdController;
import dev.industrialthreshold.machine.ThresholdEntity;
import dev.industrialthreshold.machine.ThresholdFrame;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import java.util.Optional;

public final class ThresholdTravel {
    public static final ResourceKey<Level> LEVEL_ZERO = ResourceKey.create(Registries.DIMENSION,
            ResourceLocation.fromNamespaceAndPath(IndustrialThreshold.ID, "level_0"));
    public static final ResourceKey<Level> LEVEL_ONE = ResourceKey.create(Registries.DIMENSION,
            ResourceLocation.fromNamespaceAndPath(IndustrialThreshold.ID, "level_1"));
    private static final String RETURN_POS = "industrial_threshold:debug_return_v1";

    static final String HOME_GATE = "industrial_threshold:home_gate_v1";
    static final String ARRIVAL = "industrial_threshold:arrival_v1";
    private static final String NEXT_ENTRY = "industrial_threshold:next_entry_tick";
    static final String LAST_TRAVEL = "industrial_threshold:last_travel_tick";

    public static void onPlayerClone(net.neoforged.neoforge.event.entity.player.PlayerEvent.Clone event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        long until = event.getOriginal().getPersistentData().getLong(NEXT_ENTRY);
        if (until > player.serverLevel().getGameTime()) player.getPersistentData().putLong(NEXT_ENTRY, until);
    }

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("industrial_threshold")
                .then(Commands.literal("return").executes(ctx -> returnHome(ctx.getSource().getPlayerOrException(), false)))
                .then(Commands.literal("evacuate").executes(ctx -> returnHome(ctx.getSource().getPlayerOrException(), true)))
                .then(Commands.literal("debug").requires(source -> source.hasPermission(2))
                        .then(Commands.literal("enter").executes(ctx -> travel(ctx.getSource().getPlayerOrException(), true)))
                        .then(Commands.literal("return").executes(ctx -> travel(ctx.getSource().getPlayerOrException(), false)))));
    }

    public static void enter(ServerPlayer player, ThresholdEntity gate) throws CommandSyntaxException {
        if (player.level() != gate.getLevel() || !ThresholdFrame.assembled(player.level(),gate.getBlockPos()) || gate.isRemoved() || gate.state() != ThresholdController.State.OPEN
                || !player.canInteractWithBlock(gate.getBlockPos(), 0)) throw error("gate_closed");
        if (player.getPersistentData().getLong(NEXT_ENTRY) > player.serverLevel().getGameTime()) throw error("cooldown");
        travel(player, true);
        player.getPersistentData().putLong(HOME_GATE, gate.getBlockPos().asLong());
        player.getPersistentData().putLong(ARRIVAL, player.blockPosition().asLong());
        HomePowerChunks.refresh(player.getServer());
        ExpeditionJournal.remind(player);
    }

    public static boolean nearOpenEntrance(ServerPlayer player) {
        var data = player.getPersistentData();
        return data.contains(ARRIVAL, Tag.TAG_LONG) && player.blockPosition().closerThan(BlockPos.of(data.getLong(ARRIVAL)), 16)
                && hasOpenLink(player);
    }

    public static boolean hasOpenLink(ServerPlayer player) {
        var data = player.getPersistentData();
        if (player.level().dimension() != LEVEL_ZERO || !data.contains(HOME_GATE, Tag.TAG_LONG)) return false;
        var home = player.serverLevel().getServer().overworld();
        var pos = BlockPos.of(data.getLong(HOME_GATE));
        return home.isLoaded(pos) && home.getBlockEntity(pos) instanceof ThresholdEntity gate
                && gate.state() == ThresholdController.State.OPEN && ThresholdFrame.assembled(home,pos);
    }

    static int returnHome(ServerPlayer player, boolean emergency) throws CommandSyntaxException {
        var dimension = player.level().dimension();
        if (!emergency && (DeepSurvey.of(dimension) != null || dimension==OriginOperation.ORIGIN)) {
            if (DeepSurvey.back(player)) return 1;
            throw error("evacuation_needed");
        }
        if (dimension != LEVEL_ZERO && !(emergency && (dimension == LEVEL_ONE || dimension==OriginOperation.ORIGIN || DeepSurvey.of(dimension) != null))) throw error("dimension");
        var data = player.getPersistentData();
        if (!emergency) {
            var home = player.serverLevel().getServer().overworld();
            var pos = BlockPos.of(data.getLong(HOME_GATE));
            if (!data.contains(HOME_GATE, Tag.TAG_LONG) || !data.contains(ARRIVAL, Tag.TAG_LONG)
                    || !player.blockPosition().closerThan(BlockPos.of(data.getLong(ARRIVAL)), 5)
                    || !home.isLoaded(pos) || !(home.getBlockEntity(pos) instanceof ThresholdEntity gate)
                    || gate.state() != ThresholdController.State.OPEN || !ThresholdFrame.assembled(home,pos)) throw error("evacuation_needed");
        }
        travel(player, false);
        if (emergency) {
            WarehouseSurvey.evacuated(player);
            var journal=ExpeditionJournal.data(player);
            for (String key : java.util.List.of("OriginMode","BeyondSurveyed","DeepArrival","DeepBase")) journal.remove(key);
            data.putLong(NEXT_ENTRY, player.serverLevel().getGameTime() + 6000);
            dev.industrialthreshold.research.DiscoveryClaims.get(player.serverLevel()).onEvacuation(player.getUUID());
        }
        return 1;
    }

    private static CommandSyntaxException error(String reason) {
        return new SimpleCommandExceptionType(Component.translatable("command.industrial_threshold." + reason)).create();
    }

    private static int travel(ServerPlayer player, boolean entering) throws CommandSyntaxException {
        long now = player.serverLevel().getGameTime();
        var data = player.getPersistentData();
        if (data.contains(LAST_TRAVEL, Tag.TAG_LONG) && data.getLong(LAST_TRAVEL) == now) throw error("cooldown");
        if (player.isPassenger() || player.isVehicle()) throw error("dismount");
        var originDimension = player.level().dimension();
        if (entering ? originDimension != Level.OVERWORLD : originDimension != LEVEL_ZERO && originDimension != LEVEL_ONE && originDimension != OriginOperation.ORIGIN && DeepSurvey.of(originDimension) == null) throw error("dimension");
        var target = player.serverLevel().getServer().getLevel(entering ? LEVEL_ZERO : Level.OVERWORLD);
        if (target == null) throw error("dimension");
        BlockPos origin = player.blockPosition();
        Optional<BlockPos> landing;
        if (entering) {
            landing = landingNear(target, new BlockPos(4,65,4));
        } else {
            landing = data.contains(RETURN_POS, Tag.TAG_LONG)
                    ? landingNear(target, BlockPos.of(data.getLong(RETURN_POS))) : Optional.empty();
            if (landing.isEmpty()) {
                var spawn = target.getSharedSpawnPos();
                landing = landingNear(target, target.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, spawn));
            }
        }
        var pos = landing.orElseThrow(() -> error("obstructed"));
        player.teleportTo(target, pos.getX()+0.5, pos.getY(), pos.getZ()+0.5, player.getYRot(), player.getXRot());
        if (player.level() != target) throw error("dimension");
        if (entering) data.putLong(RETURN_POS, origin.asLong());
        else {
            data.remove(RETURN_POS);
            data.remove(HOME_GATE);
            data.remove(ARRIVAL);
        }
        data.putLong(LAST_TRAVEL, now);
        player.fallDistance = 0;
        return 1;
    }

    public static Optional<BlockPos> landingNear(ServerLevel level, BlockPos center) {
        return landingNear(level,center,false);
    }

    public static Optional<BlockPos> landingNear(ServerLevel level, BlockPos center, boolean loadedOnly) {
        for (var pos : BlockPos.withinManhattan(center, 4, 3, 4)) {
            if (loadedOnly && !level.hasChunkAt(pos)) continue;
            if (level.isOutsideBuildHeight(pos.below()) || level.isOutsideBuildHeight(pos.above())
                    || !level.getWorldBorder().isWithinBounds(pos)) continue;
            var below = pos.below();
            var floor = level.getBlockState(below);
            if (floor.isFaceSturdy(level, below, Direction.UP) && !floor.is(Blocks.MAGMA_BLOCK)
                    && !floor.is(Blocks.CAMPFIRE) && !floor.is(Blocks.SOUL_CAMPFIRE)
                    && level.isEmptyBlock(pos) && level.isEmptyBlock(pos.above())) return Optional.of(pos.immutable());
        }
        return Optional.empty();
    }
}
