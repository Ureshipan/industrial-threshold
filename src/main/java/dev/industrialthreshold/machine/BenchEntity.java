package dev.industrialthreshold.machine;

import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.energy.PortBudget;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

public final class BenchEntity extends BlockEntity implements IEnergyStorage {
    public static final int DEFAULT_LIMIT = 100_000;
    private final PortBudget budget = new PortBudget();
    private final boolean source;
    private long stored;
    private boolean offering;
    private int limit = DEFAULT_LIMIT;

    public BenchEntity(BlockPos pos, BlockState state) {
        super(IndustrialThreshold.BENCH.get(), pos, state);
        source = state.is(IndustrialThreshold.SOURCE.get());
    }

    public long stored() { return stored; }
    public boolean canExtract() { return source; }
    public boolean canReceive() { return !source; }
    public int getEnergyStored() { return source ? limit : PortBudget.feView(stored); }
    public int getMaxEnergyStored() { return source ? limit : Integer.MAX_VALUE; }

    public int receiveEnergy(int request, boolean simulate) {
        if (!canReceive()) return 0;
        int amount = transfer(Math.min(request, PortBudget.feView(Long.MAX_VALUE - stored)), simulate);
        if (!simulate && amount > 0) {
            stored += amount;
            if (Boolean.getBoolean("industrial_threshold.traceFE")) {
                com.mojang.logging.LogUtils.getLogger().info("FE_RECEIVE pos={} tick={} accepted={} stored={}",
                        worldPosition, level.getGameTime(), amount, stored);
            }
        }
        return amount;
    }

    public int extractEnergy(int request, boolean simulate) {
        return canExtract() && !offering ? transfer(request, simulate) : 0;
    }

    private int transfer(int request, boolean simulate) {
        if (!(level instanceof ServerLevel server) || isRemoved()) return 0;
        int amount = budget.transfer(server.getGameTime(), request, limit, simulate);
        if (!simulate && amount > 0) setChanged();
        return amount;
    }

    void push() {
        for (Direction face : Direction.values()) {
            int offer = extractEnergy(limit, true);
            if (offer == 0) return;
            BlockPos other = worldPosition.relative(face);
            if (!level.isLoaded(other)) continue;
            var receiver = level.getCapability(Capabilities.EnergyStorage.BLOCK, other, face.getOpposite());
            if (receiver != null && receiver.canReceive()) {
                // A receiver can call back into this source before returning the accepted amount.
                offering = true;
                try {
                    int accepted = receiver.receiveEnergy(offer, false);
                    transfer(Math.clamp(accepted, 0, offer), false);
                } finally {
                    offering = false;
                }
            }
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.saveAdditional(tag, lookup);
        tag.putLong("Stored", stored);
        tag.putInt("Limit", limit);
        tag.putLong("BudgetTick", budget.tick());
        tag.putInt("Spent", budget.used());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.loadAdditional(tag, lookup);
        stored = Math.max(0, tag.getLong("Stored"));
        limit = tag.contains("Limit") ? Math.max(0, tag.getInt("Limit")) : DEFAULT_LIMIT;
        budget.restore(tag.getLong("BudgetTick"), tag.getInt("Spent"));
    }
}
