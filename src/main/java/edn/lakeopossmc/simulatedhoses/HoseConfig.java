package edn.lakeopossmc.simulatedhoses;

import net.neoforged.neoforge.common.ModConfigSpec;

// --- CONFIG --- //
public final class HoseConfig {
    public static final ModConfigSpec SPEC;

    // * Holding Create's action key (Ctrl) while placing a connector pops it off into its own physics object
    public static final ModConfigSpec.BooleanValue CONNECTOR_SELF_ASSEMBLY;

    static {
        final ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        CONNECTOR_SELF_ASSEMBLY = builder
                .comment("Holding Create's action key (Ctrl by default) while placing a connector turns it into its",
                        "own physics object. Disable to have them stay attached to whatever they were placed on.")
                .define("connectorSelfAssembly", true);
        SPEC = builder.build();
    }

    private HoseConfig() {
    }
}
