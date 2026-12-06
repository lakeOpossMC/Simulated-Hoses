package edn.lakeopossmc.simulatedhoses.clamp;

import edn.lakeopossmc.simulatedhoses.HoseDataComponents;
import edn.lakeopossmc.simulatedhoses.HoseRecipes;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

// --- CLAMP + DYE --- //
public class ClampDyeingRecipe extends CustomRecipe {

    public ClampDyeingRecipe(final CraftingBookCategory category) {
        super(category);
    }

    @Override
    public boolean matches(final CraftingInput input, final Level level) {
        final ItemStack[] parts = this.parts(input);
        return parts != null && ClampColors.of(parts[0]) != ((DyeItem) parts[1].getItem()).getDyeColor();
    }

    @Override
    public ItemStack assemble(final CraftingInput input, final HolderLookup.Provider registries) {
        final ItemStack[] parts = this.parts(input);
        if (parts == null) {
            return ItemStack.EMPTY;
        }
        final ItemStack result = parts[0].copyWithCount(1);
        result.set(HoseDataComponents.CLAMP_COLOR.get(), ((DyeItem) parts[1].getItem()).getDyeColor());
        return result;
    }

    private ItemStack[] parts(final CraftingInput input) {
        ItemStack clamp = null;
        ItemStack dye = null;
        for (int i = 0; i < input.size(); i++) {
            final ItemStack stack = input.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            if (stack.getItem() instanceof ClampItem && clamp == null) {
                clamp = stack;
            } else if (stack.getItem() instanceof DyeItem && dye == null) {
                dye = stack;
            } else {
                return null;
            }
        }
        return clamp != null && dye != null ? new ItemStack[]{clamp, dye} : null;
    }

    @Override
    public boolean canCraftInDimensions(final int width, final int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return HoseRecipes.CLAMP_DYEING.get();
    }
}
