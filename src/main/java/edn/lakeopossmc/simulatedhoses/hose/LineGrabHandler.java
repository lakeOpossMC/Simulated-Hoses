package edn.lakeopossmc.simulatedhoses.hose;

import dev.ryanhcode.sable.api.physics.PhysicsPipeline;
import dev.ryanhcode.sable.api.physics.constraint.ConstraintJointAxis;
import dev.ryanhcode.sable.api.physics.constraint.FreeConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.PhysicsConstraintHandle;
import dev.ryanhcode.sable.api.physics.object.box.BoxPhysicsObject;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import dev.simulated_team.simulated.content.blocks.rope.strand.server.ServerLevelRopeManager;
import dev.simulated_team.simulated.content.blocks.rope.strand.server.ServerRopeStrand;
import edn.lakeopossmc.simulatedhoses.clamp.ClampedRope;
import dev.simulated_team.simulated.service.SimConfigService;
import edn.lakeopossmc.simulatedhoses.auger.FlexibleAuger;
import edn.lakeopossmc.simulatedhoses.auger.FlexibleAugerShape;
import edn.lakeopossmc.simulatedhoses.auger.FlexibleAugers;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jetbrains.annotations.Nullable;
import org.joml.AxisAngle4d;
import org.joml.Quaterniond;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// --- GRABBING HOSES --- //
public final class LineGrabHandler {

    public enum Kind {
        HOSE,
        AUGER
    }

    private static final int TIMEOUT_TICKS = 20;
    private static final double REACH_BUFFER = 3.0;

    private static final double AUGER_STIFFNESS = 240.0;
    private static final double AUGER_DAMPING = 30.0;
    private static final double AUGER_ANGULAR_DAMPING = 4.5;
    private static final double AUGER_SETTLE_SPIN = 0.3;
    private static final double AUGER_SETTLE_DAMPING = 8.0;
    private static final double SPEED_STIFFNESS = 2.5;
    private static final double MAX_SPEED_STIFFNESS = 3.5;
    private static final double LEAD_MIN_SPEED = 0.12;
    private static final double LEAD_FACTOR = 0.5;
    private static final double BREAK_TENSION = 3.0;
    private static final int BREAK_TICKS = 10;
    private static final int GRACE_TICKS = 5;
    private static final double PULL_START = 1.0;
    private static final double PULL_STRENGTH = 0.15;
    private static final double UPWARD_PULL = 0.4;
    private static final double AWAY_RESIST = 0.3;
    private static final double TURN_STIFFNESS = 60.0;
    private static final double TURN_DAMPING = 8.0;
    private static final double EYE_SUSPEND_DISTANCE = 0.8;
    private static final double BODY_SUSPEND_DISTANCE = 0.6;

    private static final double HOSE_FOLLOW_RATE = 18.0;
    private static final double HOSE_MAX_SPEED = 20.0;
    private static final double HOSE_DAMPING = 2.0;
    private static final double HOSE_MAX_SWING_SPEED = 16.0;
    private static final double HOSE_MAX_STRETCH = 1.15;
    private static final double HOSE_TURN_RATE = 8.0;
    private static final double[] HOSE_FALLOFF = {1.0, 0.75, 0.45, 0.2};
    private static final double HOSE_CLEARANCE = 0.2;
    private static final double AUGER_CLEARANCE = 0.4;

    private static final Map<UUID, Grab> GRABS = new HashMap<>();

    private static final class Grab {
        private final ServerLevel level;
        private final Kind kind;
        private final UUID line;
        private int fromEnd = -1;
        private final int index;
        private final float fraction;
        private float distance;
        private int timeout = TIMEOUT_TICKS;
        private int grace = GRACE_TICKS;
        private int slipping;
        @Nullable
        private Vector3d localPivot;
        @Nullable
        private BoxPhysicsObject box;
        private final Vector3d anchor = new Vector3d();
        private final Quaterniond frame = new Quaterniond();
        @Nullable
        private Quaterniond turned;
        @Nullable
        private Vector3d hoseAxis;
        private boolean turnChanged;
        @Nullable
        private List<Vector3d> placed;
        @Nullable
        private PhysicsConstraintHandle constraint;

        private Grab(final ServerLevel level, final Kind kind, final UUID line, final int index, final float fraction, final float distance) {
            this.level = level;
            this.kind = kind;
            this.line = line;
            this.index = index;
            this.fraction = Mth.clamp(fraction, 0.0F, 1.0F);
            this.distance = distance;
        }

