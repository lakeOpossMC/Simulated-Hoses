package edn.lakeopossmc.simulatedhoses.port_a_vault;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

import java.util.List;

// --- LOGISTICS UPGRADE PACKING SLOTS --- //
public final class VaultLogisticsSlots extends VaultUpgradeInventory {
    public VaultLogisticsSlots(final VaultAccess access) {
        super(access, VaultLogisticsData.SLOTS, () -> {
        });
    }

    @Override
    protected boolean isUpgrade(final ItemStack upgrade) {
        return upgrade.getItem() instanceof VaultLogisticsUpgradeItem;
    }

    @Override
    protected ItemContainerContents contents(final ItemStack upgrade) {
        return VaultLogisticsUpgradeItem.data(upgrade).slots();
    }

    @Override
    protected List<VaultSlotSource> sources(final ItemStack upgrade) {
        return VaultLogisticsUpgradeItem.data(upgrade).sources();
    }

    @Override
    protected ItemStack withContents(final ItemStack upgrade, final ItemContainerContents contents, final List<VaultSlotSource> sources) {
        return VaultLogisticsUpgradeItem.withData(upgrade, VaultLogisticsUpgradeItem.data(upgrade).withSlots(contents, sources));
    }
}
