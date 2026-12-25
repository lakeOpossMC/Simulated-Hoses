package edn.lakeopossmc.simulatedhoses;

import edn.lakeopossmc.simulatedhoses.backtank.FluidBacktankDyeingRecipe;
import edn.lakeopossmc.simulatedhoses.clamp.ClampDyeingRecipe;
import edn.lakeopossmc.simulatedhoses.port_a_vault.PortAVaultDyeingRecipe;
import edn.lakeopossmc.simulatedhoses.backtank.FluidBacktankRecipe;
import edn.lakeopossmc.simulatedhoses.backtank.FluidKeepingSmithingRecipe;
import edn.lakeopossmc.simulatedhoses.items.SuperSoakerDyeingRecipe;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

// --- REGISTERS RECIPE TYPES --- //
public final class HoseRecipes {
    public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, SimulatedHosesMod.MOD_ID);

    public static final DeferredHolder<RecipeSerializer<?>, SimpleCraftingRecipeSerializer<FluidBacktankRecipe>> FLUID_BACKTANK =
            SERIALIZERS.register("fluid_backtank", () -> new SimpleCraftingRecipeSerializer<>(FluidBacktankRecipe::new));

    public static final DeferredHolder<RecipeSerializer<?>, FluidKeepingSmithingRecipe.Serializer> FLUID_KEEPING_SMITHING =
            SERIALIZERS.register("fluid_keeping_smithing", FluidKeepingSmithingRecipe.Serializer::new);

    public static final DeferredHolder<RecipeSerializer<?>, SimpleCraftingRecipeSerializer<SuperSoakerDyeingRecipe>> SUPER_SOAKER_DYEING =
            SERIALIZERS.register("super_soaker_dyeing", () -> new SimpleCraftingRecipeSerializer<>(SuperSoakerDyeingRecipe::new));

    public static final DeferredHolder<RecipeSerializer<?>, SimpleCraftingRecipeSerializer<FluidBacktankDyeingRecipe>> FLUID_BACKTANK_DYEING =
            SERIALIZERS.register("fluid_backtank_dyeing", () -> new SimpleCraftingRecipeSerializer<>(FluidBacktankDyeingRecipe::new));

    public static final DeferredHolder<RecipeSerializer<?>, SimpleCraftingRecipeSerializer<ClampDyeingRecipe>> CLAMP_DYEING =
            SERIALIZERS.register("clamp_dyeing", () -> new SimpleCraftingRecipeSerializer<>(ClampDyeingRecipe::new));

    public static final DeferredHolder<RecipeSerializer<?>, SimpleCraftingRecipeSerializer<PortAVaultDyeingRecipe>> PORT_A_VAULT_DYEING =
            SERIALIZERS.register("port_a_vault_dyeing", () -> new SimpleCraftingRecipeSerializer<>(PortAVaultDyeingRecipe::new));

    private HoseRecipes() {
    }

    public static void register(final IEventBus modEventBus) {
        SERIALIZERS.register(modEventBus);
    }
}
