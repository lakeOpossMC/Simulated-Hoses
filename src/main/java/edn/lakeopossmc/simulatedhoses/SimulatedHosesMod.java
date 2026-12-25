package edn.lakeopossmc.simulatedhoses;

import com.mojang.logging.LogUtils;
import com.simibubi.create.api.stress.BlockStressValues;
import com.simibubi.create.foundation.item.KineticStats;
import com.simibubi.create.foundation.item.TooltipModifier;
import dev.ryanhcode.sable.platform.SableEventPlatform;
import edn.lakeopossmc.simulatedhoses.port_a_vault.PortAVaultItem;
import edn.lakeopossmc.simulatedhoses.port_a_vault.PortAVaultPackets;
import edn.lakeopossmc.simulatedhoses.port_a_vault.WornVaultSlots;
import edn.lakeopossmc.simulatedhoses.port_a_vault.WornVaults;
import edn.lakeopossmc.simulatedhoses.auger.AugerStress;
import edn.lakeopossmc.simulatedhoses.auger.FlexibleAugerBreakPacket;
import edn.lakeopossmc.simulatedhoses.auger.FlexibleAugerPacket;
import edn.lakeopossmc.simulatedhoses.auger.FlexibleAugers;
import edn.lakeopossmc.simulatedhoses.backtank.BacktankFeed;
import edn.lakeopossmc.simulatedhoses.backtank.FluidBacktanks;
import edn.lakeopossmc.simulatedhoses.backtank.StowedSoakers;
import edn.lakeopossmc.simulatedhoses.blocks.ConnectorMagnetizing;
import edn.lakeopossmc.simulatedhoses.blocks.HoseConnectorBlock;
import edn.lakeopossmc.simulatedhoses.blocks.HoseWinchBlock;
import edn.lakeopossmc.simulatedhoses.blocks.FunnelAttachmentBlock;
import edn.lakeopossmc.simulatedhoses.blocks.PressureNozzleBlock;
import edn.lakeopossmc.simulatedhoses.client.HoseClient;
import edn.lakeopossmc.simulatedhoses.compat.HoseDyeing;
import edn.lakeopossmc.simulatedhoses.fluids.DyeFluids;
import edn.lakeopossmc.simulatedhoses.fluids.Dyeing;
import edn.lakeopossmc.simulatedhoses.fluids.GoopedEffect;
import edn.lakeopossmc.simulatedhoses.fluids.PaintColors;
import edn.lakeopossmc.simulatedhoses.fluids.PlantFoodCoating;
import edn.lakeopossmc.simulatedhoses.fluids.PlantFoodSounds;
import edn.lakeopossmc.simulatedhoses.hose.HoseCarryPose;
import edn.lakeopossmc.simulatedhoses.hose.HoseGrabHandler;
import edn.lakeopossmc.simulatedhoses.hose.HoseGrabPacket;
import edn.lakeopossmc.simulatedhoses.hose.LineGrabHandler;
import edn.lakeopossmc.simulatedhoses.hose.LineGrabPacket;
import edn.lakeopossmc.simulatedhoses.hose.LineTurnPacket;
import edn.lakeopossmc.simulatedhoses.blocks.ConnectorSelfAssembly;
import edn.lakeopossmc.simulatedhoses.blocks.SelfAssemblyKeyPacket;
import edn.lakeopossmc.simulatedhoses.clamp.ClampSupports;
import edn.lakeopossmc.simulatedhoses.clamp.ClampPlacePacket;
import edn.lakeopossmc.simulatedhoses.clamp.ClampStrainPacket;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.slf4j.Logger;

// --- MOD ENTRY POINT --- //
@Mod(SimulatedHosesMod.MOD_ID)
public class SimulatedHosesMod {
    public static final String MOD_ID = "simulatedhoses";
    public static final Logger LOGGER = LogUtils.getLogger();
    private static final double WINCH_STRESS_IMPACT = 4.0;
    private static final double BACKTANK_STRESS_IMPACT = 4.0;

