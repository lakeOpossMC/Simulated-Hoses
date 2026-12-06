package edn.lakeopossmc.simulatedhoses.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.AllKeys;
import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.CreateClient;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.simulated_team.simulated.content.blocks.rope.strand.client.ClientLevelRopeManager;
import dev.simulated_team.simulated.content.blocks.rope.strand.client.ClientRopePoint;
import dev.simulated_team.simulated.content.blocks.rope.strand.client.ClientRopeStrand;
import edn.lakeopossmc.simulatedhoses.HoseItems;
import edn.lakeopossmc.simulatedhoses.clamp.ClampBreakPacket;
import edn.lakeopossmc.simulatedhoses.clamp.ClampColors;
import edn.lakeopossmc.simulatedhoses.clamp.LargeClamp;
import edn.lakeopossmc.simulatedhoses.clamp.ClampItem;
import edn.lakeopossmc.simulatedhoses.clamp.HoseClamp;
import edn.lakeopossmc.simulatedhoses.clamp.HoseClamps;
import edn.lakeopossmc.simulatedhoses.hose.HoseHolderBehavior;
import edn.lakeopossmc.simulatedhoses.clamp.ClampDyePacket;
import edn.lakeopossmc.simulatedhoses.clamp.ClampPlacePacket;
import edn.lakeopossmc.simulatedhoses.clamp.ClampPose;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.CalculatePlayerTurnEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3d;
import org.joml.Quaterniond;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

// --- PLACING A CLAMP, CLIENT SIDE --- //
public final class ClampPlacementClient {
    private static final double TURN_PER_PIXEL = Math.toRadians(0.5);
    private static final double PREVIEW_MARGIN = 0.05;
    private static final int VALID_COLOR = 0x6BE06B;
    private static final int INVALID_COLOR = 0xFF5555;
    private static final int TARGET_LINE_COLOR = 0xFFFFFF;

    private record Selection(boolean auger, UUID line, int segment, BlockPos owner) {
    }

    private record Target(BlockPos support, Direction face, Vec3 point, double angle) {
    }

    @Nullable
    private static Selection selection;
    @Nullable
    private static Double turnedAngle;
    @Nullable
    private static Direction turnedFace;
    private static double lastMouseX = Double.NaN;
    @Nullable
    private static UUID aimedLine;
    private static boolean aimedFits;
    private static int aimedSegment = -1;
    private static BlockPos aimedOwner = BlockPos.ZERO;
    @Nullable
    private static String aimedProblem;
    private static boolean tipShowing;

    private ClampPlacementClient() {
    }

    @Nullable
    private static InteractionHand clampHand(final LocalPlayer player) {
        for (final InteractionHand hand : InteractionHand.values()) {
            if (isClamp(player.getItemInHand(hand))) {
                return hand;
            }
        }
        return null;
    }

    private static boolean isClamp(final ItemStack stack) {
        return stack.is(HoseItems.CLAMP.get()) || stack.is(HoseItems.LARGE_CLAMP.get());
    }

    private static boolean holdsLargeClamp(final LocalPlayer player) {
        final InteractionHand hand = clampHand(player);
        return hand != null && player.getItemInHand(hand).is(HoseItems.LARGE_CLAMP.get());
    }

    //#region // --- INVALID FLASH --- //
    @Nullable
    private static String flashKey;
    private static int flashTicks;

    private static void flash(final LocalPlayer player, final String key) {
        flashKey = key;
        flashTicks = 0;
        player.displayClientMessage(Component.translatable(key).withStyle(ChatFormatting.RED), true);
    }

    private static void tickFlash(@Nullable final LocalPlayer player) {
        if (flashKey == null) {
            return;
        }
        if (player == null) {
            flashKey = null;
            return;
        }
        flashTicks++;
        if (flashTicks == 2) {
            player.displayClientMessage(Component.translatable(flashKey).withStyle(ChatFormatting.WHITE), true);
            player.level().playLocalSound(player.getX(), player.getY(), player.getZ(), AllSoundEvents.DENY.getMainEvent(), SoundSource.PLAYERS, 1.0F, 0.5F, false);
        } else if (flashTicks >= 4) {
            player.displayClientMessage(Component.translatable(flashKey).withStyle(ChatFormatting.RED), true);
            flashKey = null;
        }
    }
    //#endregion

