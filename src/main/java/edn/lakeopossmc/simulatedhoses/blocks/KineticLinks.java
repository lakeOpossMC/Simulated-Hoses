package edn.lakeopossmc.simulatedhoses.blocks;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

// --- LONG-DISTANCE KINETIC LINKS --- //
public final class KineticLinks {
    private KineticLinks() {
    }

    public static void beforeUnlink(final Level level, final BlockPos... ends) {
        if (level.isClientSide) {
            return;
        }
        for (final BlockPos pos : ends) {
            final KineticBlockEntity be = get(level, pos);
            if (be == null) {
                continue;
            }
            if (be.hasNetwork()) {
                be.getOrCreateNetwork().remove(be);
            }
            be.detachKinetics();
            be.removeSource();
        }
    }

    public static void relink(final Level level, final BlockPos... ends) {
        if (level.isClientSide) {
            return;
        }
        for (final BlockPos pos : ends) {
            final KineticBlockEntity be = get(level, pos);
            if (be != null) {
                be.attachKinetics();
                if (be instanceof final FlexibleAugerConnectorBlockEntity connector) {
                    connector.refreshStress();
                }
            }
        }
    }

    @Nullable
    private static KineticBlockEntity get(final Level level, @Nullable final BlockPos pos) {
        if (pos == null || !level.isLoaded(pos)) {
            return null;
        }
        return level.getBlockEntity(pos) instanceof final KineticBlockEntity be && !be.isRemoved() ? be : null;
    }
}
