package dev.industrialthreshold.gametest;

import com.mojang.logging.LogUtils;
import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.expedition.ThresholdTravel;
import dev.industrialthreshold.machine.ThresholdController;
import dev.industrialthreshold.machine.ThresholdEntity;
import dev.industrialthreshold.research.AnomalySample;
import dev.industrialthreshold.research.DiscoveryClaims;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@PrefixGameTestTemplate(false)
public final class SqFieldExpedition {
    @GameTest(templateNamespace = IndustrialThreshold.ID, template = "bench", timeoutTicks = 20000)
    public static void poweredFieldExpedition(GameTestHelper test) {
        var home = test.getLevel();
        var remote = home.getServer().getLevel(ThresholdTravel.LEVEL_ZERO);
        var start = new BlockPos(1, 1, 1);
        var lab = new BlockPos(3, 1, 1);
        test.setBlock(start, IndustrialThreshold.THRESHOLD.get());
        test.setBlock(lab, IndustrialThreshold.LAB.get());
        for (var pos : java.util.List.of(start, lab)) SqTests.installRtg(test, pos.above(), "plutonium_capsule_sqc");
        var portal = (ThresholdEntity)home.getBlockEntity(test.absolutePos(start));
        var archive = DiscoveryClaims.get(home);
        class Expedition {
            ServerPlayer player;
            FieldWalk walk;

            void use(BlockPos target) {
                var pos = test.absolutePos(target);
                test.assertTrue(player.canInteractWithBlock(pos, 0), "device " + pos + " out of reach at " + player.position() + " in " + player.level().dimension());
                var hit = new BlockHitResult(pos.getCenter(), Direction.SOUTH, pos, false);
                player.gameMode.useItemOn(player, home, player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
            }

            void enter() {
                player = SurvivalPlayers.join(test);
                var pos = test.absolutePos(start.south());
                player.setPos(pos.getX() + .5, pos.getY(), pos.getZ() + .5);
                use(start);
                use(start);
                test.assertTrue(player.level() == remote && ThresholdTravel.hasOpenLink(player), "failed to enter on RTG power");
                player.hasChangedDimension();
                player.setItemInHand(InteractionHand.MAIN_HAND, IndustrialThreshold.SCANNER.toStack());
                walk = new FieldWalk(test, player);
            }

            void returnWithSamples() {
                home.getServer().getCommands().performPrefixedCommand(player.createCommandSourceStack(), "industrial_threshold return");
                test.assertTrue(player.level() == home && player.getInventory().countItem(IndustrialThreshold.SAMPLE.get()) == 3,
                        "lost player or samples during return");
                player.hasChangedDimension();
                LogUtils.getLogger().info("M3_FIELD_WALK blocks={} samples=3", walk.blocks());
            }

            void submit(String type) {
                var inventory = player.getInventory();
                for (int i = 0; i < 9; i++) {
                    var sample = AnomalySample.verify(inventory.getItem(i), remote, archive);
                    if (sample.isEmpty() || !sample.get().type().equals(IndustrialThreshold.ID + ":" + type)) continue;
                    inventory.selected = i;
                    use(lab);
                    test.assertTrue(player.getMainHandItem().isEmpty(), "lab rejected the collected " + type);
                    return;
                }
                test.fail("missing collected " + type);
            }

            void require(String effect) {
                test.assertTrue(archive.unlocked(IndustrialThreshold.ID + ":" + effect), "waiting for " + effect);
            }
        }
        var trip = new Expedition();
        test.startSequence().thenWaitUntil(() -> test.assertTrue(portal.state() == ThresholdController.State.READY, "charging"))
                .thenExecute(trip::enter)
                .thenWaitUntil(() -> test.assertTrue(trip.walk.tick(), "walking through Level 0"))
                .thenExecute(trip::returnWithSamples)
                .thenExecute(() -> trip.submit("signal")).thenWaitUntil(() -> trip.require("signal_record"))
                .thenExecute(() -> trip.submit("recurring_room")).thenWaitUntil(() -> trip.require("recurrence_record"))
                .thenExecute(() -> trip.submit("phase_trace")).thenWaitUntil(() -> trip.require("phase_suppressor"))
                .thenExecute(() -> {
                    home.getServer().getPlayerList().remove(trip.player);
                    LogUtils.getLogger().info("SQ_FIELD_RESEARCH_OK physicalRoute={} samples=3 research=3", trip.walk.blocks());
                }).thenSucceed();
    }
}