    private static void cancelled(final LocalPlayer player) {
        player.displayClientMessage(Component.translatable("item.simulatedhoses.clamp.cancelled").withStyle(ChatFormatting.GRAY), true);
        player.level().playSound(player, player.blockPosition(), SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 0.75F, 1.0F);
    }

    private static void clear() {
        selection = null;
        turnedAngle = null;
        turnedFace = null;
        lastMouseX = Double.NaN;
    }

    //#region // --- INPUT --- //
    public static void onInteract(final InputEvent.InteractionKeyMappingTriggered event) {
        final Minecraft minecraft = Minecraft.getInstance();
        final LocalPlayer player = minecraft.player;
        if (player == null) {
            return;
        }
        if (event.isAttack()) {
            punch(minecraft, event);
            return;
        }
        if (event.isUseItem() && player.getItemInHand(event.getHand()).getItem() instanceof DyeItem) {
            dye(minecraft, event);
            return;
        }
        if (!event.isUseItem() || !isClamp(player.getItemInHand(event.getHand()))) {
            return;
        }
        final boolean auger = player.getItemInHand(event.getHand()).is(HoseItems.LARGE_CLAMP.get());
        if (selection != null && selection.auger() != auger) {
            clear();
        }

        if (selection == null) {
            final LineGrabClientHandler.Hit hit = LineGrabClientHandler.pickForClamp(minecraft, !auger);
            if (hit == null || hit.auger() != auger) {
                final LineGrabClientHandler.Hit any = LineGrabClientHandler.pickForClamp(minecraft, false);
                if (any != null && any.auger() != auger) {
                    event.setCanceled(true);
                    event.setSwingHand(false);
                    flash(player, "item.simulatedhoses.clamp.invalid");
                }
                return;
            }
            event.setCanceled(true);
            event.setSwingHand(false);
            final String problem = problem(minecraft.level, auger, hit.line(), hit.index(), hit.owner());
            if (problem != null) {
                flash(player, "item.simulatedhoses.clamp." + problem);
                return;
            }
            selection = new Selection(auger, hit.line(), hit.index(), hit.owner());
            turnedAngle = null;
            turnedFace = null;
            player.swing(event.getHand());
            return;
        }

        event.setCanceled(true);
        event.setSwingHand(false);
        final Target target = target(minecraft);
        if (target == null || player.isShiftKeyDown()) {
            clear();
            cancelled(player);
            return;
        }
        final String problem = selectionProblem(minecraft.level);
        if (problem != null) {
            flash(player, "item.simulatedhoses.clamp." + problem);
            return;
        }
        if (!fits(minecraft, target)) {
            flash(player, "item.simulatedhoses.clamp.invalid");
            return;
        }
        PacketDistributor.sendToServer(new ClampPlacePacket(selection.auger(), selection.line(), selection.segment(),
                target.support(), target.face(), target.point(), (float) target.angle()));
        player.swing(event.getHand());
        clear();
    }

    private static void punch(final Minecraft minecraft, final InputEvent.InteractionKeyMappingTriggered event) {
        final LocalPlayer player = minecraft.player;
        if (player == null || player.isSpectator()) {
            return;
        }
        final ClampRenderer.Picked picked = ClampRenderer.pick(minecraft, player.blockInteractionRange());
        if (picked == null) {
            return;
        }
        if (minecraft.hitResult != null && minecraft.hitResult.getType() != HitResult.Type.MISS
                && minecraft.hitResult.getLocation().distanceTo(player.getEyePosition()) < picked.distance()) {
            return;
        }
        event.setCanceled(true);
        event.setSwingHand(true);
        PacketDistributor.sendToServer(new ClampBreakPacket(picked.owner(), picked.auger() == null ? Util.NIL_UUID : picked.auger(), picked.id()));
    }

