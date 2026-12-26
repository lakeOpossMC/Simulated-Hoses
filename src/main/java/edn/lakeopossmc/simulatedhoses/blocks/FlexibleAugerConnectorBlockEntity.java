package edn.lakeopossmc.simulatedhoses.blocks;

import com.simibubi.create.content.kinetics.base.IRotate;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.util.LevelAccelerator;
import dev.simulated_team.simulated.content.blocks.auger_shaft.AugerInventory;
import dev.simulated_team.simulated.content.blocks.auger_shaft.AugerShaftBlockEntity;
import dev.simulated_team.simulated.content.blocks.auger_shaft.BlockHarvester;
import dev.simulated_team.simulated.content.blocks.auger_shaft.ItemReciever;
import dev.simulated_team.simulated.content.blocks.auger_shaft.auger_groups.AugerDistributor;
import dev.simulated_team.simulated.util.SimDirectionUtil;
import edn.lakeopossmc.simulatedhoses.auger.AugerSlot;
import edn.lakeopossmc.simulatedhoses.auger.AugerStress;
import edn.lakeopossmc.simulatedhoses.auger.FlexibleAuger;
import edn.lakeopossmc.simulatedhoses.auger.FlexibleAugers;
import edn.lakeopossmc.simulatedhoses.client.KineticHum;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Clearable;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

// --- FLEXIBLE AUGER CONNECTOR BLOCK ENTITY --- //
public class FlexibleAugerConnectorBlockEntity extends KineticBlockEntity implements ItemReciever, Clearable {
    private static final double ATTACHMENT_OFFSET = 7.0 / 16.0 - 0.5;

    private static final Map<Level, Set<FlexibleAugerConnectorBlockEntity>> LOADED = new WeakHashMap<>();

    @Nullable
    private BlockPos dockPos;
    private int lineSegments;
    private boolean sendSegments;
    private boolean stressRefreshed;
    private int dockMissingTicks;

    private static final int EXTRACT_AMOUNT = 16;
    private static final int ACTOR_SLOTS = 8;
    private final AugerSlot slot = new AugerSlot();
    private final ItemStackHandler actorInventory = new ItemStackHandler(ACTOR_SLOTS) {
        @Override
        protected void onContentsChanged(final int index) {
            FlexibleAugerConnectorBlockEntity.this.setChanged();
        }
    };
    @Nullable
    private AugerDistributor attachedGroup;
    @Nullable
    private LevelAccelerator accelerator;

    public FlexibleAugerConnectorBlockEntity(final BlockEntityType<?> type, final BlockPos pos, final BlockState state) {
        super(type, pos, state);
        this.setLazyTickRate(20);
    }

