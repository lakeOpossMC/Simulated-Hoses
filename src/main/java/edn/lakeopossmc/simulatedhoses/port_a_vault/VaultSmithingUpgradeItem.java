package edn.lakeopossmc.simulatedhoses.port_a_vault;

import edn.lakeopossmc.simulatedhoses.HoseDataComponents;
import net.minecraft.world.item.ItemStack;

// --- SMITHING UPGRADE --- //
public class VaultSmithingUpgradeItem extends VaultUpgradeItem {
    public VaultSmithingUpgradeItem(final Properties properties) {
        super(properties);
    }

    public static VaultSmithingData data(final ItemStack stack) {
        return stack.getOrDefault(HoseDataComponents.VAULT_SMITHING.get(), VaultSmithingData.DEFAULT);
    }

    public static ItemStack withData(final ItemStack stack, final VaultSmithingData data) {
        final ItemStack changed = stack.copy();
        if (data.equals(VaultSmithingData.DEFAULT)) {
            changed.remove(HoseDataComponents.VAULT_SMITHING.get());
        } else {
            changed.set(HoseDataComponents.VAULT_SMITHING.get(), data);
        }
        return changed;
    }

    public static int slotIn(final VaultUpgrades upgrades) {
        for (int i = 0; i < VaultUpgrades.SLOTS; i++) {
            if (upgrades.items().get(i).getItem() instanceof VaultSmithingUpgradeItem) {
                return i;
            }
        }
        return -1;
    }
}
