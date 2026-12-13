package edn.lakeopossmc.simulatedhoses.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.AllBlocks;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import edn.lakeopossmc.simulatedhoses.SimulatedHosesMod;
import edn.lakeopossmc.simulatedhoses.auger.FlexibleAugerPacket;
import edn.lakeopossmc.simulatedhoses.auger.FlexibleAugerShape;
import edn.lakeopossmc.simulatedhoses.blocks.FlexibleAugerConnectorBlockEntity;
import edn.lakeopossmc.simulatedhoses.clamp.ClampPose;
import edn.lakeopossmc.simulatedhoses.clamp.HoseClamp;
import edn.lakeopossmc.simulatedhoses.clamp.LargeClamp;
import net.createmod.catnip.animation.AnimationTickHolder;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

// --- DRAWS FLEXIBLE AUGERS --- //
public final class FlexibleAugerRenderer {
    public static final ResourceLocation KNOT_TEXTURE = SimulatedHosesMod.asResource("block/flexible_auger/knot");

    // * Forgotten when the server stops sending
    private static final int FORGET_AFTER = 60;
    private static final double MAX_DISTANCE = 192.0;
    private static final double INTERPOLATION_DELAY = 2.0;
    // * How quickly the guess at the server's clock follows new packets
    private static final double CLOCK_SMOOTHING = 0.1;
    private static final int KEPT_SNAPSHOTS = 10;

    //#region // --- KNOT SHAPE --- //
    private static final float RIB_HALF_WIDTH = 3.5F / 16.0F;
    private static final float GROOVE_HALF_WIDTH = 3.25F / 16.0F;
    private static final float CUBE_HALF_LENGTH = 0.75F / 16.0F;
    private static final float MAX_PIECE_TURN = (float) Math.toRadians(15.0);
    private static final int MAX_PIECES = 8;
    private static final float OUTLINE_HALF_WIDTH = (float) FlexibleAugerShape.SEGMENT_HALF_WIDTH + 0.01F;

    private static final Region RIB_END = new Region(0, 0, 7, 7);
    private static final Region RIB_SIDE = new Region(8, 0, 7, 2);
    private static final Region GROOVE_END = new Region(0, 8, 6, 6);
    private static final Region GROOVE_SIDE = new Region(7, 8, 6, 2);

    private record Region(int u, int v, int width, int height) {
    }
    //#endregion

    private static final Map<UUID, Shown> AUGERS = new HashMap<>();
    private static int ticks;

    //#region // --- PLAYBACK CLOCK --- //
    private static final double PLAYBACK_CATCH_UP = 3.0;
    private static final double PLAYBACK_SNAP = 8.0;
    private static final double RATE_SMOOTHING = 0.15;
    private static double serverTickRate = 20.0;
    private static long latestTick = -1L;
    private static long latestTickNanos;
    private static double playTick;
    private static long lastFrameNanos;
    private static boolean playing;

    private static void heardTick(final long tick) {
        final long now = System.nanoTime();
        if (latestTick >= 0L && tick > latestTick) {
            final double seconds = (now - latestTickNanos) / 1.0e9;
            if (seconds > 1.0e-3) {
                final double rate = Mth.clamp((tick - latestTick) / seconds, 1.0, 60.0);
                serverTickRate += (rate - serverTickRate) * RATE_SMOOTHING;
            }
        }
        if (tick > latestTick || tick < latestTick - 200L) {
            latestTick = tick;
            latestTickNanos = now;
        }
    }

    private static double playbackTick() {
        final long now = System.nanoTime();
        final double sinceNewest = Math.min(2.0, (now - latestTickNanos) / 1.0e9 * serverTickRate);
        final double target = latestTick + sinceNewest - INTERPOLATION_DELAY;
        if (!playing) {
            playTick = target;
            lastFrameNanos = now;
            playing = true;
            return playTick;
        }
        final double seconds = Math.min(0.25, (now - lastFrameNanos) / 1.0e9);
        lastFrameNanos = now;
        playTick += seconds * serverTickRate;
        final double error = target - playTick;
        if (Math.abs(error) > PLAYBACK_SNAP) {
            playTick = target;
        } else {
            playTick += error * Math.min(1.0, seconds * PLAYBACK_CATCH_UP);
        }
        return playTick;
    }
    //#endregion

    private record Snapshot(long tick, float[] data) {
    }

    private static final class Shown {
        final ArrayDeque<Snapshot> snapshots = new ArrayDeque<>();
        BlockPos start = BlockPos.ZERO;
        BlockPos end = BlockPos.ZERO;
        double clockOffset;
        boolean clockKnown;
        int receivedAt;
        @Nullable
        float[] drawn;
        List<ItemStack> contents = List.of();
        byte[] cogs = new byte[0];
    }

    public record View(BlockPos start, BlockPos end, List<ItemStack> contents, @Nullable float[] drawn) {
    }

    public static List<View> views() {
        final List<View> views = new ArrayList<>(AUGERS.size());
        for (final Shown shown : AUGERS.values()) {
            views.add(new View(shown.start, shown.end, shown.contents, shown.drawn));
        }
        return views;
    }

    @Nullable
    public static View view(final UUID id) {
        final Shown shown = AUGERS.get(id);
        return shown == null ? null : new View(shown.start, shown.end, shown.contents, shown.drawn);
    }

