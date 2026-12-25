package edn.lakeopossmc.simulatedhoses.port_a_vault;

import net.minecraft.world.item.Item;

// --- PORT-A-VAULT UPGRADES --- //
public class VaultUpgradeItem extends Item {
    public VaultUpgradeItem(final Properties properties) {
        super(properties.stacksTo(1));
    }
}
