package edn.lakeopossmc.simulatedhoses.client;

import dev.simulated_team.simulated.index.SimClickInteractions;
import edn.lakeopossmc.simulatedhoses.HoseBlockEntities;
import edn.lakeopossmc.simulatedhoses.HoseEntityTypes;
import edn.lakeopossmc.simulatedhoses.HoseMenuTypes;
import edn.lakeopossmc.simulatedhoses.HoseItems;
import edn.lakeopossmc.simulatedhoses.HoseParticles;
import edn.lakeopossmc.simulatedhoses.SimulatedHosesMod;
import edn.lakeopossmc.simulatedhoses.clamp.ClampColors;
import net.minecraft.client.renderer.item.ItemProperties;
import edn.lakeopossmc.simulatedhoses.port_a_vault.PortAVaultItem;
import edn.lakeopossmc.simulatedhoses.HoseDataComponents;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultLogistics;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultLogisticsUpgradeItem;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultUpgrades;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultTooltip;
import edn.lakeopossmc.simulatedhoses.port_a_vault.WornVaultSlots;
import edn.lakeopossmc.simulatedhoses.port_a_vault.WornVaults;
import edn.lakeopossmc.simulatedhoses.compat.accessories.AccessoriesVaultRenderer;
import edn.lakeopossmc.simulatedhoses.compat.curios.CuriosVaultRenderer;
import net.minecraft.world.item.Item;
import edn.lakeopossmc.simulatedhoses.backtank.StowedSoakers;
import edn.lakeopossmc.simulatedhoses.fluids.PlantFoodCoating;
import edn.lakeopossmc.simulatedhoses.hose.HoseCarryPose;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import edn.lakeopossmc.simulatedhoses.port_a_vault.client.ClientVaultTooltip;
import edn.lakeopossmc.simulatedhoses.port_a_vault.client.PortAVaultKeys;
import edn.lakeopossmc.simulatedhoses.port_a_vault.client.PortAVaultLayer;
import edn.lakeopossmc.simulatedhoses.port_a_vault.client.PortAVaultRenderer;
import edn.lakeopossmc.simulatedhoses.port_a_vault.client.PortAVaultScreen;
import edn.lakeopossmc.simulatedhoses.port_a_vault.client.VaultUpgradeSlotRender;
import edn.lakeopossmc.simulatedhoses.port_a_vault.client.VaultDragClient;
import edn.lakeopossmc.simulatedhoses.port_a_vault.client.VaultEquipClient;
import edn.lakeopossmc.simulatedhoses.port_a_vault.client.VaultFrogClient;
import edn.lakeopossmc.simulatedhoses.port_a_vault.client.VaultFrogRendering;
import edn.lakeopossmc.simulatedhoses.port_a_vault.client.VaultSelectClient;
import edn.lakeopossmc.simulatedhoses.port_a_vault.client.WornHatchClient;

// --- CLIENT SETUP --- //
// * Only ever touched on the client, keeps render classes off dedicated servers
public final class HoseClient {

    @Nullable
    private static HoseGrabClientHandler grab;

    public static void registerConfigScreen(final ModContainer modContainer) {
        modContainer.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }

