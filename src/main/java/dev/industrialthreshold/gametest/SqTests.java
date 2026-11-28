package dev.industrialthreshold.gametest;

import com.mojang.logging.LogUtils;
import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.machine.BenchEntity;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@PrefixGameTestTemplate(false)
public final class SqTests {
    @GameTest(templateNamespace = IndustrialThreshold.ID, template = "bench", timeoutTicks = 1400)
    public static void isotopeCapped(GameTestHelper h) { measure(h, "isotope_capsule_sqc", 1000); }

    @GameTest(templateNamespace = IndustrialThreshold.ID, template = "bench", timeoutTicks = 1400)
    public static void plutoniumUncapped(GameTestHelper h) { measure(h, "plutonium_capsule_sqc", 100000); }

    @GameTest(templateNamespace = IndustrialThreshold.ID, template = "bench", timeoutTicks = 1400)
    public static void isotopeUncapped(GameTestHelper h) { measure(h, "isotope_capsule_sqc", 100000); }

    @GameTest(templateNamespace = IndustrialThreshold.ID, template = "bench", timeoutTicks = 1400)
    public static void plutoniumCapped(GameTestHelper h) { measure(h, "plutonium_capsule_sqc", 1000); }

    private static void measure(GameTestHelper h, String capsule, int limit) {
        var level = h.getLevel();
        var base = new BlockPos(0, 1, 0);
        installRtg(h, base, capsule);

        h.setBlock(base.east(), IndustrialThreshold.SINK.get());
        var sink = (BenchEntity) level.getBlockEntity(h.absolutePos(base.east()));
        var settings = new CompoundTag();
        settings.putInt("Limit", limit);
        sink.loadCustomOnly(settings, level.registryAccess());
        class Window {
            final int[] samples = new int[1200];
            int count;
            long initial;
            long previous;
            long start;

            void begin() {
                initial = previous = sink.stored();
                start = System.nanoTime();
            }

            void sample() {
                long now = sink.stored();
                int delta = Math.toIntExact(now - previous);
                h.assertTrue(delta > 0 && delta <= limit, "invalid received FE/t: " + delta);
                samples[count++] = delta;
                previous = now;
                if (count == samples.length) {
                    double tps = count * 1e9 / (System.nanoTime() - start);
                    Arrays.sort(samples);
                    LogUtils.getLogger().info("SQ_MEASURE seed={} capsule={} limit={} samples={} start={} end={} total={} avg={} p95={} min={} max={} zeros=0 ticksPerSecond={}",
                            level.getSeed(), capsule, limit, count, initial, now, now - initial,
                            (now - initial) / (double) count, samples[1139], samples[0], samples[count - 1], tps);
                    h.setBlock(base, Blocks.AIR);
                }
            }

            void verifyOff() {
                h.assertTrue(count == samples.length && sink.stored() == previous, "FE after disconnect");
                LogUtils.getLogger().info("SQ_DISCONNECTED capsule={} limit={} stored={}", capsule, limit, previous);
            }
        }
        var window = new Window();
        h.startSequence().thenExecuteAfter(40, window::begin).thenIdle(1)
                .thenExecuteFor(window.samples.length, window::sample)
                .thenExecuteAfter(5, window::verifyOff).thenSucceed();
    }
    static void installRtg(GameTestHelper h, BlockPos base, String capsule) {
        var level = h.getLevel();
        var rtg = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath("nuclearsq", "rtg_sqc")).orElseThrow();
        h.setBlock(base.above(), rtg.defaultBlockState().setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
        h.setBlock(base, rtg);
        var fuel = BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath("nuclearsq", capsule)).orElseThrow();
        var fuelTag = new CompoundTag();
        fuelTag.put("capsule", new ItemStack(fuel).save(level.registryAccess()));
        level.getBlockEntity(h.absolutePos(base)).loadCustomOnly(fuelTag, level.registryAccess());
    }
}
