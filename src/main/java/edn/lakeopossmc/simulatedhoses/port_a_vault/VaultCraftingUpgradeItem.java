package edn.lakeopossmc.simulatedhoses.port_a_vault;

import edn.lakeopossmc.simulatedhoses.HoseDataComponents;
import net.minecraft.world.item.ItemStack;

// --- CRAFTING UPGRADE --- //
public class VaultCraftingUpgradeItem extends VaultUpgradeItem {
    public VaultCraftingUpgradeItem(final Properties properties) {
        super(properties);
    }

    public static VaultCraftingData data(final ItemStack stack) {
        return stack.getOrDefault(HoseDataComponents.VAULT_CRAFTING.get(), VaultCraftingData.DEFAULT);
    }

    public static ItemStack withData(final ItemStack stack, final VaultCraftingData data) {
        final ItemStack changed = stack.copy();
        if (data.equals(VaultCraftingData.DEFAULT)) {
            changed.remove(HoseDataComponents.VAULT_CRAFTING.get());
        } else {
            changed.set(HoseDataComponents.VAULT_CRAFTING.get(), data);
        }
        return changed;
    }

    public static int slotIn(final VaultUpgrades upgrades) {
        for (int i = 0; i < VaultUpgrades.SLOTS; i++) {
            if (upgrades.items().get(i).getItem() instanceof VaultCraftingUpgradeItem) {
                return i;
            }
        }
        return -1;
    }
}
