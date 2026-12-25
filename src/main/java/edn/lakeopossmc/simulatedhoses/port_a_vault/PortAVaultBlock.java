package edn.lakeopossmc.simulatedhoses.port_a_vault;

import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.content.kinetics.base.HorizontalKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import edn.lakeopossmc.simulatedhoses.HoseBlockEntities;
import edn.lakeopossmc.simulatedhoses.HoseDataComponents;
import edn.lakeopossmc.simulatedhoses.compat.HoseDyeing;
import net.createmod.catnip.math.VoxelShaper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;


// --- PORT-A-VAULT --- //
public class PortAVaultBlock extends HorizontalKineticBlock implements IBE<PortAVaultBlockEntity>, SimpleWaterloggedBlock {
    public static final Property<Direction> FACING = HORIZONTAL_FACING;
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    public static final BooleanProperty FROG = BooleanProperty.create("frog");
    public static final EnumProperty<VaultDye> COLOR = EnumProperty.create("color", VaultDye.class);

    private static final VoxelShaper SHAPE = VoxelShaper.forHorizontal(Shapes.or(
            Block.box(4, 0, 4, 12, 2, 12),
            Block.box(3.5, 2, 3.5, 12.5, 5, 12.5),
            Block.box(3, 5, 3, 13, 12, 13),
            Block.box(4, 12, 4, 12, 16, 12),
            Block.box(5, 3, 2, 11, 13, 4),
            Block.box(2.5, 3, 4.5, 3.5, 11, 11.5),
            Block.box(13, 6, 6.5, 14, 11, 9.5)
    ), Direction.NORTH);
    private static final VoxelShaper FROG_SHAPE = VoxelShaper.forHorizontal(Shapes.or(
            SHAPE.get(Direction.NORTH),
            Block.box(4, 12, 4, 12, 18, 12)
    ), Direction.NORTH);

