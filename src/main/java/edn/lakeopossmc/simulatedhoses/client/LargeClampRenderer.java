package edn.lakeopossmc.simulatedhoses.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.AllBlocks;
import edn.lakeopossmc.simulatedhoses.clamp.LargeClamp;
import edn.lakeopossmc.simulatedhoses.clamp.ClampPose;
import edn.lakeopossmc.simulatedhoses.clamp.HoseClamp;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Quaternionf;
import org.joml.Vector3d;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// --- DRAWS LARGE CLAMPS --- //
public final class LargeClampRenderer {
    private static final Map<UUID, List<LargeClamp>> CLAMPS = new HashMap<>();

    private LargeClampRenderer() {
    }

    public static void receive(final UUID auger, final List<LargeClamp> clamps) {
        if (clamps.isEmpty()) {
            CLAMPS.remove(auger);
        } else {
            CLAMPS.put(auger, clamps);
        }
    }

    // * The clamps on an auger, as last sent
    public static List<LargeClamp> clamps(final UUID auger) {
        return CLAMPS.getOrDefault(auger, List.of());
    }

    public static void clientReset() {
        CLAMPS.clear();
    }

    public static void onRenderStage(final RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || CLAMPS.isEmpty()) {
            return;
        }
        final Minecraft minecraft = Minecraft.getInstance();
        final ClientLevel level = minecraft.level;
        if (level == null) {
            return;
        }
        // * Forgotten along with their auger
        CLAMPS.keySet().removeIf(id -> FlexibleAugerRenderer.view(id) == null);

        final Vec3 camera = event.getCamera().getPosition();
        final float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        final PoseStack ps = event.getPoseStack();
        final MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        final VertexConsumer vb = buffers.getBuffer(RenderType.cutout());

        for (final Map.Entry<UUID, List<LargeClamp>> entry : CLAMPS.entrySet()) {
            for (final LargeClamp clamp : entry.getValue()) {
                if (ClampPose.supportMissing(level, clamp.support)) {
                    continue;
                }
                final HoseClamp.Placed placed = clamp.placed(level);
                final Vector3d center = placed.center();
                ClampRenderer.noteAuger(entry.getKey(), clamp.id, center, placed.orientation(), level.getGameTime());

                final int light = LevelRenderer.getLightColor(level, BlockPos.containing(center.x, center.y, center.z));
                ps.pushPose();
                ps.translate(center.x - camera.x, center.y - camera.y, center.z - camera.z);
                ps.mulPose(new Quaternionf(placed.orientation()));
                ps.translate(-ClampPose.AUGER_CENTER.x(), -ClampPose.AUGER_CENTER.y(), -ClampPose.AUGER_CENTER.z());
                final int tint = ClampStrain.tint(BlockPos.ZERO, entry.getKey(), clamp.id, partialTick);
                CachedBuffers.partial(HosePartialModels.largeClamp(clamp.color), AllBlocks.ROPE.getDefaultState()).light(light)
                        .color(tint >> 16 & 0xFF, tint >> 8 & 0xFF, tint & 0xFF, 255).renderInto(ps, vb);
                ps.popPose();
            }
        }
        buffers.endBatch(RenderType.cutout());
    }
}
