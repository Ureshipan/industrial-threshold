package dev.industrialthreshold.machine;

import dev.industrialthreshold.core.EnergyConfig;
import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.energy.EnergyPrices;
import dev.industrialthreshold.energy.PortBudget;
import dev.industrialthreshold.research.DiscoveryClaims;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.energy.IEnergyStorage;

public final class SuppressorEntity extends BlockEntity implements IEnergyStorage {
    public static final String EFFECT = "industrial_threshold:phase_suppressor";
    public static final int RADIUS = 8;
    private static final int CAPACITY = 5_000_000;
    private static final Map<ServerLevel, Map<Long, Set<BlockPos>>> ACTIVE = new WeakHashMap<>();
    private final PortBudget input = new PortBudget();
    private int stored;
    private long paidTick = Long.MIN_VALUE;
    private boolean indexed;

    public SuppressorEntity(BlockPos pos, BlockState state) {
        super(IndustrialThreshold.SUPPRESSOR_ENTITY.get(), pos, state);
    }

    public static int demand() { return EnergyPrices.scaled(100_000, EnergyConfig.Device.SUPPRESSOR.factor()); }

    public enum State { LOCKED, WAIT_SIGNAL, NO_POWER, READY, ACTIVE }

    State state(ServerLevel server) {
        if (!DiscoveryClaims.get(server).unlocked(EFFECT)) return State.LOCKED;
        if (!server.hasNeighborSignal(worldPosition)) return State.WAIT_SIGNAL;
        if (paidTick == server.getGameTime()) return State.ACTIVE;
        return stored >= demand() ? State.READY : State.NO_POWER;
    }

    int inputLastTick() { return input.lastTick(level.getGameTime()); }

    private boolean pay(ServerLevel server) {
        if (!server.hasNeighborSignal(worldPosition)) return false;
        if (paidTick == server.getGameTime()) return true;
        int price = demand();
        if (stored < price || !DiscoveryClaims.get(server).unlocked(EFFECT)) return false;
        stored -= price;
        paidTick = server.getGameTime();
        setChanged();
        return true;
    }

    void serverTick(ServerLevel server) {
        if (pay(server)) {
            if (Math.floorMod(server.getGameTime() + worldPosition.asLong(), 100) == 0) level.playSound(null, worldPosition, dev.industrialthreshold.core.ExpeditionSounds.FIELD_PULSE.get(), net.minecraft.sounds.SoundSource.BLOCKS, .52f, 1f);
            if (!indexed) {
                ACTIVE.computeIfAbsent(server, ignored -> new HashMap<>())
                        .computeIfAbsent(ChunkPos.asLong(worldPosition), ignored -> new HashSet<>()).add(worldPosition);
                indexed = true;
            }
        } else removeField();
    }

    private void removeField() {
        if (!indexed || !(level instanceof ServerLevel server)) return;
        var chunks = ACTIVE.get(server);
        long chunk = ChunkPos.asLong(worldPosition);
        var positions = chunks.get(chunk);
        positions.remove(worldPosition);
        if (positions.isEmpty()) chunks.remove(chunk);
        if (chunks.isEmpty()) ACTIVE.remove(server);
        indexed = false;
    }

    public static boolean covers(ServerLevel server, Vec3 target) {
        var chunks = ACTIVE.get(server);
        if (chunks == null) return false;
        var center = BlockPos.containing(target);
        for (int x = (center.getX() - RADIUS) >> 4; x <= (center.getX() + RADIUS) >> 4; x++) {
            for (int z = (center.getZ() - RADIUS) >> 4; z <= (center.getZ() + RADIUS) >> 4; z++) {
                var positions = chunks.get(ChunkPos.asLong(x, z));
                if (positions == null) continue;
                var loaded = server.getChunkSource().getChunkNow(x, z);
                if (loaded == null || !server.shouldTickBlocksAt(ChunkPos.asLong(x, z))) continue;
                for (var pos : positions) {
                    if (pos.getCenter().distanceToSqr(target) <= RADIUS * RADIUS
                            && loaded.getBlockEntity(pos) instanceof SuppressorEntity device
                            && !device.isRemoved() && device.pay(server)) return true;
                }
            }
        }
        return false;
    }

    @Override public void setRemoved() { removeField(); super.setRemoved(); }
    @Override public void onChunkUnloaded() { removeField(); super.onChunkUnloaded(); }
    @Override public int receiveEnergy(int request, boolean simulate) {
        if (!(level instanceof ServerLevel server) || isRemoved()) return 0;
        int accepted = input.transfer(server.getGameTime(), Math.min(request, CAPACITY - stored), 200_000, simulate);
        if (!simulate && accepted > 0) { stored += accepted; setChanged(); }
        return accepted;
    }
    @Override public int extractEnergy(int request, boolean simulate) { return 0; }
    @Override public int getEnergyStored() { return stored; }
    @Override public int getMaxEnergyStored() { return CAPACITY; }
    @Override public boolean canReceive() { return true; }
    @Override public boolean canExtract() { return false; }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.saveAdditional(tag, lookup);
        tag.putInt("Stored", stored);
        tag.putLong("InputTick", input.tick());
        tag.putInt("Received", input.used());
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.loadAdditional(tag, lookup);
        stored = Math.clamp(tag.getInt("Stored"), 0, CAPACITY);
        input.restore(tag.getLong("InputTick"), tag.getInt("Received"));
        removeField();
        paidTick = Long.MIN_VALUE;
    }
}
