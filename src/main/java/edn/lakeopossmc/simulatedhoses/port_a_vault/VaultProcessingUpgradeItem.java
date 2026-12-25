package edn.lakeopossmc.simulatedhoses.port_a_vault;

import edn.lakeopossmc.simulatedhoses.HoseDataComponents;
import net.minecraft.world.item.ItemStack;

// --- PROCESSING UPGRADE --- //
public class VaultProcessingUpgradeItem extends VaultUpgradeItem {
    public VaultProcessingUpgradeItem(final Properties properties) {
        super(properties);
    }

    public static VaultProcessingData data(final ItemStack stack) {
        return stack.getOrDefault(HoseDataComponents.VAULT_PROCESSING.get(), VaultProcessingData.DEFAULT);
    }

    public static ItemStack withData(final ItemStack stack, final VaultProcessingData data) {
        final ItemStack changed = stack.copy();
        if (data.equals(VaultProcessingData.DEFAULT)) {
            changed.remove(HoseDataComponents.VAULT_PROCESSING.get());
        } else {
            changed.set(HoseDataComponents.VAULT_PROCESSING.get(), data);
        }
        return changed;
    }

    public static int slotIn(final VaultUpgrades upgrades) {
        for (int i = 0; i < VaultUpgrades.SLOTS; i++) {
            if (upgrades.items().get(i).getItem() instanceof VaultProcessingUpgradeItem) {
                return i;
            }
        }
        return -1;
    }
}
