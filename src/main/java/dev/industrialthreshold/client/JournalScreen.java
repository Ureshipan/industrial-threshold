package dev.industrialthreshold.client;

import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.expedition.JournalPages;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@EventBusSubscriber(modid = IndustrialThreshold.ID, value = Dist.CLIENT)
public final class JournalScreen {
    @SubscribeEvent public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(dev.industrialthreshold.research.SignalReading.TYPE,
                dev.industrialthreshold.research.SignalReading.CODEC, (reading, context) -> OfficeInstrument.read(reading));
        event.registrar("2").playToClient(JournalPages.TYPE, JournalPages.CODEC, (payload, context) ->
                FieldDesk.open(payload));
    }
}
