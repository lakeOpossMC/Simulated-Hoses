package edn.lakeopossmc.simulatedhoses.port_a_vault;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.List;

// --- A PLACED PORT-A-VAULT --- //
public class VaultItemHandler implements IItemHandler {
    private final PortAVaultBlockEntity vault;
    private List<ItemStack> slots = List.of();
    private VaultStorage builtStorage;
    private int builtFrom = -1;

    public VaultItemHandler(final PortAVaultBlockEntity vault) {
        this.vault = vault;
    }

    private List<ItemStack> slots() {
        final VaultStorage storage = this.vault.vaultStorage();
        if (this.builtStorage != storage || this.builtFrom != storage.version()) {
            this.slots = storage.asSlots();
            this.builtStorage = storage;
            this.builtFrom = storage.version();
        }
        return this.slots;
    }

    @Override
    public int getSlots() {
        return this.slots().size() + 1;
    }

    @Override
    public ItemStack getStackInSlot(final int slot) {
        final List<ItemStack> slots = this.slots();
        return slot >= 0 && slot < slots.size() ? slots.get(slot) : ItemStack.EMPTY;
    }

    @Override
    public ItemStack insertItem(final int slot, final ItemStack stack, final boolean simulate) {
        if (stack.isEmpty() || !this.isItemValid(slot, stack)) {
            return stack;
        }
        final ItemStack current = this.getStackInSlot(slot);
        if (!current.isEmpty() && !ItemStack.isSameItemSameComponents(current, stack)) {
            return stack;
        }
        final int room = Math.min(stack.getCount(), stack.getMaxStackSize() - current.getCount());
        final int inserted = this.vault.vaultStorage().insert(stack, room, simulate);
        if (inserted > 0 && !simulate) {
            this.vault.storageChanged();
        }
        return inserted >= stack.getCount() ? ItemStack.EMPTY : stack.copyWithCount(stack.getCount() - inserted);
    }

    @Override
    public ItemStack extractItem(final int slot, final int amount, final boolean simulate) {
        final ItemStack current = this.getStackInSlot(slot);
        if (current.isEmpty() || amount <= 0 || !this.vault.settings().funnels().canExtract()) {
            return ItemStack.EMPTY;
        }
        final ItemStack taken = this.vault.vaultStorage().extract(current, Math.min(amount, current.getCount()), simulate);
        if (!taken.isEmpty() && !simulate) {
            this.vault.storageChanged();
        }
        return taken;
    }

    @Override
    public int getSlotLimit(final int slot) {
        final ItemStack current = this.getStackInSlot(slot);
        return current.isEmpty() ? 64 : current.getMaxStackSize();
    }

    @Override
    public boolean isItemValid(final int slot, final ItemStack stack) {
        return this.vault.settings().funnels().canInsert() && VaultStorage.canStore(stack);
    }
}
