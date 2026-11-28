package dev.industrialthreshold.expedition;

import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.research.DiscoveryClaims;
import dev.industrialthreshold.research.ResearchRegistry;
import dev.industrialthreshold.topology.SectorPlan;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

public final class ExpeditionJournal extends Item {
    private static final String ARCHIVE = "industrial_threshold:journal_v1";
    private static final int ROUTE_LIMIT = 32;

    public ExpeditionJournal(Properties properties) { super(properties); }

    static CompoundTag data(ServerPlayer player) {
        var root = player.getPersistentData();
        if (!root.contains(Player.PERSISTED_NBT_TAG)) root.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        var persisted = root.getCompound(Player.PERSISTED_NBT_TAG);
        if (!persisted.contains(ARCHIVE)) persisted.put(ARCHIVE, new CompoundTag());
        return persisted.getCompound(ARCHIVE);
    }

    static long address(ServerPlayer player) {
        return ChunkPos.asLong(Math.floorDiv(player.getBlockX(), 64), Math.floorDiv(player.getBlockZ(), 64));
    }

    public static void afterTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && inExpedition(player.level())
                && player.tickCount % 20 == 0) {
            visit(player);
            var archive = data(player);
            if (!archive.getBoolean("WatcherSeen") && !player.level().getEntitiesOfClass(dev.industrialthreshold.entity.PhaseWatcher.class,
                    player.getBoundingBox().inflate(12), w -> player.hasLineOfSight(w) && player.getLookAngle().dot(
                            w.getEyePosition().subtract(player.getEyePosition()).normalize()) > .6).isEmpty())
                archive.putBoolean("WatcherSeen", true);
        }
    }

    private static boolean inExpedition(Level level) {
        return level.dimension() == ThresholdTravel.LEVEL_ZERO || level.dimension() == ThresholdTravel.LEVEL_ONE;
    }

    static void visit(ServerPlayer player) {
        var archive = data(player);
        var route = archive.getList("Route", Tag.TAG_COMPOUND);
        long sector = address(player);
        boolean warehouse = player.level().dimension() == ThresholdTravel.LEVEL_ONE;
        if (warehouse) WarehouseSurvey.observe(player, archive, sector);
        SectorMap.record(archive, warehouse, sector);
        if (!route.isEmpty()) {
            var last = route.getCompound(route.size() - 1);
            if (last.getLong("Sector") == sector && last.getBoolean("Warehouse") == warehouse) return;
        }
        if (route.size() >= ROUTE_LIMIT) route.remove(0);
        var entry = new CompoundTag();
        entry.putLong("Sector", sector);
        if (warehouse) entry.putBoolean("Warehouse", true);
        entry.putLong("Tick", player.level().getGameTime());
        route.add(entry);
        archive.put("Route", route);
    }

    public static void discover(ServerPlayer player, SectorPlan.Discovery kind) {
        visit(player);
        var archive = data(player);
        var discoveries = archive.getCompound("Discoveries");
        if (!discoveries.contains(kind.path)) {
            discoveries.putLong(kind.path, address(player));
            archive.put("Discoveries", discoveries);
        }
    }

    @Override public InteractionResultHolder<ItemStack> use(Level world, Player user, InteractionHand hand) {
        var journal = user.getItemInHand(hand);
        if (user instanceof ServerPlayer player) {
            player.awardStat(net.minecraft.stats.Stats.ITEM_USED.get(this));
            var notebook = player.getOffhandItem().get(DataComponents.WRITABLE_BOOK_CONTENT);
            if (player.isShiftKeyDown() && hand == InteractionHand.MAIN_HAND && notebook != null) {
                var notes = new ListTag();
                notebook.pages().forEach(page -> notes.add(StringTag.valueOf(page.get(player.isTextFilteringEnabled()))));
                data(player).put("Notes", notes);
                player.displayClientMessage(Component.translatable("journal.industrial_threshold.saved"), true);
            } else {
                if (player.isShiftKeyDown() && world.dimension() == ThresholdTravel.LEVEL_ONE) WarehouseSurvey.accept(player);
                if (inExpedition(world)) visit(player);
                PacketDistributor.sendToPlayer(player, new JournalPages(pages(player)));
            }
        }
        return InteractionResultHolder.sidedSuccess(journal, world.isClientSide);
    }

    public static List<Component> pages(ServerPlayer player) {
        var pages = new ArrayList<Component>();
        var archive = data(player);
        var front = Component.translatable("item.industrial_threshold.expedition_journal").append("\n\n");
        front.append(inExpedition(player.level())
                ? sector(address(player), player.level().dimension() == ThresholdTravel.LEVEL_ONE) : Component.translatable("journal.industrial_threshold.base"));
        pages.add(front);
        WarehouseSurvey.page(player, archive).ifPresent(pages::add);
        var route = archive.getList("Route", Tag.TAG_COMPOUND);
        for (int end = route.size(); end > 0; end -= 3) {
            var page = Component.translatable("journal.industrial_threshold.route");
            for (int i = end - 1; i >= Math.max(0, end - 3); i--) {
                var entry = route.getCompound(i);
                page.append("\n\n").append(sector(entry.getLong("Sector"), entry.getBoolean("Warehouse"))).append("\n")
                        .append(Component.translatable("journal.industrial_threshold.tick", entry.getLong("Tick")));
            }
            pages.add(page);
        }
        if (inExpedition(player.level())) pages.add(SectorMap.page(archive, player.level().dimension() == ThresholdTravel.LEVEL_ONE, address(player)));
        DoorObservations.pages(player, archive, pages);
        var found = archive.getCompound("Discoveries");
        var ledger = DiscoveryClaims.get(player.serverLevel());
        for (var kind : SectorPlan.Discovery.values()) {
            if (found.contains(kind.path)) pages.add(Component.translatable("sample.industrial_threshold." + kind.path)
                    .append("\n\n").append(sector(found.getLong(kind.path), false)));
        }
        var definitions = player.registryAccess().registryOrThrow(ResearchRegistry.KEY);
        definitions.stream().sorted(java.util.Comparator.comparing(dev.industrialthreshold.research.ResearchDefinition::id)).forEach(definition -> {
            boolean finished = ledger.finished(definition.id());
            boolean known = definition.samples().keySet().stream().allMatch(type ->
                    type.startsWith(IndustrialThreshold.ID + ":") && found.contains(type.substring(IndustrialThreshold.ID.length() + 1)));
            if (finished || known && ledger.eligible(definition)) {
                var id = net.minecraft.resources.ResourceLocation.parse(definition.id());
                pages.add(Component.translatable(finished ? "journal.industrial_threshold.finished" : "journal.industrial_threshold.available")
                        .append("\n\n").append(Component.translatableWithFallback(id.toLanguageKey("research"), id.getPath())));
            }
        });
        if (ledger.unlocked(dev.industrialthreshold.machine.SuppressorEntity.EFFECT))
            pages.add(Component.translatable("journal.industrial_threshold.calibration"));
        pages.add(Component.translatable("journal.industrial_threshold.notes"));
        var notes = archive.getList("Notes", Tag.TAG_STRING);
        for (int i = 0; i < notes.size(); i++) pages.add(Component.literal(notes.getString(i)));
        if (archive.getBoolean("WatcherSeen")) pages.add(Component.translatable("field.it.encountered"));
        return List.copyOf(pages);
    }

    private static Component sector(long address, boolean warehouse) {
        return Component.translatable(warehouse ? "journal.industrial_threshold.warehouse" : "journal.industrial_threshold.sector", ChunkPos.getX(address), ChunkPos.getZ(address));
    }
}
