package edn.lakeopossmc.simulatedhoses.compat.jei;

import edn.lakeopossmc.simulatedhoses.SimulatedHosesMod;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import com.simibubi.create.content.kinetics.saw.CuttingRecipe;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.recipe.RecipeType;
import edn.lakeopossmc.simulatedhoses.port_a_vault.client.PortAVaultScreen;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeHolder;

// --- JEI: ONLY LOADED WHEN JEI IS INSTALLED --- //
@JeiPlugin
public final class HoseJeiPlugin implements IModPlugin {
    @Override
    public ResourceLocation getPluginUid() {
        return SimulatedHosesMod.asResource("jei");
    }

    @Override
    public void onRuntimeAvailable(final IJeiRuntime runtime) {
        VaultRecipeAreas.runtime = runtime;
    }

    @Override
    public void onRuntimeUnavailable() {
        VaultRecipeAreas.runtime = null;
    }

    @Override
    public void registerRecipes(final IRecipeRegistration registration) {
        if (Minecraft.getInstance().level != null) {
            registration.addRecipes(RecipeTypes.CRAFTING, HoseSpecialRecipes.all(Minecraft.getInstance().level.getRecipeManager()));
        }
    }

    @Override
    public void registerGuiHandlers(final IGuiHandlerRegistration registration) {
        registration.addGuiContainerHandler(PortAVaultScreen.class, new VaultRecipeAreas());
    }

    @Override
    public void registerRecipeTransferHandlers(final IRecipeTransferRegistration registration) {
        registration.addRecipeTransferHandler(new VaultCraftingTransfer(registration.getTransferHelper()), RecipeTypes.CRAFTING);
        registration.addRecipeTransferHandler(new VaultCuttingTransfer<>(registration.getTransferHelper(), RecipeTypes.STONECUTTING), RecipeTypes.STONECUTTING);
        final RecipeType<RecipeHolder<CuttingRecipe>> sawing =
                RecipeType.createRecipeHolderType(ResourceLocation.fromNamespaceAndPath("create", "sawing"));
        registration.addRecipeTransferHandler(new VaultCuttingTransfer<>(registration.getTransferHelper(), sawing), sawing);
    }
}
