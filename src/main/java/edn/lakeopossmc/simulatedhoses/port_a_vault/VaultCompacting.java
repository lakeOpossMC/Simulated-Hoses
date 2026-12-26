package edn.lakeopossmc.simulatedhoses.port_a_vault;

import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.content.kinetics.mixer.CompactingRecipe;
import com.simibubi.create.content.logistics.filter.FilterItemStack;
import com.simibubi.create.content.processing.recipe.HeatCondition;
import com.simibubi.create.content.processing.recipe.ProcessingOutput;
import com.simibubi.create.infrastructure.config.AllConfigs;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

// --- COMPACTING --- //
public final class VaultCompacting {
    public static final int PERIOD = 40;
    private static final int MAX_CHAIN = 8;
    private static final Map<ItemKey, List<Compaction>> CACHE = new HashMap<>();
    private static final Map<Object, Integer> COMPACTIONS = new WeakHashMap<>();
    private static final Map<Object, Integer> SOUNDED = new WeakHashMap<>();
    private static final Map<Object, Map<ItemKey, Integer>> INSERTED = new WeakHashMap<>();
    @Nullable
    private static RecipeManager cachedFor;

    private VaultCompacting() {
    }

    public record Compaction(int count, ItemStack result, boolean reversible) {
    }

    private record ItemKey(ItemStack stack) {
        @Override
        public boolean equals(final Object other) {
            return other instanceof final ItemKey key && ItemStack.isSameItemSameComponents(this.stack, key.stack);
        }

        @Override
        public int hashCode() {
            return ItemStack.hashItemAndComponents(this.stack);
        }
    }

    @Nullable
    private static VaultCompactingData active(final VaultAccess access) {
        final VaultUpgrades upgrades = access.upgrades();
        final int slot = VaultCompactingUpgradeItem.slotIn(upgrades);
        return slot >= 0 && upgrades.isOn(slot) ? VaultCompactingUpgradeItem.data(upgrades.items().get(slot)) : null;
    }

    public static void onInsert(final VaultAccess access, final Level level, final ItemStack inserted) {
        final VaultCompactingData data = active(access);
        if (data == null || data.auto() != VaultCompactingData.Auto.INSERT) {
            INSERTED.remove(access.vaultKey());
            return;
        }
        final Map<ItemKey, Integer> waiting = INSERTED.computeIfAbsent(access.vaultKey(), key -> new HashMap<>());
        waiting.merge(new ItemKey(inserted.copyWithCount(1)), inserted.getCount(), Integer::sum);
        compact(access, level, data, inserted, waiting);
        waiting.values().removeIf(count -> count <= 0);
    }

    public static int compactions(final Object vaultKey) {
        return COMPACTIONS.getOrDefault(vaultKey, 0);
    }

    public static boolean compactedSinceSound(final Object vaultKey) {
        final int now = compactions(vaultKey);
        final Integer before = SOUNDED.put(vaultKey, now);
        return before != null && before != now;
    }

    public static void periodic(final VaultAccess access, final Level level) {
        final VaultCompactingData data = active(access);
        if (data == null || data.auto() != VaultCompactingData.Auto.PERIODIC) {
            return;
        }
        final int before = access.vaultStorage().version();
        compactAll(access, level, data);
        if (access.vaultStorage().version() != before) {
            access.vaultChanged();
        }
    }

    public static void compactAll(final VaultAccess access, final Level level) {
        final VaultCompactingData data = active(access);
        if (data != null) {
            compactAll(access, level, data);
        }
    }

    private static void compactAll(final VaultAccess access, final Level level, final VaultCompactingData data) {
        final VaultStorage storage = access.vaultStorage();
        storage.quietly(() -> {
            for (final VaultContents.Entry entry : storage.toContents().entries()) {
                compact(access, level, data, entry.item(), null);
            }
        });
    }

    private static void compact(final VaultAccess access, final Level level, final VaultCompactingData data, final ItemStack variant,
                                @Nullable final Map<ItemKey, Integer> waiting) {
        final VaultStorage storage = access.vaultStorage();
        ItemStack current = variant.copyWithCount(1);
        // * Processing pulls what it can first
        VaultProcessing.claim(access, level, current);
        for (int step = 0; step < MAX_CHAIN; step++) {
            if (!allowed(level, data, current)) {
                return;
            }
            final Compaction compaction = find(level, data, current);
            if (compaction == null) {
                return;
            }
            final ItemKey key = new ItemKey(current);
            final int usable = waiting == null ? storage.countOf(current) : Math.min(waiting.getOrDefault(key, 0), storage.countOf(current));
            int times = usable / compaction.count();
            while (times > 0 && !fits(storage, current, compaction, times)) {
                times--;
            }
            if (times <= 0) {
                return;
            }
            storage.extract(current, times * compaction.count(), false);
            storage.insert(compaction.result(), times * compaction.result().getCount(), false);
            if (waiting != null) {
                waiting.merge(key, -times * compaction.count(), Integer::sum);
                waiting.merge(new ItemKey(compaction.result().copyWithCount(1)), times * compaction.result().getCount(), Integer::sum);
            }
            if (step == 0) {
                COMPACTIONS.merge(access.vaultKey(), 1, Integer::sum);
            }
            current = compaction.result().copyWithCount(1);
        }
    }

