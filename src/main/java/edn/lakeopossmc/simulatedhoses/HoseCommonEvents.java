package edn.lakeopossmc.simulatedhoses;

import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import edn.lakeopossmc.simulatedhoses.auger.FlexibleAugers;
import edn.lakeopossmc.simulatedhoses.blocks.PortPairing;
import edn.lakeopossmc.simulatedhoses.blocks.ConnectorDocking;
import edn.lakeopossmc.simulatedhoses.blocks.FluidQuickConnectBlockEntity;
import edn.lakeopossmc.simulatedhoses.blocks.MagneticAugerConnectorBlockEntity;
import edn.lakeopossmc.simulatedhoses.blocks.MagneticHoseConnectorBlockEntity;
import edn.lakeopossmc.simulatedhoses.hose.HoseGrabHandler;
import edn.lakeopossmc.simulatedhoses.clamp.HoseClamps;
import edn.lakeopossmc.simulatedhoses.hose.LineGrabHandler;
import edn.lakeopossmc.simulatedhoses.hose.NozzleJet;
import edn.lakeopossmc.simulatedhoses.backtank.FluidBacktankItem;
import edn.lakeopossmc.simulatedhoses.items.SuperSoakerItem;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.fluids.capability.wrappers.FluidBucketWrapper;

// --- COMMON EVENT HOOKS --- //
public final class HoseCommonEvents {

    public static void registerCapabilities(final RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, HoseBlockEntities.HOSE_CONNECTOR.get(),
                (be, side) -> side == null || side == be.getPortDirection() ? be.getPortHandler() : null);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, HoseBlockEntities.MAGNETIC_HOSE_CONNECTOR.get(),
                (be, side) -> side == null || side == be.getPortDirection() ? be.getPortHandler() : null);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, HoseBlockEntities.HOSE_WINCH.get(),
                (be, side) -> side == null || side == be.getPortDirection() ? be.getPortHandler() : null);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, HoseBlockEntities.FLUID_QUICK_CONNECT.get(),
                (be, side) -> side == null || side == be.getPortDirection() ? be.getPortHandler() : null);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, HoseBlockEntities.FLEXIBLE_AUGER_PORT.get(),
                (be, side) -> be.getSideHandler(side));
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, HoseBlockEntities.FLEXIBLE_AUGER_REAR_PORT.get(),
                (be, side) -> be.getSideHandler(side));
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, HoseBlockEntities.FUNNEL_ATTACHMENT.get(),
                (be, side) -> be.getHandler(side));
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, HoseBlockEntities.PORT_A_VAULT.get(),
                (be, side) -> be.itemHandler());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, HoseBlockEntities.PRESSURE_NOZZLE.get(),
                (be, side) -> be.getIntake(side));
        event.registerItem(Capabilities.FluidHandler.ITEM, (stack, context) -> new FluidBucketWrapper(stack),
                HoseItems.PLANT_FOOD_BUCKET.get());
        event.registerItem(Capabilities.FluidHandler.ITEM, (stack, context) -> SuperSoakerItem.tank(stack),
                HoseItems.SUPER_SOAKER.get());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, HoseBlockEntities.FLUID_BACKTANK.get(),
                (be, side) -> be.getFluidHandler(side));
        event.registerItem(Capabilities.FluidHandler.ITEM, (stack, context) -> FluidBacktankItem.tanks(stack),
                HoseItems.COPPER_FLUID_BACKTANK.get(), HoseItems.NETHERITE_FLUID_BACKTANK.get(), HoseItems.NETHERITE_DUAL_FLUID_BACKTANK.get());
    }

    // * Drops dead magnet pairs and checks live ones for coupling
    public static void onLevelTick(final LevelTickEvent.Post event) {
        NozzleJet.tickFlights(event.getLevel());
        if (event.getLevel() instanceof final ServerLevel level) {
            MagneticHoseConnectorBlockEntity.MAGNETS.tick(level);
            MagneticAugerConnectorBlockEntity.MAGNETS.tick(level);
        }
    }

    // * Magnet forces and flexible auger damping are applied every physics substep
    public static void onPhysicsTick(final SubLevelPhysicsSystem physicsSystem, final double timeStep) {
        MagneticHoseConnectorBlockEntity.MAGNETS.physicsTick(timeStep, physicsSystem.getLevel());
        MagneticAugerConnectorBlockEntity.MAGNETS.physicsTick(timeStep, physicsSystem.getLevel());
        MagneticAugerConnectorBlockEntity.physicsTick(physicsSystem);
        HoseGrabHandler.physicsTick(physicsSystem);
        LineGrabHandler.physicsTick(physicsSystem, timeStep);
        HoseClamps.physicsTick(physicsSystem, timeStep);
        FluidQuickConnectBlockEntity.physicsTick(physicsSystem);
        ConnectorDocking.physicsTick(physicsSystem);
        PortPairing.physicsTick(physicsSystem);
        FlexibleAugers.onPhysicsTick(physicsSystem, timeStep);
    }

    private HoseCommonEvents() {
    }
}
