package edn.lakeopossmc.simulatedhoses.mixin;

import dev.simulated_team.simulated.content.blocks.rope.RopeStrandHolderBehavior;
import edn.lakeopossmc.simulatedhoses.hose.HoseHolderBehavior;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

// --- NO ROPE CRUMBS FROM BREAKING HOSES --- //
@Mixin(value = RopeStrandHolderBehavior.class, remap = false)
public abstract class MixinRopeBreakParticles {

    @Redirect(method = "destroyRope", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;sendParticles(Lnet/minecraft/core/particles/ParticleOptions;DDDIDDDD)I"))
    private int simulatedhoses$hoseBreakParticles(final ServerLevel level, final ParticleOptions particle, final double x, final double y, final double z,
                                                  final int count, final double xOffset, final double yOffset, final double zOffset, final double speed) {
        if ((Object) this instanceof HoseHolderBehavior) {
            return 0;
        }
        return level.sendParticles(particle, x, y, z, count, xOffset, yOffset, zOffset, speed);
    }
}
