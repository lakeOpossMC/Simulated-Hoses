package edn.lakeopossmc.simulatedhoses.auger;

import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.joml.Vector3dc;

// --- FLEXIBLE AUGER SIZES AND LAYOUT --- //
public final class FlexibleAugerShape {
    public static final double SEGMENT_LENGTH = 1.0;
    public static final double SEGMENT_HALF_LENGTH = SEGMENT_LENGTH / 2.0;
    public static final double SEGMENT_HALF_WIDTH = 4.0 / 16.0;
    public static final double KNOT_LENGTH = 6.0 / 16.0;
    public static final double PITCH = SEGMENT_LENGTH + KNOT_LENGTH;
    public static final double END_REACH = KNOT_LENGTH;
    public static final double SLACK = 1.05;
    public static final double KNOT_MAX_STRETCH = 4.0 / 16.0;
    public static final double KNOT_MAX_SQUASH = 1.0 / 16.0;
    public static final double FLAT_TOUCH_BEND = Math.PI - 2.0 * Math.atan(2.0 * SEGMENT_HALF_WIDTH / KNOT_LENGTH);
    public static final double CORNER_TOUCH_BEND = Math.PI - 2.0 * Math.atan(2.0 * Math.sqrt(2.0) * SEGMENT_HALF_WIDTH / KNOT_LENGTH);

    public static double length(final int segments) {
        return 2.0 * END_REACH + segments * SEGMENT_LENGTH + (segments - 1) * KNOT_LENGTH;
    }

    public static int segmentsFor(final double distance) {
        int segments = 1;
        while (length(segments) < distance * SLACK) {
            segments++;
        }
        return segments;
    }

    //#region // --- LAYOUT --- //
    private static final double LAYOUT_BEND = FLAT_TOUCH_BEND * 0.95;
    private static final double ACCEPT_BEND = FLAT_TOUCH_BEND * 0.98;
    private static final double KNOT_START_STRETCH = KNOT_MAX_STRETCH - 1.0 / 16.0;
    private static final double KNOT_START_SQUASH = KNOT_MAX_SQUASH * 0.75;
    private static final double CLEARANCE = 2.0 * SEGMENT_HALF_WIDTH + 0.05;
    private static final int ITERATIONS = 200;
    private static final int MAX_SEGMENTS = 96;

    // * Whether a point in the world is inside something solid
    @FunctionalInterface
    public interface Obstruction {
        boolean blocks(Vector3dc point);
    }

    // * The fewest segments that reach from one connector to the other
    public static double[] fit(final Vector3dc from, final Vector3dc fromFacing, final Vector3dc to, final Vector3dc toFacing,
                               final Obstruction obstruction) {
        return best(from, fromFacing, to, toFacing, fewestFor(from.distance(to)), obstruction).poses;
    }

    // * The fewest segments that reach this far, stretched
    public static int fewestFor(final double distance) {
        int fewest = 1;
        while (fewest < MAX_SEGMENTS && fewest * SEGMENT_LENGTH + (fewest + 1) * (KNOT_LENGTH + KNOT_START_STRETCH) < distance) {
            fewest++;
        }
        return fewest;
    }

    @Nullable
    public static double[] fitExactly(final Vector3dc from, final Vector3dc fromFacing, final Vector3dc to, final Vector3dc toFacing,
                                      final int segments, final Obstruction obstruction) {
        if (segments * SEGMENT_LENGTH + (segments + 1) * (KNOT_LENGTH + KNOT_MAX_STRETCH) < from.distance(to)) {
            return null;
        }
        return best(from, fromFacing, to, toFacing, segments, obstruction).poses;
    }

    public static void layOut(final Vector3dc from, final Vector3dc fromFacing, final Vector3dc to, final Vector3dc toFacing,
                              final int segments, final double[] poses, final Obstruction obstruction) {
        System.arraycopy(best(from, fromFacing, to, toFacing, segments, obstruction).poses, 0, poses, 0, segments * 7);
    }

