package edn.lakeopossmc.simulatedhoses;

import dev.simulated_team.simulated.registrate.SimulatedRegistrate;
import edn.lakeopossmc.simulatedhoses.fluids.DyeFluids;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

// --- ADD ITEMS TO SIMULATED CREATIVE SECTION --- //
public final class HoseSimulatedTab {

    private static final ResourceLocation SECTION_ID = SimulatedHosesMod.asResource("simulatedhoses_section");

    private static final List<String> DYE_ORDER = List.of(
            "maroon", "red", "coral", "ginger", "orange", "amber", "yellow",
            "olive", "lime", "verdant", "green", "forest", "mint",
            "teal", "cyan", "aqua", "light_blue", "slate", "blue", "navy",
            "indigo", "purple", "magenta", "pink", "rose",
            "beige", "tan", "brown",
            "white", "light_gray", "gray", "black");

    public static void register() {
        addItem(HoseItems.CLAMP.get());
        addItem(HoseItems.LARGE_CLAMP.get());
        addItem(HoseItems.HOSE_WINCH.get());
        addItem(HoseItems.HOSE_CONNECTOR.get());
        addItem(HoseItems.MAGNETIC_HOSE_CONNECTOR.get());
        addItem(HoseItems.FLUID_QUICK_CONNECT.get());
        addItem(HoseItems.PRESSURE_NOZZLE.get());
        addItem(HoseItems.SUPER_SOAKER.get());
        addItem(HoseItems.COPPER_FLUID_BACKTANK.get());
        addItem(HoseItems.NETHERITE_FLUID_BACKTANK.get());
        addItem(HoseItems.NETHERITE_DUAL_FLUID_BACKTANK.get());
        addItem(HoseItems.HOSE_COUPLER.get());
        addItem(HoseItems.FLEXIBLE_AUGER_CONNECTOR.get());
        addItem(HoseItems.MAGNETIC_AUGER_CONNECTOR.get());
        addItem(HoseItems.FLEXIBLE_AUGER_PORT.get());
        addItem(HoseItems.FLEXIBLE_AUGER_REAR_PORT.get());
        addItem(HoseItems.ANDESITE_FUNNEL_ATTACHMENT.get());
        addItem(HoseItems.BRASS_FUNNEL_ATTACHMENT.get());
        addItem(HoseItems.PORT_A_VAULT.get());
        addItem(HoseItems.PORT_A_VAULT_CRAFTING_UPGRADE.get());
        addItem(HoseItems.PORT_A_VAULT_CUTTING_UPGRADE.get());
        addItem(HoseItems.PORT_A_VAULT_COMPACTING_UPGRADE.get());
        addItem(HoseItems.PORT_A_VAULT_PROCESSING_UPGRADE.get());
        addItem(HoseItems.PORT_A_VAULT_SMITHING_UPGRADE.get());
        addItem(HoseItems.PORT_A_VAULT_LOGISTICS_UPGRADE.get());
        addItem(HoseItems.FLEXIBLE_AUGER.get());
        addItem(HoseItems.PLANT_FOOD_BUCKET.get());
        addDyeBuckets();
    }

    private static void addDyeBuckets() {
        final Set<DyeFluids.Dye> added = new LinkedHashSet<>();
        for (final String name : DYE_ORDER) {
            final DyeColor color = DyeColor.byName(name, null);
            final DyeFluids.Dye dye = color == null ? null : DyeFluids.of(color);
            if (dye != null) {
                added.add(dye);
            }
        }
        // * Any colour missing from the list still shows up at the end
        added.addAll(DyeFluids.all());
        for (final DyeFluids.Dye dye : added) {
            addItem(dye.bucket().get());
        }
    }

    private static void addItem(final Item item) {
        final ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(item);
        SimulatedRegistrate.TAB_ITEMS.add(() -> item);
        SimulatedRegistrate.ITEM_TO_SECTION.put(itemId, SECTION_ID);
    }

    private HoseSimulatedTab() {
    }
}
