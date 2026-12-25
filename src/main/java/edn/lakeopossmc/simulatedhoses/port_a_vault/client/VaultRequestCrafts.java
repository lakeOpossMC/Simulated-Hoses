package edn.lakeopossmc.simulatedhoses.port_a_vault.client;

import com.simibubi.create.content.logistics.BigItemStack;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelScreen;
import com.simibubi.create.content.logistics.packager.InventorySummary;
import com.simibubi.create.content.logistics.stockTicker.CraftableBigItemStack;
import com.simibubi.create.content.logistics.stockTicker.PackageOrder;
import com.simibubi.create.content.logistics.stockTicker.PackageOrderWithCrafts;
import com.simibubi.create.content.logistics.stockTicker.PackageOrderWithCrafts.CraftingEntry;
import net.createmod.catnip.data.Pair;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

// --- RECIPES ON THE REQUEST PAGE --- //
public final class VaultRequestCrafts {
    public final List<CraftableBigItemStack> recipes = new ArrayList<>();
    private final List<BigItemStack> order;
    private final int maxTypes;
    private boolean canRequestCrafts;

    VaultRequestCrafts(final List<BigItemStack> order, final int maxTypes) {
        this.order = order;
        this.maxTypes = maxTypes;
    }

    @Nullable
    private BigItemStack ordered(final ItemStack stack) {
        for (final BigItemStack entry : this.order) {
            if (ItemStack.isSameItemSameComponents(entry.stack, stack)) {
                return entry;
            }
        }
        return null;
    }

    public boolean ordering(final CraftableBigItemStack recipe) {
        for (final CraftableBigItemStack cbis : this.recipes) {
            if (cbis.recipe == recipe.recipe) {
                return true;
            }
        }
        return false;
    }

    public void request(final CraftableBigItemStack cbis, int difference, final InventorySummary stock, final Level level) {
        final boolean takeAway = difference < 0;
        if (takeAway) {
            difference = Math.max(-cbis.count, difference);
        }
        if (difference == 0) {
            return;
        }
        InventorySummary available = stock;
        Function<ItemStack, Integer> modifier = stack -> {
            final BigItemStack entry = this.ordered(stack);
            return entry == null ? 0 : -entry.count;
        };
        if (takeAway) {
            available = new InventorySummary();
            for (final BigItemStack entry : this.order) {
                available.add(entry.stack, entry.count);
            }
            modifier = stack -> 0;
        }
        final Pair<Integer, List<List<BigItemStack>>> result = this.maxCraftable(cbis, available, modifier, takeAway ? -1 : this.maxTypes - this.order.size(), level);
        final int outputCount = cbis.getOutputCount(level);
        final int adjusted = Mth.ceil(Math.abs(difference) / (float) outputCount) * outputCount;
        final int crafts = Math.min(adjusted, result.getFirst());
        if (crafts == 0) {
            return;
        }
        cbis.count += takeAway ? -crafts : crafts;
        for (final List<BigItemStack> list : result.getSecond()) {
            int remaining = crafts / outputCount;
            for (final BigItemStack entry : list) {
                if (remaining <= 0) {
                    break;
                }
                final int transfer = Math.min(remaining, entry.count);
                BigItemStack ordered = this.ordered(entry.stack);
                if (takeAway) {
                    if (ordered != null) {
                        ordered.count -= transfer;
                        if (ordered.count == 0) {
                            this.order.remove(ordered);
                        }
                    }
                } else {
                    if (ordered == null) {
                        this.order.add(ordered = new BigItemStack(entry.stack.copyWithCount(1), 0));
                    }
                    ordered.count += transfer;
                }
                remaining -= entry.count;
            }
        }
        this.update(level);
    }

    public void update(final Level level) {
        final InventorySummary used = new InventorySummary();
        final InventorySummary available = new InventorySummary();
        for (final BigItemStack entry : this.order) {
            available.add(entry.stack, entry.count);
        }
        for (final CraftableBigItemStack cbis : this.recipes) {
            final Pair<Integer, List<List<BigItemStack>>> result = this.maxCraftable(cbis, available, stack -> -used.getCountOf(stack), -1, level);
            final int outputCount = cbis.getOutputCount(level);
            cbis.count = Math.min(cbis.count, result.getFirst());
            for (final List<BigItemStack> list : result.getSecond()) {
                int remaining = cbis.count / outputCount;
                for (final BigItemStack entry : list) {
                    if (remaining <= 0) {
                        break;
                    }
                    used.add(entry.stack, Math.min(remaining, entry.count));
                    remaining -= entry.count;
                }
            }
        }
        this.canRequestCrafts = false;
        for (final BigItemStack entry : this.order) {
            if (used.getCountOf(entry.stack) != entry.count) {
                return;
            }
        }
        this.canRequestCrafts = true;
    }

