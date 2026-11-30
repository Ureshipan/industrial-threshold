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
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@PrefixGameTestTemplate(false)
public final class SqFieldExpedition {
    @GameTest(templateNamespace = IndustrialThreshold.ID, template = "bench", timeoutTicks = 20000)
    public static void poweredFieldExpedition(GameTestHelper test) {
        var home = test.getLevel();
        var remote = home.getServer().getLevel(ThresholdTravel.LEVEL_ZERO);
        var start = new BlockPos(1, 1, 1);
        var lab = new BlockPos(3, 1, 1);
        var table = start.south(2);
        test.setBlock(table, Blocks.CRAFTING_TABLE);
        test.setBlock(start, IndustrialThreshold.THRESHOLD.get());
        ThresholdTests.frame(home,test.absolutePos(start));
        test.setBlock(lab, IndustrialThreshold.LAB.get());
        var gateway = start.west();
        test.setBlock(gateway, IndustrialThreshold.GATEWAY.get());
        for (var pos : java.util.List.of(start, lab, gateway)) SqTests.installRtg(test, pos.below(), "plutonium_capsule_sqc");
        var portal = (ThresholdEntity)home.getBlockEntity(test.absolutePos(start));
        var archive = DiscoveryClaims.get(home);
        class Expedition {
            ServerPlayer player;
            FieldWalk walk;
            FieldCombat combat;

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
                ThresholdTests.cross(player,test.absolutePos(start));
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
                LogUtils.getLogger().info("M3_FIELD_WALK blocks={} scans={} samples=3", walk.blocks(), walk.scans());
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

            void craftSuppressor() {
                var inventory = player.getInventory();
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.AMETHYST_SHARD, 3));
                for (int shard = 0; shard < 3; shard++) use(lab);
                test.assertTrue(inventory.countItem(IndustrialThreshold.PHASE_CRYSTAL.get()) == 3, "calibration lost crystals");
                inventory.add(new ItemStack(Items.COPPER_BLOCK, 2));
                inventory.add(new ItemStack(Items.IRON_INGOT, 3));
                inventory.add(new ItemStack(Items.REPEATER));
                use(table);
                test.assertTrue(player.containerMenu instanceof CraftingMenu, "workbench did not open");
                var menu = (CraftingMenu)player.containerMenu;
                var recipe = home.getRecipeManager().byKey(IndustrialThreshold.SUPPRESSOR.getId()).orElseThrow();
                menu.handlePlacement(false, recipe, player);
                test.assertTrue(menu.getSlot(0).getItem().is(IndustrialThreshold.SUPPRESSOR.asItem()), "missing workbench output");
                menu.clicked(0, 0, ClickType.QUICK_MOVE, player);
                player.closeContainer();
                test.assertTrue(inventory.countItem(IndustrialThreshold.SUPPRESSOR.asItem()) == 1
                        && inventory.countItem(IndustrialThreshold.PHASE_CRYSTAL.get()) == 0, "incorrect crafting inventory");
                LogUtils.getLogger().info("M3_FIELD_SUPPRESSOR_CRAFTED crystals=3 output=1");
            }

            void returnWithSuppressor() {
                var inventory = player.getInventory();
                int emptySlot = inventory.getFreeSlot();
                test.assertTrue(emptySlot >= 0 && emptySlot < 9, "expected free hotbar slot");
                inventory.selected = emptySlot;
                player.setShiftKeyDown(true);
                use(gateway);
                player.setShiftKeyDown(false);
                ThresholdTests.cross(player,test.absolutePos(start));
                test.assertTrue(player.level() == remote, "second entry failed");
                player.hasChangedDimension();
                inventory.add(IndustrialThreshold.GATEWAY.toStack());
                inventory.add(new ItemStack(Items.DIAMOND_SWORD));
                inventory.add(new ItemStack(Items.REDSTONE_BLOCK));
                combat = new FieldCombat(test, player);
                combat.deploy();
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
                .thenExecute(trip::craftSuppressor)
                .thenExecute(trip::returnWithSuppressor)
                .thenWaitUntil(() -> trip.combat.checkCharge())
                .thenExecute(() -> trip.combat.beginFight())
                .thenWaitUntil(() -> test.assertTrue(trip.combat.fight(), "fighting watcher"))
                .thenExecute(() -> {
                    home.getServer().getPlayerList().remove(trip.player);
                    LogUtils.getLogger().info("SQ_FIELD_RESEARCH_OK physicalRoute={} samples=3 research=3", trip.walk.blocks());
                }).thenSucceed();
    }
}
