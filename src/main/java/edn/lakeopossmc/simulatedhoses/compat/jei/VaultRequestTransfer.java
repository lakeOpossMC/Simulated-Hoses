package edn.lakeopossmc.simulatedhoses.compat.jei;

import com.simibubi.create.content.logistics.BigItemStack;
import com.simibubi.create.content.logistics.stockTicker.CraftableBigItemStack;
import edn.lakeopossmc.simulatedhoses.port_a_vault.client.PortAVaultScreen;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

// --- JEI'S MOVE-ITEMS BUTTON --- //
public final class VaultRequestTransfer {
    private VaultRequestTransfer() {
    }

    @Nullable
    public static IRecipeTransferError transfer(final IRecipeTransferHandlerHelper helper, final PortAVaultScreen screen, final RecipeHolder<? extends Recipe<?>> recipe,
                                                final IRecipeSlotsView slots, final boolean maxTransfer, final boolean doTransfer) {
        if (recipe.value().getIngredients().size() > 9) {
            return helper.createInternalError();
        }
        for (final CraftableBigItemStack cbis : screen.requestCrafts().recipes) {
            if (cbis.recipe == recipe.value()) {
                return helper.createUserErrorWithTooltip(Component.translatable("create.gui.stock_keeper.already_ordering_recipe"));
            }
        }
        if (screen.requestSlotsFree() <= 0) {
            return helper.createUserErrorWithTooltip(Component.translatable("create.gui.stock_keeper.slots_full"));
        }
        final List<BigItemStack> available = screen.requestAvailable();
        final Map<BigItemStack, Integer> perCraft = new IdentityHashMap<>();
        final List<IRecipeSlotView> missing = new ArrayList<>();
        for (final IRecipeSlotView slot : slots.getSlotViews(RecipeIngredientRole.INPUT)) {
            if (slot.isEmpty()) {
                continue;
            }
            final List<ItemStack> options = slot.getItemStacks().toList();
            BigItemStack best = null;
            for (final BigItemStack stack : available) {
                if (stack.count > 0 && (best == null || stack.count > best.count)
                        && options.stream().anyMatch(option -> ItemStack.isSameItemSameComponents(option, stack.stack))) {
                    best = stack;
                }
            }
            if (best == null) {
                missing.add(slot);
                continue;
            }
            best.count--;
            perCraft.merge(best, 1, Integer::sum);
        }
        if (!missing.isEmpty()) {
            return helper.createUserErrorForMissingSlots(Component.translatable("create.gui.stock_keeper.not_in_stock"), missing);
        }
        if (perCraft.isEmpty()) {
            return helper.createInternalError();
        }
        final long added = perCraft.keySet().stream().filter(stack -> !screen.isOrdering(stack.stack)).count();
        if (added > screen.requestSlotsFree()) {
            return helper.createUserErrorWithTooltip(Component.translatable("create.gui.stock_keeper.slots_full"));
        }
        if (!doTransfer) {
            return null;
        }
        final ItemStack result = recipe.value().getResultItem(Minecraft.getInstance().level.registryAccess());
        if (result.isEmpty()) {
            return helper.createUserErrorWithTooltip(Component.translatable("create.gui.stock_keeper.recipe_result_empty"));
        }
        final CraftableBigItemStack cbis = new CraftableBigItemStack(result, recipe.value());
        screen.requestCrafts().recipes.add(cbis);
        screen.clearSearch();
        screen.requestCraftable(cbis, maxTransfer ? cbis.stack.getMaxStackSize() : 1);
        return null;
    }
}