    private static void dye(final Minecraft minecraft, final InputEvent.InteractionKeyMappingTriggered event) {
        final LocalPlayer player = minecraft.player;
        if (player == null || player.isSpectator()) {
            return;
        }
        final ClampRenderer.Picked picked = ClampRenderer.pick(minecraft, player.blockInteractionRange());
        if (picked == null) {
            return;
        }
        if (minecraft.hitResult != null && minecraft.hitResult.getType() != HitResult.Type.MISS
                && minecraft.hitResult.getLocation().distanceTo(player.getEyePosition()) < picked.distance()) {
            return;
        }
        event.setCanceled(true);
        event.setSwingHand(true);
        PacketDistributor.sendToServer(new ClampDyePacket(picked.owner(), picked.auger() == null ? Util.NIL_UUID : picked.auger(), picked.id(), event.getHand()));
    }

    public static void tick(final ClientTickEvent.Post event) {
        final Minecraft minecraft = Minecraft.getInstance();
        final LocalPlayer player = minecraft.player;
        tickFlash(player);
        if (player == null || minecraft.level == null || clampHand(player) == null || player.isSpectator()) {
            clear();
            aimedLine = null;
            tipShowing = false;
            ClampItem.placing = null;
            return;
        }
        tipShowing = true;
        final InteractionHand hand = clampHand(player);
        ClampItem.placing = selection == null || hand == null ? null : player.getItemInHand(hand);
        if (selection != null && (selection.auger() != holdsLargeClamp(player) || (selection.auger()
                ? FlexibleAugerRenderer.view(selection.line()) == null
                : ClientLevelRopeManager.getOrCreate(minecraft.level).getStrand(selection.line()) == null))) {
            clear();
        }
        aim(minecraft, player);
        if (minecraft.screen == null) {
            showTip(minecraft, player);
        }
    }

    @Nullable
    public static UUID outlinedLine() {
        return selection == null ? aimedLine : null;
    }

    public static int outlineColor() {
        return aimedFits && aimedProblem == null ? TARGET_LINE_COLOR : INVALID_COLOR;
    }

    private static void aim(final Minecraft minecraft, final LocalPlayer player) {
        aimedLine = null;
        aimedProblem = null;
        if (selection != null) {
            return;
        }
        final boolean auger = holdsLargeClamp(player);
        final LineGrabClientHandler.Hit fits = LineGrabClientHandler.pickForClamp(minecraft, !auger);
        if (fits != null && fits.auger() == auger) {
            aimedLine = fits.line();
            aimedFits = true;
            aimedSegment = fits.index();
            aimedOwner = fits.owner();
            aimedProblem = problem(minecraft.level, auger, aimedLine, aimedSegment, aimedOwner);
            return;
        }
        final LineGrabClientHandler.Hit any = LineGrabClientHandler.pickForClamp(minecraft, false);
        if (any != null) {
            aimedLine = any.line();
            aimedFits = false;
        }
    }
    // --- HOVER TIP --- //
    private static void showTip(final Minecraft minecraft, final LocalPlayer player) {
        final List<MutableComponent> tip = new ArrayList<>();
        tip.add(Component.translatable("simulatedhoses.clamp_actions.header"));
        if (selection == null && aimedLine != null && !aimedFits) {
            tip.add(Component.translatable(holdsLargeClamp(player) ? "simulatedhoses.clamp_actions.auger_only" : "simulatedhoses.clamp_actions.hose_only")
                    .withStyle(ChatFormatting.RED));
            CreateClient.VALUE_SETTINGS_HANDLER.showHoverTip(tip);
            return;
        }
        tip.add(Component.translatable("simulatedhoses.clamp_actions.select_place", key(Component.keybind("key.use"), minecraft.options.keyUse.isDown())));
        if (selection == null && aimedLine != null && aimedProblem != null) {
            tip.add(Component.translatable("simulatedhoses.clamp_actions." + aimedProblem).withStyle(ChatFormatting.RED));
        }
        if (selection != null) {
            tip.add(Component.translatable("simulatedhoses.clamp_actions.cancel",
                    key(Component.keybind("key.sneak"), minecraft.options.keyShift.isDown()),
                    key(Component.keybind("key.use"), minecraft.options.keyUse.isDown())));
            tip.add(Component.translatable("simulatedhoses.clamp_actions.snap_rotate",
                    key(Component.literal("Ctrl"), AllKeys.ctrlDown()),
                    key(Component.literal("Alt + Mouse"), AllKeys.altDown())));
            final Target target = target(minecraft);
            final String problem = selectionProblem(minecraft.level);
            if (problem != null) {
                tip.add(Component.translatable("simulatedhoses.clamp_actions." + problem).withStyle(ChatFormatting.RED));
            } else if (target != null && !fits(minecraft, target)) {
                tip.add(Component.translatable("item.simulatedhoses.clamp.too_far").withStyle(ChatFormatting.RED));
            }
        }
        CreateClient.VALUE_SETTINGS_HANDLER.showHoverTip(tip);
    }