    private record Attempt(double[] poses, double bend, double stretch, double squash, double closest, boolean obstructed) {
        boolean holds() {
            return this.bend <= ACCEPT_BEND && this.stretch <= KNOT_START_STRETCH && this.squash <= KNOT_START_SQUASH
                    && this.closest >= 2.0 * SEGMENT_HALF_WIDTH;
        }

        double badness() {
            return (this.holds() ? 0.0 : 10.0 + Math.max(0.0, this.bend - ACCEPT_BEND) + (Math.max(0.0, this.stretch - KNOT_START_STRETCH) + Math.max(0.0, this.squash - KNOT_START_SQUASH)) * 16.0
                    + Math.max(0.0, 2.0 * SEGMENT_HALF_WIDTH - this.closest) * 4.0) + (this.obstructed ? 5.0 : 0.0);
        }
    }

    private static Attempt best(final Vector3dc from, final Vector3dc fromFacing, final Vector3dc to, final Vector3dc toFacing,
                                final int segments, final Obstruction obstruction) {
        final Vector3d leave = new Vector3d(fromFacing).normalize();
        final Vector3d arrive = new Vector3d(toFacing).normalize().negate();
        final Vector3d first = new Vector3d(from).fma(KNOT_LENGTH / 2.0, leave);
        final Vector3d last = new Vector3d(to).fma(-KNOT_LENGTH / 2.0, arrive);
        final Vector3d chord = new Vector3d(last).sub(first);
        if (chord.lengthSquared() < 1.0e-8) {
            chord.set(leave);
        }
        chord.normalize();

        final Vector3d side = perpendicular(chord, new Vector3d(1.0, 0.0, 0.0));
        if (side.lengthSquared() < 1.0e-8) {
            side.set(perpendicular(chord, new Vector3d(0.0, 0.0, 1.0)));
        }
        final Vector3d[] bulges = {
                perpendicular(chord, new Vector3d(0.0, 1.0, 0.0)),
                perpendicular(chord, new Vector3d(leave).sub(arrive)),
                perpendicular(chord, new Vector3d(0.0, -1.0, 0.0)),
                side,
                new Vector3d(side).negate(),
        };
        Attempt best = null;
        for (final Vector3d bulge : bulges) {
            if (bulge.lengthSquared() < 1.0e-8) {
                continue;
            }
            final Attempt attempt = solve(first, leave, last, arrive, segments, bulge.normalize(), obstruction);
            if (best == null || attempt.badness() < best.badness()) {
                best = attempt;
            }
            if (attempt.holds() && !attempt.obstructed) {
                break;
            }
        }
        return best != null ? best : solve(first, leave, last, arrive, segments, side.normalize(), obstruction);
    }

    private static Vector3d perpendicular(final Vector3dc axis, final Vector3d v) {
        return v.fma(-v.dot(axis), axis);
    }

    private static Attempt solve(final Vector3dc first, final Vector3dc leave, final Vector3dc last, final Vector3dc arrive,
                                 final int segments, final Vector3dc bulge, final Obstruction obstruction) {
        final Vector3d[] joints = startingCurve(first, leave, last, arrive, segments, bulge);
        final int n = segments;
        final Vector3d backwards = new Vector3d(arrive).negate();
        final Vector3d a = new Vector3d();
        final Vector3d b = new Vector3d();
        final Vector3d c = new Vector3d();
        final Vector3d d = new Vector3d();
        final Vector3d onI = new Vector3d();
        final Vector3d onJ = new Vector3d();
        for (int iteration = 0; iteration < ITERATIONS; iteration++) {
            chain(joints, n, first, leave, true);
            chain(joints, n, last, backwards, false);
            if (iteration % 2 == 0) {
                for (int i = 0; i < n; i++) {
                    for (int j = i + 2; j < n; j++) {
                        if (farApart(joints, i, j)) {
                            continue;
                        }
                        segmentEnds(joints, i, a, b);
                        segmentEnds(joints, j, c, d);
                        final double distance = closest(a, b, c, d, onI, onJ);
                        if (distance >= CLEARANCE) {
                            continue;
                        }
                        final Vector3d apart = new Vector3d(onI).sub(onJ);
                        if (apart.lengthSquared() < 1.0e-12) {
                            apart.set(bulge);
                        }
                        apart.normalize((CLEARANCE - distance) / 2.0);
                        joints[i].add(apart);
                        joints[i + 1].add(apart);
                        joints[j].sub(apart);
                        joints[j + 1].sub(apart);
                    }
                }
            }
        }
        chain(joints, n, first, leave, true);
        final Vector3d miss = new Vector3d(last).sub(joints[n]);
        for (int k = 1; k <= n; k++) {
            joints[k].fma((double) k / n, miss);
        }
        return measure(joints, leave, arrive, last, n, obstruction);
    }

