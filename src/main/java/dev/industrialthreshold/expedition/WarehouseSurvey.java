package dev.industrialthreshold.expedition;

import dev.industrialthreshold.reality.StabilityService;
import dev.industrialthreshold.research.DiscoveryClaims;
import java.util.Optional;
import java.util.SplittableRandom;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.border.WorldBorder;

public final class WarehouseSurvey {
    private static final String EFFECT = "industrial_threshold:warehouse_communications";
    private static final String ACTIVE = "WarehouseSurvey";
    private static final String COUNT = "WarehouseReports";

    private WarehouseSurvey() {}

    static void accept(ServerPlayer player) {
        var archive = ExpeditionJournal.data(player);
        var ledger = DiscoveryClaims.get(player.serverLevel());
        if (!ledger.unlocked(EFFECT)) return;
        var border = player.serverLevel().getWorldBorder();
        var active = current(player, archive);
        if (active.isPresent()) {
            var survey = active.get();
            if (survey.getBoolean("Observed") || targetFits(border, survey.getLong("Target"), survey.getBoolean("Scan"))) return;
            archive.remove(ACTIVE);
        }
        var sector = ExpeditionJournal.address(player);
        long number = archive.getLong(COUNT);
        var id = player.getUUID();
        var random = new SplittableRandom(player.serverLevel().getSeed() ^ id.getMostSignificantBits()
                ^ Long.rotateLeft(id.getLeastSignificantBits(), 23) ^ sector ^ Long.rotateLeft(number, 33));
        int start = random.nextInt(24);
        int task = random.nextInt(3);
        // Traverse the perimeter of a square three sectors from the point of departure.
        for (int i = 0; i < 24; i++) {
            int slot = (start + i) % 24;
            int along = slot % 6 - 3;
            int x = ChunkPos.getX(sector) + switch (slot / 6) { case 0 -> along; case 1 -> 3; case 2 -> -along; default -> -3; };
            int z = ChunkPos.getZ(sector) + switch (slot / 6) { case 0 -> -3; case 1 -> along; case 2 -> 3; default -> -along; };
            long target = ChunkPos.asLong(x, z);
            if (number > 0 && archive.getLong("LastWarehouseReport") == target) continue;
            if (!targetFits(border, target, task == 0)) continue;
            var survey = new CompoundTag();
            survey.putLong("Target", target);
            survey.putBoolean("Scan", task == 0);
            survey.putBoolean("Anchor", task == 1);
            survey.putLong("Evacuations", ledger.evacuationCount(id));
            archive.put(ACTIVE, survey);
            return;
        }
        player.displayClientMessage(Component.translatable("survey.industrial_threshold.no_route"), false);
    }

    private static Optional<CompoundTag> current(ServerPlayer player, CompoundTag archive) {
        if (!archive.contains(ACTIVE)) return Optional.empty();
        var survey = archive.getCompound(ACTIVE);
        if (survey.getLong("Evacuations") == DiscoveryClaims.get(player.serverLevel()).evacuationCount(player.getUUID()))
            return Optional.of(survey);
        archive.remove(ACTIVE);
        return Optional.empty();
    }

    static void observe(ServerPlayer player, CompoundTag archive, long sector) {
        current(player, archive).ifPresent(survey -> {
            if (survey.getBoolean("Observed") || survey.getBoolean("Scan") || survey.getLong("Target") != sector) return;
            if (survey.getBoolean("Anchor")) {
                var field = StabilityService.at(player.serverLevel(), player.blockPosition());
                if (!field.safe() || field.poweredAnchors() < 1) return;
            }
            survey.putBoolean("Observed", true);
            player.displayClientMessage(Component.translatable("survey.industrial_threshold.return"), false);
        });
    }

    // Use a walkable bay beside a column. Both axes remain inside the assigned sector.
    public static boolean scanChunk(ChunkPos area) {
        long sector = ChunkPos.asLong(area.x >> 2, area.z >> 2);
        return area.x == (scanX(sector) >> 4) && area.z == (scanZ(sector) >> 4);
    }

    private static int scanX(long target) {
        int x = ChunkPos.getX(target);
        return x * 64 + 9 + 16 * Math.floorMod(x - ChunkPos.getZ(target), 4);
    }

    private static int scanZ(long target) {
        return ChunkPos.getZ(target) * 64 + 8;
    }

    static boolean targetFits(WorldBorder border, long target, boolean scan) {
        double x = scan ? scanX(target) + .5 : ChunkPos.getX(target) * 64.0 + 32.5;
        double z = scan ? scanZ(target) + .5 : ChunkPos.getZ(target) * 64.0 + 32.5;
        return border.isWithinBounds(x - .3, z - .3) && border.isWithinBounds(x + .3, z + .3);
    }

    public static Component scan(ServerPlayer player) {
        var active = current(player, ExpeditionJournal.data(player));
        if (active.isEmpty() || !active.get().getBoolean("Scan") || active.get().getBoolean("Observed"))
            return Component.translatable("scanner.industrial_threshold.quiet");
        var survey = active.get();
        long target = survey.getLong("Target");
        if (ExpeditionJournal.address(player) != target || player.getBlockY() < 65 || player.getBlockY() >= 74
                || Math.abs(player.getBlockX() - scanX(target)) > 1 || Math.abs(player.getBlockZ() - scanZ(target)) > 1)
            return Component.translatable("scanner.industrial_threshold.quiet");
        survey.putBoolean("Observed", true);
        return Component.translatable("survey.industrial_threshold.return");
    }

    static void evacuated(ServerPlayer player) {
        ExpeditionJournal.data(player).remove(ACTIVE);
    }

    static void returned(ServerPlayer player) {
        var archive = ExpeditionJournal.data(player);
        current(player, archive).filter(survey -> survey.getBoolean("Observed")).ifPresent(survey -> {
            long reports = archive.getLong(COUNT);
            if (reports < Long.MAX_VALUE) reports++;
            archive.putLong(COUNT, reports);
            archive.putLong("LastWarehouseReport", survey.getLong("Target"));
            archive.remove(ACTIVE);
            player.displayClientMessage(Component.translatable("survey.industrial_threshold.delivered", reports), false);
        });
    }

    static Optional<Component> page(ServerPlayer player, CompoundTag archive) {
        if (player.level().dimension() != ThresholdTravel.LEVEL_ONE || !DiscoveryClaims.get(player.serverLevel()).unlocked(EFFECT)) return Optional.empty();
        var page = Component.translatable("survey.industrial_threshold.title").append("\n\n");
        var active = current(player, archive);
        if (active.isEmpty()) page.append(Component.translatable("survey.industrial_threshold.accept"));
        else {
            var survey = active.get();
            long target = survey.getLong("Target");
            if (survey.getBoolean("Scan") && !survey.getBoolean("Observed")) {
                page.append(Component.translatable("survey.industrial_threshold.scan", FieldBearing.toward(player, scanX(target), scanZ(target))));
            } else page.append(Component.translatable(survey.getBoolean("Observed") ? "survey.industrial_threshold.return"
                    : survey.getBoolean("Anchor") ? "survey.industrial_threshold.stabilize" : "survey.industrial_threshold.find",
                    FieldBearing.toward(player, ChunkPos.getX(target)*64+32, ChunkPos.getZ(target)*64+32)));
        }
        return Optional.of(page.append("\n\n").append(Component.translatable("survey.industrial_threshold.delivered", archive.getLong(COUNT))));
    }
}
