package dev.industrialthreshold.client;

import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.machine.AnchorMenu;
import dev.industrialthreshold.reality.StabilitySolver;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@EventBusSubscriber(modid = IndustrialThreshold.ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class AnchorScreen extends AbstractContainerScreen<AnchorMenu> {
    public AnchorScreen(AnchorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 240;
        imageHeight = 152;
    }

    @SubscribeEvent
    public static void register(RegisterMenuScreensEvent event) {
        event.register(IndustrialThreshold.ANCHOR_MENU.get(), AnchorScreen::new);
        event.register(IndustrialThreshold.POWER_MENU.get(), PowerScreen::new);
    }

    @Override protected void init() {
        super.init();
        for (int i = 0; i < 4; i++) {
            int preset = i;
            addRenderableWidget(Button.builder(Component.literal(Integer.toString(16 * (i + 1))), button ->
                    minecraft.gameMode.handleInventoryButtonClick(menu.containerId, preset))
                    .bounds(leftPos + 10 + i * 56, topPos + 120, 52, 20).build());
        }
    }

    @Override protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xff64695d);
        graphics.fill(leftPos + 2, topPos + 2, leftPos + imageWidth - 2, topPos + imageHeight - 2, 0xff242821);
    }

    @Override protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, 10, 9, 0xffeee7be);
        int radius = menu.radius();
        if (radius < 16 || radius > 64) return;
        line(graphics, 29, "buffer", menu.stored());
        line(graphics, 44, "input", menu.input());
        line(graphics, 59, "load", menu.paid(), StabilitySolver.requiredPower(radius));
        if (menu.stability() >= 0) line(graphics, 74, "field", menu.stability());
        line(graphics, 102, "radius", radius);
    }

    private void line(GuiGraphics graphics, int y, String key, Object... args) {
        graphics.drawString(font, Component.translatable("screen.industrial_threshold.anchor." + key, args), 10, y, 0xffe2e6db);
    }
}
