package dev.industrialthreshold.gametest;

import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.expedition.*;
import dev.industrialthreshold.machine.*;
import dev.industrialthreshold.reality.StabilityService;
import dev.industrialthreshold.research.DiscoveryClaims;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.world.chunk.ForcedChunkManager;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@PrefixGameTestTemplate(false)
public final class OriginTests {
    private static final UUID ID=new UUID(601,1);
    private static final BlockPos NODE=new BlockPos(8,65,8), HUB=new BlockPos(4,65,4), BASE=new BlockPos(4,82,4);
    private static final List<DeepSurvey> SITES=List.of(DeepSurvey.PIPES,DeepSurvey.STATION,DeepSurvey.POOLS);
    private record Kit(GameTestHelper test, ServerPlayer player,ServerLevel origin,ServerLevel base,OriginOperation op) {
        static Kit join(GameTestHelper test) {
            var server=test.getLevel().getServer();
            var origin=server.getLevel(OriginOperation.ORIGIN);
            return new Kit(test,SurvivalPlayers.join(test,ID),origin,server.getLevel(ThresholdTravel.LEVEL_ONE),OriginOperation.get(origin));
        }
        void move(ServerLevel world,BlockPos pos) {
            player.teleportTo(world,pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);
            player.hasChangedDimension();
        }
        void use(BlockPos pos) {
            player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            player.gameMode.useItemOn(player,player.level(),player.getMainHandItem(),InteractionHand.MAIN_HAND,
                    new BlockHitResult(pos.getCenter(),Direction.UP,pos,false));
        }
        void walk(BlockPos goal) {
            BlockPos start=player.blockPosition();
            for (var axis:List.of(Direction.Axis.X,Direction.Axis.Z)) {
                int delta=axis==Direction.Axis.X?goal.getX()-start.getX():goal.getZ()-start.getZ();
                var step=new net.minecraft.world.phys.Vec3(axis==Direction.Axis.X?Integer.signum(delta):0,0,
                        axis==Direction.Axis.Z?Integer.signum(delta):0);
                for (int i=0;i<Math.abs(delta);i++) {
                    var next=player.position().add(step);
                    origin.getChunkAt(BlockPos.containing(next));
                    player.move(net.minecraft.world.entity.MoverType.PLAYER,step);
                    test.assertTrue(player.position().distanceToSqr(next)<.001,"blocked contract corridor "+next);
                }
            }
        }
        void scan() {
            player.setItemInHand(InteractionHand.MAIN_HAND,IndustrialThreshold.SCANNER.toStack());
            player.getCooldowns().removeCooldown(IndustrialThreshold.SCANNER.get());
            player.getMainHandItem().use(player.level(),player,InteractionHand.MAIN_HAND);
        }
        void launch(int selection) {
            move(base,BASE.south());
            var drive=(SurveyDrill.Drive)base.getBlockEntity(BASE);
            var tag=new CompoundTag();tag.putInt("Energy",drive.getMaxEnergyStored());tag.putInt("Selection",selection);
            drive.loadCustomOnly(tag,base.registryAccess());
            use(BASE);
            test.assertTrue(player.level()==origin && drive.getEnergyStored()==0,"paid launch failed");
        }
        void sources(ServerLevel world,BlockPos pos) {
            world.setBlockAndUpdate(pos,IndustrialThreshold.SOURCE.get().defaultBlockState());
            var tag=new CompoundTag();tag.putInt("Limit",2_000_000);
            world.getBlockEntity(pos).loadCustomOnly(tag,world.registryAccess());
        }
        void anchor(ServerLevel world,BlockPos pos) {
            world.setBlockAndUpdate(pos,IndustrialThreshold.ANCHOR.get().defaultBlockState());
            sources(world,pos.east());
        }
        void back() {
            player.setItemInHand(InteractionHand.MAIN_HAND, IndustrialThreshold.JOURNAL.toStack());
            test.assertTrue(new JournalRecall(false).activate(player) && player.level()==base,"return did not land in warehouse"); }
        void finish(String marker) {
            player.getServer().getPlayerList().remove(player);
            com.mojang.logging.LogUtils.getLogger().info(marker);
        }
    }
    @GameTest(templateNamespace=IndustrialThreshold.ID,template="bench",timeoutTicks=1800)
    public static void originBlackout(GameTestHelper test) {
        var k=Kit.join(test);
        var ledger=DiscoveryClaims.get(k.origin);
        k.move(k.base,BASE.south());
        test.assertFalse(OriginJourney.enter(k.player,BASE,0),"origin unlocked before hill survey");
        for (String id:List.of("signal_analysis","recurrence_analysis","phase_analysis","communications_node","deep_cartography")) {
            var registry=k.base.registryAccess().registryOrThrow(dev.industrialthreshold.research.ResearchRegistry.KEY);
            var def=registry.get(net.minecraft.resources.ResourceLocation.parse("industrial_threshold:"+id));
            if (def!=null) ledger.complete(def.id(),def.unlock());
        }
        for (String id:List.of("signature_2","signature_3","signature_37","signature_94","architect","deep_cartography"))
            ledger.complete("industrial_threshold:"+id,"industrial_threshold:"+id);
        k.base.setBlockAndUpdate(BASE.below(),Blocks.STONE.defaultBlockState());
        k.base.setBlockAndUpdate(BASE,IndustrialThreshold.DRILL.get().defaultBlockState());
        for (var site:SITES) {
            var world=k.player.getServer().getLevel(site.dimension);
            k.move(world,NODE.south());
            world.setBlockAndUpdate(NODE,IndustrialThreshold.DRILL.get().defaultBlockState());
            k.use(NODE);
            test.assertTrue(k.op.count()==SITES.indexOf(site),"incomplete frame bound");
            world.setBlockAndUpdate(NODE.below(),IndustrialThreshold.BUS.get().defaultBlockState());
            world.setBlockAndUpdate(NODE.above(),IndustrialThreshold.CROWN.get().defaultBlockState());
                for (var side : List.of(Direction.NORTH, Direction.SOUTH)) {
                    var coil = NODE.relative(side);
                    world.setBlockAndUpdate(coil.below(), IndustrialThreshold.BUS.get().defaultBlockState());
                    world.setBlockAndUpdate(coil, IndustrialThreshold.COIL.get().defaultBlockState());
                    world.setBlockAndUpdate(coil.above(), IndustrialThreshold.CROWN.get().defaultBlockState());
                }
            if (site==DeepSurvey.STATION) {
                var winding=(SurveyDrill.Drive)world.getBlockEntity(NODE);
                test.assertTrue(winding.receiveEnergy(2_000_000,true)==1_500_000, "paired windings did not boost input");
                world.removeBlock(NODE.north().above(),false);
                test.assertTrue(winding.receiveEnergy(2_000_000,true)==1_000_000, "broken winding kept boost");
                world.setBlockAndUpdate(NODE.north().above(),IndustrialThreshold.CROWN.get().defaultBlockState());
                for (int distance : List.of(2,3)) {
                    for (var direction : List.of(Direction.NORTH,Direction.SOUTH)) {
                        var column=NODE.relative(direction,distance);
                        world.setBlockAndUpdate(column.below(),IndustrialThreshold.BUS.get().defaultBlockState());
                        world.setBlockAndUpdate(column,IndustrialThreshold.COIL.get().defaultBlockState());
                        world.setBlockAndUpdate(column.above(),IndustrialThreshold.CROWN.get().defaultBlockState());
                    }
                }
                test.assertTrue(winding.receiveEnergy(3_000_000,true)==2_500_000,"full array throughput");
                world.removeBlock(NODE.north(2),false);
                test.assertTrue(winding.receiveEnergy(3_000_000,true)==1_500_000,"outer winding bypassed a gap");
                world.setBlockAndUpdate(NODE.north(2),IndustrialThreshold.COIL.get().defaultBlockState());
                var loaded=new CompoundTag();
                loaded.putLong("OriginReserve",2_147_300_000L);
                winding.loadCustomOnly(loaded,world.registryAccess());
                test.assertTrue(winding.receiveEnergy(900000,true)==900000 && winding.originEnergy()==2_147_300_000L,
                        "simulated field winding changed reserve");
                test.assertTrue(winding.receiveEnergy(900000,false)==900000 && winding.originEnergy()==2_148_200_000L,
                        "32-bit overflow in node reserve");
                var snapshot=winding.saveWithoutMetadata(world.registryAccess());
                winding.loadCustomOnly(snapshot,world.registryAccess());
                winding.payOriginTick(1_000_000);
                test.assertTrue(winding.originEnergy()==2_147_200_000L,"lost 64-bit energy on reload or debit");
                winding.loadCustomOnly(new CompoundTag(),world.registryAccess());
            }
            k.sources(world,NODE.west());
            k.anchor(world,NODE.east(2));
            k.move(world,NODE.east().south());
            k.use(NODE);
        }
        k.launch(4);k.use(HUB.north());
        test.assertTrue(k.op.active() && k.op.count()==3,"origin not armed");
        var pool=k.player.getServer().getLevel(DeepSurvey.POOLS.dimension);
        test.startSequence().thenWaitUntil(()->test.assertTrue(k.op.progress()>=450,"waiting for three stable nodes"))
            .thenExecute(()->{
                pool.removeBlock(NODE.west(),false);
                ((SurveyDrill.Drive)pool.getBlockEntity(NODE)).loadCustomOnly(new CompoundTag(),pool.registryAccess());
            }).thenExecuteAfter(130,()->{
                test.assertTrue(k.op.progress()>=400 && k.op.progress()<=425,"loss did not pause then roll back: "+k.op.progress());
                test.assertFalse(ledger.unlocked(OriginOperation.VICTORY),"blackout counted as victory");
                k.sources(pool,NODE.west());
                k.finish("M6_BLACKOUT_VERIFIED");
            }).thenSucceed();
    }
    @GameTest(templateNamespace=IndustrialThreshold.ID,template="bench",timeoutTicks=5000)
    public static void originVictory(GameTestHelper test) {
        var k=Kit.join(test);
        test.assertTrue(!k.op.active() && k.op.progress()>0 && k.op.progress()<450,"lost checkpoint or stale session");
        for (var site:SITES) test.assertFalse(ForcedChunkManager.hasForcedChunks(k.player.getServer().getLevel(site.dimension)),"stale ticket after restart");
        k.move(k.origin,HUB);k.scan();
        var seq=test.startSequence();
        for (var panel:List.of(HUB.east(8),HUB.south(8))) {
            seq.thenWaitUntil(()->test.assertTrue(k.op.interference(),"waiting for local echo"))
                .thenExecuteAfter(5,()->{
                    k.move(k.origin,HUB);k.scan();test.assertTrue(k.op.interference(),"wrong panel accepted");
                    k.move(k.origin,panel);k.use(panel.north());test.assertFalse(k.op.interference(),"panel failed");
                });
        }
        seq.thenWaitUntil(()->test.assertTrue(DiscoveryClaims.get(k.origin).unlocked(OriginOperation.VICTORY),"waiting for synchronized operation"))
            .thenExecute(()->{
                test.assertTrue(k.op.progress()==2400 && !k.op.active(),"invalid final counter");
                for (var site:SITES) test.assertFalse(ForcedChunkManager.hasForcedChunks(k.player.getServer().getLevel(site.dimension)),"ticket retained on win");
                k.move(k.origin,HUB);k.back();
            });
        for (int i=0;i<4;i++) {
            final int serial=i;
            var r=BeyondRoute.at(k.origin.getSeed(),ID,serial);
            var dest=new BlockPos(r.x()+r.dx(),65,r.z()+r.dz());
            seq.thenExecute(()->{
                k.launch(5);
                test.assertTrue(k.player.blockPosition().closerThan(new BlockPos(r.x(),65,r.z()),5),"wrong route");
                k.scan();k.back(); // abandoning and re-entering must preserve the address
                k.launch(5);
                k.back();
                k.launch(5);
                k.walk(dest);
                if (r.task()==1) {
                    k.origin.setChunkForced(dest.getX()>>4,dest.getZ()>>4,true);
                    k.anchor(k.origin,new BlockPos((dest.getX()&~15)+8,65,(dest.getZ()&~15)+8));
                }
                k.player.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(r.task()==2?Items.COMPASS:Items.AMETHYST_SHARD));
            }).thenWaitUntil(()->test.assertTrue(r.task()!=1 || StabilityService.at(k.origin,dest).safe(),"postgame anchor "+StabilityService.at(k.origin,dest)))
                .thenExecute(()->{
                    k.scan();
                    if (r.task()==1) k.origin.setChunkForced(dest.getX()>>4,dest.getZ()>>4,false);
                    test.assertFalse(DeepSurvey.back(k.player),"remote reward or return");
                    k.move(k.origin,new BlockPos(r.x(),65,r.z()));k.back();
                    test.assertFalse(DeepSurvey.back(k.player),"duplicate delivery");
                    test.assertTrue(OriginJourney.slots(k.player)==(serial==3?3:2),"refuge unlock timing");
                });
        }
        var fifth=BeyondRoute.at(k.origin.getSeed(),ID,4);
        var camp=new BlockPos(fifth.x(),65,fifth.z());
        var campAnchor=new BlockPos((camp.getX()&~15)+8,65,(camp.getZ()&~15)+8);
        seq.thenExecute(()->{
            test.assertTrue(k.player.getInventory().contains(new ItemStack(Items.SPIRE_ARMOR_TRIM_SMITHING_TEMPLATE)),"missing rare template");
            k.launch(6);
            test.assertTrue(OriginJourney.pocket(k.origin,k.player.blockPosition()),"refuge unstable");
            k.back();k.launch(5);
            var inventory=k.player.getInventory();
            int slot=inventory.findSlotMatchingItem(new ItemStack(Items.SPIRE_ARMOR_TRIM_SMITHING_TEMPLATE));
            k.player.setItemInHand(InteractionHand.OFF_HAND,inventory.removeItem(slot,1));
            k.player.setShiftKeyDown(true);
            k.scan();
            test.assertFalse(k.player.getOffhandItem().isEmpty(),"template consumed outside an anchor field");
            k.origin.setChunkForced(camp.getX()>>4,camp.getZ()>>4,true);
            k.anchor(k.origin,campAnchor);
        }).thenWaitUntil(()->test.assertTrue(StabilityService.at(k.origin,camp).safe(),"camp anchor warming up"))
        .thenExecute(()->{
            k.scan();k.player.setShiftKeyDown(false);
            test.assertTrue(k.player.getOffhandItem().isEmpty() && OriginJourney.pocket(k.origin,camp),"personal claim failed");
            k.origin.removeBlock(campAnchor,false);
            k.origin.setChunkForced(camp.getX()>>4,camp.getZ()>>4,false);
            k.back();k.launch(6);
            test.assertTrue(k.player.blockPosition().closerThan(camp,2),"wrong personal refuge address");
            k.origin.setBlockAndUpdate(camp.east(2),Blocks.BARREL.defaultBlockState());
            k.back();k.finish("M6_BEYOND_VERIFIED");
        }).thenSucceed();
    }
    @GameTest(templateNamespace=IndustrialThreshold.ID,template="bench",timeoutTicks=200)
    public static void originReload(GameTestHelper test) {
        var k=Kit.join(test);
        test.assertTrue(k.player.level()==k.base && k.op.progress()==2400 && !k.op.active(),"reload lost progress");
        k.launch(6);
        test.assertTrue(OriginJourney.pocket(k.origin,k.player.blockPosition())
                && k.origin.getBlockState(k.player.blockPosition().east(2)).is(Blocks.BARREL),"refuge or construction lost");
        k.back();k.launch(5);
        var r=BeyondRoute.at(k.origin.getSeed(),ID,4);
        test.assertTrue(k.player.blockPosition().closerThan(new BlockPos(r.x(),65,r.z()),5),"postgame serial lost");
        k.back();k.finish("M6_RELOAD_VERIFIED");test.succeed();
    }
}
