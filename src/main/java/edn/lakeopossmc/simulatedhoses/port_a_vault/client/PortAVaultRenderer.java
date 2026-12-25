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
import edn.lakeopossmc.simulatedhoses.client.HosePartialModels;

// --- PORT-A-VAULT RENDERER --- //
public class PortAVaultRenderer extends SafeBlockEntityRenderer<PortAVaultBlockEntity> {

    public PortAVaultRenderer(final BlockEntityRendererProvider.Context context) {
    }

    @Override
    protected void renderSafe(final PortAVaultBlockEntity be, final float partialTicks, final PoseStack ms, final MultiBufferSource buffer, final int light, final int overlay) {
        final SuperByteBuffer shaft = CachedBuffers.partial(HosePartialModels.PORT_A_VAULT_SHAFT, be.getBlockState());
        final float angle = KineticBlockEntityRenderer.getAngleForBe(be, be.getBlockPos(), Direction.Axis.Y);
        KineticBlockEntityRenderer.kineticRotationTransform(shaft, be, Direction.Axis.Y, angle, light)
                .renderInto(ms, buffer.getBuffer(RenderType.solid()));
    }

}
