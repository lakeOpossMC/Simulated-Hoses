package edn.lakeopossmc.simulatedhoses;

import edn.lakeopossmc.simulatedhoses.blocks.LinkFrequencyMenu;
import edn.lakeopossmc.simulatedhoses.port_a_vault.PortAVaultMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

// --- MENU TYPES --- //
public final class HoseMenuTypes {
    private static final DeferredRegister<MenuType<?>> MENU_TYPES = DeferredRegister.create(Registries.MENU, SimulatedHosesMod.MOD_ID);

    public static final DeferredHolder<MenuType<?>, MenuType<LinkFrequencyMenu>> LINK_FREQUENCY =
            MENU_TYPES.register("link_frequency", () -> IMenuTypeExtension.create(LinkFrequencyMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<PortAVaultMenu>> PORT_A_VAULT =
            MENU_TYPES.register("port_a_vault", () -> IMenuTypeExtension.create(PortAVaultMenu::new));

    private HoseMenuTypes() {
    }

    public static void register(final IEventBus modEventBus) {
        MENU_TYPES.register(modEventBus);
    }
}
