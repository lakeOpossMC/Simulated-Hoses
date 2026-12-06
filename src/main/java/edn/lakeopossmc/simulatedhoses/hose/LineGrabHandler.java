package edn.lakeopossmc.simulatedhoses.hose;

import dev.ryanhcode.sable.api.physics.PhysicsPipeline;
import dev.ryanhcode.sable.api.physics.constraint.ConstraintJointAxis;
import dev.ryanhcode.sable.api.physics.constraint.FreeConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.PhysicsConstraintHandle;
import dev.ryanhcode.sable.api.physics.object.box.BoxPhysicsObject;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import dev.simulated_team.simulated.content.blocks.rope.strand.server.ServerLevelRopeManager;
import dev.simulated_team.simulated.content.blocks.rope.strand.server.ServerRopeStrand;
import dev.simulated_team.simulated.service.SimConfigService;
import edn.lakeopossmc.simulatedhoses.auger.FlexibleAuger;
import edn.lakeopossmc.simulatedhoses.auger.FlexibleAugers;
import edn.lakeopossmc.simulatedhoses.clamp.ClampedRope;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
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

    private static final double HOSE_FOLLOW_RATE = 18.0;
    private static final double HOSE_MAX_SPEED = 20.0;
    private static final double HOSE_DAMPING = 2.0;
    private static final double HOSE_MAX_SWING_SPEED = 16.0;
    private static final double HOSE_MAX_STRETCH = 1.15;
    private static final double[] HOSE_FALLOFF = {1.0, 0.75, 0.45, 0.2};
    private static final double HOSE_SLIP_DISTANCE = 3.0;
    private static final int HOSE_SLIP_TICKS = 10;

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
        private int slipping;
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
            if (this.constraint != null) {
                this.constraint.remove();
                this.constraint = null;
            }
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
        final Vector3d point = grabbedPoint(created);
        if (point == null || !inReach(player, point)) {
            return;
        }
        GRABS.put(player.getUUID(), created);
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
        return auger == null ? null : auger.segmentCenter(grab.index, new Vector3d());
    }

    private static boolean inReach(final Player player, final Vector3d point) {
        final double reach = player.getAttributeValue(Attributes.BLOCK_INTERACTION_RANGE) + REACH_BUFFER;
        final Vec3 eye = player.getEyePosition();
        return point.distanceSquared(eye.x, eye.y, eye.z) <= reach * reach;
    }

    private static Vec3 carryGoal(final Player player, final Grab grab) {
        return player.getEyePosition().add(player.getLookAngle().scale(grab.distance));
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
            if (!drop && grab.kind == Kind.HOSE) {
                final Vec3 goal = carryGoal(player, grab);
                grab.slipping = point.distance(goal.x, goal.y, goal.z) > HOSE_SLIP_DISTANCE ? grab.slipping + 1 : 0;
                drop = grab.slipping >= HOSE_SLIP_TICKS;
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
            grab.removeJoint();
            final Player player = level.getPlayerByUUID(entry.getKey());
            if (player == null) {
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
        if (box == null) {
            return;
        }
        final Vec3 goal = carryGoal(player, grab);
        final PhysicsPipeline pipeline = physicsSystem.getPipeline();
        final double maxForce = SimConfigService.INSTANCE.server().physics.handleMaxForce.getF();
        grab.constraint = pipeline.addConstraint(null, box,
                new FreeConstraintConfiguration(new Vector3d(goal.x, goal.y, goal.z), new Vector3d(), new Quaterniond()));
        if (grab.constraint == null) {
            return;
        }
        for (final ConstraintJointAxis axis : ConstraintJointAxis.LINEAR) {
            grab.constraint.setMotor(axis, 0.0, AUGER_STIFFNESS, AUGER_DAMPING, true, maxForce);
        }
        for (final ConstraintJointAxis axis : ConstraintJointAxis.ANGULAR) {
            grab.constraint.setMotor(axis, 0.0, 0.0, AUGER_ANGULAR_DAMPING, true, maxForce);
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
        final int first = hoseSegment(grab, count);
        final int second = first + 1;
        final boolean[] clamped = ClampedRope.clampedPoints(strand, count);
        if (clamped[first] && clamped[second]) {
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
                .mul(1.0 - Math.exp(-HOSE_FOLLOW_RATE * timeStep));
        final double maxStep = HOSE_MAX_SPEED * timeStep;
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

        grab.placed = new ArrayList<>(count);
        for (final Vector3d point : points) {
            grab.placed.add(new Vector3d(point));
        }
        strand.onRemoved();
        strand.onAddition(physicsSystem);
        strand.reattachConstraints(physicsSystem.getLevel());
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
