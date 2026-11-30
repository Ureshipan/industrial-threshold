package dev.industrialthreshold.machine;

import dev.industrialthreshold.core.*;
import dev.industrialthreshold.energy.*;
import dev.industrialthreshold.expedition.*;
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
    public SurveyDrill() { super(Properties.of().noOcclusion().strength(4)); }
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
        private long reserve;
        public Drive(BlockPos pos,BlockState state) { super(IndustrialThreshold.DRIVE.get(),pos,state); }
        private int cost() { return EnergyPrices.scaled(600_000_000,EnergyConfig.Device.DRILL.factor()); }
        void use(ServerPlayer p) {
            var sites = DeepSurvey.values();
            if (OriginOperation.socket(p.level()) && OriginOperation.ready(p)) {
                var status=OriginOperation.get(p.serverLevel()).bind(p,worldPosition);
                p.sendSystemMessage(status);
                p.sendSystemMessage(Component.translatable("origin.it.windings",OriginOperation.coilPairs(p.serverLevel(),worldPosition)));
                p.displayClientMessage(Component.translatable("origin.it.charge",originEnergy(),reserveCapacity()+cost()),true);
                return;
            }
            int slots=sites.length+OriginJourney.slots(p);
            int first = Math.floorMod(selection + (p.isShiftKeyDown() ? 1 : 0), slots);
            int choice = first;
            while (choice < sites.length && !sites[choice].available(p)) {
                choice = (choice+1)%slots;
                if (choice == first) {
                    p.displayClientMessage(Component.translatable("deep.it.no_address"),true);
                    return;
                }
            }
            if (choice != selection) { selection=choice; setChanged(); }
            if (selection>=sites.length) {
                int mode=selection-sites.length;
                if (!p.isShiftKeyDown() && energy>=cost() && OriginJourney.enter(p,worldPosition,mode)) {
                level.playSound(null, worldPosition, dev.industrialthreshold.core.ExpeditionSounds.DRIVE_STRIKE.get(), net.minecraft.sounds.SoundSource.BLOCKS, .52f, 1f);
                    energy-=cost();setChanged();return;
                }
                p.displayClientMessage(Component.translatable("origin.it.drive"+mode,energy,cost()),true);
                return;
            }
            var site = sites[selection];
            if (!p.isShiftKeyDown() && energy >= cost() && site.depart(p,worldPosition)) {
                level.playSound(null, worldPosition, dev.industrialthreshold.core.ExpeditionSounds.DRIVE_STRIKE.get(), net.minecraft.sounds.SoundSource.BLOCKS, .52f, 1f);
                energy -= cost(); setChanged(); return;
            }
            p.displayClientMessage(Component.translatable("deep.it.drive",
                    site.number,energy,cost()),true);
        }
        private long reserveCapacity() { return 2450L*OriginOperation.cost(); }
        public long originEnergy() { return reserve+energy; }
        public void payOriginTick(int payment) {
            if (payment<=0 || payment>originEnergy()) throw new IllegalStateException("Invalid Origin debit");
            int fromReserve=(int)Math.min(payment,reserve);
            reserve-=fromReserve;
            energy-=payment-fromReserve;
            setChanged();
        }
        public int receiveEnergy(int request,boolean simulate) {
            if (!(level instanceof ServerLevel server) || isRemoved()) return 0;
            boolean deep=OriginOperation.socket(server);
            long headroom=deep && OriginOperation.frame(server,worldPosition) ? Math.max(0,reserveCapacity()-reserve) : 0;
            int offer=(int)Math.min(request,Math.max(0,cost()-energy)+headroom);
            int pairs = headroom > 0 ? OriginOperation.coilPairs(server, worldPosition) : 0;
            int rate = deep ? 1_000_000 + pairs * 500_000 : 500_000;
            int accepted=input.transfer(server.getGameTime(),offer,
                    EnergyPrices.scaled(rate,(deep ? EnergyConfig.Device.ORIGIN : EnergyConfig.Device.DRILL).factor()),simulate);
            if (!simulate && accepted>0) {
                int banked=(int)Math.min(accepted,headroom);
                reserve+=banked;
                energy+=accepted-banked;
                setChanged();
            }
            return accepted;
        }
        public int extractEnergy(int n,boolean simulate) { return 0; }
        public int getEnergyStored() { return energy; }
        public int getMaxEnergyStored() { return cost(); }
        public boolean canExtract() { return false; }
        public boolean canReceive() { return true; }
        @Override protected void saveAdditional(CompoundTag tag,HolderLookup.Provider lookup) {
            super.saveAdditional(tag,lookup);
            tag.putLong("OriginReserve",reserve); tag.putInt("Energy",energy); tag.putInt("Selection",selection);
            tag.putLong("Tick",input.tick()); tag.putInt("Input",input.used());
        }
        @Override protected void loadAdditional(CompoundTag tag,HolderLookup.Provider lookup) {
            super.loadAdditional(tag,lookup);
            reserve=Math.clamp(tag.getLong("OriginReserve"),0,4_900_000_000L);
            energy = Math.clamp(tag.getInt("Energy"),0,1_200_000_000);
            selection = Math.clamp(tag.getInt("Selection"),0,DeepSurvey.values().length+2);
            input.restore(tag.getLong("Tick"),tag.getInt("Input"));
        }
    }
}
