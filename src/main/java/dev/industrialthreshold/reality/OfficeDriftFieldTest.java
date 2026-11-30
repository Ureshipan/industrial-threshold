package dev.industrialthreshold.reality;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import dev.industrialthreshold.core.IndustrialThreshold;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(IndustrialThreshold.ID)
@PrefixGameTestTemplate(false)
public final class OfficeDriftFieldTest {
    @GameTest(template = "bench")
    public static void onlyMeasuredUnstabilizedChunksCanShift(GameTestHelper test) {
        var service = new StabilityService();
        var anchor = new BlockPos(8, 65, 8);
        long chunk = ChunkPos.asLong(anchor);
        test.assertFalse(service.permitsShift(chunk), "missing or powered field allowed a shift");
        service.recordAnchor(anchor, 32, 0);
        service.advance(113);
        test.assertTrue(service.permitsShift(chunk), "unstabilized measured field blocked a shift");
        service.recordAnchor(anchor, 32, 1);
        test.assertFalse(service.permitsShift(chunk), "missing or powered field allowed a shift");
        for (int i = 0; i < 12; i++) {
            service.recordAnchor(anchor, 32, 1);
            service.advance(113);
        }
        service.recordAnchor(anchor, 32, 0);
        service.advance(113);
        test.assertFalse(service.permitsShift(chunk), "a recently depowered safe field still protects its fixtures");
        service.advance(113);
        test.assertFalse(service.permitsShift(chunk), "unobserved chunks have no reliable field sample");
        test.succeed();
    }
}
