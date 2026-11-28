package dev.industrialthreshold.machine;

import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.energy.GatewayBuffer;
import dev.industrialthreshold.energy.PortBudget;
import dev.industrialthreshold.expedition.ThresholdTravel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import java.util.UUID;

public final class GatewayEntity extends BlockEntity implements IEnergyStorage {
    private static final String SELECTION = "industrial_threshold:gateway_selection";
    private final GatewayBuffer buffer = new GatewayBuffer();
    private final PortBudget localPort = new PortBudget();
    private final PortBudget channel = new PortBudget();
    private final PortBudget delivered = new PortBudget();
    private UUID owner;
    private UUID link;
    private BlockPos peer;
    private ResourceLocation remoteDimension = ThresholdTravel.LEVEL_ZERO.location();
    private boolean offering;

    public GatewayEntity(BlockPos pos, BlockState state) {
        super(IndustrialThreshold.GATEWAY_ENTITY.get(), pos, state);
    }

    public boolean canReceive() { return level instanceof ServerLevel && level.dimension() == Level.OVERWORLD && !isRemoved(); }
    public boolean canExtract() { return level instanceof ServerLevel && (level.dimension() == ThresholdTravel.LEVEL_ZERO || level.dimension() == ThresholdTravel.LEVEL_ONE || level.dimension()==dev.industrialthreshold.expedition.OriginOperation.ORIGIN || dev.industrialthreshold.expedition.DeepSurvey.of(level.dimension()) != null) && !isRemoved(); }
    public int getEnergyStored() { return PortBudget.feView(buffer.stored()); }
    public int getMaxEnergyStored() { return PortBudget.feView(GatewayBuffer.CAPACITY); }

    public int receiveEnergy(int request, boolean simulate) {
        if (!canReceive()) return 0;
        int amount = localPort.transfer(level.getGameTime(), buffer.receive(request, true), GatewayBuffer.BANDWIDTH, simulate);
        if (!simulate && buffer.receive(amount, false) > 0) setChanged();
        return amount;
    }

    public int extractEnergy(int request, boolean simulate) {
        if (!canExtract() || offering) return 0;
        int amount = localPort.transfer(level.getGameTime(), buffer.extract(request, true), GatewayBuffer.BANDWIDTH, simulate);
        if (!simulate && buffer.extract(amount, false) > 0) setChanged();
        return amount;
    }

    private static GatewayEntity loaded(ServerLevel target, BlockPos pos) {
        if (target == null || pos == null || !target.isLoaded(pos)) return null;
        return target.getBlockEntity(pos) instanceof GatewayEntity gate && !gate.isRemoved() ? gate : null;
    }

    void initializePlacement(UUID placer) {
        owner = placer;
        peer = null;
        link = null;
        remoteDimension = ThresholdTravel.LEVEL_ZERO.location();
        buffer.restore(0);
        delivered.restore(Long.MIN_VALUE, 0);
        localPort.restore(Long.MIN_VALUE, 0);
        channel.restore(Long.MIN_VALUE, 0);
        setChanged();
    }

    String configure(ServerPlayer player) {
        if (level != player.level() || !player.canInteractWithBlock(worldPosition, 0)
                || owner != null && !owner.equals(player.getUUID())) return "denied";
        var selection = player.getPersistentData();
        if (canReceive()) {
            owner = player.getUUID();
            link = UUID.randomUUID();
            peer = null;
            remoteDimension = ThresholdTravel.LEVEL_ZERO.location();
            setChanged();
            var tag = new CompoundTag();
            tag.putUUID("Link", link);
            tag.putLong("Home", worldPosition.asLong());
            selection.put(SELECTION, tag);
            return "selected";
        }
        if (!canExtract()) return "dimension";
        var tag = selection.getCompound(SELECTION);
        if (!tag.hasUUID("Link")) return "select_home";
        var home = loaded(player.serverLevel().getServer().overworld(), BlockPos.of(tag.getLong("Home")));
        if (home == null) return "unloaded";
        if (!player.getUUID().equals(home.owner) || !tag.getUUID("Link").equals(home.link) || home.peer != null)
            return "select_home";
        owner = home.owner;
        link = home.link;
        peer = home.worldPosition;
        home.peer = worldPosition;
        remoteDimension = level.dimension().location();
        home.remoteDimension = remoteDimension;
        home.setChanged();
        setChanged();
        selection.remove(SELECTION);
        return "paired";
    }

