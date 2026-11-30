package edn.lakeopossmc.simulatedhoses.blocks;

import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import dev.ryanhcode.sable.api.block.BlockSubLevelAssemblyListener;
import edn.lakeopossmc.simulatedhoses.HoseBlockEntities;
import net.createmod.catnip.math.VoxelShaper;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

// --- REAR-POWERED FLEXIBLE AUGER PORT --- //
public class FlexibleAugerRearPortBlock extends DirectionalKineticBlock implements IBE<FlexibleAugerPortBlockEntity>, BlockSubLevelAssemblyListener {
    private static final VoxelShaper SHAPE = VoxelShaper.forDirectional(Shapes.or(
            Block.box(0, 0, 0, 16, 8, 16),
            Block.box(1, 8, 1, 15, 12, 15),
            Block.box(2, 12, 2, 14, 16, 14)
    ), Direction.UP);
    private static final VoxelShaper RETRACTED_SHAPE = VoxelShaper.forDirectional(Shapes.or(
            Block.box(0, 0, 0, 16, 8, 16),
            Block.box(1, 8, 1, 15, 12, 15),
            Block.box(2, 12, 2, 14, 13, 14)
    ), Direction.UP);

    public FlexibleAugerRearPortBlock(final Properties properties) {
        super(properties);
        this.registerDefaultState(this.defaultBlockState()
                .setValue(FlexibleAugerPortBlock.POWERED, false).setValue(FlexibleAugerPortBlock.INVERTED, false));
    }

    @Override
    protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FlexibleAugerPortBlock.POWERED, FlexibleAugerPortBlock.INVERTED);
    }

    //#region // --- KINETICS --- //
    @Override
    public Direction.Axis getRotationAxis(final BlockState state) {
        return state.getValue(FACING).getAxis();
    }

    @Override
    public boolean hasShaftTowards(final LevelReader level, final BlockPos pos, final BlockState state, final Direction face) {
        return face == state.getValue(FACING).getOpposite();
    }
    //#endregion

    //#region // --- PLACEMENT AND POWER --- //
    @Override
    public @Nullable BlockState getStateForPlacement(final BlockPlaceContext context) {
        return this.defaultBlockState()
                .setValue(FACING, context.getClickedFace())
                .setValue(FlexibleAugerPortBlock.POWERED, context.getLevel().hasNeighborSignal(context.getClickedPos()));
    }

    @Override
    protected void neighborChanged(final BlockState state, final Level level, final BlockPos pos, final Block neighborBlock, final BlockPos neighborPos, final boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighborBlock, neighborPos, movedByPiston);
        if (!level.isClientSide) {
            FlexibleAugerPortBlock.updatePower(state, level, pos);
        }
    }

    @Override
    public InteractionResult onWrenched(final BlockState state, final UseOnContext context) {
        if (context.getClickedFace() != state.getValue(FACING)) {
            return super.onWrenched(state, context);
        }
        return FlexibleAugerPortBlock.toggleRestingState(state, context);
    }
    //#endregion

    @Override
    public VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
        return (FlexibleAugerPortBlock.isRetracted(state) ? RETRACTED_SHAPE : SHAPE).get(state.getValue(FACING));
    }

    @Override
    protected boolean triggerEvent(final BlockState state, final Level level, final BlockPos pos, final int id, final int param) {
        super.triggerEvent(state, level, pos, id, param);
        final BlockEntity be = level.getBlockEntity(pos);
        return be != null && be.triggerEvent(id, param);
    }

    @Override
    public Class<FlexibleAugerPortBlockEntity> getBlockEntityClass() {
        return FlexibleAugerPortBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends FlexibleAugerPortBlockEntity> getBlockEntityType() {
        return HoseBlockEntities.FLEXIBLE_AUGER_REAR_PORT.get();
    }

    @Override
    public void afterMove(final ServerLevel originLevel, final ServerLevel resultingLevel, final BlockState newState, final BlockPos oldPos, final BlockPos newPos) {
        FlexibleAugerPortBlock.portMoved(resultingLevel, oldPos, newPos);
    }
}
