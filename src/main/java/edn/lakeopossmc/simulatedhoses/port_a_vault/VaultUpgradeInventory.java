package edn.lakeopossmc.simulatedhoses.port_a_vault;

import net.minecraft.core.NonNullList;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

import java.util.ArrayList;
import java.util.List;

// --- SLOTS KEPT ON AN UPGRADE --- //
public abstract class VaultUpgradeInventory implements Container {
    private final VaultAccess access;
    private final Runnable changed;
    protected final NonNullList<ItemStack> items;
    private ItemContainerContents loaded;

    protected VaultUpgradeInventory(final VaultAccess access, final int size, final Runnable changed) {
        this.access = access;
        this.changed = changed;
        this.items = NonNullList.withSize(size, ItemStack.EMPTY);
    }

    protected abstract boolean isUpgrade(ItemStack upgrade);

    protected abstract ItemContainerContents contents(ItemStack upgrade);

    protected abstract List<VaultSlotSource> sources(ItemStack upgrade);

    protected abstract ItemStack withContents(ItemStack upgrade, ItemContainerContents contents, List<VaultSlotSource> sources);

    private int upgradeSlot(final VaultUpgrades upgrades) {
        for (int i = 0; i < VaultUpgrades.SLOTS; i++) {
            if (this.isUpgrade(upgrades.items().get(i))) {
                return i;
            }
        }
        return -1;
    }

    public ItemContainerContents stored() {
        final VaultUpgrades upgrades = this.access.upgrades();
        final int slot = this.upgradeSlot(upgrades);
        return slot < 0 ? ItemContainerContents.EMPTY : this.contents(upgrades.items().get(slot));
    }

    protected void sync() {
        final ItemContainerContents stored = this.stored();
        if (!stored.equals(this.loaded)) {
            this.loaded = stored;
            for (int i = 0; i < this.items.size(); i++) {
                this.items.set(i, ItemStack.EMPTY);
            }
            stored.copyInto(this.items);
        }
    }

    @Override
    public void setChanged() {
        final VaultUpgrades upgrades = this.access.upgrades();
        final int slot = this.upgradeSlot(upgrades);
        if (slot < 0) {
            return;
        }
        final ItemStack upgrade = upgrades.items().get(slot);
        final List<VaultSlotSource> kept = this.keptSources(upgrade);
        this.loaded = ItemContainerContents.fromItems(this.items);
        this.write(upgrades, slot, this.withContents(upgrade, this.loaded, kept));
    }

    private List<VaultSlotSource> keptSources(final ItemStack upgrade) {
        final NonNullList<ItemStack> before = NonNullList.withSize(this.items.size(), ItemStack.EMPTY);
        this.contents(upgrade).copyInto(before);
        final List<VaultSlotSource> sources = this.sources(upgrade);
        final List<VaultSlotSource> kept = new ArrayList<>();
        for (int i = 0; i < this.items.size(); i++) {
            final ItemStack now = this.items.get(i);
            if (now.isEmpty() || !ItemStack.isSameItemSameComponents(now, before.get(i))) {
                continue;
            }
            int room = now.getCount();
            for (final VaultSlotSource source : sources) {
                if (source.slot() != i) {
                    continue;
                }
                final int count = Math.min(room, source.count());
                if (count > 0) {
                    kept.add(new VaultSlotSource(i, source.source(), count));
                    room -= count;
                }
            }
        }
        return kept;
    }

    public List<VaultSlotSource> sources(final int slot) {
        final VaultUpgrades upgrades = this.access.upgrades();
        final int index = this.upgradeSlot(upgrades);
        return index < 0 ? List.of() : this.sources(upgrades.items().get(index)).stream().filter(source -> source.slot() == slot).toList();
    }

    public void addSources(final int slot, final List<VaultSources.Taken> taken) {
        final VaultUpgrades upgrades = this.access.upgrades();
        final int index = this.upgradeSlot(upgrades);
        if (index < 0 || taken.isEmpty()) {
            return;
        }
        final ItemStack upgrade = upgrades.items().get(index);
        final List<VaultSlotSource> sources = new ArrayList<>(this.sources(upgrade));
        for (final VaultSources.Taken from : taken) {
            sources.add(new VaultSlotSource(slot, from.source(), from.count()));
        }
        this.write(upgrades, index, this.withContents(upgrade, this.contents(upgrade), sources));
    }

    private void write(final VaultUpgrades upgrades, final int slot, final ItemStack upgrade) {
        this.access.setUpgrades(upgrades.with(slot, upgrade));
        this.access.vaultChanged();
        this.changed.run();
    }

    @Override
    public int getContainerSize() {
        return this.items.size();
    }

    @Override
    public boolean isEmpty() {
        this.sync();
        return this.items.stream().allMatch(ItemStack::isEmpty);
    }

    @Override
    public ItemStack getItem(final int slot) {
        this.sync();
        return this.items.get(slot);
    }

    @Override
    public ItemStack removeItem(final int slot, final int amount) {
        this.sync();
        final ItemStack removed = ContainerHelper.removeItem(this.items, slot, amount);
        if (!removed.isEmpty()) {
            this.setChanged();
        }
        return removed;
    }

    @Override
    public ItemStack removeItemNoUpdate(final int slot) {
        this.sync();
        final ItemStack removed = ContainerHelper.takeItem(this.items, slot);
        this.setChanged();
        return removed;
    }

    @Override
    public void setItem(final int slot, final ItemStack stack) {
        this.sync();
        this.items.set(slot, stack);
        this.setChanged();
    }

    @Override
    public boolean stillValid(final Player player) {
        return this.access.canAccess(player);
    }

    @Override
    public void clearContent() {
        this.sync();
        for (int i = 0; i < this.items.size(); i++) {
            this.items.set(i, ItemStack.EMPTY);
        }
        this.setChanged();
    }
}
