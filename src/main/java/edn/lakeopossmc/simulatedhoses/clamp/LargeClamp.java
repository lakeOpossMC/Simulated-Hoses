package edn.lakeopossmc.simulatedhoses.clamp;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

// --- ONE CLAMP ON AN AUGER --- //
public final class LargeClamp {
    public final int id;
    public final int segment;
    public final BlockPos support;
    public final Vec3 mount;
    public final Direction face;
    public final float angle;
    public DyeColor color;
    public int strained;
    public int sentLoad;

    public LargeClamp(final int id, final int segment, final BlockPos support, final Vec3 mount, final Direction face, final float angle, final DyeColor color) {
        this.id = id;
        this.segment = segment;
        this.support = support.immutable();
        this.mount = mount;
        this.face = face;
        this.angle = angle;
        this.color = color;
    }

    public LargeClamp moved(final BlockPos support, final Vec3 mount, final Direction face, final float angle) {
        return new LargeClamp(this.id, this.segment, support, mount, face, angle, this.color);
    }

    public LargeClamp shifted(final int shift) {
        return new LargeClamp(this.id, this.segment + shift, this.support, this.mount, this.face, this.angle, this.color);
    }

    //#region // --- WHERE IT IS --- //
    public HoseClamp.Placed local() {
        return HoseClamp.place(null, this.mount, this.face, this.angle, ClampPose.AUGER_CENTER);
    }

    public HoseClamp.Placed placed(final Level level) {
        final SubLevel subLevel = Sable.HELPER.getContaining(level, this.support);
        final Pose3dc pose = subLevel == null ? null : subLevel instanceof final ClientSubLevel client ? client.renderPose() : subLevel.logicalPose();
        return HoseClamp.place(pose, this.mount, this.face, this.angle, ClampPose.AUGER_CENTER);
    }
    //#endregion

    //#region // --- SAVING --- //
    public CompoundTag save() {
        final CompoundTag tag = new CompoundTag();
        tag.putInt("Id", this.id);
        tag.putInt("Segment", this.segment);
        tag.put("Support", NbtUtils.writeBlockPos(this.support));
        tag.putDouble("X", this.mount.x);
        tag.putDouble("Y", this.mount.y);
        tag.putDouble("Z", this.mount.z);
        tag.putInt("Face", this.face.get3DDataValue());
        tag.putFloat("Angle", this.angle);
        tag.putString("Color", this.color.getSerializedName());
        return tag;
    }

    @Nullable
    public static LargeClamp load(final CompoundTag tag) {
        final BlockPos support = NbtUtils.readBlockPos(tag, "Support").orElse(null);
        if (support == null) {
            return null;
        }
        return new LargeClamp(tag.getInt("Id"), tag.getInt("Segment"), support, new Vec3(tag.getDouble("X"), tag.getDouble("Y"), tag.getDouble("Z")),
                Direction.from3DDataValue(tag.getInt("Face")), tag.getFloat("Angle"),
                tag.contains("Color") ? ClampColors.byName(tag.getString("Color")) : ClampColors.DEFAULT);
    }

    public static ListTag saveAll(final List<LargeClamp> clamps) {
        final ListTag list = new ListTag();
        for (final LargeClamp clamp : clamps) {
            list.add(clamp.save());
        }
        return list;
    }

    public static List<LargeClamp> loadAll(final ListTag list) {
        final List<LargeClamp> clamps = new ArrayList<>(list.size());
        for (final Tag tag : list) {
            final LargeClamp clamp = tag instanceof final CompoundTag compound ? load(compound) : null;
            if (clamp != null) {
                clamps.add(clamp);
            }
        }
        return clamps;
    }
    //#endregion
}
