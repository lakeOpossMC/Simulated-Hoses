package edn.lakeopossmc.simulatedhoses;

import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultCraftingUpgradeItem;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultCuttingUpgradeItem;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultCompactingUpgradeItem;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultProcessingUpgradeItem;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultSmithingUpgradeItem;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultLogisticsUpgradeItem;
import edn.lakeopossmc.simulatedhoses.port_a_vault.PortAVaultItem;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultContents;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultSettings;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultUpgrades;
import com.simibubi.create.content.equipment.armor.BacktankItem;
import edn.lakeopossmc.simulatedhoses.backtank.FluidBacktankItem;
import edn.lakeopossmc.simulatedhoses.clamp.ClampColors;
import edn.lakeopossmc.simulatedhoses.clamp.ClampItem;
import edn.lakeopossmc.simulatedhoses.fluids.PlantFoodBucketItem;
import edn.lakeopossmc.simulatedhoses.items.DyeablePlacingBlockItem;
import edn.lakeopossmc.simulatedhoses.items.FlexibleAugerItem;
import edn.lakeopossmc.simulatedhoses.items.HoseCouplerItem;
import edn.lakeopossmc.simulatedhoses.items.SuperSoakerItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

// --- REGISTERS ALL ITEMS --- //
public final class HoseItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(SimulatedHosesMod.MOD_ID);

    public static final DeferredItem<HoseCouplerItem> HOSE_COUPLER = ITEMS.register(
            "hose_coupler",
            () -> new HoseCouplerItem(new Item.Properties())
    );

    public static final DeferredItem<ClampItem> CLAMP = ITEMS.register(
            "clamp",
            () -> new ClampItem(new Item.Properties().component(HoseDataComponents.CLAMP_COLOR.get(), ClampColors.DEFAULT))
    );

    public static final DeferredItem<ClampItem> LARGE_CLAMP = ITEMS.register(
            "large_clamp",
            () -> new ClampItem(new Item.Properties().component(HoseDataComponents.CLAMP_COLOR.get(), ClampColors.DEFAULT))
    );

    public static final DeferredItem<FlexibleAugerItem> FLEXIBLE_AUGER = ITEMS.register(
            "flexible_auger",
            () -> new FlexibleAugerItem(new Item.Properties())
    );

    public static final DeferredItem<BlockItem> HOSE_CONNECTOR = ITEMS.<BlockItem>register("hose_connector", () -> new DyeablePlacingBlockItem(HoseBlocks.HOSE_CONNECTOR.get(), new Item.Properties()));
    public static final DeferredItem<BlockItem> MAGNETIC_HOSE_CONNECTOR = ITEMS.<BlockItem>register("magnetic_hose_connector", () -> new DyeablePlacingBlockItem(HoseBlocks.MAGNETIC_HOSE_CONNECTOR.get(), new Item.Properties()));
    public static final DeferredItem<BlockItem> HOSE_WINCH = ITEMS.<BlockItem>register("hose_winch", () -> new DyeablePlacingBlockItem(HoseBlocks.HOSE_WINCH.get(), new Item.Properties()));
    public static final DeferredItem<BlockItem> FLUID_QUICK_CONNECT = ITEMS.<BlockItem>register("fluid_quick_connect", () -> new DyeablePlacingBlockItem(HoseBlocks.FLUID_QUICK_CONNECT.get(), new Item.Properties()));
    public static final DeferredItem<BlockItem> FLEXIBLE_AUGER_CONNECTOR = ITEMS.registerSimpleBlockItem("flexible_auger_connector", HoseBlocks.FLEXIBLE_AUGER_CONNECTOR);
    public static final DeferredItem<BlockItem> MAGNETIC_AUGER_CONNECTOR = ITEMS.registerSimpleBlockItem("magnetic_auger_connector", HoseBlocks.MAGNETIC_AUGER_CONNECTOR);
    public static final DeferredItem<BlockItem> ANDESITE_FUNNEL_ATTACHMENT = ITEMS.registerSimpleBlockItem("andesite_funnel_attachment", HoseBlocks.ANDESITE_FUNNEL_ATTACHMENT);
    public static final DeferredItem<BlockItem> BRASS_FUNNEL_ATTACHMENT = ITEMS.registerSimpleBlockItem("brass_funnel_attachment", HoseBlocks.BRASS_FUNNEL_ATTACHMENT);
    public static final DeferredItem<BlockItem> FLEXIBLE_AUGER_PORT = ITEMS.registerSimpleBlockItem("flexible_auger_port", HoseBlocks.FLEXIBLE_AUGER_PORT);
    public static final DeferredItem<BlockItem> FLEXIBLE_AUGER_REAR_PORT = ITEMS.registerSimpleBlockItem("flexible_auger_rear_port", HoseBlocks.FLEXIBLE_AUGER_REAR_PORT);
    public static final DeferredItem<BlockItem> PRESSURE_NOZZLE = ITEMS.<BlockItem>register("pressure_nozzle", () -> new DyeablePlacingBlockItem(HoseBlocks.PRESSURE_NOZZLE.get(), new Item.Properties()));

    public static final DeferredItem<PortAVaultItem> PORT_A_VAULT = ITEMS.register(
            "port_a_vault",
            () -> new PortAVaultItem(HoseBlocks.PORT_A_VAULT.get(), new Item.Properties().stacksTo(1).attributes(PortAVaultItem.armor())
                    .component(HoseDataComponents.VAULT_CHARGE.get(), 0)
                    .component(HoseDataComponents.VAULT_CONTENTS.get(), VaultContents.EMPTY)
                    .component(HoseDataComponents.VAULT_LOCKED.get(), false)
                    .component(HoseDataComponents.VAULT_UPGRADES.get(), VaultUpgrades.EMPTY)
                    .component(HoseDataComponents.VAULT_CATEGORIES.get(), ItemContainerContents.EMPTY)
                    .component(HoseDataComponents.VAULT_SETTINGS.get(), VaultSettings.DEFAULT))
    );

    public static final DeferredItem<VaultCraftingUpgradeItem> PORT_A_VAULT_CRAFTING_UPGRADE = ITEMS.register("port_a_vault_crafting_upgrade",
            () -> new VaultCraftingUpgradeItem(new Item.Properties()));

    public static final DeferredItem<VaultCuttingUpgradeItem> PORT_A_VAULT_CUTTING_UPGRADE = ITEMS.register("port_a_vault_cutting_upgrade",
            () -> new VaultCuttingUpgradeItem(new Item.Properties()));

    public static final DeferredItem<VaultCompactingUpgradeItem> PORT_A_VAULT_COMPACTING_UPGRADE = ITEMS.register("port_a_vault_compacting_upgrade",
            () -> new VaultCompactingUpgradeItem(new Item.Properties()));

    public static final DeferredItem<VaultProcessingUpgradeItem> PORT_A_VAULT_PROCESSING_UPGRADE = ITEMS.register("port_a_vault_processing_upgrade",
            () -> new VaultProcessingUpgradeItem(new Item.Properties()));

    public static final DeferredItem<VaultSmithingUpgradeItem> PORT_A_VAULT_SMITHING_UPGRADE = ITEMS.register("port_a_vault_smithing_upgrade",
            () -> new VaultSmithingUpgradeItem(new Item.Properties()));

    public static final DeferredItem<VaultLogisticsUpgradeItem> PORT_A_VAULT_LOGISTICS_UPGRADE = ITEMS.register("port_a_vault_logistics_upgrade",
            () -> new VaultLogisticsUpgradeItem(new Item.Properties()));

    public static final DeferredItem<SuperSoakerItem> SUPER_SOAKER = ITEMS.register(
            "super_soaker",
            () -> new SuperSoakerItem(new Item.Properties().durability(SuperSoakerItem.DURABILITY))
    );

    public static final DeferredItem<BacktankItem.BacktankBlockItem> COPPER_FLUID_BACKTANK_PLACEABLE = ITEMS.register(
            "copper_fluid_backtank_placeable",
            () -> new BacktankItem.BacktankBlockItem(HoseBlocks.COPPER_FLUID_BACKTANK.get(), HoseItems.COPPER_FLUID_BACKTANK::get, new Item.Properties())
    );

    public static final DeferredItem<FluidBacktankItem> COPPER_FLUID_BACKTANK = ITEMS.register(
            "copper_fluid_backtank",
            () -> FluidBacktankItem.copper(new Item.Properties(), COPPER_FLUID_BACKTANK_PLACEABLE)
    );

    public static final DeferredItem<BacktankItem.BacktankBlockItem> NETHERITE_FLUID_BACKTANK_PLACEABLE = ITEMS.register(
            "netherite_fluid_backtank_placeable",
            () -> new BacktankItem.BacktankBlockItem(HoseBlocks.NETHERITE_FLUID_BACKTANK.get(), HoseItems.NETHERITE_FLUID_BACKTANK::get, new Item.Properties())
    );

    public static final DeferredItem<FluidBacktankItem> NETHERITE_FLUID_BACKTANK = ITEMS.register(
            "netherite_fluid_backtank",
            () -> FluidBacktankItem.netherite(new Item.Properties(), NETHERITE_FLUID_BACKTANK_PLACEABLE, 1)
    );

    public static final DeferredItem<BacktankItem.BacktankBlockItem> NETHERITE_DUAL_FLUID_BACKTANK_PLACEABLE = ITEMS.register(
            "netherite_dual_fluid_backtank_placeable",
            () -> new BacktankItem.BacktankBlockItem(HoseBlocks.NETHERITE_DUAL_FLUID_BACKTANK.get(), HoseItems.NETHERITE_DUAL_FLUID_BACKTANK::get,
                    new Item.Properties())
    );

    public static final DeferredItem<FluidBacktankItem> NETHERITE_DUAL_FLUID_BACKTANK = ITEMS.register(
            "netherite_dual_fluid_backtank",
            () -> FluidBacktankItem.netherite(new Item.Properties(), NETHERITE_DUAL_FLUID_BACKTANK_PLACEABLE, 2)
    );

    public static final DeferredItem<PlantFoodBucketItem> PLANT_FOOD_BUCKET = ITEMS.register(
            "plant_food_bucket",
            () -> new PlantFoodBucketItem(HoseFluids.PLANT_FOOD.get(), new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1))
    );

    private HoseItems() {
    }

    public static void register(final IEventBus modEventBus) {
        ITEMS.register(modEventBus);
    }
}