    public PortAVaultBlock(final Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(WATERLOGGED, false).setValue(POWERED, false).setValue(OPEN, false).setValue(COLOR, VaultDye.NONE).setValue(FROG, false));
    }

    @Override
    protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(WATERLOGGED, POWERED, OPEN, COLOR, FROG);
    }

    //#region // --- KINETICS --- //
    @Override
    public Direction.Axis getRotationAxis(final BlockState state) {
        return Direction.Axis.Y;
    }

    @Override
    public boolean hasShaftTowards(final LevelReader level, final BlockPos pos, final BlockState state, final Direction face) {
        return face == Direction.DOWN;
    }

    @Override
    public Class<PortAVaultBlockEntity> getBlockEntityClass() {
        return PortAVaultBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends PortAVaultBlockEntity> getBlockEntityType() {
        return HoseBlockEntities.PORT_A_VAULT.get();
    }
    //#endregion

    //#region // --- PLACING --- //
    @Override
    public @Nullable BlockState getStateForPlacement(final BlockPlaceContext context) {
        final FluidState fluid = context.getLevel().getFluidState(context.getClickedPos());
        return this.defaultBlockState()
                .setValue(FACING, context.getHorizontalDirection())
                .setValue(WATERLOGGED, fluid.getType() == Fluids.WATER)
                .setValue(POWERED, context.getLevel().hasNeighborSignal(context.getClickedPos()))
                .setValue(FROG, VaultLogisticsUpgradeItem.installed(context.getItemInHand()
                        .getOrDefault(HoseDataComponents.VAULT_UPGRADES.get(), VaultUpgrades.EMPTY)));
    }

    @Override
    protected void neighborChanged(final BlockState state, final Level level, final BlockPos pos, final Block neighborBlock,
                                   final BlockPos neighborPos, final boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighborBlock, neighborPos, movedByPiston);
        if (level.isClientSide) {
            return;
        }
        final boolean powered = level.hasNeighborSignal(pos);
        if (state.getValue(POWERED) != powered) {
            level.setBlock(pos, state.setValue(POWERED, powered), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected BlockState updateShape(final BlockState state, final Direction direction, final BlockState neighborState,
                                     final LevelAccessor level, final BlockPos pos, final BlockPos neighborPos) {
        if (state.getValue(WATERLOGGED)) {
            level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }

    @Override
    protected FluidState getFluidState(final BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }
    //#endregion

    //#region // --- DYEING & HATCH --- //
    @Override
    protected ItemInteractionResult useItemOn(final ItemStack stack, final BlockState state, final Level level, final BlockPos pos,
                                              final Player player, final InteractionHand hand, final BlockHitResult hit) {
        if (onHatch(state, pos, hit) && !stack.isEmpty() && level.getBlockEntity(pos) instanceof final PortAVaultBlockEntity vault && vault.isHatchOpen()) {
            return this.useHatch(stack, level, pos, player);
        }
        if (!HoseDyeing.isLoaded() || !(stack.getItem() instanceof final DyeItem dye)) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        final VaultDye color = VaultDye.of(dye.getDyeColor());
        if (color == null || state.getValue(COLOR) == color) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide) {
            level.setBlockAndUpdate(pos, state.setValue(COLOR, color));
            if (!player.hasInfiniteMaterials()) {
                stack.shrink(1);
            }
            level.playSound(null, pos, SoundEvents.DYE_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(final BlockState state, final Level level, final BlockPos pos, final Player player, final BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (player instanceof final ServerPlayer serverPlayer && level.getBlockEntity(pos) instanceof final PortAVaultBlockEntity vault) {
            if (player.isShiftKeyDown() && player.getItemBySlot(EquipmentSlot.CHEST).isEmpty()) {
                this.equip(state, level, pos, serverPlayer, vault);
                return InteractionResult.CONSUME;
            }
            if (!vault.mayOpen(player)) {
                player.displayClientMessage(Component.translatable("simulatedhoses.gui.port_a_vault.locked_message"), true);
                return InteractionResult.CONSUME;
            }
            serverPlayer.openMenu(vault, buffer -> PortAVaultMenu.writeOpening(buffer, vault, player));
        }
        return InteractionResult.CONSUME;
    }

    public static void tryEquip(final ServerPlayer player, final BlockPos pos) {
        final Level level = player.level();
        final BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof final PortAVaultBlock block) || !player.canInteractWithBlock(pos, 1.0)
                || !player.getMainHandItem().isEmpty() || !player.getItemBySlot(EquipmentSlot.CHEST).isEmpty()
                || !(level.getBlockEntity(pos) instanceof final PortAVaultBlockEntity vault)) {
            return;
        }
        block.equip(state, level, pos, player, vault);
    }

    private void equip(final BlockState state, final Level level, final BlockPos pos, final ServerPlayer player, final PortAVaultBlockEntity vault) {
        if (vault.settings().ownerPickup() && !vault.mayAdministrate(player)) {
            player.displayClientMessage(Component.translatable("simulatedhoses.gui.port_a_vault.pickup_denied"), true);
            return;
        }
        final ItemStack stack = new ItemStack(this);
        stack.applyComponents(vault.collectComponents());
        PortAVaultItem.withColor(stack, state.getValue(COLOR));
        for (final ServerPlayer viewer : player.server.getPlayerList().getPlayers()) {
            if (viewer.containerMenu instanceof final PortAVaultMenu menu && menu.isFor(vault)) {
                viewer.closeContainer();
            }
        }
        level.setBlock(pos, state.getValue(WATERLOGGED) ? Fluids.WATER.defaultFluidState().createLegacyBlock() : Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        level.gameEvent(player, GameEvent.BLOCK_DESTROY, pos);
        player.setItemSlot(EquipmentSlot.CHEST, stack);
    }

    private ItemInteractionResult useHatch(final ItemStack stack, final Level level, final BlockPos pos, final Player player) {
        if (level.isClientSide || player instanceof FakePlayer) {
            return ItemInteractionResult.SUCCESS;
        }
        if (!(level.getBlockEntity(pos) instanceof final PortAVaultBlockEntity vault)) {
            return ItemInteractionResult.FAIL;
        }
        return switch (VaultHatch.deposit(player, stack, vault)) {
            case PASS -> ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            case DEPOSITED -> {
                vault.hatchUsed();
                AllSoundEvents.ITEM_HATCH.playOnServer(level, pos);
                yield ItemInteractionResult.SUCCESS;
            }
            default -> ItemInteractionResult.SUCCESS;
        };
    }

    private static boolean onHatch(final BlockState state, final BlockPos pos, final BlockHitResult hit) {
        final Vec3 local = hit.getLocation().subtract(Vec3.atLowerCornerOf(pos));
        final double x;
        final double z;
        switch (state.getValue(FACING)) {
            case EAST -> {
                x = local.z;
                z = 1 - local.x;
            }
            case SOUTH -> {
                x = 1 - local.x;
                z = 1 - local.z;
            }
            case WEST -> {
                x = 1 - local.z;
                z = local.x;
            }
            default -> {
                x = local.x;
                z = local.z;
            }
        }
        final double px = x * 16;
        final double py = local.y * 16;
        final double pz = z * 16;
        return px <= 3.51 && py >= 2.99 && py <= 11.01 && pz >= 4.49 && pz <= 11.51;
    }

    @Override
    public void setPlacedBy(final Level level, final BlockPos pos, final BlockState state, @Nullable final LivingEntity placer, final ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && placer instanceof final Player player && level.getBlockEntity(pos) instanceof final PortAVaultBlockEntity vault
                && vault.owner() == null) {
            vault.setOwner(player.getUUID());
        }
    }

    @Override
    public ItemStack getCloneItemStack(final LevelReader level, final BlockPos pos, final BlockState state) {
        return PortAVaultItem.withColor(super.getCloneItemStack(level, pos, state), state.getValue(COLOR));
    }
    //#endregion

    //#region // --- SHAPE --- //
    @Override
    protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
        return (state.getValue(FROG) ? FROG_SHAPE : SHAPE).get(state.getValue(FACING));
    }

    @Override
    protected boolean isPathfindable(final BlockState state, final PathComputationType type) {
        return false;
    }
    //#endregion
}
