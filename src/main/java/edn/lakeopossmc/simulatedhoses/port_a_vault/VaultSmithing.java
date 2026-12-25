package edn.lakeopossmc.simulatedhoses.port_a_vault;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SmithingMenu;

// --- SMITHING UPGRADE --- //
public final class VaultSmithing {
    private VaultSmithing() {
    }

    public static final class Anvil extends AnvilMenu {
        public Anvil(final Inventory inventory) {
            super(-1, inventory, ContainerLevelAccess.NULL);
        }
    }

    public static final class Table extends SmithingMenu {
        public Table(final Inventory inventory) {
            super(-1, inventory, ContainerLevelAccess.NULL);
        }
    }
}
