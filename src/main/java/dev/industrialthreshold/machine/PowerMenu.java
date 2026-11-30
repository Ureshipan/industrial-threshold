package dev.industrialthreshold.machine;

import dev.industrialthreshold.core.IndustrialThreshold;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Read-only server telemetry for the portal controller and both gateway endpoints. */
public final class PowerMenu extends AbstractContainerMenu {
    public enum Meter { KIND, STATE, STORED, CAPACITY, PORT, CHANNEL, CREDIT, GRACE, OPENING_COST, HOLDING_COST, WORK_PRICE, PAID_TICKS, DURATION, MEASURED, TESTING }
    public enum Kind { THRESHOLD, HOME_GATEWAY, REMOTE_GATEWAY, LABORATORY, SUPPRESSOR, ENERGY_PORT }
    private final SimpleContainerData data = new SimpleContainerData(Meter.values().length);
    private final BlockEntity device;

    public PowerMenu(int id, Inventory inventory) { this(id, (BlockEntity) null); }

    private PowerMenu(int id, BlockEntity device) {
        super(IndustrialThreshold.POWER_MENU.get(), id);
        this.device = device;
        addDataSlots(data);
        refresh();
    }

    static void open(ServerPlayer viewer, BlockEntity device) {
        if (device.getLevel() != viewer.level() || device.isRemoved() || !viewer.canInteractWithBlock(device.getBlockPos(), 0)) return;
        viewer.openMenu(new SimpleMenuProvider((id, inventory, player) -> new PowerMenu(id, device),
                device.getBlockState().getBlock().getName()));
    }

    private void refresh() {
        if (device instanceof ThresholdEntity gate) {
            set(Meter.KIND, Kind.THRESHOLD.ordinal());
            set(Meter.STATE, gate.state().ordinal());
            set(Meter.STORED, gate.getEnergyStored());
            set(Meter.CAPACITY, gate.getMaxEnergyStored());
            set(Meter.PORT, gate.inputLastTick());
            set(Meter.OPENING_COST, gate.openingCost());
            set(Meter.HOLDING_COST, gate.holdingCost());
            set(Meter.GRACE, gate.graceRemaining());
            set(Meter.MEASURED, gate.measuredInput());
            set(Meter.TESTING, gate.testing() ? 1 : 0);
        } else if (device instanceof SuppressorEntity suppressor && device.getLevel() instanceof ServerLevel level) {
            set(Meter.KIND, Kind.SUPPRESSOR.ordinal());
            set(Meter.STATE, suppressor.state(level).ordinal());
            set(Meter.STORED, suppressor.getEnergyStored());
            set(Meter.CAPACITY, suppressor.getMaxEnergyStored());
            set(Meter.PORT, suppressor.inputLastTick());
            set(Meter.WORK_PRICE, SuppressorEntity.demand());
        } else if (device instanceof LaboratoryEntity lab) {
            set(Meter.KIND, Kind.LABORATORY.ordinal());
            set(Meter.STATE, lab.state().ordinal());
            set(Meter.STORED, lab.getEnergyStored());
            set(Meter.CAPACITY, lab.getMaxEnergyStored());
            set(Meter.PORT, lab.inputLastTick());
            set(Meter.WORK_PRICE, lab.demand());
            set(Meter.PAID_TICKS, lab.paidTicks());
            set(Meter.DURATION, lab.duration());
        } else if (device instanceof EnergyPortEntity port) {
            set(Meter.KIND, Kind.ENERGY_PORT.ordinal());
            set(Meter.STATE, port.state().ordinal());
            set(Meter.STORED, port.getEnergyStored());
            set(Meter.CAPACITY, port.getMaxEnergyStored());
            set(Meter.PORT, port.inputLastTick());
            set(Meter.CHANNEL, port.outputLastTick());
        } else if (device instanceof GatewayEntity gateway && gateway.getLevel() instanceof ServerLevel level) {
            set(Meter.KIND, (gateway.canReceive() ? Kind.HOME_GATEWAY : Kind.REMOTE_GATEWAY).ordinal());
            var other = gateway.linkedPeer(level);
            var home = gateway.canReceive() ? gateway : other;
            set(Meter.STATE, gateway.connection(other).ordinal());
            set(Meter.STORED, gateway.getEnergyStored());
            set(Meter.CAPACITY, gateway.getMaxEnergyStored());
            set(Meter.PORT, gateway.localFlow());
            set(Meter.CHANNEL, home == null ? 0 : home.channelFlow(level.getGameTime()));
            set(Meter.CREDIT, home == null ? 0 : home.creditedFlow(level.getGameTime()));
        }
    }

    @Override public boolean clickMenuButton(Player player, int action) {
        if (action != 0 || player.containerMenu != this || !stillValid(player) || !(device instanceof ThresholdEntity gate)) return false;
        return gate.startTrial();
    }

    private void set(Meter meter, int value) { data.set(meter.ordinal(), value); }
    public int get(Meter meter) { return data.get(meter.ordinal()); }

    @Override public void broadcastChanges() {
        refresh();
        super.broadcastChanges();
    }

    @Override public boolean stillValid(Player player) {
        return device != null && device.getLevel() == player.level() && !device.isRemoved()
                && player.canInteractWithBlock(device.getBlockPos(), 0);
    }

    @Override public ItemStack quickMoveStack(Player player, int slot) { return ItemStack.EMPTY; }
}
