package edn.lakeopossmc.simulatedhoses.client;

import com.simibubi.create.AllItems;
import dev.ryanhcode.sable.Sable;
import dev.simulated_team.simulated.index.SimKeys;
import dev.simulated_team.simulated.service.SimConfigService;
import dev.simulated_team.simulated.content.blocks.rope.strand.client.ClientLevelRopeManager;
import dev.simulated_team.simulated.content.blocks.rope.strand.client.ClientRopePoint;
import dev.simulated_team.simulated.content.blocks.rope.strand.client.ClientRopeStrand;
import dev.simulated_team.simulated.util.click_interactions.InteractCallback;
import dev.simulated_team.simulated.util.hold_interaction.BlockHoldInteraction;
import dev.simulated_team.simulated.util.hold_interaction.HoldInteractionManager;
import edn.lakeopossmc.simulatedhoses.hose.HoseGrabHandler;
import edn.lakeopossmc.simulatedhoses.hose.LineGrabPacket;
import edn.lakeopossmc.simulatedhoses.hose.LineTurnPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;
import org.joml.Vector3f;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

// --- GRABBING HOSES AND AUGERS BY THEIR LINE, CLIENT SIDE --- //
public class LineGrabClientHandler extends BlockHoldInteraction {

    private static final int KEEP_ALIVE_TICKS = 5;
    private static final double REACH_BUFFER = 3.0;
    private static final double HOSE_GRAB_RADIUS = 0.25;
    private static final double END_MARGIN = 0.75;
    private static final Map<ClientRopeStrand, BlockPos> HOSES = new WeakHashMap<>();

    public record Hit(boolean auger, UUID line, int index, float fraction, BlockPos owner, Vec3 point, double distanceSquared) {
    }

    @Nullable
    private Hit held;
    private int fromEnd;
    private float distance = -1;
    private int keepAlive;
    private boolean waitForRelease;
    private double turnYaw;
    private double turnPitch;

    public static void noteHose(final ClientRopeStrand strand, final BlockPos owner) {
        HOSES.put(strand, owner.immutable());
    }

    public static void clientReset() {
        HOSES.clear();
    }

    //#region // --- PICKING --- //
    @Nullable
    public static Hit pick(final Minecraft minecraft) {
        return pick(minecraft, false, false);
    }

    @Nullable
    public static Hit pickForClamp(final Minecraft minecraft, final boolean hosesOnly) {
        return pick(minecraft, hosesOnly, true);
    }

    @Nullable
    private static Hit pick(final Minecraft minecraft, final boolean hosesOnly, final boolean toTheEnds) {
        final LocalPlayer player = minecraft.player;
        if (player == null || minecraft.level == null) {
            return null;
        }
        final Vec3 eye = player.getEyePosition();
        final double reach = player.blockInteractionRange();
        final Vec3 target = eye.add(player.getViewVector(1.0F).scale(reach));
        double nearest = reach * reach;
        final HitResult hit = minecraft.hitResult;
        if (!hosesOnly && hit instanceof final BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK
                && HoseGrabHandler.isGrabbable(minecraft.level.getBlockEntity(blockHit.getBlockPos()))
                && Sable.HELPER.getContaining(minecraft.level, new ChunkPos(blockHit.getBlockPos())) != null) {
            return null;
        }
        if (hit != null && hit.getType() != HitResult.Type.MISS) {
            final Vec3 at = hit.getLocation();
            final Vector3d world = Sable.HELPER.projectOutOfSubLevel(minecraft.level, new Vector3d(at.x, at.y, at.z));
            nearest = Math.min(nearest, eye.distanceToSqr(world.x, world.y, world.z));
        }

        Hit best = null;
        final FlexibleAugerRenderer.Hit auger = FlexibleAugerRenderer.raycast(eye, target, nearest);
        if (auger != null) {
            final FlexibleAugerRenderer.View view = FlexibleAugerRenderer.view(auger.id());
            final Vec3 point = eye.add(target.subtract(eye).normalize().scale(Math.sqrt(auger.distanceSquared())));
            final float[] drawn = view == null ? null : view.drawn();
            final boolean nearEnd = drawn == null || drawn.length < 6
                    || point.distanceTo(new Vec3(drawn[0], drawn[1], drawn[2])) < END_MARGIN
                    || point.distanceTo(new Vec3(drawn[3], drawn[4], drawn[5])) < END_MARGIN;
            nearest = auger.distanceSquared();
            if ((toTheEnds || !nearEnd) && !hosesOnly) {
                best = new Hit(true, auger.id(), auger.index(), 0.0F, view.start(), point, auger.distanceSquared());
            }
        }

        final ClientLevelRopeManager ropes = ClientLevelRopeManager.getOrCreate(minecraft.level);
        final Vec3 ray = target.subtract(eye);
        final double rayLength = ray.length();
        final Vec3 direction = ray.scale(1.0 / rayLength);
        HOSES.entrySet().removeIf(entry -> ropes.getStrand(entry.getKey().getUuid()) != entry.getKey());
        for (final Map.Entry<ClientRopeStrand, BlockPos> entry : HOSES.entrySet()) {
            final List<ClientRopePoint> points = entry.getKey().getPoints();
            final int count = points.size();
            if (count < 3) {
                continue;
            }
            for (int i = 0; i < count - 1; i++) {
                final Vec3 a = toVec(points.get(i).position());
                final Vec3 b = toVec(points.get(i + 1).position());
                final double[] along = closest(eye, direction, rayLength, a, b);
                if (along == null || along[2] > HOSE_GRAB_RADIUS * HOSE_GRAB_RADIUS) {
                    continue;
                }
                final double distanceSquared = along[0] * along[0];
                if (distanceSquared >= nearest) {
                    continue;
                }
                nearest = distanceSquared;
                final Vec3 onLine = a.add(b.subtract(a).scale(along[1]));
                if (!toTheEnds && (onLine.distanceTo(toVec(points.get(0).position())) < END_MARGIN
                        || onLine.distanceTo(toVec(points.get(count - 1).position())) < END_MARGIN)) {
                    best = null;
                    continue;
                }
                best = new Hit(false, entry.getKey().getUuid(), i, (float) along[1], entry.getValue(), onLine, distanceSquared);
            }
        }
        return best;
    }

