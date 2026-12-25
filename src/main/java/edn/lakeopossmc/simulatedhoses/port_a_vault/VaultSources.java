package edn.lakeopossmc.simulatedhoses.port_a_vault;

import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

// --- INGREDIENTS FROM THE VAULT --- //
public final class VaultSources {
    private VaultSources() {
    }

    public static ItemStack find(final VaultStorage storage, final Predicate<ItemStack> matches) {
        for (final VaultContents.Entry entry : storage.toContents().entries()) {
            if (matches.test(entry.item())) {
                return entry.item().copyWithCount(1);
            }
        }
        for (final VaultContents.Entry entry : storage.toContents().entries()) {
            for (final ItemStack held : held(entry.item())) {
                if (matches.test(held)) {
                    return held.copyWithCount(1);
                }
            }
        }
        return ItemStack.EMPTY;
    }

    public static int count(final VaultStorage storage, final ItemStack variant) {
        int count = storage.countOf(variant);
        for (final VaultContents.Entry entry : storage.toContents().entries()) {
            for (final ItemStack held : held(entry.item())) {
                if (ItemStack.isSameItemSameComponents(held, variant)) {
                    count += held.getCount() * entry.count();
                }
            }
        }
        return count;
    }

    public record Taken(long source, int count) {
    }

    public static ItemStack take(final VaultStorage storage, final ItemStack variant, final int amount, final List<Taken> from) {
        final ItemStack loose = storage.extract(variant, amount, false);
        int taken = loose.getCount();
        for (int index = 0; index < storage.rowCount() && taken < amount; index++) {
            if (held(storage.rowItem(index)).stream().noneMatch(held -> ItemStack.isSameItemSameComponents(held, variant))) {
                continue;
            }
            final ItemStack holder = storage.rowItem(index).copy();
            final int got = takeFrom(holder, variant, amount - taken);
            if (got <= 0) {
                continue;
            }
            from.add(new Taken(storage.markSource(index), got));
            storage.replace(index, holder);
            taken += got;
        }
        return taken > 0 ? variant.copyWithCount(taken) : ItemStack.EMPTY;
    }

    public static int putBack(final VaultStorage storage, final long source, final ItemStack stack) {
        final int index = storage.rowWithSource(source);
        if (index < 0 || stack.isEmpty()) {
            return 0;
        }
        final ItemStack holder = storage.rowItem(index).copy();
        final int put = putInto(holder, stack);
        if (put > 0) {
            storage.replace(index, holder);
        }
        return put;
    }

    private static List<ItemStack> held(final ItemStack stack) {
        final List<ItemStack> held = new ArrayList<>();
        final ItemContainerContents container = stack.get(DataComponents.CONTAINER);
        if (container != null) {
            container.nonEmptyItems().forEach(held::add);
        }
        final BundleContents bundle = stack.get(DataComponents.BUNDLE_CONTENTS);
        if (bundle != null) {
            bundle.items().forEach(held::add);
        }
        final IItemHandler handler = stack.getCapability(Capabilities.ItemHandler.ITEM);
        if (handler != null && container == null && bundle == null) {
            for (int slot = 0; slot < handler.getSlots(); slot++) {
                if (!handler.getStackInSlot(slot).isEmpty()) {
                    held.add(handler.getStackInSlot(slot));
                }
            }
        }
        return held;
    }

    private static int takeFrom(final ItemStack holder, final ItemStack variant, final int amount) {
        final ItemContainerContents container = holder.get(DataComponents.CONTAINER);
        if (container != null) {
            final List<ItemStack> items = new ArrayList<>(container.stream().map(ItemStack::copy).toList());
            final int taken = takeFromList(items, variant, amount);
            if (taken > 0) {
                holder.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(items));
            }
            return taken;
        }
        final BundleContents bundle = holder.get(DataComponents.BUNDLE_CONTENTS);
        if (bundle != null) {
            final List<ItemStack> items = new ArrayList<>(bundle.itemCopyStream().toList());
            final int taken = takeFromList(items, variant, amount);
            if (taken > 0) {
                items.removeIf(ItemStack::isEmpty);
                holder.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(items));
            }
            return taken;
        }
        final IItemHandler handler = holder.getCapability(Capabilities.ItemHandler.ITEM);
        if (handler == null) {
            return 0;
        }
        int taken = 0;
        for (int slot = 0; slot < handler.getSlots() && taken < amount; slot++) {
            if (ItemStack.isSameItemSameComponents(handler.getStackInSlot(slot), variant)) {
                taken += handler.extractItem(slot, amount - taken, false).getCount();
            }
        }
        return taken;
    }

    private static int putInto(final ItemStack holder, final ItemStack stack) {
        final ItemContainerContents container = holder.get(DataComponents.CONTAINER);
        if (container != null) {
            if (!stack.getItem().canFitInsideContainerItems()) {
                return 0;
            }
            final List<ItemStack> listed = container.stream().map(ItemStack::copy).toList();
            final boolean shulker = holder.getItem() instanceof final BlockItem block && block.getBlock() instanceof ShulkerBoxBlock;
            final NonNullList<ItemStack> items = NonNullList.withSize(Math.max(listed.size(), shulker ? ShulkerBoxBlockEntity.CONTAINER_SIZE : 0), ItemStack.EMPTY);
            for (int i = 0; i < listed.size(); i++) {
                items.set(i, listed.get(i));
            }
            int left = stack.getCount();
            for (final ItemStack slot : items) {
                if (left > 0 && ItemStack.isSameItemSameComponents(slot, stack)) {
                    final int add = Math.min(left, slot.getMaxStackSize() - slot.getCount());
                    if (add > 0) {
                        slot.grow(add);
                        left -= add;
                    }
                }
            }
            for (int i = 0; i < items.size() && left > 0; i++) {
                if (items.get(i).isEmpty()) {
                    final int add = Math.min(left, stack.getMaxStackSize());
                    items.set(i, stack.copyWithCount(add));
                    left -= add;
                }
            }
            if (left < stack.getCount()) {
                holder.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(items));
            }
            return stack.getCount() - left;
        }
        final BundleContents bundle = holder.get(DataComponents.BUNDLE_CONTENTS);
        if (bundle != null) {
            final BundleContents.Mutable mutable = new BundleContents.Mutable(bundle);
            final int put = mutable.tryInsert(stack.copy());
            if (put > 0) {
                holder.set(DataComponents.BUNDLE_CONTENTS, mutable.toImmutable());
            }
            return put;
        }
        final IItemHandler handler = holder.getCapability(Capabilities.ItemHandler.ITEM);
        if (handler == null) {
            return 0;
        }
        ItemStack left = stack.copy();
        for (int slot = 0; slot < handler.getSlots() && !left.isEmpty(); slot++) {
            if (ItemStack.isSameItemSameComponents(handler.getStackInSlot(slot), stack)) {
                left = handler.insertItem(slot, left, false);
            }
        }
        for (int slot = 0; slot < handler.getSlots() && !left.isEmpty(); slot++) {
            left = handler.insertItem(slot, left, false);
        }
        return stack.getCount() - left.getCount();
    }

    private static int takeFromList(final List<ItemStack> items, final ItemStack variant, final int amount) {
        int taken = 0;
        for (int i = 0; i < items.size() && taken < amount; i++) {
            final ItemStack stack = items.get(i);
            if (ItemStack.isSameItemSameComponents(stack, variant)) {
                final int take = Math.min(amount - taken, stack.getCount());
                stack.shrink(take);
                taken += take;
                if (stack.isEmpty()) {
                    items.set(i, ItemStack.EMPTY);
                }
            }
        }
        return taken;
    }
}
