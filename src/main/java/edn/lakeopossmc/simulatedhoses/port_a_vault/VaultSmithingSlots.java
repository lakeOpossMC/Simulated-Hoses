package edn.lakeopossmc.simulatedhoses.port_a_vault;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

import java.util.List;

// --- THE SMITHING UPGRADE'S INPUTS --- //
public final class VaultSmithingSlots extends VaultUpgradeInventory {
    public VaultSmithingSlots(final VaultAccess access, final Runnable changed) {
        super(access, VaultSmithingData.SLOTS, changed);
    }

    @Override
    protected boolean isUpgrade(final ItemStack upgrade) {
        return upgrade.getItem() instanceof VaultSmithingUpgradeItem;
    }

    @Override
    protected ItemContainerContents contents(final ItemStack upgrade) {
        return VaultSmithingUpgradeItem.data(upgrade).slots();
    }

    @Override
    protected List<VaultSlotSource> sources(final ItemStack upgrade) {
        return VaultSmithingUpgradeItem.data(upgrade).sources();
    }

    @Override
    protected ItemStack withContents(final ItemStack upgrade, final ItemContainerContents contents, final List<VaultSlotSource> sources) {
        return VaultSmithingUpgradeItem.withData(upgrade, VaultSmithingUpgradeItem.data(upgrade).withSlots(contents, sources));
    }
}
