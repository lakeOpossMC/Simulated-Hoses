package edn.lakeopossmc.simulatedhoses.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.math.OrientedBoundingBox3d;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.simulated_team.simulated.content.blocks.rope.RopeStrandHolderBehavior;
import dev.simulated_team.simulated.content.blocks.rope.strand.client.ClientRopePoint;
import dev.simulated_team.simulated.content.blocks.rope.strand.client.ClientRopeStrand;
import dev.simulated_team.simulated.content.blocks.rope.strand.client.ZiplineClientManager;
import dev.simulated_team.simulated.util.SimMathUtils;
import edn.lakeopossmc.simulatedhoses.hose.HoseHolderBehavior;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3dc;

import java.util.List;
import java.util.Objects;

// --- DRAWS A HOSE ALONG ITS PHYSICS STRAND --- //
public final class HoseStrandRenderer {
    public record HoseRenderPoint(Quaternionf orientation, Vector3d position, @Nullable Quaternionf knot) {
        public HoseRenderPoint(final Quaternionf orientation, final Vector3d position) {
            this(orientation, position, null);
        }

    }

    // * Outline size used when hovering a hose to ride or cut it
    private static final float OUTLINE_RADIUS = 3.0f / 16.0f;

    public static void render(final SmartBlockEntity be, final RopeStrandHolderBehavior holder, final float partialTick, final PoseStack ps, final MultiBufferSource buffer) {
        render(be, holder, partialTick, ps, buffer, HosePartialModels.HOSE, HosePartialModels.HOSE_KNOT);
    }

    public static void render(final SmartBlockEntity be, final RopeStrandHolderBehavior holder, final float partialTick, final PoseStack ps, final MultiBufferSource buffer,
                              final PartialModel segment, final PartialModel joint) {
        final Level level = be.getLevel();
        if (level == null) {
            return;
        }

        final BlockPos ownerPos = be.getBlockPos();

        final SuperByteBuffer middle = CachedBuffers.partialFacing(segment, AllBlocks.ROPE.getDefaultState(), Direction.NORTH);
        final SuperByteBuffer knot = CachedBuffers.partialFacing(joint, AllBlocks.ROPE.getDefaultState(), Direction.NORTH);
        final VertexConsumer vb = buffer.getBuffer(RenderType.cutout());

        final SubLevel subLevel = Sable.HELPER.getContaining(be);
        Pose3dc containingPose = null;
        if (subLevel instanceof final ClientSubLevel clientSubLevel) {
            containingPose = clientSubLevel.renderPose();
        }

        final ClientRopeStrand strand = holder.getClientStrand();
        if (!holder.ownsRope() || strand == null) {
            return;
        }
        LineGrabClientHandler.noteHose(strand, ownerPos);

        final List<ClientRopePoint> points = strand.getPoints();
        if (points.size() <= 1) {
            return;
        }

        final ObjectArrayList<HoseRenderPoint> renderPoints;
        if (holder instanceof final HoseHolderBehavior hoseHolder) {
            final ClampRenderer.Clamped clamped = ClampRenderer.clampedPositions(level, hoseHolder, strand, partialTick);
            renderPoints = buildRenderPoints(clamped.positions(), clamped.segments(), clamped.knots());
        } else {
            renderPoints = buildRenderPoints(partialTick, points);
        }
        if (renderPoints.isEmpty()) {
            return;
        }

        ps.pushPose();
        for (int i = 1; i < renderPoints.size(); i++) {
            final HoseRenderPoint renderPoint0 = renderPoints.get(i - 1);
            final HoseRenderPoint renderPoint1 = renderPoints.get(i);
            final Vector3d globalRenderPos = new Vector3d(renderPoint0.position());
            final Vector3d renderPos = renderPoint0.position();
            final Quaternionf orientation = renderPoint0.orientation();
            final Quaternionf knotOrientation = renderPoint0.knot() == null ? null : new Quaternionf(renderPoint0.knot());

            final double length = renderPoint1.position().distance(renderPoint0.position());

            if (containingPose != null) {
                containingPose.transformPositionInverse(renderPos);
                final Quaternionf toLocal = new Quaternionf(containingPose.orientation()).conjugate();
                orientation.premul(toLocal);
                if (knotOrientation != null) {
                    knotOrientation.premul(toLocal);
                }
            }

            ps.pushPose();
            ps.translate(renderPos.x - ownerPos.getX(), renderPos.y - ownerPos.getY(), renderPos.z - ownerPos.getZ());
            ps.mulPose(orientation);
            ps.translate(-0.5, -0.5, -0.5);
            final BlockPos pos = BlockPos.containing(globalRenderPos.x, globalRenderPos.y, globalRenderPos.z);
            final int worldLight = LevelRenderer.getLightColor(level, pos);

            if (i > 1 && knotOrientation == null) {
                knot.light(worldLight).renderInto(ps, vb);
            } else if (i > 1) {
                ps.pushPose();
                ps.translate(0.5, 0.5, 0.5);
                ps.mulPose(new Quaternionf(orientation).conjugate().mul(knotOrientation));
                ps.translate(-0.5, -0.5, -0.5);
                knot.light(worldLight).renderInto(ps, vb);
                ps.popPose();
            }
            ps.translate(0.0, 0.5, 0.0);
            ps.scale(1.0f, (float) length, 1.0f);

            middle.light(worldLight).renderInto(ps, vb);
            ps.popPose();
        }
        ps.popPose();

        final HoseRenderPoint last = renderPoints.getLast();
        if (containingPose != null) {
            containingPose.transformPositionInverse(last.position());
            last.orientation().premul(new Quaternionf(containingPose.orientation()).conjugate());
        }

        if (holder instanceof final HoseHolderBehavior hoseHolder) {
            ClampRenderer.renderOnHose(level, ownerPos, hoseHolder, strand, partialTick, containingPose, ps, buffer);
        }

        if (Objects.equals(ClampPlacementClient.outlinedLine(), strand.getUuid())) {
            final int color = ClampPlacementClient.outlineColor();
            renderOutline(ps, buffer, renderPoints, ownerPos, (color >> 16 & 0xFF) / 255.0F, (color >> 8 & 0xFF) / 255.0F, (color & 0xFF) / 255.0F, 1.0F);
        } else if (Objects.equals(ZiplineClientManager.hoveringRope, strand.getUuid())) {
            renderOutline(ps, buffer, renderPoints, ownerPos, 0.0F, 0.0F, 0.0F, 0.4F);
        }
    }

