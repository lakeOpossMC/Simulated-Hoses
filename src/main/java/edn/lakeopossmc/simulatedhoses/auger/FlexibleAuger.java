package edn.lakeopossmc.simulatedhoses.auger;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.physics.PhysicsPipeline;
import dev.ryanhcode.sable.api.physics.PhysicsPipelineBody;
import dev.ryanhcode.sable.api.physics.constraint.ConstraintJointAxis;
import dev.ryanhcode.sable.api.physics.constraint.GenericConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.GenericConstraintHandle;
import dev.ryanhcode.sable.api.physics.object.box.BoxPhysicsObject;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import dev.simulated_team.simulated.content.physics_staff.PhysicsStaffServerHandler;
import edn.lakeopossmc.simulatedhoses.blocks.FlexibleAugerConnectorBlockEntity;
import edn.lakeopossmc.simulatedhoses.blocks.FlexibleAugerPortBlockEntity;
import edn.lakeopossmc.simulatedhoses.blocks.MagneticAugerConnectorBlockEntity;
import edn.lakeopossmc.simulatedhoses.clamp.LargeClamp;
import edn.lakeopossmc.simulatedhoses.clamp.LargeClamps;
import edn.lakeopossmc.simulatedhoses.clamp.HoseClamp;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.joml.Quaterniondc;
import org.joml.Vector3d;
import org.joml.Vector3dc;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

// --- ONE FLEXIBLE AUGER --- //
// * Each rigid segment is its own Sable box body
// * Neighbouring segments are held by a knot joint
public final class FlexibleAuger {
    //#region // --- TUNING --- //
    private static final double SEGMENT_MASS = 0.4;
    private static final double KNOT_MAX_BEND = FlexibleAugerShape.FLAT_TOUCH_BEND;
    private static final double KNOT_MAX_TWIST = Math.toRadians(45.0);
    private static final double KNOT_MAX_STRETCH = FlexibleAugerShape.KNOT_MAX_STRETCH;
    private static final double KNOT_MAX_SQUASH = FlexibleAugerShape.KNOT_MAX_SQUASH;
    private static final double KNOT_BEND_STIFFNESS = 30.0;
    private static final double KNOT_BEND_DAMPING = 12.0;
    private static final double KNOT_TWIST_STIFFNESS = 6.0;
    private static final double KNOT_TWIST_DAMPING = 12.0;
    private static final double KNOT_STRETCH_STIFFNESS = 200.0;
    private static final double KNOT_STRETCH_DAMPING = 30.0;
    private static final double FLEX_DAMPING = 8.0;
    private static final double AIR_DRAG = 0.4;
    private static final double SPIN_DRAG = 1.5;
    private static final double MAX_END_DRIFT = 1.5;
    private static final double OBSTRUCTION_MARGIN = 0.15;
    private static final double TORN_GAP = 2.00;
    private static final int TEAR_TICKS = 20;
    private static final double INSTANT_TEAR_GAP = 4.0;
    //#endregion

    private static final Vector3dc HALF_EXTENTS = new Vector3d(
            FlexibleAugerShape.SEGMENT_HALF_WIDTH, FlexibleAugerShape.SEGMENT_HALF_LENGTH, FlexibleAugerShape.SEGMENT_HALF_WIDTH);
    private static final Quaterniond IDENTITY = new Quaterniond();

    public final UUID id;
    public BlockPos start;
    public BlockPos end;
    public final int segments;
    final double[] poses;
    final AugerSlot[] slots;
    final boolean[] cogs;
    public final List<LargeClamp> clamps = new ArrayList<>();

    //#region // --- WHILE BUILT --- //
    @Nullable
    private SubLevelPhysicsSystem system;
    private final List<BoxPhysicsObject> boxes = new ArrayList<>();
    private final List<GenericConstraintHandle> joints = new ArrayList<>();
    private final List<GenericConstraintHandle> clampLoads = new ArrayList<>();
    private final List<Integer> clampLoadSegments = new ArrayList<>();
    private double[] clampForces = new double[0];
    private static final int SETTLE_TICKS = 10;
    private int settling;
    final Vector3d startAnchor = new Vector3d();
    private int strained;
    final Vector3d endAnchor = new Vector3d();
    final Vector3d startFacing = new Vector3d(0.0, 1.0, 0.0);
    final Vector3d endFacing = new Vector3d(0.0, 1.0, 0.0);
    private boolean missingClamps;
    private boolean[] held = new boolean[0];
    //#endregion

    FlexibleAuger(final UUID id, final BlockPos start, final BlockPos end, final int segments, final double[] poses) {
        this.id = id;
        this.start = start.immutable();
        this.end = end.immutable();
        this.segments = segments;
        this.poses = poses;
        this.cogs = new boolean[segments];
        this.slots = new AugerSlot[segments];
        for (int i = 0; i < segments; i++) {
            this.slots[i] = new AugerSlot();
        }
    }

    static FlexibleAuger between(final ServerLevel level, final Anchor a, final Anchor b, final BlockPos start, final BlockPos end) {
        final double[] poses = FlexibleAugerShape.fit(a.world, a.worldFacing, b.world, b.worldFacing, obstruction(level));
        return new FlexibleAuger(UUID.randomUUID(), start, end, poses.length / 7, poses);
    }

