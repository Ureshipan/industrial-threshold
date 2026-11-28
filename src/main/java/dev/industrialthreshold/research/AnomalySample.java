package dev.industrialthreshold.research;

import dev.industrialthreshold.core.IndustrialThreshold;
import dev.industrialthreshold.topology.SectorPlan;
import dev.industrialthreshold.worldgen.LevelZeroGenerator;
import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ChunkPos;

public record AnomalySample(long address, String type, ItemStack stack) {
    private static final String ADDRESS = "LevelZeroSectorV1";
    private static final String TYPE = "SampleType";

    public static boolean labeled(ItemStack stack, String type) {
        return stack.is(IndustrialThreshold.SAMPLE.get()) && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
                .copyTag().getString(TYPE).equals(IndustrialThreshold.ID+":"+type);
    }

    static ItemStack collect(long address, SectorPlan.Discovery discovery) {
        var stack = IndustrialThreshold.SAMPLE.toStack();
        var tag = new CompoundTag();
        tag.putLong(ADDRESS, address);
        tag.putString(TYPE, IndustrialThreshold.ID + ":" + discovery.path);
        CustomData.set(DataComponents.CUSTOM_DATA, stack, tag);
        stack.set(DataComponents.ITEM_NAME, Component.translatable("sample.industrial_threshold." + discovery.path));
        return stack;
    }

    public static Optional<AnomalySample> verify(ItemStack stack, ServerLevel remote, DiscoveryClaims archive) {
        if (!stack.is(IndustrialThreshold.SAMPLE.get())) return Optional.empty();
        var tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (!tag.contains(ADDRESS, Tag.TAG_LONG)) return Optional.empty();
        long address = tag.getLong(ADDRESS);
        if (!archive.usable(address)) return Optional.empty();
        int x = ChunkPos.getX(address), z = ChunkPos.getZ(address);
        if (Math.abs((long)x) > 468750 || Math.abs((long)z) > 468750) return Optional.empty();
        var site = LevelZeroGenerator.plan(remote.getChunkSource().randomState(), x * 64, z * 64).site();
        String type = IndustrialThreshold.ID + ":" + site.discovery().path;
        return type.equals(tag.getString(TYPE)) ? Optional.of(new AnomalySample(address, type, stack)) : Optional.empty();
    }
}