    private static void renderOutline(final PoseStack ps, final MultiBufferSource buffer, final ObjectArrayList<HoseRenderPoint> renderPoints, final BlockPos ownerPos,
                                      final float red, final float green, final float blue, final float alpha) {
        final float rad = OUTLINE_RADIUS;
        final Vector3d previousCorner = new Vector3d();
        final Vector3d currentCorner = new Vector3d();
        final Vector3d cornerDiff = new Vector3d();

        final Vector3d[] corners = {
                new Vector3d(-rad, 0, -rad),
                new Vector3d(-rad, 0, rad),
                new Vector3d(rad, 0, rad),
                new Vector3d(rad, 0, -rad),
        };

        final VertexConsumer linesVB = buffer.getBuffer(RenderType.lines());
        final Matrix4f pose = ps.last().pose();

        for (int i = 0; i < renderPoints.size() + 1; i++) {
            final HoseRenderPoint renderPoint0 = renderPoints.get(Math.max(0, i - 1));
            final HoseRenderPoint renderPoint1 = renderPoints.get(Math.min(renderPoints.size() - 1, i));
            final boolean start = i == 0;
            final boolean end = i == renderPoints.size();

            for (final Vector3d corner : corners) {
                renderPoint0.orientation().transform(start ? corner.rotateY(Math.PI / 2.0, previousCorner) : corner, previousCorner)
                        .add(renderPoint0.position())
                        .sub(ownerPos.getX(), ownerPos.getY(), ownerPos.getZ());

                renderPoint1.orientation().transform(end ? corner.rotateY(Math.PI / 2.0, corner) : corner, currentCorner)
                        .add(renderPoint1.position())
                        .sub(ownerPos.getX(), ownerPos.getY(), ownerPos.getZ());

                currentCorner.sub(previousCorner, cornerDiff).normalize();

                linesVB.addVertex(pose, (float) previousCorner.x, (float) previousCorner.y, (float) previousCorner.z)
                        .setColor(red, green, blue, alpha)
                        .setNormal(ps.last(), (float) cornerDiff.x, (float) cornerDiff.y, (float) cornerDiff.z);

                linesVB.addVertex(pose, (float) currentCorner.x, (float) currentCorner.y, (float) currentCorner.z)
                        .setColor(red, green, blue, alpha)
                        .setNormal(ps.last(), (float) cornerDiff.x, (float) cornerDiff.y, (float) cornerDiff.z);
            }
        }
    }

