package edn.lakeopossmc.simulatedhoses.compat.ragdoll;

import com.mojang.logging.LogUtils;
import net.minecraft.client.model.HumanoidModel;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Method;

// --- SABLE RAGDOLLS --- //
public final class SableRagdolls {
    private static final String RENDERER = "dev.leo.sableplayerragdoll.neoforge.client.RagdollPartBlockEntityRenderer";
    @Nullable
    private static final Method ACTIVE_PART;
    @Nullable
    private static final Method CURRENT_MODEL;

    static {
        Method part = null;
        Method model = null;
        if (ModList.get().isLoaded("sable_player_ragdoll")) {
            try {
                final Class<?> renderer = Class.forName(RENDERER);
                part = renderer.getMethod("activeBodyPart");
                model = renderer.getMethod("currentModel");
            } catch (final ReflectiveOperationException | LinkageError e) {
                LogUtils.getLogger().warn("Couldn't hook into Sable Ragdolls' renderer; backtank hoses may misbehave on ragdolls", e);
                part = null;
                model = null;
            }
        }
        ACTIVE_PART = part;
        CURRENT_MODEL = model;
    }

    private SableRagdolls() {
    }

    // * The name of the ragdoll part being drawn (TORSO, HEAD, LEFT_ARM...)
    @Nullable
    public static String drawingPart() {
        if (ACTIVE_PART == null) {
            return null;
        }
        try {
            final Object part = ACTIVE_PART.invoke(null);
            return part instanceof final Enum<?> named ? named.name() : null;
        } catch (final ReflectiveOperationException e) {
            return null;
        }
    }

    // * The model Ragdolls posed for the part being drawn
    @Nullable
    public static HumanoidModel<?> drawingModel() {
        if (CURRENT_MODEL == null) {
            return null;
        }
        try {
            return CURRENT_MODEL.invoke(null) instanceof final HumanoidModel<?> model ? model : null;
        } catch (final ReflectiveOperationException e) {
            return null;
        }
    }
}
