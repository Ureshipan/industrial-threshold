package dev.industrialthreshold.machine;

import dev.industrialthreshold.core.EnergyConfig;
import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.energy.EnergyPrices;
import dev.industrialthreshold.energy.PortBudget;
import dev.industrialthreshold.expedition.ThresholdTravel;
import dev.industrialthreshold.research.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;

public final class LaboratoryEntity extends BlockEntity implements IEnergyStorage {
    public static final int CAPACITY = 5_000_000;
    private final PortBudget input = new PortBudget();
    private CompoundTag unreadable;
    private int stored;
    private String research = "", unlock = "";
    private int remaining, total, price;
    private int warehouseAnchors;
    private UUID operator;
    private long evacuationCount;

    public LaboratoryEntity(BlockPos pos, BlockState state) {
        super(IndustrialThreshold.LAB_ENTITY.get(), pos, state);
    }

    Component interact(ServerPlayer player, net.minecraft.world.InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (unreadable != null) return Component.translatable("lab.industrial_threshold.invalid");
        var server = player.serverLevel();
        if (remaining == 0 && held.is(net.minecraft.world.item.Items.AMETHYST_SHARD)) {
            if (!DiscoveryClaims.get(server).unlocked(SuppressorEntity.EFFECT)) return Component.translatable("screen.industrial_threshold.power.suppressor_locked");
            var result = net.minecraft.world.item.ItemUtils.createFilledResult(held, player, IndustrialThreshold.PHASE_CRYSTAL.toStack());
            player.setItemInHand(hand, result);
            return Component.translatable("lab.industrial_threshold.calibrated");
        }
        if (remaining > 0 || (!held.isEmpty() && !held.is(IndustrialThreshold.SAMPLE.get()))) return status();
        var archive = DiscoveryClaims.get(server);
        var registry = server.registryAccess().registryOrThrow(ResearchRegistry.KEY);
        var options = registry.stream().filter(archive::eligible).sorted(Comparator.comparing(ResearchDefinition::id)).toList();
        var remote = server.getServer().getLevel(ThresholdTravel.LEVEL_ZERO);
        if (remote == null) return Component.translatable("lab.industrial_threshold.rejected");
        // Inspect the held sample first, then the rest of the main inventory.
        var candidates = new ArrayList<AnomalySample>();
        AnomalySample.verify(held, remote, archive).ifPresent(candidates::add);
        for (var stack : player.getInventory().items) {
            if (stack != held) AnomalySample.verify(stack, remote, archive).ifPresent(candidates::add);
        }
        int minimumRequiredAnchors = 0;
        for (var definition : options) {
            var needed = new HashMap<>(definition.samples());
            var addresses = new HashSet<Long>();
            var inputs = new ArrayList<ItemStack>();
            for (var sample : candidates) {
                if (!needed.containsKey(sample.type()) || !addresses.add(sample.address())) continue;
                inputs.add(sample.stack());
                needed.compute(sample.type(), (key, count) -> count == 1 ? null : count - 1);
            }
            if (!needed.isEmpty()) continue;
            if (held.isEmpty() ? !definition.samples().isEmpty() : !inputs.contains(held)) continue;
            double factor = EnergyConfig.Device.LABORATORY.factor();
            if (definition.energyPerTick() * factor > CAPACITY) continue;
            if (!hasInfrastructure(server, definition.warehouseAnchors())) {
                int required = definition.warehouseAnchors();
                if (minimumRequiredAnchors == 0 || required < minimumRequiredAnchors) minimumRequiredAnchors = required;
                continue;
            }
            if (!archive.reserve(definition, addresses)) continue;
            inputs.forEach(stack -> stack.shrink(1));
            operator = player.getUUID();
            evacuationCount = archive.evacuationCount(operator);
            research = definition.id();
            unlock = definition.unlock();
            warehouseAnchors = definition.warehouseAnchors();
            remaining = total = definition.durationTicks();
            price = EnergyPrices.scaled(definition.energyPerTick(), factor);
            setChanged();
            return status();
        }
        if (minimumRequiredAnchors > 0) return Component.translatable("lab.industrial_threshold.infrastructure", minimumRequiredAnchors);
        return held.isEmpty() ? status() : Component.translatable("lab.industrial_threshold.rejected");
    }

    public enum State { IDLE, WORKING, NO_POWER, UNSTABLE, INVALID, NO_ANCHORS }

    private boolean hasInfrastructure(ServerLevel server, int required) {
        return required == 0 || server.dimension() == ThresholdTravel.LEVEL_ONE
                && dev.industrialthreshold.reality.StabilityService.at(server, worldPosition).poweredAnchors() >= required;
    }

    State state() {
        if (unreadable != null || level instanceof ServerLevel server && !DiscoveryClaims.get(server).available()) return State.INVALID;
        if (remaining == 0) return State.IDLE;
        if (level instanceof ServerLevel server && !dev.industrialthreshold.reality.StabilityService.researchAllowed(server, worldPosition)) return State.UNSTABLE;
        if (level instanceof ServerLevel server && !hasInfrastructure(server, warehouseAnchors)) return State.NO_ANCHORS;
        return stored < price ? State.NO_POWER : State.WORKING;
    }

