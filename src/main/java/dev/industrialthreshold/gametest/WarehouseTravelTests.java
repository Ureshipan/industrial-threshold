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
    @GameTest(templateNamespace = IndustrialThreshold.ID, template = "bench", timeoutTicks = 450)
    public static void warehouseDoor(GameTestHelper test) {
        var server = test.getLevel().getServer();
        var offices = server.getLevel(ThresholdTravel.LEVEL_ZERO);
        var warehouse = server.getLevel(ThresholdTravel.LEVEL_ONE);
        var player = SurvivalPlayers.join(test);
        var door = new net.minecraft.core.BlockPos(-28, 65, 36);
        var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
        player.setItemInHand(hand, IndustrialThreshold.PHASE_CRYSTAL.toStack());
        class Passage {
            void install(net.minecraft.server.level.ServerLevel level) {
                var block = net.minecraft.world.level.block.Blocks.IRON_DOOR.defaultBlockState();
                level.setBlockAndUpdate(door, block);
                level.setBlockAndUpdate(door.above(), block.setValue(net.minecraft.world.level.block.DoorBlock.HALF,
                        net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));
            }
            void activate() {
                var hit = new net.minecraft.world.phys.BlockHitResult(door.getCenter(), net.minecraft.core.Direction.SOUTH, door, false);
                player.gameMode.useItemOn(player, player.serverLevel(), player.getMainHandItem(), hand, hit);
            }
        }
        var passage = new Passage();
        passage.install(offices);
        player.teleportTo(offices, door.getX()+.5, 65, door.getZ()+1.5, 0, 0);
        player.hasChangedDimension();
        passage.activate();
        test.startSequence().thenWaitUntil(() -> test.assertTrue(player.level() == warehouse, "door failed to load warehouse"))
                .thenExecute(() -> {
                    player.hasChangedDimension();
                    player.setPos(door.getX()+.5, 65, door.getZ()+1.5);
                    passage.install(warehouse);
                    passage.activate();
                }).thenIdle(5)
                .thenExecute(() -> test.assertTrue(player.level() == warehouse, "door cooldown bypassed"))
                .thenIdle(20).thenExecute(passage::activate)
                .thenWaitUntil(() -> test.assertTrue(player.level() == offices, "return door failed"))
                .thenExecute(() -> {
                    test.assertTrue(player.getMainHandItem().is(IndustrialThreshold.PHASE_CRYSTAL.get()), "crystal consumed");
                    var route = dev.industrialthreshold.expedition.ExpeditionJournal.pages(player).get(1);
                    var labels = route.getSiblings().stream().map(part -> part.getContents())
                            .filter(net.minecraft.network.chat.contents.TranslatableContents.class::isInstance)
                            .map(net.minecraft.network.chat.contents.TranslatableContents.class::cast)
                            .filter(label -> !label.getKey().endsWith(".tick")).toList();
                    test.assertTrue(labels.stream().map(label -> label.getKey()).toList().equals(java.util.List.of(
                            "journal.industrial_threshold.sector", "journal.industrial_threshold.warehouse",
                            "journal.industrial_threshold.sector")), "lost route across levels");
                    test.assertTrue(labels.stream().allMatch(label -> java.util.Arrays.equals(label.getArgs(), new Object[]{-1, 0})),
                            "wrong coordinates in warehouse route");
                    server.getPlayerList().remove(player);
                    LogUtils.getLogger().info("M4_DOOR_ROUNDTRIP_VERIFIED");
                }).thenSucceed();
    }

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
