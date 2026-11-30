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
    private static final java.util.UUID SURVEY_PLAYER = java.util.UUID.fromString("de13fc7c-03ec-43d2-a4ca-5f9f1627f74e");

    @GameTest(templateNamespace = IndustrialThreshold.ID, template = "bench", timeoutTicks = 1800)
    public static void warehousePower(GameTestHelper test) {
        var home = test.getLevel();
        var server = home.getServer();
        var office = server.getLevel(ThresholdTravel.LEVEL_ZERO);
        var warehouse = server.getLevel(ThresholdTravel.LEVEL_ONE);
        var pos = test.absolutePos(new net.minecraft.core.BlockPos(1, 1, 1));
        var receiver = new net.minecraft.core.BlockPos(24, 65, 23);
        var player = SurvivalPlayers.join(test);
        var block = IndustrialThreshold.GATEWAY.get().defaultBlockState();
        home.setBlockAndUpdate(pos, block);
        office.setBlockAndUpdate(receiver, block);
        warehouse.setBlockAndUpdate(receiver, block);
        player.setShiftKeyDown(true);
        class Pair {
            void use(net.minecraft.server.level.ServerLevel level, net.minecraft.core.BlockPos at) {
                player.teleportTo(level, at.getX()+.5, at.getY(), at.getZ()+1.5, 0, 0);
                player.hasChangedDimension();
                var hit = new net.minecraft.world.phys.BlockHitResult(at.getCenter(), net.minecraft.core.Direction.SOUTH, at, false);
                player.gameMode.useItemOn(player, level, player.getMainHandItem(), net.minecraft.world.InteractionHand.MAIN_HAND, hit);
            }
        }
        var pairing = new Pair();
        pairing.use(home, pos);
        pairing.use(warehouse, receiver);
        var sender = (dev.industrialthreshold.machine.GatewayEntity)home.getBlockEntity(pos);
        var saved = sender.saveWithoutMetadata(home.registryAccess());
        test.assertTrue(ThresholdTravel.LEVEL_ONE.location().toString().equals(saved.getString("RemoteDimension")), "warehouse address not persisted");
        sender.loadCustomOnly(saved, home.registryAccess());
        test.assertTrue(sender.receiveEnergy(10000, false) == 10000, "home gateway rejected test charge");
        var labPos = receiver.north(3);
        var archive = DiscoveryClaims.get(warehouse);
        var registry = warehouse.registryAccess().registryOrThrow(dev.industrialthreshold.research.ResearchRegistry.KEY);
        var node = registry.get(net.minecraft.resources.ResourceLocation.parse("industrial_threshold:communications_node"));
        test.assertTrue(node != null && node.warehouseAnchors() == 2, "missing two-anchor research");
        int[] paused = new int[1];
        test.startSequence().thenWaitUntil(() -> test.assertTrue(
                ((dev.industrialthreshold.machine.GatewayEntity)warehouse.getBlockEntity(receiver)).getEnergyStored() == 9000,
                "warehouse missing delivered FE"))
                .thenExecute(() -> {
                    test.assertTrue(sender.getEnergyStored() == 0, "sender retained transferred charge");
                    test.assertTrue(((dev.industrialthreshold.machine.GatewayEntity)office.getBlockEntity(receiver)).getEnergyStored() == 0,
                            "delivered to same coordinates in Level 0");
                    test.assertTrue(!dev.industrialthreshold.reality.StabilityService.researchAllowed(warehouse, receiver),
                            "unpowered warehouse permitted research");
                    for (var anchor : java.util.List.of(receiver.east(), receiver.west()))
                        warehouse.setBlockAndUpdate(anchor, IndustrialThreshold.ANCHOR.get().defaultBlockState());
                }).thenExecuteFor(210, () -> sender.receiveEnergy(200000, false))
                .thenExecute(() -> {
                    test.assertTrue(dev.industrialthreshold.reality.StabilityService.at(warehouse, receiver).poweredAnchors() == 2,
                            "warehouse must see two fully powered anchors");
                    for (var anchor : java.util.List.of(receiver.east(), receiver.west())) {
                        var device = (dev.industrialthreshold.machine.AnchorEntity)warehouse.getBlockEntity(anchor);
                        test.assertTrue(device.controller().paid() == device.controller().requiredPower(), "anchor underpaid");

                    }
                    test.assertTrue(dev.industrialthreshold.reality.StabilityService.researchAllowed(warehouse, receiver),
                            "two powered warehouse anchors did not stabilize sector");
                    warehouse.setBlockAndUpdate(receiver.north(), IndustrialThreshold.PORT.get().defaultBlockState());
                    warehouse.setBlockAndUpdate(receiver.north(2), IndustrialThreshold.PORT.get().defaultBlockState());
                    warehouse.setBlockAndUpdate(labPos, IndustrialThreshold.LAB.get().defaultBlockState());
                    for (String prerequisite : node.prerequisites()) archive.complete(prerequisite, "industrial_threshold:phase_suppressor");
                    player.setShiftKeyDown(false);
                    pairing.use(warehouse, labPos);
                    var savedLab = warehouse.getBlockEntity(labPos).saveWithoutMetadata(warehouse.registryAccess());
                    test.assertTrue(savedLab.getString("Research").equals(node.id()) && savedLab.getInt("WarehouseAnchors") == 2,
                            "empty-hand interaction did not start communications research");
                    warehouse.removeBlock(receiver.east(), false);
                }).thenExecuteFor(45, () -> sender.receiveEnergy(200000, false))
                .thenExecute(() -> {
                    var lab = warehouse.getBlockEntity(labPos);
                    var snapshot = lab.saveWithoutMetadata(warehouse.registryAccess());
                    paused[0] = snapshot.getInt("Remaining");
                    test.assertTrue(paused[0] > 0, "lost pending work");
                    lab.loadCustomOnly(snapshot, warehouse.registryAccess());
                }).thenExecuteFor(30, () -> sender.receiveEnergy(200000, false))
                .thenExecute(() -> {
                    var snapshot = warehouse.getBlockEntity(labPos).saveWithoutMetadata(warehouse.registryAccess());
                    test.assertTrue(snapshot.getInt("Remaining") == paused[0], "one anchor advanced research");
                    warehouse.setBlockAndUpdate(receiver.east(), IndustrialThreshold.ANCHOR.get().defaultBlockState());
                }).thenExecuteFor(node.durationTicks() + 70, () -> sender.receiveEnergy(200000, false))
                .thenExecute(() -> {
                    test.assertTrue(archive.finished(node.id()) && archive.unlocked(node.unlock()), "communications research failed to resume");
                    LogUtils.getLogger().info("M4_COMMUNICATIONS_NODE_VERIFIED");
                    warehouse.removeBlock(receiver.east(), false);
                    warehouse.removeBlock(receiver.west(), false);
                }).thenWaitUntil(() -> test.assertTrue(!dev.industrialthreshold.reality.StabilityService.researchAllowed(warehouse, receiver),
                        "warehouse remained safe after removal"))
                .thenExecute(() -> {
                    test.assertTrue(dev.industrialthreshold.reality.StabilityService.at(warehouse, receiver).poweredAnchors() == 0,
                            "warehouse retained disconnected anchors");
                    server.getPlayerList().remove(player);
                    LogUtils.getLogger().info("M4_WAREHOUSE_ANCHORS_VERIFIED anchors=2 safeAfterRemoval=false");
                    LogUtils.getLogger().info("M4_WAREHOUSE_POWER_VERIFIED sent=10000 received=9000");
                }).thenSucceed();
    }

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
            void install(net.minecraft.server.level.ServerLevel level, net.minecraft.core.BlockPos at) {
                var block = net.minecraft.world.level.block.Blocks.IRON_DOOR.defaultBlockState();
                level.setBlockAndUpdate(at, block);
                level.setBlockAndUpdate(at.above(), block.setValue(net.minecraft.world.level.block.DoorBlock.HALF,
                        net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));
            }
            boolean obstructionShown() {
                return dev.industrialthreshold.expedition.ExpeditionJournal.pages(player).stream()
                        .flatMap(page -> page.getSiblings().stream())
                        .anyMatch(part -> part.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents label
                                && label.getKey().equals("door.industrial_threshold.obstructed"));
            }
            void activate(net.minecraft.core.BlockPos at) {
                var hit = new net.minecraft.world.phys.BlockHitResult(at.getCenter(), net.minecraft.core.Direction.SOUTH, at, false);
                player.gameMode.useItemOn(player, player.serverLevel(), player.getMainHandItem(), hand, hit);
            }
        }
        var passage = new Passage();
        var distant = door.east(7);
        var endpoint = distant.west(128);
        passage.install(offices, door);
        player.teleportTo(offices, door.getX()+.5, 65, door.getZ()+1.5, 0, 0);
        player.hasChangedDimension();
        passage.activate(door);
        test.startSequence().thenWaitUntil(() -> test.assertTrue(player.level() == warehouse, "door failed to load warehouse"))
                .thenExecute(() -> {
                    player.hasChangedDimension();
                    player.setPos(door.getX()+.5, 65, door.getZ()+1.5);
                    passage.install(warehouse, door);
                    passage.activate(door);
                }).thenIdle(5)
                .thenExecute(() -> test.assertTrue(player.level() == warehouse, "door cooldown bypassed"))
                .thenIdle(20).thenExecute(() -> passage.activate(door))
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
                    test.assertTrue(labels.stream().allMatch(label -> java.util.Arrays.equals(label.getArgs(), new Object[]{dev.industrialthreshold.expedition.ExpeditionJournal.sectorCode(net.minecraft.world.level.ChunkPos.asLong(-1,0))})),
                            "wrong coordinates in warehouse route");
                    var pages = dev.industrialthreshold.expedition.ExpeditionJournal.pages(player);
                    for (String direction : java.util.List.of("door_to_warehouses", "door_to_offices")) {
                        test.assertTrue(pages.stream().filter(page -> page.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents title
                                && title.getKey().equals("journal.industrial_threshold." + direction)).count() == 1, "missing directed observation: " + direction);
                    }
                    offices.removeBlock(door, false);
                    var updated = dev.industrialthreshold.expedition.ExpeditionJournal.pages(player);
                    test.assertTrue(updated.stream().flatMap(page -> page.getSiblings().stream()).anyMatch(part ->
                            part.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents label
                            && label.getKey().equals("journal.industrial_threshold.door_stale")), "missing door still shown as fresh");
                }).thenIdle(20).thenExecute(() -> {
                    passage.install(offices, distant);
                    player.setPos(distant.getX()+.5, 65, distant.getZ()+1.5);
                    passage.activate(distant);
                }).thenWaitUntil(() -> test.assertTrue(player.level() == warehouse, "distant route did not open"))
                .thenExecute(() -> {
                    test.assertTrue(player.blockPosition().closerThan(endpoint, 6), "distant route landed in the wrong chunk");
                    player.hasChangedDimension();
                    passage.install(warehouse, endpoint);
                    player.setPos(endpoint.getX()+.5, 65, endpoint.getZ()+1.5);
                }).thenIdle(20).thenExecute(() -> passage.activate(endpoint))
                .thenWaitUntil(() -> test.assertTrue(player.level() == offices, "distant return failed"))
                .thenExecute(() -> {
                    test.assertTrue(player.blockPosition().closerThan(distant, 6), "return missed original door");
                    player.hasChangedDimension();
                    player.setPos(distant.getX()+.5, 65, distant.getZ()+1.5);
                    for (var pos : net.minecraft.core.BlockPos.betweenClosed(endpoint.offset(-4, -3, -4), endpoint.offset(4, 3, 4)))
                        warehouse.setBlockAndUpdate(pos, net.minecraft.world.level.block.Blocks.BRICKS.defaultBlockState());
                }).thenIdle(20).thenExecute(() -> passage.activate(distant))
                .thenWaitUntil(() -> test.assertTrue(passage.obstructionShown(), "blocked destination not marked in journal"))
                .thenExecute(() -> {
                    test.assertTrue(player.level() == offices && player.getMainHandItem().is(IndustrialThreshold.PHASE_CRYSTAL.get()),
                            "blocked transition moved the traveler or consumed the crystal");
                    for (var pos : net.minecraft.core.BlockPos.betweenClosed(endpoint.offset(-4, -3, -4), endpoint.offset(4, 3, 4)))
                        test.assertTrue(warehouse.getBlockState(pos).is(net.minecraft.world.level.block.Blocks.BRICKS), "door overwrote obstruction");
                    warehouse.removeBlock(endpoint, false);
                    warehouse.removeBlock(endpoint.above(), false);
                    passage.activate(distant);
                }).thenWaitUntil(() -> test.assertTrue(player.level() == warehouse, "cleared route did not reopen"))
                .thenExecute(() -> {
                    test.assertTrue(player.blockPosition().equals(endpoint) && !passage.obstructionShown(),
                            "cleared route retained obstruction or missed the cleared landing");
                    server.getPlayerList().remove(player);
                    LogUtils.getLogger().info("M4_DOOR_ROUNDTRIP_VERIFIED");
                }).thenSucceed();
    }

    @GameTest(templateNamespace = IndustrialThreshold.ID, template = "bench", timeoutTicks = 1800)
    public static void warehouseSurvey(GameTestHelper test) {
        var server = test.getLevel().getServer();
        var warehouse = server.getLevel(ThresholdTravel.LEVEL_ONE);
        var offices = server.getLevel(ThresholdTravel.LEVEL_ZERO);
        var player = SurvivalPlayers.join(test, SURVEY_PLAYER);
        var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
        var door = new net.minecraft.core.BlockPos(-28, 65, 36);
        var claims = DiscoveryClaims.get(warehouse);
        claims.complete("industrial_threshold:communications_node", "industrial_threshold:warehouse_communications");
        class Report {
            net.minecraft.nbt.CompoundTag data() {
                return player.getPersistentData().getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG)
                        .getCompound("industrial_threshold:journal_v1");
            }
            void open(boolean sneak) {
                player.setItemInHand(hand, IndustrialThreshold.JOURNAL.toStack());
                player.setShiftKeyDown(sneak);
                player.getMainHandItem().use(warehouse, player, hand);
                player.setShiftKeyDown(false);
            }
        }
        var report = new Report();
        player.teleportTo(warehouse, -27.5, 65, 37.5, 0, 0);
        player.hasChangedDimension();
        report.open(true);
        var survey = report.data().getCompound("WarehouseSurvey");
        test.assertTrue(survey.contains("Target") && !survey.getBoolean("Observed"), "survey was not assigned");
        long target = survey.getLong("Target");
        int x = net.minecraft.world.level.ChunkPos.getX(target) * 64 + 8;
        int z = net.minecraft.world.level.ChunkPos.getZ(target) * 64 + 8;
        test.assertTrue(survey.getBoolean("Scan"), "expected the seeded scanner assignment");
        player.setItemInHand(hand, IndustrialThreshold.SCANNER.toStack());
        player.getMainHandItem().use(warehouse, player, hand);
        test.assertTrue(!survey.getBoolean("Observed"), "scanned the target from the departure sector");
        var walk = new WarehouseWalk(test, player, new net.minecraft.core.BlockPos(x + 1, 65, z));
        test.startSequence().thenWaitUntil(() -> {
            player.connection.tick();
            walk.step(false);
        }).thenExecute(() -> {
            report.open(false);
            test.assertTrue(!survey.getBoolean("Observed"), "arriving completed an unmeasured survey");
            player.setItemInHand(hand, IndustrialThreshold.SCANNER.toStack());

            player.getMainHandItem().use(warehouse, player, hand);
            test.assertTrue(survey.getBoolean("Observed"), "scanner did not record warehouse reading");
            test.assertTrue(report.data().getLong("WarehouseReports") == 0, "reward issued before return");
        }).thenWaitUntil(() -> walk.step(true)).thenExecute(() -> {
            var block = net.minecraft.world.level.block.Blocks.IRON_DOOR.defaultBlockState();
            warehouse.setBlockAndUpdate(door, block);
            warehouse.setBlockAndUpdate(door.above(), block.setValue(net.minecraft.world.level.block.DoorBlock.HALF,
                    net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));
            player.setItemInHand(hand, IndustrialThreshold.PHASE_CRYSTAL.toStack());
            player.gameMode.useItemOn(player, warehouse, player.getMainHandItem(), hand,
                    new net.minecraft.world.phys.BlockHitResult(door.getCenter(), net.minecraft.core.Direction.SOUTH, door, false));
        }).thenWaitUntil(() -> test.assertTrue(player.level() == offices, "survey return door failed"))
                .thenExecute(() -> {
                    test.assertTrue(report.data().getLong("WarehouseReports") == 1 && !report.data().contains("WarehouseSurvey"), "report not delivered once");
                    player.teleportTo(warehouse, -27.5, 65, 37.5, 0, 0);
                    player.hasChangedDimension();
                    report.open(true);
                    test.assertTrue(report.data().getCompound("WarehouseSurvey").getLong("Target") != target, "duplicate expedition");
                    server.getCommands().performPrefixedCommand(player.createCommandSourceStack(), "industrial_threshold evacuate");
                    dev.industrialthreshold.expedition.ExpeditionJournal.pages(player);
                    test.assertTrue(player.level() == server.overworld() && !report.data().contains("WarehouseSurvey")
                            && report.data().getLong("WarehouseReports") == 1, "evacuation credited unfinished report");
                    server.getPlayerList().remove(player);
                    LogUtils.getLogger().info("M4_REPEAT_SURVEY_VERIFIED walkedEachWay={} targetX={} targetZ={}", walk.length(), x >> 6, z >> 6);
                }).thenSucceed();
    }

    @GameTest(templateNamespace = IndustrialThreshold.ID, template = "bench")
    public static void warehouseReportRestart(GameTestHelper test) {
        var server = test.getLevel().getServer();
        var paletteWorld = server.getLevel(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(IndustrialThreshold.ID, "palette_test")));
        test.assertTrue(paletteWorld != null, "missing test datapack dimension after restart");
        var oldFloor = new net.minecraft.core.BlockPos(4, 64, 4);
        var newFloor = oldFloor.east(4096);
        test.assertTrue(paletteWorld.getBlockState(oldFloor).is(net.minecraft.world.level.block.Blocks.BRICKS)
                && paletteWorld.getBlockState(oldFloor.above()).is(net.minecraft.world.level.block.Blocks.EMERALD_BLOCK),
                "existing warehouse floor or placed marker lost after restart");
        test.assertTrue(paletteWorld.getBlockState(newFloor).is(net.minecraft.world.level.block.Blocks.BRICKS)
                && paletteWorld.getBlockState(newFloor.above(10)).is(net.minecraft.world.level.block.Blocks.GLOWSTONE),
                "new warehouse chunk lost datapack palette on restart");
        var player = SurvivalPlayers.join(test, SURVEY_PLAYER);
        try {
            var archive = player.getPersistentData().getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG)
                    .getCompound("industrial_threshold:journal_v1");
            long target = net.minecraft.world.level.ChunkPos.asLong(2, 2);
            test.assertTrue(player.level() == server.overworld(), "lost evacuation destination");
            test.assertTrue(archive.getLong("WarehouseReports") == 1 && archive.getLong("LastWarehouseReport") == target
                    && !archive.contains("WarehouseSurvey"), "lost completed report or restored cancelled expedition");
            test.assertTrue(java.util.Arrays.stream(archive.getLongArray("WarehouseMap")).anyMatch(address -> address == target),
                    "survey destination missing from map");
            var observations = archive.getList("DoorObservations", net.minecraft.nbt.Tag.TAG_COMPOUND);
            test.assertTrue(observations.size() == 1 && observations.getCompound(0).getBoolean("FromWarehouse")
                    && observations.getCompound(0).getLong("Door") == new net.minecraft.core.BlockPos(-28, 65, 36).asLong(),
                    "lost return door observation");
            var claims = DiscoveryClaims.get(player.serverLevel());
            test.assertTrue(claims.unlocked("industrial_threshold:warehouse_communications")
                    && claims.evacuationCount(SURVEY_PLAYER) == 1, "lost expedition program on restart");
        } finally {
            server.getPlayerList().remove(player);
        }
        LogUtils.getLogger().info("M4_REPORT_RESTART_VERIFIED");
        test.succeed();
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
