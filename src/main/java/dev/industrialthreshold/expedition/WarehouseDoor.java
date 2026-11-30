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

    public static boolean direct(BlockPos pos) { return Math.floorMod(pos.getX(), 16) == 4; }

    public static boolean socket(BlockPos pos) {
        return pos.getY() == 65 && Math.floorMod(pos.getZ(), 16) == 4
                && (direct(pos) || Math.floorMod(pos.getX(), 16) == 11);
    }

    /** Search only loaded neighbouring chunks for a usable frame location. */
    public static BlockPos echo(Level level, BlockPos origin, boolean distant) {
        if (level.dimension() != ThresholdTravel.LEVEL_ZERO && level.dimension() != ThresholdTravel.LEVEL_ONE) return null;
        BlockPos nearest = null;
        double best = 24 * 24;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                var pos = new BlockPos((origin.getX() & ~15) + dx*16 + (distant ? 11 : 4), 65,
                        (origin.getZ() & ~15) + dz*16 + 4);
                double distance = origin.distSqr(pos);
                if (distance >= best || !level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos)) continue;
                var state = level.getBlockState(pos);
                if (!state.is(Blocks.IRON_DOOR) && !(state.canBeReplaced() && level.getBlockState(pos.above()).canBeReplaced()
                        && Blocks.IRON_DOOR.defaultBlockState().canSurvive(level, pos))) continue;
                nearest = pos;
                best = distance;
            }
        }
        return nearest;
    }

    @Override public net.minecraft.world.InteractionResultHolder<net.minecraft.world.item.ItemStack> use(
            Level level, net.minecraft.world.entity.player.Player user, InteractionHand hand) {
        if (level.dimension() != ThresholdTravel.LEVEL_ZERO && level.dimension() != ThresholdTravel.LEVEL_ONE)
            return super.use(level,user,hand);
        if (user instanceof ServerPlayer player && !player.getCooldowns().isOnCooldown(this)) {
            boolean distant = player.isShiftKeyDown();
            var pos = echo(level, player.blockPosition(), distant);
            player.getCooldowns().addCooldown(this, 16);
            if (pos == null) message(player,"quiet");
            else {
                var sound = distant ? dev.industrialthreshold.core.ExpeditionSounds.DOUBLE_ECHO : dev.industrialthreshold.core.ExpeditionSounds.DOOR_ECHO;
                player.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(
                        sound, net.minecraft.sounds.SoundSource.BLOCKS, pos.getX()+.5, pos.getY()+.4, pos.getZ()+.5,
                        1.5f, 1f, level.random.nextLong()));
                player.serverLevel().sendParticles(player, net.minecraft.core.particles.ParticleTypes.END_ROD, true,
                        pos.getX()+.5,pos.getY()+.25,pos.getZ()+.5,distant ? 6 : 3,.12,.08,.12,.012);
                player.displayClientMessage(Component.translatable(distant ? "door.it.far_echo" : "door.it.echo",
                        FieldBearing.toward(player,pos.getX(),pos.getZ())),true);
            }
        }
        return net.minecraft.world.InteractionResultHolder.sidedSuccess(user.getItemInHand(hand),level.isClientSide);
    }

    @Override public InteractionResult useOn(UseOnContext context) {
        var level = context.getLevel();
        var pos = context.getClickedPos();
        var state = level.getBlockState(pos);
        if (!state.is(Blocks.IRON_DOOR) || level.dimension() != ThresholdTravel.LEVEL_ZERO && level.dimension() != ThresholdTravel.LEVEL_ONE)
            return InteractionResult.PASS;
        if (state.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER) pos = pos.below();
        if (!(context.getPlayer() instanceof ServerPlayer player)) return InteractionResult.SUCCESS;
        if (!socket(pos)) {
            message(player, "position");
            return InteractionResult.FAIL;
        }
        var server = player.serverLevel().getServer();
        var target = level.dimension() == ThresholdTravel.LEVEL_ZERO ? ThresholdTravel.LEVEL_ONE : ThresholdTravel.LEVEL_ZERO;
        var destination = server.getLevel(target);
        var endpoint = direct(pos) ? pos : new BlockPos(pos.getX() ^ 128, pos.getY(), pos.getZ());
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
