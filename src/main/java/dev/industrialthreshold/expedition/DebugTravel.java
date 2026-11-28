package dev.industrialthreshold.expedition;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import dev.industrialthreshold.core.IndustrialThreshold;
import net.minecraft.commands.CommandSourceStack;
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

public final class DebugTravel {
    public static final ResourceKey<Level> LEVEL_ZERO = ResourceKey.create(Registries.DIMENSION,
            ResourceLocation.fromNamespaceAndPath(IndustrialThreshold.ID, "level_0"));
    private static final String RETURN_POS = "industrial_threshold:debug_return_v1";

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("industrial_threshold").requires(source -> source.hasPermission(2))
                .then(Commands.literal("debug")
                        .then(Commands.literal("enter").executes(ctx -> travel(ctx.getSource(), true)))
                        .then(Commands.literal("return").executes(ctx -> travel(ctx.getSource(), false)))));
    }

    private static CommandSyntaxException error(String reason) {
        return new SimpleCommandExceptionType(Component.translatable("command.industrial_threshold." + reason)).create();
    }

    private static int travel(CommandSourceStack source, boolean entering) throws CommandSyntaxException {
        var player = source.getPlayerOrException();
        if (player.isPassenger() || player.isVehicle()) throw error("dismount");
        if (player.level().dimension() != (entering ? Level.OVERWORLD : LEVEL_ZERO)) throw error("dimension");
        var target = source.getServer().getLevel(entering ? LEVEL_ZERO : Level.OVERWORLD);
        if (target == null) throw error("dimension");
        var data = player.getPersistentData();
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
        else data.remove(RETURN_POS);
        player.fallDistance = 0;
        return 1;
    }

    public static Optional<BlockPos> landingNear(ServerLevel level, BlockPos center) {
        for (var pos : BlockPos.withinManhattan(center, 4, 3, 4)) {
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