    public static Vector3f segmentPosition(final float[] pose, final int segment, final Vector3f dest) {
        return position(pose, segment, dest);
    }

    public static Quaternionf segmentOrientation(final float[] pose, final int segment, final Quaternionf dest) {
        return orientation(pose, segment, dest);
    }

    //#region // --- STATE --- //
    public static void receive(final FlexibleAugerPacket packet) {
        if (packet.isRemoval()) {
            AUGERS.remove(packet.id());
            return;
        }
        final Shown shown = AUGERS.computeIfAbsent(packet.id(), id -> new Shown());
        final Snapshot newest = shown.snapshots.peekLast();
        if (newest != null && (newest.data.length != packet.data().length || packet.tick() < newest.tick)) {
            shown.snapshots.clear();
            shown.clockKnown = false;
        }
        if (newest != null && packet.tick() == newest.tick) {
            shown.snapshots.pollLast();
        }
        shown.snapshots.addLast(new Snapshot(packet.tick(), packet.data()));
        heardTick(packet.tick());
        while (shown.snapshots.size() > KEPT_SNAPSHOTS) {
            shown.snapshots.pollFirst();
        }
        shown.receivedAt = ticks;
        shown.start = packet.start();
        shown.end = packet.end();

        final ClientLevel level = Minecraft.getInstance().level;
        if (level != null) {
            final double sample = packet.tick() - level.getGameTime();
            if (!shown.clockKnown) {
                shown.clockOffset = sample;
                shown.clockKnown = true;
            } else {
                shown.clockOffset += (sample - shown.clockOffset) * CLOCK_SMOOTHING;
            }
        }
    }

    public static void receiveContents(final UUID id, final List<ItemStack> contents, final byte[] cogs) {
        final Shown shown = AUGERS.computeIfAbsent(id, $ -> new Shown());
        shown.contents = contents;
        shown.cogs = cogs;
        shown.receivedAt = ticks;
    }

    public static void tick(final ClientTickEvent.Post event) {
        if (Minecraft.getInstance().isPaused()) {
            return;
        }
        ticks++;
        AUGERS.values().removeIf(shown -> ticks - shown.receivedAt > FORGET_AFTER);
    }

    public static void clientReset() {
        AUGERS.clear();
    }
    //#endregion

    //#region // --- DRAWING --- //
    public static void onRenderStage(final RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || AUGERS.isEmpty()) {
            return;
        }
        final Minecraft minecraft = Minecraft.getInstance();
        final ClientLevel level = minecraft.level;
        if (level == null) {
            return;
        }

        final Vec3 camera = event.getCamera().getPosition();
        final double playback = playbackTick();
        final PoseStack ps = event.getPoseStack();
        final Frustum frustum = event.getFrustum();
        final MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        final VertexConsumer vb = buffers.getBuffer(RenderType.cutout());
        final SuperByteBuffer segmentModel = CachedBuffers.partial(HosePartialModels.FLEXIBLE_AUGER_SEGMENT, AllBlocks.ROPE.getDefaultState());
        final TextureAtlasSprite knotSprite = minecraft.getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(KNOT_TEXTURE);

