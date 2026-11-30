package dev.industrialthreshold.client;

import dev.industrialthreshold.core.IndustrialThreshold;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@EventBusSubscriber(modid = IndustrialThreshold.ID, value = Dist.CLIENT)
public final class FieldTooltips {
    @SubscribeEvent public static void describe(ItemTooltipEvent event) {
        var id = BuiltInRegistries.ITEM.getKey(event.getItemStack().getItem());
        if (id.getNamespace().equals(IndustrialThreshold.ID)) {
            event.getToolTip().add(Component.translatable(Screen.hasShiftDown() ? id.toLanguageKey("guide") : "field.it.hold_shift")
                    .withStyle(ChatFormatting.GRAY));
            if (Screen.hasShiftDown()) event.getToolTip().add(Component.translatable("manual.it.tooltip").withStyle(ChatFormatting.DARK_AQUA));
        }
    }
}
