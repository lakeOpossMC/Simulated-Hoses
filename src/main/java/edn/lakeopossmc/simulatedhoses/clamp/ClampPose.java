package edn.lakeopossmc.simulatedhoses.clamp;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Matrix3d;
import org.joml.Quaterniond;
import org.joml.Vector2i;
import org.joml.Vector3d;
import org.joml.Vector3dc;

// --- WHERE AND HOW A CLAMP SITS --- //
public final class ClampPose {
    public static final double MAX_HOSE_REACH = 2.0;
    public static final double PLAYER_REACH_SLACK = 1.0;

    public static final Vector3dc HOSE_CENTER = new Vector3d(0.5, 0.5, 0.75);
    public static final Vector3dc AUGER_CENTER = new Vector3d(0.5, 0.5, 11.0 / 16.0);
    public static final double MAX_AUGER_REACH = 1.5;
    public static final Vector3dc BACK_CENTER = new Vector3d(0.5, 0.5, 1.0);
    public static final Vector3dc THROUGH_BOTTOM = new Vector3d(0.5, 4.75 / 16.0, 0.75);
    public static final Vector3dc THROUGH_TOP = new Vector3d(0.5, 11.25 / 16.0, 0.75);
    public static final double SNAP_ANGLE = Math.PI / 8.0;
    public static final double STRAIGHT_ANGLE = Math.PI / 2.0;

    private ClampPose() {
    }

    public static boolean supportMissing(final Level level, final BlockPos support) {
        final SubLevelContainer container = SubLevelContainer.getContainer(level);
        return container != null && container.inBounds(support) && Sable.HELPER.getContaining(level, support) == null;
    }

    // * The sub-level holding the support was destroyed
    public static boolean supportGone(final ServerLevel level, final BlockPos support) {
        if (!supportMissing(level, support)) {
            return false;
        }
        final SubLevelContainer container = SubLevelContainer.getContainer(level);
        final Vector2i origin = container.getOrigin();
        final int plotX = (SectionPos.blockToSectionCoord(support.getX()) >> container.getLogPlotSize()) - origin.x;
        final int plotZ = (SectionPos.blockToSectionCoord(support.getZ()) >> container.getLogPlotSize()) - origin.y;
        return !container.getOccupancy().get(container.getIndex(plotX, plotZ));
    }

    public static Vector3d normal(final Direction face) {
        return new Vector3d(face.getStepX(), face.getStepY(), face.getStepZ());
    }

    public static Vector3d reference(final Direction face) {
        return face.getAxis() == Direction.Axis.Y ? new Vector3d(0.0, 0.0, -1.0) : new Vector3d(0.0, 1.0, 0.0);
    }

    public static Vector3d axis(final Direction face, final double angle) {
        final Vector3d n = normal(face);
        return new Quaterniond().rotateAxis(angle, n.x, n.y, n.z).transform(reference(face));
    }

    public static double snapAngle(final double angle, final double step) {
        return Math.round(angle / step) * step;
    }

    public static double angleOf(final Direction face, final Vector3dc along) {
        final Vector3d reference = reference(face);
        final Vector3d cross = reference.cross(along, new Vector3d());
        return Math.atan2(cross.dot(normal(face)), reference.dot(along));
    }

    public static Quaterniond orientation(final Direction face, final double angle) {
        final Vector3d y = axis(face, angle);
        final Vector3d z = normal(face).negate();
        final Vector3d x = y.cross(z, new Vector3d());
        return new Quaterniond().setFromNormalized(new Matrix3d(x, y, z));
    }

    //#region // --- POINTS ON A FACE --- //
    private static final double ON_FACE = 1.0E-3;