    @Nullable
    public static Vec3 hosePoint(final Level level, final UUID line, final int segment, final float fraction, final float partialTick) {
        final ClientRopeStrand strand = ClientLevelRopeManager.getOrCreate(level).getStrand(line);
        if (strand == null) {
            return null;
        }
        final List<ClientRopePoint> points = strand.getPoints();
        if (segment < 0 || segment > points.size() - 2) {
            return null;
        }
        final Vector3d a = points.get(segment).renderPos(partialTick, new Vector3d());
        final Vector3d b = points.get(segment + 1).renderPos(partialTick, new Vector3d());
        return toVec(a.lerp(b, fraction));
    }

    @Nullable
    public static Vec3 grabPoint(final Minecraft minecraft, final float partialTick) {
        final LocalPlayer player = minecraft.player;
        if (player == null || minecraft.level == null || minecraft.screen != null || HoldInteractionManager.isActive()
                || player.isShiftKeyDown() || player.isUsingItem() || player.isSpectator() || getHandOrNull(player) == null) {
            return null;
        }
        final Hit hit = pick(minecraft);
        if (hit == null) {
            return null;
        }
        if (hit.auger()) {
            return ClampPlacementClient.segmentMiddle(minecraft.level, true, hit.line(), hit.index(), partialTick);
        }
        return hosePoint(minecraft.level, hit.line(), hit.index(), hit.fraction(), partialTick);
    }

    @Nullable
    private static double[] closest(final Vec3 origin, final Vec3 direction, final double length, final Vec3 a, final Vec3 b) {
        final Vec3 segment = b.subtract(a);
        final Vec3 offset = origin.subtract(a);
        final double ss = segment.dot(segment);
        final double ds = direction.dot(segment);
        final double dw = direction.dot(offset);
        final double sw = segment.dot(offset);
        final double denominator = ss - ds * ds;
        double s = denominator > 1.0E-9 ? Mth.clamp((sw - ds * dw) / denominator, 0.0, 1.0) : 0.0;
        double t = ds * s - dw;
        if (t < 0.0 || t > length) {
            t = Mth.clamp(t, 0.0, length);
            s = ss > 1.0E-9 ? Mth.clamp((direction.scale(t).add(offset)).dot(segment) / ss, 0.0, 1.0) : 0.0;
        }
        final Vec3 onRay = origin.add(direction.scale(t));
        final Vec3 onSegment = a.add(segment.scale(s));
        return new double[]{t, s, onRay.distanceToSqr(onSegment)};
    }

    private static Vec3 toVec(final Vector3d v) {
        return new Vec3(v.x, v.y, v.z);
    }
    //#endregion

    //#region // --- HOLDING --- //
    @Override
    public void clientTick(final Level level, final LocalPlayer player) {
        final Minecraft minecraft = Minecraft.getInstance();
        if (HoldInteractionManager.isActive()) {
            this.waitForRelease = true;
            return;
        }
        if (!minecraft.options.keyUse.isDown()) {
            this.waitForRelease = false;
            return;
        }
        if (this.waitForRelease || player.isShiftKeyDown() || player.isUsingItem() || minecraft.screen != null) {
            return;
        }
        if (getHandOrNull(player) == null) {
            return;
        }
        final Hit hit = pick(minecraft);
        if (hit == null) {
            return;
        }
        this.held = hit;
        this.startHold(level, player, hit.owner());
    }