    @Nullable
    public static Vec3 markerPoint(final Minecraft minecraft, final float partialTick) {
        if (minecraft.player == null || minecraft.level == null || clampHand(minecraft.player) == null) {
            return null;
        }
        if (selection != null) {
            return segmentMiddle(minecraft.level, selection.auger(), selection.line(), selection.segment(), partialTick);
        }
        if (aimedLine != null && aimedFits) {
            return segmentMiddle(minecraft.level, holdsLargeClamp(minecraft.player), aimedLine, aimedSegment, partialTick);
        }
        return null;
    }

    @Nullable
    static Vec3 segmentMiddle(final Level level, final boolean auger, final UUID line, final int segment, final float partialTick) {
        if (auger) {
            final FlexibleAugerRenderer.View view = FlexibleAugerRenderer.view(line);
            if (view == null || view.drawn() == null) {
                return null;
            }
            final Vector3f center = FlexibleAugerRenderer.segmentPosition(view.drawn(), segment, new Vector3f());
            return new Vec3(center.x, center.y, center.z);
        }
        return LineGrabClientHandler.hosePoint(level, line, segment, 0.5F, partialTick);
    }

    public static boolean isTipShowing() {
        return tipShowing;
    }

    private static MutableComponent key(final MutableComponent key, final boolean held) {
        return held ? key.withStyle(ChatFormatting.GREEN) : key;
    }

    private static boolean turning(final Minecraft minecraft) {
        return selection != null && minecraft.player != null && minecraft.screen == null && clampHand(minecraft.player) != null && AllKeys.altDown();
    }

    public static void onTurn(final CalculatePlayerTurnEvent event) {
        if (turning(Minecraft.getInstance())) {
            event.setMouseSensitivity(-1.0 / 3.0);
        }
    }

    public static void onFrame(final RenderFrameEvent.Pre event) {
        final Minecraft minecraft = Minecraft.getInstance();
        if (!turning(minecraft)) {
            lastMouseX = Double.NaN;
            return;
        }
        final Target target = target(minecraft);
        if (target == null) {
            lastMouseX = Double.NaN;
            return;
        }
        final double mouseX = minecraft.mouseHandler.xpos();
        if (turnedAngle == null || turnedFace != target.face()) {
            turnedAngle = target.angle();
            turnedFace = target.face();
        }
        if (!Double.isNaN(lastMouseX)) {
            turnedAngle = wrap(turnedAngle + (mouseX - lastMouseX) * TURN_PER_PIXEL);
        }
        lastMouseX = mouseX;
    }

    private static double wrap(final double angle) {
        return Math.IEEEremainder(angle, Math.PI * 2.0);
    }
    //#endregion

