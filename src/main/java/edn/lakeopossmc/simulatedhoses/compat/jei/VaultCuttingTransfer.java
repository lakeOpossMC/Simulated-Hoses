package edn.lakeopossmc.simulatedhoses.compat.jei;

import edn.lakeopossmc.simulatedhoses.HoseMenuTypes;
import edn.lakeopossmc.simulatedhoses.port_a_vault.client.PortAVaultScreen;
import edn.lakeopossmc.simulatedhoses.port_a_vault.PortAVaultMenu;
import edn.lakeopossmc.simulatedhoses.port_a_vault.PortAVaultPackets;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultContents;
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
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

// --- JEI'S "+" BUTTON --- //
public final class VaultCuttingTransfer<R extends Recipe<?>> implements IRecipeTransferHandler<PortAVaultMenu, RecipeHolder<R>> {
    private final IRecipeTransferHandlerHelper helper;
    private final RecipeType<RecipeHolder<R>> type;

    public VaultCuttingTransfer(final IRecipeTransferHandlerHelper helper, final RecipeType<RecipeHolder<R>> type) {
        this.helper = helper;
        this.type = type;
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
    public RecipeType<RecipeHolder<R>> getRecipeType() {
        return this.type;
    }

    @Override
    @Nullable
    public IRecipeTransferError transferRecipe(final PortAVaultMenu menu, final RecipeHolder<R> recipe, final IRecipeSlotsView slots,
                                               final Player player, final boolean maxTransfer, final boolean doTransfer) {
        if (!menu.cuttingOn()) {
            return this.helper.createUserErrorWithTooltip(Component.translatable("simulatedhoses.gui.port_a_vault.cutting_needed"));
        }
        final List<IRecipeSlotView> inputs = slots.getSlotViews(RecipeIngredientRole.INPUT).stream().filter(view -> !view.isEmpty()).toList();
        if (inputs.isEmpty()) {
            return this.helper.createInternalError();
        }
        if (!this.available(menu, player, inputs.get(0))) {
            return this.helper.createUserErrorForMissingSlots(Component.translatable("jei.tooltip.error.recipe.transfer.missing"), List.of(inputs.get(0)));
        }
        if (doTransfer) {
            PacketDistributor.sendToServer(new PortAVaultPackets.FillCutting(menu.containerId, recipe.id(), maxTransfer));
            if (Minecraft.getInstance().screen instanceof final PortAVaultScreen screen) {
                screen.openCuttingTab();
            }
        }
        return null;
    }

    private boolean available(final PortAVaultMenu menu, final Player player, final IRecipeSlotView input) {
        final List<ItemStack> pool = new ArrayList<>(player.getInventory().items);
        pool.add(menu.cuttingInput());
        for (final VaultContents.Entry entry : menu.contents().entries()) {
            pool.add(entry.item());
            final ItemContainerContents container = entry.item().get(DataComponents.CONTAINER);
            if (container != null) {
                container.nonEmptyItems().forEach(pool::add);
            }
            final BundleContents bundle = entry.item().get(DataComponents.BUNDLE_CONTENTS);
            if (bundle != null) {
                bundle.items().forEach(pool::add);
            }
        }
        final List<ItemStack> options = input.getItemStacks().toList();
        return pool.stream().anyMatch(stack -> !stack.isEmpty() && options.stream().anyMatch(option -> ItemStack.isSameItem(option, stack)));
    }
}
