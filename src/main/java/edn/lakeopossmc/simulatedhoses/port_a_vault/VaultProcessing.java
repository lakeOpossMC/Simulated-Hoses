package edn.lakeopossmc.simulatedhoses.port_a_vault;

import com.simibubi.create.content.logistics.filter.FilterItemStack;
import edn.lakeopossmc.simulatedhoses.SimulatedHosesMod;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.food.FoodConstants;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.util.Mth;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.SuspiciousStewEffects;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Consumer;

// --- PROCESSING UPGRADE --- //
public final class VaultProcessing {
    public static final int STEP = 10;
    private static final float SOUND_CHANCE = 0.65F;
    private static final Map<Object, List<ItemStack>> INSERTED = new WeakHashMap<>();
    private static boolean storing;
    private static final TagKey<Item> NEVER_FED = TagKey.create(Registries.ITEM, SimulatedHosesMod.asResource("never_auto_fed"));
    private static final Map<RecipeManager, Set<Item>> COOKED = new WeakHashMap<>();

    private VaultProcessing() {
    }

    public record Cook(ItemStack result, int time, float xp) {
    }

    @Nullable
    public static Cook find(final Level level, final ItemStack input) {
        if (input.isEmpty()) {
            return null;
        }
        final SingleRecipeInput recipeInput = new SingleRecipeInput(input);
        for (final RecipeType<? extends AbstractCookingRecipe> type : List.of(RecipeType.BLASTING, RecipeType.SMOKING)) {
            final Optional<? extends RecipeHolder<? extends AbstractCookingRecipe>> holder = level.getRecipeManager().getRecipeFor(cast(type), recipeInput, level);
            if (holder.isPresent()) {
                return cook(level, holder.get().value(), recipeInput, holder.get().value().getCookingTime());
            }
        }
        return level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, recipeInput, level)
                .map(holder -> cook(level, holder.value(), recipeInput, Math.max(1, holder.value().getCookingTime() / 2)))
                .orElse(null);
    }

    public static RecipeType<?> station(final Level level, final ItemStack input) {
        if (!input.isEmpty()) {
            final SingleRecipeInput recipeInput = new SingleRecipeInput(input.copyWithCount(1));
            for (final RecipeType<? extends AbstractCookingRecipe> type : List.of(RecipeType.BLASTING, RecipeType.SMOKING)) {
                if (level.getRecipeManager().getRecipeFor(cast(type), recipeInput, level).isPresent()) {
                    return type;
                }
            }
        }
        return RecipeType.SMELTING;
    }

    @SuppressWarnings("unchecked")
    private static RecipeType<AbstractCookingRecipe> cast(final RecipeType<? extends AbstractCookingRecipe> type) {
        return (RecipeType<AbstractCookingRecipe>) type;
    }

    @Nullable
    private static Cook cook(final Level level, final AbstractCookingRecipe recipe, final SingleRecipeInput input, final int time) {
        final ItemStack result = recipe.assemble(input, level.registryAccess());
        return result.isEmpty() ? null : new Cook(result, time, recipe.getExperience());
    }

    public static int burnTime(final ItemStack fuel) {
        return fuel.isEmpty() ? 0 : fuel.getBurnTime(RecipeType.SMELTING) / 2;
    }

    public static boolean isFuel(final ItemStack stack) {
        return burnTime(stack) > 0;
    }

    private static int activeSlot(final VaultAccess access) {
        final VaultUpgrades upgrades = access.upgrades();
        final int slot = VaultProcessingUpgradeItem.slotIn(upgrades);
        return slot >= 0 && upgrades.isOn(slot) ? slot : -1;
    }

    public static void feed(final ServerPlayer player, final VaultAccess access) {
        final int slot = activeSlot(access);
        if (slot < 0) {
            return;
        }
        final VaultProcessingData data = VaultProcessingUpgradeItem.data(access.upgrades().items().get(slot));
        final int missing = FoodConstants.MAX_FOOD - player.getFoodData().getFoodLevel();
        if (!data.autoFeed() || missing <= 0) {
            return;
        }
        final Level level = player.level();
        final List<ItemStack> filters = data.feedFilters().nonEmptyStream().toList();
        final VaultStorage storage = access.vaultStorage();
        ItemStack best = ItemStack.EMPTY;
        int bestTier = Integer.MAX_VALUE;
        int bestNutrition = 0;
        for (final VaultContents.Entry entry : storage.toContents().entries()) {
            final ItemStack item = entry.item();
            final FoodProperties food = item.getFoodProperties(player);
            if (food == null || food.nutrition() <= 0 || food.nutrition() > missing || harmful(item, food) || !matches(level, filters, item)) {
                continue;
            }
            final int tier = tier(level, item);
            if (tier < bestTier || tier == bestTier && food.nutrition() > bestNutrition) {
                best = item;
                bestTier = tier;
                bestNutrition = food.nutrition();
            }
        }
        if (best.isEmpty()) {
            return;
        }
        final ItemStack eaten = storage.extract(best, 1, false);
        if (eaten.isEmpty()) {
            return;
        }
        final FoodProperties food = eaten.getFoodProperties(player);
        final Inventory inventory = player.getInventory();
        final List<ItemStack> before = new ArrayList<>(inventory.getContainerSize());
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            before.add(inventory.getItem(i).copy());
        }
        final List<ItemStack> leftovers = new ArrayList<>();
        ItemStack left = eaten.finishUsingItem(level, player);
        if (left.isEmpty() && food != null && food.usingConvertsTo().isPresent()) {
            left = food.usingConvertsTo().get().copy();
        }
        if (!left.isEmpty()) {
            leftovers.add(left);
        }
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            final ItemStack now = inventory.getItem(i);
            final ItemStack was = before.get(i);
            final int added = was.isEmpty() ? now.getCount() : ItemStack.isSameItemSameComponents(now, was) ? now.getCount() - was.getCount() : 0;
            if (added > 0) {
                leftovers.add(now.split(added));
            }
        }
        for (final ItemStack leftover : leftovers) {
            leftover.shrink(store(storage, leftover));
            if (!leftover.isEmpty()) {
                inventory.placeItemBackInInventory(leftover);
            }
        }
        access.vaultChanged();
    }

    private static int tier(final Level level, final ItemStack item) {
        if (cooked(level).contains(item.getItem())) {
            return 0;
        }
        return find(level, item.copyWithCount(1)) == null ? 1 : 2;
    }

    private static Set<Item> cooked(final Level level) {
        return COOKED.computeIfAbsent(level.getRecipeManager(), manager -> {
            final Set<Item> items = new HashSet<>();
            for (final RecipeType<? extends AbstractCookingRecipe> type : List.of(RecipeType.SMELTING, RecipeType.SMOKING, RecipeType.BLASTING)) {
                for (final RecipeHolder<AbstractCookingRecipe> holder : manager.getAllRecipesFor(cast(type))) {
                    items.add(holder.value().getResultItem(level.registryAccess()).getItem());
                }
            }
            return items;
        });
    }

    private static boolean harmful(final ItemStack item, final FoodProperties food) {
        if (item.is(NEVER_FED) || food.effects().stream().anyMatch(effect -> harmful(effect.effect().getEffect().value().getCategory()))) {
            return true;
        }
        final SuspiciousStewEffects stew = item.get(DataComponents.SUSPICIOUS_STEW_EFFECTS);
        return stew != null && stew.effects().stream().anyMatch(effect -> harmful(effect.effect().value().getCategory()));
    }

    private static boolean harmful(final MobEffectCategory category) {
        return category == MobEffectCategory.HARMFUL;
    }

    public static void claim(final VaultAccess access, final Level level, final ItemStack stack) {
        final int slot = storing || stack.isEmpty() ? -1 : activeSlot(access);
        if (slot < 0) {
            return;
        }
        final VaultUpgrades upgrades = access.upgrades();
        final VaultProcessingData data = VaultProcessingUpgradeItem.data(upgrades.items().get(slot));
        if (data.automation() == VaultCompactingData.Auto.OFF || !matches(level, data.filters().nonEmptyStream().toList(), stack)
                || find(level, stack.copyWithCount(1)) == null) {
            return;
        }
        final NonNullList<ItemStack> items = NonNullList.withSize(VaultProcessingData.SLOTS, ItemStack.EMPTY);
        data.slots().copyInto(items);
        final ItemStack input = items.get(VaultProcessingData.INPUT);
        if (!input.isEmpty() && !ItemStack.isSameItemSameComponents(input, stack)) {
            return;
        }
        final int room = (input.isEmpty() ? stack.getMaxStackSize() : input.getMaxStackSize()) - input.getCount();
        final ItemStack taken = room <= 0 ? ItemStack.EMPTY : access.vaultStorage().extract(stack.copyWithCount(1), room, false);
        if (taken.isEmpty()) {
            return;
        }
        items.set(VaultProcessingData.INPUT, input.isEmpty() ? taken : input.copyWithCount(input.getCount() + taken.getCount()));
        final VaultProcessingData next = data.withSlots(ItemContainerContents.fromItems(items), keptSources(data, items));
        access.setUpgrades(upgrades.with(slot, VaultProcessingUpgradeItem.withData(upgrades.items().get(slot), next)));
    }

    public static void onInsert(final VaultAccess access, final Level level, final ItemStack inserted) {
        final int slot = storing ? -1 : activeSlot(access);
        if (slot < 0) {
            return;
        }
        final VaultProcessingData data = VaultProcessingUpgradeItem.data(access.upgrades().items().get(slot));
        final List<ItemStack> filters = data.filters().nonEmptyStream().toList();
        if (data.automation() != VaultCompactingData.Auto.INSERT || !matches(level, filters, inserted) || find(level, inserted.copyWithCount(1)) == null) {
            return;
        }
        final List<ItemStack> queue = INSERTED.computeIfAbsent(access.vaultKey(), key -> new ArrayList<>());
        for (final ItemStack queued : queue) {
            if (ItemStack.isSameItemSameComponents(queued, inserted)) {
                queued.grow(inserted.getCount());
                return;
            }
        }
        queue.add(inserted.copy());
    }

    private static boolean takeInserted(final VaultAccess access, final VaultStorage storage, final List<ItemStack> items) {
        final List<ItemStack> queue = INSERTED.get(access.vaultKey());
        if (queue == null) {
            return false;
        }
        boolean changed = false;
        final Iterator<ItemStack> each = queue.iterator();
        while (each.hasNext()) {
            final ItemStack queued = each.next();
            final ItemStack input = items.get(VaultProcessingData.INPUT);
            if (!input.isEmpty() && !ItemStack.isSameItemSameComponents(input, queued)) {
                break;
            }
            final int room = input.isEmpty() ? queued.getMaxStackSize() : input.getMaxStackSize() - input.getCount();
            if (room <= 0) {
                break;
            }
            final int asked = Math.min(room, queued.getCount());
            final ItemStack taken = storage.extract(queued, asked, false);
            if (!taken.isEmpty()) {
                items.set(VaultProcessingData.INPUT, input.isEmpty() ? taken : input.copyWithCount(input.getCount() + taken.getCount()));
                changed = true;
            }
            queued.shrink(taken.getCount() < asked ? queued.getCount() : asked);
            if (queued.isEmpty()) {
                each.remove();
            }
        }
        if (queue.isEmpty()) {
            INSERTED.remove(access.vaultKey());
        }
        return changed;
    }

    public static void tick(final VaultAccess access, final ServerLevel level, final Vec3 xpAt, final Consumer<CustomPacketPayload> nearby) {
        final int slot = activeSlot(access);
        if (slot < 0) {
            return;
        }
        final VaultUpgrades upgrades = access.upgrades();
        final VaultProcessingData data = VaultProcessingUpgradeItem.data(upgrades.items().get(slot));
        final NonNullList<ItemStack> items = NonNullList.withSize(VaultProcessingData.SLOTS, ItemStack.EMPTY);
        data.slots().copyInto(items);
        final VaultStorage storage = access.vaultStorage();
        final int storageBefore = storage.version();
        boolean slotsChanged = false;
        final boolean auto = data.automation() != VaultCompactingData.Auto.OFF;
        if (data.automation() != VaultCompactingData.Auto.INSERT) {
            INSERTED.remove(access.vaultKey());
        }
        if (auto) {
            final ItemStack output = items.get(VaultProcessingData.OUTPUT);
            final int moved = output.isEmpty() ? 0 : store(storage, output);
            if (moved > 0) {
                output.shrink(moved);
                slotsChanged = true;
            }
        }
        if (data.automation() == VaultCompactingData.Auto.INSERT && takeInserted(access, storage, items)) {
            slotsChanged = true;
        }
        if (data.automation() == VaultCompactingData.Auto.PERIODIC && level.getGameTime() % VaultCompacting.PERIOD == 0) {
            final ItemStack input = items.get(VaultProcessingData.INPUT);
            if (input.isEmpty()) {
                final ItemStack pulled = pull(level, storage, data);
                if (!pulled.isEmpty()) {
                    items.set(VaultProcessingData.INPUT, pulled);
                    slotsChanged = true;
                }
            } else if (input.getCount() < input.getMaxStackSize() && matches(level, data.filters().nonEmptyStream().toList(), input)) {
                final ItemStack more = storage.extract(input, input.getMaxStackSize() - input.getCount(), false);
                if (!more.isEmpty()) {
                    input.grow(more.getCount());
                    slotsChanged = true;
                }
            }
        }
        final Cook cook = find(level, items.get(VaultProcessingData.INPUT));
        final boolean canCook = cook != null && fits(storage, items.get(VaultProcessingData.OUTPUT), cook, auto);
        int burn = data.burn();
        int burnTotal = data.burnTotal();
        int progress = data.cook();
        float xp = data.xp();
        if (burn <= 0 && canCook && data.refillFuel() && refillFuel(storage, items, ItemStack.EMPTY)) {
            slotsChanged = true;
        }
        if (burn <= 0 && canCook) {
            final ItemStack fuel = items.get(VaultProcessingData.FUEL);
            final int time = burnTime(fuel);
            if (time > 0) {
                burn = burnTotal = time;
                final ItemStack used = fuel.copyWithCount(1);
                fuel.shrink(1);
                if (fuel.isEmpty()) {
                    items.set(VaultProcessingData.FUEL, used.getCraftingRemainingItem());
                    if (data.refillFuel()) {
                        refillFuel(storage, items, used);
                    }
                }
                slotsChanged = true;
            }
        }
        if (burn > 0) {
            if (level.random.nextFloat() < SOUND_CHANCE && !VaultMute.in(access.upgrades(), VaultProcessingUpgradeItem.class)) {
                final RecipeType<?> station = station(level, items.get(VaultProcessingData.INPUT));
                nearby.accept(new PortAVaultPackets.FurnaceSound(xpAt.x, xpAt.y, xpAt.z,
                        station == RecipeType.BLASTING ? PortAVaultPackets.FurnaceSound.BLAST_FURNACE
                                : station == RecipeType.SMOKING ? PortAVaultPackets.FurnaceSound.SMOKER : PortAVaultPackets.FurnaceSound.FURNACE));
            }
            burn = Math.max(0, burn - STEP);
            if (canCook) {
                progress += STEP;
                if (progress >= cook.time()) {
                    progress = 0;
                    items.get(VaultProcessingData.INPUT).shrink(1);
                    if (auto) {
                        store(storage, cook.result());
                        award(level, xpAt, cook.xp());
                    } else {
                        final ItemStack output = items.get(VaultProcessingData.OUTPUT);
                        items.set(VaultProcessingData.OUTPUT, output.isEmpty() ? cook.result().copy() : output.copyWithCount(output.getCount() + cook.result().getCount()));
                        xp += cook.xp();
                    }
                    slotsChanged = true;
                }
            }
        } else {
            progress = Math.max(0, progress - 2 * STEP);
        }
        if (cook == null) {
            progress = 0;
        }
        final int cookTotal = cook == null ? 0 : cook.time();
        VaultProcessingData next = data.withProgress(progress, cookTotal, burn, burnTotal, xp);
        if (slotsChanged) {
            next = next.withSlots(ItemContainerContents.fromItems(items), keptSources(data, items));
        }
        if (!next.equals(data)) {
            access.setUpgrades(upgrades.with(slot, VaultProcessingUpgradeItem.withData(upgrades.items().get(slot), next)));
            access.vaultChanged();
        } else if (storage.version() != storageBefore) {
            access.vaultChanged();
        }
    }

    private static List<VaultSlotSource> keptSources(final VaultProcessingData data, final List<ItemStack> items) {
        final NonNullList<ItemStack> before = NonNullList.withSize(VaultProcessingData.SLOTS, ItemStack.EMPTY);
        data.slots().copyInto(before);
        return data.sources().stream().filter(source -> source.slot() < items.size()
                && ItemStack.isSameItemSameComponents(items.get(source.slot()), before.get(source.slot()))
                && items.get(source.slot()).getCount() >= source.count()).toList();
    }

    private static boolean refillFuel(final VaultStorage storage, final List<ItemStack> items, final ItemStack used) {
        final ItemStack current = items.get(VaultProcessingData.FUEL);
        if (!current.isEmpty()) {
            if (isFuel(current) || storage.insert(current, current.getCount(), true) < current.getCount()) {
                return false;
            }
            store(storage, current);
            items.set(VaultProcessingData.FUEL, ItemStack.EMPTY);
        }
        ItemStack taken = used.isEmpty() ? ItemStack.EMPTY : storage.extract(used, used.getMaxStackSize(), false);
        if (taken.isEmpty()) {
            for (final VaultContents.Entry entry : storage.toContents().entries()) {
                if (isFuel(entry.item())) {
                    taken = storage.extract(entry.item(), entry.item().getMaxStackSize(), false);
                    break;
                }
            }
        }
        items.set(VaultProcessingData.FUEL, taken);
        return true;
    }

    private static int store(final VaultStorage storage, final ItemStack stack) {
        storing = true;
        try {
            return storage.insert(stack, stack.getCount(), false);
        } finally {
            storing = false;
        }
    }

    private static ItemStack pull(final Level level, final VaultStorage storage, final VaultProcessingData data) {
        final List<ItemStack> filters = data.filters().nonEmptyStream().toList();
        for (final VaultContents.Entry entry : storage.toContents().entries()) {
            final ItemStack item = entry.item();
            if (matches(level, filters, item) && find(level, item.copyWithCount(1)) != null) {
                return storage.extract(item, item.getMaxStackSize(), false);
            }
        }
        return ItemStack.EMPTY;
    }

    private static boolean matches(final Level level, final List<ItemStack> filters, final ItemStack item) {
        if (filters.isEmpty()) {
            return true;
        }
        for (final ItemStack filter : filters) {
            if (FilterItemStack.of(filter).test(level, item)) {
                return true;
            }
        }
        return false;
    }

    private static boolean fits(final VaultStorage storage, final ItemStack output, final Cook cook, final boolean auto) {
        if (auto) {
            return storage.insert(cook.result(), cook.result().getCount(), true) >= cook.result().getCount();
        }
        return output.isEmpty() || ItemStack.isSameItemSameComponents(output, cook.result())
                && output.getCount() + cook.result().getCount() <= output.getMaxStackSize();
    }

    public static void award(final ServerLevel level, final Vec3 at, final float xp) {
        int points = Mth.floor(xp);
        final float fraction = Mth.frac(xp);
        if (fraction > 0 && level.random.nextFloat() < fraction) {
            points++;
        }
        if (points > 0) {
            ExperienceOrb.award(level, at, points);
        }
    }
}
