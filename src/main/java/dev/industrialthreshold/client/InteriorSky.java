package dev.industrialthreshold.client;

import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.world.phys.Vec3;

public final class InteriorSky {
    public static final DimensionSpecialEffects INSTANCE =
            new DimensionSpecialEffects(Float.NaN, false, DimensionSpecialEffects.SkyType.NONE, false, false) {
                @Override public Vec3 getBrightnessDependentFogColor(Vec3 color, float brightness) { return color; }
                @Override public boolean isFoggyAt(int x, int z) { return false; }
                @Override public float[] getSunriseColor(float day, float partialTick) { return null; }
            };

}
