package edn.lakeopossmc.simulatedhoses.port_a_vault.client;

import com.mojang.blaze3d.vertex.PoseStack;
import edn.lakeopossmc.simulatedhoses.HoseBlocks;
import edn.lakeopossmc.simulatedhoses.HoseItems;
import edn.lakeopossmc.simulatedhoses.SimulatedHosesMod;
import edn.lakeopossmc.simulatedhoses.port_a_vault.PortAVaultBlock;
import edn.lakeopossmc.simulatedhoses.port_a_vault.PortAVaultItem;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultDye;
import edn.lakeopossmc.simulatedhoses.port_a_vault.WornVaults;
import edn.lakeopossmc.simulatedhoses.HoseDataComponents;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultLogisticsUpgradeItem;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultUpgrades;
import net.createmod.catnip.animation.AnimationTickHolder;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

import java.util.EnumMap;
import java.util.Map;
import edn.lakeopossmc.simulatedhoses.client.HosePartialModels;

// --- WORN PORT-A-VAULT --- //
public class PortAVaultLayer<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {

    public static final ModelLayerLocation STRAPS_LAYER = new ModelLayerLocation(SimulatedHosesMod.asResource("port_a_vault"), "straps");
    private static final ResourceLocation TEXTURE = SimulatedHosesMod.asResource("textures/block/port_a_vault/port_a_vault.png");
    private static final Map<VaultDye, ResourceLocation> DYED_TEXTURES = new EnumMap<>(VaultDye.class);

    static {
        for (final VaultDye dye : VaultDye.values()) {
            DYED_TEXTURES.put(dye, dye == VaultDye.NONE ? TEXTURE
                    : SimulatedHosesMod.asResource("textures/block/port_a_vault/dyed/port_a_vault_" + dye.getSerializedName() + ".png"));
        }
    }
    private static final int STRAPS_U = 40;
    private static final int STRAPS_V = 48;
    private static final float STRAPS_INFLATION = 1.0F;
    private static final float BLOCK_DROP = 13.0F / 16.0F;

    @Nullable
    private static ModelPart straps;

    public PortAVaultLayer(final RenderLayerParent<T, M> parent) {
        super(parent);
    }

    //#region // --- REGISTERING --- //
    public static LayerDefinition createStraps() {
        final MeshDefinition mesh = new MeshDefinition();
        final PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(STRAPS_U, STRAPS_V)
                .addBox(-4.0F, 0.0F, -2.0F, 8.0F, 12.0F, 4.0F, new CubeDeformation(STRAPS_INFLATION)), PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 64);
    }

    public static void registerLayerDefinitions(final EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(STRAPS_LAYER, PortAVaultLayer::createStraps);
    }

    public static void addLayers(final EntityRenderersEvent.AddLayers event) {
        straps = event.getEntityModels().bakeLayer(STRAPS_LAYER).getChild("body");
        for (final PlayerSkin.Model skin : event.getSkins()) {
            addTo(event.getSkin(skin));
        }
        addTo(event.getRenderer(EntityType.ARMOR_STAND));
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void addTo(final EntityRenderer<?> renderer) {
        if (renderer instanceof final LivingEntityRenderer living) {
            living.addLayer(new PortAVaultLayer<>(living));
        }
    }
    //#endregion

    @Override
    public void render(final PoseStack ms, final MultiBufferSource buffer, final int light, final T entity, final float limbSwing,
                       final float limbSwingAmount, final float partialTick, final float ageInTicks, final float netHeadYaw, final float headPitch) {
        if (entity.getPose() == Pose.SLEEPING || !(this.getParentModel() instanceof final HumanoidModel<?> model)) {
            return;
        }
        final ItemStack worn = entity.getItemBySlot(EquipmentSlot.CHEST);
        if (worn.is(HoseItems.PORT_A_VAULT.get())) {
            renderVault(ms, buffer, light, entity, model, worn);
        }
    }

    // * Also used by the Curios and Accessories back slots
    public static void renderVault(final PoseStack ms, final MultiBufferSource buffer, final int light, final LivingEntity entity,
                                   final HumanoidModel<?> model, final ItemStack worn) {
        if (entity.getPose() == Pose.SLEEPING || straps == null) {
            return;
        }
        final boolean glint = worn.hasFoil();
        final VaultDye color = PortAVaultItem.color(worn);

        straps.copyFrom(model.body);
        straps.render(ms, ItemRenderer.getArmorFoilBuffer(buffer, RenderType.armorCutoutNoCull(DYED_TEXTURES.get(color)), glint),
                light, OverlayTexture.NO_OVERLAY);

        final BlockState state = HoseBlocks.PORT_A_VAULT.get().defaultBlockState().setValue(PortAVaultBlock.FACING, Direction.NORTH)
                .setValue(PortAVaultBlock.COLOR, color).setValue(PortAVaultBlock.OPEN, WornVaults.isOpen(entity.getId()))
                .setValue(PortAVaultBlock.FROG, VaultLogisticsUpgradeItem.installed(worn.getOrDefault(HoseDataComponents.VAULT_UPGRADES.get(), VaultUpgrades.EMPTY)));
        ms.pushPose();
        model.body.translateAndRotate(ms);
        ms.translate(0.5F, BLOCK_DROP, 0.0F);
        ms.scale(-1.0F, -1.0F, 1.0F);
        CachedBuffers.block(state)
                .disableDiffuse()
                .light(light)
                .renderInto(ms, ItemRenderer.getFoilBuffer(buffer, Sheets.cutoutBlockSheet(), false, glint));
        CachedBuffers.partial(HosePartialModels.PORT_A_VAULT_SHAFT, state)
                .disableDiffuse()
                .light(light)
                .renderInto(ms, ItemRenderer.getFoilBuffer(buffer, Sheets.cutoutBlockSheet(), false, glint));
        if (state.getValue(PortAVaultBlock.FROG)) {
            renderFrog(ms, buffer, light, entity, state, glint);
        }
        ms.popPose();
    }

    private static void renderFrog(final PoseStack ms, final MultiBufferSource buffer, final int light, final LivingEntity entity,
                                   final BlockState state, final boolean glint) {
        final VaultFrogClient.Spit spit = VaultFrogClient.spitting(entity.getId());
        Vec3 target = null;
        float progress = -1;
        float face = 0;
        boolean catching = false;
        ItemStack box = ItemStack.EMPTY;
        if (spit != null) {
            final Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
            target = VaultFrogRendering.wornLocal(ms, spit.target(), camera);
            progress = spit.progress(entity.level().getGameTime(), AnimationTickHolder.getPartialTicks());
            box = spit.box(progress);
            catching = spit.catching();
            face = Mth.clamp(Math.min(progress, 1 - progress) * 5, 0, 1);
        }
        VaultFrogRendering.render(ms, buffer, () -> ItemRenderer.getFoilBuffer(buffer, Sheets.cutoutBlockSheet(), false, glint), state, light,
                OverlayTexture.NO_OVERLAY, target, progress, box,
                VaultFrogClient.open(entity.getId(), AnimationTickHolder.getPartialTicks()), face, catching, true);
        VaultFrogClient.noteHead(entity.getId(), VaultFrogRendering.headTop(ms, Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()),
                entity.level().getGameTime());
    }
}
