package edn.lakeopossmc.simulatedhoses.blocks;

import com.simibubi.create.content.kinetics.base.IRotate;
import com.simibubi.create.content.kinetics.base.KineticBlock;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticEffectHandler;
import dev.ryanhcode.sable.util.LevelAccelerator;
import dev.simulated_team.simulated.content.blocks.auger_shaft.BlockHarvester;
import dev.simulated_team.simulated.content.blocks.auger_shaft.AugerInventory;
import dev.simulated_team.simulated.content.blocks.auger_shaft.AugerShaftBlock;
import dev.simulated_team.simulated.content.blocks.auger_shaft.AugerShaftBlockEntity;
import dev.simulated_team.simulated.content.blocks.auger_shaft.ItemReciever;
import dev.simulated_team.simulated.content.blocks.auger_shaft.auger_groups.AugerDistributor;
import dev.simulated_team.simulated.content.particle.AugerIndicatorParticleData;
import dev.simulated_team.simulated.util.SimDirectionUtil;
import edn.lakeopossmc.simulatedhoses.auger.AugerSlot;
import edn.lakeopossmc.simulatedhoses.auger.FlexibleAuger;
import edn.lakeopossmc.simulatedhoses.auger.FlexibleAugers;
import edn.lakeopossmc.simulatedhoses.client.KineticHum;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Clearable;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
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

import java.util.List;

// --- FLEXIBLE AUGER PORT BLOCK ENTITY --- //
public class FlexibleAugerPortBlockEntity extends KineticBlockEntity implements ConnectorDock, ItemReciever, PairablePort, Clearable {
    private static final double PORT_SURFACE = 18.0 / 16.0 - 0.5;
    private static final float EXTENDER_RETRACT = 2.0F;
    private static final float PORT_RETRACT = 1.9F;
    private static final float PORT_SHAFT_EASE = 0.12F;

    private static final int EXTRACT_AMOUNT = 16;
    private static final int ACTOR_SLOTS = 8;

    private final ConnectorDocking docking = new ConnectorDocking(this, this::getFacing, this::isRetracted,
            PORT_SURFACE, EXTENDER_RETRACT, PORT_RETRACT);
    private final PortPairing pairing = new PortPairing(this);

    {
        this.docking.setSearchBlocked(this.pairing::isPaired);
    }

    private final AugerSlot slot = new AugerSlot();
    private final ItemStackHandler actorInventory = new ItemStackHandler(ACTOR_SLOTS) {
        @Override
        protected void onContentsChanged(final int index) {
            FlexibleAugerPortBlockEntity.this.notifyUpdate();
        }
    };
    @Nullable
    private AugerDistributor attachedGroup;
    @Nullable
    private LevelAccelerator accelerator;

    private float portShaftAngle;
    private float portShaftAnglePrevious;
    private float portShaftSpin = 1.0F;

    public FlexibleAugerPortBlockEntity(final BlockEntityType<?> type, final BlockPos pos, final BlockState state) {
        super(type, pos, state);
        this.effects = new PortEffects(this);
        this.setLazyTickRate(20);
    }

    //#region // --- ROTATION INDICATORS --- //
    private static final class PortEffects extends KineticEffectHandler {
        private static final double PORT_SHAFT_CENTER = 17.5 / 16.0 - 0.5;
        private static final int ARMS = 3;
        private static final int PER_ARM = 20;
        private static final int LIFESPAN = 10;

        private final FlexibleAugerPortBlockEntity port;

        private PortEffects(final FlexibleAugerPortBlockEntity port) {
            super(port);
            this.port = port;
        }

