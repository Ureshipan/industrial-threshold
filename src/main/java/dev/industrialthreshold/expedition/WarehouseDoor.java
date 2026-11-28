package dev.industrialthreshold.expedition;

import dev.industrialthreshold.core.IndustrialThreshold;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = IndustrialThreshold.ID)
public final class WarehouseDoor extends Item {
    private static final int TIMEOUT = 100;
    private static final TicketType<UUID> TICKET = TicketType.create("industrial_threshold:warehouse_door", UUID::compareTo, TIMEOUT);
    private static final Map<MinecraftServer, Map<UUID, Request>> PENDING = new WeakHashMap<>();
    private record Request(ResourceKey<Level> source, ResourceKey<Level> target, BlockPos door, BlockPos destination, InteractionHand hand, long expiry) {}

    public WarehouseDoor(Properties properties) { super(properties); }

    @Override public InteractionResult useOn(UseOnContext context) {
        var level = context.getLevel();
        var pos = context.getClickedPos();
        var state = level.getBlockState(pos);
        if (!state.is(Blocks.IRON_DOOR) || level.dimension() != ThresholdTravel.LEVEL_ZERO && level.dimension() != ThresholdTravel.LEVEL_ONE)
            return InteractionResult.PASS;
        if (state.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER) pos = pos.below();
        if (!(context.getPlayer() instanceof ServerPlayer player)) return InteractionResult.SUCCESS;
        int localX = Math.floorMod(pos.getX(), 16);
        if (pos.getY() != 65 || (localX != 4 && localX != 11) || Math.floorMod(pos.getZ(), 16) != 4) {
            message(player, "position");
            return InteractionResult.FAIL;
        }
        var server = player.serverLevel().getServer();
        var target = level.dimension() == ThresholdTravel.LEVEL_ZERO ? ThresholdTravel.LEVEL_ONE : ThresholdTravel.LEVEL_ZERO;
        var destination = server.getLevel(target);
        var endpoint = localX == 4 ? pos : new BlockPos(pos.getX() ^ 128, pos.getY(), pos.getZ());
        if (destination == null || !destination.getWorldBorder().isWithinBounds(endpoint)
                || !eligible(player, pos, context.getHand())) return InteractionResult.FAIL;
        var pending = PENDING.computeIfAbsent(server, ignored -> new HashMap<>());
        if (!pending.containsKey(player.getUUID()) && pending.size() < 16) {
            pending.put(player.getUUID(), new Request(level.dimension(), target, pos, endpoint, context.getHand(), level.getGameTime() + TIMEOUT));
            destination.getChunkSource().addRegionTicket(TICKET, new ChunkPos(endpoint), 1, player.getUUID());
            message(player, "loading");
        } else message(player, "busy");
        return InteractionResult.CONSUME;
    }

    private static boolean eligible(ServerPlayer player, BlockPos pos, InteractionHand hand) {
        var data = player.getPersistentData();
        return player.isAlive() && !player.isSpectator() && !player.isPassenger() && !player.isVehicle()
                && player.canInteractWithBlock(pos, 0) && player.getItemInHand(hand).is(IndustrialThreshold.PHASE_CRYSTAL.get())
                && (!data.contains(ThresholdTravel.LAST_TRAVEL) || player.serverLevel().getGameTime() - data.getLong(ThresholdTravel.LAST_TRAVEL) >= 20);
    }

    private static void message(ServerPlayer player, String key) {
        player.displayClientMessage(Component.translatable("door.industrial_threshold." + key), true);
    }

    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        var server = event.getServer();
        var pending = PENDING.get(server);
        if (pending == null) return;
        var requests = pending.entrySet().iterator();
        while (requests.hasNext()) {
            var entry = requests.next();
            var request = entry.getValue();
            var player = server.getPlayerList().getPlayer(entry.getKey());
            var target = server.getLevel(request.target());
            var pos = request.door();
            var chunk = new ChunkPos(request.destination());
            if (target != null && player != null && player.level().dimension() == request.source()
                    && eligible(player, pos, request.hand()) && player.serverLevel().getBlockState(pos).is(Blocks.IRON_DOOR)
                    && target.getGameTime() < request.expiry()) {
                if (target.getChunkSource().getChunkNow(chunk.x, chunk.z) == null) continue;
                var landing = ThresholdTravel.landingNear(target, request.destination());
                if (landing.isPresent()) {
                    var feet = landing.get();
                    ExpeditionJournal.visit(player);
                    player.teleportTo(target, feet.getX()+.5, feet.getY(), feet.getZ()+.5, player.getYRot(), player.getXRot());
                    if (player.level() == target) {
                        player.getPersistentData().putLong(ThresholdTravel.LAST_TRAVEL, target.getGameTime());
                        DoorObservations.record(ExpeditionJournal.data(player), pos, feet,
                                request.source() == ThresholdTravel.LEVEL_ONE, target.getGameTime());
                        if (request.source() == ThresholdTravel.LEVEL_ONE) WarehouseSurvey.returned(player);
                        player.fallDistance = 0;
                        ExpeditionJournal.visit(player);
                    }
                } else {
                    DoorObservations.obstructed(player, pos, request.source() == ThresholdTravel.LEVEL_ONE);
                    message(player, "obstructed");
                }
            } else if (player != null) message(player, "cancelled");
            if (target != null) target.getChunkSource().removeRegionTicket(TICKET, chunk, 1, entry.getKey());
            requests.remove();
        }
        if (pending.isEmpty()) PENDING.remove(server);
    }
}
