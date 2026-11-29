package edn.lakeopossmc.simulatedhoses.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.logistics.box.PackageItem;
import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderer;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import edn.lakeopossmc.simulatedhoses.blocks.FunnelAttachmentBlockEntity;
import net.createmod.catnip.animation.AnimationTickHolder;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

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
    private static final float PACKAGE_PULSE = 0.04F;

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
            if (PackageItem.isPackage(stack)) {
                height += this.renderPackage(funnel, stack, angle, scatter, time, height, poseStack, buffer, light);
                continue;
            }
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

    // * A stuck package is drawn with its full-size entity model
    private float renderPackage(final FunnelAttachmentBlockEntity funnel, final ItemStack stack, final float angle, final RandomSource scatter,
                                final float time, final float height, final PoseStack poseStack, final MultiBufferSource buffer, final int light) {
        final PartialModel model = AllPartialModels.PACKAGES.get(BuiltInRegistries.ITEM.getKey(stack.getItem()));
        if (model == null) {
            return 0.0F;
        }
        final float phase = scatter.nextFloat() * Mth.TWO_PI;
        final float wobble = 0.7F * Mth.sin(time * SHAKE_SPEED + phase) + 0.3F * Mth.sin(time * SHAKE_SPEED * 2.3F + phase * 3.0F);
        final float pulse = 1.0F + PACKAGE_PULSE * Mth.sin(time * PULSE_SPEED + phase * 0.5F);

        poseStack.pushPose();
        poseStack.translate(wobble * SHAKE_SHIFT, height, Mth.cos(time * SHAKE_SPEED * 1.3F + phase) * SHAKE_SHIFT);
        poseStack.mulPose(Axis.YP.rotationDegrees(angle + wobble * SHAKE_TURN));
        poseStack.mulPose(Axis.XP.rotationDegrees(Mth.sin(time * SHAKE_SPEED * 0.8F + phase * 2.0F) * SHAKE_TILT * 0.5F));
        poseStack.scale(pulse, pulse, pulse);
        CachedBuffers.partial(model, Blocks.AIR.defaultBlockState())
                .translate(-0.5F, 0.0F, -0.5F)
                .light(light)
                .renderInto(poseStack, buffer.getBuffer(RenderType.solid()));
        poseStack.popPose();
        return PackageItem.getHeight(stack);
    }

    private static int copiesFor(final ItemStack stack) {
        return Math.min(4, 1 + Mth.log2(Math.max(1, stack.getCount())) / 2);
    }
}