        @Override
        public void spawnRotationIndicators() {
            final Level level = this.port.level;
            final float speed = this.port.getSpeed();
            if (speed == 0.0F || level == null || !(this.port.getBlockState().getBlock() instanceof final KineticBlock block)) {
                return;
            }
            final Direction facing = this.port.getFacing();
            final Direction flow = this.port.getMode() == Mode.PUSHING ? facing.getOpposite() : facing;
            final Vec3 at = Vec3.atCenterOf(this.port.worldPosition)
                    .add(facing.getStepX() * PORT_SHAFT_CENTER, facing.getStepY() * PORT_SHAFT_CENTER, facing.getStepZ() * PORT_SHAFT_CENTER);
            final IRotate.SpeedLevel speedLevel = IRotate.SpeedLevel.of(speed);
            final int particleSpeed = speedLevel.getParticleSpeed() * (int) Math.signum(speed);

            for (int arm = 0; arm < ARMS; arm++) {
                final AugerIndicatorParticleData particle = new AugerIndicatorParticleData(speedLevel.getColor(), particleSpeed,
                        block.getParticleInitialRadius(), block.getParticleTargetRadius(), arm / (float) ARMS, LIFESPAN, flow);
                if (level instanceof final ServerLevel serverLevel) {
                    serverLevel.sendParticles(particle, at.x, at.y, at.z, PER_ARM, 0, 0, 0, 1);
                } else {
                    for (int i = 0; i < PER_ARM; i++) {
                        level.addParticle(particle, at.x, at.y, at.z, 0, 0, 0);
                    }
                }
            }
        }
    }

    private boolean observed;
    private int particleCooldown = OBSERVED_PARTICLE_INTERVAL;
    private static final int OBSERVED_PARTICLE_INTERVAL = 100;

    private void tickObservedParticles() {
        if (--this.particleCooldown < 0 && this.observed) {
            this.particleCooldown = OBSERVED_PARTICLE_INTERVAL;
            this.effects.spawnRotationIndicators();
        }
        this.observed = false;
    }
    //#endregion

    public Direction getFacing() {
        return this.getBlockState().getValue(FlexibleAugerPortBlock.FACING);
    }

    public boolean isRetracted() {
        return FlexibleAugerPortBlock.isRetracted(this.getBlockState());
    }

    @Override
    public void tick() {
        super.tick();
        this.docking.tick();
        if (this.level instanceof final ServerLevel serverLevel) {
            this.pairing.tick();
            this.moveItems(serverLevel);
        } else if (this.level != null) {
            this.tickPortShaft();
            this.tickObservedParticles();
        }
    }

    private void tickPortShaft() {
        final float target = this.isRetracted() ? 0.0F : 1.0F;
        this.portShaftSpin += (target - this.portShaftSpin) * PORT_SHAFT_EASE;
        if (Math.abs(target - this.portShaftSpin) < 0.001F) {
            this.portShaftSpin = target;
        }
        this.portShaftAnglePrevious = this.portShaftAngle;
        this.portShaftAngle += this.flowSpeed() * 0.3F * this.portShaftSpin;
        if (Math.abs(this.portShaftAngle) > 3600.0F) {
            final float wrap = this.portShaftAngle - this.portShaftAngle % 360.0F;
            this.portShaftAngle -= wrap;
            this.portShaftAnglePrevious -= wrap;
        }
    }

    private float flowSpeed() {
        final Mode mode = this.getMode();
        if (mode == Mode.IDLE) {
            return 0.0F;
        }
        final float along = Math.abs(this.getSpeed()) * this.getFacing().getAxisDirection().getStep();
        return mode == Mode.PULLING ? along : -along;
    }

    // * [radians]
    public float getPortShaftAngle(final float partialTicks) {
        return (float) Math.toRadians(this.portShaftAnglePrevious + (this.portShaftAngle - this.portShaftAnglePrevious) * partialTicks);
    }

    //#region // --- MOVING ITEMS --- //
    public enum Mode {
        PULLING, PUSHING, IDLE
    }

