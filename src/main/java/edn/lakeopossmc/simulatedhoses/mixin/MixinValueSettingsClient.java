package edn.lakeopossmc.simulatedhoses.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsClient;
import edn.lakeopossmc.simulatedhoses.client.ClampPlacementClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// --- KEEP THE CLAMP TIP VISIBLE WHILE SNEAKING --- //
@Mixin(ValueSettingsClient.class)
public abstract class MixinValueSettingsClient {

    @ModifyExpressionValue(
            method = "render",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/foundation/blockEntity/behaviour/ValueSettingsInputHandler;canInteract(Lnet/minecraft/world/entity/player/Player;)Z"
            ),
            remap = false,
            require = 0,
            expect = 0
    )
    private boolean simulatedhoses$keepClampTipWhileSneaking(final boolean original) {
        // * Spectators are left out before the flag is raised
        return original || ClampPlacementClient.isTipShowing();
    }
}
