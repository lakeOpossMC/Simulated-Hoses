package edn.lakeopossmc.simulatedhoses.port_a_vault;

import com.simibubi.create.AllEnchantments;
import com.simibubi.create.infrastructure.config.AllConfigs;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.core.Holder;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import org.jetbrains.annotations.Nullable;

// --- PORT-A-VAULT STORAGE --- //
public final class VaultStorage {
    public static final int UNSTACKABLE_ROW = 8;
    private static final int UNSTACKABLE_WEIGHT = 8;
    private static final int STACK_UNITS = 64;

    private final List<Row> rows = new ArrayList<>();
    private int version;
    private int level;
    @Nullable
    private Consumer<ItemStack> inserted;
    private boolean quiet;

    private static final class Row {
        private ItemStack item;
        private int count;
        private long source;

        private Row(final ItemStack item, final int count) {
            this(item, count, 0L);
        }

        private Row(final ItemStack item, final int count, final long source) {
            this.item = item.copyWithCount(1);
            this.count = count;
            this.source = source;
        }
    }

    public static VaultStorage of(final VaultContents contents) {
        final VaultStorage storage = new VaultStorage();
        for (final VaultContents.Entry entry : contents.entries()) {
            if (!entry.item().isEmpty() && entry.count() > 0) {
                storage.rows.add(new Row(entry.item(), entry.count(), entry.source()));
            }
        }
        return storage;
    }

    public VaultContents toContents() {
        final List<VaultContents.Entry> entries = new ArrayList<>(this.rows.size());
        for (final Row row : this.rows) {
            entries.add(new VaultContents.Entry(row.item, row.count, row.source));
        }
        return new VaultContents(entries);
    }

    //#region // --- CAPACITY --- //
    public static int baseCapacity() {
        return AllConfigs.server().logistics.vaultCapacity.get() * 48;
    }

    public static int capacityFor(final int level) {
        final int base = baseCapacity();
        return base + Math.max(0, level) * base / 3;
    }

    public static int capacityLevel(final ItemEnchantments enchantments) {
        for (final Object2IntMap.Entry<Holder<Enchantment>> entry : enchantments.entrySet()) {
            if (entry.getKey().is(AllEnchantments.CAPACITY)) {
                return entry.getIntValue();
            }
        }
        return 0;
    }

    public static int capacityLevel(final ItemStack stack) {
        return capacityLevel(stack.getTagEnchantments());
    }

    public VaultStorage withLevel(final int level) {
        this.level = level;
        return this;
    }

    public int capacity() {
        return capacityFor(this.level);
    }

    public static int weight(final ItemStack stack) {
        final int max = stack.getMaxStackSize();
        return max <= 1 ? UNSTACKABLE_WEIGHT : Math.max(1, (STACK_UNITS + max - 1) / max);
    }

    public int used() {
        int used = 0;
        for (final Row row : this.rows) {
            used += row.count * weight(row.item);
        }
        return used;
    }

    public int free() {
        return Math.max(0, capacity() - this.used());
    }

    public static boolean canStore(final ItemStack stack) {
        return !stack.isEmpty() && !isVault(stack) && contents(stack).stream().noneMatch(VaultStorage::isVault);
    }

    private static boolean isVault(final ItemStack stack) {
        return stack.getItem() instanceof PortAVaultItem;
    }

    public static int rowLimit(final ItemStack stack) {
        if (stack.getMaxStackSize() > 1) {
            return Integer.MAX_VALUE;
        }
        return contents(stack).isEmpty() ? UNSTACKABLE_ROW : 1;
    }

    private static List<ItemStack> contents(final ItemStack stack) {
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
        if (handler != null) {
            for (int slot = 0; slot < handler.getSlots(); slot++) {
                final ItemStack inSlot = handler.getStackInSlot(slot);
                if (!inSlot.isEmpty()) {
                    held.add(inSlot);
                }
            }
        }
        return held;
    }

    public VaultStorage onInsert(@Nullable final Consumer<ItemStack> listener) {
        this.inserted = listener;
        return this;
    }

    public void quietly(final Runnable work) {
        final boolean was = this.quiet;
        this.quiet = true;
        try {
            work.run();
        } finally {
            this.quiet = was;
        }
    }

    public int version() {
        return this.version;
    }
    //#endregion

