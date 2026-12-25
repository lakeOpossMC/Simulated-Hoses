package edn.lakeopossmc.simulatedhoses.port_a_vault;

import net.minecraft.world.item.Item;

// --- PORT-A-VAULT UPGRADES --- //
public class VaultUpgradeItem extends Item {
    private final boolean tab;

    public VaultUpgradeItem(final Properties properties, final boolean tab) {
        super(properties.stacksTo(1));
        this.tab = tab;
    }

    public boolean hasTab() {
        return this.tab;
    }
}
