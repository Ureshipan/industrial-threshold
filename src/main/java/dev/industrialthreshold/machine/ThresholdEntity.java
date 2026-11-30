package dev.industrialthreshold.machine;

import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.energy.PortBudget;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;

public final class ThresholdEntity extends BlockEntity implements IEnergyStorage {
    private final ThresholdController gate = new ThresholdController(dev.industrialthreshold.core.EnergyConfig.Device.GATE::factor);
    private final PortBudget input = new PortBudget();
    public static final int INPUT_LIMIT = 200_000;

    public ThresholdEntity(BlockPos pos, BlockState state) {
        super(IndustrialThreshold.THRESHOLD_ENTITY.get(),pos,state);
    }

    public ThresholdController.State state() { return gate.state(); }

    boolean startTrial() { return gate.startTrial(); }
    int measuredInput() { return gate.measuredInput(); }
    boolean testing() { return gate.testing(); }
    int openingCost() { return gate.openingCost(); }
    int holdingCost() { return gate.holdingCost(); }
    int inputLastTick() { return input.lastTick(level.getGameTime()); }
    int graceRemaining() { return gate.state() == ThresholdController.State.BROWNOUT ? ThresholdController.GRACE - gate.missedTicks() : 0; }

    public boolean open() {
        if (!(level instanceof ServerLevel) || isRemoved() || level.dimension() != net.minecraft.world.level.Level.OVERWORLD
                || !ThresholdFrame.assembled(level,worldPosition) || !gate.open()) return false;
        level.playSound(null, worldPosition, dev.industrialthreshold.core.ExpeditionSounds.GATE_LATCH.get(), net.minecraft.sounds.SoundSource.BLOCKS, .52f, 1f);
        setChanged();
        return true;
    }

    void serverTick() {
        if (gate.active() || gate.testing()) {
            if (gate.active() && !ThresholdFrame.assembled(level,worldPosition)) gate.close();
            gate.tick();
            setChanged();
        }
        boolean open = gate.state() == ThresholdController.State.OPEN;
        if (getBlockState().getValue(ThresholdBlock.OPEN) != open)
            level.setBlock(worldPosition, getBlockState().setValue(ThresholdBlock.OPEN, open), 2);
    }

    public int receiveEnergy(int request, boolean simulate) {
        if (!(level instanceof ServerLevel server) || isRemoved()) return 0;
        int room = (int)gate.receive(request,true);
        int accepted = input.transfer(server.getGameTime(),room,INPUT_LIMIT,simulate);
        if (!simulate && accepted > 0) {
            gate.receive(accepted,false);
            setChanged();
        }
        return accepted;
    }

    public int getEnergyStored() { return PortBudget.feView(gate.stored()); }
    public int getMaxEnergyStored() { return PortBudget.feView(ThresholdController.CAPACITY); }
    public int extractEnergy(int request, boolean simulate) { return 0; }
    public boolean canExtract() { return false; }
    public boolean canReceive() { return true; }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.saveAdditional(tag,lookup);
        tag.putLong("Stored",gate.stored());
        tag.putBoolean("Active",gate.active());
        tag.putInt("Missed",gate.missedTicks());
        tag.putLong("InputTick",input.tick());
        tag.putInt("Received",input.used());
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.loadAdditional(tag,lookup);
        gate.restore(tag.getLong("Stored"),tag.getBoolean("Active"),tag.getInt("Missed"));
        input.restore(tag.getLong("InputTick"),tag.getInt("Received"));
    }
}
