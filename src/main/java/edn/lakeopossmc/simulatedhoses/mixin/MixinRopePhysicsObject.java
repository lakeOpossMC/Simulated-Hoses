package edn.lakeopossmc.simulatedhoses.mixin;

import dev.ryanhcode.sable.api.physics.PhysicsPipeline;
import dev.ryanhcode.sable.api.physics.object.rope.RopeHandle;
import dev.ryanhcode.sable.api.physics.object.rope.RopePhysicsObject;
import edn.lakeopossmc.simulatedhoses.clamp.ClampedRope;
import edn.lakeopossmc.simulatedhoses.clamp.SplitRopeHandle;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.List;

// --- CLAMPED ROPES --- //
@Mixin(value = RopePhysicsObject.class, remap = false)
public abstract class MixinRopePhysicsObject implements ClampedRope {

    @Unique
    @Nullable
    private ClampedRope.Source simulatedhoses$clampSource;

    @Unique
    private boolean simulatedhoses$missingClamps;

    @Override
    public void simulatedhoses$setClampSource(@Nullable final ClampedRope.Source source) {
        this.simulatedhoses$clampSource = source;
    }

    @Override
    @Nullable
    public ClampedRope.Source simulatedhoses$getClampSource() {
        return this.simulatedhoses$clampSource;
    }

    @Override
    public boolean simulatedhoses$isMissingClamps() {
        return this.simulatedhoses$missingClamps;
    }

    @Redirect(method = "onAddition", at = @At(value = "INVOKE",
            target = "Ldev/ryanhcode/sable/api/physics/PhysicsPipeline;addRope(Ldev/ryanhcode/sable/api/physics/object/rope/RopePhysicsObject;)Ldev/ryanhcode/sable/api/physics/object/rope/RopeHandle;"))
    private RopeHandle simulatedhoses$addClampedRope(final PhysicsPipeline pipeline, final RopePhysicsObject rope) {
        this.simulatedhoses$missingClamps = false;
        final ClampedRope.Source source = this.simulatedhoses$clampSource;
        if (source == null) {
            return pipeline.addRope(rope);
        }
        final List<ClampedRope.Joint> joints = source.clampJoints(rope.getPoints().size());
        if (joints.isEmpty()) {
            return pipeline.addRope(rope);
        }
        final SplitRopeHandle handle = SplitRopeHandle.create(pipeline, rope, joints);
        this.simulatedhoses$missingClamps = handle.isMissingClamps();
        return handle;
    }
}
