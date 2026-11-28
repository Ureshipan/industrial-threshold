package dev.industrialthreshold.expedition;

import dev.industrialthreshold.core.IndustrialThreshold;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public record JournalPages(List<Component> pages) implements CustomPacketPayload {
    public static final Type<JournalPages> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(IndustrialThreshold.ID, "journal_pages"));
    public static final StreamCodec<RegistryFriendlyByteBuf, JournalPages> CODEC = ComponentSerialization.STREAM_CODEC
            .apply(ByteBufCodecs.list()).map(JournalPages::new, JournalPages::pages);
    @Override public Type<JournalPages> type() { return TYPE; }

    @EventBusSubscriber(modid = IndustrialThreshold.ID, value = Dist.DEDICATED_SERVER)
    public static final class ServerRegistration {
        @SubscribeEvent public static void register(RegisterPayloadHandlersEvent event) {
            event.registrar("1").playToClient(TYPE, CODEC, (payload, context) -> {
                throw new IllegalStateException("Journal pages received on a dedicated server");
            });
        }
    }
}
