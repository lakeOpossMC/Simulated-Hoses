package edn.lakeopossmc.simulatedhoses.blocks;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import edn.lakeopossmc.simulatedhoses.HoseBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.jetbrains.annotations.Nullable;

import java.util.List;

// --- MAGNETIZING CONNECTORS IN PLACE --- //
public final class ConnectorMagnetizing {
    private static final ResourceLocation MAGNET_ID = ResourceLocation.fromNamespaceAndPath("simulated", "redstone_magnet");
    private static final List<String> KINETIC_KEYS = List.of("Speed", "Source", "Network", "Sequence", "NeedsSpeedUpdate");

    private static boolean converting;

    private ConnectorMagnetizing() {
    }

    // * While true, the old connector is being replaced rather than broken
    public static boolean isConverting() {
        return converting;
    }

    // * Runs before Create's item application
    public static void onRightClickBlock(final PlayerInteractEvent.RightClickBlock event) {
        if (event.isCanceled()) {
            return;
        }
        final ItemStack stack = event.getItemStack();
        if (stack.isEmpty() || !stack.is(BuiltInRegistries.ITEM.get(MAGNET_ID))) {
            return;
        }
        final Level level = event.getLevel();
        final BlockPos pos = event.getPos();
        final BlockState state = level.getBlockState(pos);
        final Block magnetic = magneticVariant(state);
        if (magnetic == null) {
            return;
        }

        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
        if (level.isClientSide()) {
            return;
        }

        replaceInPlace(level, pos, state, magnetic);
        level.playSound(null, pos, SoundEvents.COPPER_BREAK, SoundSource.PLAYERS, 1.0F, 1.0F);
        final Player player = event.getEntity();
        if (!player.hasInfiniteMaterials()) {
            stack.shrink(1);
        }
    }

    @Nullable
    private static Block magneticVariant(final BlockState state) {
        if (state.is(HoseBlocks.HOSE_CONNECTOR.get())) {
            return HoseBlocks.MAGNETIC_HOSE_CONNECTOR.get();
        }
        if (state.is(HoseBlocks.FLEXIBLE_AUGER_CONNECTOR.get())) {
            return HoseBlocks.MAGNETIC_AUGER_CONNECTOR.get();
        }
        return null;
    }

    public static void replaceInPlace(final Level level, final BlockPos pos, final BlockState state, final Block magnetic) {
        final BlockEntity old = level.getBlockEntity(pos);
        final CompoundTag data = old != null ? old.saveWithoutMetadata(level.registryAccess()) : null;
        if (data != null) {
            KINETIC_KEYS.forEach(data::remove);
        }

        // * The old block entity is unloaded rather than destroyed
        converting = true;
        try {
            level.setBlock(pos, copyProperties(state, magnetic.defaultBlockState()), Block.UPDATE_ALL);
        } finally {
            converting = false;
        }

        // * And the new one picks it back up, like a chunk loading
        final BlockEntity fresh = level.getBlockEntity(pos);
        if (data != null && fresh != null) {
            fresh.loadWithComponents(data, level.registryAccess());
            fresh.setChanged();
            if (fresh instanceof final SmartBlockEntity smart) {
                smart.sendData();
            }
        }
    }

    private static BlockState copyProperties(final BlockState from, BlockState to) {
        for (final Property<?> property : from.getProperties()) {
            if (to.hasProperty(property)) {
                to = copyProperty(from, to, property);
            }
        }
        return to;
    }

    private static <T extends Comparable<T>> BlockState copyProperty(final BlockState from, final BlockState to, final Property<T> property) {
        return to.setValue(property, from.getValue(property));
    }
}
