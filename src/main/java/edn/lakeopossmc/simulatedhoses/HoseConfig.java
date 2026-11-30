package edn.lakeopossmc.simulatedhoses;

import net.neoforged.neoforge.common.ModConfigSpec;

// --- CONFIG --- //
public final class HoseConfig {
    public static final ModConfigSpec SPEC;

    // * Hose and auger connectors pop off into their own physics object when placed
    public static final ModConfigSpec.BooleanValue CONNECTOR_SELF_ASSEMBLY;

    static {
        final ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        CONNECTOR_SELF_ASSEMBLY = builder
                .comment("Hose connectors and flexible auger connectors turn into their own physics object when placed.",
                        "Disable to have them stay attached to whatever they were placed on.")
                .define("connectorSelfAssembly", true);
        SPEC = builder.build();
    }

    private HoseConfig() {
    }
}
