package edn.lakeopossmc.simulatedhoses.clamp;

import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelObserver;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import edn.lakeopossmc.simulatedhoses.auger.FlexibleAugers;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

// --- CLAMPS LET GO WHEN THEIR SUB-LEVEL IS DESTROYED --- //
public final class ClampSupports implements SubLevelObserver {
    private final ServerLevel level;

    private ClampSupports(final ServerLevel level) {
        this.level = level;
    }

    public static void register(final Level level, final SubLevelContainer container) {
        if (container instanceof final ServerSubLevelContainer server) {
            server.addObserver(new ClampSupports(server.getLevel()));
        }
    }

    @Override
    public void onSubLevelRemoved(final SubLevel subLevel, final SubLevelRemovalReason reason) {
        if (reason != SubLevelRemovalReason.REMOVED) {
            return;
        }
        HoseClamps.supportRemoved(this.level, subLevel);
        FlexibleAugers.get(this.level).supportRemoved(this.level, subLevel);
    }
}
