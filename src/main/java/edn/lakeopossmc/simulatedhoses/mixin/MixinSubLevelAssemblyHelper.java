package edn.lakeopossmc.simulatedhoses.mixin;

import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import edn.lakeopossmc.simulatedhoses.clamp.ClampMoves;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// --- CLAMPS SEE SHIP MOVES --- //
@Mixin(value = SubLevelAssemblyHelper.class, remap = false)
public abstract class MixinSubLevelAssemblyHelper {

    @Inject(method = "moveBlocks", at = @At("HEAD"), require = 0)
    private static void simulatedhoses$moveClamps(final ServerLevel level, final SubLevelAssemblyHelper.AssemblyTransform transform,
                                                 final Iterable<BlockPos> blocks, final CallbackInfo ci) {
        ClampMoves.beforeMove(level, transform, blocks);
    }
}