    public static @NotNull ObjectArrayList<HoseRenderPoint> buildRenderPoints(final float partialTick, final List<ClientRopePoint> inputPoints) {
        final List<Vector3d> positions = new ObjectArrayList<>(inputPoints.size());
        for (final ClientRopePoint point : inputPoints) {
            positions.add(point.renderPos(partialTick, new Vector3d()));
        }
        return buildRenderPoints(positions);
    }

    public static @NotNull ObjectArrayList<HoseRenderPoint> buildRenderPoints(final List<Vector3d> inputPoints) {
        return buildRenderPoints(inputPoints, null, null);
    }

    public static @NotNull ObjectArrayList<HoseRenderPoint> buildRenderPoints(final List<Vector3d> inputPoints,
                                                                            @Nullable final Quaternionf[] segmentTurns, @Nullable final Quaternionf[] knotTurns) {
        final ObjectArrayList<HoseRenderPoint> renderPoints = new ObjectArrayList<>();
        int start = 0;
        int end = inputPoints.size();
        while (end - start >= 2 && inputPoints.get(start).distanceSquared(inputPoints.get(start + 1)) < 1e-3) {
            start++;
        }
        while (end - start >= 2 && inputPoints.get(end - 1).distanceSquared(inputPoints.get(end - 2)) < 1e-3) {
            end--;
        }
        if (end - start <= 1) {
            return new ObjectArrayList<>();
        }
        final List<Vector3d> points = inputPoints.subList(start, end);

        final Vector3dc pointZeroPosition = points.get(0);
        final Vector3dc pointOnePosition = points.get(1);

        final Vector3d normal = pointOnePosition.sub(pointZeroPosition, new Vector3d()).normalize();

        final Quaternionf runningRotation;
        if (normal.dot(OrientedBoundingBox3d.UP) < 0) {
            runningRotation = SimMathUtils.getQuaternionfFromVectorRotation(new Vector3d(0, -1, 0), normal);
            runningRotation.rotateZ((float) Math.PI);
        } else {
            runningRotation = SimMathUtils.getQuaternionfFromVectorRotation(new Vector3d(0, 1, 0), normal);
        }

        renderPoints.add(point(runningRotation, pointZeroPosition, start, segmentTurns, knotTurns));

        final Vector3d runningNormal = new Vector3d();

        for (int i = 2; i < points.size(); i++) {
            final Vector3d pointA = points.get(i - 1);
            final Vector3d pointB = points.get(i);

            runningNormal.set(pointB).sub(pointA).normalize();

            if (runningNormal.dot(OrientedBoundingBox3d.UP) < -0.15) {
                runningRotation.set(SimMathUtils.getQuaternionfFromVectorRotation(new Vector3d(0, -1, 0), runningNormal));
                runningRotation.rotateZ((float) Math.PI);
            } else {
                runningRotation.set(SimMathUtils.getQuaternionfFromVectorRotation(new Vector3d(0, 1, 0), runningNormal));
            }

            renderPoints.add(point(runningRotation, pointA, start + i - 1, segmentTurns, knotTurns));
            normal.set(runningNormal);
        }

        renderPoints.add(point(runningRotation, points.getLast(), start + points.size() - 1, segmentTurns, knotTurns));
        return renderPoints;
    }

    private static HoseRenderPoint point(final Quaternionf running, final Vector3dc position, final int index,
                                         @Nullable final Quaternionf[] segmentTurns, @Nullable final Quaternionf[] knotTurns) {
        final Quaternionf segment = segmentTurns != null && segmentTurns[index] != null ? segmentTurns[index] : running;
        final Quaternionf knot = knotTurns != null ? knotTurns[index] : null;
        return new HoseRenderPoint(new Quaternionf(segment), new Vector3d(position), knot == null ? null : new Quaternionf(knot));
    }

    private HoseStrandRenderer() {
    }
}
