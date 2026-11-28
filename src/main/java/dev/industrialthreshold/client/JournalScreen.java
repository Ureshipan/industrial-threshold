package dev.industrialthreshold.client;

import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.expedition.JournalPages;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@EventBusSubscriber(modid = IndustrialThreshold.ID, value = Dist.CLIENT)
public final class JournalScreen {
    @SubscribeEvent public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(JournalPages.TYPE, JournalPages.CODEC, (payload, context) ->
                Minecraft.getInstance().setScreen(new BookViewScreen(new BookViewScreen.BookAccess(payload.pages()))));
    }
}
