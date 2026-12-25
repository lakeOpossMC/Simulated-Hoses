package edn.lakeopossmc.simulatedhoses.port_a_vault;

import edn.lakeopossmc.simulatedhoses.HoseDataComponents;
import net.minecraft.world.item.ItemStack;

// --- CUTTING UPGRADE --- //
public class VaultCuttingUpgradeItem extends VaultUpgradeItem {
    public VaultCuttingUpgradeItem(final Properties properties) {
        super(properties);
    }

    public static VaultCuttingData data(final ItemStack stack) {
        return stack.getOrDefault(HoseDataComponents.VAULT_CUTTING.get(), VaultCuttingData.DEFAULT);
    }

    public static ItemStack withData(final ItemStack stack, final VaultCuttingData data) {
        final ItemStack changed = stack.copy();
        if (data.equals(VaultCuttingData.DEFAULT)) {
            changed.remove(HoseDataComponents.VAULT_CUTTING.get());
        } else {
            changed.set(HoseDataComponents.VAULT_CUTTING.get(), data);
        }
        return changed;
    }

    public static int slotIn(final VaultUpgrades upgrades) {
        for (int i = 0; i < VaultUpgrades.SLOTS; i++) {
            if (upgrades.items().get(i).getItem() instanceof VaultCuttingUpgradeItem) {
                return i;
            }
        }
        return -1;
    }
}
