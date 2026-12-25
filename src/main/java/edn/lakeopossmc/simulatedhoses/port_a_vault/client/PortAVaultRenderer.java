package edn.lakeopossmc.simulatedhoses.port_a_vault.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import edn.lakeopossmc.simulatedhoses.port_a_vault.PortAVaultBlockEntity;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import com.mojang.math.Axis;
import edn.lakeopossmc.simulatedhoses.port_a_vault.PortAVaultBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.joml.Matrix4f;
import edn.lakeopossmc.simulatedhoses.client.HosePartialModels;

// --- PORT-A-VAULT RENDERER --- //
public class PortAVaultRenderer extends SafeBlockEntityRenderer<PortAVaultBlockEntity> {
    private static final float NAMEPLATE_Y = 1.5F;

    public PortAVaultRenderer(final BlockEntityRendererProvider.Context context) {
    }

    @Override
    protected void renderSafe(final PortAVaultBlockEntity be, final float partialTicks, final PoseStack ms, final MultiBufferSource buffer, final int light, final int overlay) {
        final SuperByteBuffer shaft = CachedBuffers.partial(HosePartialModels.PORT_A_VAULT_SHAFT, be.getBlockState());
        final float angle = KineticBlockEntityRenderer.getAngleForBe(be, be.getBlockPos(), Direction.Axis.Y);
        KineticBlockEntityRenderer.kineticRotationTransform(shaft, be, Direction.Axis.Y, angle, light)
                .renderInto(ms, buffer.getBuffer(RenderType.solid()));
        final BlockState state = be.getBlockState();
        if (!state.getValue(PortAVaultBlock.FROG)) {
            return;
        }
        final float facing = state.getValue(PortAVaultBlock.FACING).toYRot();
        final Vec3 target = be.frogTargetLocation();
        final float progress = be.isSpitting() ? be.spitProgress(partialTicks) : -1;
        final float face = progress < 0 ? 0 : Mth.clamp(Math.min(progress, 1 - progress) * 5, 0, 1);
        ms.pushPose();
        ms.translate(0.5F, 0, 0.5F);
        ms.mulPose(Axis.YP.rotationDegrees(VaultFrogRendering.placedYaw(facing)));
        ms.translate(-0.5F, 0, -0.5F);
        final VaultFrogRendering.Pose pose = VaultFrogRendering.render(ms, buffer, () -> buffer.getBuffer(RenderType.cutoutMipped()), state, light, overlay,
                target == null ? null : VaultFrogRendering.placedLocal(target, be.getBlockPos(), facing),
                progress, be.spitPackage(), be.frogOpen(partialTicks), face, be.isCatching(), false);
        be.setFrogPose(pose.yaw(), pose.pitch());
        ms.popPose();
        if (!be.frogName().isBlank()) {
            renderNameplateOnHover(be, Component.literal(be.frogName()), ms, buffer, light);
        }
    }

    private static void renderNameplateOnHover(final PortAVaultBlockEntity be, final Component name, final PoseStack ms, final MultiBufferSource buffer,
                                               final int light) {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.distanceToSqr(Vec3.atCenterOf(be.getBlockPos())) > 4096.0F) {
            return;
        }
        if (!(mc.hitResult instanceof final BlockHitResult hit) || hit.getType() == HitResult.Type.MISS || !hit.getBlockPos().equals(be.getBlockPos())) {
            return;
        }
        ms.pushPose();
        ms.translate(0.5F, NAMEPLATE_Y, 0.5F);
        ms.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
        ms.scale(0.025F, -0.025F, 0.025F);
        final Matrix4f pose = ms.last().pose();
        final int background = (int) (mc.options.getBackgroundOpacity(0.25F) * 255.0F) << 24;
        final Font font = mc.font;
        final float x = -font.width(name) / 2.0F;
        font.drawInBatch(name, x, 0, 553648127, false, pose, buffer, Font.DisplayMode.SEE_THROUGH, background, light);
        font.drawInBatch(name, x, 0, -1, false, pose, buffer, Font.DisplayMode.NORMAL, 0, light);
        ms.popPose();
    }
}
