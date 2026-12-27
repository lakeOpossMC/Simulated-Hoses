package edn.lakeopossmc.simulatedhoses.port_a_vault;

import edn.lakeopossmc.simulatedhoses.HoseDataComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

// --- UPGRADE MUTE SETTINGS --- //
public final class VaultMute {
    private VaultMute() {
    }

    public static boolean of(final ItemStack upgrade) {
        return upgrade.getOrDefault(HoseDataComponents.VAULT_UPGRADE_MUTED.get(), false);
    }

    public static ItemStack toggled(final ItemStack upgrade) {
        final ItemStack copy = upgrade.copy();
        if (of(upgrade)) {
            copy.remove(HoseDataComponents.VAULT_UPGRADE_MUTED.get());
        } else {
            copy.set(HoseDataComponents.VAULT_UPGRADE_MUTED.get(), true);
        }
        return copy;
    }

    public static boolean in(final VaultUpgrades upgrades, final Class<? extends Item> type) {
        for (final ItemStack upgrade : upgrades.items()) {
            if (type.isInstance(upgrade.getItem())) {
                return of(upgrade);
            }
        }
        return false;
    }

    public static boolean in(final ItemStack vault, final Class<? extends Item> type) {
        return in(vault.getOrDefault(HoseDataComponents.VAULT_UPGRADES.get(), VaultUpgrades.EMPTY), type);
    }
}
