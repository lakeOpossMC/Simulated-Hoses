package edn.lakeopossmc.simulatedhoses.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.AllBlocks;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.simulated_team.simulated.content.blocks.rope.strand.client.ClientRopePoint;
import dev.simulated_team.simulated.content.blocks.rope.strand.client.ClientRopeStrand;
import edn.lakeopossmc.simulatedhoses.clamp.ClampPose;
import edn.lakeopossmc.simulatedhoses.clamp.HoseClamp;
import edn.lakeopossmc.simulatedhoses.hose.HoseHolderBehavior;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3d;
import org.joml.Quaterniond;
import org.joml.Quaternionf;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// --- DRAWS CLAMPS ON THE HOSES THEY HOLD --- //
public final class ClampRenderer {
    private static final Vector3d BOX_MIN = new Vector3d(1.0 / 16.0, 4.75 / 16.0, 8.75 / 16.0);
    private static final Vector3d BOX_MAX = new Vector3d(15.0 / 16.0, 11.25 / 16.0, 1.0);
    private static final Vector3d AUGER_BOX_MIN = new Vector3d(0.0, 4.75 / 16.0, 6.75 / 16.0);
    private static final Vector3d AUGER_BOX_MAX = new Vector3d(1.0, 11.25 / 16.0, 1.0);
    private static final long FORGET_TICKS = 5;

    public record Seen(BlockPos owner, @Nullable UUID auger, int id, Vector3d center, Quaterniond orientation, long tick) {
    }

    public record Picked(BlockPos owner, @Nullable UUID auger, int id, double distance) {
    }

    private static final Map<Long, Seen> SEEN = new HashMap<>();

    private ClampRenderer() {
    }

    public static void renderOnHose(final Level level, final BlockPos ownerPos, final HoseHolderBehavior holder, final ClientRopeStrand strand, final float partialTick,
                                    @Nullable final Pose3dc containingPose, final PoseStack ps, final MultiBufferSource buffer) {
        final List<HoseClamp> clamps = holder.getClamps();
        if (clamps.isEmpty() || !strand.getUuid().equals(holder.getClampedStrand())) {
            return;
        }
        final List<ClientRopePoint> points = strand.getPoints();
        final int count = points.size();
        final VertexConsumer vb = buffer.getBuffer(RenderType.cutout());

        for (final HoseClamp clamp : clamps) {
            final int segment = clamp.segment(count);
            if (!HoseClamp.canHold(segment, count) || ClampPose.supportMissing(level, clamp.support)) {
                continue;
            }
            final HoseClamp.Placed placed = clamp.placed(level);
            final Vector3d center = new Vector3d(placed.center());
            final Quaterniond orientation = new Quaterniond(placed.orientation());
            note(ownerPos, clamp.id, center, orientation, level.getGameTime());

            final int light = LevelRenderer.getLightColor(level, BlockPos.containing(center.x, center.y, center.z));
            final Quaterniond drawn = new Quaterniond(orientation);
            if (containingPose != null) {
                containingPose.transformPositionInverse(center);
                drawn.premul(new Quaterniond(containingPose.orientation()).conjugate());
            }
            ps.pushPose();
            ps.translate(center.x - ownerPos.getX(), center.y - ownerPos.getY(), center.z - ownerPos.getZ());
            ps.mulPose(new Quaternionf(drawn));
            ps.translate(-ClampPose.HOSE_CENTER.x(), -ClampPose.HOSE_CENTER.y(), -ClampPose.HOSE_CENTER.z());
            final int tint = ClampStrain.tint(ownerPos, null, clamp.id, partialTick);
            CachedBuffers.partial(HosePartialModels.clamp(clamp.color), AllBlocks.ROPE.getDefaultState()).light(light)
                    .color(tint >> 16 & 0xFF, tint >> 8 & 0xFF, tint & 0xFF, 255).renderInto(ps, vb);
            ps.popPose();
        }
    }

    public record Clamped(List<Vector3d> positions, Quaternionf[] knots) {
    }

