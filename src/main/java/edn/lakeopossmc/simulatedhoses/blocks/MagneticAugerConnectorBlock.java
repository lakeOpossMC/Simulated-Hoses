package edn.lakeopossmc.simulatedhoses.blocks;

import edn.lakeopossmc.simulatedhoses.HoseBlockEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

// --- MAGNETIC FLEXIBLE AUGER CONNECTOR --- //
// * A flexible auger connector with a magnet in its flange, working like the magnetic hose connector: while it has a
// * redstone signal it pulls in the nearest powered magnetic auger connector of the other polarity, and once their
// * flanges meet the two lock together, passing rotation and items straight across. A wrench flips the polarity, and
// * sneak clicking with an empty hand sets the redstone link frequency it also listens on
public class MagneticAugerConnectorBlock extends FlexibleAugerConnectorBlock {
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    public static final BooleanProperty INVERTED = BooleanProperty.create("inverted");

    private static final int NORTH_COLOR = 0xBE5143;
    private static final int SOUTH_COLOR = 0x5384C3;

    public MagneticAugerConnectorBlock(final Properties properties) {
        super(properties);
        this.registerDefaultState(this.defaultBlockState().setValue(POWERED, false).setValue(INVERTED, false));
    }

    @Override
    protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(POWERED, INVERTED);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(final BlockPlaceContext context) {
        final BlockState state = super.getStateForPlacement(context);
        return state == null ? null : state.setValue(POWERED, context.getLevel().hasNeighborSignal(context.getClickedPos()));
    }

    //#region // --- WRENCH AND HAND --- //
    // * A wrench flips the poles instead of turning it
    @Override
    public InteractionResult onWrenched(final BlockState state, final UseOnContext context) {
        flipPolarity(context.getLevel(), context.getClickedPos(), state, context.getPlayer());
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide());
    }

    // * Sneak clicking with an empty hand opens the frequency screen
    @Override
    protected InteractionResult useWithoutItem(final BlockState state, final Level level, final BlockPos pos, final Player player, final BlockHitResult hitResult) {
        if (player.isShiftKeyDown() && player.getMainHandItem().isEmpty()) {
            if (!level.isClientSide() && player instanceof final ServerPlayer serverPlayer
                    && level.getBlockEntity(pos) instanceof final MagneticAugerConnectorBlockEntity connector) {
                serverPlayer.openMenu(connector, buffer -> buffer.writeBlockPos(pos));
            }
            return InteractionResult.sidedSuccess(level.isClientSide());
        }
        return super.useWithoutItem(state, level, pos, player, hitResult);
    }

    private static void flipPolarity(final Level level, final BlockPos pos, final BlockState state, @Nullable final Player player) {
        if (level.isClientSide()) {
            return;
        }
        final boolean inverted = !state.getValue(INVERTED);
        level.setBlock(pos, state.setValue(INVERTED, inverted), 3);
        level.playSound(null, pos, SoundEvents.COPPER_BULB_TURN_ON, SoundSource.BLOCKS, 0.6F, inverted ? 1.3F : 1.0F);
        if (player != null) {
            player.displayClientMessage(Component.translatable("block.simulatedhoses.magnetic_hose_connector.polarity")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.translatable("block.simulatedhoses.magnetic_hose_connector.polarity." + (inverted ? "south" : "north"))
                            .withStyle(style -> style.withColor(inverted ? SOUTH_COLOR : NORTH_COLOR))), true);
        }
    }
    //#endregion

    @Override
    public BlockEntityType<? extends FlexibleAugerConnectorBlockEntity> getBlockEntityType() {
        return HoseBlockEntities.MAGNETIC_AUGER_CONNECTOR.get();
    }
}
