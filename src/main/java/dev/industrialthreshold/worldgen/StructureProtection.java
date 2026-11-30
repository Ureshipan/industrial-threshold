package dev.industrialthreshold.worldgen;

import com.mojang.serialization.Codec;
import dev.industrialthreshold.core.IndustrialThreshold;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.PistonEvent;
import net.neoforged.neoforge.registries.*;

@EventBusSubscriber(modid = IndustrialThreshold.ID)
public final class StructureProtection {
    public static final DeferredRegister<AttachmentType<?>> TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, IndustrialThreshold.ID);
    static final java.util.function.Supplier<AttachmentType<List<Long>>> REBUILT =
            TYPES.register("rebuilt_positions", () -> AttachmentType.builder(() -> List.<Long>of())
                    .serialize(Codec.LONG.listOf()).build());

    static final java.util.function.Supplier<AttachmentType<Long>> LAST_SHIFT =
            TYPES.register("last_office_shift", () -> AttachmentType.builder(() -> -1L).serialize(Codec.LONG).build());

    static final java.util.function.Supplier<AttachmentType<Boolean>> RESERVED =
            TYPES.register("reserved_office", () -> AttachmentType.builder(() -> false).serialize(Codec.BOOL).build());
    static final java.util.function.Supplier<AttachmentType<Integer>> OFFICE_LAYOUT =
            TYPES.register("office_layout", () -> AttachmentType.builder(() -> 0).serialize(Codec.intRange(0, dev.industrialthreshold.topology.OfficeBay.LAYOUT_COUNT-1)).build());
    static final java.util.function.Supplier<AttachmentType<Boolean>> UNSTABLE_VISIT =
            TYPES.register("unstable_office_visit", () -> AttachmentType.builder(() -> false).serialize(Codec.BOOL).build());

    private static boolean generated(ServerLevel level, BlockPos pos) {
        if (pos.getY() < 56 || pos.getY() > (level.dimension()==dev.industrialthreshold.expedition.OriginOperation.ORIGIN ? 92 : 75)) return false;
        var source = level.getChunkSource();
        var generator = source.getGenerator();
        if (!(generator instanceof LevelZeroGenerator || generator instanceof WarehouseGenerator || generator instanceof DeepGenerator)) return false;
        var state = level.getBlockState(pos);
        if (state.isAir() || !state.getFluidState().isEmpty()) return false;
        var chunk = level.getChunkAt(pos);
        if (generator instanceof LevelZeroGenerator offices && chunk.hasData(OFFICE_LAYOUT)) {
            var room = offices.room(source.randomState(),chunk.getPos(),chunk.getData(OFFICE_LAYOUT));
            return state.is(room.state(pos.getX(),pos.getY(),pos.getZ()).getBlock());
        }
        if (chunk.hasData(OFFICE_LAYOUT) && (generator instanceof DeepGenerator || generator instanceof WarehouseGenerator)) {
            var column = generator.getBaseColumn(pos.getX(),pos.getZ(),level,source.randomState());
            var expected = LandscapeDrift.state(generator, (x,y,z) -> column.getBlock(y),
                    chunk.getData(OFFICE_LAYOUT), pos.getX(), pos.getY(), pos.getZ());
            return state.is(expected.getBlock());
        }
        var original = generator.getBaseColumn(pos.getX(), pos.getZ(), level, source.randomState()).getBlock(pos.getY());
        return state.is(original.getBlock());
    }

    public static boolean protectedAt(ServerLevel level, BlockPos pos) {
        return generated(level, pos) && !level.getChunkAt(pos).getData(REBUILT).contains(pos.asLong());
    }

    @SubscribeEvent public static void breakBlock(BlockEvent.BreakEvent event) {
        if (event.getLevel() instanceof ServerLevel level && protectedAt(level, event.getPos())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void placed(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof Player)) return;
        if (event instanceof BlockEvent.EntityMultiPlaceEvent multi)
            multi.getReplacedBlockSnapshots().forEach(snapshot -> remember(level, snapshot.getPos()));
        else remember(level, event.getPos());
    }

    // Only ambiguous repairs need data. Ordinary construction stands in generated air.
    private static void remember(ServerLevel level, BlockPos pos) {
        if (!protectedAt(level, pos)) return;
        var chunk = level.getChunkAt(pos);
        var positions = new ArrayList<>(chunk.getData(REBUILT));
        positions.add(pos.asLong());
        chunk.setData(REBUILT, List.copyOf(positions));
        chunk.setUnsaved(true);
    }

    @SubscribeEvent public static void explosion(ExplosionEvent.Detonate event) {
        if (event.getLevel() instanceof ServerLevel level)
            event.getAffectedBlocks().removeIf(pos -> protectedAt(level, pos));
    }

    @SubscribeEvent public static void piston(PistonEvent.Pre event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var generator = level.getChunkSource().getGenerator();
        if (!(generator instanceof LevelZeroGenerator || generator instanceof WarehouseGenerator || generator instanceof DeepGenerator)) return;
        var move = event.getStructureHelper();
        if (move != null && move.resolve() && (move.getToPush().stream().anyMatch(pos -> protectedAt(level, pos))
                || move.getToDestroy().stream().anyMatch(pos -> protectedAt(level, pos)))) event.setCanceled(true);
    }
}
