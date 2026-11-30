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

    public static void onLogin(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || data(player).getBoolean("Briefed")) return;
        if (!player.getInventory().contains(IndustrialThreshold.JOURNAL.toStack())) {
            var book = IndustrialThreshold.JOURNAL.toStack();
            var inventory = player.getInventory();
            int slot = 0;
            while (slot < inventory.items.size() && (slot == inventory.selected || !inventory.items.get(slot).isEmpty())) slot++;
            if (slot < inventory.items.size()) inventory.setItem(slot, book);
            else if (!inventory.add(book)) player.drop(book, false);
        }
        data(player).putBoolean("Briefed", true);
        player.sendSystemMessage(Component.translatable("mission.it.welcome"));
    }

    public static void remind(ServerPlayer player) { player.sendSystemMessage(objective(player)); }

    private static Component objective(ServerPlayer player) {
        var claims = DiscoveryClaims.get(player.serverLevel());
        String required = !claims.finished("industrial_threshold:signal_analysis") ? "signal"
                : !claims.finished("industrial_threshold:recurrence_analysis") ? "recurring_room" : "phase_trace";
        var type = Component.translatable("sample.industrial_threshold."+required);
        boolean sample = !claims.unlocked(dev.industrialthreshold.machine.SuppressorEntity.EFFECT) &&
                (player.getInventory().items.stream().anyMatch(stack -> dev.industrialthreshold.research.AnomalySample.labeled(stack,required))
                || dev.industrialthreshold.research.AnomalySample.labeled(player.getOffhandItem(),required));
        var deep = DeepSurvey.of(player.level().dimension());
        if (player.level().dimension()==OriginOperation.ORIGIN) return OriginJourney.objective(player);
        if (deep != null) return deep.objective(player);
        if (sample && player.level().dimension() == ThresholdTravel.LEVEL_ZERO) {
            return Component.translatable("mission.it.return");
        }
        if (player.level().dimension() == ThresholdTravel.LEVEL_ONE && claims.unlocked("industrial_threshold:warehouse_communications")) {
            if (claims.unlocked("industrial_threshold:signature_94")) return claims.unlocked(OriginOperation.VICTORY) ? Component.translatable("origin.it.after") : OriginOperation.get(player.serverLevel()).status();
            if (claims.unlocked("industrial_threshold:signature_37") && !claims.unlocked("industrial_threshold:deep_cartography"))
                return Component.translatable("deep.it.analyze");
            var next = DeepSurvey.PIPES;
            for (var site : DeepSurvey.values()) if (site.available(player)) next = site;
            return Component.translatable("deep.it.network",next.number);
        }
        String step;
        if (player.level().dimension() == ThresholdTravel.LEVEL_ONE)
            step = "network";
        else if (sample) step = "lab";
        else if (claims.unlocked(dev.industrialthreshold.machine.SuppressorEntity.EFFECT)) step = "door";
        else if (player.level().dimension() == ThresholdTravel.LEVEL_ZERO) step = "scan";
        else step = "prepare";
        if (step.equals("door")) {
            if (player.level().dimension() != ThresholdTravel.LEVEL_ZERO)
                return Component.translatable("mission.it.crystal");
            return Component.translatable("mission.it.door");
        }
        return Component.translatable("mission.it."+step,type);
    }

    public static void afterTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer explorer) {
            if (explorer.level().dimension() == DeepSurvey.PIPES.dimension) PipeSurvey.pulse(explorer);
            if (explorer.tickCount % 10 == 0 && explorer.isShiftKeyDown() && explorer.getMainHandItem().is(IndustrialThreshold.JOURNAL.get())) {
                var back = returnBearing(explorer);
                if (back != null) explorer.displayClientMessage(back,true);
            }
        }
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

    private static Component returnBearing(ServerPlayer player) {
        var field = player.level().dimension();
        boolean office = field == ThresholdTravel.LEVEL_ZERO;
        if (!office && DeepSurvey.of(field) == null && field != OriginOperation.ORIGIN) return null;
        var storage = office ? player.getPersistentData() : data(player);
        var key = office ? ThresholdTravel.ARRIVAL : "DeepArrival";
        if (!storage.contains(key, Tag.TAG_LONG)) return null;
        var back = net.minecraft.core.BlockPos.of(storage.getLong(key));
        return Component.translatable("bearing.it.entry", FieldBearing.toward(player, back.getX(), back.getZ()));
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

    @Override public net.minecraft.world.InteractionResult useOn(net.minecraft.world.item.context.UseOnContext context) {
        var level = context.getLevel();
        var player = context.getPlayer();
        if (level.dimension() != Level.OVERWORLD || player == null
                || !player.getOffhandItem().is(net.minecraft.world.item.Items.COMPASS)
                || context.getHand() != InteractionHand.MAIN_HAND) return super.useOn(context);
        if (player instanceof ServerPlayer explorer) {
            var pos = context.getClickedPos();
            var data = explorer.getPersistentData();
            if (!player.isShiftKeyDown()) {
                if (!data.contains(HomePowerChunks.POWER_SITE, Tag.TAG_LONG)) {
                    explorer.displayClientMessage(Component.translatable("power.it.unmarked"),true);
                    return net.minecraft.world.InteractionResult.CONSUME;
                }
                var centre = net.minecraft.core.BlockPos.of(data.getLong(HomePowerChunks.POWER_SITE));
                boolean inside = Math.abs((centre.getX() >> 4) - (pos.getX() >> 4)) <= 1
                        && Math.abs((centre.getZ() >> 4) - (pos.getZ() >> 4)) <= 1;
                explorer.displayClientMessage(Component.translatable(inside ? "power.it.inside" : "power.it.outside"),true);
            } else if (data.contains(HomePowerChunks.POWER_SITE, Tag.TAG_LONG) && data.getLong(HomePowerChunks.POWER_SITE) == pos.asLong()) {
                data.remove(HomePowerChunks.POWER_SITE);
                explorer.sendSystemMessage(Component.translatable("field.it.power_site_removed"));
            } else {
                data.putLong(HomePowerChunks.POWER_SITE, pos.asLong());
                explorer.sendSystemMessage(Component.translatable("field.it.power_site_bound"));
            }
        }
        return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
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
                PacketDistributor.sendToPlayer(player, new JournalPages(pages(player), guideStage(player)));
            }
        }
        return InteractionResultHolder.sidedSuccess(journal, world.isClientSide);
    }

    public static int guideStage(ServerPlayer player) {
        var claims = DiscoveryClaims.get(player.serverLevel());
        if (claims.unlocked("industrial_threshold:signature_94")) return 5;
        if (claims.unlocked("industrial_threshold:architect")) return 4;
        if (claims.unlocked("industrial_threshold:warehouse_communications")) return 3;
        if (claims.unlocked(dev.industrialthreshold.machine.SuppressorEntity.EFFECT)) return 2;
        if (!data(player).getCompound("Discoveries").isEmpty() || claims.finished("industrial_threshold:signal_analysis")) return 1;
        return 0;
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
        var mission = objective(player).copy();
        var back = returnBearing(player);
        if (back != null) mission.append("\n").append(back);
        pages.add(mission);
        return List.copyOf(pages);
    }

    public static String sectorCode(long address) {
        return Long.toUnsignedString(address * 0x9e3779b97f4a7c15L, 36).toUpperCase(java.util.Locale.ROOT);
    }

    private static Component sector(long address, boolean warehouse) {
        return Component.translatable(warehouse ? "journal.industrial_threshold.warehouse" : "journal.industrial_threshold.sector", sectorCode(address));
    }
}