        private boolean same(final ServerLevel level, final Kind kind, final UUID line, final int index) {
            return this.level == level && this.kind == kind && this.line.equals(line) && this.index == index;
        }

        private void removeJoint() {
            if (this.constraint != null && this.constraint.isValid()) {
                this.constraint.remove();
            }
            this.constraint = null;
            this.box = null;
        }
    }

    //#region // --- FROM THE CLIENT --- //
    public static void hold(final ServerPlayer player, final Kind kind, final UUID line, final int index, final float fraction, final float distance) {
        final ServerLevel level = player.serverLevel();
        final float clamped = Mth.clamp(distance, HoseGrabHandler.MIN_DISTANCE, HoseGrabHandler.MAX_DISTANCE);
        final Grab grab = GRABS.get(player.getUUID());
        if (grab != null && grab.same(level, kind, line, index)) {
            grab.distance = clamped;
            grab.timeout = TIMEOUT_TICKS;
            return;
        }
        release(player);
        final Grab created = new Grab(level, kind, line, index, fraction, clamped);
        if (kind == Kind.AUGER) {
            created.localPivot = augerPivot(player, created);
        }
        final Vector3d point = grabbedPoint(created);
        if (point == null || !inReach(player, point)) {
            return;
        }
        GRABS.put(player.getUUID(), created);
    }

    public static void turn(final ServerPlayer player, final float yaw, final float pitch) {
        final Grab grab = GRABS.get(player.getUUID());
        if (grab == null) {
            return;
        }
        final Vec3 right = Vec3.directionFromRotation(0.0F, player.getYRot() - 90.0F);
        final Quaterniond rotation = new Quaterniond(new AxisAngle4d(pitch, right.x, right.y, right.z))
                .mul(new Quaterniond().rotationY(yaw));
        if (grab.kind == Kind.AUGER) {
            final FlexibleAuger auger = auger(grab);
            if (auger == null) {
                return;
            }
            if (grab.turned == null) {
                grab.turned = auger.segmentOrientation(grab.index, new Quaterniond());
            }
            grab.turned.premul(rotation).normalize();
        } else {
            final ServerRopeStrand strand = hose(grab);
            if (strand == null) {
                return;
            }
            if (grab.hoseAxis == null) {
                final List<Vector3d> points = strand.getPoints();
                final int first = hoseSegment(grab, points.size());
                final Vector3d along = new Vector3d(points.get(first + 1)).sub(points.get(first));
                if (along.lengthSquared() < 1.0E-8) {
                    return;
                }
                grab.hoseAxis = along.normalize();
            }
            rotation.transform(grab.hoseAxis).normalize();
        }
        grab.turnChanged = true;
    }

    public static boolean isHeld(final UUID line) {
        for (final Grab grab : GRABS.values()) {
            if (grab.kind == Kind.HOSE && grab.line.equals(line)) {
                return true;
            }
        }
        return false;
    }

    public static void release(final ServerPlayer player) {
        final Grab grab = GRABS.remove(player.getUUID());
        if (grab != null) {
            grab.removeJoint();
        }
    }
    //#endregion

    //#region // --- FINDING THE LINE --- //
    @Nullable
    private static ServerRopeStrand hose(final Grab grab) {
        final ServerRopeStrand strand = ServerLevelRopeManager.getOrCreate(grab.level).getStrand(grab.line);
        if (strand == null || strand.getPoints().size() < 3) {
            return null;
        }
        // * Only hoses, not Simulated's own ropes
        for (final var attachment : strand.getAttachments()) {
            if (grab.level.isLoaded(attachment.blockAttachment()) && HoseHolderBehavior.get(grab.level, attachment.blockAttachment()) != null) {
                return strand;
            }
        }
        return null;
    }

    @Nullable
    private static FlexibleAuger auger(final Grab grab) {
        final FlexibleAuger auger = FlexibleAugers.get(grab.level).byId(grab.line);
        return auger != null && grab.index >= 0 && grab.index < auger.segments ? auger : null;
    }

    private static int hoseSegment(final Grab grab, final int count) {
        if (grab.fromEnd < 0) {
            grab.fromEnd = count - 1 - grab.index;
        }
        return Mth.clamp(count - 1 - grab.fromEnd, 0, count - 2);
    }

    private static Vector3d hoseSpot(final List<Vector3d> points, final int segment, final float fraction, final Vector3d dest) {
        return dest.set(points.get(segment)).mul(1.0 - fraction).fma(fraction, points.get(segment + 1));
    }

