package dev.industrialthreshold.machine;

import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.expedition.ThresholdTravel;
import dev.industrialthreshold.reality.StabilityService;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;

public final class AnchorMenu extends AbstractContainerMenu {
    private static final int RADIUS = 0, STORED = 1, PAID = 2, INPUT = 3, STABILITY = 4, DEMAND = 5;
    private final SimpleContainerData readings = new SimpleContainerData(6);
    private final AnchorEntity anchor;

    public AnchorMenu(int id, Inventory inventory) {
        this(id, inventory, null);
    }

    public AnchorMenu(int id, Inventory inventory, AnchorEntity anchor) {
        super(IndustrialThreshold.ANCHOR_MENU.get(), id);
        this.anchor = anchor;
        addDataSlots(readings);
        refresh();
    }

    private void refresh() {
        if (anchor == null || !(anchor.getLevel() instanceof ServerLevel level)) return;
        readings.set(RADIUS, anchor.controller().radius());
        readings.set(STORED, anchor.getEnergyStored());
        readings.set(DEMAND, anchor.controller().requiredPower());
        readings.set(PAID, anchor.controller().paid());
        readings.set(INPUT, anchor.inputLastTick());
        readings.set(STABILITY, level.dimension() == ThresholdTravel.LEVEL_ZERO
                ? (int) Math.round(100 * StabilityService.at(level, anchor.getBlockPos()).value()) : -1);
    }

    @Override public void broadcastChanges() {
        refresh();
        super.broadcastChanges();
    }

    public int radius() { return readings.get(RADIUS); }
    public int stored() { return readings.get(STORED); }
    public int demand() { return readings.get(DEMAND); }
    public int paid() { return readings.get(PAID); }
    public int input() { return readings.get(INPUT); }
    public int stability() { return readings.get(STABILITY); }

    @Override public boolean stillValid(Player player) {
        return anchor != null && !anchor.isRemoved() && player.level() == anchor.getLevel()
                && player.canInteractWithBlock(anchor.getBlockPos(), 0);
    }

    @Override public boolean clickMenuButton(Player player, int button) {
        if (!stillValid(player) || player.containerMenu != this || button < 0 || button > 3) return false;
        anchor.controller().setRadius(16 * (button + 1));
        anchor.setChanged();
        broadcastChanges();
        return true;
    }

    @Override public ItemStack quickMoveStack(Player player, int slot) { return ItemStack.EMPTY; }
}
