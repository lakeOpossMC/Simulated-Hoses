package edn.lakeopossmc.simulatedhoses.compat.jei;

import edn.lakeopossmc.simulatedhoses.port_a_vault.client.PortAVaultScreen;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.gui.handlers.IGuiClickableArea;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.runtime.IClickableIngredient;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.world.item.ItemStack;

import java.util.Collection;
import java.util.Optional;

// --- "SHOW RECIPES" ARROW --- //
public final class VaultRecipeAreas implements IGuiContainerHandler<PortAVaultScreen> {
    static IJeiRuntime runtime;

    @Override
    public Optional<IClickableIngredient<?>> getClickableIngredientUnderMouse(final PortAVaultScreen screen, final double mouseX, final double mouseY) {
        final ItemStack stack = screen.hoveredIngredient(mouseX, mouseY);
        if (stack == null || stack.isEmpty() || runtime == null) {
            return Optional.empty();
        }
        return runtime.getIngredientManager().createClickableIngredient(stack.copyWithCount(1),
                new Rect2i((int) mouseX - 8, (int) mouseY - 8, 16, 16), true).map(ingredient -> ingredient);
    }

    @Override
    public Collection<IGuiClickableArea> getGuiClickableAreas(final PortAVaultScreen screen, final double guiMouseX, final double guiMouseY) {
        return screen.recipeClicks().stream()
                .map(click -> IGuiClickableArea.createBasic(click.x(), click.y(), click.width(), click.height(), types(click.area())))
                .toList();
    }

    private static RecipeType<?>[] types(final PortAVaultScreen.RecipeArea area) {
        return switch (area) {
            case CRAFTING -> new RecipeType<?>[]{RecipeTypes.CRAFTING};
            case PROCESSING -> new RecipeType<?>[]{RecipeTypes.SMELTING, RecipeTypes.SMOKING, RecipeTypes.BLASTING, RecipeTypes.FUELING};
            case ANVIL -> new RecipeType<?>[]{RecipeTypes.ANVIL};
            case SMITHING -> new RecipeType<?>[]{RecipeTypes.SMITHING};
        };
    }
}