    //#region // --- INSERTING AND TAKING --- //
    public int insert(final ItemStack stack, final int amount, final boolean simulate) {
        if (!canStore(stack) || amount <= 0) {
            return 0;
        }
        final int fits = Math.min(amount, this.free() / weight(stack));
        if (fits <= 0 || simulate) {
            return Math.max(0, fits);
        }
        int left = fits;
        final int limit = rowLimit(stack);
        for (final Row row : this.rows) {
            if (left <= 0) {
                break;
            }
            if (!ItemStack.isSameItemSameComponents(row.item, stack)) {
                continue;
            }
            final int add = Math.min(left, limit - row.count);
            if (add <= 0) {
                continue;
            }
            row.count += add;
            left -= add;
        }
        while (left > 0) {
            final int add = Math.min(left, limit);
            this.rows.add(new Row(stack, add));
            left -= add;
        }
        this.version++;
        if (this.inserted != null && !this.quiet) {
            final ItemStack variant = stack.copyWithCount(fits);
            final Consumer<ItemStack> listener = this.inserted;
            this.quietly(() -> listener.accept(variant));
        }
        return fits;
    }

    public ItemStack extract(final ItemStack item, final int amount, final boolean simulate) {
        if (item.isEmpty() || amount <= 0) {
            return ItemStack.EMPTY;
        }
        int taken = 0;
        for (int i = this.rows.size() - 1; i >= 0 && taken < amount; i--) {
            final Row row = this.rows.get(i);
            if (!ItemStack.isSameItemSameComponents(row.item, item)) {
                continue;
            }
            final int take = Math.min(amount - taken, row.count);
            taken += take;
            if (!simulate) {
                row.count -= take;
                if (row.count <= 0) {
                    this.rows.remove(i);
                }
            }
        }
        if (taken > 0 && !simulate) {
            this.version++;
        }
        return taken > 0 ? item.copyWithCount(taken) : ItemStack.EMPTY;
    }

    public ItemStack takeStack(final int index) {
        if (this.rows.isEmpty()) {
            return ItemStack.EMPTY;
        }
        final int row = index >= 0 && index < this.rows.size() ? index : this.rows.size() - 1;
        final Row taken = this.rows.get(row);
        final int amount = Math.min(taken.count, Math.max(1, taken.item.getMaxStackSize()));
        final ItemStack result = taken.item.copyWithCount(amount);
        taken.count -= amount;
        if (taken.count <= 0) {
            this.rows.remove(row);
        }
        this.version++;
        return result;
    }

    public int rowCount() {
        return this.rows.size();
    }

    public boolean isEmpty() {
        return this.rows.isEmpty();
    }

    public int countOf(final ItemStack item) {
        int count = 0;
        for (final Row row : this.rows) {
            if (ItemStack.isSameItemSameComponents(row.item, item)) {
                count += row.count;
            }
        }
        return count;
    }
    //#endregion

    //#region // --- STORAGE ITEMS THAT GAVE UP ITEMS --- //
    public ItemStack rowItem(final int index) {
        return this.rows.get(index).item;
    }

    public int rowWithSource(final long source) {
        for (int i = 0; source != 0L && i < this.rows.size(); i++) {
            if (this.rows.get(i).source == source) {
                return i;
            }
        }
        return -1;
    }

    public long markSource(final int index) {
        final Row row = this.rows.get(index);
        while (row.source == 0L) {
            final long source = ThreadLocalRandom.current().nextLong();
            if (this.rowWithSource(source) < 0) {
                row.source = source;
                this.version++;
            }
        }
        return row.source;
    }

    public void replace(final int index, final ItemStack item) {
        final Row row = this.rows.get(index);
        if (row.count <= 1) {
            row.item = item.copyWithCount(1);
        } else {
            row.count--;
            this.rows.add(index + 1, new Row(item, 1, row.source));
            row.source = 0L;
        }
        this.version++;
    }
    //#endregion

    //#region // --- SLOTS, FOR FUNNELS AND CHUTES --- //
    public List<ItemStack> asSlots() {
        final List<ItemStack> slots = new ArrayList<>();
        for (final Row row : this.rows) {
            final int max = Math.max(1, row.item.getMaxStackSize());
            for (int left = row.count; left > 0; left -= max) {
                slots.add(row.item.copyWithCount(Math.min(max, left)));
            }
        }
        return slots;
    }
    //#endregion
}