        final UUID clampAimed = ClampPlacementClient.outlinedLine();
        final boolean clampOutline = clampAimed != null && AUGERS.containsKey(clampAimed);
        final UUID hovered = clampOutline ? clampAimed : FlexibleAugerClientHandler.hovered();
        final int outlineColor = clampOutline ? 0xFF000000 | ClampPlacementClient.outlineColor() : 0x66000000;
        float[] hoveredPose = null;
        Quaternionf hoveredStart = null;
        Quaternionf hoveredEnd = null;
        int hoveredSegments = 0;
        for (final Map.Entry<UUID, Shown> entry : AUGERS.entrySet()) {
            final Shown shown = entry.getValue();
            final float[] sampled = sample(shown, playback);
            if (sampled == null) {
                continue;
            }
            final float[] pose = sampled.clone();
            final int segments = (pose.length - FlexibleAugerPacket.ANCHORS) / 7;
            if (segments <= 0) {
                continue;
            }
            final Vector3f middle = position(pose, segments / 2, new Vector3f());
            if (camera.distanceToSqr(middle.x, middle.y, middle.z) > MAX_DISTANCE * MAX_DISTANCE) {
                continue;
            }
            final float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
            final LiveEnd start = liveEnd(level, shown.start, partialTick);
            final LiveEnd end = liveEnd(level, shown.end, partialTick);
            follow(pose, segments, start, end, pins(level, LargeClampRenderer.clamps(entry.getKey()), segments));
            shown.drawn = pose;
            final float[] relative = relativeTo(pose, segments, camera);
            drawAuger(level, ps, vb, segmentModel, knotSprite, frustum, camera, relative, segments, shown.cogs, lineSpin(level, shown),
                    AnimationTickHolder.getRenderTime(level),
                    start != null ? start.frame : null, end != null ? end.frame : null);
            if (entry.getKey().equals(hovered)) {
                hoveredPose = relative;
                hoveredSegments = segments;
                hoveredStart = start != null ? start.frame : null;
                hoveredEnd = end != null ? end.frame : null;
            }
        }
        buffers.endBatch(RenderType.cutout());
        if (hoveredPose != null) {
            drawOutline(ps, buffers.getBuffer(RenderType.lines()), hoveredPose, hoveredSegments, hoveredStart, hoveredEnd, outlineColor);
            buffers.endBatch(RenderType.lines());
        }
    }

    private static void drawAuger(final ClientLevel level, final PoseStack ps, final VertexConsumer vb, final SuperByteBuffer segmentModel,
                                  final TextureAtlasSprite knotSprite, final Frustum frustum, final Vec3 camera, final float[] pose, final int segments,
                                  final byte[] cogs, final float spin, final float time,
                                  @Nullable final Quaternionf startFrame, @Nullable final Quaternionf endFrame) {
        final Vector3f position = new Vector3f();
        final Quaternionf orientation = new Quaternionf();
        final double reach = FlexibleAugerShape.SEGMENT_HALF_LENGTH + 0.5;

        for (int i = 0; i < segments; i++) {
            position(pose, i, position);
            final double worldX = position.x + camera.x;
            final double worldY = position.y + camera.y;
            final double worldZ = position.z + camera.z;
            if (!frustum.isVisible(new AABB(worldX - reach, worldY - reach, worldZ - reach, worldX + reach, worldY + reach, worldZ + reach))) {
                continue;
            }
            orientation(pose, i, orientation);
            final int light = LevelRenderer.getLightColor(level, BlockPos.containing(worldX, worldY, worldZ));

            ps.pushPose();
            ps.translate(position.x, position.y, position.z);
            ps.mulPose(orientation);
            ps.translate(-0.5F, -0.5F, -0.5F);
            if (i < cogs.length && cogs[i] != 0) {
                drawCog(ps, vb, light, spin, time);
            } else {
                segmentModel.light(light).renderInto(ps, vb);
            }
            ps.popPose();

            final Quaternionf belowOrientation = new Quaternionf();
            final Vector3f below;
            if (i == 0) {
                below = new Vector3f(pose[0], pose[1], pose[2]);
                alignedTo(orientation, new Vector3f(pose[6], pose[7], pose[8]), belowOrientation);
                if (startFrame != null) {
                    squaredTo(startFrame, belowOrientation, belowOrientation);
                }
            } else {
                orientation(pose, i - 1, belowOrientation);
                below = end(pose, i - 1, 1, new Vector3f());
            }
            drawKnot(ps, vb, knotSprite, below, belowOrientation, end(pose, i, -1, new Vector3f()), orientation, light);

            if (i == segments - 1) {
                final Quaternionf into = alignedTo(orientation, new Vector3f(-pose[9], -pose[10], -pose[11]), new Quaternionf());
                if (endFrame != null) {
                    squaredTo(new Quaternionf(endFrame).rotateX((float) Math.PI), into, into);
                }
                drawKnot(ps, vb, knotSprite, end(pose, i, 1, new Vector3f()), orientation, new Vector3f(pose[3], pose[4], pose[5]), into, light);
            }
        }
    }

    //#region // --- COG SEGMENTS --- //
    private static void drawCog(final PoseStack ps, final VertexConsumer vb, final int light, final float spin, final float time) {
        final BlockState state = AllBlocks.ROPE.getDefaultState();
        CachedBuffers.partial(HosePartialModels.FLEXIBLE_AUGER_COG, state).light(light).renderInto(ps, vb);
        CachedBuffers.partial(spin > 0.0F ? HosePartialModels.FLEXIBLE_AUGER_COG_INDICATOR_TOP_ON : HosePartialModels.FLEXIBLE_AUGER_COG_INDICATOR_TOP, state)
                .light(light).renderInto(ps, vb);
        CachedBuffers.partial(spin < 0.0F ? HosePartialModels.FLEXIBLE_AUGER_COG_INDICATOR_BOTTOM_ON : HosePartialModels.FLEXIBLE_AUGER_COG_INDICATOR_BOTTOM, state)
                .light(light).renderInto(ps, vb);
        ps.pushPose();
        ps.translate(0.5F, 0.5F, 0.5F);
        ps.mulPose(new Quaternionf().rotationY((float) Math.toRadians((time * spin * 0.3F) % 360.0F)));
        ps.translate(-0.5F, -0.5F, -0.5F);
        CachedBuffers.partial(HosePartialModels.FLEXIBLE_AUGER_COG_ROTOR, state).light(light).renderInto(ps, vb);
        ps.popPose();
    }

    private static float lineSpin(final ClientLevel level, final Shown shown) {
        if (level.getBlockEntity(shown.start) instanceof final FlexibleAugerConnectorBlockEntity start) {
            return start.getSpeed() * start.getFacing().getAxisDirection().getStep();
        }
        if (level.getBlockEntity(shown.end) instanceof final FlexibleAugerConnectorBlockEntity end) {
            return -end.getSpeed() * end.getFacing().getAxisDirection().getStep();
        }
        return 0.0F;
    }
    //#endregion

    private static void drawOutline(final PoseStack ps, final VertexConsumer lines, final float[] pose, final int segments,
                                    @Nullable final Quaternionf startFrame, @Nullable final Quaternionf endFrame, final int color) {
        final int count = segments * 2 + 2;
        final Vector3f[] points = new Vector3f[count];
        final Quaternionf[] frames = new Quaternionf[count];
        final Quaternionf first = orientation(pose, 0, new Quaternionf());
        points[0] = new Vector3f(pose[0], pose[1], pose[2]);
        frames[0] = alignedTo(first, new Vector3f(pose[6], pose[7], pose[8]), new Quaternionf());
        if (startFrame != null) {
            squaredTo(startFrame, frames[0], frames[0]);
        }
        for (int i = 0; i < segments; i++) {
            final Quaternionf orientation = orientation(pose, i, new Quaternionf());
            points[1 + i * 2] = end(pose, i, -1, new Vector3f());
            frames[1 + i * 2] = orientation;
            points[2 + i * 2] = end(pose, i, 1, new Vector3f());
            frames[2 + i * 2] = orientation;
        }
        final Quaternionf last = orientation(pose, segments - 1, new Quaternionf());
        points[count - 1] = new Vector3f(pose[3], pose[4], pose[5]);
        frames[count - 1] = alignedTo(last, new Vector3f(-pose[9], -pose[10], -pose[11]), new Quaternionf());
        if (endFrame != null) {
            squaredTo(new Quaternionf(endFrame).rotateX((float) Math.PI), frames[count - 1], frames[count - 1]);
        }

        final PoseStack.Pose last2 = ps.last();
        final float half = OUTLINE_HALF_WIDTH;
        final float[][] corners = {{-half, -half}, {-half, half}, {half, half}, {half, -half}};
        final Vector3f a = new Vector3f();
        final Vector3f b = new Vector3f();
        for (int p = 0; p + 1 < count; p++) {
            for (final float[] corner : corners) {
                frames[p].transform(a.set(corner[0], 0.0F, corner[1])).add(points[p]);
                frames[p + 1].transform(b.set(corner[0], 0.0F, corner[1])).add(points[p + 1]);
                line(lines, last2, a, b, color);
            }
        }
        for (final int p : new int[]{0, count - 1}) {
            for (int c = 0; c < 4; c++) {
                frames[p].transform(a.set(corners[c][0], 0.0F, corners[c][1])).add(points[p]);
                frames[p].transform(b.set(corners[(c + 1) % 4][0], 0.0F, corners[(c + 1) % 4][1])).add(points[p]);
                line(lines, last2, a, b, color);
            }
        }
    }

    private static void line(final VertexConsumer lines, final PoseStack.Pose pose, final Vector3f a, final Vector3f b, final int color) {
        final Vector3f normal = new Vector3f(b).sub(a);
        if (normal.lengthSquared() < 1.0e-10F) {
            return;
        }
        normal.normalize();
        lines.addVertex(pose.pose(), a.x, a.y, a.z).setColor(color).setNormal(pose, normal.x, normal.y, normal.z);
        lines.addVertex(pose.pose(), b.x, b.y, b.z).setColor(color).setNormal(pose, normal.x, normal.y, normal.z);
    }

    private static void drawKnot(final PoseStack ps, final VertexConsumer vb, final TextureAtlasSprite sprite,
                                 final Vector3f from, final Quaternionf fromOrientation, final Vector3f to, final Quaternionf toOrientation, final int light) {
        final float chord = from.distance(to);
        if (chord < 1.0e-4F) {
            return;
        }
        final KnotCurve curve = new KnotCurve(from, fromOrientation, to, toOrientation, chord);
        final float length = curve.length();
        final float rib = 2.0F * CUBE_HALF_LENGTH;

        final float middleStart = length / 2.0F - CUBE_HALF_LENGTH;
        final float gap = middleStart - rib;
        final float groove = Math.max(rib, gap);
        final float firstGroove = rib + gap / 2.0F;
        final float secondGroove = length - firstGroove;
        final float[][] spans = {
                {0.0F, rib},
                {firstGroove - groove / 2.0F, firstGroove + groove / 2.0F},
                {middleStart, middleStart + rib},
                {secondGroove - groove / 2.0F, secondGroove + groove / 2.0F},
                {length - rib, length},
        };
        final Vector3f startTangent = new Vector3f();
        final Vector3f endTangent = new Vector3f();
        for (int c = 0; c < spans.length; c++) {
            final boolean isRib = c % 2 == 0;
            final float start = spans[c][0];
            final float end = spans[c][1];
            final float turn = curve.tangent(start, startTangent).angle(curve.tangent(end, endTangent));
            final int pieces = Math.min(MAX_PIECES, Math.max(1, (int) Math.ceil(turn / MAX_PIECE_TURN)));
            for (int k = 0; k < pieces; k++) {
                final float pieceFrom = (float) k / pieces;
                final float pieceTo = (float) (k + 1) / pieces;
                drawMitredCube(ps.last(), vb, sprite, curve, start + (end - start) * pieceFrom, start + (end - start) * pieceTo,
                        isRib ? RIB_HALF_WIDTH : GROOVE_HALF_WIDTH, isRib ? RIB_SIDE : GROOVE_SIDE, isRib ? RIB_END : GROOVE_END,
                        pieceFrom, pieceTo, k == 0, k == pieces - 1, light);
            }
        }
    }

    private static final class KnotCurve {
        private static final int SAMPLES = 16;
        private final Vector3f from;
        private final Vector3f to;
        private final Vector3f fromTangent;
        private final Vector3f toTangent;
        private final Quaternionf fromOrientation;
        private final Quaternionf toOrientation;
        private final float[] distances = new float[SAMPLES + 1];

        KnotCurve(final Vector3f from, final Quaternionf fromOrientation, final Vector3f to, final Quaternionf toOrientation, final float chord) {
            this.from = from;
            this.to = to;
            this.fromOrientation = fromOrientation;
            this.toOrientation = toOrientation;
            final Vector3f leaving = fromOrientation.transform(new Vector3f(0.0F, 1.0F, 0.0F));
            final Vector3f arriving = toOrientation.transform(new Vector3f(0.0F, 1.0F, 0.0F));
            final float bend = leaving.angle(arriving);
            final float arc = bend < 1.0e-3F ? 1.0F
                    : Math.min(2.0F, Math.max(1.0F, 2.0F * (float) Math.tan(bend / 4.0F) / (float) Math.sin(bend / 2.0F)));
            this.fromTangent = leaving.mul(chord * arc);
            this.toTangent = arriving.mul(chord * arc);
            final Vector3f previous = new Vector3f(from);
            final Vector3f point = new Vector3f();
            for (int i = 1; i <= SAMPLES; i++) {
                hermite(from, this.fromTangent, to, this.toTangent, (float) i / SAMPLES, point);
                this.distances[i] = this.distances[i - 1] + point.distance(previous);
                previous.set(point);
            }
        }

        float length() {
            return this.distances[SAMPLES];
        }

        float parameter(final float distance) {
            if (distance <= 0.0F) {
                return 0.0F;
            }
            for (int i = 1; i <= SAMPLES; i++) {
                if (distance <= this.distances[i]) {
                    final float step = this.distances[i] - this.distances[i - 1];
                    final float within = step > 1.0e-6F ? (distance - this.distances[i - 1]) / step : 0.0F;
                    return (i - 1 + within) / SAMPLES;
                }
            }
            return 1.0F;
        }

        Vector3f point(final float distance, final Vector3f dest) {
            return hermite(this.from, this.fromTangent, this.to, this.toTangent, this.parameter(distance), dest);
        }

        Vector3f tangent(final float distance, final Vector3f dest) {
            final float t = this.parameter(distance);
            final float t2 = t * t;
            final float d00 = 6.0F * t2 - 6.0F * t;
            final float d10 = 3.0F * t2 - 4.0F * t + 1.0F;
            final float d01 = -6.0F * t2 + 6.0F * t;
            final float d11 = 3.0F * t2 - 2.0F * t;
            dest.set(this.from).mul(d00)
                    .add(this.fromTangent.x * d10, this.fromTangent.y * d10, this.fromTangent.z * d10)
                    .add(this.to.x * d01, this.to.y * d01, this.to.z * d01)
                    .add(this.toTangent.x * d11, this.toTangent.y * d11, this.toTangent.z * d11);
            if (dest.lengthSquared() < 1.0e-10F) {
                return this.fromOrientation.transform(dest.set(0.0F, 1.0F, 0.0F));
            }
            return dest.normalize();
        }

        Quaternionf orientation(final float distance, final Quaternionf dest) {
            return this.fromOrientation.slerp(this.toOrientation, this.parameter(distance), dest);
        }
    }

    private static final int[][][] FACES = {
            {{1, 0, -1}, {1, 1, -1}, {1, 1, 1}, {1, 0, 1}},
            {{-1, 0, 1}, {-1, 1, 1}, {-1, 1, -1}, {-1, 0, -1}},
            {{1, 0, 1}, {1, 1, 1}, {-1, 1, 1}, {-1, 0, 1}},
            {{-1, 0, -1}, {-1, 1, -1}, {1, 1, -1}, {1, 0, -1}},
            {{-1, 1, -1}, {-1, 1, 1}, {1, 1, 1}, {1, 1, -1}},
            {{-1, 0, -1}, {1, 0, -1}, {1, 0, 1}, {-1, 0, 1}},
    };

    private static void drawMitredCube(final PoseStack.Pose last, final VertexConsumer vb, final TextureAtlasSprite sprite, final KnotCurve curve,
                                       final float start, final float end, final float halfWidth, final Region side, final Region endRegion,
                                       final float from, final float to, final boolean capStart, final boolean capEnd, final int light) {
        final Vector3f startPoint = curve.point(start, new Vector3f());
        final Vector3f endPoint = curve.point(end, new Vector3f());
        final Vector3f startNormal = curve.tangent(start, new Vector3f());
        final Vector3f endNormal = curve.tangent(end, new Vector3f());
        final Vector3f axis = new Vector3f(endPoint).sub(startPoint);
        if (axis.lengthSquared() < 1.0e-10F) {
            curve.tangent((start + end) / 2.0F, axis);
        }
        axis.normalize();

        final Quaternionf frame = curve.orientation((start + end) / 2.0F, new Quaternionf());
        final Vector3f up = frame.transform(new Vector3f(0.0F, 1.0F, 0.0F));
        frame.premul(new Quaternionf().rotationTo(up, axis));
        final Vector3f x = frame.transform(new Vector3f(1.0F, 0.0F, 0.0F));
        final Vector3f z = frame.transform(new Vector3f(0.0F, 0.0F, 1.0F));
        final Vector3f middle = new Vector3f(startPoint).add(endPoint).mul(0.5F);

        final Vector3f[][][] corners = new Vector3f[2][2][2];
        final Vector3f base = new Vector3f();
        for (int sx = 0; sx < 2; sx++) {
            for (int sz = 0; sz < 2; sz++) {
                base.set(middle).fma((sx * 2 - 1) * halfWidth, x).fma((sz * 2 - 1) * halfWidth, z);
                corners[0][sx][sz] = cut(base, axis, startPoint, startNormal);
                corners[1][sx][sz] = cut(base, axis, endPoint, endNormal);
                final float near = new Vector3f(corners[0][sx][sz]).sub(middle).dot(axis);
                final float far = new Vector3f(corners[1][sx][sz]).sub(middle).dot(axis);
                if (far < near) {
                    final Vector3f pinch = new Vector3f(corners[0][sx][sz]).add(corners[1][sx][sz]).mul(0.5F);
                    corners[0][sx][sz] = pinch;
                    corners[1][sx][sz] = new Vector3f(pinch);
                }
            }
        }

        final Matrix4f matrix = last.pose();
        final float[][] sideUvs = uvs(side, from, to);
        final float[][] endUvs = uvs(endRegion, 0.0F, 1.0F);
        final Vector3f normal = new Vector3f();
        final Vector3f[] faceNormals = {x, new Vector3f(x).negate(), z, new Vector3f(z).negate(), axis, new Vector3f(axis).negate()};
        for (int f = 0; f < FACES.length; f++) {
            if (f == 4 && !capEnd || f == 5 && !capStart) {
                continue;
            }
            final float[][] uvs = f < 4 ? sideUvs : endUvs;
            normal.set(faceNormals[f]);
            final float shade = shade(normal);
            for (int k = 0; k < 4; k++) {
                final int[] sign = FACES[f][k];
                final Vector3f corner = corners[sign[1]][sign[0] > 0 ? 1 : 0][sign[2] > 0 ? 1 : 0];
                vb.addVertex(matrix, corner.x, corner.y, corner.z)
                        .setColor(shade, shade, shade, 1.0F)
                        .setUv(sprite.getU(uvs[k][0]), sprite.getV(uvs[k][1]))
                        .setLight(light)
                        .setNormal(last, normal.x, normal.y, normal.z);
            }
        }
    }

    private static Vector3f cut(final Vector3f base, final Vector3f axis, final Vector3f point, final Vector3f normal) {
        float facing = axis.dot(normal);
        if (Math.abs(facing) < 0.35F) {
            facing = facing < 0.0F ? -0.35F : 0.35F;
        }
        final float along = (point.x - base.x) * normal.x + (point.y - base.y) * normal.y + (point.z - base.z) * normal.z;
        return new Vector3f(base).fma(along / facing, axis);
    }

    private static float[][] uvs(final Region region, final float from, final float to) {
        final float u0 = region.u / 16.0F;
        final float u1 = (region.u + region.width) / 16.0F;
        final float v0 = (region.v + region.height * from) / 16.0F;
        final float v1 = (region.v + region.height * to) / 16.0F;
        return new float[][]{{u0, v0}, {u0, v1}, {u1, v1}, {u1, v0}};
    }

    private static float shade(final Vector3f normal) {
        final float x = normal.x * normal.x;
        final float y = normal.y * normal.y;
        final float z = normal.z * normal.z;
        return x * 0.6F + z * 0.8F + y * (normal.y > 0.0F ? 1.0F : 0.5F);
    }

    private static Vector3f hermite(final Vector3f p0, final Vector3f m0, final Vector3f p1, final Vector3f m1, final float t, final Vector3f dest) {
        final float t2 = t * t;
        final float t3 = t2 * t;
        final float h00 = 2.0F * t3 - 3.0F * t2 + 1.0F;
        final float h10 = t3 - 2.0F * t2 + t;
        final float h01 = -2.0F * t3 + 3.0F * t2;
        final float h11 = t3 - t2;
        return dest.set(p0).mul(h00)
                .add(m0.x * h10, m0.y * h10, m0.z * h10)
                .add(p1.x * h01, p1.y * h01, p1.z * h01)
                .add(m1.x * h11, m1.y * h11, m1.z * h11);
    }
    //#endregion

    public static boolean holds(final BlockPos pos) {
        for (final Shown shown : AUGERS.values()) {
            if (shown.start.equals(pos) || shown.end.equals(pos)) {
                return true;
            }
        }
        return false;
    }

    //#region // --- AIMING --- //
    public record Hit(UUID id, int segment, int index, double distanceSquared) {
        public boolean onKnot() {
            return this.segment < 0;
        }
    }

    @Nullable
    public static Hit raycast(final Vec3 from, final Vec3 to, final double maxDistanceSquared) {
        final double halfWidth = FlexibleAugerShape.SEGMENT_HALF_WIDTH;
        final double halfLength = FlexibleAugerShape.SEGMENT_HALF_LENGTH + FlexibleAugerShape.KNOT_LENGTH / 2.0;
        final AABB box = new AABB(-halfWidth, -halfLength, -halfWidth, halfWidth, halfLength, halfWidth);
        final Vector3f position = new Vector3f();
        final Quaternionf orientation = new Quaternionf();
        final Vector3f localFrom = new Vector3f();
        final Vector3f localTo = new Vector3f();
        double best = maxDistanceSquared;
        Hit hit = null;
        for (final Map.Entry<UUID, Shown> entry : AUGERS.entrySet()) {
            final float[] pose = entry.getValue().drawn;
            if (pose == null) {
                continue;
            }
            final int segments = (pose.length - FlexibleAugerPacket.ANCHORS) / 7;
            for (int i = 0; i < segments; i++) {
                position(pose, i, position);
                orientation(pose, i, orientation);
                orientation.transformInverse(localFrom.set((float) (from.x - position.x), (float) (from.y - position.y), (float) (from.z - position.z)));
                orientation.transformInverse(localTo.set((float) (to.x - position.x), (float) (to.y - position.y), (float) (to.z - position.z)));
                final Vec3 start = new Vec3(localFrom.x, localFrom.y, localFrom.z);
                final Optional<Vec3> clip = box.clip(start, new Vec3(localTo.x, localTo.y, localTo.z));
                if (clip.isPresent()) {
                    final double distance = clip.get().distanceToSqr(start);
                    if (distance < best) {
                        best = distance;
                        hit = new Hit(entry.getKey(), Math.abs(clip.get().y) <= FlexibleAugerShape.SEGMENT_HALF_LENGTH ? i : -1, i, distance);
                    }
                }
            }
        }
        return hit;
    }
    //#endregion

    //#region // --- POSES --- //
    private record LiveEnd(Vector3f position, Vector3f facing, Quaternionf frame) {
    }

    @Nullable
    private static LiveEnd liveEnd(final ClientLevel level, final BlockPos pos, final float partialTick) {
        if (!level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof final FlexibleAugerConnectorBlockEntity connector)) {
            return null;
        }
        final Vec3 tip = connector.getAttachmentPoint();
        final Direction facing = connector.getFacing();
        final Vector3d position = new Vector3d(tip.x, tip.y, tip.z);
        final Vector3d direction = new Vector3d(facing.getStepX(), facing.getStepY(), facing.getStepZ());
        final Quaternionf frame = new Quaternionf(facing.getRotation());
        if (Sable.HELPER.getContaining(level, pos) instanceof final ClientSubLevel subLevel) {
            final Pose3dc render = subLevel.renderPose(partialTick);
            render.transformPosition(position, position);
            render.orientation().transform(direction);
            frame.premul(new Quaternionf(render.orientation()));
        }
        return new LiveEnd(new Vector3f((float) position.x, (float) position.y, (float) position.z),
                new Vector3f((float) direction.x, (float) direction.y, (float) direction.z), frame);
    }

    private record Pin(Vector3f position, Quaternionf orientation) {
    }

    @Nullable
    private static Pin[] pins(final ClientLevel level, final List<LargeClamp> clamps, final int segments) {
        if (clamps.isEmpty()) {
            return null;
        }
        final Pin[] pins = new Pin[segments];
        for (final LargeClamp clamp : clamps) {
            if (clamp.segment < 0 || clamp.segment >= segments || ClampPose.supportMissing(level, clamp.support)) {
                continue;
            }
            final HoseClamp.Placed placed = clamp.placed(level);
            pins[clamp.segment] = new Pin(new Vector3f((float) placed.center().x, (float) placed.center().y, (float) placed.center().z),
                    new Quaternionf(placed.orientation()));
        }
        return pins;
    }

    private static void follow(final float[] pose, final int segments, @Nullable final LiveEnd start, @Nullable final LiveEnd end, @Nullable final Pin[] pins) {
        final float[] heldAt = new float[segments + 2];
        final Vector3f[] shifts = new Vector3f[segments + 2];
        int held = 0;
        heldAt[held] = -0.5F;
        shifts[held++] = start == null ? new Vector3f() : new Vector3f(start.position).sub(pose[0], pose[1], pose[2]);
        if (pins != null) {
            for (int s = 0; s < segments; s++) {
                if (pins[s] != null) {
                    heldAt[held] = s;
                    shifts[held++] = new Vector3f(pins[s].position).sub(position(pose, s, new Vector3f()));
                }
            }
        }
        heldAt[held] = segments - 0.5F;
        shifts[held++] = end == null ? new Vector3f() : new Vector3f(end.position).sub(pose[3], pose[4], pose[5]);
        if (start != null) {
            writeAnchor(pose, 0, 6, start);
        }
        if (end != null) {
            writeAnchor(pose, 3, 9, end);
        }

        int next = 1;
        final Vector3f shift = new Vector3f();
        final Quaternionf orientation = new Quaternionf();
        for (int s = 0; s < segments; s++) {
            while (heldAt[next] < s) {
                next++;
            }
            final float from = heldAt[next - 1];
            final float along = (s - from) / (heldAt[next] - from);
            shifts[next - 1].lerp(shifts[next], along, shift);
            final int at = FlexibleAugerPacket.ANCHORS + s * 7;
            pose[at] += shift.x;
            pose[at + 1] += shift.y;
            pose[at + 2] += shift.z;
            if (pins != null && pins[s] != null) {
                squareToClamp(pins[s].orientation, orientation(pose, s, orientation), orientation);
                pose[at + 3] = orientation.x;
                pose[at + 4] = orientation.y;
                pose[at + 5] = orientation.z;
                pose[at + 6] = orientation.w;
            }
        }
    }

    private static void squareToClamp(final Quaternionf clamp, final Quaternionf segment, final Quaternionf dest) {
        final Quaternionf nearest = new Quaternionf();
        float best = -1.0F;
        for (int flip = 0; flip < 2; flip++) {
            for (int quarter = 0; quarter < 4; quarter++) {
                final Quaternionf candidate = new Quaternionf(clamp).rotateX(flip * (float) Math.PI).rotateY(quarter * (float) Math.PI / 2.0F);
                final float closeness = Math.abs(candidate.dot(segment));
                if (closeness > best) {
                    best = closeness;
                    nearest.set(candidate);
                }
            }
        }
        dest.set(nearest);
    }

    private static void writeAnchor(final float[] pose, final int positionAt, final int facingAt, final LiveEnd end) {
        pose[positionAt] = end.position.x;
        pose[positionAt + 1] = end.position.y;
        pose[positionAt + 2] = end.position.z;
        pose[facingAt] = end.facing.x;
        pose[facingAt + 1] = end.facing.y;
        pose[facingAt + 2] = end.facing.z;
    }

    private static Quaternionf squaredTo(final Quaternionf frame, final Quaternionf target, final Quaternionf dest) {
        final Quaternionf relative = new Quaternionf(frame).conjugate().mul(target);
        final float twist = 2.0F * (float) Math.atan2(relative.y, relative.w);
        final float quarter = (float) Math.PI / 2.0F;
        final float turn = Math.round(twist / quarter) * quarter;
        return dest.set(frame).rotateY(turn);
    }

    private static Quaternionf alignedTo(final Quaternionf segment, final Vector3f direction, final Quaternionf dest) {
        if (direction.lengthSquared() < 1.0e-6F) {
            return dest.set(segment);
        }
        final Vector3f axis = segment.transform(new Vector3f(0.0F, 1.0F, 0.0F));
        return dest.rotationTo(axis, direction.normalize(new Vector3f())).mul(segment);
    }

    @Nullable
    private static float[] sample(final Shown shown, final double tick) {
        final Snapshot newest = shown.snapshots.peekLast();
        if (newest == null) {
            return null;
        }
        if (tick >= newest.tick) {
            return newest.data;
        }
        Snapshot before = null;
        Snapshot after = null;
        for (final Snapshot snapshot : shown.snapshots) {
            if (snapshot.tick <= tick) {
                before = snapshot;
            } else {
                after = snapshot;
                break;
            }
        }
        if (before == null) {
            return shown.snapshots.peekFirst().data;
        }
        if (after == null) {
            return before.data;
        }
        return blend(before.data, after.data, (float) ((tick - before.tick) / (after.tick - before.tick)));
    }

    private static float[] blend(final float[] from, final float[] to, final float alpha) {
        final float[] out = new float[to.length];
        for (int i = 0; i < FlexibleAugerPacket.ANCHORS; i++) {
            out[i] = Mth.lerp(alpha, from[i], to[i]);
        }
        final int segments = (out.length - FlexibleAugerPacket.ANCHORS) / 7;
        final Quaternionf a = new Quaternionf();
        final Quaternionf b = new Quaternionf();
        for (int s = 0; s < segments; s++) {
            final int at = FlexibleAugerPacket.ANCHORS + s * 7;
            for (int i = 0; i < 3; i++) {
                out[at + i] = Mth.lerp(alpha, from[at + i], to[at + i]);
            }
            a.set(from[at + 3], from[at + 4], from[at + 5], from[at + 6]);
            b.set(to[at + 3], to[at + 4], to[at + 5], to[at + 6]);
            a.slerp(b, alpha);
            out[at + 3] = a.x;
            out[at + 4] = a.y;
            out[at + 5] = a.z;
            out[at + 6] = a.w;
        }
        return out;
    }

    private static float[] relativeTo(final float[] pose, final int segments, final Vec3 camera) {
        final float[] out = pose.clone();
        for (int anchor = 0; anchor < 2; anchor++) {
            out[anchor * 3] = (float) (pose[anchor * 3] - camera.x);
            out[anchor * 3 + 1] = (float) (pose[anchor * 3 + 1] - camera.y);
            out[anchor * 3 + 2] = (float) (pose[anchor * 3 + 2] - camera.z);
        }
        for (int s = 0; s < segments; s++) {
            final int at = FlexibleAugerPacket.ANCHORS + s * 7;
            out[at] = (float) (pose[at] - camera.x);
            out[at + 1] = (float) (pose[at + 1] - camera.y);
            out[at + 2] = (float) (pose[at + 2] - camera.z);
        }
        return out;
    }

    private static Vector3f position(final float[] pose, final int segment, final Vector3f dest) {
        final int at = FlexibleAugerPacket.ANCHORS + segment * 7;
        return dest.set(pose[at], pose[at + 1], pose[at + 2]);
    }

    private static Quaternionf orientation(final float[] pose, final int segment, final Quaternionf dest) {
        final int at = FlexibleAugerPacket.ANCHORS + segment * 7;
        return dest.set(pose[at + 3], pose[at + 4], pose[at + 5], pose[at + 6]).normalize();
    }

    private static Vector3f end(final float[] pose, final int segment, final int side, final Vector3f dest) {
        final Quaternionf orientation = orientation(pose, segment, new Quaternionf());
        final Vector3f offset = orientation.transform(new Vector3f(0.0F, side * (float) FlexibleAugerShape.SEGMENT_HALF_LENGTH, 0.0F));
        return position(pose, segment, dest).add(offset);
    }
    //#endregion

    private FlexibleAugerRenderer() {
    }
}
