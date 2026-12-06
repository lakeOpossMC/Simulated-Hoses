package edn.lakeopossmc.simulatedhoses.clamp;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.joml.Vector3dc;

// --- ONE CLAMP ON A HOSE --- //
public final class HoseClamp {
    public final int id;
    public final int fromEnd;
    public final BlockPos support;
    public final Vec3 mount;
    public final Direction face;
    public final float angle;
    public boolean flipped;

    public DyeColor color;
    public int strained;
    public int sentLoad;

    public HoseClamp(final int id, final int fromEnd, final BlockPos support, final Vec3 mount, final Direction face, final float angle, final boolean flipped,
                     final DyeColor color) {
        this.id = id;
        this.fromEnd = fromEnd;
        this.support = support.immutable();
        this.mount = mount;
        this.face = face;
        this.angle = angle;
        this.flipped = flipped;
        this.color = color;
    }

    public HoseClamp moved(final BlockPos support, final Vec3 mount, final Direction face, final float angle) {
        return new HoseClamp(this.id, this.fromEnd, support, mount, face, angle, this.flipped, this.color);
    }

    public int segment(final int pointCount) {
        return pointCount - 1 - this.fromEnd;
    }

    public static final double MIN_FIRST_SEGMENT = 0.5;

    public static boolean canPlace(final int segment, final int pointCount, final double firstSegment, final double margin) {
        return canHold(segment, pointCount) && (segment > 1 || firstSegment >= MIN_FIRST_SEGMENT + margin);
    }

    public static boolean canHold(final int segment, final int pointCount) {
        return segment >= 1 && segment + 1 <= pointCount - 2;
    }

    //#region // --- WHERE IT IS --- //
    public record Placed(Vector3d center, Quaterniond orientation) {
        public Vector3d cushion(final boolean top) {
            final double y = (top ? ClampPose.THROUGH_TOP.y() : ClampPose.THROUGH_BOTTOM.y()) - ClampPose.HOSE_CENTER.y();
            return this.orientation.transform(new Vector3d(0.0, y, 0.0)).add(this.center);
        }
    }

    public static Placed place(@Nullable final Pose3dc supportPose, final Vec3 mount, final Direction face, final double angle) {
        return place(supportPose, mount, face, angle, ClampPose.HOSE_CENTER);
    }

    public static Placed place(@Nullable final Pose3dc supportPose, final Vec3 mount, final Direction face, final double angle, final Vector3dc lineCenter) {
        final Quaterniond local = ClampPose.orientation(face, angle);
        final Vector3d center = local.transform(new Vector3d(lineCenter).sub(ClampPose.BACK_CENTER)).add(mount.x, mount.y, mount.z);
        if (supportPose == null) {
            return new Placed(center, local);
        }
        supportPose.transformPosition(center);
        return new Placed(center, new Quaterniond(supportPose.orientation()).mul(local));
    }

    public ClampedRope.Joint joint(final ServerLevel level, final int segment) {
        final Placed local = place(null, this.mount, this.face, this.angle);
        final Vector3d first = local.cushion(this.flipped);
        final Vector3d second = local.cushion(!this.flipped);
        final SubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null || !container.inBounds(this.support)) {
            return new ClampedRope.Joint(segment, first, second, null, true);
        }
        final SubLevel subLevel = Sable.HELPER.getContaining(level, this.support);
        return subLevel instanceof final ServerSubLevel serverSubLevel
                ? new ClampedRope.Joint(segment, first, second, serverSubLevel, true)
                : new ClampedRope.Joint(segment, first, second, null, false);
    }

    public Placed placed(final Level level) {
        final SubLevel subLevel = Sable.HELPER.getContaining(level, this.support);
        final Pose3dc pose = subLevel == null ? null : subLevel instanceof final ClientSubLevel client ? client.renderPose() : subLevel.logicalPose();
        return place(pose, this.mount, this.face, this.angle);
    }

    public Vector3d[] ends(final Level level) {
        final Placed placed = this.placed(level);
        return new Vector3d[]{placed.cushion(this.flipped), placed.cushion(!this.flipped)};
    }
    //#endregion

    //#region // --- SAVING --- //
    public CompoundTag save(final BlockPos owner) {
        final CompoundTag tag = new CompoundTag();
        tag.putInt("Id", this.id);
        tag.putInt("FromEnd", this.fromEnd);
        tag.put("SupportOffset", NbtUtils.writeBlockPos(this.support.subtract(owner)));
        tag.putDouble("X", this.mount.x - owner.getX());
        tag.putDouble("Y", this.mount.y - owner.getY());
        tag.putDouble("Z", this.mount.z - owner.getZ());
        tag.putInt("Face", this.face.get3DDataValue());
        tag.putFloat("Angle", this.angle);
        tag.putBoolean("Flipped", this.flipped);
        tag.putString("Color", this.color.getSerializedName());
        return tag;
    }

    @Nullable
    public static HoseClamp load(final CompoundTag tag, final BlockPos owner) {
        final BlockPos offset = NbtUtils.readBlockPos(tag, "SupportOffset").orElse(null);
        if (offset == null) {
            return null;
        }
        return new HoseClamp(tag.getInt("Id"), tag.getInt("FromEnd"), owner.offset(offset),
                new Vec3(tag.getDouble("X") + owner.getX(), tag.getDouble("Y") + owner.getY(), tag.getDouble("Z") + owner.getZ()),
                Direction.from3DDataValue(tag.getInt("Face")), tag.getFloat("Angle"), tag.getBoolean("Flipped"),
                tag.contains("Color") ? ClampColors.byName(tag.getString("Color")) : ClampColors.DEFAULT);
    }
    //#endregion
}
