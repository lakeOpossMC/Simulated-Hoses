package edn.lakeopossmc.simulatedhoses.clamp;

import dev.ryanhcode.sable.api.physics.PhysicsPipeline;
import dev.ryanhcode.sable.api.physics.object.rope.RopeHandle;
import dev.ryanhcode.sable.api.physics.object.rope.RopePhysicsObject;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.simulated_team.simulated.content.blocks.rope.strand.server.ServerRopeStrand;
import org.joml.Vector3d;
import org.joml.Vector3dc;

import java.util.ArrayList;
import java.util.List;

// --- ONE HOSE, SEVERAL ROPES --- //
public final class SplitRopeHandle implements RopeHandle {
    private final PhysicsPipeline pipeline;
    private final double radius;
    private final List<RopeHandle> pieces;
    private final List<ClampedRope.Joint> joints;
    private final List<Integer> sizes;
    private final boolean missingClamps;
    private Vector3dc endLocation;
    private ServerSubLevel endSubLevel;

    private SplitRopeHandle(final PhysicsPipeline pipeline, final double radius, final List<RopeHandle> pieces, final List<ClampedRope.Joint> joints,
                            final List<Integer> sizes, final boolean missingClamps) {
        this.pipeline = pipeline;
        this.radius = radius;
        this.pieces = pieces;
        this.joints = joints;
        this.sizes = sizes;
        this.missingClamps = missingClamps;
    }

    public static SplitRopeHandle create(final PhysicsPipeline pipeline, final RopePhysicsObject rope, final List<ClampedRope.Joint> joints) {
        final List<Vector3d> points = rope.getPoints();
        final List<RopeHandle> pieces = new ArrayList<>(joints.size() + 1);
        final List<Integer> sizes = new ArrayList<>(joints.size() + 1);
        boolean missing = false;

        int start = 0;
        for (int i = 0; i <= joints.size(); i++) {
            final int end = i < joints.size() ? joints.get(i).segment() : points.size() - 1;
            final List<Vector3d> piece = new ArrayList<>(end - start + 1);
            for (int p = start; p <= end; p++) {
                piece.add(new Vector3d(points.get(p)));
            }
            final RopeHandle handle = pipeline.addRope(new RopePhysicsObject(piece, rope.getCollisionRadius()));
            if (i > 0) {
                handle.setFirstSegmentLength(ServerRopeStrand.SEGMENT_LENGTH + spare(joints.get(i - 1)));
            }
            pieces.add(handle);
            sizes.add(piece.size());
            start = end + 1;
        }

        for (int i = 0; i < joints.size(); i++) {
            final ClampedRope.Joint joint = joints.get(i);
            if (!joint.held()) {
                missing = true;
                continue;
            }
            hold(pieces.get(i), pieces.get(i + 1), joint);
        }
        return new SplitRopeHandle(pipeline, rope.getCollisionRadius(), pieces, new ArrayList<>(joints), sizes, missing);
    }

    private static double spare(final ClampedRope.Joint joint) {
        return Math.max(0.0, ServerRopeStrand.SEGMENT_LENGTH - joint.first().distance(joint.second()));
    }

    private static void hold(final RopeHandle before, final RopeHandle after, final ClampedRope.Joint joint) {
        if (joint.held()) {
            before.setAttachment(AttachmentPoint.END, joint.first(), joint.subLevel());
            after.setAttachment(AttachmentPoint.START, joint.second(), joint.subLevel());
        }
    }

    public boolean isMissingClamps() {
        return this.missingClamps;
    }

    @Override
    public void readPose(final List<Vector3d> dest) {
        int offset = 0;
        for (int i = 0; i < this.pieces.size(); i++) {
            this.pieces.get(i).readPose(dest.subList(offset, offset + this.sizes.get(i)));
            offset += this.sizes.get(i);
        }
    }

    @Override
    public void remove() {
        for (final RopeHandle piece : this.pieces) {
            piece.remove();
        }
    }

    @Override
    public void setFirstSegmentLength(final double length) {
        this.pieces.getFirst().setFirstSegmentLength(length);
    }

    @Override
    public void removeFirstPoint() {
        if (this.sizes.getFirst() <= 2 && this.pieces.size() > 1) {
            this.mergeFirst();
            return;
        }
        this.pieces.getFirst().removeFirstPoint();
        this.sizes.set(0, this.sizes.getFirst() - 1);
    }

    private void mergeFirst() {
        final int size = this.sizes.get(0) + this.sizes.get(1);
        final List<Vector3d> points = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            points.add(new Vector3d());
        }
        this.pieces.get(0).readPose(points.subList(0, this.sizes.get(0)));
        this.pieces.get(1).readPose(points.subList(this.sizes.get(0), size));
        points.removeFirst();

        this.pieces.removeFirst().remove();
        this.pieces.removeFirst().remove();
        this.joints.removeFirst();
        this.sizes.removeFirst();
        this.sizes.set(0, points.size());

        final RopeHandle merged = this.pipeline.addRope(new RopePhysicsObject(points, this.radius));
        merged.setFirstSegmentLength(ServerRopeStrand.SEGMENT_LENGTH);
        this.pieces.addFirst(merged);
        if (!this.joints.isEmpty()) {
            hold(merged, this.pieces.get(1), this.joints.getFirst());
        } else if (this.endLocation != null) {
            merged.setAttachment(AttachmentPoint.END, this.endLocation, this.endSubLevel);
        }
    }

    @Override
    public void addPoint(final Vector3dc position) {
        this.pieces.getFirst().addPoint(position);
        this.sizes.set(0, this.sizes.getFirst() + 1);
    }

    @Override
    public void setAttachment(final AttachmentPoint attachmentPoint, final Vector3dc location, final ServerSubLevel subLevel) {
        if (attachmentPoint == AttachmentPoint.END) {
            this.endLocation = new Vector3d(location);
            this.endSubLevel = subLevel;
        }
        (attachmentPoint == AttachmentPoint.START ? this.pieces.getFirst() : this.pieces.getLast()).setAttachment(attachmentPoint, location, subLevel);
    }

    @Override
    public void wakeUp() {
        for (final RopeHandle piece : this.pieces) {
            piece.wakeUp();
        }
    }
}
