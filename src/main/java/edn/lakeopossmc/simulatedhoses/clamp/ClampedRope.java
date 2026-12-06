package edn.lakeopossmc.simulatedhoses.clamp;

import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3dc;

import java.util.List;

// --- PINNED ROPES/HOSES/LINES --- //
public interface ClampedRope {

    record Joint(int segment, Vector3dc first, Vector3dc second, @Nullable ServerSubLevel subLevel, boolean held) {
    }

    // * Gives the joints for a rope with this many points, read whenever the rope is built in physics
    interface Source {
        List<Joint> clampJoints(int pointCount);
    }

    void simulatedhoses$setClampSource(@Nullable Source source);

    @Nullable
    Source simulatedhoses$getClampSource();

    static boolean[] clampedPoints(final Object rope, final int pointCount) {
        final boolean[] clamped = new boolean[pointCount];
        if (rope instanceof final ClampedRope clampedRope && clampedRope.simulatedhoses$getClampSource() != null) {
            for (final Joint joint : clampedRope.simulatedhoses$getClampSource().clampJoints(pointCount)) {
                clamped[joint.segment()] = true;
                clamped[joint.segment() + 1] = true;
            }
        }
        return clamped;
    }

    // * Whether a clamp couldn't be held the last time the rope was built
    boolean simulatedhoses$isMissingClamps();
}
