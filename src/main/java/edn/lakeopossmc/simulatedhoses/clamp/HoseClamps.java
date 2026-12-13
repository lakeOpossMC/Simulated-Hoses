package edn.lakeopossmc.simulatedhoses.clamp;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import dev.simulated_team.simulated.content.blocks.rope.strand.server.ServerRopeStrand;
import edn.lakeopossmc.simulatedhoses.HoseConfig;
import edn.lakeopossmc.simulatedhoses.HoseItems;
import edn.lakeopossmc.simulatedhoses.HoseSoundEvents;
import edn.lakeopossmc.simulatedhoses.hose.HoseHolderBehavior;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

// --- CLAMPED HOSES --- //
public final class HoseClamps {
    public static final int HOSE_SPACING = 2;
    public static final int AUGER_SPACING = 1;

    private static final int RETRY_TICKS = 20;
    private static final double FLIP_MARGIN = 0.25;
    private static final double STRAIN_RANGE = 96.0;

    private static final Set<HoseHolderBehavior> REBUILD = Collections.newSetFromMap(new WeakHashMap<>());
    private static final Set<HoseHolderBehavior> CLAMPED = Collections.newSetFromMap(new WeakHashMap<>());
    private static final Map<HoseHolderBehavior, Integer> SETTLING = new WeakHashMap<>();
    private static final int SETTLE_TICKS = 10;

    private HoseClamps() {
    }

    //#region // --- BUILDING --- //
    public static ClampedRope.Source source(final HoseHolderBehavior holder) {
        return pointCount -> {
            if (!(holder.blockEntity.getLevel() instanceof final ServerLevel level) || holder.getClamps().isEmpty()) {
                return List.of();
            }
            final ServerRopeStrand strand = holder.getOwnedStrand();
            if (strand == null || !strand.getUUID().equals(holder.getClampedStrand())) {
                return List.of();
            }
            final List<HoseClamp> clamps = new ArrayList<>(holder.getClamps());
            clamps.sort(Comparator.comparingInt(clamp -> clamp.segment(pointCount)));
            final List<ClampedRope.Joint> joints = new ArrayList<>(clamps.size());
            int last = 0;
            for (final HoseClamp clamp : clamps) {
                final int segment = clamp.segment(pointCount);
                if (!HoseClamp.canHold(segment, pointCount) || (!joints.isEmpty() && segment - last < HOSE_SPACING)) {
                    continue;
                }
                joints.add(clamp.joint(level, segment));
                last = segment;
            }
            return joints;
        };
    }

    public static void rebuild(final HoseHolderBehavior holder) {
        REBUILD.add(holder);
        SETTLING.put(holder, SETTLE_TICKS);
    }

    public static void track(final HoseHolderBehavior holder) {
        CLAMPED.add(holder);
    }

    public static List<HoseHolderBehavior> tracked() {
        return new ArrayList<>(CLAMPED);
    }

    public static void physicsTick(final SubLevelPhysicsSystem physicsSystem, final double timeStep) {
        if (REBUILD.isEmpty()) {
            return;
        }
        final ServerLevel level = physicsSystem.getLevel();
        for (final HoseHolderBehavior holder : new ArrayList<>(REBUILD)) {
            if (holder.blockEntity.isRemoved()) {
                REBUILD.remove(holder);
                continue;
            }
            if (holder.blockEntity.getLevel() != level) {
                continue;
            }
            REBUILD.remove(holder);
            final ServerRopeStrand strand = holder.getOwnedStrand();
            if (strand == null || !strand.isActive()) {
                continue;
            }
            ((ClampedRope) strand).simulatedhoses$setClampSource(source(holder));
            strand.onRemoved();
            strand.onAddition(physicsSystem);
            strand.reattachConstraints(level);
        }
    }
    //#endregion