    public Mode getMode() {
        if (this.getSpeed() == 0.0F) {
            return Mode.IDLE;
        }
        final FlexibleAugerConnectorBlockEntity connector = this.docking.getCoupledConnector();
        if (connector != null) {
            return connector.flowsAway() ? Mode.PULLING : Mode.PUSHING;
        }
        return this.getSpeed() * this.getFacing().getAxisDirection().getStep() > 0.0F ? Mode.PULLING : Mode.PUSHING;
    }

    private void moveItems(final ServerLevel level) {
        final Mode mode = this.getMode();
        if (mode == Mode.IDLE) {
            this.slot.reset();
            return;
        }
        if (mode == Mode.PULLING && this.slot.isEmpty()) {
            this.extract(level);
        }
        if (!this.slot.advance(AugerSlot.itemSpeed(this.getSpeed()))) {
            return;
        }
        final ItemStack before = this.slot.getStack();
        final int count = before.getCount();
        if (mode == Mode.PULLING) {
            final FlexibleAugerConnectorBlockEntity connector = this.docking.getCoupledConnector();
            final FlexibleAuger auger = connector != null ? FlexibleAugers.get(level).at(connector.getBlockPos()) : null;
            if (auger != null) {
                this.slot.setStack(auger.receive(level, connector.getBlockPos(), before));
            } else if (this.pairing.getPaired() instanceof final FlexibleAugerPortBlockEntity paired) {
                this.slot.setStack(paired.acceptFromLine(before));
            }
        } else {
            final FlexibleAugerPortBlockEntity rearPort = this.rearPort();
            final FlexibleAugerConnectorBlockEntity rearConnector = rearPort == null ? this.rearConnector() : null;
            final AugerShaftBlockEntity auger = rearPort == null && rearConnector == null ? this.rearAuger() : null;
            if (rearPort != null) {
                this.slot.setStack(rearPort.acceptFromRear(before));
            } else if (rearConnector != null) {
                this.slot.setStack(rearConnector.acceptAtFlange(before));
            } else if (auger != null) {
                if (augerFlow(auger) != FlexibleAugerPortBlock.getInventorySide(this.getBlockState()).getOpposite()) {
                    this.slot.setStack(auger.getInventory().insertSlot(before, 0, false));
                }
            } else if (!this.isRearPowered()) {
                final IItemHandler inventory = this.getInventory();
                if (inventory != null) {
                    this.slot.setStack(ItemHandlerHelper.insertItem(inventory, before, false));
                }
            }
        }
        if (this.slot.getStack().getCount() != count) {
            this.notifyUpdate();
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
            this.notifyUpdate();
            return;
        }
        final AugerShaftBlockEntity auger = this.incomingAuger();
        if (auger != null) {
            final AugerInventory augerInventory = auger.getInventory();
            if (!augerInventory.isEmpty()) {
                final ItemStack taken = augerInventory.extractSlot(0, augerInventory.getItem(0).getCount(), false);
                final ItemStack left = this.slot.insert(taken);
                if (!left.isEmpty()) {
                    augerInventory.insertSlot(left, 0, false);
                }
                this.notifyUpdate();
            }
            return;
        }
        if (this.isRearPowered() || this.rearPort() != null || this.rearConnector() != null || this.rearAuger() != null) {
            return;
        }
        final IItemHandler inventory = this.getInventory();
        if (inventory == null) {
            return;
        }
        for (int i = 0; i < inventory.getSlots(); i++) {
            if (inventory.extractItem(i, EXTRACT_AMOUNT, true).isEmpty()) {
                continue;
            }
            this.slot.setStack(inventory.extractItem(i, EXTRACT_AMOUNT, false));
            this.notifyUpdate();
            return;
        }
    }

    @Nullable
    static Direction augerFlow(final AugerShaftBlockEntity auger) {
        if (auger.getSpeed() == 0.0F) {
            return null;
        }
        final Direction.AxisDirection flowing = auger.getSpeed() > 0.0F ? Direction.AxisDirection.POSITIVE : Direction.AxisDirection.NEGATIVE;
        return Direction.get(flowing, auger.getBlockState().getValue(AugerShaftBlock.AXIS));
    }