    @Nullable
    private static Vector3d grabbedPoint(final Grab grab) {
        if (grab.kind == Kind.HOSE) {
            final ServerRopeStrand strand = hose(grab);
            if (strand == null) {
                return null;
            }
            final List<Vector3d> points = strand.getPoints();
            return hoseSpot(points, hoseSegment(grab, points.size()), grab.fraction, new Vector3d());
        }
        final FlexibleAuger auger = auger(grab);
        if (auger == null) {
            return null;
        }
        final Vector3d center = auger.segmentCenter(grab.index, new Vector3d());
        if (grab.localPivot == null) {
            return center;
        }
        return auger.segmentOrientation(grab.index, new Quaterniond()).transform(new Vector3d(grab.localPivot)).add(center);
    }

    @Nullable
    private static Vector3d augerPivot(final Player player, final Grab grab) {
        final FlexibleAuger auger = auger(grab);
        if (auger == null) {
            return null;
        }
        final Vec3 eye = player.getEyePosition();
        final Vec3 seen = eye.add(player.getLookAngle().scale(grab.distance));
        final Vector3d center = auger.segmentCenter(grab.index, new Vector3d());
        final Vector3d local = new Vector3d(seen.x, seen.y, seen.z).sub(center)
                .rotate(auger.segmentOrientation(grab.index, new Quaterniond()).conjugate());
        return local.set(Mth.clamp(local.x, -FlexibleAugerShape.SEGMENT_HALF_WIDTH, FlexibleAugerShape.SEGMENT_HALF_WIDTH),
                Mth.clamp(local.y, -FlexibleAugerShape.SEGMENT_HALF_LENGTH, FlexibleAugerShape.SEGMENT_HALF_LENGTH),
                Mth.clamp(local.z, -FlexibleAugerShape.SEGMENT_HALF_WIDTH, FlexibleAugerShape.SEGMENT_HALF_WIDTH));
    }

    private static boolean inReach(final Player player, final Vector3d point) {
        final double reach = player.getAttributeValue(Attributes.BLOCK_INTERACTION_RANGE) + REACH_BUFFER;
        final Vec3 eye = player.getEyePosition();
        return point.distanceSquared(eye.x, eye.y, eye.z) <= reach * reach;
    }

