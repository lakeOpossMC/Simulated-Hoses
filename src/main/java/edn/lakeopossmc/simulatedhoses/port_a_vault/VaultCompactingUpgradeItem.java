package edn.lakeopossmc.simulatedhoses.port_a_vault;

import edn.lakeopossmc.simulatedhoses.HoseDataComponents;
import net.minecraft.world.item.ItemStack;

// --- COMPACTING UPGRADE --- //
public class VaultCompactingUpgradeItem extends VaultUpgradeItem {
    public VaultCompactingUpgradeItem(final Properties properties) {
        super(properties);
    }

    public static VaultCompactingData data(final ItemStack stack) {
        return stack.getOrDefault(HoseDataComponents.VAULT_COMPACTING.get(), VaultCompactingData.DEFAULT);
    }

    public static ItemStack withData(final ItemStack stack, final VaultCompactingData data) {
        final ItemStack changed = stack.copy();
        if (data.equals(VaultCompactingData.DEFAULT)) {
            changed.remove(HoseDataComponents.VAULT_COMPACTING.get());
        } else {
            changed.set(HoseDataComponents.VAULT_COMPACTING.get(), data);
        }
        return changed;
    }

    public static int slotIn(final VaultUpgrades upgrades) {
        for (int i = 0; i < VaultUpgrades.SLOTS; i++) {
            if (upgrades.items().get(i).getItem() instanceof VaultCompactingUpgradeItem) {
                return i;
            }
        }
        return -1;
    }
}
