package edn.lakeopossmc.simulatedhoses.blocks;

import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import edn.lakeopossmc.simulatedhoses.HoseConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

// --- CONNECTOR SELF ASSEMBLY --- //
// * Holding Create's action key (Ctrl) while placing a connector pops it off into its own physics object
public final class ConnectorSelfAssembly {
    private static final Set<UUID> HOLDING_KEY = new HashSet<>();

    private ConnectorSelfAssembly() {
    }

    //#region // --- ACTION KEY --- //
    public static void setHoldingKey(final Player player, final boolean holding) {
        if (holding) {
            HOLDING_KEY.add(player.getUUID());
        } else {
            HOLDING_KEY.remove(player.getUUID());
        }
    }

    public static void forget(final PlayerEvent.PlayerLoggedOutEvent event) {
        HOLDING_KEY.remove(event.getEntity().getUUID());
    }

    // * The config turns the key off entirely
    public static boolean wantsAssembly(@Nullable final LivingEntity placer) {
        return HoseConfig.CONNECTOR_SELF_ASSEMBLY.get()
                && placer instanceof final Player player && HOLDING_KEY.contains(player.getUUID());
    }
    //#endregion

    // * Waits until the placement has finished before moving
    public static void queue(final ServerLevel level, final BlockPos pos, @Nullable final LivingEntity placer) {
        if (!wantsAssembly(placer)) {
            return;
        }
        final MinecraftServer server = level.getServer();
        final BlockPos placed = pos.immutable();
        server.tell(new TickTask(server.getTickCount() + 1, () -> assemble(level, placed)));
    }

    private static void assemble(final ServerLevel level, final BlockPos pos) {
        // * Broken, replaced or unloaded since it was placed
        if (!level.isLoaded(pos)) {
            return;
        }
        final BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof HoseConnectorBlock) && !(state.getBlock() instanceof FlexibleAugerConnectorBlock)) {
            return;
        }

        // * Only the connector
        final List<BlockPos> blocks = List.of(pos);
        SubLevelAssemblyHelper.assembleBlocks(level, pos, blocks, BoundingBox3i.from(blocks));
    }
}
