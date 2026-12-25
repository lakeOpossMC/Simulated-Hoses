package edn.lakeopossmc.simulatedhoses.compat.curios;

import com.mojang.blaze3d.vertex.PoseStack;
import edn.lakeopossmc.simulatedhoses.HoseItems;
import edn.lakeopossmc.simulatedhoses.port_a_vault.client.PortAVaultLayer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.client.CuriosRendererRegistry;
import top.theillusivec4.curios.api.client.ICurioRenderer;

// --- VAULT WORN IN A CURIOS SLOT --- //
public final class CuriosVaultRenderer implements ICurioRenderer {

    public static void register() {
        CuriosRendererRegistry.register(HoseItems.PORT_A_VAULT.get(), CuriosVaultRenderer::new);
    }

    @Override
    public <T extends LivingEntity, M extends EntityModel<T>> void render(final ItemStack stack, final SlotContext slotContext, final PoseStack ms,
                                                                         final RenderLayerParent<T, M> parent, final MultiBufferSource buffer, final int light,
                                                                         final float limbSwing, final float limbSwingAmount, final float partialTicks,
                                                                         final float ageInTicks, final float netHeadYaw, final float headPitch) {
        if (parent.getModel() instanceof final HumanoidModel<?> model) {
            PortAVaultLayer.renderVault(ms, buffer, light, slotContext.entity(), model, stack);
        }
    }
}
