package edn.lakeopossmc.simulatedhoses.compat.jei;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import edn.lakeopossmc.simulatedhoses.HoseDataComponents;
import edn.lakeopossmc.simulatedhoses.HoseItems;
import edn.lakeopossmc.simulatedhoses.SimulatedHosesMod;
import edn.lakeopossmc.simulatedhoses.backtank.FluidBacktankDyeingRecipe;
import edn.lakeopossmc.simulatedhoses.backtank.FluidBacktankRecipe;
import edn.lakeopossmc.simulatedhoses.backtank.FluidBacktanks;
import edn.lakeopossmc.simulatedhoses.clamp.ClampColors;
import edn.lakeopossmc.simulatedhoses.clamp.ClampDyeingRecipe;
import edn.lakeopossmc.simulatedhoses.items.SuperSoakerDyeingRecipe;
import edn.lakeopossmc.simulatedhoses.port_a_vault.PortAVaultDyeingRecipe;
import edn.lakeopossmc.simulatedhoses.port_a_vault.PortAVaultItem;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultDye;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapelessRecipe;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

// --- JEI CUSTOM CRAFTING RECIPES --- //
public final class HoseSpecialRecipes {
    private HoseSpecialRecipes() {
    }

    public static List<RecipeHolder<CraftingRecipe>> all(final RecipeManager recipes) {
        final List<RecipeHolder<CraftingRecipe>> found = new ArrayList<>();
        if (present(recipes, FluidBacktankRecipe.class)) {
            fluidBacktanks(found);
        }
        if (present(recipes, FluidBacktankDyeingRecipe.class)) {
            dyed(found, "fluid_backtank_dyeing", HoseItems.COPPER_FLUID_BACKTANK.get(), null, (stack, color) -> {
                stack.set(HoseDataComponents.BACKTANK_COLOR, color);
                return stack;
            });
        }
        if (present(recipes, SuperSoakerDyeingRecipe.class)) {
            dyed(found, "super_soaker_dyeing", HoseItems.SUPER_SOAKER.get(), null, (stack, color) -> {
                stack.set(HoseDataComponents.SOAKER_COLOR, color);
                return stack;
            });
        }
        if (present(recipes, ClampDyeingRecipe.class)) {
            for (final Item clamp : List.of(HoseItems.CLAMP.get(), HoseItems.LARGE_CLAMP.get())) {
                dyed(found, "clamp_dyeing", clamp, ClampColors.DEFAULT, (stack, color) -> {
                    stack.set(HoseDataComponents.CLAMP_COLOR.get(), color);
                    return stack;
                });
            }
        }
        if (present(recipes, PortAVaultDyeingRecipe.class)) {
            dyed(found, "port_a_vault_dyeing", HoseItems.PORT_A_VAULT.get(), null, (stack, color) -> {
                final VaultDye dye = VaultDye.of(color);
                return dye == null ? ItemStack.EMPTY : PortAVaultItem.withColor(stack, dye);
            });
        }
        return found;
    }

    private static boolean present(final RecipeManager recipes, final Class<?> type) {
        return recipes.getAllRecipesFor(RecipeType.CRAFTING).stream().anyMatch(holder -> type.isInstance(holder.value()));
    }

    private static void fluidBacktanks(final List<RecipeHolder<CraftingRecipe>> found) {
        final List<Item> bases = List.of(AllItems.COPPER_BACKTANK.get(), AllItems.NETHERITE_BACKTANK.get(), HoseItems.NETHERITE_FLUID_BACKTANK.get());
        for (final Item base : bases) {
            for (int tanks = 1; tanks <= 2; tanks++) {
                final Item result = FluidBacktanks.withMoreTanks(base, tanks);
                if (result == null) {
                    continue;
                }
                final NonNullList<Ingredient> ingredients = NonNullList.create();
                ingredients.add(Ingredient.of(base));
                for (int i = 0; i < tanks; i++) {
                    ingredients.add(Ingredient.of(AllBlocks.FLUID_TANK.asItem()));
                }
                found.add(holder("fluid_backtank/" + name(base) + "_" + tanks, new ItemStack(result), ingredients));
            }
        }
    }

    private interface Dyer {
        ItemStack dye(ItemStack stack, DyeColor color);
    }

    private static void dyed(final List<RecipeHolder<CraftingRecipe>> found, final String path, final Item item, final DyeColor skip, final Dyer dyer) {
        for (final DyeColor color : DyeColor.values()) {
            if (color == skip) {
                continue;
            }
            final ItemStack result = dyer.dye(new ItemStack(item), color);
            if (result.isEmpty()) {
                continue;
            }
            final NonNullList<Ingredient> ingredients = NonNullList.create();
            ingredients.add(Ingredient.of(item));
            ingredients.add(Ingredient.of(DyeItem.byColor(color)));
            found.add(holder(path + "/" + name(item) + "_" + color.getSerializedName().toLowerCase(Locale.ROOT), result, ingredients));
        }
    }

    private static RecipeHolder<CraftingRecipe> holder(final String path, final ItemStack result, final NonNullList<Ingredient> ingredients) {
        return new RecipeHolder<>(SimulatedHosesMod.asResource("jei/" + path), new ShapelessRecipe("", CraftingBookCategory.MISC, result, ingredients));
    }

    private static String name(final Item item) {
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).getPath();
    }
}
