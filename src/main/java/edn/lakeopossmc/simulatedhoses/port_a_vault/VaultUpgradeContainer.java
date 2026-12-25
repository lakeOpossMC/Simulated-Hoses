package edn.lakeopossmc.simulatedhoses.port_a_vault;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

// --- THE UPGRADE SLOTS --- //
public final class VaultUpgradeContainer implements Container {
    private final VaultAccess access;

    public VaultUpgradeContainer(final VaultAccess access) {
        this.access = access;
    }

    @Override
    public int getContainerSize() {
        return VaultUpgrades.SLOTS;
    }

    @Override
    public boolean isEmpty() {
        return this.access.upgrades().items().stream().allMatch(ItemStack::isEmpty);
    }

    @Override
    public ItemStack getItem(final int slot) {
        return this.access.upgrades().item(slot);
    }

    @Override
    public ItemStack removeItem(final int slot, final int amount) {
        final ItemStack taken = this.getItem(slot);
        if (!taken.isEmpty() && amount > 0) {
            this.setItem(slot, ItemStack.EMPTY);
        }
        return taken;
    }

    @Override
    public ItemStack removeItemNoUpdate(final int slot) {
        return this.removeItem(slot, 1);
    }

    @Override
    public void setItem(final int slot, final ItemStack stack) {
        this.access.setUpgrades(this.access.upgrades().with(slot, stack));
        this.setChanged();
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }

    @Override
    public void setChanged() {
        this.access.vaultChanged();
    }

    @Override
    public boolean stillValid(final Player player) {
        return this.access.canAccess(player);
    }

    @Override
    public void clearContent() {
        this.access.setUpgrades(VaultUpgrades.EMPTY);
    }

    public static final class UpgradeSlot extends Slot {
        public UpgradeSlot(final Container container, final int slot, final int x, final int y) {
            super(container, slot, x, y);
        }

        @Override
        public boolean mayPlace(final ItemStack stack) {
            if (!(stack.getItem() instanceof VaultUpgradeItem)) {
                return false;
            }
            for (int i = 0; i < this.container.getContainerSize(); i++) {
                if (i != this.getContainerSlot() && this.container.getItem(i).is(stack.getItem())) {
                    return false;
                }
            }
            return true;
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public int getMaxStackSize(final ItemStack stack) {
            return 1;
        }
    }
}