    public static Iterable<FlexibleAugerConnectorBlockEntity> loaded(final Level level) {
        final Set<FlexibleAugerConnectorBlockEntity> set = LOADED.get(level);
        return set == null ? List.of() : List.copyOf(set);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level.isClientSide) {
            return;
        }
        LOADED.computeIfAbsent(this.level, $ -> Collections.newSetFromMap(new WeakHashMap<>())).add(this);
        if (!this.stressRefreshed) {
            this.stressRefreshed = true;
            this.refreshStress();
        }
        if (this.sendSegments) {
            this.sendSegments = false;
            this.sendData();
        }
        // * Forget a port that was broken or let go while this was unloaded
        if (this.dockPos != null && this.level.isLoaded(this.dockPos) && this.getDock() == null) {
            if (++this.dockMissingTicks >= ConnectorDocking.PARTNER_GRACE) {
                final BlockPos was = this.dockPos;
                KineticLinks.beforeUnlink(this.level, this.worldPosition);
                this.setDockPos(null);
                KineticLinks.relink(this.level, this.worldPosition, was);
            }
        } else {
            this.dockMissingTicks = 0;
        }
        this.moveItems((ServerLevel) this.level);
    }

    public Direction getFacing() {
        return this.getBlockState().getValue(FlexibleAugerConnectorBlock.FACING);
    }

    //#region // --- STRESS --- //
    @Override
    public float calculateStressApplied() {
        if (this.level instanceof final ServerLevel serverLevel) {
            final FlexibleAuger auger = FlexibleAugers.get(serverLevel).at(this.worldPosition);
            final int segments = auger != null ? auger.segments : 0;
            if (segments != this.lineSegments) {
                this.lineSegments = segments;
                this.sendSegments = true;
            }
        }
        final float impact = (float) (super.calculateStressApplied() + this.lineSegments / 2.0 * AugerStress.segment());
        this.lastStressApplied = impact;
        return impact;
    }

    public void refreshStress() {
        if (this.hasNetwork()) {
            this.getOrCreateNetwork().updateStressFor(this, this.calculateStressApplied());
        }
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void tickAudio() {
        KineticHum.block(this.level, this.worldPosition, this.getSpeed());
    }

    @Override
    public boolean addToGoggleTooltip(final List<Component> tooltip, final boolean isPlayerSneaking) {
        return false;
    }
    //#endregion

    //#region // --- THE AUGER END --- //
    public boolean flowsAway() {
        return this.getSpeed() * this.getFacing().getAxisDirection().getStep() > 0.0F;
    }

    public Vec3 getAttachmentPoint() {
        final Direction facing = this.getFacing();
        return Vec3.atCenterOf(this.worldPosition).add(facing.getStepX() * ATTACHMENT_OFFSET, facing.getStepY() * ATTACHMENT_OFFSET, facing.getStepZ() * ATTACHMENT_OFFSET);
    }
    //#endregion

    //#region // --- AS AN AUGER SHAFT --- //
    @Nullable
    private FlexibleAuger openEnd(final ServerLevel level) {
        if (this.isHeld() || this.getMatedConnector() != null || this.getSpeed() == 0.0F) {
            return null;
        }
        return FlexibleAugers.get(level).at(this.worldPosition);
    }

    private void moveItems(final ServerLevel level) {
        final FlexibleAuger auger = this.openEnd(level);
        if (auger == null) {
            this.slot.reset();
            this.handOver(level);
            return;
        }
        final boolean pulling = this.flowsAway();
        if (pulling && this.slot.isEmpty()) {
            this.extract(level);
        }
        if (!this.slot.advance(AugerSlot.itemSpeed(this.getSpeed()))) {
            return;
        }
        final ItemStack before = this.slot.getStack();
        final int count = before.getCount();
        if (pulling) {
            this.slot.setStack(auger.receive(level, this.worldPosition, before));
        } else {
            final FlangeTarget augerAt = this.augerAtFlange(level);
            final IItemHandler inventory = augerAt == null ? this.getFlangeInventory(level) : null;
            if (augerAt != null) {
                this.slot.setStack(this.pushIntoAuger(level, augerAt, before));
            } else if (inventory != null) {
                this.slot.setStack(ItemHandlerHelper.insertItem(inventory, before, false));
            }
        }
        if (this.slot.getStack().getCount() != count) {
            this.setChanged();
        }
    }

    private void handOver(final ServerLevel level) {
        final ItemStack carried = this.slot.getStack();
        if (carried.isEmpty() || !this.isHeld() || this.getSpeed() == 0.0F) {
            return;
        }
        final int count = carried.getCount();
        if (this.flowsAway()) {
            final FlexibleAuger auger = FlexibleAugers.get(level).at(this.worldPosition);
            if (auger != null) {
                this.slot.setStack(auger.receive(level, this.worldPosition, carried));
            }
        } else {
            final FlexibleAugerPortBlockEntity port = this.getDock();
            if (port != null) {
                this.slot.setStack(port.acceptFromLine(carried));
            }
        }
        if (this.slot.getStack().getCount() != count) {
            this.setChanged();
        }
    }

    private void extract(final ServerLevel level) {
        int largest = -1;
        for (int i = 0; i < this.actorInventory.getSlots(); i++) {
            final ItemStack stack = this.actorInventory.getStackInSlot(i);
            if (!stack.isEmpty() && (largest < 0 || this.actorInventory.getStackInSlot(largest).getCount() < stack.getCount())) {
                largest = i;
            }
        }
        if (largest >= 0) {
            final ItemStack taken = this.actorInventory.extractItem(largest, this.actorInventory.getStackInSlot(largest).getCount(), false);
            final ItemStack left = this.slot.insert(taken);
            if (!left.isEmpty()) {
                this.actorInventory.insertItem(largest, left, false);
            }
        }
        if (!this.slot.isEmpty()) {
            this.setChanged();
            return;
        }
        final FlangeTarget augerAt = this.augerAtFlange(level);
        if (augerAt != null) {
            this.pullFromAuger(level, augerAt);
            return;
        }
        final IItemHandler inventory = this.getFlangeInventory(level);
        if (inventory == null) {
            return;
        }
        for (int i = 0; i < inventory.getSlots(); i++) {
            if (inventory.extractItem(i, EXTRACT_AMOUNT, true).isEmpty()) {
                continue;
            }
            this.slot.setStack(inventory.extractItem(i, EXTRACT_AMOUNT, false));
            this.setChanged();
            return;
        }
    }

    //#region // --- AUGERS AT THE FLANGE --- //
    @Nullable
    private FlangeTarget augerAtFlange(final ServerLevel level) {
        final FlangeTarget target = this.findFlangeTarget(level, pos -> level.getBlockEntity(pos) instanceof AugerShaftBlockEntity
                || level.getBlockEntity(pos) instanceof FlexibleAugerPortBlockEntity);
        if (target == null) {
            return null;
        }
        if (level.getBlockEntity(target.pos()) instanceof final FlexibleAugerPortBlockEntity port
                && FlexibleAugerPortBlock.getInventorySide(port.getBlockState()) != target.side()) {
            return null;
        }
        return target;
    }

    private ItemStack pushIntoAuger(final ServerLevel level, final FlangeTarget target, final ItemStack stack) {
        final BlockEntity be = level.getBlockEntity(target.pos());
        if (be instanceof final AugerShaftBlockEntity shaft) {
            return FlexibleAugerPortBlockEntity.augerFlow(shaft) == target.side() ? stack : shaft.getInventory().insertSlot(stack, 0, false);
        }
        if (be instanceof final FlexibleAugerPortBlockEntity port) {
            return port.acceptFromRear(stack);
        }
        return stack;
    }

    private void pullFromAuger(final ServerLevel level, final FlangeTarget target) {
        if (!(level.getBlockEntity(target.pos()) instanceof final AugerShaftBlockEntity shaft) || FlexibleAugerPortBlockEntity.augerFlow(shaft) != target.side()) {
            return;
        }
        final AugerInventory inventory = shaft.getInventory();
        if (inventory.isEmpty()) {
            return;
        }
        final ItemStack taken = inventory.extractSlot(0, inventory.getItem(0).getCount(), false);
        final ItemStack left = this.slot.insert(taken);
        if (!left.isEmpty()) {
            inventory.insertSlot(left, 0, false);
        }
        this.setChanged();
    }

    public ItemStack acceptAtFlange(final ItemStack stack) {
        if (this.getSpeed() == 0.0F || !this.flowsAway() || !(this.level instanceof final ServerLevel level) || this.openEnd(level) == null) {
            return stack;
        }
        final int count = stack.getCount();
        final ItemStack left = this.slot.insert(stack);
        if (left.getCount() != count) {
            this.setChanged();
        }
        return left;
    }
    //#endregion

    public ItemStack acceptFromLine(final ItemStack stack) {
        if (this.isHeld() || this.getSpeed() == 0.0F || this.flowsAway()) {
            return stack;
        }
        final int count = stack.getCount();
        final ItemStack left = this.slot.insert(stack);
        if (left.getCount() != count) {
            this.setChanged();
        }
        return left;
    }

    private record FlangeTarget(BlockPos pos, Direction side) {
    }

    @Nullable
    private FlangeTarget findFlangeTarget(final ServerLevel level, final java.util.function.Predicate<BlockPos> wanted) {
        final Direction flange = this.getFlangeDirection();
        final Vec3 beyond = Vec3.atCenterOf(this.worldPosition).add(flange.getStepX() * 0.75, flange.getStepY() * 0.75, flange.getStepZ() * 0.75);
        final SubLevel own = Sable.HELPER.getContaining(this);

        final Vector3d worldFlange = new Vector3d(flange.getStepX(), flange.getStepY(), flange.getStepZ());
        if (own != null) {
            own.logicalPose().orientation().transform(worldFlange);
        }
        return Sable.HELPER.runIncludingSubLevels(level, beyond, true, own, (final SubLevel grid, final BlockPos pos) -> {
            if (!level.isLoaded(pos) || !wanted.test(pos)) {
                return null;
            }
            final Vector3d local = new Vector3d(worldFlange);
            if (grid != null) {
                grid.logicalPose().orientation().transformInverse(local);
            }
            return new FlangeTarget(pos, Direction.getNearest(local.x, local.y, local.z).getOpposite());
        });
    }

    @Nullable
    private IItemHandler getFlangeInventory(final ServerLevel level) {
        // * Only whether there's an inventory there at all
        final FlangeTarget target = this.findFlangeTarget(level, pos -> hasInventory(level, pos));
        if (target == null) {
            return null;
        }
        return level.getCapability(Capabilities.ItemHandler.BLOCK, target.pos(), target.side());
    }

    private static boolean hasInventory(final Level level, final BlockPos pos) {
        if (level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null) != null) {
            return true;
        }
        for (final Direction side : Direction.values()) {
            if (level.getCapability(Capabilities.ItemHandler.BLOCK, pos, side) != null) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        if (this.level instanceof final ServerLevel level && this.isActive()) {
            this.refreshActors(level);
        }
    }

    private void refreshActors(final ServerLevel level) {
        if (this.accelerator == null) {
            this.accelerator = new LevelAccelerator(level);
        }
        final FlangeTarget target = this.findFlangeTarget(level, pos -> level.getBlockEntity(pos) instanceof BlockHarvester);
        if (target != null && level.getBlockEntity(target.pos()) instanceof final BlockHarvester harvester) {
            if (this.attachedGroup != null) {
                this.attachedGroup.removeReceiver(this);
            }
            final AugerDistributor distributor = harvester.simulated$getAssociatedDistributor();
            this.attachedGroup = distributor != null ? distributor : new AugerDistributor();
            this.attachedGroup.addReceiver(this);
            this.attachedGroup.gatherAndAssociateHarvesters(SimDirectionUtil.getSurroundingDirections(target.side().getAxis()), target.pos(), level, this.accelerator);
        }
        this.accelerator.clearCache();
    }

    @Override
    public ItemStack onRecieveItem(final ItemStack item, final BlockPos fromPos) {
        if (!this.isSpeedRequirementFulfilled() || this.isOverStressed()) {
            return item;
        }
        return ItemHandlerHelper.insertItemStacked(this.actorInventory, item, false);
    }

    @Override
    public boolean removed() {
        return this.isRemoved();
    }

    @Override
    public boolean isActive() {
        return this.level instanceof final ServerLevel level && this.flowsAway() && this.openEnd(level) != null;
    }

    @Override
    public void destroy() {
        if (this.level instanceof final ServerLevel level) {
            Containers.dropItemStack(level, this.worldPosition.getX(), this.worldPosition.getY(), this.worldPosition.getZ(), this.slot.getStack());
            this.slot.setStack(ItemStack.EMPTY);
            for (int i = 0; i < this.actorInventory.getSlots(); i++) {
                Containers.dropItemStack(level, this.worldPosition.getX(), this.worldPosition.getY(), this.worldPosition.getZ(),
                        this.actorInventory.extractItem(i, Integer.MAX_VALUE, false));
            }
        }
        super.destroy();
    }
    //#endregion

    //#region // --- DOCKING --- //
    @Nullable
    public FunnelAttachmentBlockEntity getAttachment() {
        if (this.level == null) {
            return null;
        }
        final Direction flange = this.getFlangeDirection();
        return this.level.getBlockEntity(this.worldPosition.relative(flange)) instanceof final FunnelAttachmentBlockEntity attachment
                && attachment.getFacing() == flange ? attachment : null;
    }

    public boolean hasAttachment() {
        return this.getAttachment() != null;
    }

    public Direction getFlangeDirection() {
        return this.getFacing().getOpposite();
    }

    public Vec3 getFlangePosition() {
        final Direction flange = this.getFlangeDirection();
        return Vec3.atCenterOf(this.worldPosition).add(flange.getStepX() * 0.5, flange.getStepY() * 0.5, flange.getStepZ() * 0.5);
    }

    public Vector3d worldFlangePosition() {
        final Vec3 local = this.getFlangePosition();
        return Sable.HELPER.projectOutOfSubLevel(this.level, new Vector3d(local.x, local.y, local.z));
    }

    @Nullable
    public BlockPos getDockPos() {
        return this.dockPos;
    }

    public boolean isHeld() {
        return this.dockPos != null;
    }

    public void setDockPos(@Nullable final BlockPos pos) {
        this.dockPos = pos;
        this.setChanged();
    }

    public boolean isSettled() {
        if (this.dockPos == null) {
            return true;
        }
        final FlexibleAugerPortBlockEntity port = this.getDock();
        return port != null && port.getDocking().isHolding();
    }

    @Nullable
    public FlexibleAugerConnectorBlockEntity getMatedConnector() {
        if (this.level == null || this.dockPos != null || this instanceof final MagneticAugerConnectorBlockEntity magnet && magnet.isCoupled()) {
            return null;
        }
        final Direction flange = this.getFlangeDirection();
        final BlockPos front = this.worldPosition.relative(flange);
        if (!this.level.isLoaded(front) || !(this.level.getBlockEntity(front) instanceof final FlexibleAugerConnectorBlockEntity other) || other.isRemoved()
                || other.getFlangeDirection() != flange.getOpposite() || other.getDockPos() != null
                || other instanceof final MagneticAugerConnectorBlockEntity magnet && magnet.isCoupled()) {
            return null;
        }
        return other;
    }

    @Nullable
    public FlexibleAugerPortBlockEntity getDock() {
        if (this.dockPos == null || this.level == null || !this.level.isLoaded(this.dockPos)) {
            return null;
        }
        if (this.level.getBlockEntity(this.dockPos) instanceof final FlexibleAugerPortBlockEntity port
                && this.worldPosition.equals(port.getCoupledConnectorPos())) {
            return port;
        }
        return null;
    }
    //#endregion

    //#region // --- KINETICS --- //
    @Nullable
    public BlockPos getLinkedConnectorPos() {
        if (!(this.level instanceof final ServerLevel serverLevel)) {
            return null;
        }
        final FlexibleAuger auger = FlexibleAugers.get(serverLevel).at(this.worldPosition);
        if (auger == null) {
            return null;
        }
        return auger.start.equals(this.worldPosition) ? auger.end : auger.start;
    }

    @Override
    public List<BlockPos> addPropagationLocations(final IRotate block, final BlockState state, final List<BlockPos> neighbours) {
        super.addPropagationLocations(block, state, neighbours);
        final BlockPos linked = this.getLinkedConnectorPos();
        if (linked != null && this.level.isLoaded(linked)) {
            neighbours.add(linked);
        }
        if (this.dockPos != null && this.level.isLoaded(this.dockPos)) {
            neighbours.add(this.dockPos);
        }
        return neighbours;
    }

    @Override
    public float propagateRotationTo(final KineticBlockEntity target, final BlockState stateFrom, final BlockState stateTo, final BlockPos diff,
                                     final boolean connectedViaAxes, final boolean connectedViaCogs) {
        if (target instanceof final FlexibleAugerConnectorBlockEntity other && other.getBlockPos().equals(this.getLinkedConnectorPos())) {
            return -this.getFacing().getAxisDirection().getStep() * other.getFacing().getAxisDirection().getStep();
        }
        if (target instanceof final FlexibleAugerPortBlockEntity port && target.getBlockPos().equals(this.dockPos)
                && this.worldPosition.equals(port.getCoupledConnectorPos())) {
            return 1.0F;
        }
        return 0.0F;
    }
    //#endregion

    @Override
    protected void write(final CompoundTag tag, final HolderLookup.Provider registries, final boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (this.dockPos != null) {
            tag.put("Dock", NbtUtils.writeBlockPos(this.dockPos));
        }
        tag.putInt("LineSegments", this.lineSegments);
        if (!clientPacket) {
            tag.put("Carrying", this.slot.save(registries, true));
            tag.put("ActorInventory", this.actorInventory.serializeNBT(registries));
        }
    }

    @Override
    protected void read(final CompoundTag tag, final HolderLookup.Provider registries, final boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        this.dockPos = tag.contains("Dock") ? NbtUtils.readBlockPos(tag, "Dock").orElse(null) : null;
        this.lineSegments = tag.getInt("LineSegments");
        if (!clientPacket) {
            this.slot.load(tag.getCompound("Carrying"), registries, true);
            if (tag.contains("ActorInventory")) {
                this.actorInventory.deserializeNBT(registries, tag.getCompound("ActorInventory"));
            }
        }
    }

    @Override
    public void invalidate() {
        super.invalidate();
        final Set<FlexibleAugerConnectorBlockEntity> set = this.level != null ? LOADED.get(this.level) : null;
        if (set != null) {
            set.remove(this);
        }
    }

    @Override
    public void clearContent() {
        this.slot.setStack(ItemStack.EMPTY);
        for (int i = 0; i < this.actorInventory.getSlots(); i++) {
            this.actorInventory.setStackInSlot(i, ItemStack.EMPTY);
        }
    }
}
