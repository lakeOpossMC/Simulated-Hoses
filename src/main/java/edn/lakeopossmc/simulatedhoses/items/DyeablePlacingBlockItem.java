package edn.lakeopossmc.simulatedhoses.items;

import edn.lakeopossmc.simulatedhoses.compat.HoseDyeing;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

// --- PLACES DYED WITH A DYE IN THE OFFHAND --- //
public class DyeablePlacingBlockItem extends BlockItem {
    public DyeablePlacingBlockItem(final Block block, final Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult place(final BlockPlaceContext context) {
        if (!HoseDyeing.isLoaded()) {
            return super.place(context);
        }
        HoseDyeing.beginPlacement(context);
        try {
            return super.place(context);
        } finally {
            HoseDyeing.endPlacement(context.getLevel(), context.getClickedPos());
        }
    }

    @Override
    protected boolean updateCustomBlockEntityTag(final BlockPos pos, final Level level, @Nullable final Player player, final ItemStack stack, final BlockState state) {
        final boolean updated = super.updateCustomBlockEntityTag(pos, level, player, stack, state);
        HoseDyeing.dyePlaced(level, pos, player);
        return updated;
    }
}
