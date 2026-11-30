package edn.lakeopossmc.simulatedhoses.blocks;

import com.simibubi.create.content.kinetics.base.DirectionalAxisKineticBlock;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.block.IBE;
import dev.ryanhcode.sable.api.block.BlockSubLevelAssemblyListener;
import edn.lakeopossmc.simulatedhoses.HoseBlockEntities;
import net.createmod.catnip.math.VoxelShaper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

// --- FLEXIBLE AUGER PORT --- //
public class FlexibleAugerPortBlock extends DirectionalAxisKineticBlock implements IBE<FlexibleAugerPortBlockEntity>, BlockSubLevelAssemblyListener {
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    // * Set by a wrench on the port face
    public static final BooleanProperty INVERTED = BooleanProperty.create("inverted");

    private static final VoxelShaper SHAPE = VoxelShaper.forDirectional(Shapes.or(
            Block.box(0, 0, 0, 16, 4, 16),
            Block.box(1, 4, 1, 15, 12, 15),
            Block.box(2, 12, 2, 14, 16, 14)
    ), Direction.UP);
    private static final VoxelShaper RETRACTED_SHAPE = VoxelShaper.forDirectional(Shapes.or(
            Block.box(0, 0, 0, 16, 4, 16),
            Block.box(1, 4, 1, 15, 12, 15),
            Block.box(2, 12, 2, 14, 13, 14)
    ), Direction.UP);

    public FlexibleAugerPortBlock(final Properties properties) {
        super(properties);
        this.registerDefaultState(this.defaultBlockState().setValue(POWERED, false).setValue(INVERTED, false));
    }

    @Override
    protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(POWERED, INVERTED);
    }

    public static boolean isRetracted(final BlockState state) {
        return state.getValue(POWERED) != state.getValue(INVERTED);
    }

    // * The face that pulls from or pushes into an inventory
    public static Direction getInventorySide(final BlockState state) {
        return state.getValue(FACING).getOpposite();
    }

    //#region // --- PLACEMENT AND POWER --- //
    @Override
    protected Direction getFacingForPlacement(final BlockPlaceContext context) {
        return context.getClickedFace();
    }

    @Override
    public BlockState getStateForPlacement(final BlockPlaceContext context) {
        final BlockState state = super.getStateForPlacement(context);
        return state == null ? null : state.setValue(POWERED, context.getLevel().hasNeighborSignal(context.getClickedPos()));
    }

    @Override
    protected void neighborChanged(final BlockState state, final Level level, final BlockPos pos, final Block neighborBlock, final BlockPos neighborPos, final boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighborBlock, neighborPos, movedByPiston);
        if (level.isClientSide) {
            return;
        }
        updatePower(state, level, pos);
    }

    static void updatePower(final BlockState state, final Level level, final BlockPos pos) {
        final boolean powered = level.hasNeighborSignal(pos);
        if (state.getValue(POWERED) != powered) {
            level.setBlock(pos, state.setValue(POWERED, powered), 3);
            playToggleSound(level, pos, isRetracted(state.setValue(POWERED, powered)));
        }
    }

    @Override
    public InteractionResult onWrenched(final BlockState state, final UseOnContext context) {
        if (context.getClickedFace() != state.getValue(FACING)) {
            return super.onWrenched(state, context);
        }
        return toggleRestingState(state, context);
    }

    static InteractionResult toggleRestingState(final BlockState state, final UseOnContext context) {
        final Level level = context.getLevel();
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        final BlockPos pos = context.getClickedPos();
        final BlockState flipped = state.cycle(INVERTED);
        KineticBlockEntity.switchToBlockState(level, pos, flipped);
        playToggleSound(level, pos, isRetracted(flipped));
        final Player player = context.getPlayer();
        if (player != null) {
            final boolean restsRetracted = flipped.getValue(INVERTED);
            player.displayClientMessage(Component.translatable("block.simulatedhoses.fluid_quick_connect.resting_state")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.translatable("block.simulatedhoses.fluid_quick_connect." + (restsRetracted ? "retracted" : "extended"))
                            .withStyle(restsRetracted ? ChatFormatting.RED : ChatFormatting.GREEN)), true);
        }
        return InteractionResult.SUCCESS;
    }

    private static void playToggleSound(final Level level, final BlockPos pos, final boolean retracted) {
        level.playSound(null, pos, retracted ? SoundEvents.PISTON_CONTRACT : SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.25F, retracted ? 1.6F : 1.8F);
    }
    //#endregion

    @Override
    public VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
        return (isRetracted(state) ? RETRACTED_SHAPE : SHAPE).get(state.getValue(FACING));
    }

    @Override
    protected boolean triggerEvent(final BlockState state, final Level level, final BlockPos pos, final int id, final int param) {
        super.triggerEvent(state, level, pos, id, param);
        final BlockEntity be = level.getBlockEntity(pos);
        return be != null && be.triggerEvent(id, param);
    }

    @Override
    public void afterMove(final ServerLevel originLevel, final ServerLevel resultingLevel, final BlockState newState, final BlockPos oldPos, final BlockPos newPos) {
        portMoved(resultingLevel, oldPos, newPos);
    }

    public static void portMoved(final ServerLevel resultingLevel, final BlockPos oldPos, final BlockPos newPos) {
        if (!(resultingLevel.getBlockEntity(newPos) instanceof final FlexibleAugerPortBlockEntity port)) {
            return;
        }
        port.getPairing().remap(oldPos, newPos);
        if (port.getDocking().getCoupledPos() != null
                && resultingLevel.getBlockEntity(port.getDocking().getCoupledPos()) instanceof final FlexibleAugerConnectorBlockEntity connector
                && oldPos.equals(connector.getDockPos())) {
            connector.setDockPos(newPos);
        }
    }

    @Override
    public Class<FlexibleAugerPortBlockEntity> getBlockEntityClass() {
        return FlexibleAugerPortBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends FlexibleAugerPortBlockEntity> getBlockEntityType() {
        return HoseBlockEntities.FLEXIBLE_AUGER_PORT.get();
    }
}
