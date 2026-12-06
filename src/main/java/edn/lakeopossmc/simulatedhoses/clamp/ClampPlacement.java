package edn.lakeopossmc.simulatedhoses.clamp;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.simulated_team.simulated.content.blocks.rope.strand.server.RopeAttachment;
import dev.simulated_team.simulated.content.blocks.rope.strand.server.RopeAttachmentPoint;
import dev.simulated_team.simulated.content.blocks.rope.strand.server.ServerLevelRopeManager;
import dev.simulated_team.simulated.content.blocks.rope.strand.server.ServerRopeStrand;
import edn.lakeopossmc.simulatedhoses.HoseFeedback;
import edn.lakeopossmc.simulatedhoses.HoseItems;
import edn.lakeopossmc.simulatedhoses.HoseSoundEvents;
import edn.lakeopossmc.simulatedhoses.hose.HoseHolderBehavior;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;

import java.util.List;

// --- PLACING AND REMOVING CLAMPS, SERVER SIDE --- //
public final class ClampPlacement {

    private ClampPlacement() {
    }

    public static void place(final ServerPlayer player, final ClampPlacePacket request) {
        final ServerLevel level = player.serverLevel();
        final InteractionHand hand = clampHand(player);
        if (hand == null) {
            return;
        }

        //#region // --- THE HOSE --- //
        final ServerRopeStrand strand = ServerLevelRopeManager.getOrCreate(level).getStrand(request.strand());
        final HoseHolderBehavior owner = strand == null ? null : holderAt(level, strand.getAttachment(RopeAttachmentPoint.START));
        if (strand == null || owner == null || owner.getOwnedStrand() != strand || holderAt(level, strand.getAttachment(RopeAttachmentPoint.END)) == null) {
            refuse(player, "invalid");
            return;
        }
        final List<Vector3d> points = strand.getPoints();
        final int count = points.size();
        final int segment = request.segment();
        if (count < 2 || !HoseClamp.canPlace(segment, count, points.get(0).distance(points.get(1)), 0.0)) {
            refuse(player, "near_end");
            return;
        }
        final Vector3d hoseSpot = new Vector3d(points.get(segment)).lerp(points.get(segment + 1), 0.5);
        if (strand.getUUID().equals(owner.getClampedStrand())) {
            for (final HoseClamp other : owner.getClamps()) {
                if (Math.abs(other.segment(count) - segment) < HoseClamps.HOSE_SPACING) {
                    refuse(player, "too_close");
                    return;
                }
            }
        }
        //#endregion

        //#region // --- THE SURFACE --- //
        final Vec3 point = request.point();
        if (!level.isLoaded(request.support()) || !ClampPose.isOnFace(level, request.support(), request.face(), point)) {
            refuse(player, "invalid");
            return;
        }
        final BlockState supportState = level.getBlockState(request.support());
        if (supportState.isAir() || supportState.getCollisionShape(level, request.support()).isEmpty()) {
            refuse(player, "invalid");
            return;
        }
        final SubLevel subLevel = Sable.HELPER.getContaining(level, request.support());
        final HoseClamp.Placed placed = HoseClamp.place(subLevel == null ? null : subLevel.logicalPose(), point, request.face(), request.angle());
        //#endregion

        //#region // --- RULES --- //
        final double reach = player.blockInteractionRange() + ClampPose.PLAYER_REACH_SLACK;
        final Vec3 eye = player.getEyePosition();
        if (placed.center().distanceSquared(eye.x, eye.y, eye.z) > reach * reach) {
            refuse(player, "invalid");
            return;
        }
        if (placed.center().distance(hoseSpot) > ClampPose.MAX_HOSE_REACH) {
            refuse(player, "invalid");
            return;
        }
        //#endregion

        final Vector3d first = points.get(segment);
        final boolean flipped = placed.cushion(true).distanceSquared(first) < placed.cushion(false).distanceSquared(first);
        final HoseClamp clamp = new HoseClamp(level.random.nextInt(), count - 1 - segment, request.support(), point, request.face(), request.angle(), flipped,
                ClampColors.of(player.getItemInHand(hand)));
        owner.addClamp(clamp, strand.getUUID());

        if (!player.hasInfiniteMaterials()) {
            player.getItemInHand(hand).shrink(1);
        }
        final Vector3d at = placed.center();
        level.playSound(null, at.x, at.y, at.z, HoseSoundEvents.CLAMP_PLACE.get(), SoundSource.BLOCKS, 2.0F, 1.1F);
    }

    public static void breakClamp(final ServerPlayer player, final ClampBreakPacket request) {
        final ServerLevel level = player.serverLevel();
        if (!level.isLoaded(request.owner()) || player.isSpectator()) {
            return;
        }
        final HoseHolderBehavior owner = HoseHolderBehavior.get(level, request.owner());
        if (owner == null) {
            return;
        }
        for (final HoseClamp clamp : owner.getClamps()) {
            if (clamp.id != request.clamp()) {
                continue;
            }
            final double reach = player.blockInteractionRange() + ClampPose.PLAYER_REACH_SLACK;
            final Vec3 eye = player.getEyePosition();
            if (clamp.placed(level).center().distanceSquared(eye.x, eye.y, eye.z) > reach * reach) {
                return;
            }
            owner.removeClamp(clamp.id);
            HoseClamps.popOff(level, clamp, player);
            return;
        }
    }

    public static void dye(final ServerPlayer player, final ClampDyePacket request) {
        final ServerLevel level = player.serverLevel();
        final ItemStack stack = player.getItemInHand(request.hand());
        if (!level.isLoaded(request.owner()) || !(stack.getItem() instanceof final DyeItem dye)) {
            return;
        }
        final HoseHolderBehavior owner = HoseHolderBehavior.get(level, request.owner());
        if (owner == null) {
            return;
        }
        for (final HoseClamp clamp : owner.getClamps()) {
            if (clamp.id != request.clamp()) {
                continue;
            }
            final double reach = player.blockInteractionRange() + ClampPose.PLAYER_REACH_SLACK;
            final Vec3 eye = player.getEyePosition();
            final Vector3d at = clamp.placed(level).center();
            if (at.distanceSquared(eye.x, eye.y, eye.z) > reach * reach || clamp.color == dye.getDyeColor()) {
                return;
            }
            clamp.color = dye.getDyeColor();
            owner.clampsChanged();
            usedDye(player, stack, level, at);
            return;
        }
    }

    static void usedDye(final ServerPlayer player, final ItemStack stack, final ServerLevel level, final Vector3d at) {
        if (!player.hasInfiniteMaterials()) {
            stack.shrink(1);
        }
        level.playSound(null, at.x, at.y, at.z, SoundEvents.DYE_USE, SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    @Nullable
    static HoseHolderBehavior holderAt(final ServerLevel level, @Nullable final RopeAttachment attachment) {
        return attachment == null ? null : HoseHolderBehavior.get(level, attachment.blockAttachment());
    }

    @Nullable
    private static InteractionHand clampHand(final ServerPlayer player) {
        for (final InteractionHand hand : InteractionHand.values()) {
            final ItemStack stack = player.getItemInHand(hand);
            if (stack.is(HoseItems.CLAMP.get())) {
                return hand;
            }
        }
        return null;
    }

    private static void refuse(final ServerPlayer player, final String reason) {
        HoseFeedback.showInvalidOperationMessage(player, "item.simulatedhoses.clamp." + reason);
    }
}
