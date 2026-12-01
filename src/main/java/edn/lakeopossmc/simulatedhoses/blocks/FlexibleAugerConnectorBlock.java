package edn.lakeopossmc.simulatedhoses.blocks;

import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import dev.ryanhcode.sable.api.block.BlockSubLevelAssemblyListener;
import dev.ryanhcode.sable.api.block.BlockSubLevelCollisionShape;
import edn.lakeopossmc.simulatedhoses.HoseBlockEntities;
import edn.lakeopossmc.simulatedhoses.auger.FlexibleAugers;
import net.createmod.catnip.math.VoxelShaper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

// --- FLEXIBLE AUGER CONNECTOR --- //
public class FlexibleAugerConnectorBlock extends DirectionalKineticBlock implements IBE<FlexibleAugerConnectorBlockEntity>, BlockSubLevelCollisionShape, BlockSubLevelAssemblyListener {

    private static final VoxelShaper SHAPE = VoxelShaper.forDirectional(Shapes.or(
            Block.box(3, 0, 3, 13, 2, 13),
            Block.box(3.5, 2, 3.5, 12.5, 5, 12.5),
            Block.box(4, 5, 4, 12, 7, 12)
    ), Direction.UP);
    // * Physics only collides with the flange
    private static final VoxelShaper COLLIDER = VoxelShaper.forDirectional(Block.box(3, 0, 3, 13, 2, 13), Direction.UP);

    public FlexibleAugerConnectorBlock(final Properties properties) {
        super(properties);
        this.registerDefaultState(this.defaultBlockState().setValue(FACING, Direction.UP));
    }

    @Override
    public @Nullable BlockState getStateForPlacement(final BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getClickedFace());
    }

    @Override
    public void setPlacedBy(final Level level, final BlockPos pos, final BlockState state, @Nullable final LivingEntity placer, final ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level instanceof final ServerLevel serverLevel) {
            if (level.getBlockEntity(pos) instanceof final FlexibleAugerConnectorBlockEntity connector
                    && level.getBlockEntity(pos.relative(connector.getFlangeDirection())) instanceof final FlexibleAugerPortBlockEntity port) {
                port.getDocking().offer(connector);
            }
            ConnectorSelfAssembly.queue(serverLevel, pos, placer);
        }
    }

    @Override
    public Direction.Axis getRotationAxis(final BlockState state) {
        return state.getValue(FACING).getAxis();
    }

    @Override
    public boolean hasShaftTowards(final LevelReader level, final BlockPos pos, final BlockState state, final Direction face) {
        return face == state.getValue(FACING).getOpposite();
    }

    @Override
    public void onRemove(final BlockState state, final Level level, final BlockPos pos, final BlockState newState, final boolean movedByPiston) {
        if (ConnectorMagnetizing.isConverting()) {
            if (state.hasBlockEntity() && !state.is(newState.getBlock())) {
                level.removeBlockEntity(pos);
            }
            return;
        }
        if (!state.is(newState.getBlock()) && level instanceof final ServerLevel serverLevel) {
            FlexibleAugers.get(serverLevel).removeAt(serverLevel, pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public void afterMove(final ServerLevel originLevel, final ServerLevel resultingLevel, final BlockState newState, final BlockPos oldPos, final BlockPos newPos) {
        FlexibleAugers.get(originLevel).relocate(oldPos, newPos);
        if (resultingLevel.getBlockEntity(newPos) instanceof final FlexibleAugerConnectorBlockEntity connector && connector.getDockPos() != null
                && resultingLevel.getBlockEntity(connector.getDockPos()) instanceof final FlexibleAugerPortBlockEntity port) {
            port.getDocking().remapCoupled(oldPos, newPos);
        }
    }

    @Override
    public VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
        return SHAPE.get(state.getValue(FACING));
    }

    @Override
    public VoxelShape getSubLevelCollisionShape(final BlockGetter level, final BlockState state) {
        return COLLIDER.get(state.getValue(FACING));
    }

    @Override
    public Class<FlexibleAugerConnectorBlockEntity> getBlockEntityClass() {
        return FlexibleAugerConnectorBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends FlexibleAugerConnectorBlockEntity> getBlockEntityType() {
        return HoseBlockEntities.FLEXIBLE_AUGER_CONNECTOR.get();
    }
}
