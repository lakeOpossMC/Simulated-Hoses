package edn.lakeopossmc.simulatedhoses.mixin;

import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultSmithing;
import net.minecraft.world.inventory.AnvilMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

// --- ANVIL IS NEVER "TOO EXPENSIVE" --- //
@Mixin(value = AnvilMenu.class, remap = false)
public abstract class MixinAnvilMenu {

    @ModifyConstant(method = "createResult", constant = @Constant(intValue = 40, ordinal = 2))
    private int simulatedhoses$noVaultCap(final int tooExpensive) {
        final AnvilMenu self = (AnvilMenu) (Object) this;
        return self instanceof VaultSmithing.Anvil && self.getSlot(AnvilMenu.INPUT_SLOT).getItem().getCount() <= 1 ? Integer.MAX_VALUE : tooExpensive;
    }
}
