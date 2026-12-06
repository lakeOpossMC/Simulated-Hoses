package edn.lakeopossmc.simulatedhoses.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

// --- AIM MARKER ON LINES --- //
public final class LineAimMarker {
    private static final float HALF_SIZE = 1.0F / 12.0F;
    private static final int WHITE = 0xFFFFFF;

    private static final RenderType MARKER = RenderType.create("simulatedhoses_line_aim_marker",
            DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 256, false, false,
            RenderType.CompositeState.builder()
                    .setShaderState(RenderStateShard.POSITION_COLOR_SHADER)
                    .setTransparencyState(RenderStateShard.NO_TRANSPARENCY)
                    .setDepthTestState(RenderStateShard.NO_DEPTH_TEST)
                    .setCullState(RenderStateShard.CULL)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .createCompositeState(false));

    private LineAimMarker() {
    }

    public static void render(final RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_WEATHER) {
            return;
        }
        final Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.options.hideGui) {
            return;
        }
        final float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 point = ClampPlacementClient.markerPoint(minecraft, partialTick);
        int color = ClampPlacementClient.markerColor();
        if (point == null) {
            point = LineGrabClientHandler.grabPoint(minecraft, partialTick);
            color = WHITE;
        }
        if (point == null) {
            return;
        }

        final Vec3 camera = event.getCamera().getPosition();
        final PoseStack ms = event.getPoseStack();
        ms.pushPose();
        ms.translate(point.x - camera.x, point.y - camera.y, point.z - camera.z);
        final MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        cube(buffers.getBuffer(MARKER), ms.last().pose(), color);
        buffers.endBatch(MARKER);
        ms.popPose();
    }

    private static void cube(final VertexConsumer vc, final Matrix4f pose, final int color) {
        final float r = (color >> 16 & 0xFF) / 255.0F;
        final float g = (color >> 8 & 0xFF) / 255.0F;
        final float b = (color & 0xFF) / 255.0F;
        final float h = HALF_SIZE;
        quad(vc, pose, r, g, b, -h, h, -h, -h, h, h, h, h, h, h, h, -h);
        quad(vc, pose, r, g, b, -h, -h, -h, h, -h, -h, h, -h, h, -h, -h, h);
        quad(vc, pose, r, g, b, -h, -h, -h, -h, h, -h, h, h, -h, h, -h, -h);
        quad(vc, pose, r, g, b, -h, -h, h, h, -h, h, h, h, h, -h, h, h);
        quad(vc, pose, r, g, b, -h, -h, -h, -h, -h, h, -h, h, h, -h, h, -h);
        quad(vc, pose, r, g, b, h, -h, -h, h, h, -h, h, h, h, h, -h, h);
    }

    private static void quad(final VertexConsumer vc, final Matrix4f pose, final float r, final float g, final float b,
                             final float x0, final float y0, final float z0, final float x1, final float y1, final float z1,
                             final float x2, final float y2, final float z2, final float x3, final float y3, final float z3) {
        vc.addVertex(pose, x0, y0, z0).setColor(r, g, b, 1.0F);
        vc.addVertex(pose, x1, y1, z1).setColor(r, g, b, 1.0F);
        vc.addVertex(pose, x2, y2, z2).setColor(r, g, b, 1.0F);
        vc.addVertex(pose, x3, y3, z3).setColor(r, g, b, 1.0F);
    }
}