    @Override
    public void startHold(final Level level, final Player player, final BlockPos pos) {
        final InteractionHand hand = getHandOrNull(player);
        if (hand == null || this.held == null) {
            return;
        }
        final Vec3 eye = player.getEyePosition();
        this.distance = Mth.clamp((float) this.held.point().distanceTo(eye), HoseGrabHandler.MIN_DISTANCE, HoseGrabHandler.MAX_DISTANCE);
        if (!this.held.auger()) {
            final ClientRopeStrand strand = ClientLevelRopeManager.getOrCreate(level).getStrand(this.held.line());
            this.fromEnd = strand == null ? 0 : strand.getPoints().size() - 1 - this.held.index();
        }
        player.swing(hand);
        super.startHold(level, player, pos);
        this.send(false);
    }

    // * Returns true to let go
    @Override
    public boolean activeTick(final Level level, final LocalPlayer player) {
        if (this.held == null || getHandOrNull(player) == null || player.isDeadOrDying() || player.isSpectator()) {
            return true;
        }
        final Vec3 point = this.heldPoint(level);
        if (point == null || !inInteractionRange(player, point, REACH_BUFFER)) {
            return true;
        }
        // * Keep the arm out while holding
        final Minecraft minecraft = Minecraft.getInstance();
        if (!minecraft.gameRenderer.getMainCamera().isDetached()) {
            player.swingTime = 0;
            player.swinging = true;
            player.swingingArm = InteractionHand.MAIN_HAND;
        }
        if (this.turnYaw != 0.0 || this.turnPitch != 0.0) {
            PacketDistributor.sendToServer(new LineTurnPacket((float) this.turnYaw, (float) this.turnPitch));
            this.turnYaw = 0.0;
            this.turnPitch = 0.0;
        }
        if (--this.keepAlive <= 0) {
            this.send(false);
        }
        return false;
    }

    @Override
    public boolean activeOnMouseMove(final double yaw, final double pitch) {
        if (this.held == null || !SimKeys.ROTATE_MODE.isPressed()) {
            return false;
        }
        final double sensitivity = SimConfigService.INSTANCE.client().itemConfig.physicsStaffRotateSensitivity.get();
        this.turnYaw += Math.toRadians(yaw) * sensitivity;
        this.turnPitch += Math.toRadians(-pitch) * sensitivity;
        return true;
    }

    @Nullable
    private Vec3 heldPoint(final Level level) {
        if (this.held == null) {
            return null;
        }
        if (this.held.auger()) {
            final FlexibleAugerRenderer.View view = FlexibleAugerRenderer.view(this.held.line());
            if (view == null || view.drawn() == null) {
                return null;
            }
            final Vector3f center = FlexibleAugerRenderer.segmentPosition(view.drawn(), this.held.index(), new Vector3f());
            return new Vec3(center.x, center.y, center.z);
        }
        final ClientRopeStrand strand = ClientLevelRopeManager.getOrCreate(level).getStrand(this.held.line());
        if (strand == null || strand.getPoints().size() < 3) {
            return null;
        }
        final List<ClientRopePoint> points = strand.getPoints();
        final int first = Mth.clamp(points.size() - 1 - this.fromEnd, 0, points.size() - 2);
        return toVec(points.get(first).position()).lerp(toVec(points.get(first + 1).position()), this.held.fraction());
    }

    @Override
    public InteractCallback.Result onScroll(final double deltaX, final double deltaY) {
        if (!this.isActive()) {
            return InteractCallback.Result.empty();
        }
        this.distance = Mth.clamp(this.distance + (float) deltaY * 0.5F, HoseGrabHandler.MIN_DISTANCE, HoseGrabHandler.MAX_DISTANCE);
        this.send(false);
        return new InteractCallback.Result(true);
    }

    @Override
    public void stop() {
        if (this.held != null) {
            this.send(true);
        }
        this.held = null;
        this.distance = -1;
        this.turnYaw = 0.0;
        this.turnPitch = 0.0;
        super.stop();
    }

    private void send(final boolean release) {
        if (this.held == null) {
            return;
        }
        this.keepAlive = KEEP_ALIVE_TICKS;
        PacketDistributor.sendToServer(new LineGrabPacket(this.held.auger(), this.held.line(), this.held.index(), this.held.fraction(), this.distance, release));
    }
    //#endregion

    @Nullable
    private static InteractionHand getHandOrNull(final Player player) {
        final ItemStack stack = player.getMainHandItem();
        return stack.isEmpty() || AllItems.EXTENDO_GRIP.isIn(stack) ? InteractionHand.MAIN_HAND : null;
    }
}