    private static void chain(final Vector3d[] joints, final int n, final Vector3dc held, final Vector3dc heldDirection, final boolean fromStart) {
        final Vector3d previous = new Vector3d(heldDirection);
        final Vector3d direction = new Vector3d();
        if (fromStart) {
            joints[0].set(held);
        } else {
            joints[n].set(held);
        }
        for (int k = 0; k < n; k++) {
            final int from = fromStart ? k : n - k;
            final int to = fromStart ? k + 1 : n - k - 1;
            direction.set(joints[to]).sub(joints[from]);
            if (direction.lengthSquared() < 1.0e-18) {
                direction.set(previous);
            }
            direction.normalize();
            final double excess = direction.angle(previous) - LAYOUT_BEND;
            if (excess > 0.0) {
                turnToward(direction, previous, excess);
            }
            joints[to].set(joints[from]).fma(PITCH, direction);
            previous.set(direction);
        }
    }

    private static Vector3d[] startingCurve(final Vector3dc first, final Vector3dc leave, final Vector3dc last, final Vector3dc arrive,
                                            final int segments, final Vector3dc bulge) {
        final double length = segments * PITCH;
        double reach = Math.max(first.distance(last), PITCH);
        double height = 0.0;
        if (curveLength(first, leave, last, arrive, reach, bulge, 0.0) < length) {
            double low = 0.0;
            double high = length;
            for (int i = 0; i < 40; i++) {
                final double middle = (low + high) / 2.0;
                if (curveLength(first, leave, last, arrive, reach, bulge, middle) < length) {
                    low = middle;
                } else {
                    high = middle;
                }
            }
            height = (low + high) / 2.0;
        } else {
            double low = 0.0;
            double high = reach;
            for (int i = 0; i < 40; i++) {
                final double middle = (low + high) / 2.0;
                if (curveLength(first, leave, last, arrive, middle, bulge, 0.0) < length) {
                    low = middle;
                } else {
                    high = middle;
                }
            }
            reach = (low + high) / 2.0;
        }
        final double[] distances = new double[CURVE_SAMPLES + 1];
        final Vector3d[] samples = new Vector3d[CURVE_SAMPLES + 1];
        for (int i = 0; i <= CURVE_SAMPLES; i++) {
            samples[i] = curve(first, leave, last, arrive, reach, bulge, height, (double) i / CURVE_SAMPLES, new Vector3d());
            distances[i] = i == 0 ? 0.0 : distances[i - 1] + samples[i].distance(samples[i - 1]);
        }
        final Vector3d[] joints = new Vector3d[segments + 1];
        int k = 1;
        for (int j = 0; j <= segments; j++) {
            final double target = distances[CURVE_SAMPLES] * j / segments;
            while (k < CURVE_SAMPLES && distances[k] < target) {
                k++;
            }
            final double step = distances[k] - distances[k - 1];
            final double within = step > 1.0e-12 ? (target - distances[k - 1]) / step : 0.0;
            joints[j] = new Vector3d(samples[k - 1]).lerp(samples[k], Math.max(0.0, Math.min(1.0, within)));
        }
        joints[0].set(first);
        joints[segments].set(last);
        return joints;
    }

    private static final int CURVE_SAMPLES = 128;

