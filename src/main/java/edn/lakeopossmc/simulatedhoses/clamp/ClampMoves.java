package edn.lakeopossmc.simulatedhoses.clamp;

import com.mojang.logging.LogUtils;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import edn.lakeopossmc.simulatedhoses.auger.FlexibleAugers;
import edn.lakeopossmc.simulatedhoses.hose.HoseHolderBehavior;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import org.slf4j.Logger;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

// --- CLAMPS FOLLOWING THEIR BLOCKS --- //
public final class ClampMoves {
    private static final Logger LOGGER = LogUtils.getLogger();

    private ClampMoves() {
    }

    public static void beforeMove(final ServerLevel level, final SubLevelAssemblyHelper.AssemblyTransform transform, final Iterable<BlockPos> blocks) {
        try {
            if (transform.getLevel() != level) {
                return;
            }
            final Set<BlockPos> moving = new HashSet<>();
            for (final BlockPos pos : blocks) {
                moving.add(pos.immutable());
            }
            if (moving.isEmpty()) {
                return;
            }
            final Move move = new Move(transform);
            moveHoseClamps(level, moving, move);
            FlexibleAugers.get(level).moveClamps(moving::contains,
                    clamp -> clamp.moved(move.pos(clamp.support), move.point(clamp.mount), move.face(clamp.face), move.angle(clamp.face, clamp.angle)));
        } catch (final Exception e) {
            LOGGER.error("Couldn't move clamps with their blocks", e);
        }
    }

    private static void moveHoseClamps(final ServerLevel level, final Set<BlockPos> moving, final Move move) {
        for (final HoseHolderBehavior holder : HoseClamps.tracked()) {
            final BlockEntity blockEntity = holder.blockEntity;
            if (blockEntity.isRemoved() || blockEntity.getLevel() != level || holder.getClamps().isEmpty()) {
                continue;
            }
            final BlockPos owner = blockEntity.getBlockPos();
            final boolean ownerMoves = moving.contains(owner);
            final List<HoseClamp> clamps = holder.getClamps();
            boolean changed = false;
            for (int i = 0; i < clamps.size(); i++) {
                final HoseClamp clamp = clamps.get(i);
                final boolean supportMoves = moving.contains(clamp.support);
                if (!ownerMoves && !supportMoves) {
                    continue;
                }
                BlockPos support = supportMoves ? move.pos(clamp.support) : clamp.support;
                Vec3 mount = supportMoves ? move.point(clamp.mount) : clamp.mount;
                final Direction face = supportMoves ? move.face(clamp.face) : clamp.face;
                final float angle = supportMoves ? move.angle(clamp.face, clamp.angle) : clamp.angle;
                if (ownerMoves) {
                    final BlockPos ownerAfter = move.pos(owner);
                    support = owner.offset(support.subtract(ownerAfter));
                    mount = mount.subtract(Vec3.atLowerCornerOf(ownerAfter)).add(Vec3.atLowerCornerOf(owner));
                }
                clamps.set(i, clamp.moved(support, mount, face, angle));
                changed = true;
            }
            if (changed && !ownerMoves) {
                holder.clampsChanged();
                HoseClamps.rebuild(holder);
            }
        }
    }

    private static final class Move {
        private final SubLevelAssemblyHelper.AssemblyTransform transform;
        private final Vec3 origin;

        private Move(final SubLevelAssemblyHelper.AssemblyTransform transform) {
            this.transform = transform;
            this.origin = transform.apply(Vec3.ZERO);
        }

        private BlockPos pos(final BlockPos pos) {
            return this.transform.apply(pos);
        }

        private Vec3 point(final Vec3 point) {
            return this.transform.apply(point);
        }

        private Vec3 direction(final double x, final double y, final double z) {
            return this.transform.apply(new Vec3(x, y, z)).subtract(this.origin);
        }

        private Direction face(final Direction face) {
            final Vec3 normal = this.direction(face.getStepX(), face.getStepY(), face.getStepZ());
            return Direction.getNearest(normal.x, normal.y, normal.z);
        }

        private float angle(final Direction face, final float angle) {
            final Vector3d along = ClampPose.axis(face, angle);
            final Vec3 turned = this.direction(along.x, along.y, along.z);
            return (float) ClampPose.angleOf(this.face(face), new Vector3d(turned.x, turned.y, turned.z));
        }
    }
}
