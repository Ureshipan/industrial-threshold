package dev.industrialthreshold.gametest;

import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.entity.PhaseWatcher;
import dev.industrialthreshold.expedition.ThresholdTravel;
import dev.industrialthreshold.machine.ThresholdEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@PrefixGameTestTemplate(false)
public final class WatcherBehaviour {
    @GameTest(templateNamespace = IndustrialThreshold.ID, template = "bench", timeoutTicks = 600)
    public static void watcherBehaviour(GameTestHelper test) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var home = test.getLevel();
        var remote = home.getServer().getLevel(ThresholdTravel.LEVEL_ZERO);
        var portalPos = new BlockPos(263, 196, 264);
        home.setChunkForced(16, 16, true);
        remote.setChunkForced(62,62,true);
        remote.setChunkForced(63,62,true);
        home.setBlockAndUpdate(portalPos, IndustrialThreshold.THRESHOLD.get().defaultBlockState());
        ThresholdTests.frame(home,portalPos);
        var portal = (ThresholdEntity)home.getBlockEntity(portalPos);
        var charge = new CompoundTag();
        charge.putLong("Stored", 40_000_000);
        portal.loadCustomOnly(charge,home.registryAccess());
        test.assertTrue(portal.open(), "failed to open link for AI test");
        var player = SurvivalPlayers.join(test);
        player.setPos(263.5,196,265);
        ThresholdTravel.enter(player, portal);
        for (var pos : BlockPos.betweenClosed(new BlockPos(992,90,994), new BlockPos(1020,90,1005))) {
            remote.setBlockAndUpdate(pos,Blocks.STONE.defaultBlockState());
        }
        player.teleportTo(remote,1001.5,91,1000.5,0,0);
        // A graphical client acknowledges the cross-dimension position packet; this embedded connection has no client tick.
        player.hasChangedDimension();
        float health = player.getHealth();
        var watcher = IndustrialThreshold.WATCHER.get().create(remote);
        watcher.moveTo(1012.5,91,1000.5);
        watcher.setPersistenceRequired();
        test.assertTrue(watcher.phase() == PhaseWatcher.Phase.IDLE && remote.addFreshEntity(watcher), "failed to place idle watcher");
        test.startSequence()
                .thenWaitUntil(() -> test.assertTrue(watcher.phase() == PhaseWatcher.Phase.STALK, "waiting for stalking"))
                .thenExecuteAfter(50, () -> {
                    test.assertTrue(ThresholdTravel.hasOpenLink(player) && watcher.phase() == PhaseWatcher.Phase.STALK
                            && watcher.distanceTo(player) >= 9 && player.getHealth() == health, "watcher attacked connected explorer");
                    // Keep the gate open. The explorer is far beyond its local protection.
                })
                .thenWaitUntil(() -> test.assertTrue(watcher.phase() == PhaseWatcher.Phase.MANIFEST, "waiting for manifestation"))
                .thenWaitUntil(() -> test.assertTrue(watcher.phase() == PhaseWatcher.Phase.RETREAT && player.getHealth() < health,
                        "watcher failed to approach, strike and retreat: phase=" + watcher.phase()
                                + " range=" + watcher.distanceTo(player) + " health=" + player.getHealth()))
                .thenExecute(() -> {
                    test.assertTrue(ThresholdTravel.hasOpenLink(player), "gate closed before the remote strike");
                    var anchor = player.blockPosition().below();
                    remote.setBlockAndUpdate(anchor, IndustrialThreshold.ANCHOR.get().defaultBlockState());
                    var bank = new CompoundTag();
                    bank.putLong("Stored", 10_000_000L);
                    remote.getBlockEntity(anchor).loadCustomOnly(bank, remote.registryAccess());
                })
                .thenWaitUntil(() -> test.assertTrue(dev.industrialthreshold.reality.StabilityService.at(remote,player.blockPosition()).safe(),
                        "powered shelter did not establish a safe field"))
                .thenExecute(() -> player.setHealth(player.getMaxHealth()))
                .thenExecuteAfter(130, () -> {
                    test.assertTrue(watcher.phase() == PhaseWatcher.Phase.RETREAT && player.getHealth() == player.getMaxHealth(),
                            "powered shelter failed to protect the explorer");
                    watcher.discard();
                    home.getServer().getPlayerList().remove(player);
                    remote.setChunkForced(62,62,false);
                    remote.setChunkForced(63,62,false);
                    home.setChunkForced(16,16,false);
                    com.mojang.logging.LogUtils.getLogger().info("M3_WATCHER_AI_VERIFIED");
                }).thenSucceed();
    }
}