    public PackageOrderWithCrafts build(final Level level) {
        final List<BigItemStack> copy = new ArrayList<>();
        for (final BigItemStack entry : this.order) {
            copy.add(new BigItemStack(entry.stack.copyWithCount(1), entry.count));
        }
        final PackageOrderWithCrafts simple = PackageOrderWithCrafts.simple(copy);
        if (!this.canRequestCrafts || this.order.isEmpty() || this.recipes.isEmpty()) {
            return simple;
        }
        final List<CraftingEntry> crafts = new ArrayList<>();
        for (final CraftableBigItemStack cbis : this.recipes) {
            if (!(cbis.recipe instanceof final CraftingRecipe recipe)) {
                continue;
            }
            int crafted = 0;
            final int target = cbis.count / cbis.getOutputCount(level);
            List<BigItemStack> mutable = BigItemStack.duplicateWrappers(this.order);
            while (crafted < target) {
                final PackageOrder pattern = new PackageOrder(FactoryPanelScreen.convertRecipeToPackageOrderContext(recipe, mutable, true));
                final int max = target - crafted;
                int available = 0;
                boolean exhausted = false;
                outer:
                while (available < max && !exhausted) {
                    final List<BigItemStack> snapshot = BigItemStack.duplicateWrappers(mutable);
                    exhausted = true;
                    patterns:
                    for (final BigItemStack patternStack : pattern.stacks()) {
                        if (patternStack.stack.isEmpty()) {
                            continue;
                        }
                        for (final BigItemStack ordered : mutable) {
                            if (!ItemStack.isSameItemSameComponents(ordered.stack, patternStack.stack) || ordered.count == 0) {
                                continue;
                            }
                            ordered.count -= 1;
                            exhausted = false;
                            continue patterns;
                        }
                        mutable = snapshot;
                        break outer;
                    }
                    available++;
                }
                if (available == 0) {
                    break;
                }
                crafts.add(new CraftingEntry(pattern, available));
                crafted += available;
            }
        }
        return new PackageOrderWithCrafts(simple.orderedStacks(), crafts);
    }

    private Pair<Integer, List<List<BigItemStack>>> maxCraftable(final CraftableBigItemStack cbis, final InventorySummary summary,
                                                                 final Function<ItemStack, Integer> modifier, final int newTypeLimit, final Level level) {
        List<List<BigItemStack>> valid = new ArrayList<>();
        final List<BigItemStack> created = new ArrayList<>();
        for (final Ingredient ingredient : cbis.getIngredients()) {
            if (ingredient.isEmpty()) {
                continue;
            }
            final List<BigItemStack> options = new ArrayList<>();
            for (final List<BigItemStack> list : summary.getItemMap().values()) {
                entries:
                for (final BigItemStack entry : list) {
                    if (!ingredient.test(entry.stack)) {
                        continue;
                    }
                    for (final BigItemStack visited : created) {
                        if (ItemStack.isSameItemSameComponents(visited.stack, entry.stack)) {
                            options.add(visited);
                            continue entries;
                        }
                    }
                    final BigItemStack asBis = new BigItemStack(entry.stack, summary.getCountOf(entry.stack) + modifier.apply(entry.stack));
                    if (asBis.count > 0) {
                        options.add(asBis);
                        created.add(asBis);
                    }
                }
            }
            if (options.isEmpty()) {
                return Pair.of(0, List.of());
            }
            options.sort((a, b) -> -Integer.compare(summary.getCountOf(a.stack), summary.getCountOf(b.stack)));
            valid.add(options);
        }
        if (newTypeLimit != -1) {
            final int toRemove = (int) valid.stream().flatMap(List::stream).filter(entry -> this.ordered(entry.stack) == null).distinct().count() - newTypeLimit;
            for (int i = 0; i < toRemove; i++) {
                this.removeLeastEssential(valid);
            }
        }
        valid = resolveIngredientAmounts(valid);
        int min = Integer.MAX_VALUE;
        for (final List<BigItemStack> list : valid) {
            int sum = 0;
            for (final BigItemStack entry : list) {
                sum += entry.count;
            }
            min = Math.min(sum, min);
        }
        if (min == 0 || min == Integer.MAX_VALUE) {
            return Pair.of(0, List.of());
        }
        return Pair.of(min * cbis.getOutputCount(level), valid);
    }

    private void removeLeastEssential(final List<List<BigItemStack>> valid) {
        List<BigItemStack> longest = null;
        int most = 0;
        for (final List<BigItemStack> list : valid) {
            final int count = (int) list.stream().filter(entry -> this.ordered(entry.stack) == null).count();
            if (longest != null && count <= most) {
                continue;
            }
            longest = list;
            most = count;
        }
        if (longest == null || longest.isEmpty()) {
            return;
        }
        BigItemStack chosen = null;
        for (int i = 0; i < longest.size(); i++) {
            final BigItemStack entry = longest.get(longest.size() - 1 - i);
            if (this.ordered(entry.stack) != null) {
                continue;
            }
            chosen = entry;
            break;
        }
        for (final List<BigItemStack> list : valid) {
            list.remove(chosen);
        }
    }

    private static List<List<BigItemStack>> resolveIngredientAmounts(final List<List<BigItemStack>> valid) {
        final List<List<BigItemStack>> resolved = new ArrayList<>();
        for (int i = 0; i < valid.size(); i++) {
            resolved.add(new ArrayList<>());
        }
        boolean taken = false;
        while (!taken) {
            taken = true;
            ingredients:
            for (int i = 0; i < valid.size(); i++) {
                final List<BigItemStack> resolvedList = resolved.get(i);
                for (final BigItemStack entry : valid.get(i)) {
                    if (entry.count == 0) {
                        continue;
                    }
                    entry.count -= 1;
                    taken = false;
                    for (final BigItemStack existing : resolvedList) {
                        if (existing.stack == entry.stack) {
                            existing.count++;
                            continue ingredients;
                        }
                    }
                    resolvedList.add(new BigItemStack(entry.stack, 1));
                    continue ingredients;
                }
            }
        }
        return resolved;
    }
}
