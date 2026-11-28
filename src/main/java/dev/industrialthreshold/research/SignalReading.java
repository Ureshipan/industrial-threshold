package dev.industrialthreshold.research;

import dev.industrialthreshold.core.IndustrialThreshold;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** A local instrument reading. A distant signal never transmits its location. */
public record SignalReading(int strength, int bearing) implements CustomPacketPayload {
    public static final Type<SignalReading> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(IndustrialThreshold.ID, "signal_reading"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SignalReading> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SignalReading::strength, ByteBufCodecs.VAR_INT, SignalReading::bearing, SignalReading::new);
    @Override public Type<SignalReading> type() { return TYPE; }

    @EventBusSubscriber(modid = IndustrialThreshold.ID, value = Dist.DEDICATED_SERVER)
    public static final class ServerRegistration {
        @SubscribeEvent public static void register(RegisterPayloadHandlersEvent event) {
            event.registrar("1").playToClient(TYPE, CODEC, (reading, context) -> {});
        }
    }
}