    private static Vector3d curve(final Vector3dc from, final Vector3dc leave, final Vector3dc to, final Vector3dc arrive, final double reach,
                                  final Vector3dc bulge, final double height, final double t, final Vector3d dest) {
        final double t2 = t * t;
        final double t3 = t2 * t;
        final double h00 = 2.0 * t3 - 3.0 * t2 + 1.0;
        final double h10 = (t3 - 2.0 * t2 + t) * reach;
        final double h01 = -2.0 * t3 + 3.0 * t2;
        final double h11 = (t3 - t2) * reach;
        final double hump = 16.0 * t2 * (1.0 - t) * (1.0 - t) * height;
        return dest.set(from).mul(h00).fma(h10, leave).fma(h01, to).fma(h11, arrive).fma(hump, bulge);
    }

    private static double curveLength(final Vector3dc from, final Vector3dc leave, final Vector3dc to, final Vector3dc arrive, final double reach,
                                      final Vector3dc bulge, final double height) {
        final Vector3d previous = new Vector3d(from);
        final Vector3d point = new Vector3d();
        double total = 0.0;
        for (int i = 1; i <= CURVE_SAMPLES; i++) {
            curve(from, leave, to, arrive, reach, bulge, height, (double) i / CURVE_SAMPLES, point);
            total += point.distance(previous);
            previous.set(point);
        }
        return total;
    }

    private static Vector3d direction(final Vector3d[] joints, final int rod, final Vector3d dest) {
        dest.set(joints[rod + 1]).sub(joints[rod]);
        return dest.lengthSquared() < 1.0e-18 ? dest.set(0.0, 1.0, 0.0) : dest.normalize();
    }

    // * v turned by up to angle towards target
    private static Vector3d turnToward(final Vector3d v, final Vector3dc target, final double angle) {
        final double between = v.angle(target);
        if (between < 1.0e-9) {
            return v;
        }
        final Vector3d axis = v.cross(target, new Vector3d());
        if (axis.lengthSquared() < 1.0e-18) {
            axis.set(perpendicular(v, new Vector3d(0.0, 1.0, 0.0)));
            if (axis.lengthSquared() < 1.0e-18) {
                axis.set(perpendicular(v, new Vector3d(1.0, 0.0, 0.0)));
            }
        }
        return v.rotateAxis(Math.min(angle, between), axis.normalize().x, axis.y, axis.z);
    }

    private static void segmentEnds(final Vector3d[] joints, final int rod, final Vector3d start, final Vector3d end) {
        final Vector3d middle = new Vector3d(joints[rod]).add(joints[rod + 1]).mul(0.5);
        final Vector3d along = direction(joints, rod, new Vector3d());
        start.set(middle).fma(-SEGMENT_HALF_LENGTH, along);
        end.set(middle).fma(SEGMENT_HALF_LENGTH, along);
    }

    private static boolean farApart(final Vector3d[] joints, final int i, final int j) {
        final double reach = SEGMENT_LENGTH + CLEARANCE;
        final double x = (joints[i].x + joints[i + 1].x - joints[j].x - joints[j + 1].x) / 2.0;
        final double y = (joints[i].y + joints[i + 1].y - joints[j].y - joints[j + 1].y) / 2.0;
        final double z = (joints[i].z + joints[i + 1].z - joints[j].z - joints[j + 1].z) / 2.0;
        return x * x + y * y + z * z > reach * reach;
    }

    private static double closest(final Vector3dc p1, final Vector3dc q1, final Vector3dc p2, final Vector3dc q2, final Vector3d c1, final Vector3d c2) {
        final Vector3d d1 = new Vector3d(q1).sub(p1);
        final Vector3d d2 = new Vector3d(q2).sub(p2);
        final Vector3d r = new Vector3d(p1).sub(p2);
        final double a = d1.dot(d1);
        final double e = d2.dot(d2);
        final double f = d2.dot(r);
        double s;
        double t;
        if (a <= 1.0e-12 && e <= 1.0e-12) {
            s = 0.0;
            t = 0.0;
        } else if (a <= 1.0e-12) {
            s = 0.0;
            t = clamp(f / e);
        } else {
            final double c = d1.dot(r);
            if (e <= 1.0e-12) {
                t = 0.0;
                s = clamp(-c / a);
            } else {
                final double b = d1.dot(d2);
                final double denominator = a * e - b * b;
                s = denominator > 1.0e-12 ? clamp((b * f - c * e) / denominator) : 0.0;
                t = (b * s + f) / e;
                if (t < 0.0) {
                    t = 0.0;
                    s = clamp(-c / a);
                } else if (t > 1.0) {
                    t = 1.0;
                    s = clamp((b - c) / a);
                }
            }
        }
        c1.set(p1).fma(s, d1);
        c2.set(p2).fma(t, d2);
        return c1.distance(c2);
    }

