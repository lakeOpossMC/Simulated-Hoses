package edn.lakeopossmc.simulatedhoses;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

// --- SOUND EVENTS --- //
// * Listed with their files in assets/simulatedhoses/sounds.json
public final class HoseSoundEvents {
    private static final DeferredRegister<SoundEvent> SOUND_EVENTS = DeferredRegister.create(Registries.SOUND_EVENT, SimulatedHosesMod.MOD_ID);

    public static final DeferredHolder<SoundEvent, SoundEvent> FUNNEL_GULP = register("funnel_gulp");
    public static final DeferredHolder<SoundEvent, SoundEvent> FUNNEL_GULP_MUFFLED = register("funnel_gulp_muffled");
    public static final DeferredHolder<SoundEvent, SoundEvent> FUNNEL_CLOG = register("funnel_clog");
    public static final DeferredHolder<SoundEvent, SoundEvent> CLAMP_PLACE = register("clamp_place");
    public static final DeferredHolder<SoundEvent, SoundEvent> CLAMP_BREAK = register("clamp_break");
    public static final DeferredHolder<SoundEvent, SoundEvent> CLAMP_SNAP = register("clamp_snap");

    private HoseSoundEvents() {
    }

    private static DeferredHolder<SoundEvent, SoundEvent> register(final String name) {
        return SOUND_EVENTS.register(name, () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(SimulatedHosesMod.MOD_ID, name)));
    }

    public static void register(final IEventBus modEventBus) {
        SOUND_EVENTS.register(modEventBus);
    }
}