    private static boolean fits(final VaultStorage storage, final ItemStack input, final Compaction compaction, final int times) {
        if (!VaultStorage.canStore(compaction.result())) {
            return false;
        }
        final long freed = (long) times * compaction.count() * VaultStorage.weight(input);
        final long needed = (long) times * compaction.result().getCount() * VaultStorage.weight(compaction.result());
        return storage.free() + freed >= needed;
    }

    private static boolean allowed(final Level level, final VaultCompactingData data, final ItemStack stack) {
        final List<ItemStack> filters = data.filters().nonEmptyStream().toList();
        if (filters.isEmpty()) {
            return true;
        }
        for (final ItemStack filter : filters) {
            if (FilterItemStack.of(filter).test(level, stack)) {
                return true;
            }
        }
        return false;
    }

    @Nullable
    private static Compaction find(final Level level, final VaultCompactingData data, final ItemStack variant) {
        for (final Compaction compaction : candidates(level, variant)) {
            if (data.twoByTwoOnly() && compaction.count() > 4 || data.onlyReversible() && !compaction.reversible()) {
                continue;
            }
            return compaction;
        }
        return null;
    }

    private static List<Compaction> candidates(final Level level, final ItemStack variant) {
        final RecipeManager recipes = level.getRecipeManager();
        if (recipes != cachedFor) {
            CACHE.clear();
            cachedFor = recipes;
        }
        return CACHE.computeIfAbsent(new ItemKey(variant.copyWithCount(1)), key -> build(recipes, level.registryAccess(), key.stack()));
    }

    private static List<Compaction> build(final RecipeManager recipes, final RegistryAccess registries, final ItemStack variant) {
        final List<Compaction> found = new ArrayList<>();
        final RecipeType<CompactingRecipe> compacting = AllRecipeTypes.COMPACTING.getType();
        for (final RecipeHolder<CompactingRecipe> holder : recipes.getAllRecipesFor(compacting)) {
            final CompactingRecipe recipe = holder.value();
            final List<ProcessingOutput> outputs = recipe.getRollableResults();
            if (!recipe.getFluidIngredients().isEmpty() || !recipe.getFluidResults().isEmpty() || recipe.getRequiredHeat() != HeatCondition.NONE
                    || outputs.size() != 1 || outputs.get(0).getChance() < 1.0F || !allMatch(recipe.getIngredients(), variant)) {
                continue;
            }
            add(found, recipes, registries, variant, recipe.getIngredients().size(), outputs.get(0).getStack());
        }
        if (AllConfigs.server().recipes.allowShapedSquareInPress.get()) {
            for (final RecipeHolder<CraftingRecipe> holder : recipes.getAllRecipesFor(RecipeType.CRAFTING)) {
                final List<Ingredient> ingredients = holder.value().getIngredients();
                if ((ingredients.size() == 4 || ingredients.size() == 9) && !AllRecipeTypes.shouldIgnoreInAutomation(holder) && allMatch(ingredients, variant)) {
                    add(found, recipes, registries, variant, ingredients.size(), holder.value().getResultItem(registries));
                }
            }
        }
        found.sort(Comparator.comparingInt(Compaction::count).reversed());
        return List.copyOf(found);
    }

    private static boolean allMatch(final List<Ingredient> ingredients, final ItemStack variant) {
        return !ingredients.isEmpty() && ingredients.stream().allMatch(ingredient -> !ingredient.isEmpty() && ingredient.test(variant));
    }

    private static void add(final List<Compaction> found, final RecipeManager recipes, final RegistryAccess registries, final ItemStack variant,
                            final int count, final ItemStack result) {
        if (result.isEmpty() || ItemStack.isSameItemSameComponents(result, variant)) {
            return;
        }
        for (final Compaction other : found) {
            if (other.count() == count && ItemStack.matches(other.result(), result)) {
                return;
            }
        }
        found.add(new Compaction(count, result.copy(), reversible(recipes, registries, variant, count, result)));
    }

    private static boolean reversible(final RecipeManager recipes, final RegistryAccess registries, final ItemStack variant, final int count,
                                      final ItemStack result) {
        if (result.getCount() != 1) {
            return false;
        }
        for (final RecipeHolder<CraftingRecipe> holder : recipes.getAllRecipesFor(RecipeType.CRAFTING)) {
            final List<Ingredient> ingredients = holder.value().getIngredients().stream().filter(ingredient -> !ingredient.isEmpty()).toList();
            final ItemStack back = holder.value().getResultItem(registries);
            if (ingredients.size() == 1 && ingredients.get(0).test(result) && back.getCount() == count && ItemStack.isSameItemSameComponents(back, variant)) {
                return true;
            }
        }
        return false;
    }
}
