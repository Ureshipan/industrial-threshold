package dev.industrialthreshold.research;

import dev.industrialthreshold.core.IndustrialThreshold;
import java.util.Map;
import java.util.Set;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(IndustrialThreshold.ID)
@PrefixGameTestTemplate(false)
public final class ResearchArchiveTests {
    @GameTest(template = "bench")
    public static void futureLaboratorySaveIsPreserved(GameTestHelper test) {
        var pos = new net.minecraft.core.BlockPos(1, 1, 1);
        test.setBlock(pos, IndustrialThreshold.LAB.get());
        var level = test.getLevel();
        var lab = (dev.industrialthreshold.machine.LaboratoryEntity)level.getBlockEntity(test.absolutePos(pos));
        var tag = new CompoundTag();
        tag.putInt("LabVersion", 99);
        tag.putString("Extra", "preserved");
        lab.loadCustomOnly(tag, level.registryAccess());
        test.assertTrue(lab.receiveEnergy(5000, false) == 0, "invalid laboratory accepted energy");
        var saved = lab.saveWithoutMetadata(level.registryAccess());
        test.assertTrue(saved.getInt("LabVersion") == 99 && saved.getString("Extra").equals("preserved"), "discarded unknown data");
        test.succeed();
    }

    @GameTest(template = "bench")
    public static void oldDiscoveryArchiveRoundTrip(GameTestHelper test) {
        var registries = test.getLevel().registryAccess();
        var legacy = new CompoundTag();
        legacy.putInt("SchemaVersion", 1);
        legacy.putLongArray("Sectors", new long[]{-73});
        var archive = DiscoveryClaims.load(legacy, registries);
        var sample = Set.of(-73L);
        var analysis = new ResearchDefinition("industrial_threshold:test", Set.of(), 25000, 600,
                Map.of("industrial_threshold:signal", 1), "industrial_threshold:test_result");
        test.assertTrue(archive.reserve(analysis, sample), "lost v1 sample");
        test.assertTrue(!archive.reserve(analysis, sample), "accepted identical sample twice");
        test.assertTrue(archive.complete(analysis.id(), analysis.unlock()), "lost first commit");
        var restored = DiscoveryClaims.load(archive.save(new CompoundTag(), registries), registries);
        test.assertTrue(restored.unlocked(analysis.unlock()) && !restored.usable(-73), "lost research state");
        test.assertTrue(!restored.complete(analysis.id(), "industrial_threshold:other"), "repeated commit changed effect");
        test.succeed();
    }
}
