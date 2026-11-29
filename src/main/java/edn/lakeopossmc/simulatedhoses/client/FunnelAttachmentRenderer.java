package edn.lakeopossmc.simulatedhoses.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderer;
import edn.lakeopossmc.simulatedhoses.blocks.FunnelAttachmentBlockEntity;
import net.createmod.catnip.animation.AnimationTickHolder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import java.util.List;

// --- FUNNEL ATTACHMENT RENDERER --- //
public class FunnelAttachmentRenderer extends SmartBlockEntityRenderer<FunnelAttachmentBlockEntity> {
    private static final float FLOOR = 6.0F / 16.0F - 0.5F;
    private static final float STACK_STEP = 1.0F / 16.0F;
    private static final float SCALE = 0.7F;
    private static final float COPY_STEP = 1.0F / 32.0F;
    private static final float SHAKE_SPEED = 1.4F;
    private static final float SHAKE_SHIFT = 0.6F / 16.0F;
    private static final float SHAKE_TURN = 9.0F;
    private static final float SHAKE_TILT = 6.0F;
    private static final float PULSE_SPEED = 0.5F;
    private static final float PULSE = 0.1F;

    public FunnelAttachmentRenderer(final BlockEntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    protected void renderSafe(final FunnelAttachmentBlockEntity funnel, final float partialTicks, final PoseStack poseStack, final MultiBufferSource buffer,
                              final int light, final int overlay) {
        super.renderSafe(funnel, partialTicks, poseStack, buffer, light, overlay);
        final List<ItemStack> caught = funnel.getCaught();
        if (caught.isEmpty()) {
            return;
        }
        final ItemRenderer items = Minecraft.getInstance().getItemRenderer();
        poseStack.pushPose();
        poseStack.translate(0.5, 0.5, 0.5);
        poseStack.mulPose(funnel.getFacing().getRotation());
        final float time = AnimationTickHolder.getRenderTime(funnel.getLevel());
        float height = FLOOR + 1.0F / 32.0F;
        for (int i = 0; i < caught.size(); i++) {
            final ItemStack stack = caught.get(i);
            final float angle = funnel.getCaughtAngle(i);
            final RandomSource scatter = RandomSource.create(Float.floatToIntBits(angle) * 31L + i);
            final int copies = copiesFor(stack);
            for (int copy = 0; copy < copies; copy++) {
                final float phase = scatter.nextFloat() * Mth.TWO_PI;
                final float jitterX = (scatter.nextFloat() - 0.5F) * 1.0F / 16.0F;
                final float jitterZ = (scatter.nextFloat() - 0.5F) * 1.0F / 16.0F;
                final float turn = angle + scatter.nextFloat() * 360.0F;
                final float wobble = 0.7F * Mth.sin(time * SHAKE_SPEED + phase) + 0.3F * Mth.sin(time * SHAKE_SPEED * 2.3F + phase * 3.0F);
                final float pulse = 1.0F + PULSE * Mth.sin(time * PULSE_SPEED + phase * 0.5F);

                poseStack.pushPose();
                poseStack.translate(jitterX + wobble * SHAKE_SHIFT, height, jitterZ + Mth.cos(time * SHAKE_SPEED * 1.3F + phase) * SHAKE_SHIFT);
                poseStack.mulPose(Axis.YP.rotationDegrees(turn + wobble * SHAKE_TURN));
                poseStack.mulPose(Axis.XP.rotationDegrees(90.0F + Mth.sin(time * SHAKE_SPEED * 0.8F + phase * 2.0F) * SHAKE_TILT));
                poseStack.scale(SCALE * pulse, SCALE * pulse, SCALE * pulse);
                items.renderStatic(stack, ItemDisplayContext.FIXED, light, overlay, poseStack, buffer, funnel.getLevel(), i * 8 + copy);
                poseStack.popPose();
                height += COPY_STEP;
            }
            height += STACK_STEP - COPY_STEP;
        }
        poseStack.popPose();
    }

    private static int copiesFor(final ItemStack stack) {
        return Math.min(4, 1 + Mth.log2(Math.max(1, stack.getCount())) / 2);
    }
}
