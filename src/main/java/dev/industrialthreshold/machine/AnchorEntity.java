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

public final class AnchorEntity extends BlockEntity implements IEnergyStorage {
    private final AnchorController anchor = new AnchorController();
    private int inputLastTick;
    private final PortBudget input = new PortBudget();
    public static final int INPUT_LIMIT = 200_000;

    public AnchorEntity(BlockPos pos, BlockState state) {
        super(IndustrialThreshold.ANCHOR_ENTITY.get(),pos,state);
    }

    public AnchorController controller() { return anchor; }

    public int inputLastTick() {
        long now = level.getGameTime();
        if (input.tick() == now) return inputLastTick;
        return input.tick() == now - 1 ? input.used() : 0;
    }

    void serverTick() {
        anchor.tick();
        if (level instanceof ServerLevel server)
            dev.industrialthreshold.reality.StabilityService.sampleAnchor(server, getBlockPos(), anchor);
        if (anchor.paid() > 0) setChanged();
    }

    public int receiveEnergy(int request, boolean simulate) {
        if (!(level instanceof ServerLevel server) || isRemoved()) return 0;
        int room = anchor.receive(request,true);
        if (!simulate && room > 0 && input.tick() != server.getGameTime())
            inputLastTick = inputLastTick();
        int accepted = input.transfer(server.getGameTime(),room,INPUT_LIMIT,simulate);
        if (!simulate && accepted > 0) {
            anchor.receive(accepted,false);
            setChanged();
        }
        return accepted;
    }

    public int getEnergyStored() { return PortBudget.feView(anchor.stored()); }
    public int getMaxEnergyStored() { return PortBudget.feView(AnchorController.CAPACITY); }
    public int extractEnergy(int request, boolean simulate) { return 0; }
    public boolean canExtract() { return false; }
    public boolean canReceive() { return true; }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.saveAdditional(tag,lookup);
        tag.putLong("Stored",anchor.stored());
        tag.putInt("Radius",anchor.radius());
        tag.putLong("InputTick",input.tick());
        tag.putInt("Received",input.used());
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.loadAdditional(tag,lookup);
        anchor.restore(tag.getLong("Stored"), tag.contains("Radius") ? tag.getInt("Radius") : 16);
        input.restore(tag.getLong("InputTick"),tag.getInt("Received"));
    }
}
