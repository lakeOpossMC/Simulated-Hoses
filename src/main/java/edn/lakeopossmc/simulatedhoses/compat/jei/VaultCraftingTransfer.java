package edn.lakeopossmc.simulatedhoses.compat.jei;

import edn.lakeopossmc.simulatedhoses.HoseMenuTypes;
import edn.lakeopossmc.simulatedhoses.port_a_vault.client.PortAVaultScreen;
import edn.lakeopossmc.simulatedhoses.port_a_vault.PortAVaultMenu;
import edn.lakeopossmc.simulatedhoses.port_a_vault.PortAVaultPackets;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultContents;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// --- JEI'S "+" BUTTON --- //
public final class VaultCraftingTransfer implements IRecipeTransferHandler<PortAVaultMenu, RecipeHolder<CraftingRecipe>> {
    private static final int GRID = 9;
    private final IRecipeTransferHandlerHelper helper;

    public VaultCraftingTransfer(final IRecipeTransferHandlerHelper helper) {
        this.helper = helper;
    }

    @Override
    public Class<? extends PortAVaultMenu> getContainerClass() {
        return PortAVaultMenu.class;
    }

    @Override
    public Optional<MenuType<PortAVaultMenu>> getMenuType() {
        return Optional.of(HoseMenuTypes.PORT_A_VAULT.get());
    }

    @Override
    public RecipeType<RecipeHolder<CraftingRecipe>> getRecipeType() {
        return RecipeTypes.CRAFTING;
    }

    @Override
    @Nullable
    public IRecipeTransferError transferRecipe(final PortAVaultMenu menu, final RecipeHolder<CraftingRecipe> recipe, final IRecipeSlotsView slots,
                                               final Player player, final boolean maxTransfer, final boolean doTransfer) {
        if (menu.clientScreen() instanceof final PortAVaultScreen screen && screen.requesting()) {
            return VaultRequestTransfer.transfer(this.helper, screen, recipe, slots, maxTransfer, doTransfer);
        }
        if (!menu.craftingOn()) {
            return this.helper.createUserErrorWithTooltip(Component.translatable("simulatedhoses.gui.port_a_vault.crafting_needed"));
        }
        final List<IRecipeSlotView> missing = this.missing(menu, player, slots.getSlotViews(RecipeIngredientRole.INPUT));
        if (!missing.isEmpty()) {
            return this.helper.createUserErrorForMissingSlots(Component.translatable("jei.tooltip.error.recipe.transfer.missing"), missing);
        }
        if (doTransfer) {
            final List<Ingredient> ingredients = new ArrayList<>(GRID);
            for (int i = 0; i < GRID; i++) {
                ingredients.add(Ingredient.EMPTY);
            }
            for (final Map.Entry<Integer, Ingredient> entry : this.helper.getGuiSlotIndexToIngredientMap(recipe).entrySet()) {
                if (entry.getKey() >= 0 && entry.getKey() < GRID) {
                    ingredients.set(entry.getKey(), entry.getValue());
                }
            }
            PacketDistributor.sendToServer(new PortAVaultPackets.FillCrafting(menu.containerId, ingredients, maxTransfer));
            if (Minecraft.getInstance().screen instanceof final PortAVaultScreen screen) {
                screen.openCraftingTab();
            }
        }
        return null;
    }

    private List<IRecipeSlotView> missing(final PortAVaultMenu menu, final Player player, final List<IRecipeSlotView> inputs) {
        final List<ItemStack> pool = new ArrayList<>();
        player.getInventory().items.forEach(stack -> pool.add(stack.copy()));
        for (int i = PortAVaultMenu.CRAFTING_GRID_SLOT; i < PortAVaultMenu.CRAFTING_RESULT_SLOT; i++) {
            pool.add(menu.getSlot(i).getItem().copy());
        }
        for (final VaultContents.Entry entry : menu.contents().entries()) {
            pool.add(entry.item().copyWithCount(entry.count()));
            final ItemContainerContents container = entry.item().get(DataComponents.CONTAINER);
            if (container != null) {
                container.nonEmptyItemsCopy().forEach(pool::add);
            }
            final BundleContents bundle = entry.item().get(DataComponents.BUNDLE_CONTENTS);
            if (bundle != null) {
                bundle.itemsCopy().forEach(pool::add);
            }
        }
        final List<IRecipeSlotView> missing = new ArrayList<>();
        for (final IRecipeSlotView input : inputs) {
            if (input.isEmpty()) {
                continue;
            }
            final List<ItemStack> options = input.getItemStacks().toList();
            final Optional<ItemStack> found = pool.stream().filter(stack -> !stack.isEmpty()
                    && options.stream().anyMatch(option -> ItemStack.isSameItem(option, stack))).findFirst();
            if (found.isPresent()) {
                found.get().shrink(1);
            } else {
                missing.add(input);
            }
        }
        return missing;
    }
}