    @Nullable
    private AugerShaftBlockEntity rearAuger() {
        final Direction side = FlexibleAugerPortBlock.getInventorySide(this.getBlockState());
        return this.level.getBlockEntity(this.worldPosition.relative(side)) instanceof final AugerShaftBlockEntity auger ? auger : null;
    }

    @Nullable
    private FlexibleAugerConnectorBlockEntity rearConnector() {
        final Direction side = FlexibleAugerPortBlock.getInventorySide(this.getBlockState());
        return this.level.getBlockEntity(this.worldPosition.relative(side)) instanceof final FlexibleAugerConnectorBlockEntity connector
                && connector.getFlangeDirection() == side.getOpposite() ? connector : null;
    }

    @Nullable
    private AugerShaftBlockEntity incomingAuger() {
        final Direction front = this.getFacing();
        for (final Direction side : Direction.values()) {
            if (side == front) {
                continue;
            }
            if (this.level.getBlockEntity(this.worldPosition.relative(side)) instanceof final AugerShaftBlockEntity auger
                    && augerFlow(auger) == side.getOpposite()) {
                return auger;
            }
        }
        return null;
    }

    @Nullable
    private FlexibleAugerPortBlockEntity rearPort() {
        final Direction side = FlexibleAugerPortBlock.getInventorySide(this.getBlockState());
        if (this.level.getBlockEntity(this.worldPosition.relative(side)) instanceof final FlexibleAugerPortBlockEntity port
                && FlexibleAugerPortBlock.getInventorySide(port.getBlockState()) == side.getOpposite()) {
            return port;
        }
        return null;
    }

    public ItemStack acceptFromRear(final ItemStack stack) {
        if (this.getMode() != Mode.PULLING) {
            return stack;
        }
        final int count = stack.getCount();
        final ItemStack left = this.slot.insert(stack);
        if (left.getCount() != count) {
            this.notifyUpdate();
        }
        return left;
    }

    public ItemStack acceptFromLine(final ItemStack stack) {
        if (this.getMode() != Mode.PUSHING) {
            return stack;
        }
        final int count = stack.getCount();
        final ItemStack left = this.slot.insert(stack);
        if (left.getCount() != count) {
            this.notifyUpdate();
        }
        return left;
    }

    public boolean isRearPowered() {
        return this.getBlockState().getBlock() instanceof FlexibleAugerRearPortBlock;
    }

    @Nullable
    public IItemHandler getSideHandler(@Nullable final Direction side) {
        if (side == null) {
            return this.sideHandler;
        }
        final BlockState state = this.getBlockState();
        if (side == this.getFacing()) {
            return null;
        }
        if (this.isRearPowered() ? side.getAxis() == this.getFacing().getAxis()
                : state.getBlock() instanceof final IRotate rotate && side.getAxis() == rotate.getRotationAxis(state)) {
            return null;
        }
        return this.sideHandler;
    }

    private final IItemHandler sideHandler = new IItemHandler() {
        @Override
        public int getSlots() {
            return 1;
        }

        @Override
        public ItemStack getStackInSlot(final int index) {
            return FlexibleAugerPortBlockEntity.this.slot.getStack();
        }

        @Override
        public ItemStack insertItem(final int index, final ItemStack stack, final boolean simulate) {
            final ItemStack left = FlexibleAugerPortBlockEntity.this.slot.insert(stack, simulate);
            if (!simulate && left.getCount() != stack.getCount()) {
                FlexibleAugerPortBlockEntity.this.notifyUpdate();
            }
            return left;
        }

        @Override
        public ItemStack extractItem(final int index, final int amount, final boolean simulate) {
            final ItemStack carried = FlexibleAugerPortBlockEntity.this.slot.getStack();
            final int taken = Math.min(amount, carried.getCount());
            if (taken <= 0) {
                return ItemStack.EMPTY;
            }
            final ItemStack out = carried.copyWithCount(taken);
            if (!simulate) {
                carried.shrink(taken);
                if (carried.isEmpty()) {
                    FlexibleAugerPortBlockEntity.this.slot.setStack(ItemStack.EMPTY);
                }
                FlexibleAugerPortBlockEntity.this.notifyUpdate();
            }
            return out;
        }

        @Override
        public int getSlotLimit(final int index) {
            return 64;
        }

        @Override
        public boolean isItemValid(final int index, final ItemStack stack) {
            return true;
        }
    };