    private static double clamp(final double v) {
        return Math.max(0.0, Math.min(1.0, v));
    }

    private static Attempt measure(final Vector3d[] joints, final Vector3dc leave, final Vector3dc arrive, final Vector3dc last, final int n,
                                   final Obstruction obstruction) {
        final double[] poses = new double[n * 7];
        double bend = 0.0;
        double stretch = 0.0;
        double squash = 0.0;
        double closestApart = Double.MAX_VALUE;
        boolean obstructed = false;
        final Quaterniond turning = new Quaterniond();
        final Vector3d previousAxis = new Vector3d(0.0, 1.0, 0.0);
        final Vector3d before = new Vector3d(leave);
        for (int i = 0; i < n; i++) {
            final Vector3d axis = direction(joints, i, new Vector3d());
            final double give = joints[i + 1].distance(joints[i]) - PITCH;
            stretch = Math.max(stretch, give);
            squash = Math.max(squash, -give);
            bend = Math.max(bend, before.angle(axis));
            before.set(axis);
            final Vector3d center = new Vector3d(joints[i]).add(joints[i + 1]).mul(0.5);
            turning.premul(new Quaterniond().rotationTo(previousAxis, axis)).normalize();
            previousAxis.set(axis);
            write(poses, i, center, turning);
            for (int k = -1; k <= 1 && !obstructed; k++) {
                obstructed = obstruction.blocks(new Vector3d(center).fma(k * SEGMENT_HALF_LENGTH * 0.9, axis));
            }
        }
        bend = Math.max(bend, before.angle(arrive));
        final Vector3d a = new Vector3d();
        final Vector3d b = new Vector3d();
        final Vector3d c = new Vector3d();
        final Vector3d d = new Vector3d();
        for (int i = 0; i < n; i++) {
            for (int j = i + 2; j < n; j++) {
                if (farApart(joints, i, j)) {
                    continue;
                }
                segmentEnds(joints, i, a, b);
                segmentEnds(joints, j, c, d);
                closestApart = Math.min(closestApart, closest(a, b, c, d, new Vector3d(), new Vector3d()));
            }
        }
        return new Attempt(poses, bend, stretch, squash, closestApart, obstructed);
    }
    //#endregion

    public static void write(final double[] poses, final int segment, final Vector3dc position, final Quaterniond orientation) {
        final int at = segment * 7;
        poses[at] = position.x();
        poses[at + 1] = position.y();
        poses[at + 2] = position.z();
        poses[at + 3] = orientation.x;
        poses[at + 4] = orientation.y;
        poses[at + 5] = orientation.z;
        poses[at + 6] = orientation.w;
    }

    public static Vector3d position(final double[] poses, final int segment, final Vector3d dest) {
        final int at = segment * 7;
        return dest.set(poses[at], poses[at + 1], poses[at + 2]);
    }

    public static Quaterniond orientation(final double[] poses, final int segment, final Quaterniond dest) {
        final int at = segment * 7;
        return dest.set(poses[at + 3], poses[at + 4], poses[at + 5], poses[at + 6]);
    }

    public static Vector3d segmentEnd(final double[] poses, final int segment, final int side, final Vector3d dest) {
        final Quaterniond orientation = orientation(poses, segment, new Quaterniond());
        final Vector3d offset = orientation.transform(new Vector3d(0.0, side * SEGMENT_HALF_LENGTH, 0.0));
        return position(poses, segment, dest).add(offset);
    }


    private FlexibleAugerShape() {
    }
}