    int demand() { return remaining > 0 ? price : 0; }
    int duration() { return remaining > 0 ? total : 0; }
    int paidTicks() { return duration() - remaining; }
    int inputLastTick() { return input.lastTick(level.getGameTime()); }

    private Component status() {
        if (state() == State.NO_ANCHORS) return Component.translatable("lab.industrial_threshold.infrastructure", warehouseAnchors);
        if (state() == State.UNSTABLE)
            return Component.translatable("lab.industrial_threshold.unstable", total - remaining, total);
        return remaining == 0 ? Component.translatable("lab.industrial_threshold.idle", stored, CAPACITY)
                : Component.translatable(stored < price ? "lab.industrial_threshold.paused" : "lab.industrial_threshold.running",
                        research, total - remaining, total, price, stored);
    }

    void serverTick() {
        if (unreadable != null || remaining <= 0 || !(level instanceof ServerLevel server)) return;
        var archive = DiscoveryClaims.get(server);
        if (!archive.available()) return;
        if (archive.finished(research) || archive.evacuationCount(operator) != evacuationCount) {
            remaining = 0;
            research = unlock = "";
            setChanged();
            return;
        }
        if (!dev.industrialthreshold.reality.StabilityService.researchAllowed(server, worldPosition) || !hasInfrastructure(server, warehouseAnchors) || stored < price) return;
        stored -= price;
        if ((total - remaining) % 100 == 0) level.playSound(null, worldPosition, dev.industrialthreshold.core.ExpeditionSounds.LAB_MOTOR.get(), net.minecraft.sounds.SoundSource.BLOCKS, .52f, 1f);
        if (--remaining == 0) {
            if (archive.complete(research, unlock)) {
                var explorer = server.getServer().getPlayerList().getPlayer(operator);
                if (explorer != null) dev.industrialthreshold.expedition.ExpeditionJournal.remind(explorer);
                server.playSound(null, worldPosition, dev.industrialthreshold.core.ExpeditionSounds.ANALYSIS.get(),
                        net.minecraft.sounds.SoundSource.BLOCKS, .55f, 1);
            }
            research = unlock = "";
        }
        setChanged();
    }

    public int receiveEnergy(int request, boolean simulate) {
        if (unreadable != null || !(level instanceof ServerLevel server) || isRemoved()) return 0;
        int accepted = input.transfer(server.getGameTime(), Math.min(request, CAPACITY - stored), 200_000, simulate);
        if (accepted > 0 && !simulate) {
            stored += accepted;
            setChanged();
        }
        return accepted;
    }
    public boolean canReceive() { return unreadable == null; }
    public boolean canExtract() { return false; }
    public int extractEnergy(int request, boolean simulate) { return 0; }
    public int getEnergyStored() { return stored; }
    public int getMaxEnergyStored() { return CAPACITY; }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.saveAdditional(tag, lookup);
        if (unreadable != null) {
            tag.merge(unreadable);
            return;
        }
        tag.putInt("LabVersion", 1);
        tag.putInt("Stored", stored);
        tag.putLong("InputTick", input.tick());
        tag.putInt("Received", input.used());
        if (remaining > 0) {
            tag.putUUID("Operator", operator);
            tag.putLong("EvacuationsAtStart", evacuationCount);
            tag.putString("Research", research);
            tag.putString("Unlock", unlock);
            tag.putInt("Price", price);
            tag.putInt("WarehouseAnchors", warehouseAnchors);
            tag.putInt("Total", total);
            tag.putInt("Remaining", remaining);
        }
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.loadAdditional(tag, lookup);
        unreadable = null;
        stored = Math.clamp(tag.getInt("Stored"), 0, CAPACITY);
        input.restore(tag.getLong("InputTick"), tag.getInt("Received"));
        operator = tag.hasUUID("Operator") ? tag.getUUID("Operator") : null;
        evacuationCount = tag.getLong("EvacuationsAtStart");
        research = tag.getString("Research");
        unlock = tag.getString("Unlock");
        total = tag.getInt("Total");
        remaining = tag.getInt("Remaining");
        price = tag.getInt("Price");
        warehouseAnchors = tag.getInt("WarehouseAnchors");
        if ((tag.contains("LabVersion") && tag.getInt("LabVersion") != 1) || (remaining != 0 && (operator == null || warehouseAnchors < 0 || evacuationCount < 0 || remaining < 0 || remaining > total || price <= 0 || price > CAPACITY
                || research.isEmpty() || unlock.isEmpty()))) {
            unreadable = tag.copy();
            com.mojang.logging.LogUtils.getLogger().error("Unsupported or invalid laboratory save at {}. Work suspended.", worldPosition);
        }
    }
}
