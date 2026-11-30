package dev.industrialthreshold.reality;

import dev.industrialthreshold.expedition.ThresholdTravel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/** Server-thread field sampled at chunk centres. No block entities or chunk tickets are retained. */
public final class StabilityService {
    public record Field(double value, boolean safe, int poweredAnchors) {}
    private static final Map<ServerLevel, StabilityService> LEVELS = new WeakHashMap<>();
    private final Map<Long, double[]> contributions = new HashMap<>();
    private final Map<Long, Integer> poweredAnchors = new HashMap<>();
    private final Set<Long> occupied = new HashSet<>();
    private final Map<Long, Field> fields = new HashMap<>();

    public static boolean hasField(net.minecraft.world.level.Level level) {
        return level.dimension()==dev.industrialthreshold.expedition.OriginOperation.ORIGIN || level.dimension() == ThresholdTravel.LEVEL_ZERO || level.dimension() == ThresholdTravel.LEVEL_ONE || dev.industrialthreshold.expedition.DeepSurvey.of(level.dimension()) != null;
    }

    private static long fieldSeed(ServerLevel level) {
        return level.dimension() == ThresholdTravel.LEVEL_ONE ? level.getSeed() ^ 0x57415245484f5553L : level.getSeed();
    }

    private static StabilityService forLevel(ServerLevel level) {
        return LEVELS.computeIfAbsent(level, ignored -> new StabilityService());
    }

    public static void sampleAnchor(ServerLevel level, BlockPos pos, int radius, double paidFraction) {
        forLevel(level).recordAnchor(pos, radius, paidFraction);
    }

    void recordAnchor(BlockPos pos, int radius, double paidFraction) {
        occupied.add(ChunkPos.asLong(pos));
        if (paidFraction <= 0) return;
        for (int x = (pos.getX() - radius) >> 4; x <= (pos.getX() + radius) >> 4; x++) {
            for (int z = (pos.getZ() - radius) >> 4; z <= (pos.getZ() + radius) >> 4; z++) {
                double distance = Math.hypot(x * 16 + 8 - pos.getX(), z * 16 + 8 - pos.getZ());
                double contribution = StabilitySolver.contribution(distance, radius, paidFraction);
                if (contribution <= 0) continue;
                long chunk = ChunkPos.asLong(x, z);
                if (paidFraction >= 1) poweredAnchors.merge(chunk, 1, Integer::sum);
                var strongest = contributions.computeIfAbsent(chunk, ignored -> new double[8]);
                if (contribution > strongest[0]) {
                    strongest[0] = contribution;
                    Arrays.sort(strongest);
                }
            }
        }
    }

    public static void afterTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !hasField(level)
                || level.getGameTime() % AnchorFieldSample.PERIOD != 0) return;
        var service = forLevel(level);
        for (var player : level.players()) service.occupied.add(player.chunkPosition().toLong());
        boolean office = level.dimension() == ThresholdTravel.LEVEL_ZERO;
        if (office) {
            for (long chunk : service.contributions.keySet())
                dev.industrialthreshold.worldgen.OfficeDrift.recordField(level,chunk,false);
        }
        service.advance(fieldSeed(level));
        if (office) for (var player : level.players()) {
            long chunk = player.chunkPosition().toLong();
            var field = service.fields.get(chunk);
            dev.industrialthreshold.worldgen.OfficeDrift.recordField(level,chunk,service.permitsShift(chunk)
                    && field.value() <= .35);
        }
    }

    void advance(long seed) {
        fields.keySet().retainAll(occupied);
        for (long chunk : occupied) {
            double baseline = baseline(seed, chunk);
            double[] nearby = contributions.get(chunk);
            double target = nearby == null ? baseline : StabilitySolver.target(baseline, nearby);
            var old = fields.get(chunk);
            double value = old == null ? target : StabilitySolver.step(old.value(), target);
            fields.put(chunk, new Field(value, StabilitySolver.safe(old != null && old.safe(), value), poweredAnchors.getOrDefault(chunk, 0)));
        }
        occupied.clear();
        contributions.clear();
        poweredAnchors.clear();
    }

    public static void onChunkUnload(net.neoforged.neoforge.event.level.ChunkEvent.Unload event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var service = LEVELS.get(level);
        if (service == null) return;
        long chunk = event.getChunk().getPos().toLong();
        service.fields.remove(chunk);
        service.occupied.remove(chunk);
    }

    static double baseline(long seed, long chunk) {
        return .2 + .15 * new java.util.SplittableRandom(seed ^ chunk).nextDouble();
    }

    public static boolean researchAllowed(ServerLevel level, BlockPos pos) {
        if (!hasField(level) || dev.industrialthreshold.expedition.OriginJourney.pocket(level,pos)) return true;
        if (level.getGameTime() % AnchorFieldSample.PERIOD == 0) forLevel(level).occupied.add(ChunkPos.asLong(pos));
        var field = forLevel(level).fields.get(ChunkPos.asLong(pos));
        return field != null && field.safe();
    }

    boolean permitsShift(long chunk) {
        var field = fields.get(chunk);
        return field != null && !field.safe() && field.poweredAnchors() == 0
                && !contributions.containsKey(chunk);
    }

    public static Field at(ServerLevel level, BlockPos pos) {
        if (dev.industrialthreshold.expedition.OriginJourney.pocket(level,pos)) return new Field(1,true,0);
        long chunk = ChunkPos.asLong(pos);
        return forLevel(level).fields.getOrDefault(chunk, new Field(baseline(fieldSeed(level), chunk), false, 0));
    }
}
