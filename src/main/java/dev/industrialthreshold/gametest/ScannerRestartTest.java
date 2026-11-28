package dev.industrialthreshold.gametest;

import com.mojang.logging.LogUtils;
import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.worldgen.LevelZeroGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;

final class ScannerRestartTest {
    static void verify(GameTestHelper test, ServerLevel remote, boolean prepare) {
        var player = test.makeMockServerPlayerInLevel();
        try {
            player.setGameMode(GameType.SURVIVAL);
            player.setItemInHand(InteractionHand.MAIN_HAND, IndustrialThreshold.SCANNER.toStack());
            var inventory = player.getInventory();
            scan(player);
            test.assertTrue(inventory.countItem(IndustrialThreshold.SAMPLE.get()) == 0, "sample outside Level 0");
            var samples = new java.util.HashMap<String, ItemStack>();
            for (int sector = -3; sector < 0; sector++) {
                var plan = LevelZeroGenerator.plan(remote.getChunkSource().randomState(), sector * 64, 0);
                var site = plan.site();
                var position = new BlockPos(site.x(), 65, site.z());
                remote.getChunkAt(position);
                test.assertTrue(remote.isEmptyBlock(position) && remote.isEmptyBlock(position.above())
                        && remote.getBlockState(position.below()).isSolid(), "site inaccessible");
                player.teleportTo(remote, site.x() + .5, 65, site.z() + .5, 0, 0);
                if (prepare && sector == -3) {
                    for (int slot = 1; slot < inventory.items.size(); slot++) {
                        inventory.setItem(slot, new ItemStack(Items.STONE, 64));
                    }
                    scan(player);
                    test.assertTrue(inventory.countItem(IndustrialThreshold.SAMPLE.get()) == 0, "sample despite full inventory");
                    inventory.setItem(1, ItemStack.EMPTY);
                    player.getMainHandItem().use(remote, player, InteractionHand.MAIN_HAND);
                    test.assertTrue(inventory.countItem(IndustrialThreshold.SAMPLE.get()) == 0, "scan bypassed cooldown");
                }
                scan(player);
                test.assertTrue(inventory.countItem(IndustrialThreshold.SAMPLE.get()) == (prepare ? 1 : 0), "wrong sample count");
                if (prepare) {
                    var stack = inventory.getItem(1);
                    var tag = stack.get(DataComponents.CUSTOM_DATA).copyTag();
                    test.assertTrue(tag.getLong("LevelZeroSectorV1") == ChunkPos.asLong(sector, 0)
                            && tag.getString("SampleType").equals(IndustrialThreshold.ID + ":" + site.discovery().path), "wrong sample identity");
                    samples.put(tag.getString("SampleType"), stack.copy());
                    inventory.setItem(1, ItemStack.EMPTY);
                    scan(player);
                    test.assertTrue(inventory.countItem(IndustrialThreshold.SAMPLE.get()) == 0, "collected twice");
                }
            }
            var pages = dev.industrialthreshold.expedition.ExpeditionJournal.pages(player);
            for (var kind : dev.industrialthreshold.topology.SectorPlan.Discovery.values()) {
                var title = net.minecraft.network.chat.Component.translatable("sample.industrial_threshold." + kind.path).getString();
                test.assertTrue(pages.stream().anyMatch(page -> page.getString().startsWith(title)), "missing journal discovery " + kind);
            }
            var sectors = pages.get(1).getSiblings().stream().map(component -> component.getContents())
                    .filter(net.minecraft.network.chat.contents.TranslatableContents.class::isInstance)
                    .map(net.minecraft.network.chat.contents.TranslatableContents.class::cast)
                    .filter(label -> label.getKey().equals("journal.industrial_threshold.sector"))
                    .map(label -> java.util.List.of(label.getArgs())).toList();
            test.assertTrue(sectors.equals(java.util.List.of(java.util.List.of(-1, 0), java.util.List.of(-2, 0),
                    java.util.List.of(-3, 0))), "incorrect journal route " + sectors);
            if (prepare) LaboratoryRestartTest.start(test, player, samples);
            else LaboratoryRestartTest.restored(test);
            LogUtils.getLogger().info("M3_SCANNER_VERIFIED prepare={}", prepare);
        } finally {
            test.getLevel().getServer().getPlayerList().remove(player);
        }
    }

    private static void scan(ServerPlayer player) {
        player.getCooldowns().removeCooldown(IndustrialThreshold.SCANNER.get());
        player.getMainHandItem().use(player.level(), player, InteractionHand.MAIN_HAND);
    }
}