    public static Clamped clampedPositions(final Level level, final HoseHolderBehavior holder, final ClientRopeStrand strand, final float partialTick) {
        final List<ClientRopePoint> points = strand.getPoints();
        final List<Vector3d> positions = new ArrayList<>(points.size());
        for (final ClientRopePoint point : points) {
            positions.add(point.renderPos(partialTick, new Vector3d()));
        }
        final int count = positions.size();
        final Quaternionf[] knots = new Quaternionf[count];
        if (holder.getClamps().isEmpty() || !strand.getUuid().equals(holder.getClampedStrand())) {
            return new Clamped(positions, knots);
        }
        for (final HoseClamp clamp : holder.getClamps()) {
            final int segment = clamp.segment(count);
            if (!HoseClamp.canHold(segment, count) || ClampPose.supportMissing(level, clamp.support)) {
                continue;
            }
            final HoseClamp.Placed placed = clamp.placed(level);
            positions.get(segment).set(placed.cushion(clamp.flipped));
            positions.get(segment + 1).set(placed.cushion(!clamp.flipped));
            final Quaternionf square = new Quaternionf(placed.orientation());
            knots[segment] = square;
            knots[segment + 1] = square;
        }
        return new Clamped(positions, knots);
    }

    //#region // --- PICKING --- //
    private static void note(final BlockPos owner, final int id, final Vector3d center, final Quaterniond orientation, final long tick) {
        SEEN.put(owner.asLong() * 31L + id, new Seen(owner.immutable(), null, id, new Vector3d(center), new Quaterniond(orientation), tick));
    }

    public static void noteAuger(final UUID auger, final int id, final Vector3d center, final Quaterniond orientation, final long tick) {
        SEEN.put(auger.getMostSignificantBits() ^ auger.getLeastSignificantBits() * 31L + id,
                new Seen(BlockPos.ZERO, auger, id, new Vector3d(center), new Quaterniond(orientation), tick));
    }

    public static void clientReset() {
        SEEN.clear();
    }

    public static Iterable<Seen> seen() {
        return List.copyOf(SEEN.values());
    }

    @Nullable
    public static Picked pick(final Minecraft minecraft, final double reach) {
        if (minecraft.player == null || minecraft.level == null || SEEN.isEmpty()) {
            return null;
        }
        final long now = minecraft.level.getGameTime();
        final Vec3 eye = minecraft.player.getEyePosition();
        final Vec3 look = minecraft.player.getViewVector(1.0F);
        Picked best = null;
        final Iterator<Seen> it = SEEN.values().iterator();
        while (it.hasNext()) {
            final Seen seen = it.next();
            if (now - seen.tick() > FORGET_TICKS || now < seen.tick()) {
                it.remove();
                continue;
            }
            final Quaterniond inverse = new Quaterniond(seen.orientation()).conjugate();
            final boolean auger = seen.auger() != null;
            final Vector3d origin = inverse.transform(new Vector3d(eye.x, eye.y, eye.z).sub(seen.center()))
                    .add(auger ? ClampPose.AUGER_CENTER : ClampPose.HOSE_CENTER);
            final Vector3d direction = inverse.transform(new Vector3d(look.x, look.y, look.z));
            final double distance = auger ? throughBox(origin, direction, AUGER_BOX_MIN, AUGER_BOX_MAX) : throughBox(origin, direction, BOX_MIN, BOX_MAX);
            if (distance >= 0.0 && distance <= reach && (best == null || distance < best.distance())) {
                best = new Picked(seen.owner(), seen.auger(), seen.id(), distance);
            }
        }
        return best;
    }

    private static double throughBox(final Vector3d origin, final Vector3d direction, final Vector3d boxMin, final Vector3d boxMax) {
        double near = 0.0;
        double far = Double.MAX_VALUE;
        for (int axis = 0; axis < 3; axis++) {
            final double o = origin.get(axis);
            final double d = direction.get(axis);
            final double min = boxMin.get(axis);
            final double max = boxMax.get(axis);
            if (Math.abs(d) < 1.0E-9) {
                if (o < min || o > max) {
                    return -1.0;
                }
                continue;
            }
            double t0 = (min - o) / d;
            double t1 = (max - o) / d;
            if (t0 > t1) {
                final double swap = t0;
                t0 = t1;
                t1 = swap;
            }
            near = Math.max(near, t0);
            far = Math.min(far, t1);
            if (near > far) {
                return -1.0;
            }
        }
        return near;
    }
    //#endregion
}
