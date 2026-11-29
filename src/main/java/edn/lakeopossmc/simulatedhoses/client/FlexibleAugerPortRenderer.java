package edn.lakeopossmc.simulatedhoses.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.content.kinetics.base.DirectionalAxisKineticBlock;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import edn.lakeopossmc.simulatedhoses.blocks.FlexibleAugerPortBlock;
import edn.lakeopossmc.simulatedhoses.blocks.FlexibleAugerPortBlockEntity;
import edn.lakeopossmc.simulatedhoses.blocks.FlexibleAugerRearPortBlock;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

// --- FLEXIBLE AUGER PORT RENDERER --- //
public class FlexibleAugerPortRenderer extends SafeBlockEntityRenderer<FlexibleAugerPortBlockEntity> {

    public FlexibleAugerPortRenderer(final BlockEntityRendererProvider.Context context) {
    }

    @Override
    protected void renderSafe(final FlexibleAugerPortBlockEntity be, final float partialTicks, final PoseStack ms, final MultiBufferSource buffer, final int light, final int overlay) {
        final BlockState state = be.getBlockState();
        final Direction facing = state.getValue(FlexibleAugerPortBlock.FACING);
        final boolean rear = state.getBlock() instanceof FlexibleAugerRearPortBlock;
        final Direction.Axis axis = rear ? facing.getAxis() : ((DirectionalAxisKineticBlock) state.getBlock()).getRotationAxis(state);
        final Quaternionf orientation = orientation(facing, rear ? (facing.getAxis() == Direction.Axis.Z ? Direction.Axis.X : Direction.Axis.Z) : axis);
        final VertexConsumer consumer = buffer.getBuffer(RenderType.cutoutMipped());
        final float angle = KineticBlockEntityRenderer.getAngleForBe(be, be.getBlockPos(), axis);

        final SuperByteBuffer shaft = CachedBuffers.partial(rear ? HosePartialModels.FLEXIBLE_AUGER_REAR_PORT_SHAFT : HosePartialModels.FLEXIBLE_AUGER_PORT_SHAFT, state);
        KineticBlockEntityRenderer.kineticRotationTransform(shaft, be, axis, angle, light);
        shaft.rotateCentered(orientation).renderInto(ms, consumer);

        // * Extender and port
        final float extender = be.getExtenderOffset(partialTicks) / 16.0F;
        final float port = be.getPortOffset(partialTicks) / 16.0F;
        final boolean powered = state.getValue(FlexibleAugerPortBlock.POWERED);
        slide(CachedBuffers.partial(powered ? HosePartialModels.FLEXIBLE_AUGER_PORT_EXTENDER_POWERED : HosePartialModels.FLEXIBLE_AUGER_PORT_EXTENDER, state), facing, extender)
                .rotateCentered(orientation).light(light).renderInto(ms, consumer);
        slide(CachedBuffers.partial(powered ? HosePartialModels.FLEXIBLE_AUGER_PORT_PORT_POWERED : HosePartialModels.FLEXIBLE_AUGER_PORT_PORT, state), facing, port)
                .rotateCentered(orientation).light(light).renderInto(ms, consumer);

        final SuperByteBuffer portShaft = slide(CachedBuffers.partial(HosePartialModels.FLEXIBLE_AUGER_PORT_PORT_SHAFT, state), facing, port);
        KineticBlockEntityRenderer.kineticRotationTransform(portShaft, be, facing.getAxis(), be.getPortShaftAngle(partialTicks), light);
        portShaft.rotateCentered(orientation).renderInto(ms, consumer);
    }

    private static SuperByteBuffer slide(final SuperByteBuffer model, final Direction facing, final float offset) {
        return model.translate(facing.getStepX() * offset, facing.getStepY() * offset, facing.getStepZ() * offset);
    }

    private static Quaternionf orientation(final Direction facing, final Direction.Axis axis) {
        final Vector3f up = new Vector3f(facing.getStepX(), facing.getStepY(), facing.getStepZ());
        final Vector3f along = new Vector3f(axis == Direction.Axis.X ? 1 : 0, axis == Direction.Axis.Y ? 1 : 0, axis == Direction.Axis.Z ? 1 : 0);
        final Vector3f side = new Vector3f(up).cross(along);
        return new Matrix3f(side, up, along).getNormalizedRotation(new Quaternionf());
    }

    @Override
    public boolean shouldRenderOffScreen(final FlexibleAugerPortBlockEntity be) {
        return true;
    }
}
