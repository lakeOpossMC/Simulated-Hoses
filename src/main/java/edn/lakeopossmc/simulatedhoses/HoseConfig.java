package edn.lakeopossmc.simulatedhoses;

import net.neoforged.neoforge.common.ModConfigSpec;

// --- CONFIG --- //
public final class HoseConfig {
    public static final ModConfigSpec SPEC;

    // * Holding Create's action key (Ctrl) while placing a connector pops it off into its own physics object
    public static final ModConfigSpec.BooleanValue CONNECTOR_SELF_ASSEMBLY;

    public static final ModConfigSpec.BooleanValue CLAMPS_SNAP;
    public static final ModConfigSpec.IntValue HOSE_SNAP_STRETCH;
    public static final ModConfigSpec.IntValue HOSE_INSTANT_SNAP_STRETCH;
    public static final ModConfigSpec.IntValue HOSE_SNAP_DELAY;
    public static final ModConfigSpec.DoubleValue AUGER_SNAP_FORCE;
    public static final ModConfigSpec.DoubleValue AUGER_INSTANT_SNAP_FORCE;
    public static final ModConfigSpec.IntValue AUGER_SNAP_DELAY;

    static {
        final ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        CONNECTOR_SELF_ASSEMBLY = builder
                .comment("Holding Create's action key (Ctrl by default) while placing a connector turns it into its",
                        "own physics object. Disable to have them stay attached to whatever they were placed on.")
                .translation("simulatedhoses.config.connectorSelfAssembly")
                .define("connectorSelfAssembly", true);

        builder.comment("How hard a line can be pulled before its clamps snap off.")
                .translation("simulatedhoses.config.clamps")
                .push("clamps");
        CLAMPS_SNAP = builder
                .comment("Whether clamps snap off when the line they hold is pulled too hard.")
                .translation("simulatedhoses.config.clampsSnap")
                .define("clampsSnap", true);
        HOSE_SNAP_STRETCH = builder
                .comment("How far, in percent past its rest length, the hose beside a clamp can stay stretched before the clamp snaps off.")
                .translation("simulatedhoses.config.hoseSnapStretch")
                .defineInRange("hoseSnapStretch", 30, 1, 1000);
        HOSE_INSTANT_SNAP_STRETCH = builder
                .comment("How far, in percent past its rest length, the hose beside a clamp can stretch before the clamp snaps off at once.")
                .translation("simulatedhoses.config.hoseInstantSnapStretch")
                .defineInRange("hoseInstantSnapStretch", 40, 1, 1000);
        HOSE_SNAP_DELAY = builder
                .comment("Ticks a hose must stay overstretched before its clamp snaps off.")
                .translation("simulatedhoses.config.hoseSnapDelay")
                .defineInRange("hoseSnapDelay", 20, 0, 200);
        AUGER_SNAP_FORCE = builder
                .comment("Force a large clamp can hold an auger against before it snaps off, once held for the delay below.")
                .translation("simulatedhoses.config.augerSnapForce")
                .defineInRange("augerSnapForce", 480.0, 1.0, 1.0E9);
        AUGER_INSTANT_SNAP_FORCE = builder
                .comment("Force on a large clamp that snaps it off at once.")
                .translation("simulatedhoses.config.augerInstantSnapForce")
                .defineInRange("augerInstantSnapForce", 1200.0, 1.0, 1.0E9);
        AUGER_SNAP_DELAY = builder
                .comment("Ticks an auger must pull past augerSnapForce before its clamp snaps off.")
                .translation("simulatedhoses.config.augerSnapDelay")
                .defineInRange("augerSnapDelay", 5, 0, 200);
        builder.pop();
        SPEC = builder.build();
    }

    private HoseConfig() {
    }
}
