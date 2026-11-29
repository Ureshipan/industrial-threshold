package dev.industrialthreshold.expedition;

import dev.industrialthreshold.core.IndustrialThreshold;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@EventBusSubscriber(modid = IndustrialThreshold.ID)
public record JournalRecall(boolean emergency) implements CustomPacketPayload {
    public static final Type<JournalRecall> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(IndustrialThreshold.ID, "journal_recall"));
    public static final StreamCodec<RegistryFriendlyByteBuf, JournalRecall> CODEC =
            ByteBufCodecs.BOOL.map(JournalRecall::new, JournalRecall::emergency).cast();

    @Override public Type<JournalRecall> type() { return TYPE; }

    @SubscribeEvent public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(TYPE, CODEC, (request, context) -> {
            if (context.player() instanceof ServerPlayer player) request.activate(player);
        });
    }

    public boolean activate(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator() || !player.isHolding(IndustrialThreshold.JOURNAL.get())) return false;
        try {
            return ThresholdTravel.returnHome(player, emergency) == 1;
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException failure) {
            player.displayClientMessage(net.minecraft.network.chat.ComponentUtils.fromMessage(failure.getRawMessage()), true);
            return false;
        }
    }
}
