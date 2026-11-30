package dev.industrialthreshold.client;

import dev.industrialthreshold.energy.GatewayBuffer;
import dev.industrialthreshold.machine.GatewayEntity;
import dev.industrialthreshold.machine.PowerMenu;
import dev.industrialthreshold.machine.ThresholdController;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import java.util.Locale;
import static dev.industrialthreshold.machine.PowerMenu.Meter.*;

public final class PowerScreen extends AbstractContainerScreen<PowerMenu> {
    public PowerScreen(PowerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 258;
        imageHeight = 124;
    }

    private net.minecraft.client.gui.components.Button testLoad;

    @Override protected void init() {
        super.init();
        testLoad = addRenderableWidget(net.minecraft.client.gui.components.Button.builder(Component.translatable("load.it.test"),
                b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId,0)).bounds(leftPos+139,topPos+6,110,17).build());
        testLoad.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("load.it.cost")));
    }

    @Override protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        testLoad.visible = menu.get(KIND) == PowerMenu.Kind.THRESHOLD.ordinal();
        testLoad.active = menu.get(TESTING) == 0 && menu.get(STATE) < ThresholdController.State.OPEN.ordinal() && menu.get(STORED)>=menu.get(HOLDING_COST);
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xff64695d);
        graphics.fill(leftPos + 2, topPos + 2, leftPos + imageWidth - 2, topPos + imageHeight - 2, 0xff242821);
    }

    @Override protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, 10, 10, 0xffeee7be);
        // Data slots arrive individually, so interpret role-specific state only within its range.
        int state = menu.get(STATE);
        if (menu.get(KIND) == PowerMenu.Kind.ENERGY_PORT.ordinal()) {
            var states = dev.industrialthreshold.machine.EnergyPortEntity.State.values();
            if (state < 0 || state >= states.length) return;
            line(graphics, 30, "port_" + states[state].name().toLowerCase(Locale.ROOT));
            line(graphics, 46, "buffer", menu.get(STORED), menu.get(CAPACITY));
            line(graphics, 62, "input", menu.get(PORT));
            line(graphics, 78, "output", menu.get(CHANNEL));
            return;
        }
        boolean suppression = menu.get(KIND) == PowerMenu.Kind.SUPPRESSOR.ordinal();
        if (suppression || menu.get(KIND) == PowerMenu.Kind.LABORATORY.ordinal()) {
            Enum<?>[] states = suppression ? dev.industrialthreshold.machine.SuppressorEntity.State.values()
                    : dev.industrialthreshold.machine.LaboratoryEntity.State.values();
            if (state < 0 || state >= states.length) return;
            line(graphics, 30, (suppression ? "suppressor_" : "lab_") + states[state].name().toLowerCase(Locale.ROOT));
            line(graphics, 46, "buffer", menu.get(STORED), menu.get(CAPACITY));
            line(graphics, 62, "input", menu.get(PORT));
            line(graphics, 78, "work_price", menu.get(WORK_PRICE));
            if (suppression) line(graphics, 97, "suppression_radius", dev.industrialthreshold.machine.SuppressorEntity.RADIUS);
            else if (menu.get(DURATION) > 0) line(graphics, 97, "paid_ticks", menu.get(PAID_TICKS), menu.get(DURATION));
            return;
        }
        boolean threshold = menu.get(KIND) == PowerMenu.Kind.THRESHOLD.ordinal();
        Enum<?>[] states = threshold ? ThresholdController.State.values() : GatewayEntity.Connection.values();
        if (state < 0 || state >= states.length) return;
        line(graphics, 30, states[state].name().toLowerCase(Locale.ROOT));
        line(graphics, 46, "buffer", menu.get(STORED), menu.get(CAPACITY));
        line(graphics, 62, menu.get(KIND) == PowerMenu.Kind.REMOTE_GATEWAY.ordinal() ? "output" : "input", menu.get(PORT));
        if (threshold) {
            line(graphics, 78, "holding", menu.get(HOLDING_COST));
            if (menu.get(GRACE) > 0) line(graphics, 97, "closing", menu.get(GRACE));
            else if (state != ThresholdController.State.OPEN.ordinal()) line(graphics, 97, "opening", menu.get(OPENING_COST));
            int supply = menu.get(MEASURED), deficit = menu.get(HOLDING_COST)-supply;
            if (menu.get(TESTING) != 0) line(graphics,110,"testing");
            else if (supply >= 0) {
                long reserve = menu.get(STORED);
                if (state < ThresholdController.State.OPEN.ordinal()) reserve = Math.max(0, reserve-menu.get(OPENING_COST));
                if (deficit <= 0) line(graphics,110,"sustained",supply);
                else line(graphics,110,"forecast",supply,reserve/deficit/20);
            }
        } else {
            line(graphics, 78, "channel", menu.get(CHANNEL), GatewayBuffer.BANDWIDTH);
            line(graphics, 97, "credit", menu.get(CREDIT));
        }
    }

    private void line(GuiGraphics graphics, int y, String key, Object... args) {
        graphics.drawString(font, Component.translatable("screen.industrial_threshold.power." + key, args), 10, y, 0xffe2e6db);
    }
}
