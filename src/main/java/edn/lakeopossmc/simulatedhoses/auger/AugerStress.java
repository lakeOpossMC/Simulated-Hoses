package edn.lakeopossmc.simulatedhoses.auger;

import com.simibubi.create.api.stress.BlockStressValues;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

// --- FLEXIBLE AUGER STRESS --- //
public final class AugerStress {
    private static final ResourceLocation AUGER_SHAFT = ResourceLocation.fromNamespaceAndPath("simulated", "auger_shaft");
    private static final double SEGMENT_SHARE = 2.0 / 3.0;

    public static double augerShaft() {
        return BlockStressValues.getImpact(BuiltInRegistries.BLOCK.get(AUGER_SHAFT));
    }

    public static double segment() {
        return augerShaft() * SEGMENT_SHARE;
    }

    private AugerStress() {
    }
}
