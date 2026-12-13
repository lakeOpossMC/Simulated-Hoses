package edn.lakeopossmc.simulatedhoses.compat.bitsndyes;

import com.kipti.bnb.content.decoration.dyeable.DyeableBlockItemHelper;
import com.kipti.bnb.content.decoration.dyeable.simple.SimpleDyeableBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

// --- OFFHAND DYE WHILE PLACING --- //
public final class BitsnDyesPlacement {

    public static void begin(final BlockPlaceContext context) {
        DyeableBlockItemHelper.beginPlacement(context, SimpleDyeableBehaviour.TYPE, face -> true);
        DyeableBlockItemHelper.applyEarlyClientColor(context.getLevel(), context.getClickedPos(), SimpleDyeableBehaviour.TYPE);
    }

    public static void placed(final Level level, final BlockPos pos, @Nullable final Player player) {
        DyeableBlockItemHelper.applyDyeToBlockEntity(level, pos, level.isClientSide(), player, SimpleDyeableBehaviour.TYPE);
    }

    public static void end(final Level level, final BlockPos pos) {
        DyeableBlockItemHelper.endPlacement(level, pos, SimpleDyeableBehaviour.TYPE);
    }

    private BitsnDyesPlacement() {
    }
}
