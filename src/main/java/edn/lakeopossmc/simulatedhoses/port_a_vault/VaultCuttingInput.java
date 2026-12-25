package edn.lakeopossmc.simulatedhoses.port_a_vault;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

import java.util.List;

// --- THE CUTTING UPGRADES INPUT --- //
public final class VaultCuttingInput extends VaultUpgradeInventory {
    public VaultCuttingInput(final VaultAccess access, final Runnable changed) {
        super(access, 1, changed);
    }

    @Override
    protected boolean isUpgrade(final ItemStack upgrade) {
        return upgrade.getItem() instanceof VaultCuttingUpgradeItem;
    }

    @Override
    protected ItemContainerContents contents(final ItemStack upgrade) {
        return VaultCuttingUpgradeItem.data(upgrade).input();
    }

    @Override
    protected List<VaultSlotSource> sources(final ItemStack upgrade) {
        return VaultCuttingUpgradeItem.data(upgrade).sources();
    }

    @Override
    protected ItemStack withContents(final ItemStack upgrade, final ItemContainerContents contents, final List<VaultSlotSource> sources) {
        return VaultCuttingUpgradeItem.withData(upgrade, VaultCuttingUpgradeItem.data(upgrade).withInput(contents, sources));
    }
}
