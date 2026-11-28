package dev.industrialthreshold.core;

import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ExpeditionSounds {
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, IndustrialThreshold.ID);
    public static final DeferredHolder<SoundEvent, SoundEvent> RESPONSE = SOUNDS.register("scanner_response", SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> SAMPLE = SOUNDS.register("sample_recorded", SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> ANALYSIS = SOUNDS.register("analysis_complete", SoundEvent::createVariableRangeEvent);

    public static final DeferredHolder<SoundEvent, SoundEvent> LAMP = SOUNDS.register("lamp_hum", SoundEvent::createVariableRangeEvent);

    private ExpeditionSounds() {}
    static void register(IEventBus bus) { SOUNDS.register(bus); }
}
