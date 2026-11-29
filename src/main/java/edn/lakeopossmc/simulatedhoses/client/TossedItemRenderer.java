package edn.lakeopossmc.simulatedhoses.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import edn.lakeopossmc.simulatedhoses.auger.TossedItemEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

// --- TOSSED ITEM RENDERER --- //
public class TossedItemRenderer extends ItemEntityRenderer {
    public TossedItemRenderer(final EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(final ItemEntity entity, final float yaw, final float partialTicks, final PoseStack poseStack, final MultiBufferSource buffer, final int light) {
        if (!(entity instanceof final TossedItemEntity tossed) || !tossed.isTumbling()) {
            super.render(entity, yaw, partialTicks, poseStack, buffer, light);
            return;
        }
        final ItemStack item = entity.getItem();
        if (item.isEmpty()) {
            return;
        }
        poseStack.pushPose();
        poseStack.translate(0.0, entity.getBoundingBox().getYsize() / 2.0 - 1.0 / 8.0, 0.0);

        final Entity camera = Minecraft.getInstance().getCameraEntity();
        if (camera != null) {
            final Vec3 diff = entity.getBoundingBox().getCenter().subtract(camera.getEyePosition(partialTicks));
            poseStack.mulPose(Axis.YP.rotationDegrees((float) Math.toDegrees(Mth.atan2(diff.x, diff.z)) + 180.0F));
            poseStack.mulPose(Axis.XP.rotationDegrees((float) Math.toDegrees(Mth.atan2(diff.y, Math.sqrt(diff.x * diff.x + diff.z * diff.z)))));
        }
        final float age = entity.tickCount + partialTicks;
        poseStack.mulPose(Axis.ZP.rotationDegrees(age * 2.0F * entityRandom(entity, 16)));
        poseStack.mulPose(Axis.XP.rotationDegrees(age * entityRandom(entity, 32)));

        Minecraft.getInstance().getItemRenderer().renderStatic(item, ItemDisplayContext.GROUND, light, OverlayTexture.NO_OVERLAY,
                poseStack, buffer, entity.level(), 0);
        poseStack.popPose();
    }

    private static int entityRandom(final Entity entity, final int maxValue) {
        return (System.identityHashCode(entity) * 31) % maxValue;
    }
}
