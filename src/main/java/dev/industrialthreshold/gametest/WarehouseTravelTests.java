package dev.industrialthreshold.gametest;

import com.mojang.logging.LogUtils;
import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.expedition.ThresholdTravel;
import dev.industrialthreshold.research.DiscoveryClaims;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@PrefixGameTestTemplate(false)
public final class WarehouseTravelTests {
    @GameTest(templateNamespace = IndustrialThreshold.ID, template = "bench")
    public static void warehouseEvacuation(GameTestHelper test) {
        var home = test.getLevel();
        var server = home.getServer();
        var warehouse = server.getLevel(ThresholdTravel.LEVEL_ONE);
        var player = SurvivalPlayers.join(test);
        try {
            player.teleportTo(warehouse, 4.5, 65, 4.5, 0, 0);
            player.hasChangedDimension();
            player.getInventory().add(new ItemStack(Items.EMERALD, 3));
            var commands = server.getCommands();
            commands.performPrefixedCommand(player.createCommandSourceStack(), "industrial_threshold return");
            test.assertTrue(player.level() == warehouse, "warehouse allowed a normal portal return");
            commands.performPrefixedCommand(player.createCommandSourceStack(), "industrial_threshold evacuate");
            test.assertTrue(player.level() == home, "evacuation failed without home anchor");
            test.assertTrue(player.getInventory().countItem(Items.EMERALD) == 3, "evacuation lost cargo");
            test.assertTrue(DiscoveryClaims.get(home).evacuationCount(player.getUUID()) == 1, "evacuation count");
        } finally {
            server.getPlayerList().remove(player);
        }
        LogUtils.getLogger().info("M4_EVACUATION_VERIFIED");
        test.succeed();
    }
}
