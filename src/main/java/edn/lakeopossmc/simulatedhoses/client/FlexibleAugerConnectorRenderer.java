package edn.lakeopossmc.simulatedhoses.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import edn.lakeopossmc.simulatedhoses.blocks.FlexibleAugerConnectorBlock;
import edn.lakeopossmc.simulatedhoses.blocks.FlexibleAugerConnectorBlockEntity;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

// --- FLEXIBLE AUGER CONNECTOR RENDERER --- //
public class FlexibleAugerConnectorRenderer extends SafeBlockEntityRenderer<FlexibleAugerConnectorBlockEntity> {

    public FlexibleAugerConnectorRenderer(final BlockEntityRendererProvider.Context context) {
    }

    @Override
    protected void renderSafe(final FlexibleAugerConnectorBlockEntity be, final float partialTicks, final PoseStack ms, final MultiBufferSource buffer, final int light, final int overlay) {
        final BlockState state = be.getBlockState();
        final Direction facing = state.getValue(FlexibleAugerConnectorBlock.FACING);
        final Direction.Axis axis = facing.getAxis();
        final SuperByteBuffer shaft = CachedBuffers.partial(HosePartialModels.FLEXIBLE_AUGER_CONNECTOR_SHAFT, state);
        KineticBlockEntityRenderer.kineticRotationTransform(shaft, be, axis, KineticBlockEntityRenderer.getAngleForBe(be, be.getBlockPos(), axis), light);
        shaft.rotateCentered(facing.getRotation()).renderInto(ms, buffer.getBuffer(RenderType.cutoutMipped()));
    }
}