    //#region // --- CONSTRUCTOR SETUP --- //
    public SimulatedHosesMod(final IEventBus modEventBus, final ModContainer modContainer, final Dist dist) {
        modContainer.registerConfig(ModConfig.Type.COMMON, HoseConfig.SPEC);
        HoseBlocks.register(modEventBus);
        HoseBlockEntities.register(modEventBus);
        HoseItems.register(modEventBus);
        HoseMenuTypes.register(modEventBus);
        HoseEntityTypes.register(modEventBus);
        HoseSoundEvents.register(modEventBus);
        HoseFluids.register(modEventBus);
        HoseEffects.register(modEventBus);
        HoseDataComponents.register(modEventBus);
        HoseRecipes.register(modEventBus);
        HoseParticles.register(modEventBus);
        DyeFluids.register(modEventBus);

        modEventBus.addListener(this::commonSetup);
        modEventBus.addListener(HoseCommonEvents::registerCapabilities);
        modEventBus.addListener(HoseGrabPacket::register);
        modEventBus.addListener(LineGrabPacket::register);
        modEventBus.addListener(LineTurnPacket::register);
        modEventBus.addListener(SelfAssemblyKeyPacket::register);
        modEventBus.addListener(ClampPlacePacket::register);
        modEventBus.addListener(ClampStrainPacket::register);
        modEventBus.addListener(PlantFoodCoating::registerPacket);
        modEventBus.addListener(HoseCarryPose::registerPacket);
        modEventBus.addListener(StowedSoakers::registerPacket);
        modEventBus.addListener(BacktankFeed::registerPacket);
        modEventBus.addListener(FlexibleAugerPacket::register);
        modEventBus.addListener(FlexibleAugerBreakPacket::register);
        modEventBus.addListener(PortAVaultPackets::register);
        modEventBus.addListener(FluidBacktanks::fillCreativeBacktanks);
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> HoseGrabHandler.serverTick());
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> LineGrabHandler.serverTick());
        NeoForge.EVENT_BUS.addListener(HoseFeedback::onServerTick);

        NeoForge.EVENT_BUS.addListener(HoseCommonEvents::onLevelTick);
        NeoForge.EVENT_BUS.addListener(FlexibleAugers::onLevelTick);
        NeoForge.EVENT_BUS.addListener(PlantFoodSounds::onEntityTick);
        NeoForge.EVENT_BUS.addListener(PlantFoodCoating::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(PlantFoodCoating::onEntityTick);
        NeoForge.EVENT_BUS.addListener(Dyeing::onEntityTick);
        NeoForge.EVENT_BUS.addListener(PaintColors::onTagsUpdated);
        NeoForge.EVENT_BUS.addListener(GoopedEffect::noFloatingParticles);
        NeoForge.EVENT_BUS.addListener(PlantFoodCoating::onStartTracking);
        NeoForge.EVENT_BUS.addListener(HoseCarryPose::onLogin);
        NeoForge.EVENT_BUS.addListener(FluidBacktanks::onRightClickBlock);
        NeoForge.EVENT_BUS.addListener(WornVaults::tick);
        NeoForge.EVENT_BUS.addListener(WornVaults::onStartTracking);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.living.LivingDeathEvent event) -> {
            if (event.getEntity() instanceof final net.minecraft.server.level.ServerPlayer player) {
                edn.lakeopossmc.simulatedhoses.port_a_vault.VaultLogistics.interrupt(player);
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent event) -> {
            if (event.getEntity() instanceof final net.minecraft.server.level.ServerPlayer player) {
                edn.lakeopossmc.simulatedhoses.port_a_vault.VaultLogistics.interrupt(player);
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> {
            if (event.getEntity() instanceof final net.minecraft.server.level.ServerPlayer player) {
                edn.lakeopossmc.simulatedhoses.port_a_vault.VaultLogistics.logout(player);
            }
        });
        NeoForge.EVENT_BUS.addListener(PortAVaultItem::onEquipmentChange);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, ConnectorMagnetizing::onRightClickBlock);
        NeoForge.EVENT_BUS.addListener(FluidBacktanks::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(StowedSoakers::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(StowedSoakers::onStartTracking);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerRespawnEvent event) -> StowedSoakers.forget(event));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent event) -> StowedSoakers.forget(event));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> StowedSoakers.forget(event));
        NeoForge.EVENT_BUS.addListener(ConnectorSelfAssembly::forget);
        SableEventPlatform.INSTANCE.onPhysicsTick(HoseCommonEvents::onPhysicsTick);
        SableEventPlatform.INSTANCE.onSubLevelContainerReady(ClampSupports::register);

        if (dist.isClient()) {
            HoseClient.init(modEventBus);
            HoseClient.registerConfigScreen(modContainer);
        }
        HoseDyeing.init(modEventBus, dist);
    }
    //#endregion

    private void commonSetup(final FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            HoseConnectorBlock.registerAttachedCheck();
            HoseWinchBlock.registerAttachedCheck();
            PressureNozzleBlock.registerAttachedCheck();
            FunnelAttachmentBlock.registerAttachedCheck();
            BlockStressValues.IMPACTS.register(HoseBlocks.HOSE_WINCH.get(), () -> WINCH_STRESS_IMPACT);
            BlockStressValues.IMPACTS.register(HoseBlocks.FLEXIBLE_AUGER_PORT.get(), AugerStress::augerShaft);
            BlockStressValues.IMPACTS.register(HoseBlocks.FLEXIBLE_AUGER_REAR_PORT.get(), AugerStress::augerShaft);
            BlockStressValues.IMPACTS.register(HoseBlocks.COPPER_FLUID_BACKTANK.get(), () -> BACKTANK_STRESS_IMPACT);
            BlockStressValues.IMPACTS.register(HoseBlocks.NETHERITE_FLUID_BACKTANK.get(), () -> BACKTANK_STRESS_IMPACT);
            BlockStressValues.IMPACTS.register(HoseBlocks.NETHERITE_DUAL_FLUID_BACKTANK.get(), () -> BACKTANK_STRESS_IMPACT);
            TooltipModifier.REGISTRY.register(HoseItems.HOSE_WINCH.get(), TooltipModifier.mapNull(KineticStats.create(HoseItems.HOSE_WINCH.get())));
            TooltipModifier.REGISTRY.register(HoseItems.FLEXIBLE_AUGER_PORT.get(), TooltipModifier.mapNull(KineticStats.create(HoseItems.FLEXIBLE_AUGER_PORT.get())));
            TooltipModifier.REGISTRY.register(HoseItems.FLEXIBLE_AUGER_REAR_PORT.get(), TooltipModifier.mapNull(KineticStats.create(HoseItems.FLEXIBLE_AUGER_REAR_PORT.get())));
            HoseSimulatedTab.register();
            WornVaultSlots.register();
        });
    }

    public static ResourceLocation asResource(final String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
