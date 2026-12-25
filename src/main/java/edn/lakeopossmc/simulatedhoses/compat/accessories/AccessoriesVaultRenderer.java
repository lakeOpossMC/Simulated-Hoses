package edn.lakeopossmc.simulatedhoses.compat.accessories;

import com.mojang.blaze3d.vertex.PoseStack;
import edn.lakeopossmc.simulatedhoses.HoseItems;
import edn.lakeopossmc.simulatedhoses.port_a_vault.client.PortAVaultLayer;
import io.wispforest.accessories.api.client.AccessoriesRendererRegistry;
import io.wispforest.accessories.api.client.AccessoryRenderer;
import io.wispforest.accessories.api.slot.SlotReference;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

// --- DRAWS VAULTS WORN IN AN ACCESSORIES SLOT --- //
public final class AccessoriesVaultRenderer implements AccessoryRenderer {

    public static void register() {
        AccessoriesRendererRegistry.registerRenderer(HoseItems.PORT_A_VAULT.get(), AccessoriesVaultRenderer::new);
    }

    @Override
    public <M extends LivingEntity> void render(final ItemStack stack, final SlotReference reference, final PoseStack ms, final EntityModel<M> model,
                                                final MultiBufferSource buffer, final int light, final float limbSwing, final float limbSwingAmount,
                                                final float partialTicks, final float ageInTicks, final float netHeadYaw, final float headPitch) {
        if (model instanceof final HumanoidModel<?> humanoid) {
            PortAVaultLayer.renderVault(ms, buffer, light, reference.entity(), humanoid, stack);
        }
    }
}
