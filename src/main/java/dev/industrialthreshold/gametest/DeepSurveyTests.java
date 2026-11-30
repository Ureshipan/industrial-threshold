package dev.industrialthreshold.gametest;

import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.expedition.*;
import dev.industrialthreshold.machine.*;
import dev.industrialthreshold.research.DiscoveryClaims;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@PrefixGameTestTemplate(false)
public final class DeepSurveyTests {
    private static final java.util.UUID EXPLORER = java.util.UUID.fromString("86c164c9-a32c-42ae-9ed9-bbbde3213d4c");

    @GameTest(templateNamespace=IndustrialThreshold.ID,template="bench")
    public static void deepSurveyReload(GameTestHelper test) {
        var player = SurvivalPlayers.join(test,EXPLORER);
        try {
            test.assertTrue(player.level().dimension() == ThresholdTravel.LEVEL_ONE, "warehouse return lost after restart");
            test.assertTrue(player.getInventory().countItem(IndustrialThreshold.JOURNAL.get()) == 1, "starter journal reissued");
            var ledger = DiscoveryClaims.get(player.serverLevel());
            for (var site : DeepSurvey.values())
                test.assertTrue(ledger.unlocked("industrial_threshold:signature_"+site.number), "lost signature "+site);
            test.assertTrue(ledger.unlocked("industrial_threshold:architect") && ledger.unlocked("industrial_threshold:deep_cartography"),
                    "deep progression was lost");
            var drive = (SurveyDrill.Drive)player.serverLevel().getBlockEntity(new BlockPos(4,80,4));
            test.assertTrue(drive != null && drive.getEnergyStored()==0
                    && drive.saveWithoutMetadata(player.registryAccess()).getInt("Selection")==DeepSurvey.HILLS.ordinal(), "drill state was lost");
            com.mojang.logging.LogUtils.getLogger().info("M5_RESTART_VERIFIED");
        } finally {
            test.getLevel().getServer().getPlayerList().remove(player);
        }
        test.succeed();
    }

