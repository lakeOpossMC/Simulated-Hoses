package edn.lakeopossmc.simulatedhoses.port_a_vault;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

import java.util.List;

// --- PROCESSING UPGRADE'S INPUT --- //
public final class VaultProcessingSlots extends VaultUpgradeInventory {
    public VaultProcessingSlots(final VaultAccess access) {
        super(access, VaultProcessingData.SLOTS, () -> {
        });
    }

    @Override
    protected boolean isUpgrade(final ItemStack upgrade) {
        return upgrade.getItem() instanceof VaultProcessingUpgradeItem;
    }

    @Override
    protected ItemContainerContents contents(final ItemStack upgrade) {
        return VaultProcessingUpgradeItem.data(upgrade).slots();
    }

    @Override
    protected List<VaultSlotSource> sources(final ItemStack upgrade) {
        return VaultProcessingUpgradeItem.data(upgrade).sources();
    }

    @Override
    protected ItemStack withContents(final ItemStack upgrade, final ItemContainerContents contents, final List<VaultSlotSource> sources) {
        return VaultProcessingUpgradeItem.withData(upgrade, VaultProcessingUpgradeItem.data(upgrade).withSlots(contents, sources));
    }
}