    public static AABB faceBox(final BlockGetter level, final BlockPos support, final Direction face, final Vec3 hit) {
        AABB best = null;
        double bestGap = Double.MAX_VALUE;
        for (final AABB local : shapeOf(level, support).toAabbs()) {
            final AABB box = local.move(support);
            if (!withinFace(box, face, hit, ON_FACE)) {
                continue;
            }
            final double gap = Math.abs(along(hit, face) - plane(box, face));
            if (gap < bestGap) {
                bestGap = gap;
                best = box;
            }
        }
        return best != null ? best : new AABB(support);
    }

    public static boolean isOnFace(final BlockGetter level, final BlockPos support, final Direction face, final Vec3 point) {
        for (final AABB local : shapeOf(level, support).toAabbs()) {
            final AABB box = local.move(support);
            if (withinFace(box, face, point, ON_FACE) && Math.abs(along(point, face) - plane(box, face)) < ON_FACE) {
                return true;
            }
        }
        return false;
    }

    private static VoxelShape shapeOf(final BlockGetter level, final BlockPos support) {
        final VoxelShape shape = level.getBlockState(support).getShape(level, support);
        return shape.isEmpty() ? Shapes.block() : shape;
    }

    private static double along(final Vec3 point, final Direction face) {
        return point.get(face.getAxis()) * face.getAxisDirection().getStep();
    }

    private static double plane(final AABB box, final Direction face) {
        return (face.getAxisDirection() == Direction.AxisDirection.POSITIVE ? box.max(face.getAxis()) : box.min(face.getAxis()))
                * face.getAxisDirection().getStep();
    }

    private static boolean withinFace(final AABB box, final Direction face, final Vec3 point, final double margin) {
        for (final Direction.Axis axis : Direction.Axis.values()) {
            if (axis != face.getAxis() && (point.get(axis) < box.min(axis) - margin || point.get(axis) > box.max(axis) + margin)) {
                return false;
            }
        }
        return true;
    }

    private static Vector3d faceCenter(final AABB box, final Direction face) {
        final Vec3 middle = box.getCenter();
        final Vector3d center = new Vector3d(middle.x, middle.y, middle.z);
        final double half = box.max(face.getAxis()) - box.min(face.getAxis());
        return center.fma(half / 2.0, normal(face));
    }

    private static double halfSpan(final AABB box, final Vector3d direction) {
        return (Math.abs(direction.x) * box.getXsize() + Math.abs(direction.y) * box.getYsize() + Math.abs(direction.z) * box.getZsize()) / 2.0;
    }

    public static Vec3 onFace(final AABB box, final Direction face, final Vec3 hit) {
        final Vector3d center = faceCenter(box, face);
        final Vector3d u = reference(face);
        final Vector3d v = normal(face).cross(u, new Vector3d());
        final double spanU = halfSpan(box, u);
        final double spanV = halfSpan(box, v);
        final Vector3d offset = new Vector3d(hit.x, hit.y, hit.z).sub(center);
        final double alongU = Mth.clamp(offset.dot(u), -spanU, spanU);
        final double alongV = Mth.clamp(offset.dot(v), -spanV, spanV);
        final Vector3d point = center.fma(alongU, u).fma(alongV, v);
        return new Vec3(point.x, point.y, point.z);
    }

    public static Vec3 snap(final AABB box, final Direction face, final Vec3 hit) {
        final Vector3d center = faceCenter(box, face);
        final Vector3d u = reference(face);
        final Vector3d v = normal(face).cross(u, new Vector3d());
        final double spanU = halfSpan(box, u);
        final double spanV = halfSpan(box, v);
        final Vector3d target = new Vector3d(hit.x, hit.y, hit.z);
        Vector3d best = center;
        double bestDistance = Double.MAX_VALUE;
        for (int i = -1; i <= 1; i++) {
            for (int j = -1; j <= 1; j++) {
                final Vector3d candidate = new Vector3d(center).fma(spanU * i, u).fma(spanV * j, v);
                final double distance = candidate.distanceSquared(target);
                if (distance < bestDistance) {
                    bestDistance = distance;
                    best = candidate;
                }
            }
        }
        return new Vec3(best.x, best.y, best.z);
    }
    //#endregion
}
