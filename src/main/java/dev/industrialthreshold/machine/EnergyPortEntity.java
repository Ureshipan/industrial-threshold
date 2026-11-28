package dev.industrialthreshold.machine;

import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.energy.PortBudget;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

public final class EnergyPortEntity extends BlockEntity implements IEnergyStorage {
    public static final int RATE = 100_000;
    private final PortBudget input = new PortBudget();
    private final PortBudget output = new PortBudget();
    public enum State { IDLE, TRANSFERRING, UNLOADED, NO_RECEIVER, BLOCKED }
    private State state = State.IDLE;
    private long stored;

    State state() { return state; }
    int inputLastTick() { return input.lastTick(level.getGameTime()); }
    int outputLastTick() { return output.lastTick(level.getGameTime()); }

    public EnergyPortEntity(BlockPos pos, BlockState state) { super(IndustrialThreshold.PORT_ENTITY.get(), pos, state); }

    @Override public int receiveEnergy(int request, boolean simulate) {
        if (!(level instanceof ServerLevel server) || isRemoved()) return 0;
        int accepted = input.transfer(server.getGameTime(), Math.min(request, RATE - getEnergyStored()), RATE, simulate);
        if (!simulate && accepted > 0) {
            stored += accepted;
            setChanged();
        }
        return accepted;
    }
    @Override public int extractEnergy(int request, boolean simulate) { return 0; }
    @Override public int getEnergyStored() { return (int) stored; }
    @Override public int getMaxEnergyStored() { return RATE; }
    @Override public boolean canExtract() { return false; }
    @Override public boolean canReceive() { return true; }

    void push() {
        if (!(level instanceof ServerLevel server)) return;
        if (stored == 0) {
            state = State.IDLE;
            return;
        }
        var facing = getBlockState().getValue(BlockStateProperties.FACING);
        var dest = worldPosition.relative(facing);
        if (!server.isLoaded(dest)) {
            state = State.UNLOADED;
            return;
        }
        int offered = output.transfer(server.getGameTime(), getEnergyStored(), RATE, true);
        if (offered == 0) return;
        var sink = server.getCapability(Capabilities.EnergyStorage.BLOCK, dest, facing.getOpposite());
        if (sink == null || !sink.canReceive()) {
            state = State.NO_RECEIVER;
            return;
        }
        int accepted = Math.clamp(sink.receiveEnergy(offered, false), 0, offered);
        state = accepted > 0 ? State.TRANSFERRING : State.BLOCKED;
        if (accepted > 0) {
            stored -= output.transfer(server.getGameTime(), accepted, RATE, false);
            setChanged();
        }
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.saveAdditional(tag, lookup);
        tag.putLong("Stored", stored);
        tag.putLong("InputTick", input.tick());
        tag.putInt("Received", input.used());
        tag.putLong("OutputTick", output.tick());
        tag.putInt("Sent", output.used());
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.loadAdditional(tag, lookup);
        stored = Math.clamp(tag.getLong("Stored"), 0L, RATE);
        input.restore(tag.getLong("InputTick"), tag.getInt("Received"));
        output.restore(tag.getLong("OutputTick"), tag.getInt("Sent"));
    }
}
