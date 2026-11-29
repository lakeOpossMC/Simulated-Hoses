package edn.lakeopossmc.simulatedhoses;

import edn.lakeopossmc.simulatedhoses.auger.TossedItemEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

// --- ENTITY TYPES --- //
public final class HoseEntityTypes {
    private static final DeferredRegister<EntityType<?>> ENTITY_TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, SimulatedHosesMod.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<TossedItemEntity>> TOSSED_ITEM = ENTITY_TYPES.register("tossed_item",
            () -> EntityType.Builder.<TossedItemEntity>of(TossedItemEntity::new, MobCategory.MISC)
                    .sized(0.25F, 0.25F)
                    .eyeHeight(0.2125F)
                    .clientTrackingRange(6)
                    .updateInterval(20)
                    .build("tossed_item"));

    private HoseEntityTypes() {
    }

    public static void register(final IEventBus modEventBus) {
        ENTITY_TYPES.register(modEventBus);
    }
}
