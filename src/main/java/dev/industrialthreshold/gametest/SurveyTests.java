package dev.industrialthreshold.gametest;

import com.mojang.logging.LogUtils;
import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.expedition.ThresholdTravel;
import java.util.HexFormat;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@PrefixGameTestTemplate(false)
public final class SurveyTests {
    @GameTest(templateNamespace = IndustrialThreshold.ID, template = "bench")
    public static void surveyLevelZero(GameTestHelper test) throws NoSuchAlgorithmException {
        var level = test.getLevel().getServer().getLevel(ThresholdTravel.LEVEL_ZERO);
        test.assertTrue(level != null, "Level 0 missing");
        String mode = System.getProperty("industrial_threshold.survey");
        int[] chunks = {-129,-128,-5,-4,-1,0,1,3,4,127,128};
        byte[][] hashes = new byte[chunks.length][];
        var marker = new BlockPos(-2044,65,4);
        for (int i = 0; i < chunks.length; i++) {
            int index = mode.equals("reverse") ? chunks.length-1-i : i;
            var chunk = level.getChunk(chunks[index],0);
            var hash = MessageDigest.getInstance("SHA-256");
            var pos = new BlockPos.MutableBlockPos();
            for (int x=0; x<16; x++) for (int z=0; z<16; z++) for (int y=63; y<=70; y++) {
                pos.set(chunk.getPos().getMinBlockX()+x,y,z);
                if (pos.equals(marker)) continue;
                int id = Block.getId(chunk.getBlockState(pos));
                hash.update((byte)(id >>> 24));
                hash.update((byte)(id >>> 16));
                hash.update((byte)(id >>> 8));
                hash.update((byte)id);
            }
            hashes[index] = hash.digest();
        }
        if (mode.equals("restart")) {
            test.assertTrue(level.getBlockState(marker).is(Blocks.EMERALD_BLOCK), "marker lost after restart");
        } else {
            test.assertTrue(level.getBlockState(marker).isAir(), "unexpected occupied room centre");
            if (mode.equals("forward")) level.setBlockAndUpdate(marker, Blocks.EMERALD_BLOCK.defaultBlockState());
        }
        var combined = MessageDigest.getInstance("SHA-256");
        for (byte[] hash : hashes) combined.update(hash);
        LogUtils.getLogger().info("M1_SURVEY mode={} digest={}",mode,HexFormat.of().formatHex(combined.digest()));
        test.succeed();
    }
}
