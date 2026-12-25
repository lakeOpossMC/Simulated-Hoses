package edn.lakeopossmc.simulatedhoses.client;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import edn.lakeopossmc.simulatedhoses.SimulatedHosesMod;
import edn.lakeopossmc.simulatedhoses.clamp.ClampColors;
import net.minecraft.world.item.DyeColor;

import java.util.HashMap;
import java.util.Map;

// --- PARTIAL MODELS --- //
// * Hose pieces
public final class HosePartialModels {
    public static final PartialModel HOSE = block("hose/segment");
    public static final PartialModel HOSE_KNOT = block("hose/knot");
    private static final Map<String, PartialModel> CLAMPS = dyed("clamp/dyed/clamp_middle_");
    private static final Map<String, PartialModel> LARGE_CLAMPS = dyed("clamp/dyed/clamp_middle_large_");
    // * Smaller hose for the fluid backtank
    public static final PartialModel BACKTANK_HOSE = block("backtank_hose/segment");
    public static final PartialModel BACKTANK_HOSE_KNOT = block("backtank_hose/knot");
    public static final PartialModel BACKTANK_HOSE_BAND = block("backtank_hose/band");
    public static final PartialModel HOSE_WINCH_COIL = block("hose_winch/coil");
    public static final PartialModel PORT_A_VAULT_SHAFT = block("port_a_vault/shaft");
    public static final PartialModel PORT_A_VAULT_FROG_BODY = block("port_a_vault/frog_body");
    public static final PartialModel PORT_A_VAULT_FROG_HEAD = block("port_a_vault/frog_head");
    public static final PartialModel PORT_A_VAULT_FROG_TONGUE = block("port_a_vault/frog_tongue");
    public static final PartialModel QUICK_CONNECT_EXTENDER = block("fluid_quick_connect/extender");
    public static final PartialModel QUICK_CONNECT_EXTENDER_POWERED = block("fluid_quick_connect/extender_powered");
    public static final PartialModel QUICK_CONNECT_PORT = block("fluid_quick_connect/port");
    public static final PartialModel QUICK_CONNECT_PORT_POWERED = block("fluid_quick_connect/port_powered");
    public static final PartialModel PRESSURE_NOZZLE_COG = block("pressure_nozzle/cog");
    public static final PartialModel PRESSURE_NOZZLE_NOZZLE = block("pressure_nozzle/nozzle");
    public static final PartialModel PRESSURE_NOZZLE_TIP = block("pressure_nozzle/tip");
    public static final PartialModel FLEXIBLE_AUGER_SEGMENT = block("flexible_auger/segment");
    public static final PartialModel FLEXIBLE_AUGER_COG = block("flexible_auger/cog");
    public static final PartialModel FLEXIBLE_AUGER_COG_ROTOR = block("flexible_auger/cog_rotor");
    public static final PartialModel FLEXIBLE_AUGER_COG_INDICATOR_TOP = block("flexible_auger/cog_indicator_top");
    public static final PartialModel FLEXIBLE_AUGER_COG_INDICATOR_TOP_ON = block("flexible_auger/cog_indicator_top_on");
    public static final PartialModel FLEXIBLE_AUGER_COG_INDICATOR_BOTTOM = block("flexible_auger/cog_indicator_bottom");
    public static final PartialModel FLEXIBLE_AUGER_COG_INDICATOR_BOTTOM_ON = block("flexible_auger/cog_indicator_bottom_on");
    public static final PartialModel FLEXIBLE_AUGER_CONNECTOR_SHAFT = block("flexible_auger_connector/shaft");
    public static final PartialModel FLEXIBLE_AUGER_PORT_SHAFT = block("flexible_auger_port/shaft");
    public static final PartialModel FLEXIBLE_AUGER_PORT_EXTENDER = block("flexible_auger_port/extender");
    public static final PartialModel FLEXIBLE_AUGER_PORT_PORT = block("flexible_auger_port/port");
    public static final PartialModel FLEXIBLE_AUGER_PORT_PORT_SHAFT = block("flexible_auger_port/port_shaft");
    public static final PartialModel FLEXIBLE_AUGER_PORT_EXTENDER_POWERED = block("flexible_auger_port/extender_powered");
    public static final PartialModel FLEXIBLE_AUGER_PORT_PORT_POWERED = block("flexible_auger_port/port_powered");
    public static final PartialModel FLEXIBLE_AUGER_REAR_PORT_SHAFT = block("flexible_auger_rear_port/shaft");
    public static final PartialModel SUPER_SOAKER_COG = item("super_soaker/cog");
    public static final PartialModel SUPER_SOAKER_RUBBER = item("super_soaker/rubber");
    public static final PartialModel SUPER_SOAKER_TIP = item("super_soaker/tip");

    public static PartialModel clamp(final DyeColor color) {
        return CLAMPS.get(ClampColors.textured(color));
    }

    public static PartialModel largeClamp(final DyeColor color) {
        return LARGE_CLAMPS.get(ClampColors.textured(color));
    }

    private static Map<String, PartialModel> dyed(final String prefix) {
        final Map<String, PartialModel> models = new HashMap<>();
        for (final String colour : ClampColors.COLOURS) {
            models.put(colour, block(prefix + colour));
        }
        return models;
    }

    private static PartialModel block(final String path) {
        return PartialModel.of(SimulatedHosesMod.asResource("block/" + path));
    }

    private static PartialModel item(final String path) {
        return PartialModel.of(SimulatedHosesMod.asResource("item/" + path));
    }

    // * Loads the class so the partials register before models bake
    public static void init() {
    }

    private HosePartialModels() {
    }
}
