package dev.industrialthreshold.client.mixin;

import dev.industrialthreshold.reality.StabilityService;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import dev.industrialthreshold.client.InteriorSky;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientLevel.class)
abstract class BackroomsSky {
    @Inject(method = "effects", at = @At("HEAD"), cancellable = true)
    private void industrialThreshold$sky(CallbackInfoReturnable<DimensionSpecialEffects> result) {
        ClientLevel level = (ClientLevel)(Object)this;
        if (StabilityService.hasField(level) && level.dimensionType().hasSkyLight())
            result.setReturnValue(InteriorSky.INSTANCE);
    }
}
