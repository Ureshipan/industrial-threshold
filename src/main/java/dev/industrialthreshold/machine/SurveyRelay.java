package dev.industrialthreshold.machine;

import dev.industrialthreshold.core.*;
import dev.industrialthreshold.energy.*;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

public final class SurveyRelay extends Block implements EntityBlock {
    public SurveyRelay() { super(Properties.of().noOcclusion().strength(4)); }
    @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState state) { return new Node(pos,state); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level,BlockState state,BlockEntityType<T> type) {
        return !level.isClientSide && type == IndustrialThreshold.NODE.get() ? (l,p,s,b) -> ((Node)b).route() : null;
    }
    @Override protected InteractionResult useWithoutItem(BlockState s,Level l,BlockPos pos,Player p,BlockHitResult hit) {
        if (p instanceof ServerPlayer && l.getBlockEntity(pos) instanceof Node node) {
            if (p.isShiftKeyDown()) node.cyclePriority();
            p.sendSystemMessage(Component.translatable("deep.it.relay_status",node.energy,node.delivered,
                    Component.translatable("relay.it."+node.mode.name().toLowerCase(java.util.Locale.ROOT))));
            node.inspect((ServerPlayer)p);
        }
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
    public static final class Node extends BlockEntity implements IEnergyStorage {
        private record Output(BlockPos pos,Direction face,int priority,boolean remote) {}
        private final PortBudget input = new PortBudget();
        private final List<Output> outputs = new ArrayList<>();
        private enum Mode { AUTO, SHELTER, RESEARCH }
        private Mode mode = Mode.AUTO;

        void cyclePriority() {
            mode = Mode.values()[(mode.ordinal()+1)%Mode.values().length];
            refresh = Long.MIN_VALUE;
            setChanged();
        }

        private int priority(BlockEntity block) {
            if (mode == Mode.SHELTER && block instanceof AnchorEntity || mode == Mode.RESEARCH && block instanceof LaboratoryEntity) return -1;
            if (block instanceof ThresholdEntity || block instanceof GatewayEntity) return 0;
            if (block instanceof AnchorEntity) return 1;
            if (block instanceof LaboratoryEntity) return 2;
            return 3;
        }

        private int energy, delivered;
        private long refresh = Long.MIN_VALUE;
        public Node(BlockPos p,BlockState state) { super(IndustrialThreshold.NODE.get(),p,state); }
        private void discover(ServerLevel level) {
            outputs.clear();
            for (var face : Direction.values()) {
                var pos = worldPosition.relative(face);
                if (!level.isLoaded(pos)) continue;
                var block = level.getBlockEntity(pos);
                if (block != null && !(block instanceof Node)) {
                    int priority = priority(block);
                    outputs.add(new Output(pos,face.getOpposite(),priority,false));
                }
                // Strictly increasing coordinates form a DAG, including across unloaded boundaries.
                if (face.getAxisDirection() != Direction.AxisDirection.POSITIVE) continue;
                for (int n=1;n<=64;n++) {
                    pos = worldPosition.relative(face,n);
                    if (!level.isLoaded(pos)) break;
                    if (level.getBlockEntity(pos) instanceof Node) {
                        if (level.dimension() != dev.industrialthreshold.expedition.DeepSurvey.STATION.dimension
                                || level.getEntitiesOfClass(dev.industrialthreshold.entity.SurveyContact.class,
                                    new net.minecraft.world.phys.AABB(worldPosition).minmax(new net.minecraft.world.phys.AABB(pos)).inflate(2),
                                    contact -> contact.getType() == IndustrialThreshold.ARCHITECT.get()).isEmpty())
                                outputs.add(new Output(pos,face.getOpposite(),4,true));
                            break;
                    }
                }
            }
            outputs.sort(Comparator.comparingInt(Output::priority));
        }
        private void inspect(ServerPlayer viewer) {
            var server = viewer.serverLevel();
            discover(server);
            long demand = 0;
            int loads = 0;
            Component next = Component.translatable("relay.it.none");
            for (var out : outputs) {
                var port = server.getCapability(Capabilities.EnergyStorage.BLOCK,out.pos,out.face);
                if (port == null || !port.canReceive()) continue;
                // Report the currently acceptable offer, bounded by one output's throughput.
                int space = Math.clamp(port.receiveEnergy(100_000,true),0,100_000);
                if (space > 0 && demand == 0) next = server.getBlockState(out.pos).getBlock().getName();
                demand += space;
                loads++;
            }
            viewer.sendSystemMessage(Component.translatable("relay.it.inspect",loads,demand,next));
        }

        void route() {
            delivered = 0;
            if (!(level instanceof ServerLevel server) || energy == 0) return;
            long tick = server.getGameTime();
            if (refresh == Long.MIN_VALUE || tick-refresh >= 20) { discover(server); refresh=tick; }
            int overhead = fieldCost(server,1_000);
            int budget = Math.min(100_000,energy-overhead);
            if (budget <= 0) return;
            for (var out : outputs) {
                if (!server.isLoaded(out.pos) || (server.getBlockEntity(out.pos) instanceof Node) != out.remote) continue;
                var port = server.getCapability(Capabilities.EnergyStorage.BLOCK,out.pos,out.face);
                if (port == null || !port.canReceive()) continue;
                int offer = out.remote ? budget*99/100 : budget;
                int accepted = Math.clamp(port.receiveEnergy(offer,false),0,offer);
                if (accepted == 0) continue;
                int gross = out.remote ? (accepted*100+98)/99 : accepted;
                if (delivered == 0) energy -= overhead;
                energy -= gross; budget -= gross; delivered += accepted;
                setChanged();
                if (budget == 0) break;
            }
        }
        private static int fieldCost(ServerLevel level,int base) {
            double factor = level.getChunkSource().getGenerator() instanceof dev.industrialthreshold.worldgen.DeepGenerator g
                    ? g.profile().equipmentFactor() : 1;
            return EnergyPrices.scaled(base*factor,EnergyConfig.Device.RELAY.factor());
        }

        public boolean readPipe(ServerLevel level) {
            int cost = fieldCost(level,1_000);
            if (this.level != level || energy < cost) return false;
            energy -= cost;
            setChanged();
            return true;
        }

        public boolean sampleWater(ServerLevel level) {
            int cost = fieldCost(level,20_000);
            var filter = level.getBlockState(worldPosition.above());
            if (this.level != level || energy < cost || !(filter.is(IndustrialThreshold.STRAINER.get()) || filter.is(net.minecraft.world.level.block.Blocks.WET_SPONGE))
                    || !level.getFluidState(worldPosition.below()).is(net.minecraft.tags.FluidTags.WATER)) return false;
            energy -= cost;
            setChanged();
            return true;
        }

        public int receiveEnergy(int n,boolean simulate) {
            if (!(level instanceof ServerLevel server) || isRemoved()) return 0;
            int got=input.transfer(server.getGameTime(),Math.min(n,getMaxEnergyStored()-energy),100_000,simulate);
            if (got>0 && !simulate) { energy+=got;setChanged(); }
            return got;
        }
        public int extractEnergy(int n,boolean simulate) { return 0; }
        public int getEnergyStored() { return energy; }
        public int getMaxEnergyStored() { return 400_000; }
        public boolean canReceive() { return true; }
        public boolean canExtract() { return false; }
        @Override protected void saveAdditional(CompoundTag t,HolderLookup.Provider r) {
            super.saveAdditional(t,r);t.putString("Priority",mode.name());t.putInt("Energy",energy);t.putLong("Tick",input.tick());t.putInt("Input",input.used());
        }
        @Override protected void loadAdditional(CompoundTag t,HolderLookup.Provider r) {
            super.loadAdditional(t,r);
            mode = switch (t.getString("Priority")) {
                case "SHELTER" -> Mode.SHELTER;
                case "RESEARCH" -> Mode.RESEARCH;
                default -> Mode.AUTO;
            };
            refresh = Long.MIN_VALUE;
            energy=Math.clamp(t.getInt("Energy"),0,getMaxEnergyStored());input.restore(t.getLong("Tick"),t.getInt("Input"));
        }
    }
}
