package edn.lakeopossmc.simulatedhoses.port_a_vault;

import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.content.kinetics.saw.CuttingRecipe;
import com.simibubi.create.content.processing.recipe.ProcessingOutput;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.StonecutterRecipe;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

// --- GET CUTTING RECIPES --- //
public final class VaultCutting {
    private static final ResourceLocation WOODCUTTING = ResourceLocation.fromNamespaceAndPath("druidcraft", "woodcutting");

    private VaultCutting() {
    }

    public record Option(ResourceLocation id, ItemStack result, List<ProcessingOutput> extras) {
    }

    public static List<Option> options(final Level level, final ItemStack input) {
        if (input.isEmpty()) {
            return List.of();
        }
        final RecipeManager recipes = level.getRecipeManager();
        final RegistryAccess registries = level.registryAccess();
        final SingleRecipeInput single = new SingleRecipeInput(input.copyWithCount(1));
        final List<Option> found = new ArrayList<>();
        for (final RecipeHolder<StonecutterRecipe> holder : recipes.getRecipesFor(RecipeType.STONECUTTING, single, level)) {
            add(found, new Option(holder.id(), holder.value().assemble(single, registries), List.of()));
        }
        final RecipeType<CuttingRecipe> sawing = AllRecipeTypes.CUTTING.getType();
        for (final RecipeHolder<CuttingRecipe> holder : recipes.getAllRecipesFor(sawing)) {
            final CuttingRecipe recipe = holder.value();
            final List<ProcessingOutput> outputs = recipe.getRollableResults();
            if (recipe.getIngredients().isEmpty() || outputs.isEmpty() || !recipe.getIngredients().get(0).test(input)) {
                continue;
            }
            add(found, new Option(holder.id(), outputs.get(0).getStack().copy(), List.copyOf(outputs.subList(1, outputs.size()))));
        }
        final RecipeType<?> woodcutting = BuiltInRegistries.RECIPE_TYPE.get(WOODCUTTING);
        if (woodcutting != null) {
            for (final RecipeHolder<?> holder : all(recipes, woodcutting)) {
                final Recipe<?> recipe = holder.value();
                if (!recipe.getIngredients().isEmpty() && recipe.getIngredients().get(0).test(input)) {
                    add(found, new Option(holder.id(), recipe.getResultItem(registries).copy(), List.of()));
                }
            }
        }
        found.sort(Comparator.comparing((Option option) -> option.result().getDescriptionId()).thenComparing(option -> option.id().toString()));
        return found;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static List<RecipeHolder<?>> all(final RecipeManager recipes, final RecipeType<?> type) {
        return (List) recipes.getAllRecipesFor((RecipeType) type);
    }

    private static void add(final List<Option> found, final Option option) {
        if (option.result().isEmpty()) {
            return;
        }
        for (final Option other : found) {
            if (ItemStack.matches(other.result(), option.result()) && other.extras().isEmpty() && option.extras().isEmpty()) {
                return;
            }
        }
        found.add(option);
    }

    @Nullable
    public static Option find(final Level level, final ItemStack input, final ResourceLocation id) {
        for (final Option option : options(level, input)) {
            if (option.id().equals(id)) {
                return option;
            }
        }
        return null;
    }

    public static List<ItemStack> rollExtras(final Option option, final RandomSource random) {
        final List<ItemStack> rolled = new ArrayList<>();
        for (final ProcessingOutput output : option.extras()) {
            final ItemStack stack = output.rollOutput(random);
            if (!stack.isEmpty()) {
                rolled.add(stack);
            }
        }
        return rolled;
    }
}
