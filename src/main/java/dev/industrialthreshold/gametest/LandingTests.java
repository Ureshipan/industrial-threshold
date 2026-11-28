package dev.industrialthreshold.gametest;

import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.expedition.ThresholdTravel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(IndustrialThreshold.ID)
@PrefixGameTestTemplate(false)
public final class LandingTests {
    @GameTest(template = "bench")
    public static void evacuationCooldownSurvivesRespawn(GameTestHelper test) {
        var player = test.makeMockServerPlayerInLevel();
        var players = test.getLevel().getServer().getPlayerList();
        long expiry = test.getLevel().getGameTime() + 5500;
        String key = "industrial_threshold:next_entry_tick";
        player.getPersistentData().putLong(key, expiry);
        var respawned = players.respawn(player, false, net.minecraft.world.entity.Entity.RemovalReason.KILLED);
        try {
            test.assertTrue(respawned != player && respawned.getUUID().equals(player.getUUID()), "player did not respawn");
            test.assertTrue(respawned.getPersistentData().getLong(key) == expiry, "respawn changed evacuation cooldown");
        } finally {
            players.remove(respawned);
        }
        test.succeed();
    }

    @GameTest(template = "bench")
    public static void obstructedReturnUsesNearbyFloor(GameTestHelper test) {
        var pos = new BlockPos(1,1,1);
        test.setBlock(pos.below(), Blocks.STONE);
        test.setBlock(pos.east().below(), Blocks.STONE);
        var level = test.getLevel();
        var center = test.absolutePos(pos);
        test.assertTrue(ThresholdTravel.landingNear(level, center).orElseThrow().equals(center), "clear return");
        test.setBlock(pos.above(), Blocks.STONE);
        var replacement = ThresholdTravel.landingNear(level, center).orElseThrow();
        test.assertTrue(!replacement.equals(center) && level.isEmptyBlock(replacement.above()), "blocked headroom");
        test.assertTrue(level.getBlockState(center.above()).is(Blocks.STONE), "obstruction was changed");
        test.succeed();
    }
}
