package edn.lakeopossmc.simulatedhoses.clamp;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.SubLevel;
import edn.lakeopossmc.simulatedhoses.HoseFeedback;
import edn.lakeopossmc.simulatedhoses.HoseItems;
import edn.lakeopossmc.simulatedhoses.HoseSoundEvents;
import edn.lakeopossmc.simulatedhoses.auger.FlexibleAuger;
import edn.lakeopossmc.simulatedhoses.auger.FlexibleAugers;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;

// --- PLACING AND REMOVING LARGE CLAMPS, SERVER SIDE --- //
public final class LargeClamps {

    private LargeClamps() {
    }

    public static void place(final ServerPlayer player, final ClampPlacePacket request) {
        final ServerLevel level = player.serverLevel();
        final InteractionHand hand = clampHand(player);
        if (hand == null) {
            return;
        }
        final FlexibleAugers augers = FlexibleAugers.get(level);
        final FlexibleAuger auger = augers.byId(request.strand());
        final int segment = request.segment();
        if (auger == null || segment < 0 || segment >= auger.segments) {
            refuse(player, "invalid");
            return;
        }
        for (final LargeClamp other : auger.clamps) {
            if (Math.abs(other.segment - segment) < HoseClamps.AUGER_SPACING) {
                refuse(player, "too_close");
                return;
            }
        }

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
        final HoseClamp.Placed placed = HoseClamp.place(subLevel == null ? null : subLevel.logicalPose(), point, request.face(), request.angle(), ClampPose.AUGER_CENTER);

        final double reach = player.blockInteractionRange() + ClampPose.PLAYER_REACH_SLACK;
        final Vec3 eye = player.getEyePosition();
        if (placed.center().distanceSquared(eye.x, eye.y, eye.z) > reach * reach) {
            refuse(player, "invalid");
            return;
        }
        if (placed.center().distance(auger.segmentCenter(segment, new Vector3d())) > ClampPose.MAX_AUGER_REACH) {
            refuse(player, "invalid");
            return;
        }

        augers.addClamp(auger, new LargeClamp(level.random.nextInt(), segment, request.support(), point, request.face(), request.angle(),
                ClampColors.of(player.getItemInHand(hand))));
        if (!player.hasInfiniteMaterials()) {
            player.getItemInHand(hand).shrink(1);
        }
        final Vector3d at = placed.center();
        level.playSound(null, at.x, at.y, at.z, HoseSoundEvents.CLAMP_PLACE.get(), SoundSource.BLOCKS, 2.0F, 0.9F);
    }

    public static void breakClamp(final ServerPlayer player, final ClampBreakPacket request) {
        final ServerLevel level = player.serverLevel();
        if (player.isSpectator()) {
            return;
        }
        final FlexibleAugers augers = FlexibleAugers.get(level);
        final FlexibleAuger auger = augers.byId(request.auger());
        if (auger == null) {
            return;
        }
        for (final LargeClamp clamp : auger.clamps) {
            if (clamp.id != request.clamp()) {
                continue;
            }
            final double reach = player.blockInteractionRange() + ClampPose.PLAYER_REACH_SLACK;
            final Vec3 eye = player.getEyePosition();
            if (clamp.placed(level).center().distanceSquared(eye.x, eye.y, eye.z) > reach * reach) {
                return;
            }
            augers.removeClamp(auger, clamp.id);
            popOff(level, clamp, player);
            return;
        }
    }

    // * Dye used on a placed clamp recolours its cushions
    public static void dye(final ServerPlayer player, final ClampDyePacket request) {
        final ServerLevel level = player.serverLevel();
        final ItemStack stack = player.getItemInHand(request.hand());
        if (!(stack.getItem() instanceof final DyeItem dye)) {
            return;
        }
        final FlexibleAugers augers = FlexibleAugers.get(level);
        final FlexibleAuger auger = augers.byId(request.auger());
        if (auger == null) {
            return;
        }
        for (final LargeClamp clamp : auger.clamps) {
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
            augers.clampRecoloured(auger);
            ClampPlacement.usedDye(player, stack, level, at);
            return;
        }
    }

    // * Drops the clamp where it was
    public static void popOff(final Level level, final LargeClamp clamp, @Nullable final Player player) {
        popOff(level, clamp, clamp.placed(level).center(), player);
    }

    public static void popOff(final Level level, final LargeClamp clamp, final Vector3d at, @Nullable final Player player) {
        level.playSound(null, at.x, at.y, at.z, HoseSoundEvents.CLAMP_BREAK.get(), SoundSource.BLOCKS, 2.0F, 0.9F);
        final ItemStack stack = ClampColors.stack(HoseItems.LARGE_CLAMP.get(), clamp.color);
        if (player != null) {
            if (!player.hasInfiniteMaterials()) {
                player.getInventory().placeItemBackInInventory(stack);
            }
            return;
        }
        level.addFreshEntity(new ItemEntity(level, at.x, at.y, at.z, stack));
    }

    public static void rip(final Level level, final LargeClamp clamp) {
        final Vector3d at = clamp.placed(level).center();
        level.playSound(null, at.x, at.y, at.z, HoseSoundEvents.CLAMP_SNAP.get(), SoundSource.BLOCKS, 2.0F, 0.9F);
        level.addFreshEntity(new ItemEntity(level, at.x, at.y, at.z, ClampColors.stack(HoseItems.LARGE_CLAMP.get(), clamp.color)));
    }

    @Nullable
    private static InteractionHand clampHand(final ServerPlayer player) {
        for (final InteractionHand hand : InteractionHand.values()) {
            if (player.getItemInHand(hand).is(HoseItems.LARGE_CLAMP.get())) {
                return hand;
            }
        }
        return null;
    }

    private static void refuse(final ServerPlayer player, final String reason) {
        HoseFeedback.showInvalidOperationMessage(player, "item.simulatedhoses.clamp." + reason);
    }
}
