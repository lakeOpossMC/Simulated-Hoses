package edn.lakeopossmc.simulatedhoses.port_a_vault;

import edn.lakeopossmc.simulatedhoses.HoseDataComponents;
import net.minecraft.world.item.ItemStack;

// --- LOGISTICS UPGRADE --- //
public class VaultLogisticsUpgradeItem extends VaultUpgradeItem {
    public VaultLogisticsUpgradeItem(final Properties properties) {
        super(properties);
    }

    public static VaultLogisticsData data(final ItemStack stack) {
        return stack.getOrDefault(HoseDataComponents.VAULT_LOGISTICS.get(), VaultLogisticsData.DEFAULT);
    }

    public static ItemStack withData(final ItemStack stack, final VaultLogisticsData data) {
        final ItemStack changed = stack.copy();
        if (data.equals(VaultLogisticsData.DEFAULT)) {
            changed.remove(HoseDataComponents.VAULT_LOGISTICS.get());
        } else {
            changed.set(HoseDataComponents.VAULT_LOGISTICS.get(), data);
        }
        return changed;
    }

    public static int slotIn(final VaultUpgrades upgrades) {
        for (int i = 0; i < VaultUpgrades.SLOTS; i++) {
            if (upgrades.items().get(i).getItem() instanceof VaultLogisticsUpgradeItem) {
                return i;
            }
        }
        return -1;
    }

    public static boolean installed(final VaultUpgrades upgrades) {
        return slotIn(upgrades) >= 0;
    }

    public static boolean active(final VaultUpgrades upgrades) {
        final int slot = slotIn(upgrades);
        return slot >= 0 && upgrades.isOn(slot);
    }

    public static String address(final VaultUpgrades upgrades) {
        final int slot = slotIn(upgrades);
        return slot < 0 ? "" : data(upgrades.items().get(slot)).address();
    }
}
