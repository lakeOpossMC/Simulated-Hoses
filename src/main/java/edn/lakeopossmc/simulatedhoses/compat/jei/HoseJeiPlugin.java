package edn.lakeopossmc.simulatedhoses.compat.jei;

import edn.lakeopossmc.simulatedhoses.HoseItems;
import edn.lakeopossmc.simulatedhoses.SimulatedHosesMod;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import com.simibubi.create.content.kinetics.saw.CuttingRecipe;
import com.simibubi.create.infrastructure.config.AllConfigs;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.recipe.RecipeType;
import edn.lakeopossmc.simulatedhoses.port_a_vault.client.PortAVaultScreen;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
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

    // * Each upgrade is a station
    @Override
    public void registerRecipeCatalysts(final IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(HoseItems.PORT_A_VAULT_CRAFTING_UPGRADE.get(), RecipeTypes.CRAFTING);
        registration.addRecipeCatalyst(HoseItems.PORT_A_VAULT_CUTTING_UPGRADE.get(), RecipeTypes.STONECUTTING, create("sawing"));
        registration.addRecipeCatalyst(HoseItems.PORT_A_VAULT_COMPACTING_UPGRADE.get(), create("packing"));
        if (AllConfigs.server().recipes.allowShapedSquareInPress.get()) {
            registration.addRecipeCatalyst(HoseItems.PORT_A_VAULT_COMPACTING_UPGRADE.get(), create("automatic_packing"));
        }
        registration.addRecipeCatalyst(HoseItems.PORT_A_VAULT_PROCESSING_UPGRADE.get(), RecipeTypes.BLASTING, RecipeTypes.SMOKING, RecipeTypes.SMELTING);
        registration.addRecipeCatalyst(HoseItems.PORT_A_VAULT_SMITHING_UPGRADE.get(), RecipeTypes.SMITHING, RecipeTypes.ANVIL);
    }

    private static RecipeType<?> create(final String path) {
        return RecipeType.createRecipeHolderType(ResourceLocation.fromNamespaceAndPath("create", path));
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
