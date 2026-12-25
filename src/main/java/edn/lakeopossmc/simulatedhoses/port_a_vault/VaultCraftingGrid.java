package edn.lakeopossmc.simulatedhoses.port_a_vault;

import net.minecraft.world.entity.player.StackedContents;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

import java.util.List;

// --- THE CRAFTING GRID --- //
public final class VaultCraftingGrid extends VaultUpgradeInventory implements CraftingContainer {
    public static final int SIZE = 3;

    public VaultCraftingGrid(final VaultAccess access, final Runnable changed) {
        super(access, SIZE * SIZE, changed);
    }

    @Override
    protected boolean isUpgrade(final ItemStack upgrade) {
        return upgrade.getItem() instanceof VaultCraftingUpgradeItem;
    }

    @Override
    protected ItemContainerContents contents(final ItemStack upgrade) {
        return VaultCraftingUpgradeItem.data(upgrade).grid();
    }

    @Override
    protected List<VaultSlotSource> sources(final ItemStack upgrade) {
        return VaultCraftingUpgradeItem.data(upgrade).sources();
    }

    @Override
    protected ItemStack withContents(final ItemStack upgrade, final ItemContainerContents contents, final List<VaultSlotSource> sources) {
        return VaultCraftingUpgradeItem.withData(upgrade, VaultCraftingUpgradeItem.data(upgrade).withGrid(contents, sources));
    }

    @Override
    public int getWidth() {
        return SIZE;
    }

    @Override
    public int getHeight() {
        return SIZE;
    }

    @Override
    public List<ItemStack> getItems() {
        this.sync();
        return List.copyOf(this.items);
    }

    @Override
    public void fillStackedContents(final StackedContents contents) {
        this.sync();
        for (final ItemStack stack : this.items) {
            contents.accountSimpleStack(stack);
        }
    }
}
