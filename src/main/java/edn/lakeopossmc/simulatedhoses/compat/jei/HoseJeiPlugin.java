package edn.lakeopossmc.simulatedhoses.compat.jei;

import edn.lakeopossmc.simulatedhoses.SimulatedHosesMod;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import edn.lakeopossmc.simulatedhoses.port_a_vault.client.PortAVaultScreen;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.resources.ResourceLocation;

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
    public void registerGuiHandlers(final IGuiHandlerRegistration registration) {
        registration.addGuiContainerHandler(PortAVaultScreen.class, new VaultRecipeAreas());
    }

    @Override
    public void registerRecipeTransferHandlers(final IRecipeTransferRegistration registration) {
        registration.addRecipeTransferHandler(new VaultCraftingTransfer(registration.getTransferHelper()), RecipeTypes.CRAFTING);
    }
}