    public static void init(final IEventBus modEventBus) {
        HosePartialModels.init();
        VaultFrogRendering.init();
        DyeFluidsClient.init(modEventBus);
        modEventBus.addListener(HoseClient::registerRenderers);
        modEventBus.addListener((RegisterMenuScreensEvent event) -> {
            event.register(HoseMenuTypes.LINK_FREQUENCY.get(), LinkFrequencyScreen::new);
            event.register(HoseMenuTypes.PORT_A_VAULT.get(), PortAVaultScreen::new);
        });
        modEventBus.addListener(PortAVaultKeys::register);
        modEventBus.addListener((RegisterClientTooltipComponentFactoriesEvent event) -> event.register(VaultTooltip.class, ClientVaultTooltip::new));
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> PortAVaultKeys.tick());
        NeoForge.EVENT_BUS.addListener(edn.lakeopossmc.simulatedhoses.port_a_vault.client.VaultUpgradeTooltips::onTooltip);
        // * The sprites registered here only serve /particle
        modEventBus.addListener((RegisterParticleProvidersEvent event) -> {
            event.registerSpriteSet(HoseParticles.FLUID_SPRAY.get(), FluidSprayParticle::provider);
            event.registerSpriteSet(HoseParticles.MAGMA_GLOB.get(), MagmaGlobParticle::provider);
            event.registerSpriteSet(HoseParticles.VISCOUS_GLOB.get(), ViscousGlobParticle::provider);
        });
        modEventBus.addListener(PlantFoodClient::registerExtensions);
        modEventBus.addListener(PlantFoodCoatLayer::addLayers);
        modEventBus.addListener(PlantFoodVisionOverlay::register);
        modEventBus.addListener(SuperSoakerClient::registerExtensions);
        modEventBus.addListener(FluidBacktankRendering::registerExtensions);
        modEventBus.addListener(BacktankHoseRenderer::addLayers);
        modEventBus.addListener((final EntityRenderersEvent.RegisterLayerDefinitions event) -> PortAVaultLayer.registerLayerDefinitions(event));
        modEventBus.addListener((final EntityRenderersEvent.AddLayers event) -> PortAVaultLayer.addLayers(event));
        modEventBus.addListener((RegisterClientReloadListenersEvent event) -> event.registerReloadListener(
                (ResourceManagerReloadListener) manager -> {
                    PlantFoodVisionFilter.invalidate();
                    PlantFoodGlaze.invalidate();
                    FluidSprayColors.invalidate();
                }));
        // * Every fluid's spray, from assets/<namespace>/hose_sprays/*.json in resource packs
        modEventBus.addListener((RegisterClientReloadListenersEvent event) -> event.registerReloadListener(SprayEffects.INSTANCE));
        NeoForge.EVENT_BUS.addListener((TagsUpdatedEvent event) -> SprayEffects.clearCache());
        // * Hold use with an empty hand to carry a connector
        modEventBus.addListener((FMLClientSetupEvent event) -> event.enqueueWork(() -> {
            PlantFoodClient.setRenderLayers();
            ItemProperties.register(HoseItems.PORT_A_VAULT.get(), SimulatedHosesMod.asResource("color"),
                    (stack, level, entity, seed) -> PortAVaultItem.color(stack).ordinal() / 100.0F);
            ItemProperties.register(HoseItems.PORT_A_VAULT.get(), SimulatedHosesMod.asResource("frog"),
                    (stack, level, entity, seed) -> VaultLogisticsUpgradeItem.installed(
                            stack.getOrDefault(HoseDataComponents.VAULT_UPGRADES.get(), VaultUpgrades.EMPTY)) ? 1.0F : 0.0F);
            for (final Item upgrade : List.of(HoseItems.PORT_A_VAULT_CRAFTING_UPGRADE.get(), HoseItems.PORT_A_VAULT_CUTTING_UPGRADE.get(),
                    HoseItems.PORT_A_VAULT_COMPACTING_UPGRADE.get(), HoseItems.PORT_A_VAULT_PROCESSING_UPGRADE.get(),
                    HoseItems.PORT_A_VAULT_SMITHING_UPGRADE.get(), HoseItems.PORT_A_VAULT_LOGISTICS_UPGRADE.get())) {
                ItemProperties.register(upgrade, SimulatedHosesMod.asResource("active"),
                        (stack, level, entity, seed) -> VaultUpgradeSlotRender.active() ? 1.0F : 0.0F);
            }
            for (final Item clamp : List.of(HoseItems.CLAMP.get(), HoseItems.LARGE_CLAMP.get())) {
                ItemProperties.register(clamp, SimulatedHosesMod.asResource("color"), (stack, level, entity, seed) -> ClampColors.modelIndex(ClampColors.of(stack)));
            }
            DyeFluidsClient.setRenderLayers();
            grab = new HoseGrabClientHandler();
            SimClickInteractions.register(grab);
            // * Or anywhere along a hose or flexible auger
            SimClickInteractions.register(new LineGrabClientHandler());
            if (WornVaultSlots.CURIOS) {
                CuriosVaultRenderer.register();
            }
            if (WornVaultSlots.ACCESSORIES) {
                AccessoriesVaultRenderer.register();
            }
        }));
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> HoseCouplerClientHandler.tick());
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> ClampStrain.tick());
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Pre event) -> SelfAssemblyKeyClient.tick());
        NeoForge.EVENT_BUS.addListener(ClampPlacementClient::onInteract);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, ClampPlacementClient::tick);
        NeoForge.EVENT_BUS.addListener(ClampPlacementClient::onTurn);
        NeoForge.EVENT_BUS.addListener(ClampPlacementClient::onFrame);
        NeoForge.EVENT_BUS.addListener(ClampPlacementClient::render);
        NeoForge.EVENT_BUS.addListener(LineAimMarker::render);
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> PlantFoodCoating.clientTick());
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> PlantFoodDrips.tick());
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> SuperSoakerClient.tick());
        SuperSoakerClient.RENDER_HANDLER.registerListeners(NeoForge.EVENT_BUS);
        NeoForge.EVENT_BUS.addListener(PlantFoodLateBuffers::onRenderStage);
        NeoForge.EVENT_BUS.addListener(FlexibleAugerRenderer::onRenderStage);
        NeoForge.EVENT_BUS.addListener(LargeClampRenderer::onRenderStage);
        NeoForge.EVENT_BUS.addListener(FlexibleAugerRenderer::tick);
        NeoForge.EVENT_BUS.addListener(BacktankHoseRenderer::onFrame);
        NeoForge.EVENT_BUS.addListener(SuperSoakerClient::onRenderStage);
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> {
            PlantFoodCoating.clientReset();
            HoseCarryPose.clientReset();
            SuperSoakerClient.clientReset();
            BacktankHoseRenderer.clientReset();
            StowedSoakers.clientReset();
            FlexibleAugerRenderer.clientReset();
            LineGrabClientHandler.clientReset();
            ClampRenderer.clientReset();
            LargeClampRenderer.clientReset();
            ClampStrain.clientReset();
            SelfAssemblyKeyClient.reset();
            WornVaults.clientReset();
            VaultFrogClient.clientReset();
        });
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> VaultFrogClient.tick());
        NeoForge.EVENT_BUS.addListener(HoseClient::onClickInput);
        NeoForge.EVENT_BUS.addListener(WornHatchClient::onClick);
        NeoForge.EVENT_BUS.addListener(VaultSelectClient::onScroll);
        NeoForge.EVENT_BUS.addListener(VaultSelectClient::onRender);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, VaultDragClient::onPress);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, VaultDragClient::onDrag);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, VaultDragClient::onRelease);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, VaultEquipClient::onClick);
        FlexibleAugerClientHandler.register(modEventBus);
        NeoForge.EVENT_BUS.addListener(BacktankFeedClient::onScroll);
        NeoForge.EVENT_BUS.addListener(BacktankFeedClient::onScreenScroll);
        NeoForge.EVENT_BUS.addListener((RenderHandEvent event) -> NozzleArmRenderer.render(event, grab != null && grab.isCarryingNozzle(),
                grab != null ? grab.getNozzleHeldTicks(event.getPartialTick()) : 0.0F));
    }

    // * No mining or punching while attack is working a carried nozzle
    private static void onClickInput(final InputEvent.InteractionKeyMappingTriggered event) {
        if (event.isAttack() && grab != null && grab.suppressesAttack()) {
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }

    private static void registerRenderers(final EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(HoseEntityTypes.TOSSED_ITEM.get(), TossedItemRenderer::new);
        event.registerBlockEntityRenderer(HoseBlockEntities.HOSE_CONNECTOR.get(), HoseConnectorRenderer::new);
        event.registerBlockEntityRenderer(HoseBlockEntities.MAGNETIC_HOSE_CONNECTOR.get(), HoseConnectorRenderer::new);
        event.registerBlockEntityRenderer(HoseBlockEntities.HOSE_WINCH.get(), HoseWinchRenderer::new);
        event.registerBlockEntityRenderer(HoseBlockEntities.FLUID_QUICK_CONNECT.get(), FluidQuickConnectRenderer::new);
        event.registerBlockEntityRenderer(HoseBlockEntities.FLEXIBLE_AUGER_PORT.get(), FlexibleAugerPortRenderer::new);
        event.registerBlockEntityRenderer(HoseBlockEntities.FLEXIBLE_AUGER_REAR_PORT.get(), FlexibleAugerPortRenderer::new);
        event.registerBlockEntityRenderer(HoseBlockEntities.FLEXIBLE_AUGER_CONNECTOR.get(), FlexibleAugerConnectorRenderer::new);
        event.registerBlockEntityRenderer(HoseBlockEntities.MAGNETIC_AUGER_CONNECTOR.get(), FlexibleAugerConnectorRenderer::new);
        event.registerBlockEntityRenderer(HoseBlockEntities.FUNNEL_ATTACHMENT.get(), FunnelAttachmentRenderer::new);
        event.registerBlockEntityRenderer(HoseBlockEntities.PRESSURE_NOZZLE.get(), PressureNozzleRenderer::new);
        event.registerBlockEntityRenderer(HoseBlockEntities.PORT_A_VAULT.get(), PortAVaultRenderer::new);
        event.registerBlockEntityRenderer(HoseBlockEntities.FLUID_BACKTANK.get(), backtankRenderer());
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static <T extends BlockEntity> BlockEntityRendererProvider<T> backtankRenderer() {
        return context -> (BlockEntityRenderer) new FluidBacktankRendering.BlockRenderer(context);
    }

    private HoseClient() {
    }
}