    //#region // --- AIMING --- //
    @Nullable
    private static Target target(final Minecraft minecraft) {
        if (!(minecraft.hitResult instanceof final BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK || minecraft.level == null) {
            return null;
        }
        final BlockPos support = hit.getBlockPos();
        final Direction face = hit.getDirection();
        final AABB box = ClampPose.faceBox(minecraft.level, support, face, hit.getLocation());
        final Vec3 point = AllKeys.ctrlDown() ? ClampPose.onFace(box, face, hit.getLocation()) : ClampPose.snap(box, face, hit.getLocation());
        final double angle = turnedAngle != null && turnedFace == face ? turnedAngle : facingAngle(minecraft, support, face);
        return new Target(support, face, point, ClampPose.snapAngle(angle, ClampPose.SNAP_ANGLE));
    }

    private static Quaterniond supportOrientation(final Level level, final BlockPos support) {
        final SubLevel subLevel = Sable.HELPER.getContaining(level, support);
        return subLevel == null ? new Quaterniond() : new Quaterniond(subLevel.logicalPose().orientation());
    }

    private static double facingAngle(final Minecraft minecraft, final BlockPos support, final Direction face) {
        final Quaterniond toLocal = supportOrientation(minecraft.level, support).conjugate();
        final Vector3f up = minecraft.gameRenderer.getMainCamera().getUpVector();
        final Vector3f look = minecraft.gameRenderer.getMainCamera().getLookVector();
        final Vector3d normal = ClampPose.normal(face);
        Vector3d along = flatten(toLocal.transform(new Vector3d(up.x, up.y, up.z)), normal);
        if (along.lengthSquared() < 0.09) {
            along = flatten(toLocal.transform(new Vector3d(look.x, look.y, look.z)), normal);
        }
        if (along.lengthSquared() < 1.0E-6) {
            return 0.0;
        }
        return ClampPose.angleOf(face, along.normalize());
    }

    private static Vector3d flatten(final Vector3d vector, final Vector3d normal) {
        return vector.fma(-vector.dot(normal), normal);
    }
    //#endregion

    //#region // --- GHOST --- //
    private static Quaterniond ghostOrientation(final Level level, final Target target) {
        return supportOrientation(level, target.support()).mul(ClampPose.orientation(target.face(), target.angle()));
    }

    private static Vector3d ghostMount(final Level level, final Target target) {
        return Sable.HELPER.projectOutOfSubLevel(level, new Vector3d(target.point().x, target.point().y, target.point().z));
    }

    @Nullable
    private static String selectionProblem(final Level level) {
        return selection == null ? null : problem(level, selection.auger(), selection.line(), selection.segment(), selection.owner());
    }

    @Nullable
    private static String problem(final Level level, final boolean auger, final UUID line, final int segment, final BlockPos owner) {
        if (!auger) {
            final ClientRopeStrand strand = ClientLevelRopeManager.getOrCreate(level).getStrand(line);
            final List<ClientRopePoint> points = strand == null ? List.of() : strand.getPoints();
            if (points.size() < 2 || !HoseClamp.canPlace(segment, points.size(), points.get(0).position().distance(points.get(1).position()), PREVIEW_MARGIN)) {
                return "near_end";
            }
        }
        return tooClose(level, auger, line, segment, owner) ? "too_close" : null;
    }

    private static boolean tooClose(final Level level, final boolean auger, final UUID line, final int segment, final BlockPos owner) {
        if (auger) {
            for (final LargeClamp other : LargeClampRenderer.clamps(line)) {
                if (Math.abs(other.segment - segment) < HoseClamps.AUGER_SPACING) {
                    return true;
                }
            }
            return false;
        }
        final HoseHolderBehavior holder = HoseHolderBehavior.get(level, owner);
        final ClientRopeStrand strand = ClientLevelRopeManager.getOrCreate(level).getStrand(line);
        if (holder == null || strand == null || !line.equals(holder.getClampedStrand())) {
            return false;
        }
        final int count = strand.getPoints().size();
        for (final HoseClamp other : holder.getClamps()) {
            if (Math.abs(other.segment(count) - segment) < HoseClamps.HOSE_SPACING) {
                return true;
            }
        }
        return false;
    }

    private static boolean fits(final Minecraft minecraft, final Target target) {
        if (selection == null || minecraft.level == null || selectionProblem(minecraft.level) != null) {
            return false;
        }
        final Vector3d line = ghostOrientation(minecraft.level, target).transform(new Vector3d(selection.auger() ? ClampPose.AUGER_CENTER : ClampPose.HOSE_CENTER)
                .sub(ClampPose.BACK_CENTER)).add(ghostMount(minecraft.level, target));
        final LocalPlayer player = minecraft.player;
        final double reach = player == null ? 0.0 : player.blockInteractionRange() + ClampPose.PLAYER_REACH_SLACK - PREVIEW_MARGIN;
        final Vec3 eye = player == null ? Vec3.ZERO : player.getEyePosition();
        if (player == null || line.distanceSquared(eye.x, eye.y, eye.z) > reach * reach) {
            return false;
        }
        return selection.auger() ? reachesAuger(line) : reachesHose(minecraft.level, line);
    }

    public static void render(final RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        final Minecraft minecraft = Minecraft.getInstance();
        final Level level = minecraft.level;
        final LocalPlayer player = minecraft.player;
        if (level == null || player == null || clampHand(player) == null) {
            return;
        }
        final Vec3 camera = event.getCamera().getPosition();
        final float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        final Target target = selection == null ? null : target(minecraft);

        if (selection != null) {
            final Vector3d back = target == null ? null : ghostOrientation(level, target).transform(new Vector3d(0.0, 0.0, 1.0));
            lineGhost(event.getPoseStack(), camera, level, selection.auger(), selection.line(), selection.segment(), back,
                    selectionProblem(level) != null ? INVALID_COLOR : VALID_COLOR, partialTick);
        } else if (aimedLine != null && aimedFits) {
            lineGhost(event.getPoseStack(), camera, level, holdsLargeClamp(player), aimedLine, aimedSegment, null,
                    aimedProblem != null ? INVALID_COLOR : VALID_COLOR, partialTick);
        }

        if (selection != null && target != null) {
            ghost(event.getPoseStack(), camera, ghostMount(level, target), ghostOrientation(level, target), ClampPose.BACK_CENTER, selection.auger(),
                    fits(minecraft, target) ? VALID_COLOR : INVALID_COLOR);
        }
    }

    private static void lineGhost(final PoseStack ms, final Vec3 camera, final Level level, final boolean auger, final UUID line, final int segment,
                                  @Nullable final Vector3d wantedBack, final int color, final float partialTick) {
        final Vec3 middle = segmentMiddle(level, auger, line, segment, partialTick);
        if (middle == null) {
            return;
        }
        final Vector3d center = new Vector3d(middle.x, middle.y, middle.z);
        final Vector3d back = wantedBack != null ? new Vector3d(wantedBack) : new Vector3d(center).sub(camera.x, camera.y, camera.z);
        final Vector3d along;
        if (auger) {
            final FlexibleAugerRenderer.View view = FlexibleAugerRenderer.view(line);
            if (view == null || view.drawn() == null) {
                return;
            }
            final Quaternionf frame = FlexibleAugerRenderer.segmentOrientation(view.drawn(), segment, new Quaternionf());
            final Quaterniond segmentFrame = new Quaterniond(frame.x, frame.y, frame.z, frame.w);
            along = segmentFrame.transform(new Vector3d(0.0, 1.0, 0.0));
            Vector3d best = null;
            for (final Vector3d side : new Vector3d[]{new Vector3d(1, 0, 0), new Vector3d(-1, 0, 0), new Vector3d(0, 0, 1), new Vector3d(0, 0, -1)}) {
                segmentFrame.transform(side);
                if (best == null || side.dot(back) > best.dot(back)) {
                    best = side;
                }
            }
            back.set(best);
        } else {
            final Vec3 a = LineGrabClientHandler.hosePoint(level, line, segment, 0.0F, partialTick);
            final Vec3 b = LineGrabClientHandler.hosePoint(level, line, segment, 1.0F, partialTick);
            if (a == null || b == null || a.distanceToSqr(b) < 1.0E-8) {
                return;
            }
            along = new Vector3d(b.x - a.x, b.y - a.y, b.z - a.z).normalize();
            flatten(back, along);
            if (back.lengthSquared() < 1.0E-6) {
                back.set(Math.abs(along.y) < 0.9 ? new Vector3d(0.0, 1.0, 0.0) : new Vector3d(1.0, 0.0, 0.0));
                flatten(back, along);
            }
        }
        back.normalize();
        final Vector3d side = along.cross(back, new Vector3d());
        final Quaterniond orientation = new Quaterniond().setFromNormalized(new Matrix3d(side, along, back));
        ghost(ms, camera, center, orientation, auger ? ClampPose.AUGER_CENTER : ClampPose.HOSE_CENTER, auger, color);
    }

    private static void ghost(final PoseStack ms, final Vec3 camera, final Vector3d at, final Quaterniond orientation, final Vector3dc pivot,
                              final boolean auger, final int color) {
        ms.pushPose();
        ms.translate(at.x - camera.x, at.y - camera.y, at.z - camera.z);
        ms.mulPose(new Quaternionf(orientation));
        ms.translate(-pivot.x(), -pivot.y(), -pivot.z());

        final BakedModel model = auger ? HosePartialModels.largeClamp(ClampColors.DEFAULT).get() : HosePartialModels.clamp(ClampColors.DEFAULT).get();
        final MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        final VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        final RandomSource random = RandomSource.create(42L);
        for (final Direction side : SIDES) {
            for (final BakedQuad quad : model.getQuads(null, side, random, ModelData.EMPTY, null)) {
                outlineQuad(lines, ms.last(), quad, color);
            }
        }
        buffers.endBatch(RenderType.lines());
        ms.popPose();
    }

    private static final Direction[] SIDES = {null, Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};

    private static void outlineQuad(final VertexConsumer lines, final PoseStack.Pose pose, final BakedQuad quad, final int color) {
        final int[] data = quad.getVertices();
        final int stride = data.length / 4;
        final Vector3f[] corners = new Vector3f[4];
        for (int i = 0; i < 4; i++) {
            corners[i] = new Vector3f(Float.intBitsToFloat(data[i * stride]), Float.intBitsToFloat(data[i * stride + 1]), Float.intBitsToFloat(data[i * stride + 2]));
        }
        final float red = (color >> 16 & 0xFF) / 255.0F;
        final float green = (color >> 8 & 0xFF) / 255.0F;
        final float blue = (color & 0xFF) / 255.0F;
        for (int i = 0; i < 4; i++) {
            final Vector3f a = corners[i];
            final Vector3f b = corners[(i + 1) % 4];
            final Vector3f normal = new Vector3f(b).sub(a);
            if (normal.lengthSquared() < 1.0E-10F) {
                continue;
            }
            normal.normalize();
            lines.addVertex(pose.pose(), a.x, a.y, a.z).setColor(red, green, blue, 1.0F).setNormal(pose, normal.x, normal.y, normal.z);
            lines.addVertex(pose.pose(), b.x, b.y, b.z).setColor(red, green, blue, 1.0F).setNormal(pose, normal.x, normal.y, normal.z);
        }
    }

    private static boolean reachesHose(final Level level, final Vector3d hose) {
        if (selection == null) {
            return false;
        }
        final ClientRopeStrand strand = ClientLevelRopeManager.getOrCreate(level).getStrand(selection.line());
        if (strand == null) {
            return false;
        }
        final List<ClientRopePoint> points = strand.getPoints();
        if (selection.segment() < 0 || selection.segment() > points.size() - 2) {
            return false;
        }
        final Vector3d spot = new Vector3d(points.get(selection.segment()).position())
                .lerp(points.get(selection.segment() + 1).position(), 0.5);
        return spot.distance(hose) <= ClampPose.MAX_HOSE_REACH - PREVIEW_MARGIN;
    }

    private static boolean reachesAuger(final Vector3d center) {
        final FlexibleAugerRenderer.View view = selection == null ? null : FlexibleAugerRenderer.view(selection.line());
        if (view == null || view.drawn() == null) {
            return true;
        }
        final Vector3f spot = FlexibleAugerRenderer.segmentPosition(view.drawn(), selection.segment(), new Vector3f());
        return center.distance(spot.x, spot.y, spot.z) <= ClampPose.MAX_AUGER_REACH - PREVIEW_MARGIN;
    }

    //#endregion
}