    //#region // --- EVERY GAME TICK --- //
    public static void serverTick(final ServerLevel level, final HoseHolderBehavior holder) {
        final ServerRopeStrand strand = holder.getOwnedStrand();
        if (!holder.ownsRope()) {
            dropAll(level, holder, null);
            return;
        }
        if (strand == null) {
            return;
        }
        if (!strand.getUUID().equals(holder.getClampedStrand())) {
            dropAll(level, holder, null);
            return;
        }

        final List<Vector3d> points = strand.getPoints();
        final int count = points.size();
        boolean changed = false;
        final Iterator<HoseClamp> it = holder.getClamps().iterator();
        while (it.hasNext()) {
            final HoseClamp clamp = it.next();
            boolean drop = !HoseClamp.canHold(clamp.segment(count), count);
            if (!drop && ClampPose.supportGone(level, clamp.support)) {
                it.remove();
                final int at = clamp.segment(count);
                popOff(level, clamp, new Vector3d(points.get(at)).add(points.get(at + 1)).mul(0.5), null);
                changed = true;
                continue;
            }
            if (!drop && level.isLoaded(clamp.support)) {
                final BlockState support = level.getBlockState(clamp.support);
                drop = support.getCollisionShape(level, clamp.support).isEmpty();
            }
            if (drop) {
                it.remove();
                popOff(level, clamp, null);
                changed = true;
                continue;
            }
            final int segment = clamp.segment(count);
            final Vector3d[] ends = clamp.ends(level);
            final Vector3d before = points.get(segment - 1);
            final Vector3d after = points.get(segment + 2);
            final double kept = before.distance(ends[0]) + after.distance(ends[1]);
            final double swapped = before.distance(ends[1]) + after.distance(ends[0]);
            if (swapped < kept - FLIP_MARGIN) {
                clamp.flipped = !clamp.flipped;
                changed = true;
            }
        }
        if (!changed && strand.isActive()) {
            changed = rip(level, holder, strand);
        }
        if (changed) {
            holder.clampsChanged();
            rebuild(holder);
        } else if (strand.isActive() && ((ClampedRope) strand).simulatedhoses$isMissingClamps() && level.getGameTime() % RETRY_TICKS == 0) {
            rebuild(holder);
        }
    }
    //#endregion

    private static boolean rip(final ServerLevel level, final HoseHolderBehavior holder, final ServerRopeStrand strand) {
        final List<Vector3d> points = strand.getPoints();
        final int count = points.size();
        final List<HoseClamp> clamps = new ArrayList<>(holder.getClamps());
        clamps.sort((a, b) -> Integer.compare(a.segment(count), b.segment(count)));
        final double ripStretch = HoseConfig.HOSE_SNAP_STRETCH.get() / 100.0;
        final double instantRipStretch = HoseConfig.HOSE_INSTANT_SNAP_STRETCH.get() / 100.0;
        final int ripTicks = HoseConfig.HOSE_SNAP_DELAY.get();
        final int settling = SETTLING.getOrDefault(holder, 0);
        if (settling > 0) {
            SETTLING.put(holder, settling - 1);
        }
        final boolean snaps = HoseConfig.CLAMPS_SNAP.get() && settling <= 0;
        HoseClamp worst = null;
        double worstStretch = 0.0;
        int from = 0;
        double previous = 0.0;
        double firstRest = Math.max(strand.getExtension(), 0.1);
        for (int i = 0; i <= clamps.size(); i++) {
            final int to = i < clamps.size() ? clamps.get(i).segment(count) : count - 1;
            final double stretch = stretch(points, from, to, firstRest);
            if (i > 0) {
                final HoseClamp clamp = clamps.get(i - 1);
                final double strain = Math.max(previous, stretch);
                clamp.strained = snaps && strain > ripStretch ? clamp.strained + 1 : 0;
                showStrain(level, holder.blockEntity.getBlockPos(), clamp, snaps ? strain / ripStretch : 0.0);
                if ((strain > instantRipStretch && clamp.strained >= 2 || clamp.strained >= ripTicks) && strain > worstStretch) {
                    worst = clamp;
                    worstStretch = strain;
                }
            }
            previous = stretch;
            if (i < clamps.size()) {
                from = clamps.get(i).segment(count) + 1;
                final Vector3d[] ends = clamps.get(i).ends(level);
                firstRest = ServerRopeStrand.SEGMENT_LENGTH + Math.max(0.0, ServerRopeStrand.SEGMENT_LENGTH - ends[0].distance(ends[1]));
            }
        }
        if (worst == null) {
            return false;
        }
        showStrain(level, holder.blockEntity.getBlockPos(), worst, 0.0);
        holder.getClamps().remove(worst);
        rip(level, worst);
        return true;
    }