    private static Vec3 carryGoal(final Player player, final Grab grab) {
        final Vec3 eye = player.getEyePosition();
        Vec3 goal = eye.add(player.getLookAngle().scale(grab.distance));
        final Vec3 velocity = player.getDeltaMovement();
        if (velocity.length() > LEAD_MIN_SPEED) {
            goal = goal.add(velocity.x * LEAD_FACTOR, Math.max(0.0, velocity.y * LEAD_FACTOR), velocity.z * LEAD_FACTOR);
        }
        final Vec3 reached = goal;
        final BlockHitResult hit = grab.level.clip(new ClipContext(eye, reached, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (hit.getType() == HitResult.Type.MISS || hit.isInside()) {
            return reached;
        }
        final double clearance = grab.kind == Kind.AUGER ? AUGER_CLEARANCE : HOSE_CLEARANCE;
        final Vec3 normal = Vec3.atLowerCornerOf(hit.getDirection().getNormal());
        return hit.getLocation().add(normal.scale(clearance));
    }

    private static double speedStiffness(final Player player) {
        final Vec3 velocity = player.getDeltaMovement();
        final double speed = Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z) + Math.max(0.0, velocity.y);
        return Math.min(1.0 + speed * SPEED_STIFFNESS, MAX_SPEED_STIFFNESS);
    }

    private static double tension(final Vector3d point, final Vec3 goal) {
        return point.distance(goal.x, goal.y, goal.z);
    }

    private static boolean suspended(final Player player, final Vector3d point) {
        final Vec3 eye = player.getEyePosition();
        return point.distanceSquared(eye.x, eye.y, eye.z) < EYE_SUSPEND_DISTANCE * EYE_SUSPEND_DISTANCE
                || point.distanceSquared(player.getX(), player.getY(), player.getZ()) < BODY_SUSPEND_DISTANCE * BODY_SUSPEND_DISTANCE;
    }

    private static void pullPlayer(final ServerPlayer player, final Grab grab, final Vector3d point) {
        if (player.isCreative()) {
            return;
        }
        final double stretch = tension(point, carryGoal(player, grab)) - PULL_START;
        if (stretch <= 0.0) {
            return;
        }
        final Vec3 toward = new Vec3(point.x, point.y, point.z).subtract(player.getEyePosition()).normalize();
        final Vec3 before = player.getDeltaMovement();
        Vec3 pull = toward.scale(stretch * PULL_STRENGTH);
        if (pull.y > 0.0) {
            pull = new Vec3(pull.x, pull.y * UPWARD_PULL, pull.z);
        }
        Vec3 after = before.add(pull);
        final double away = -before.dot(toward);
        if (away > 0.0) {
            after = after.add(toward.scale(away * AWAY_RESIST));
        }
        if (after.distanceToSqr(before) > 1.0E-6) {
            player.setDeltaMovement(after);
            player.hurtMarked = true;
        }
    }

    private static void keepOutOfBlocks(final ServerLevel level, final Vector3d from, final Vector3d to) {
        if (from.distanceSquared(to) < 1.0E-8) {
            return;
        }
        final Vec3 start = new Vec3(from.x, from.y, from.z);
        final BlockHitResult hit = level.clip(new ClipContext(start, new Vec3(to.x, to.y, to.z),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
        if (hit.getType() == HitResult.Type.MISS || hit.isInside()) {
            return;
        }
        final Vec3 normal = Vec3.atLowerCornerOf(hit.getDirection().getNormal());
        final Vec3 stop = hit.getLocation().add(normal.scale(HOSE_CLEARANCE));
        if (stop.distanceToSqr(start) < from.distanceSquared(to)) {
            to.set(stop.x, stop.y, stop.z);
        } else {
            to.set(from);
        }
    }
    //#endregion

    //#region // --- TICKING --- //
    public static void serverTick() {
        final Iterator<Map.Entry<UUID, Grab>> it = GRABS.entrySet().iterator();
        while (it.hasNext()) {
            final Map.Entry<UUID, Grab> entry = it.next();
            final Grab grab = entry.getValue();
            final ServerPlayer player = grab.level.getServer().getPlayerList().getPlayer(entry.getKey());
            final Vector3d point = player == null ? null : grabbedPoint(grab);
            boolean drop = --grab.timeout <= 0 || player == null || player.isDeadOrDying() || player.isSpectator()
                    || player.level() != grab.level || point == null || !inReach(player, point);
            if (!drop) {
                if (grab.grace > 0) {
                    grab.grace--;
                    grab.slipping = 0;
                } else {
                    grab.slipping = tension(point, carryGoal(player, grab)) > BREAK_TENSION ? grab.slipping + 1 : 0;
                }
                drop = grab.slipping >= BREAK_TICKS;
            }
            if (!drop) {
                pullPlayer(player, grab, point);
            }
            if (drop) {
                grab.removeJoint();
                it.remove();
            }
        }
    }

    public static void physicsTick(final SubLevelPhysicsSystem physicsSystem, final double timeStep) {
        if (GRABS.isEmpty()) {
            return;
        }
        final ServerLevel level = physicsSystem.getLevel();
        for (final Map.Entry<UUID, Grab> entry : GRABS.entrySet()) {
            final Grab grab = entry.getValue();
            if (grab.level != level) {
                continue;
            }
            final Player player = level.getPlayerByUUID(entry.getKey());
            if (player == null) {
                grab.removeJoint();
                continue;
            }
            if (grab.kind == Kind.AUGER) {
                pullAuger(physicsSystem, grab, player);
            } else {
                pullHose(physicsSystem, grab, player, timeStep);
            }
        }
    }

    private static void pullAuger(final SubLevelPhysicsSystem physicsSystem, final Grab grab, final Player player) {
        final FlexibleAuger auger = auger(grab);
        final BoxPhysicsObject box = auger == null ? null : auger.segmentBody(grab.index);
        final Vector3d point = grabbedPoint(grab);
        if (box == null || point == null || auger.isClamped(grab.index)) {
            grab.removeJoint();
            return;
        }
        final PhysicsPipeline pipeline = physicsSystem.getPipeline();
        if (grab.box != box || grab.constraint == null || !grab.constraint.isValid() || grab.turnChanged) {
            final boolean fresh = grab.box != box || grab.constraint == null || !grab.constraint.isValid();
            grab.removeJoint();
            if (fresh) {
                grab.anchor.set(point);
            }
            grab.frame.set(grab.turned != null ? grab.turned : auger.segmentOrientation(grab.index, new Quaterniond()));
            grab.constraint = pipeline.addConstraint(null, box, new FreeConstraintConfiguration(new Vector3d(grab.anchor),
                    grab.localPivot != null ? new Vector3d(grab.localPivot) : new Vector3d(), new Quaterniond(grab.frame)));
            if (grab.constraint == null) {
                return;
            }
            grab.box = box;
            grab.turnChanged = false;
        }

        final Vec3 goal = carryGoal(player, grab);
        final boolean suspended = suspended(player, point);
        final double speed = speedStiffness(player);
        final double stiffness = suspended ? 0.0 : AUGER_STIFFNESS * speed;
        final double damping = suspended ? 0.0 : AUGER_DAMPING * speed;
        final double maxForce = suspended ? 0.0 : SimConfigService.INSTANCE.server().physics.handleMaxForce.getF();
        final Vector3d offset = new Vector3d(goal.x, goal.y, goal.z).sub(grab.anchor).rotate(new Quaterniond(grab.frame).conjugate());
        grab.constraint.setMotor(ConstraintJointAxis.LINEAR_X, offset.x, stiffness, damping, true, maxForce);
        grab.constraint.setMotor(ConstraintJointAxis.LINEAR_Y, offset.y, stiffness, damping, true, maxForce);
        grab.constraint.setMotor(ConstraintJointAxis.LINEAR_Z, offset.z, stiffness, damping, true, maxForce);

        final double spinForce = SimConfigService.INSTANCE.server().physics.handleMaxForce.getF();
        final boolean turning = grab.turned != null && !suspended;
        final double spin = pipeline.getAngularVelocity(box, new Vector3d()).length();
        final double spinStiffness = turning ? TURN_STIFFNESS : 0.0;
        final double spinDamping = suspended ? 0.0 : turning ? TURN_DAMPING
                : AUGER_ANGULAR_DAMPING * (spin < AUGER_SETTLE_SPIN ? AUGER_SETTLE_DAMPING : 1.0);
        for (final ConstraintJointAxis axis : ConstraintJointAxis.ANGULAR) {
            grab.constraint.setMotor(axis, 0.0, spinStiffness, spinDamping, true, spinForce);
        }
        pipeline.wakeUp(box);
    }

    private static void pullHose(final SubLevelPhysicsSystem physicsSystem, final Grab grab, final Player player, final double timeStep) {
        final ServerRopeStrand strand = hose(grab);
        if (strand == null || !strand.isActive()) {
            grab.placed = null;
            return;
        }
        strand.updatePose();
        final List<Vector3d> points = strand.getPoints();
        final int count = points.size();
        final List<Vector3d> start = new ArrayList<>(count);
        for (final Vector3d point : points) {
            start.add(new Vector3d(point));
        }
        final int first = hoseSegment(grab, count);
        final int second = first + 1;
        final boolean[] clamped = ClampedRope.clampedPoints(strand, count);
        if (clamped[first] && clamped[second]) {
            grab.placed = null;
            return;
        }
        if (suspended(player, hoseSpot(points, first, grab.fraction, new Vector3d()))) {
            grab.placed = null;
            return;
        }

        if (grab.placed != null && grab.placed.size() == count) {
            final double keep = Math.exp(-HOSE_DAMPING * timeStep);
            final double maxSwing = HOSE_MAX_SWING_SPEED * timeStep;
            final Vector3d swing = new Vector3d();
            for (int i = 1; i < count - 1; i++) {
                if (i == first || i == second || clamped[i]) {
                    continue;
                }
                points.get(i).sub(grab.placed.get(i), swing).mul(keep);
                if (swing.length() > maxSwing) {
                    swing.normalize(maxSwing);
                }
                points.get(i).add(swing);
            }
        }

        final List<Vector3d> before = new ArrayList<>(count);
        for (final Vector3d point : points) {
            before.add(new Vector3d(point));
        }
        final double[] weights = new double[count];
        for (int i = 1; i < count - 1; i++) {
            final int away = i < first ? first - i : i > second ? i - second : 0;
            weights[i] = away < HOSE_FALLOFF.length ? HOSE_FALLOFF[away] : 0.0;
        }
        boolean blocked = false;
        for (int i = first; i >= 1; i--) {
            blocked |= clamped[i];
            if (blocked) {
                weights[i] = 0.0;
            }
        }
        blocked = false;
        for (int i = second; i < count - 1; i++) {
            blocked |= clamped[i];
            if (blocked) {
                weights[i] = 0.0;
            }
        }

        final Vec3 goal = carryGoal(player, grab);
        final Vector3d spot = hoseSpot(before, first, grab.fraction, new Vector3d());
        final Vector3d step = new Vector3d(goal.x, goal.y, goal.z).sub(spot)
                .mul(1.0 - Math.exp(-HOSE_FOLLOW_RATE * speedStiffness(player) * timeStep));
        final double maxStep = HOSE_MAX_SPEED * speedStiffness(player) * timeStep;
        if (step.length() > maxStep) {
            step.normalize(maxStep);
        }
        final double gain = (1.0 - grab.fraction) * weights[first] + grab.fraction * weights[second];
        if (gain < 1.0E-3) {
            return;
        }
        step.mul(1.0 / Math.max(gain, 0.25));

        shift(points, before, weights, step, 1.0);
        if (overStretched(points, before, first, second)) {
            double low = 0.0;
            double high = 1.0;
            for (int attempt = 0; attempt < 10; attempt++) {
                final double middle = (low + high) / 2.0;
                shift(points, before, weights, step, middle);
                if (overStretched(points, before, first, second)) {
                    high = middle;
                } else {
                    low = middle;
                }
            }
            shift(points, before, weights, step, low);
        }

        if (grab.hoseAxis != null) {
            turnHose(points, weights, first, second, grab.fraction, grab.hoseAxis, timeStep);
        }

        for (int i = 1; i < count - 1; i++) {
            if (!clamped[i]) {
                keepOutOfBlocks(physicsSystem.getLevel(), start.get(i), points.get(i));
            }
        }

        grab.placed = new ArrayList<>(count);
        for (final Vector3d point : points) {
            grab.placed.add(new Vector3d(point));
        }
        strand.onRemoved();
        strand.onAddition(physicsSystem);
        strand.reattachConstraints(physicsSystem.getLevel());
    }

    private static void turnHose(final List<Vector3d> points, final double[] weights, final int first, final int second,
                                 final float fraction, final Vector3d axis, final double timeStep) {
        final Vector3d along = new Vector3d(points.get(second)).sub(points.get(first));
        if (along.lengthSquared() < 1.0E-8) {
            return;
        }
        final Quaterniond full = new Quaterniond().rotationTo(along.normalize(), axis);
        final double ease = 1.0 - Math.exp(-HOSE_TURN_RATE * timeStep);
        final Vector3d spot = hoseSpot(points, first, fraction, new Vector3d());
        final List<Vector3d> before = new ArrayList<>(points.size());
        for (final Vector3d point : points) {
            before.add(new Vector3d(point));
        }
        turnAround(points, before, weights, spot, full, ease);
        if (overStretched(points, before, first, second)) {
            double low = 0.0;
            double high = ease;
            for (int attempt = 0; attempt < 10; attempt++) {
                final double middle = (low + high) / 2.0;
                turnAround(points, before, weights, spot, full, middle);
                if (overStretched(points, before, first, second)) {
                    high = middle;
                } else {
                    low = middle;
                }
            }
            turnAround(points, before, weights, spot, full, low);
        }
    }

    private static void turnAround(final List<Vector3d> points, final List<Vector3d> before, final double[] weights,
                                   final Vector3d spot, final Quaterniond full, final double scale) {
        final Quaterniond identity = new Quaterniond();
        final Quaterniond partial = new Quaterniond();
        final Vector3d offset = new Vector3d();
        for (int i = 1; i < points.size() - 1; i++) {
            if (weights[i] <= 0.0) {
                points.get(i).set(before.get(i));
                continue;
            }
            identity.slerp(full, weights[i] * scale, partial);
            partial.transform(before.get(i).sub(spot, offset));
            points.get(i).set(spot).add(offset);
        }
    }

    private static void shift(final List<Vector3d> points, final List<Vector3d> before, final double[] weights, final Vector3d step, final double scale) {
        for (int i = 1; i < points.size() - 1; i++) {
            points.get(i).set(before.get(i)).fma(weights[i] * scale, step);
        }
    }

    private static boolean overStretched(final List<Vector3d> points, final List<Vector3d> before, final int first, final int second) {
        final int from = Math.max(0, first - HOSE_FALLOFF.length);
        final int to = Math.min(points.size() - 1, second + HOSE_FALLOFF.length);
        for (int i = from; i < to; i++) {
            final double limit = Math.max(ServerRopeStrand.SEGMENT_LENGTH * HOSE_MAX_STRETCH, before.get(i).distance(before.get(i + 1)));
            if (points.get(i).distance(points.get(i + 1)) > limit + 1.0E-6) {
                return true;
            }
        }
        return false;
    }
    //#endregion

    private LineGrabHandler() {
    }
}
