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

    public static final DeferredHolder<SoundEvent, SoundEvent> DUCT_ECHO = SOUNDS.register("duct_echo", SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> RACK_CREAK = SOUNDS.register("rack_creak", SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> PIPE_VENT = SOUNDS.register("pipe_vent", SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> CONTACT_ARC = SOUNDS.register("contact_arc", SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> TILE_DRIP = SOUNDS.register("tile_drip", SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> HILL_WIND = SOUNDS.register("hill_wind", SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> ORIGIN_CHORD = SOUNDS.register("origin_chord", SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> WATCHER_TELL = SOUNDS.register("watcher_tell", SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> ARCHITECT_TELL = SOUNDS.register("architect_tell", SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> TALON_TELL = SOUNDS.register("talon_tell", SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> GATE_LATCH = SOUNDS.register("gate_latch", SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> FIELD_PULSE = SOUNDS.register("field_pulse", SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> LAB_MOTOR = SOUNDS.register("lab_motor", SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> DRIVE_STRIKE = SOUNDS.register("drive_strike", SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> WATCHER_BREATH = SOUNDS.register("watcher_breath", SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> ARCHITECT_JOINT = SOUNDS.register("architect_joint", SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> HOLLOW_CALL = SOUNDS.register("hollow_call", SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> DOOR_ECHO = SOUNDS.register("door_echo", SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> DOUBLE_ECHO = SOUNDS.register("door_double_echo", SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> DOOR_DRAFT = SOUNDS.register("door_draft", SoundEvent::createVariableRangeEvent);
    private ExpeditionSounds() {}
    static void register(IEventBus bus) { SOUNDS.register(bus); }
}
