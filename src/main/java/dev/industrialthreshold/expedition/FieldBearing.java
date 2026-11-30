package dev.industrialthreshold.expedition;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Horizontal guidance relative to the direction the explorer faces. */
public final class FieldBearing {
    private FieldBearing() {}

    public static int octant(double dx, double dz, float yaw) {
        double relative = Math.toDegrees(Math.atan2(-dx, dz)) - yaw;
        return Math.floorMod((int)Math.round(relative / 45), 8);
    }

    public static Component toward(ServerPlayer player, int x, int z) {
        double dx = x + .5 - player.getX(), dz = z + .5 - player.getZ();
        int distance = (int)Math.round(Math.hypot(dx, dz));
        return distance < 2 ? Component.translatable("bearing.it.here") :
                Component.translatable("bearing.it.range", Component.translatable("bearing.it." +
                        octant(dx, dz, player.getYRot())), distance);
    }
}