    @GameTest(templateNamespace=IndustrialThreshold.ID,template="bench",timeoutTicks=2400)
    public static void deepFieldCircuit(GameTestHelper test) {
        var home = test.getLevel().getServer().getLevel(ThresholdTravel.LEVEL_ONE);
        var archive = DiscoveryClaims.get(home);
        var player = SurvivalPlayers.join(test,EXPLORER);
        test.assertTrue(player.getInventory().contains(IndustrialThreshold.JOURNAL.toStack())
                && player.getMainHandItem().isEmpty(), "starter journal missing or displaced the selected slot");
        var drill = new BlockPos(4,80,4);
        var lab = drill.east(4);
        var station = home.getServer().getLevel(DeepSurvey.STATION.dimension);
        var pool = home.getServer().getLevel(DeepSurvey.POOLS.dimension);
        var field = new BlockPos(36,65,5);
        var pump = new BlockPos(44,65,12);
        for (var level : java.util.List.of(home,station,pool)) level.setChunkForced(level == home ? 0 : 2,0,true);
        class Kit {
            void move(ServerLevel level,BlockPos pos) {
                player.teleportTo(level,pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);
                player.hasChangedDimension();
            }
            void use(BlockPos pos) {
                player.gameMode.useItemOn(player, player.level(),player.getMainHandItem(),InteractionHand.MAIN_HAND,
                        new BlockHitResult(pos.getCenter(),Direction.UP,pos,false));
            }
            void launch(DeepSurvey site) {
                move(home,drill.south());
                var device = (SurveyDrill.Drive)home.getBlockEntity(drill);
                var nbt = new CompoundTag();
                nbt.putInt("Energy",device.getMaxEnergyStored());
                nbt.putInt("Selection",site.ordinal());
                device.loadCustomOnly(nbt,home.registryAccess());
                player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
                use(drill);
                player.hasChangedDimension(); // Acknowledge the teleport as a connected client would.
                test.assertTrue(player.level().dimension() == site.dimension && device.getEnergyStored() == 0,"drill did not charge exactly once for "+site+" destination="+player.level().dimension()+" remaining="+device.getEnergyStored());
            }
            void back() {
                var level = player.serverLevel();
                var start = new BlockPos(4,65,4);
                if (level.dimension() == DeepSurvey.HILLS.dimension) start = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,start);
                move(level,start);
                test.assertTrue(SurvivalPlayers.useStarterJournal(player,false) && player.level()==home,"return route missing");
            }
            void walkMainPassage() {
                var start = player.position();
                for (int step = 1; step <= 32; step++) {
                    player.move(net.minecraft.world.entity.MoverType.PLAYER,new net.minecraft.world.phys.Vec3(1,0,0));
                    test.assertTrue(player.position().distanceToSqr(start.add(step,0,0)) < .001,
                            "deep passage obstructed on step "+step);
                }
            }
            void scan() {
                player.setItemInHand(InteractionHand.MAIN_HAND,IndustrialThreshold.SCANNER.toStack());
                player.getCooldowns().removeCooldown(IndustrialThreshold.SCANNER.get());
                player.getMainHandItem().use(player.level(),player,InteractionHand.MAIN_HAND);
            }
            void power(ServerLevel level,BlockPos pos) {
                level.setBlockAndUpdate(pos,IndustrialThreshold.SOURCE.get().defaultBlockState());
            }
        }
        var kit = new Kit();
        var contact = new dev.industrialthreshold.entity.SurveyContact[1];
        for (var floor : BlockPos.betweenClosed(drill.offset(-1,-1,-1),lab.offset(2,-1,2)))
            home.setBlockAndUpdate(floor,Blocks.STONE.defaultBlockState());
        home.setBlockAndUpdate(drill,IndustrialThreshold.DRILL.get().defaultBlockState());
        test.assertFalse(DeepSurvey.PIPES.available(player),"first launch already unlocked");
        for (String id : new String[]{"signal_analysis","recurrence_analysis","phase_analysis","communications_node"}) {
            var def = home.registryAccess().registryOrThrow(dev.industrialthreshold.research.ResearchRegistry.KEY)
                    .get(net.minecraft.resources.ResourceLocation.parse("industrial_threshold:"+id));
            archive.complete(def.id(),def.unlock());
        }
        com.mojang.logging.LogUtils.getLogger().info("M5_SURVEY_STARTED");
        kit.launch(DeepSurvey.PIPES);
        kit.scan();
        test.assertFalse(DeepSurvey.STATION.available(player),"entry scan counted");
        kit.walkMainPassage();
        player.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.WATER_BUCKET));
        kit.scan();
        test.assertFalse(DeepSurvey.STATION.available(player),"sampled away from the pipe joint");
        test.assertTrue(player.getOffhandItem().is(Items.WATER_BUCKET),"failed scan consumed coolant");
        var joint = dev.industrialthreshold.expedition.PipeSurvey.nearestJoint(player.serverLevel(),player.blockPosition());
        test.assertTrue(joint != null,"generated tunnel missing joint");
        kit.move(player.serverLevel(),joint.below(3));
        kit.scan();
        test.assertTrue(DeepSurvey.STATION.available(player) && player.getOffhandItem().is(Items.BUCKET),
                "cooled scanner did not consume coolant and unlock station");
        kit.back();
        kit.launch(DeepSurvey.STATION);
        kit.walkMainPassage();
        station.setBlockAndUpdate(field,IndustrialThreshold.SUPPRESSOR.get().defaultBlockState());
        station.setBlockAndUpdate(field.west(),Blocks.REDSTONE_BLOCK.defaultBlockState());
        kit.power(station,field.east());
        test.startSequence().thenWaitUntil(() -> test.assertTrue(SuppressorEntity.covers(station,player.position()),"field charging"))
            .thenExecute(() -> {
                kit.scan();
                test.assertTrue(archive.unlocked("industrial_threshold:signature_3"),"station scan failed");
                var contacts = station.getEntitiesOfClass(dev.industrialthreshold.entity.SurveyContact.class,player.getBoundingBox().inflate(32));
                test.assertTrue(contacts.size()==1,"station contact missing");
                var mob = contacts.getFirst();
                contact[0]=mob;
                mob.setPos(player.position().add(1,0,0));
                player.setHealth(player.getMaxHealth());
            }).thenWaitUntil(() -> test.assertTrue(player.getHealth() <= player.getMaxHealth()-3, "architect strike: health="+player.getHealth()+" range="+contact[0].distanceTo(player)+" move="+contact[0].move()+" age="+contact[0].tickCount+" protected="+player.isChangingDimension()+" safe="+dev.industrialthreshold.reality.StabilityService.at(station,player.blockPosition()).safe()))
            .thenExecute(() -> {
                var mob = station.getEntitiesOfClass(dev.industrialthreshold.entity.SurveyContact.class,player.getBoundingBox().inflate(16)).getFirst();
                com.mojang.logging.LogUtils.getLogger().info("ARCHITECT_SURVIVAL_HIT health={}",player.getHealth());
                mob.hurt(station.damageSources().playerAttack(player),100);
                test.assertTrue(DeepSurvey.POOLS.available(player),"combat did not open pools");
                kit.back();kit.launch(DeepSurvey.POOLS);kit.move(pool,pump.below().east());
                pool.setBlockAndUpdate(pump,IndustrialThreshold.RELAY.get().defaultBlockState());
                pool.setBlockAndUpdate(pump.above(),IndustrialThreshold.STRAINER.get().defaultBlockState());
                kit.power(pool,pump.west());
            }).thenWaitUntil(() -> test.assertTrue(pool.getFluidState(player.blockPosition()).is(net.minecraft.tags.FluidTags.WATER) && ((SurveyRelay.Node)pool.getBlockEntity(pump)).getEnergyStored() >= 20000,"sampler not ready"))
            .thenExecute(() -> {
                kit.scan();test.assertTrue(archive.unlocked("industrial_threshold:signature_37"),"water signature missing");
                kit.back();kit.move(home,lab.south());player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
                home.setBlockAndUpdate(lab,IndustrialThreshold.LAB.get().defaultBlockState());kit.power(home,lab.north());
                for (var pos : java.util.List.of(lab.west(),lab.east())) {
                    home.setBlockAndUpdate(pos,IndustrialThreshold.ANCHOR.get().defaultBlockState());
                    kit.power(home,pos.north());
                }
            }).thenWaitUntil(() -> test.assertTrue(dev.industrialthreshold.reality.StabilityService.researchAllowed(home,lab)
                    && dev.industrialthreshold.reality.StabilityService.at(home,lab).poweredAnchors()==2,"warehouse infrastructure warming up"))
            .thenExecute(() -> kit.use(lab))
            .thenWaitUntil(() -> test.assertTrue(DeepSurvey.HILLS.available(player),"waiting for cartography"))
            .thenExecute(() -> {
                kit.launch(DeepSurvey.HILLS);
                var hills = player.serverLevel();
                home.getServer().overworld().setDayTime(1000);
                hills.setChunkForced(2,0,true);
                hills.getChunk(2,0);
                kit.move(hills,hills.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,new BlockPos(36,65,4)));
                home.getServer().overworld().setDayTime(16000);
                kit.scan();test.assertFalse(archive.unlocked("industrial_threshold:signature_94"),"night survey accepted");
            }).thenWaitUntil(() -> test.assertTrue(!player.serverLevel().getEntitiesOfClass(dev.industrialthreshold.entity.SurveyContact.class,
                    player.getBoundingBox().inflate(32)).isEmpty(), "waiting for a natural dusk contact"))
            .thenExecute(() -> {
                player.setHealth(player.getMaxHealth());
                var mob = player.serverLevel().getEntitiesOfClass(dev.industrialthreshold.entity.SurveyContact.class,
                        player.getBoundingBox().inflate(32)).getFirst();
                contact[0]=mob;
                mob.setPos(player.position().add(1,0,0));
            }).thenWaitUntil(() -> test.assertTrue(player.getHealth() <= player.getMaxHealth()-2, "dusk figure did not strike at night"))
            .thenExecute(() -> {
                com.mojang.logging.LogUtils.getLogger().info("DUSK_SURVIVAL_HIT health={}",player.getHealth());
                home.getServer().overworld().setDayTime(1000);
                kit.scan();test.assertTrue(archive.unlocked("industrial_threshold:signature_94"),"hill survey failed");
                kit.back();
                home.getServer().getLevel(DeepSurvey.HILLS.dimension).setChunkForced(2,0,false);
                for (var level : java.util.List.of(home,station,pool)) level.setChunkForced(level==home ? 0:2,0,false);
                home.getServer().getPlayerList().remove(player);
                com.mojang.logging.LogUtils.getLogger().info("M5_FIELD_CIRCUIT_VERIFIED");
            }).thenSucceed();
    }
}
