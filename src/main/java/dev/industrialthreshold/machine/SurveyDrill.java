package dev.industrialthreshold.machine;

import dev.industrialthreshold.core.*;
import dev.industrialthreshold.energy.*;
import dev.industrialthreshold.expedition.DeepSurvey;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.energy.IEnergyStorage;

public final class SurveyDrill extends Block implements EntityBlock {
    public SurveyDrill() { super(Properties.of().strength(4)); }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Drive(pos,state); }
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer p && level.getBlockEntity(pos) instanceof Drive drive
                && p.canInteractWithBlock(pos,0)) drive.use(p);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public static final class Drive extends BlockEntity implements IEnergyStorage {
        private final PortBudget input = new PortBudget();
        private int energy;
        private int selection;
        public Drive(BlockPos pos,BlockState state) { super(IndustrialThreshold.DRIVE.get(),pos,state); }
        private int cost() { return EnergyPrices.scaled(600_000_000,EnergyConfig.factor()); }
        void use(ServerPlayer p) {
            var sites = DeepSurvey.values();
            if (p.isShiftKeyDown()) { selection = (selection+1)%sites.length; setChanged(); }
            var site = sites[selection];
            if (!p.isShiftKeyDown() && energy >= cost() && site.depart(p,worldPosition)) {
                energy -= cost(); setChanged(); return;
            }
            p.displayClientMessage(Component.translatable(site.available(p) ? "deep.it.drive" : "deep.it.drive_locked",
                    site.number,energy,cost()),true);
        }
        public int receiveEnergy(int request,boolean simulate) {
            if (!(level instanceof ServerLevel server) || isRemoved()) return 0;
            int accepted = input.transfer(server.getGameTime(),Math.min(request,getMaxEnergyStored()-energy),
                    EnergyPrices.scaled(500_000,EnergyConfig.factor()),simulate);
            if (!simulate && accepted > 0) { energy += accepted; setChanged(); }
            return accepted;
        }
        public int extractEnergy(int n,boolean simulate) { return 0; }
        public int getEnergyStored() { return energy; }
        public int getMaxEnergyStored() { return cost(); }
        public boolean canExtract() { return false; }
        public boolean canReceive() { return true; }
        @Override protected void saveAdditional(CompoundTag tag,HolderLookup.Provider lookup) {
            super.saveAdditional(tag,lookup);
            tag.putInt("Energy",energy); tag.putInt("Selection",selection);
            tag.putLong("Tick",input.tick()); tag.putInt("Input",input.used());
        }
        @Override protected void loadAdditional(CompoundTag tag,HolderLookup.Provider lookup) {
            super.loadAdditional(tag,lookup);
            energy = Math.clamp(tag.getInt("Energy"),0,1_200_000_000);
            selection = Math.clamp(tag.getInt("Selection"),0,DeepSurvey.values().length-1);
            input.restore(tag.getLong("Tick"),tag.getInt("Input"));
        }
    }
}