    static FlexibleAugerShape.Obstruction obstruction(final ServerLevel level) {
        return point -> {
            final BlockPos pos = BlockPos.containing(point.x(), point.y(), point.z());
            if (!level.isLoaded(pos)) {
                return false;
            }
            final VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);
            if (shape.isEmpty()) {
                return false;
            }
            for (final AABB box : shape.toAabbs()) {
                if (box.move(pos).inflate(OBSTRUCTION_MARGIN).contains(point.x(), point.y(), point.z())) {
                    return true;
                }
            }
            return false;
        };
    }

    private double widestGap() {
        double widest = 0.0;
        final Vector3d reached = new Vector3d(this.startAnchor);
        final Vector3d start = new Vector3d();
        for (int i = 0; i < this.segments; i++) {
            FlexibleAugerShape.segmentEnd(this.poses, i, -1, start);
            widest = Math.max(widest, reached.distance(start));
            FlexibleAugerShape.segmentEnd(this.poses, i, 1, reached);
        }
        return Math.max(widest, reached.distance(this.endAnchor)) - FlexibleAugerShape.KNOT_LENGTH;
    }

    double overstretchAt(final int segment) {
        final Vector3d end = new Vector3d();
        final Vector3d next = new Vector3d();
        double widest;
        FlexibleAugerShape.segmentEnd(this.poses, segment, -1, end);
        if (segment == 0) {
            widest = end.distance(this.startAnchor);
        } else {
            widest = end.distance(FlexibleAugerShape.segmentEnd(this.poses, segment - 1, 1, next));
        }
        FlexibleAugerShape.segmentEnd(this.poses, segment, 1, end);
        if (segment == this.segments - 1) {
            widest = Math.max(widest, end.distance(this.endAnchor));
        } else {
            widest = Math.max(widest, end.distance(FlexibleAugerShape.segmentEnd(this.poses, segment + 1, -1, next)));
        }
        return widest - FlexibleAugerShape.KNOT_LENGTH - FlexibleAugerShape.KNOT_MAX_STRETCH;
    }

    boolean isTorn() {
        return this.widestGap() > TORN_GAP;
    }

    boolean tearsApart() {
        final double gap = this.widestGap();
        if (gap > INSTANT_TEAR_GAP) {
            return true;
        }
        this.strained = gap > TORN_GAP ? this.strained + 1 : 0;
        return this.strained >= TEAR_TICKS;
    }

    public boolean isBuilt() {
        return this.system != null;
    }

    public boolean uses(final BlockPos pos) {
        return this.start.equals(pos) || this.end.equals(pos);
    }

    void relocate(final BlockPos from, final BlockPos to) {
        this.unbuild();
        if (this.start.equals(from)) {
            this.start = to.immutable();
        }
        if (this.end.equals(from)) {
            this.end = to.immutable();
        }
    }

    @Nullable
    public BoxPhysicsObject segmentBody(final int segment) {
        return segment >= 0 && segment < this.boxes.size() && this.boxes.get(segment).isActive() ? this.boxes.get(segment) : null;
    }

    public Vector3d segmentCenter(final int segment, final Vector3d dest) {
        return FlexibleAugerShape.position(this.poses, Mth.clamp(segment, 0, this.segments - 1), dest);
    }

    public Quaterniond segmentOrientation(final int segment, final Quaterniond dest) {
        return FlexibleAugerShape.orientation(this.poses, Mth.clamp(segment, 0, this.segments - 1), dest);
    }

    public Vec3 middle() {
        final Vector3d middle = FlexibleAugerShape.position(this.poses, this.segments / 2, new Vector3d());
        return new Vec3(middle.x, middle.y, middle.z);
    }

    //#region // --- ATTACHMENT --- //
    record Anchor(@Nullable ServerSubLevel body, Quaterniond bodyOrientation, Vector3d local, Vector3d world,
                  Direction facing, Vector3d worldFacing) {
        @Nullable
        static Anchor of(final ServerLevel level, final BlockPos pos) {
            if (!level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof final FlexibleAugerConnectorBlockEntity connector)) {
                return null;
            }
            final Vec3 point = connector.getAttachmentPoint();
            final Vector3d local = new Vector3d(point.x, point.y, point.z);
            final SubLevel subLevel = Sable.HELPER.getContaining(level, pos);
            final ServerSubLevel body = subLevel instanceof final ServerSubLevel server ? server : null;
            final Quaterniond orientation = body == null ? new Quaterniond() : new Quaterniond(body.logicalPose().orientation());
            final Vector3d world = body == null ? new Vector3d(local) : Sable.HELPER.projectOutOfSubLevel(level, new Vector3d(local));
            final Direction facing = connector.getFacing();
            final Vector3d worldFacing = orientation.transform(new Vector3d(facing.getStepX(), facing.getStepY(), facing.getStepZ()));
            return new Anchor(body, orientation, local, world, facing, worldFacing);
        }

        Quaterniond square(final int side) {
            final Quaterniond frame = new Quaterniond(this.bodyOrientation).mul(new Quaterniond(this.facing.getRotation()));
            return side < 0 ? frame : frame.rotateX(Math.PI);
        }
    }

    // * Only flexible auger connectors hold augers
    public static boolean canHold(@Nullable final BlockEntity be) {
        return be instanceof FlexibleAugerConnectorBlockEntity;
    }
    //#endregion

    //#region // --- BUILDING --- //
    // * Puts the auger into the physics world
    boolean build(final ServerLevel level) {
        if (this.isBuilt()) {
            return true;
        }
        final FlexibleAugerConnectorBlockEntity startConnector = connector(level, this.start);
        final FlexibleAugerConnectorBlockEntity endConnector = connector(level, this.end);
        if (startConnector == null || endConnector == null || !startConnector.isSettled() || !endConnector.isSettled()) {
            return false;
        }
        final ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        final Anchor a = Anchor.of(level, this.start);
        final Anchor b = Anchor.of(level, this.end);
        if (container == null || a == null || b == null) {
            return false;
        }
        final SubLevelPhysicsSystem system = container.physicsSystem();

        final Vector3d firstEnd = FlexibleAugerShape.segmentEnd(this.poses, 0, -1, new Vector3d());
        final Vector3d lastEnd = FlexibleAugerShape.segmentEnd(this.poses, this.segments - 1, 1, new Vector3d());
        this.refreshAnchors(a, b);
        if (firstEnd.distance(a.world) > MAX_END_DRIFT + FlexibleAugerShape.END_REACH
                || lastEnd.distance(b.world) > MAX_END_DRIFT + FlexibleAugerShape.END_REACH
                || this.isTorn()) {
            FlexibleAugerShape.layOut(a.world, a.worldFacing, b.world, b.worldFacing, this.segments, this.poses, obstruction(level));
        }

        final double[] knotTwists = this.spreadTwist(level, a, b);

        final List<BoxPhysicsObject> boxes = new ArrayList<>(this.segments);
        for (int i = 0; i < this.segments; i++) {
            final Pose3d pose = new Pose3d();
            FlexibleAugerShape.position(this.poses, i, pose.position());
            FlexibleAugerShape.orientation(this.poses, i, pose.orientation());
            final BoxPhysicsObject box = new BoxPhysicsObject(pose, HALF_EXTENTS, SEGMENT_MASS);
            if (!system.getTicketManager().wouldBeLoaded(level, box)) {
                return false;
            }
            boxes.add(box);
        }

        this.system = system;
        this.settling = SETTLE_TICKS;
        for (final BoxPhysicsObject box : boxes) {
            system.addObject(box);
            this.boxes.add(box);
        }

        final PhysicsPipeline pipeline = system.getPipeline();
        this.missingClamps = false;
        final Mount[] mounts = new Mount[this.segments];
        for (int i = 0; i < this.segments; i++) {
            mounts[i] = new Mount(this.boxes.get(i), new Vector3d(), new Quaterniond());
        }
        for (final LargeClamp clamp : this.clamps) {
            final Mount mount = this.clampMount(level, clamp);
            if (mount != null) {
                mounts[clamp.segment] = mount;
            }
        }
        this.held = new boolean[this.segments];
        for (int i = 0; i < this.segments; i++) {
            this.held[i] = mounts[i].clamped();
        }

        this.clampForces = new double[this.segments];
        boolean joined = this.loads(this.joints.size(), this.joinEnd(pipeline, a, mounts[0], 0, -1), mounts, 0, 0);
        joined = joined && this.loads(this.joints.size(), this.joinEnd(pipeline, b, mounts[this.segments - 1], this.segments - 1, 1), mounts,
                this.segments - 1, this.segments - 1);
        for (int i = 1; i < this.segments && joined; i++) {
            joined = this.loads(this.joints.size(), this.joinKnot(pipeline, mounts[i - 1], mounts[i], knotTwists[i]), mounts, i - 1, i);
        }
        for (int i = 0; i < this.segments && joined; i++) {
            joined = this.joinClamp(pipeline, i, mounts[i]);
        }
        for (int i = 0; i < this.segments && joined; i++) {
            if (!mounts[i].clamped()) {
                continue;
            }
            final BoxPhysicsObject box = this.boxes.get(i);
            if (i > 0) {
                joined = this.ignoreContacts(pipeline, this.boxes.get(i - 1), new Vector3d(), box);
            }
            if (joined && i < this.segments - 1 && !mounts[i + 1].clamped()) {
                joined = this.ignoreContacts(pipeline, this.boxes.get(i + 1), new Vector3d(), box);
            }
            if (joined && i == 0 && a.body != null) {
                joined = this.ignoreContacts(pipeline, a.body, a.local, box);
            }
            if (joined && i == this.segments - 1 && b.body != null && b.body != a.body) {
                joined = this.ignoreContacts(pipeline, b.body, b.local, box);
            }
        }
        if (!joined) {
            this.unbuild();
            return false;
        }
        this.refreshAnchors(a, b);
        this.strained = 0;
        return true;
    }

    private boolean joinEnd(final PhysicsPipeline pipeline, final Anchor anchor, final Mount mount, final int segment, final int side) {
        if (mount.body() == anchor.body) {
            return true;
        }
        final double half = FlexibleAugerShape.KNOT_LENGTH / 2.0;
        final Vector3d onConnector = new Vector3d(anchor.local).add(anchor.facing.getStepX() * half, anchor.facing.getStepY() * half, anchor.facing.getStepZ() * half);
        final Vector3d onSegment = new Vector3d(0.0, side * (FlexibleAugerShape.SEGMENT_HALF_LENGTH + half), 0.0);

        // * Direction the auger runs at this connector
        final Vector3d along = new Vector3d(anchor.worldFacing).mul(side < 0 ? 1.0 : -1.0);
        final Quaterniond segmentOrientation = FlexibleAugerShape.orientation(this.poses, segment, new Quaterniond());
        final Vector3d segmentAxis = segmentOrientation.transform(new Vector3d(0.0, 1.0, 0.0));
        final Quaterniond worldFrame = new Quaterniond().rotationTo(segmentAxis, along).mul(segmentOrientation);
        final Quaterniond connectorFrame = anchor.bodyOrientation.conjugate(new Quaterniond()).mul(worldFrame);

        final GenericConstraintHandle joint;
        if (side < 0) {
            joint = pipeline.addConstraint(anchor.body, mount.body(), new GenericConstraintConfiguration(
                    onConnector, mount.point(onSegment), connectorFrame, mount.frame(IDENTITY), EnumSet.of(ConstraintJointAxis.LINEAR_X, ConstraintJointAxis.LINEAR_Z)));
        } else {
            joint = pipeline.addConstraint(mount.body(), anchor.body, new GenericConstraintConfiguration(
                    mount.point(onSegment), onConnector, mount.frame(IDENTITY), connectorFrame, EnumSet.of(ConstraintJointAxis.LINEAR_X, ConstraintJointAxis.LINEAR_Z)));
        }
        if (joint == null) {
            return false;
        }
        if (anchor.body != null || mount.clamped()) {
            joint.setContactsEnabled(false);
        }
        this.tuneKnot(joint);
        return true;
    }

    private record Mount(@Nullable PhysicsPipelineBody body, Vector3d position, Quaterniond orientation) {
        private boolean clamped() {
            return !(this.body instanceof BoxPhysicsObject);
        }

        private Vector3d point(final Vector3dc local) {
            return this.orientation.transform(new Vector3d(local)).add(this.position);
        }

        private Quaterniond frame(final Quaterniondc local) {
            return new Quaterniond(this.orientation).mul(local);
        }
    }

    @Nullable
    private Mount clampMount(final ServerLevel level, final LargeClamp clamp) {
        if (clamp.segment < 0 || clamp.segment >= this.boxes.size()) {
            return null;
        }
        final ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        ServerSubLevel body = null;
        if (container != null && container.inBounds(clamp.support)) {
            if (!(Sable.HELPER.getContaining(level, clamp.support) instanceof final ServerSubLevel server)) {
                this.missingClamps = true;
                return null;
            }
            body = server;
        }
        final Quaterniond bodyOrientation = body == null ? new Quaterniond() : new Quaterniond(body.logicalPose().orientation());
        final HoseClamp.Placed local = clamp.local();
        final Quaterniond segmentOrientation = FlexibleAugerShape.orientation(this.poses, clamp.segment, new Quaterniond());
        final Quaterniond worldFrame = squareTo(new Quaterniond(bodyOrientation).mul(local.orientation()), segmentOrientation);
        return new Mount(body, local.center(), bodyOrientation.conjugate(new Quaterniond()).mul(worldFrame));
    }

    private boolean joinClamp(final PhysicsPipeline pipeline, final int segment, final Mount mount) {
        if (!mount.clamped()) {
            return true;
        }
        final GenericConstraintHandle joint = pipeline.addConstraint(mount.body(), this.boxes.get(segment), new GenericConstraintConfiguration(
                mount.position(), new Vector3d(), mount.orientation(), IDENTITY, EnumSet.allOf(ConstraintJointAxis.class)));
        if (joint == null) {
            return false;
        }
        joint.setContactsEnabled(false);
        this.joints.add(joint);
        return true;
    }

    private boolean loads(final int jointsBefore, final boolean joined, final Mount[] mounts, final int first, final int second) {
        if (!joined || this.joints.size() <= jointsBefore) {
            return joined;
        }
        final GenericConstraintHandle joint = this.joints.getLast();
        if (mounts[first].clamped()) {
            this.clampLoads.add(joint);
            this.clampLoadSegments.add(first);
        }
        if (second != first && mounts[second].clamped()) {
            this.clampLoads.add(joint);
            this.clampLoadSegments.add(second);
        }
        return true;
    }

    void measureClampLoads(final double timeStep) {
        if (this.clampLoads.isEmpty() || timeStep <= 0.0) {
            return;
        }
        final Vector3d linear = new Vector3d();
        final Vector3d angular = new Vector3d();
        final double[] step = new double[this.clampForces.length];
        for (int i = 0; i < this.clampLoads.size(); i++) {
            final GenericConstraintHandle joint = this.clampLoads.get(i);
            if (!joint.isValid()) {
                continue;
            }
            joint.getJointImpulses(linear, angular);
            final int segment = this.clampLoadSegments.get(i);
            if (segment < step.length) {
                step[segment] += linear.length() / timeStep;
            }
        }
        for (int i = 0; i < step.length; i++) {
            this.clampForces[i] = Math.max(this.clampForces[i], step[i]);
        }
    }

    boolean settling() {
        if (this.settling > 0) {
            this.settling--;
            return true;
        }
        return false;
    }

    double takeClampForce(final int segment) {
        if (segment < 0 || segment >= this.clampForces.length) {
            return 0.0;
        }
        final double force = this.clampForces[segment];
        this.clampForces[segment] = 0.0;
        return force;
    }

    // * Free joint, only there to turn off collisions between the two
    private boolean ignoreContacts(final PhysicsPipeline pipeline, final PhysicsPipelineBody other, final Vector3dc onOther, final BoxPhysicsObject box) {
        final GenericConstraintHandle joint = pipeline.addConstraint(other, box, new GenericConstraintConfiguration(
                new Vector3d(onOther), new Vector3d(), IDENTITY, IDENTITY, EnumSet.noneOf(ConstraintJointAxis.class)));
        if (joint == null) {
            return false;
        }
        joint.setContactsEnabled(false);
        this.joints.add(joint);
        return true;
    }

    public boolean isClamped(final int segment) {
        for (final LargeClamp clamp : this.clamps) {
            if (clamp.segment == segment) {
                return true;
            }
        }
        return false;
    }

    public boolean isMissingClamps() {
        return this.missingClamps;
    }

    private boolean joinKnot(final PhysicsPipeline pipeline, final Mount below, final Mount above, final double twist) {
        if (below.body() == above.body()) {
            return true;
        }
        final double reach = FlexibleAugerShape.SEGMENT_HALF_LENGTH + FlexibleAugerShape.KNOT_LENGTH / 2.0;
        final GenericConstraintConfiguration config = new GenericConstraintConfiguration(
                below.point(new Vector3d(0.0, reach, 0.0)), above.point(new Vector3d(0.0, -reach, 0.0)), below.frame(IDENTITY),
                above.frame(new Quaterniond().rotationY(-twist)), EnumSet.of(ConstraintJointAxis.LINEAR_X, ConstraintJointAxis.LINEAR_Z));
        final GenericConstraintHandle joint = pipeline.addConstraint(below.body(), above.body(), config);
        if (joint == null) {
            return false;
        }
        joint.setContactsEnabled(true);
        this.tuneKnot(joint);
        return true;
    }

    //#region // --- TWIST --- //
    private static Quaterniond squareTo(final Quaterniondc clampWorld, final Quaterniondc segmentOrientation) {
        final Quaterniond nearest = new Quaterniond();
        double best = -1.0;
        for (int flip = 0; flip < 2; flip++) {
            for (int quarter = 0; quarter < 4; quarter++) {
                final Quaterniond candidate = new Quaterniond(clampWorld).rotateX(flip * Math.PI).rotateY(quarter * Math.PI / 2.0);
                final double closeness = Math.abs(candidate.dot(segmentOrientation));
                if (closeness > best) {
                    best = closeness;
                    nearest.set(candidate);
                }
            }
        }
        return nearest;
    }

    @Nullable
    private Quaterniond clampFrame(final ServerLevel level, final LargeClamp clamp, final Quaterniondc segmentOrientation) {
        Quaterniond bodyOrientation = new Quaterniond();
        final ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container != null && container.inBounds(clamp.support)) {
            if (!(Sable.HELPER.getContaining(level, clamp.support) instanceof final ServerSubLevel server)) {
                return null;
            }
            bodyOrientation = new Quaterniond(server.logicalPose().orientation());
        }
        return squareTo(bodyOrientation.mul(clamp.local().orientation()), segmentOrientation);
    }

    private double[] spreadTwist(final ServerLevel level, final Anchor a, final Anchor b) {
        final int count = this.segments;
        final Quaterniond[] orientations = new Quaterniond[count];
        for (int i = 0; i < count; i++) {
            orientations[i] = FlexibleAugerShape.orientation(this.poses, i, new Quaterniond());
        }

        final boolean[] held = new boolean[count];
        for (final LargeClamp clamp : this.clamps) {
            if (clamp.segment < 0 || clamp.segment >= count || held[clamp.segment]) {
                continue;
            }
            final Quaterniond frame = this.clampFrame(level, clamp, orientations[clamp.segment]);
            if (frame != null) {
                orientations[clamp.segment].set(frame);
                held[clamp.segment] = true;
            }
        }

        final double[] twists = new double[count + 1];
        twists[0] = quarterRemainder(twist(a.square(-1), orientations[0]));
        for (int k = 1; k < count; k++) {
            twists[k] = twist(orientations[k - 1], orientations[k]);
        }
        twists[count] = quarterRemainder(twist(orientations[count - 1], b.square(1)));

        final double[] knotTwists = new double[count + 1];
        int from = -1;
        for (int to = 0; to <= count; to++) {
            if (to < count && !held[to]) {
                continue;
            }
            double total = 0.0;
            for (int k = from + 1; k <= to; k++) {
                total += twists[k];
            }
            final double share = total / (to - from);
            double turn = 0.0;
            for (int i = from + 1; i < to; i++) {
                turn += share - twists[i];
                orientations[i].rotateY(turn);
            }
            for (int k = from + 1; k <= to; k++) {
                knotTwists[k] = share;
            }
            from = to;
        }

        final Vector3d position = new Vector3d();
        for (int i = 0; i < count; i++) {
            FlexibleAugerShape.position(this.poses, i, position);
            FlexibleAugerShape.write(this.poses, i, position, orientations[i]);
        }
        return knotTwists;
    }

    private static double twist(final Quaterniondc from, final Quaterniondc to) {
        final Vector3d fromAxis = from.transform(new Vector3d(0.0, 1.0, 0.0));
        final Vector3d toAxis = to.transform(new Vector3d(0.0, 1.0, 0.0));
        final Quaterniond relative = new Quaterniond().rotationTo(fromAxis, toAxis).mul(from).conjugate().mul(to);
        double angle = 2.0 * Math.atan2(relative.y, relative.w);
        if (angle > Math.PI) {
            angle -= 2.0 * Math.PI;
        } else if (angle <= -Math.PI) {
            angle += 2.0 * Math.PI;
        }
        return angle;
    }

    private static double quarterRemainder(final double angle) {
        final double quarter = Math.PI / 2.0;
        return angle - Math.round(angle / quarter) * quarter;
    }
    //#endregion

    private void tuneKnot(final GenericConstraintHandle joint) {
        joint.setLimit(ConstraintJointAxis.LINEAR_Y, -KNOT_MAX_SQUASH, KNOT_MAX_STRETCH);
        joint.setLimit(ConstraintJointAxis.ANGULAR_X, -KNOT_MAX_BEND, KNOT_MAX_BEND);
        joint.setLimit(ConstraintJointAxis.ANGULAR_Z, -KNOT_MAX_BEND, KNOT_MAX_BEND);
        joint.setLimit(ConstraintJointAxis.ANGULAR_Y, -KNOT_MAX_TWIST, KNOT_MAX_TWIST);
        joint.setMotor(ConstraintJointAxis.LINEAR_Y, 0.0, KNOT_STRETCH_STIFFNESS, KNOT_STRETCH_DAMPING, false, 0.0);
        joint.setMotor(ConstraintJointAxis.ANGULAR_X, 0.0, KNOT_BEND_STIFFNESS, KNOT_BEND_DAMPING, false, 0.0);
        joint.setMotor(ConstraintJointAxis.ANGULAR_Z, 0.0, KNOT_BEND_STIFFNESS, KNOT_BEND_DAMPING, false, 0.0);
        joint.setMotor(ConstraintJointAxis.ANGULAR_Y, 0.0, KNOT_TWIST_STIFFNESS, KNOT_TWIST_DAMPING, false, 0.0);
        this.joints.add(joint);
    }

    private void refreshAnchors(@Nullable final Anchor a, @Nullable final Anchor b) {
        if (a != null) {
            this.startAnchor.set(a.world);
            this.startFacing.set(a.worldFacing);
        }
        if (b != null) {
            this.endAnchor.set(b.world);
            this.endFacing.set(b.worldFacing);
        }
    }

    // * Takes it back out of the physics world, keeping the last poses
    void unbuild() {
        for (final GenericConstraintHandle joint : this.joints) {
            if (joint.isValid()) {
                joint.remove();
            }
        }
        this.joints.clear();
        this.clampLoads.clear();
        this.clampLoadSegments.clear();
        this.clampForces = new double[0];
        if (this.system != null) {
            for (final BoxPhysicsObject box : this.boxes) {
                this.system.removeObject(box);
            }
        }
        this.boxes.clear();
        this.held = new boolean[0];
        this.system = null;
    }
    //#endregion

    //#region // --- TICKING --- //
    void damp(final PhysicsPipeline pipeline, final double timeStep) {
        final int count = this.boxes.size();
        if (count == 0) {
            return;
        }
        for (final BoxPhysicsObject box : this.boxes) {
            if (!box.isActive()) {
                return;
            }
        }
        final Vector3d[] linear = new Vector3d[count];
        final Vector3d[] angular = new Vector3d[count];
        for (int i = 0; i < count; i++) {
            linear[i] = pipeline.getLinearVelocity(this.boxes.get(i), new Vector3d());
            angular[i] = pipeline.getAngularVelocity(this.boxes.get(i), new Vector3d());
        }

        final double flex = 1.0 - Math.exp(-FLEX_DAMPING * timeStep);
        final double air = 1.0 - Math.exp(-AIR_DRAG * timeStep);
        final double spin = 1.0 - Math.exp(-SPIN_DRAG * timeStep);
        final Vector3d neighbours = new Vector3d();
        final Vector3d neighbourSpin = new Vector3d();
        final Vector3d linearChange = new Vector3d();
        final Vector3d angularChange = new Vector3d();
        for (int i = 0; i < count; i++) {
            if (i < this.held.length && this.held[i]) {
                continue;
            }
            neighbours.zero();
            neighbourSpin.zero();
            int n = 0;
            if (i > 0) {
                neighbours.add(linear[i - 1]);
                neighbourSpin.add(angular[i - 1]);
                n++;
            }
            if (i < count - 1) {
                neighbours.add(linear[i + 1]);
                neighbourSpin.add(angular[i + 1]);
                n++;
            }
            linearChange.zero();
            angularChange.zero();
            if (n > 0) {
                neighbours.div(n);
                neighbourSpin.div(n);
                linearChange.fma(flex, neighbours.sub(linear[i]));
                angularChange.fma(flex, neighbourSpin.sub(angular[i]));
            }
            linearChange.fma(-air, linear[i]);
            angularChange.fma(-spin, angular[i]);
            pipeline.addLinearAndAngularVelocity(this.boxes.get(i), linearChange, angularChange);
        }
    }

    boolean readBack(final ServerLevel level) {
        for (final BoxPhysicsObject box : this.boxes) {
            if (!box.isActive()) {
                return false;
            }
        }
        for (final GenericConstraintHandle joint : this.joints) {
            if (!joint.isValid()) {
                return false;
            }
        }
        final Quaterniond orientation = new Quaterniond();
        for (int i = 0; i < this.boxes.size(); i++) {
            final BoxPhysicsObject box = this.boxes.get(i);
            box.updatePose();
            final Pose3dc pose = box.getPose();
            orientation.set(pose.orientation());
            FlexibleAugerShape.write(this.poses, i, pose.position(), orientation);
        }
        this.refreshAnchors(Anchor.of(level, this.start), Anchor.of(level, this.end));
        return true;
    }
    //#endregion

    //#region // --- ITEMS --- //
    void moveItems(final ServerLevel level) {
        final FlexibleAugerConnectorBlockEntity startConnector = connector(level, this.start);
        if (startConnector == null || connector(level, this.end) == null) {
            return;
        }
        final float speed = startConnector.getSpeed();
        final float itemSpeed = AugerSlot.itemSpeed(speed);
        if (itemSpeed <= 0.0F) {
            for (final AugerSlot slot : this.slots) {
                slot.reset();
            }
            return;
        }
        final boolean forward = startConnector.flowsAway();
        final BlockPos outlet = forward ? this.end : this.start;
        for (int k = this.segments - 1; k >= 0; k--) {
            final int i = forward ? k : this.segments - 1 - k;
            final AugerSlot slot = this.slots[i];
            if (!slot.advance(itemSpeed)) {
                continue;
            }
            if (k == this.segments - 1) {
                slot.setStack(this.deliver(level, outlet, slot.getStack()));
            } else {
                slot.setStack(this.slots[forward ? i + 1 : i - 1].insert(slot.getStack()));
            }
        }
    }

    private ItemStack deliver(final ServerLevel level, final BlockPos outlet, final ItemStack stack) {
        final FlexibleAugerPortBlockEntity port = dockedPort(level, outlet);
        if (port != null) {
            return port.acceptFromLine(stack);
        }
        final FlexibleAugerConnectorBlockEntity end = connector(level, outlet);
        if (end instanceof final MagneticAugerConnectorBlockEntity magnet && magnet.isLocked()) {
            final MagneticAugerConnectorBlockEntity partner = magnet.getCoupledPartner();
            final FlexibleAuger next = partner != null ? FlexibleAugers.get(level).at(partner.getBlockPos()) : null;
            if (next != null && next != this) {
                return next.receive(level, partner.getBlockPos(), stack);
            }
            return stack;
        }
        final FlexibleAugerConnectorBlockEntity mate = end != null ? end.getMatedConnector() : null;
        if (mate != null) {
            final FlexibleAuger next = FlexibleAugers.get(level).at(mate.getBlockPos());
            return next != null && next != this ? next.receive(level, mate.getBlockPos(), stack) : stack;
        }
        return end != null ? end.acceptFromLine(stack) : stack;
    }

    public ItemStack receive(final ServerLevel level, final BlockPos pos, final ItemStack stack) {
        if (!this.isBuilt() || !this.uses(pos)) {
            return stack;
        }
        final FlexibleAugerConnectorBlockEntity connector = connector(level, pos);
        if (connector == null || !connector.flowsAway()) {
            return stack;
        }
        return this.slots[pos.equals(this.start) ? 0 : this.segments - 1].insert(stack);
    }

    FlexibleAuger resized(final ServerLevel level, final double[] poses, final int shift) {
        final FlexibleAuger resized = new FlexibleAuger(this.id, this.start, this.end, poses.length / 7, poses);
        for (final LargeClamp clamp : this.clamps) {
            final LargeClamp moved = clamp.shifted(shift);
            if (moved.segment >= 0 && moved.segment < resized.segments) {
                resized.clamps.add(moved);
            } else {
                LargeClamps.popOff(level, clamp, null);
            }
        }
        for (int i = 0; i < this.segments; i++) {
            final int to = i + shift;
            if (to >= 0 && to < resized.segments) {
                resized.slots[to] = this.slots[i];
                resized.cogs[to] = this.cogs[i];
            } else if (!this.slots[i].isEmpty()) {
                final Vector3d at = FlexibleAugerShape.position(this.poses, i, new Vector3d());
                Containers.dropItemStack(level, at.x, at.y, at.z, this.slots[i].getStack());
            }
        }
        return resized;
    }

    //#region // --- GROWING AND SHRINKING LIKE A SPRING --- //
    record Move(ServerSubLevel body, Quaterniond rotation, Vector3d pivot, Vector3d shift, @Nullable ServerSubLevel partner) {
        Move(final ServerSubLevel body, final Quaterniond rotation, final Vector3d pivot, final Vector3d shift) {
            this(body, rotation, pivot, shift, null);
        }

        Vector3d apply(final Vector3dc point, final Vector3d dest) {
            return this.rotation.transform(dest.set(point).sub(this.pivot)).add(this.pivot).add(this.shift);
        }

        Move then(final Vector3dc more) {
            return new Move(this.body, this.rotation, this.pivot, new Vector3d(this.shift).add(more), this.partner);
        }

        Move carrying(@Nullable final ServerSubLevel partner) {
            return new Move(this.body, this.rotation, this.pivot, this.shift, partner);
        }
    }

    private record Placement(Vector3d center, Quaterniond orientation, Move move) {
    }

    private Placement pushBack(final Anchor moving, final boolean atEnd, final int last, final Quaterniondc lastOrientation) {
        final Vector3d out = new Vector3d(moving.worldFacing()).normalize();
        final Vector3d joint = new Vector3d(moving.world()).fma(FlexibleAugerShape.KNOT_LENGTH / 2.0, out);
        final Vector3d center = new Vector3d(joint).fma(-(FlexibleAugerShape.KNOT_LENGTH / 2.0 + FlexibleAugerShape.SEGMENT_HALF_LENGTH), out);
        final Vector3d axis = new Vector3d(out).mul(atEnd ? -1.0 : 1.0);
        final Vector3d lastAxis = lastOrientation.transform(new Vector3d(0.0, 1.0, 0.0), new Vector3d());
        final Quaterniond orientation = new Quaterniond().rotationTo(lastAxis, axis).mul(new Quaterniond(lastOrientation));
        return new Placement(center, orientation, new Move(moving.body(), new Quaterniond(), new Vector3d(),
                new Vector3d(out).mul(-FlexibleAugerShape.PITCH)));
    }

    record Spring(double[] poses, int shift, @Nullable Move startMove, @Nullable Move endMove) {
    }

    @Nullable
    Spring spring(final boolean longer, @Nullable final Anchor startFree, @Nullable final Anchor endFree, final FlexibleAugerShape.Obstruction obstruction) {
        final int n = this.segments;
        if (!longer && n < 2 || startFree == null && endFree == null) {
            return null;
        }
        final boolean atEnd = endFree != null;
        final Anchor moving = atEnd ? endFree : startFree;
        final int last = atEnd ? n - 1 : 0;
        final int inner = atEnd ? n - 2 : 1;
        final Vector3d lastCenter = FlexibleAugerShape.position(this.poses, last, new Vector3d());
        final Quaterniond lastOrientation = FlexibleAugerShape.orientation(this.poses, last, new Quaterniond());

        final double[] poses;
        final Move move;
        if (longer) {
            final List<Placement> placements = new ArrayList<>(3);
            placements.add(this.pushBack(moving, atEnd, last, lastOrientation));
            if (n >= 2) {
                final Vector3d innerCenter = FlexibleAugerShape.position(this.poses, inner, new Vector3d());
                final Quaterniond innerOrientation = FlexibleAugerShape.orientation(this.poses, inner, new Quaterniond());
                final Quaterniond turn = new Quaterniond(lastOrientation).mul(innerOrientation.conjugate(new Quaterniond()));
                final Vector3d center = turn.transform(new Vector3d(lastCenter).sub(innerCenter)).add(lastCenter);
                placements.add(new Placement(center, new Quaterniond(turn).mul(lastOrientation),
                        new Move(moving.body(), turn, new Vector3d(lastCenter), new Vector3d(center).sub(lastCenter))));
            }
            final Vector3d straight = lastOrientation.transform(new Vector3d(0.0, atEnd ? FlexibleAugerShape.PITCH : -FlexibleAugerShape.PITCH, 0.0));
            placements.add(new Placement(new Vector3d(lastCenter).add(straight), new Quaterniond(lastOrientation),
                    new Move(moving.body(), new Quaterniond(), new Vector3d(), straight)));

            Placement chosen = placements.getFirst();
            for (final Placement placement : placements) {
                if (!blocked(placement.center(), placement.orientation(), obstruction) && !this.crowds(placement.center(), last)
                        && !obstruction.blocks(placement.move().apply(moving.world(), new Vector3d()))) {
                    chosen = placement;
                    break;
                }
            }
            poses = new double[(n + 1) * 7];
            System.arraycopy(this.poses, 0, poses, atEnd ? 0 : 7, n * 7);
            FlexibleAugerShape.write(poses, atEnd ? n : 0, chosen.center(), chosen.orientation());
            move = chosen.move();
        } else {
            final Vector3d innerCenter = FlexibleAugerShape.position(this.poses, inner, new Vector3d());
            final Quaterniond innerOrientation = FlexibleAugerShape.orientation(this.poses, inner, new Quaterniond());
            final Quaterniond turn = new Quaterniond(innerOrientation).mul(lastOrientation.conjugate(new Quaterniond()));
            poses = new double[(n - 1) * 7];
            System.arraycopy(this.poses, atEnd ? 0 : 7, poses, 0, (n - 1) * 7);
            final Move turned = new Move(moving.body(), turn, new Vector3d(lastCenter), new Vector3d(innerCenter).sub(lastCenter));
            final Vector3d slide = turned.apply(moving.world(), new Vector3d()).sub(moving.world());
            move = new Move(moving.body(), new Quaterniond(), new Vector3d(), slide);
        }

        Move startMove = atEnd ? null : move;
        Move endMove = atEnd ? move : null;
        if (startFree != null && endFree != null) {
            final Vector3d back = move.apply(moving.world(), new Vector3d()).sub(moving.world()).mul(-0.5);
            final Vector3d point = new Vector3d();
            final Quaterniond orientation = new Quaterniond();
            for (int i = 0; i < poses.length / 7; i++) {
                FlexibleAugerShape.position(poses, i, point).add(back);
                FlexibleAugerShape.write(poses, i, point, FlexibleAugerShape.orientation(poses, i, orientation));
            }
            endMove = move.then(back);
            startMove = new Move(startFree.body(), new Quaterniond(), new Vector3d(), back);
        }
        return new Spring(poses, longer ? (atEnd ? 0 : 1) : (atEnd ? 0 : -1), startMove, endMove);
    }

    private static boolean blocked(final Vector3dc center, final Quaterniondc orientation, final FlexibleAugerShape.Obstruction obstruction) {
        final Vector3d along = orientation.transform(new Vector3d(0.0, FlexibleAugerShape.SEGMENT_HALF_LENGTH * 0.9, 0.0));
        return obstruction.blocks(center) || obstruction.blocks(new Vector3d(center).add(along)) || obstruction.blocks(new Vector3d(center).sub(along));
    }

    private boolean crowds(final Vector3dc center, final int joinedTo) {
        final Vector3d other = new Vector3d();
        for (int i = 0; i < this.segments; i++) {
            if (i != joinedTo && FlexibleAugerShape.position(this.poses, i, other).distance(center) < FlexibleAugerShape.SEGMENT_LENGTH) {
                return true;
            }
        }
        return false;
    }

    static void apply(final SubLevelPhysicsSystem system, final Move move) {
        teleport(system, move.body(), move);
        if (move.partner() != null) {
            teleport(system, move.partner(), move);
        }
    }

    private static void teleport(final SubLevelPhysicsSystem system, final ServerSubLevel body, final Move move) {
        final Pose3d pose = body.logicalPose();
        final Vector3d position = move.apply(pose.position(), new Vector3d());
        final Quaterniond orientation = new Quaterniond(move.rotation()).mul(pose.orientation()).normalize();
        system.getPipeline().teleport(body, position, orientation);
    }

    @Nullable
    static Carried carried(final ServerLevel level, final BlockPos pos, final Anchor anchor) {
        if (anchor.body() == null || !(level.getBlockEntity(pos) instanceof final FlexibleAugerConnectorBlockEntity connector)
                || isStaffLocked(level, anchor.body())) {
            return null;
        }
        if (!connector.isHeld()) {
            return new Carried(null);
        }
        if (!connector.isSettled()) {
            return null;
        }
        final MagneticAugerConnectorBlockEntity partnerMagnet = connector instanceof final MagneticAugerConnectorBlockEntity magnet ? magnet.getCoupledPartner() : null;
        final BlockPos holder = connector instanceof MagneticAugerConnectorBlockEntity
                ? (partnerMagnet != null ? partnerMagnet.getBlockPos() : null)
                : connector.getDockPos();
        if (holder == null) {
            return null;
        }
        final SubLevel subLevel = Sable.HELPER.getContaining(level, holder);
        if (!(subLevel instanceof final ServerSubLevel partner) || isStaffLocked(level, partner)) {
            return null;
        }
        return new Carried(partner == anchor.body() ? null : partner);
    }

    record Carried(@Nullable ServerSubLevel partner) {
        boolean shares(@Nullable final ServerSubLevel ownBody, @Nullable final ServerSubLevel otherBody, @Nullable final Carried other) {
            final ServerSubLevel otherPartner = other == null ? null : other.partner();
            return this.partner != null && (this.partner == otherBody || this.partner == otherPartner)
                    || ownBody != null && (ownBody == otherBody || ownBody == otherPartner);
        }
    }

    private static boolean isStaffLocked(final ServerLevel level, final ServerSubLevel body) {
        return PhysicsStaffServerHandler.get(level).isLocked(body);
    }
    //#endregion

    byte[] cogBytes() {
        final byte[] bytes = new byte[this.segments];
        for (int i = 0; i < this.segments; i++) {
            bytes[i] = (byte) (this.cogs[i] ? 1 : 0);
        }
        return bytes;
    }

    List<ItemStack> contents() {
        final List<ItemStack> contents = new ArrayList<>(this.segments);
        for (final AugerSlot slot : this.slots) {
            contents.add(slot.getStack().copy());
        }
        return contents;
    }

    void dropContents(final ServerLevel level) {
        final Vector3d point = new Vector3d();
        for (int i = 0; i < this.segments; i++) {
            final ItemStack stack = this.slots[i].getStack();
            if (!stack.isEmpty()) {
                FlexibleAugerShape.position(this.poses, i, point);
                Containers.dropItemStack(level, point.x, point.y, point.z, stack);
                this.slots[i].setStack(ItemStack.EMPTY);
            }
        }
    }

    @Nullable
    private static FlexibleAugerConnectorBlockEntity connector(final ServerLevel level, final BlockPos pos) {
        return level.isLoaded(pos) && level.getBlockEntity(pos) instanceof final FlexibleAugerConnectorBlockEntity connector ? connector : null;
    }

    @Nullable
    private static FlexibleAugerPortBlockEntity dockedPort(final ServerLevel level, final BlockPos pos) {
        final FlexibleAugerConnectorBlockEntity connector = connector(level, pos);
        final BlockPos portPos = connector != null ? connector.getDockPos() : null;
        if (portPos == null || !level.isLoaded(portPos) || !(level.getBlockEntity(portPos) instanceof final FlexibleAugerPortBlockEntity port)
                || !pos.equals(port.getCoupledConnectorPos())) {
            return null;
        }
        return port;
    }
    //#endregion

    //#region // --- SAVING --- //
    CompoundTag save(final HolderLookup.Provider registries) {
        final CompoundTag tag = new CompoundTag();
        tag.putUUID("Id", this.id);
        tag.put("Start", NbtUtils.writeBlockPos(this.start));
        tag.put("End", NbtUtils.writeBlockPos(this.end));
        final ListTag poses = new ListTag();
        for (final double value : this.poses) {
            poses.add(net.minecraft.nbt.DoubleTag.valueOf(value));
        }
        tag.put("Poses", poses);
        final ListTag items = new ListTag();
        for (final AugerSlot slot : this.slots) {
            items.add(slot.save(registries, true));
        }
        tag.put("Items", items);
        tag.putByteArray("Cogs", this.cogBytes());
        if (!this.clamps.isEmpty()) {
            tag.put("Clamps", LargeClamp.saveAll(this.clamps));
        }
        return tag;
    }

    @Nullable
    static FlexibleAuger load(final CompoundTag tag, final HolderLookup.Provider registries) {
        final BlockPos start = NbtUtils.readBlockPos(tag, "Start").orElse(null);
        final BlockPos end = NbtUtils.readBlockPos(tag, "End").orElse(null);
        final ListTag list = tag.getList("Poses", Tag.TAG_DOUBLE);
        if (start == null || end == null || !tag.hasUUID("Id") || list.isEmpty() || list.size() % 7 != 0) {
            return null;
        }
        final double[] poses = new double[list.size()];
        for (int i = 0; i < poses.length; i++) {
            poses[i] = list.getDouble(i);
        }
        final FlexibleAuger auger = new FlexibleAuger(tag.getUUID("Id"), start, end, poses.length / 7, poses);
        final ListTag items = tag.getList("Items", Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(items.size(), auger.segments); i++) {
            auger.slots[i].load(items.getCompound(i), registries, true);
        }
        final byte[] cogs = tag.getByteArray("Cogs");
        for (int i = 0; i < Math.min(cogs.length, auger.segments); i++) {
            auger.cogs[i] = cogs[i] != 0;
        }
        auger.clamps.addAll(LargeClamp.loadAll(tag.getList("Clamps", Tag.TAG_COMPOUND)));
        return auger;
    }
    //#endregion
}
