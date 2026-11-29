package edn.lakeopossmc.simulatedhoses.blocks;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.api.contraption.BlockMovementChecks;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.foundation.block.IBE;
import dev.ryanhcode.sable.api.block.BlockSubLevelCollisionShape;
import edn.lakeopossmc.simulatedhoses.HoseBlockEntities;
import net.createmod.catnip.math.VoxelShaper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

// --- FUNNEL ATTACHMENT --- //
public class FunnelAttachmentBlock extends DirectionalBlock implements IBE<FunnelAttachmentBlockEntity>, BlockSubLevelCollisionShape, IWrenchable {
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    public static final BooleanProperty PUSHING = BooleanProperty.create("pushing");
    public static final BooleanProperty ROLLED = BooleanProperty.create("rolled");

    private static final VoxelShaper SHAPE = VoxelShaper.forDirectional(Shapes.or(
            Block.box(1.5, 0, 1.5, 14.5, 4, 14.5),
            Block.box(1, 4, 1, 15, 9, 15)
    ), Direction.UP);

    private final boolean brass;
    private final MapCodec<FunnelAttachmentBlock> codec;

    public static void registerAttachedCheck() {
        BlockMovementChecks.registerAttachedCheck((state, world, pos, direction) -> {
            if (state.getBlock() instanceof FunnelAttachmentBlock && state.getValue(FACING).getOpposite() == direction) {
                return BlockMovementChecks.CheckResult.SUCCESS;
            }
            return BlockMovementChecks.CheckResult.PASS;
        });
    }

    public FunnelAttachmentBlock(final Properties properties, final boolean brass) {
        super(properties);
        this.brass = brass;
        this.codec = simpleCodec(props -> new FunnelAttachmentBlock(props, brass));
        this.registerDefaultState(this.defaultBlockState().setValue(FACING, Direction.UP).setValue(POWERED, false).setValue(PUSHING, false)
                .setValue(ROLLED, false));
    }

    public boolean isBrass() {
        return this.brass;
    }

    @Override
    protected MapCodec<? extends DirectionalBlock> codec() {
        return this.codec;
    }

    @Override
    protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, POWERED, PUSHING, ROLLED);
    }

    //#region // --- ONLY ON A FREE CONNECTOR'S FLANGE --- //
    public static boolean isFlange(final BlockState connectorState, final Direction facing) {
        return connectorState.getBlock() instanceof FlexibleAugerConnectorBlock
                && connectorState.getValue(FlexibleAugerConnectorBlock.FACING).getOpposite() == facing;
    }

    @Override
    protected boolean canSurvive(final BlockState state, final LevelReader level, final BlockPos pos) {
        final Direction facing = state.getValue(FACING);
        return isFlange(level.getBlockState(pos.relative(facing.getOpposite())), facing);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(final BlockPlaceContext context) {
        final Level level = context.getLevel();
        final BlockPos pos = context.getClickedPos();
        final BlockState state = this.defaultBlockState().setValue(FACING, context.getClickedFace())
                .setValue(POWERED, level.hasNeighborSignal(pos));
        if (!this.canSurvive(state, level, pos)) {
            return null;
        }
        if (level.getBlockEntity(pos.relative(context.getClickedFace().getOpposite())) instanceof final FlexibleAugerConnectorBlockEntity connector
                && connector.isHeld()) {
            return null;
        }
        return state;
    }

    @Override
    protected BlockState updateShape(final BlockState state, final Direction direction, final BlockState neighborState, final LevelAccessor level, final BlockPos pos, final BlockPos neighborPos) {
        if (direction == state.getValue(FACING).getOpposite() && !this.canSurvive(state, level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }
    //#endregion

    @Override
    protected void neighborChanged(final BlockState state, final Level level, final BlockPos pos, final Block neighborBlock, final BlockPos neighborPos, final boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighborBlock, neighborPos, movedByPiston);
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof final FunnelAttachmentBlockEntity funnel) {
            funnel.updatePower();
        }
    }

    @Override
    protected InteractionResult useWithoutItem(final BlockState state, final Level level, final BlockPos pos, final Player player, final BlockHitResult hitResult) {
        if (!player.isShiftKeyDown() || !player.getMainHandItem().isEmpty()) {
            return super.useWithoutItem(state, level, pos, player, hitResult);
        }
        if (!level.isClientSide() && player instanceof final ServerPlayer serverPlayer
                && level.getBlockEntity(pos) instanceof final FunnelAttachmentBlockEntity funnel) {
            serverPlayer.openMenu(funnel, buffer -> buffer.writeBlockPos(pos));
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    public InteractionResult onWrenched(final BlockState state, final UseOnContext context) {
        if (!this.brass || context.getClickedFace().getAxis() != state.getValue(FACING).getAxis()) {
            return InteractionResult.PASS;
        }
        final Level level = context.getLevel();
        if (!level.isClientSide()) {
            level.setBlock(context.getClickedPos(), state.cycle(ROLLED), 3);
            IWrenchable.playRotateSound(level, context.getClickedPos());
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected BlockState rotate(final BlockState state, final Rotation rotation) {
        final boolean quarter = rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90;
        final BlockState turned = state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
        return quarter && state.getValue(FACING).getAxis().isVertical() ? turned.cycle(ROLLED) : turned;
    }

    @Override
    protected BlockState mirror(final BlockState state, final Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
        return SHAPE.get(state.getValue(FACING));
    }

    @Override
    public VoxelShape getSubLevelCollisionShape(final BlockGetter level, final BlockState state) {
        return SHAPE.get(state.getValue(FACING));
    }

    @Override
    protected void onRemove(final BlockState state, final Level level, final BlockPos pos, final BlockState newState, final boolean isMoving) {
        IBE.onRemove(state, level, pos, newState);
    }

    @Override
    public Class<FunnelAttachmentBlockEntity> getBlockEntityClass() {
        return FunnelAttachmentBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends FunnelAttachmentBlockEntity> getBlockEntityType() {
        return HoseBlockEntities.FUNNEL_ATTACHMENT.get();
    }
}
