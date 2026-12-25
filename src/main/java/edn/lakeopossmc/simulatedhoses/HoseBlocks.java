package edn.lakeopossmc.simulatedhoses;

import com.simibubi.create.AllBlocks;
import edn.lakeopossmc.simulatedhoses.backtank.FluidBacktankBlock;
import edn.lakeopossmc.simulatedhoses.blocks.FlexibleAugerConnectorBlock;
import edn.lakeopossmc.simulatedhoses.blocks.FlexibleAugerPortBlock;
import edn.lakeopossmc.simulatedhoses.blocks.FlexibleAugerRearPortBlock;
import edn.lakeopossmc.simulatedhoses.blocks.FunnelAttachmentBlock;
import edn.lakeopossmc.simulatedhoses.blocks.MagneticAugerConnectorBlock;
import edn.lakeopossmc.simulatedhoses.blocks.FluidQuickConnectBlock;
import edn.lakeopossmc.simulatedhoses.blocks.HoseConnectorBlock;
import edn.lakeopossmc.simulatedhoses.blocks.HoseWinchBlock;
import edn.lakeopossmc.simulatedhoses.blocks.MagneticHoseConnectorBlock;
import edn.lakeopossmc.simulatedhoses.blocks.PressureNozzleBlock;
import edn.lakeopossmc.simulatedhoses.fluids.PlantFoodBlock;
import edn.lakeopossmc.simulatedhoses.port_a_vault.PortAVaultBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

// --- REGISTERS ALL BLOCKS --- //
public final class HoseBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(SimulatedHosesMod.MOD_ID);

    public static final DeferredBlock<HoseConnectorBlock> HOSE_CONNECTOR = BLOCKS.register(
            "hose_connector",
            () -> new HoseConnectorBlock(connectorProperties())
    );

    public static final DeferredBlock<MagneticHoseConnectorBlock> MAGNETIC_HOSE_CONNECTOR = BLOCKS.register(
            "magnetic_hose_connector",
            () -> new MagneticHoseConnectorBlock(connectorProperties())
    );

    public static final DeferredBlock<HoseWinchBlock> HOSE_WINCH = BLOCKS.register(
            "hose_winch",
            () -> new HoseWinchBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_ORANGE)
                    .sound(SoundType.COPPER)
                    .strength(2.5F, 6.0F)
                    .noOcclusion())
    );

    public static final DeferredBlock<FluidQuickConnectBlock> FLUID_QUICK_CONNECT = BLOCKS.register(
            "fluid_quick_connect",
            () -> new FluidQuickConnectBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_ORANGE)
                    .sound(SoundType.COPPER)
                    .strength(2.0F, 6.0F)
                    .noOcclusion()
                    .forceSolidOn())
    );

    public static final DeferredBlock<FlexibleAugerConnectorBlock> FLEXIBLE_AUGER_CONNECTOR = BLOCKS.register(
            "flexible_auger_connector",
            () -> new FlexibleAugerConnectorBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.STONE)
                    .sound(SoundType.NETHERITE_BLOCK)
                    .strength(2.0F, 6.0F)
                    .noOcclusion()
                    .forceSolidOn())
    );

    public static final DeferredBlock<MagneticAugerConnectorBlock> MAGNETIC_AUGER_CONNECTOR = BLOCKS.register(
            "magnetic_auger_connector",
            () -> new MagneticAugerConnectorBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.STONE)
                    .sound(SoundType.NETHERITE_BLOCK)
                    .strength(2.0F, 6.0F)
                    .noOcclusion()
                    .forceSolidOn())
    );

    public static final DeferredBlock<FunnelAttachmentBlock> ANDESITE_FUNNEL_ATTACHMENT = BLOCKS.register(
            "andesite_funnel_attachment",
            () -> new FunnelAttachmentBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.ANDESITE).strength(1.25F).noOcclusion(), false)
    );

    public static final DeferredBlock<FunnelAttachmentBlock> BRASS_FUNNEL_ATTACHMENT = BLOCKS.register(
            "brass_funnel_attachment",
            () -> new FunnelAttachmentBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.ANDESITE).strength(1.25F).noOcclusion(), true)
    );

    public static final DeferredBlock<FlexibleAugerPortBlock> FLEXIBLE_AUGER_PORT = BLOCKS.register(
            "flexible_auger_port",
            () -> new FlexibleAugerPortBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.STONE)
                    .sound(SoundType.NETHERITE_BLOCK)
                    .strength(2.0F, 6.0F)
                    .noOcclusion()
                    .forceSolidOn())
    );

    // * Made by putting a flexible auger port in a crafting grid
    public static final DeferredBlock<FlexibleAugerRearPortBlock> FLEXIBLE_AUGER_REAR_PORT = BLOCKS.register(
            "flexible_auger_rear_port",
            () -> new FlexibleAugerRearPortBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.STONE)
                    .sound(SoundType.NETHERITE_BLOCK)
                    .strength(2.0F, 6.0F)
                    .noOcclusion()
                    .forceSolidOn())
    );

    public static final DeferredBlock<PressureNozzleBlock> PRESSURE_NOZZLE = BLOCKS.register(
            "pressure_nozzle",
            () -> new PressureNozzleBlock(connectorProperties())
    );

    public static final DeferredBlock<FluidBacktankBlock> COPPER_FLUID_BACKTANK = BLOCKS.register(
            "copper_fluid_backtank",
            () -> new FluidBacktankBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.COPPER_BLOCK), 1, AllBlocks.COPPER_BACKTANK)
    );

    public static final DeferredBlock<FluidBacktankBlock> NETHERITE_FLUID_BACKTANK = BLOCKS.register(
            "netherite_fluid_backtank",
            () -> new FluidBacktankBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.NETHERITE_BLOCK), 1, AllBlocks.NETHERITE_BACKTANK)
    );

    public static final DeferredBlock<FluidBacktankBlock> NETHERITE_DUAL_FLUID_BACKTANK = BLOCKS.register(
            "netherite_dual_fluid_backtank",
            () -> new FluidBacktankBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.NETHERITE_BLOCK), 2, AllBlocks.NETHERITE_BACKTANK)
    );

    public static final DeferredBlock<PortAVaultBlock> PORT_A_VAULT = BLOCKS.register(
            "port_a_vault",
            () -> new PortAVaultBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .sound(SoundType.NETHERITE_BLOCK)
                    .strength(3.0F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .noOcclusion())
    );

    public static final DeferredBlock<PlantFoodBlock> PLANT_FOOD = BLOCKS.register(
            "plant_food",
            () -> new PlantFoodBlock(HoseFluids.PLANT_FOOD.get(), BlockBehaviour.Properties.of()
                    .mapColor(MapColor.PLANT)
                    .replaceable()
                    .noCollission()
                    .strength(100.0F)
                    .pushReaction(PushReaction.DESTROY)
                    .noLootTable()
                    .liquid()
                    .sound(SoundType.EMPTY))
    );

    private static BlockBehaviour.Properties connectorProperties() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_ORANGE)
                .sound(SoundType.COPPER)
                .strength(2.0F, 6.0F)
                .noOcclusion()
                .forceSolidOn();
    }

    private HoseBlocks() {
    }

    public static void register(final IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
    }
}