    GatewayEntity linkedPeer(ServerLevel server) {
        if (remoteDimension == null) return null;
        var destination = server.getServer().overworld();
        if (canReceive()) {
            if (remoteDimension.equals(ThresholdTravel.LEVEL_ONE.location())) destination = server.getServer().getLevel(ThresholdTravel.LEVEL_ONE);
            else if (remoteDimension.equals(ThresholdTravel.LEVEL_ZERO.location())) destination = server.getServer().getLevel(ThresholdTravel.LEVEL_ZERO);
            else {
                var key = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, remoteDimension);
                if (key!=dev.industrialthreshold.expedition.OriginOperation.ORIGIN && dev.industrialthreshold.expedition.DeepSurvey.of(key) == null) return null;
                destination = server.getServer().getLevel(key);
            }
        }
        var other = loaded(destination, peer);
        if (other == null || link == null || owner == null || !worldPosition.equals(other.peer)
                || !link.equals(other.link) || !owner.equals(other.owner)) return null;
        if (canExtract() && !server.dimension().location().equals(other.remoteDimension)) return null;
        return other;
    }

    int localFlow() { return localPort.lastTick(level.getGameTime()); }

    int channelFlow(long tick) { return channel.lastTick(tick); }
    int creditedFlow(long tick) { return delivered.lastTick(tick); }

    Connection connection(GatewayEntity other) {
        if (!canExtract() && !canReceive()) return Connection.WRONG_DIMENSION;
        if (peer == null) return Connection.UNPAIRED;
        return other == null ? Connection.OFFLINE : Connection.LINKED;
    }

    public enum Connection { UNPAIRED, OFFLINE, LINKED, WRONG_DIMENSION }

    void serverTick(ServerLevel server) {
        if (canExtract()) {
            pushToNeighbors(server);
            return;
        }
        if (!canReceive() || peer == null || link == null || owner == null || buffer.stored() < 2) return;
        var receiver = linkedPeer(server);
        if (receiver == null) return;
        long tick = server.getGameTime();
        int available = channel.transfer(tick, GatewayBuffer.BANDWIDTH, GatewayBuffer.BANDWIDTH, true);
        var transfer = buffer.sendTo(receiver.buffer, available);
        if (transfer.debited() > 0) {
            channel.transfer(tick, transfer.debited(), GatewayBuffer.BANDWIDTH, false);
            setChanged();
            delivered.transfer(tick, transfer.credited(), GatewayBuffer.BANDWIDTH, false);
            receiver.setChanged();
        }
    }

    private void pushToNeighbors(ServerLevel server) {
        for (Direction face : Direction.values()) {
            int offer = extractEnergy(GatewayBuffer.BANDWIDTH, true);
            if (offer == 0) return;
            var pos = worldPosition.relative(face);
            if (!server.isLoaded(pos)) continue;
            var sink = server.getCapability(Capabilities.EnergyStorage.BLOCK, pos, face.getOpposite());
            if (sink == null || !sink.canReceive()) continue;
            offering = true;
            int accepted;
            try {
                accepted = Math.clamp(sink.receiveEnergy(offer, false), 0, offer);
            } finally {
                offering = false;
            }
            extractEnergy(accepted, false);
        }
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.saveAdditional(tag, lookup);
        tag.putLong("Stored", buffer.stored());
        if (owner != null) tag.putUUID("Owner", owner);
        if (link != null) tag.putUUID("Link", link);
        if (peer != null) tag.putString("RemoteDimension", remoteDimension == null ? "" : remoteDimension.toString());
        if (peer != null) tag.putLong("Peer", peer.asLong());
        tag.putLong("LocalTick", localPort.tick());
        tag.putInt("LocalSpent", localPort.used());
        tag.putLong("ChannelTick", channel.tick());
        tag.putInt("ChannelSpent", channel.used());
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.loadAdditional(tag, lookup);
        delivered.restore(Long.MIN_VALUE, 0);
        buffer.restore(tag.getLong("Stored"));
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        link = tag.hasUUID("Link") ? tag.getUUID("Link") : null;
        remoteDimension = tag.contains("RemoteDimension") ? ResourceLocation.tryParse(tag.getString("RemoteDimension"))
                : ThresholdTravel.LEVEL_ZERO.location();
        peer = tag.contains("Peer") ? BlockPos.of(tag.getLong("Peer")) : null;
        localPort.restore(tag.getLong("LocalTick"), tag.getInt("LocalSpent"));
        channel.restore(tag.getLong("ChannelTick"), tag.getInt("ChannelSpent"));
    }
}
