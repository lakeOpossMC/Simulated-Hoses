package edn.lakeopossmc.simulatedhoses.port_a_vault;

import edn.lakeopossmc.simulatedhoses.HoseItems;
import edn.lakeopossmc.simulatedhoses.HoseRecipes;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

// --- PORT-A-VAULT + DYE --- //
public class PortAVaultDyeingRecipe extends CustomRecipe {

    public PortAVaultDyeingRecipe(final CraftingBookCategory category) {
        super(category);
    }

    @Override
    public boolean matches(final CraftingInput input, final Level level) {
        final ItemStack[] parts = this.parts(input);
        if (parts == null) {
            return false;
        }
        final VaultDye color = VaultDye.of(((DyeItem) parts[1].getItem()).getDyeColor());
        return color != null && color != PortAVaultItem.color(parts[0]);
    }

    @Override
    public ItemStack assemble(final CraftingInput input, final HolderLookup.Provider registries) {
        final ItemStack[] parts = this.parts(input);
        final VaultDye color = parts == null ? null : VaultDye.of(((DyeItem) parts[1].getItem()).getDyeColor());
        return color == null ? ItemStack.EMPTY : PortAVaultItem.withColor(parts[0].copyWithCount(1), color);
    }

    private ItemStack[] parts(final CraftingInput input) {
        ItemStack vault = null;
        ItemStack dye = null;
        for (int i = 0; i < input.size(); i++) {
            final ItemStack stack = input.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            if (stack.is(HoseItems.PORT_A_VAULT.get()) && vault == null) {
                vault = stack;
            } else if (stack.getItem() instanceof DyeItem && dye == null) {
                dye = stack;
            } else {
                return null;
            }
        }
        return vault != null && dye != null ? new ItemStack[]{vault, dye} : null;
    }

    @Override
    public boolean canCraftInDimensions(final int width, final int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return HoseRecipes.PORT_A_VAULT_DYEING.get();
    }
}