    private static void showStrain(final ServerLevel level, final BlockPos owner, final HoseClamp clamp, final double load) {
        final int sent = ClampStrainPacket.quantize(load);
        if (sent == clamp.sentLoad) {
            return;
        }
        clamp.sentLoad = sent;
        final Vector3d at = clamp.placed(level).center();
        PacketDistributor.sendToPlayersNear(level, null, at.x, at.y, at.z, STRAIN_RANGE, new ClampStrainPacket(owner, ClampStrainPacket.NO_AUGER, clamp.id, sent));
    }

    private static double stretch(final List<Vector3d> points, final int a, final int b, final double firstRest) {
        double length = 0.0;
        double rest = 0.0;
        for (int i = a; i < b; i++) {
            length += points.get(i).distance(points.get(i + 1));
            rest += i == a ? firstRest : ServerRopeStrand.SEGMENT_LENGTH;
        }
        return rest <= 0.0 ? 0.0 : length / rest - 1.0;
    }

    //#region // --- LETTING GO --- //
    public static void supportRemoved(final ServerLevel level, final SubLevel subLevel) {
        for (final HoseHolderBehavior holder : tracked()) {
            if (holder.blockEntity.isRemoved() || holder.blockEntity.getLevel() != level) {
                continue;
            }
            boolean changed = false;
            for (final Iterator<HoseClamp> it = holder.getClamps().iterator(); it.hasNext(); ) {
                final HoseClamp clamp = it.next();
                if (Sable.HELPER.getContaining(level, clamp.support) == subLevel) {
                    it.remove();
                    popOff(level, clamp, null);
                    changed = true;
                }
            }
            if (changed) {
                holder.clampsChanged();
                rebuild(holder);
            }
        }
    }

    public static void rip(final Level level, final HoseClamp clamp) {
        final Vector3d at = clamp.placed(level).center();
        level.playSound(null, at.x, at.y, at.z, HoseSoundEvents.CLAMP_SNAP.get(), SoundSource.BLOCKS, 2.0F, 1.1F);
        level.addFreshEntity(new ItemEntity(level, at.x, at.y, at.z, ClampColors.stack(HoseItems.CLAMP.get(), clamp.color)));
    }

    public static void popOff(final Level level, final HoseClamp clamp, @Nullable final Player player) {
        popOff(level, clamp, clamp.placed(level).center(), player);
    }

    private static void popOff(final Level level, final HoseClamp clamp, final Vector3d at, @Nullable final Player player) {
        level.playSound(null, at.x, at.y, at.z, HoseSoundEvents.CLAMP_BREAK.get(), SoundSource.BLOCKS, 2.0F, 1.1F);
        final ItemStack stack = ClampColors.stack(HoseItems.CLAMP.get(), clamp.color);
        if (player != null) {
            if (!player.hasInfiniteMaterials()) {
                player.getInventory().placeItemBackInInventory(stack);
            }
            return;
        }
        level.addFreshEntity(new ItemEntity(level, at.x, at.y, at.z, stack));
    }

    public static void dropAll(final Level level, final HoseHolderBehavior holder, @Nullable final Player player) {
        if (holder.getClamps().isEmpty()) {
            return;
        }
        final boolean drops = player == null || !player.hasInfiniteMaterials();
        for (final HoseClamp clamp : holder.getClamps()) {
            if (drops) {
                popOff(level, clamp, null);
            }
        }
        holder.getClamps().clear();
        holder.clampsChanged();
        rebuild(holder);
    }
    //#endregion
}