    // * The inventory behind the port
    @Nullable
    public IItemHandler getInventory() {
        final Direction side = FlexibleAugerPortBlock.getInventorySide(this.getBlockState());
        return this.level.getCapability(Capabilities.ItemHandler.BLOCK, this.worldPosition.relative(side), side.getOpposite());
    }
    //#endregion

    //#region // --- ACTORS --- //
    @Override
    public void lazyTick() {
        super.lazyTick();
        if (this.level instanceof final ServerLevel level && this.getSpeed() != 0.0F && this.getMode() == Mode.PULLING) {
            this.refreshActors(level);
        }
    }

    private void refreshActors(final ServerLevel level) {
        if (this.accelerator == null) {
            this.accelerator = new LevelAccelerator(level);
        }
        final Direction side = FlexibleAugerPortBlock.getInventorySide(this.getBlockState());
        final BlockPos behind = this.worldPosition.relative(side);
        if (!this.accelerator.getBlockState(behind).hasBlockEntity()) {
            this.accelerator.clearCache();
            return;
        }
        if (level.getBlockEntity(behind) instanceof final BlockHarvester harvester) {
            if (this.attachedGroup != null) {
                this.attachedGroup.removeReceiver(this);
            }
            final AugerDistributor distributor = harvester.simulated$getAssociatedDistributor();
            this.attachedGroup = distributor != null ? distributor : new AugerDistributor();
            this.attachedGroup.addReceiver(this);
        }
        if (this.attachedGroup != null) {
            this.attachedGroup.gatherAndAssociateHarvesters(SimDirectionUtil.getSurroundingDirections(side.getAxis()), behind, level, this.accelerator);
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
        return this.getSpeed() != 0.0F && this.getMode() == Mode.PULLING;
    }

    private int actorItemCount() {
        int count = 0;
        for (int i = 0; i < this.actorInventory.getSlots(); i++) {
            count += this.actorInventory.getStackInSlot(i).getCount();
        }
        return count;
    }
    //#endregion

    //#region // --- DOCKING --- //
    @Override
    public List<BlockPos> addPropagationLocations(final IRotate block, final BlockState state, final List<BlockPos> neighbours) {
        super.addPropagationLocations(block, state, neighbours);
        final BlockPos connector = this.docking.getCoupledPos();
        if (connector != null && this.level.isLoaded(connector)) {
            neighbours.add(connector);
        }
        final BlockPos paired = this.pairing.getPairedPos();
        if (paired != null && this.level.isLoaded(paired)) {
            neighbours.add(paired);
        }
        return neighbours;
    }

    @Override
    public float propagateRotationTo(final KineticBlockEntity target, final BlockState stateFrom, final BlockState stateTo, final BlockPos diff,
                                     final boolean connectedViaAxes, final boolean connectedViaCogs) {
        if (target instanceof final FlexibleAugerConnectorBlockEntity connector && target.getBlockPos().equals(this.docking.getCoupledPos())
                && this.worldPosition.equals(connector.getDockPos())) {
            return 1.0F;
        }
        if (target instanceof final FlexibleAugerPortBlockEntity paired && target.getBlockPos().equals(this.pairing.getPairedPos())
                && this.worldPosition.equals(paired.pairing.getPairedPos())) {
            return -(float) (this.getFacing().getAxisDirection().getStep() * paired.getFacing().getAxisDirection().getStep());
        }
        return 0.0F;
    }

    //#region // --- PORT PAIRING --- //
    @Override
    public SmartBlockEntity pairingOwner() {
        return this;
    }

    @Override
    public PortPairing getPairing() {
        return this.pairing;
    }

    @Override
    public Direction getPortFacing() {
        return this.getFacing();
    }

    @Override
    public Vec3 getPairFacePosition() {
        return this.docking.getPortPosition();
    }

    @Override
    public boolean isPortRetracted() {
        return this.isRetracted();
    }

    @Override
    public boolean hasDockedConnector() {
        return this.docking.getCoupledPos() != null;
    }

    @Override
    public void beforePairChange() {
        KineticLinks.beforeUnlink(this.level, this.worldPosition);
    }

    @Override
    public void afterPairChange() {
        KineticLinks.relink(this.level, this.worldPosition);
    }
    //#endregion

    public ConnectorDocking getDocking() {
        return this.docking;
    }

    @Override
    public @Nullable BlockPos getCoupledConnectorPos() {
        return this.docking.getCoupledPos();
    }

    @Override
    public void pop(final boolean pulled) {
        this.docking.pop(pulled);
    }

    @Override
    public void setPullStrain(final int strain, final int max) {
        this.docking.setPullStrain(strain, max);
    }

    @Override
    public boolean triggerEvent(final int id, final int param) {
        return this.docking.handleEvent(id, param) || super.triggerEvent(id, param);
    }

    public float getExtenderOffset(final float partialTicks) {
        return this.docking.getExtenderOffset(partialTicks);
    }

    public float getPortOffset(final float partialTicks) {
        return this.docking.getPortOffset(partialTicks);
    }
    //#endregion

    @Override
    @OnlyIn(Dist.CLIENT)
    public void tickAudio() {
        KineticHum.block(this.level, this.worldPosition, this.getSpeed());
    }

    @Override
    public boolean addToGoggleTooltip(final List<Component> tooltip, final boolean isPlayerSneaking) {
        this.observed = true;
        boolean added = super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        final int actorItems = this.actorItemCount();
        if (actorItems > 0) {
            tooltip.add(Component.literal("    ").append(Component.translatable("simulated.auger_shaft.actor_items", actorItems).withStyle(ChatFormatting.GRAY)));
            added = true;
        }
        final ItemStack carried = this.slot.getStack();
        if (!carried.isEmpty()) {
            tooltip.add(Component.literal("    ").append(Component.translatable("create.tooltip.chute.contains",
                    Component.translatable(carried.getDescriptionId()).getString(), carried.getCount()).withStyle(ChatFormatting.GREEN)));
            added = true;
        }
        return added;
    }

    @Override
    protected void write(final CompoundTag tag, final HolderLookup.Provider registries, final boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        this.docking.write(tag);
        this.pairing.write(tag);
        tag.put("Carrying", this.slot.save(registries, !clientPacket));
        tag.put("ActorInventory", this.actorInventory.serializeNBT(registries));
    }

    @Override
    protected void read(final CompoundTag tag, final HolderLookup.Provider registries, final boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        this.docking.read(tag);
        this.pairing.read(tag);
        this.slot.load(tag.getCompound("Carrying"), registries, !clientPacket);
        if (tag.contains("ActorInventory")) {
            this.actorInventory.deserializeNBT(registries, tag.getCompound("ActorInventory"));
        }
    }

    @Override
    public void invalidate() {
        super.invalidate();
        this.docking.invalidate();
        this.pairing.invalidate();
    }

    @Override
    public void destroy() {
        this.docking.destroy();
        this.pairing.destroy();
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

    @Override
    public void clearContent() {
        this.slot.setStack(ItemStack.EMPTY);
        for (int i = 0; i < this.actorInventory.getSlots(); i++) {
            this.actorInventory.setStackInSlot(i, ItemStack.EMPTY);
        }
    }
}
