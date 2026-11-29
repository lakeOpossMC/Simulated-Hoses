package edn.lakeopossmc.simulatedhoses.blocks;

import com.simibubi.create.content.kinetics.base.IRotate;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.physics.constraint.FixedConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.FixedConstraintHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import dev.simulated_team.simulated.content.blocks.redstone_magnet.MagnetBehaviour;
import dev.simulated_team.simulated.content.blocks.redstone_magnet.MagnetMap;
import dev.simulated_team.simulated.content.blocks.redstone_magnet.SimMagnet;
import dev.simulated_team.simulated.index.SimSoundEvents;
import dev.simulated_team.simulated.util.SimMovementContext;
import edn.lakeopossmc.simulatedhoses.SimulatedHosesMod;
import edn.lakeopossmc.simulatedhoses.auger.MagneticAugerPair;
import edn.lakeopossmc.simulatedhoses.hose.MagnetFieldEmitter;
import net.createmod.catnip.math.VecHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.joml.Quaternionfc;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.WeakHashMap;

// --- MAGNETIC FLEXIBLE AUGER CONNECTOR BLOCK ENTITY --- //
// * While it has a redstone signal of its own (and isn't docked) it pulls the nearest powered magnetic auger connector
// * of the other polarity in, flange first. Once the flanges meet they couple: locked together with a fixed joint,
// * turning as one shaft, and the auger that runs into one feeds the auger that runs out of the other. Losing power on
// * either side, or matching polarities, lets go. Besides a signal next to it, it also listens on a redstone link
// * frequency set in its screen
public class MagneticAugerConnectorBlockEntity extends FlexibleAugerConnectorBlockEntity implements SimMagnet, MenuProvider, FrequencyHolder {
    public static final MagnetMap<MagneticAugerConnectorBlockEntity> MAGNETS = new MagnetMap<>();

    // * The magnet sits just inside the flange [blocks from the block's centre, towards the flange]
    private static final double MAGNET_OFFSET = 0.4;
    private static final int LOCK_TICKS = 6;
    // * How long either magnet may be unpowered before they let go of each other [ticks]
    private static final int POWER_GRACE = 20;
    private static final ResourceLocation FREQUENCY_TEXTURE = ResourceLocation.fromNamespaceAndPath(SimulatedHosesMod.MOD_ID, "textures/gui/link_frequency_gui.png");
    private static final int FREQUENCY_PANEL_U = 140;
    private static final int FREQUENCY_PANEL_V = 184;

    private static final Set<MagneticAugerConnectorBlockEntity> SMOOTHING = Collections.newSetFromMap(new WeakHashMap<>());

    @Nullable
    private BlockPos coupledPos;
    // * Ticks the partner has been missing, and either has been unpowered, while coupled
    private int missingTicks;
    private int unpoweredTicks;
    @Nullable
    private FixedConstraintHandle lock;
    @Nullable
    private LockSmoother lockSmoother;
    private double closestPairDistance = Double.MAX_VALUE;
    private final List<MagnetFieldEmitter> fieldEmitters = new ArrayList<>();

    private final LinkFrequency frequency = new LinkFrequency(this);

    public MagneticAugerConnectorBlockEntity(final BlockEntityType<?> type, final BlockPos pos, final BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(final List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        behaviours.add(new MagnetBehaviour(this, MAGNETS));
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level.isClientSide) {
            return;
        }

        // * Its own signal or its frequency's: unlike the hose connector, there's no winch to power it through
        this.frequency.tick();
        final boolean powered = this.level.hasNeighborSignal(this.worldPosition) || this.frequency.isPowered();
        final BlockState state = this.getBlockState();
        if (state.getValue(MagneticAugerConnectorBlock.POWERED) != powered) {
            this.level.setBlock(this.worldPosition, state.setValue(MagneticAugerConnectorBlock.POWERED, powered), 3);
        }

        if (this.coupledPos != null) {
            this.validateCoupling(powered);
        }
        if (this.lockSmoother != null && ++this.lockSmoother.ticks >= LOCK_TICKS) {
            this.lockSmoother.step(this, 1.0);
            this.lockSmoother = null;
            SMOOTHING.remove(this);
        }

        if (powered && this.getDockPos() == null && !this.hasAttachment()) {
            this.searchForPairs();
        }

        if (powered) {
            this.spawnFieldParticles();
        }
        for (final MagnetFieldEmitter emitter : this.fieldEmitters) {
            emitter.update();
        }
        this.fieldEmitters.removeIf(MagnetFieldEmitter::isDone);
    }

    //#region // --- FIELD PARTICLES --- //
    private void spawnFieldParticles() {
        if (!(this.level instanceof final ServerLevel serverLevel) || this.level.random.nextFloat() >= 0.1F) {
            return;
        }
        final boolean negative = this.level.random.nextBoolean();
        final Direction pole = negative ? this.getFieldDirection().getOpposite() : this.getFieldDirection();
        final BlockPos ahead = this.worldPosition.relative(pole);
        if (this.level.getBlockState(ahead).isSolidRender(this.level, ahead)) {
            return;
        }

        final Vector3d normal = new Vector3d(pole.getStepX(), pole.getStepY(), pole.getStepZ());
        final Vec3 scatter = VecHelper.offsetRandomly(Vec3.ZERO, this.level.random, 0.35F);
        final Vector3d start = new Vector3d(scatter.x, scatter.y, scatter.z);
        start.fma(-normal.dot(start), normal).fma(0.55, normal);
        final SimMovementContext context = SimMovementContext.getMovementContext(this.level, Vec3.atCenterOf(this.worldPosition));
        context.orientation().transform(start);
        start.add(context.globalPosition().x, context.globalPosition().y, context.globalPosition().z);

        final Map<Vector3d, Vector3d> magnets = new HashMap<>();
        final List<SimMovementContext> nearby = new ArrayList<>(MAGNETS.findNearby(context));
        nearby.add(context);
        for (final SimMovementContext other : nearby) {
            if (this.level.getBlockEntity(other.localBlockPos()) instanceof final MagneticAugerConnectorBlockEntity magnet && magnet.isPowered()) {
                final Direction direction = magnet.getFieldDirection();
                final Vector3d moment = new Vector3d(direction.getStepX(), direction.getStepY(), direction.getStepZ());
                other.orientation().transform(moment);
                final Vec3 at = other.globalPosition();
                magnets.put(new Vector3d(at.x, at.y, at.z), moment);
            }
        }
        final int lifetime = 4 + (int) (20.0F * this.level.random.nextFloat());
        this.fieldEmitters.add(new MagnetFieldEmitter(start, magnets, lifetime, serverLevel, negative));
    }

    private Direction getFieldDirection() {
        return this.isInverted() ? this.getFlangeDirection().getOpposite() : this.getFlangeDirection();
    }
    //#endregion

    //#region // --- POWER AND POLARITY --- //
    // * Normal and inverted connectors attract, two of the same kind ignore each other
    public boolean isInverted() {
        return this.getBlockState().getValue(MagneticAugerConnectorBlock.INVERTED);
    }

    public boolean hasOppositePolarity(final MagneticAugerConnectorBlockEntity other) {
        return this.isInverted() != other.isInverted();
    }

    public boolean isPowered() {
        return this.getBlockState().getValue(MagneticAugerConnectorBlock.POWERED);
    }
    //#endregion

    //#region // --- REDSTONE LINK FREQUENCY --- //
    @Override
    public LinkFrequency getLinkFrequency() {
        return this.frequency;
    }

    // * From the screen, once it closes
    @Override
    public void setFrequencies(final ItemStack first, final ItemStack last) {
        if (this.frequency.set(first, last)) {
            this.setChanged();
            this.sendData();
        }
    }

    @Override
    public ResourceLocation getFrequencyTexture() {
        return FREQUENCY_TEXTURE;
    }

    @Override
    public int getFrequencyPanelU() {
        return FREQUENCY_PANEL_U;
    }

    @Override
    public int getFrequencyPanelV() {
        return FREQUENCY_PANEL_V;
    }

    @Override
    public Component getDisplayName() {
        return this.getBlockState().getBlock().getName();
    }

    @Override
    public AbstractContainerMenu createMenu(final int id, final Inventory inventory, final Player player) {
        return new LinkFrequencyMenu(id, inventory, this);
    }
    //#endregion

    //#region // --- PAIRING AND COUPLING --- //
    private void searchForPairs() {
        if (this.coupledPos != null) {
            if (!this.isLocked()) {
                MAGNETS.tryAddPair(this.level, this.worldPosition, this.coupledPos, MagneticAugerPair::new);
            }
            return;
        }

        // * Reach for the single closest powered connector in range
        final Map<SectionPos, HashSet<BlockPos>> sections = MAGNETS.magnetMap.get(this.level);
        if (sections == null) {
            this.closestPairDistance = Double.MAX_VALUE;
            return;
        }

        final SubLevel subLevel = Sable.HELPER.getContaining(this);
        final Vector3d relative = new Vector3d();
        MagneticAugerConnectorBlockEntity best = null;
        double closest = MagneticAugerPair.MAGNET_RANGE;

        for (final HashSet<BlockPos> positions : sections.values()) {
            for (final BlockPos pos : positions) {
                if (pos.equals(this.worldPosition) || !this.level.isLoaded(pos)
                        || !(this.level.getBlockEntity(pos) instanceof final MagneticAugerConnectorBlockEntity magnet)) {
                    continue;
                }
                // * Two magnets on the same grid can never move towards each other
                if (magnet.coupledPos != null || magnet.getDockPos() != null || magnet.hasAttachment() || !magnet.isPowered() || !this.hasOppositePolarity(magnet)
                        || Sable.HELPER.getContaining(magnet) == subLevel) {
                    continue;
                }
                final double distance = MagneticAugerPair.getRelativeFlangePosition(this, magnet, relative).length();
                if (distance < closest) {
                    closest = distance;
                    best = magnet;
                }
            }
        }

        if (best != null) {
            MAGNETS.tryAddPair(this.level, this.worldPosition, best.worldPosition, MagneticAugerPair::new);
        }
        this.closestPairDistance = best != null ? closest : Double.MAX_VALUE;
    }

    private void validateCoupling(final boolean powered) {
        final MagneticAugerConnectorBlockEntity partner = this.getCoupledPartner();
        if (partner == null) {
            // * Not loaded in yet, or unloaded first: waited for, without holding on to nothing, while it isn't loaded
            // * and for a while even when it seems to be, as it may still be on its way in or out
            this.removeLock();
            if (!this.level.isLoaded(this.coupledPos) || ++this.missingTicks < ConnectorDocking.PARTNER_GRACE) {
                return;
            }
            this.decouple();
            return;
        }
        this.missingTicks = 0;
        if (!this.hasOppositePolarity(partner) || this.getDockPos() != null || partner.getDockPos() != null) {
            this.decouple();
            return;
        }
        // * Let go once either loses power, but not over a blip: just loaded, a frequency takes a moment to hear its
        // * transmitter again
        if (!powered || !partner.isPowered()) {
            if (++this.unpoweredTicks >= POWER_GRACE) {
                this.decouple();
            }
            return;
        }
        this.unpoweredTicks = 0;
        // * The physics engine can drop a joint by itself (its ship reloaded under it): put back like any lost lock
        this.dropDeadLock();
        partner.dropDeadLock();

        // * Locks are not saved, so put it back after a reload
        if (!this.isLocked()) {
            final double limit = MagneticAugerPair.COUPLING_DISTANCE * 2.0;
            if (MagneticAugerPair.getRelativeFlangePosition(this, partner, new Vector3d()).lengthSquared() > limit * limit) {
                this.decouple();
                return;
            }
            if (this.worldPosition.compareTo(partner.worldPosition) < 0) {
                createLock(this, partner, true);
            }
        }
    }

    public static void couple(final MagneticAugerConnectorBlockEntity a, final MagneticAugerConnectorBlockEntity b) {
        a.setCoupled(b);
        b.setCoupled(a);
        createLock(a, b, false);
        // * Now turning together
        KineticLinks.relink(a.level, a.worldPosition, b.worldPosition);

        final Vector3d at = a.worldFlangePosition();
        a.level.playSound(null, at.x, at.y, at.z, SimSoundEvents.DOCKING_CONNECTOR_DOCKS.event(), SoundSource.BLOCKS, 1.0F, 1.1F + a.level.random.nextFloat() * 0.2F);
    }

    private void setCoupled(final MagneticAugerConnectorBlockEntity other) {
        this.coupledPos = other.worldPosition;
        this.closestPairDistance = Double.MAX_VALUE;
        this.setChanged();
    }

    public void decouple() {
        final MagneticAugerConnectorBlockEntity partner = this.getCoupledPartner();
        final BlockPos was = this.coupledPos;
        KineticLinks.beforeUnlink(this.level, this.worldPosition, was);
        this.clearCoupling();
        if (partner != null) {
            partner.clearCoupling();
        }
        KineticLinks.relink(this.level, this.worldPosition, was);

        if (this.level != null && !this.level.isClientSide) {
            final Vector3d at = this.worldFlangePosition();
            this.level.playSound(null, at.x, at.y, at.z, SoundEvents.NETHERITE_BLOCK_FALL, SoundSource.BLOCKS, 0.4F, 0.75F);
        }
    }

    private void clearCoupling() {
        this.missingTicks = 0;
        this.unpoweredTicks = 0;
        this.removeLock();
        this.coupledPos = null;
        this.closestPairDistance = Double.MAX_VALUE;
        this.setChanged();
    }

    public boolean isCoupled() {
        return this.coupledPos != null;
    }

    public boolean isLocked() {
        this.dropDeadLock();
        if (this.lock != null || this.lockSmoother != null) {
            return true;
        }
        final MagneticAugerConnectorBlockEntity partner = this.getCoupledPartner();
        if (partner == null) {
            return false;
        }
        partner.dropDeadLock();
        return partner.lock != null || partner.lockSmoother != null;
    }

    @Nullable
    public MagneticAugerConnectorBlockEntity getCoupledPartner() {
        if (this.coupledPos == null || this.level == null || !this.level.isLoaded(this.coupledPos)) {
            return null;
        }
        if (this.level.getBlockEntity(this.coupledPos) instanceof final MagneticAugerConnectorBlockEntity partner
                && !partner.isRemoved() && Objects.equals(partner.coupledPos, this.worldPosition)) {
            return partner;
        }
        return null;
    }

    public double getClosestPairDistance() {
        return this.closestPairDistance;
    }

    @Override
    public boolean isHeld() {
        return super.isHeld() || this.coupledPos != null;
    }

    // * A coupled connector also waits for its lock to be back on after a reload before its auger hangs off it
    @Override
    public boolean isSettled() {
        return super.isSettled() && (this.coupledPos == null || this.isLocked());
    }
    //#endregion

    //#region // --- THE LOCK --- //
    // * Pins the two flanges together with a fixed joint, eased in over a few ticks, square to each other
    private static void createLock(MagneticAugerConnectorBlockEntity a, MagneticAugerConnectorBlockEntity b, final boolean instant) {
        if (!(a.level instanceof final ServerLevel level)) {
            return;
        }
        ServerSubLevel subLevelA = (ServerSubLevel) Sable.HELPER.getContaining(a);
        ServerSubLevel subLevelB = (ServerSubLevel) Sable.HELPER.getContaining(b);
        if (subLevelA == subLevelB) {
            return;
        }
        // * The joint's first body can't be the world
        if (subLevelA == null) {
            final MagneticAugerConnectorBlockEntity swap = a;
            a = b;
            b = swap;
            subLevelA = subLevelB;
            subLevelB = null;
        }

        final Quaterniond orientationA = new Quaterniond(subLevelA.logicalPose().orientation());
        final Quaterniond orientationB = subLevelB == null ? new Quaterniond() : new Quaterniond(subLevelB.logicalPose().orientation());

        final Vector3d offset = a.worldFlangePosition().sub(b.worldFlangePosition());
        orientationB.transformInverse(offset);

        final Quaterniond relativeOrientation = new Quaterniond(orientationB).premul(orientationA.conjugate(new Quaterniond()));
        final Quaterniond targetOrientation = FluidQuickConnectBlockEntity.matingOrientation(relativeOrientation, a.getFlangeDirection(), b.getFlangeDirection());

        b.removeLock();
        a.removeLock();
        a.lockSmoother = new LockSmoother(b.worldPosition, offset, relativeOrientation, targetOrientation);
        a.lockSmoother.step(a, instant ? 1.0 : 0.0);
        if (instant) {
            a.lockSmoother = null;
        } else {
            SMOOTHING.add(a);
        }
    }

    private static final class LockSmoother {
        private final BlockPos partnerPos;
        private final Vector3d initialOffset;
        private final Quaterniond initialOrientation;
        private final Quaterniond targetOrientation;
        private int ticks;

        private LockSmoother(final BlockPos partnerPos, final Vector3d initialOffset, final Quaterniond initialOrientation, final Quaterniond targetOrientation) {
            this.partnerPos = partnerPos;
            this.initialOffset = initialOffset;
            this.initialOrientation = initialOrientation;
            this.targetOrientation = targetOrientation;
        }

        private void step(final MagneticAugerConnectorBlockEntity owner, final double progress) {
            if (!(owner.level instanceof final ServerLevel level)
                    || !(level.getBlockEntity(this.partnerPos) instanceof final MagneticAugerConnectorBlockEntity partner)) {
                return;
            }
            final ServerSubLevel subLevelA = (ServerSubLevel) Sable.HELPER.getContaining(owner);
            final ServerSubLevel subLevelB = (ServerSubLevel) Sable.HELPER.getContaining(partner);
            final var container = SubLevelContainer.getContainer(level);
            if (subLevelA == null || subLevelA == subLevelB || container == null) {
                return;
            }

            final double lerp = Mth.clamp(progress * progress, 0.0, 1.0);
            final double rotationLerp = Mth.clamp(lerp * 2.0, 0.0, 1.0);

            final Vec3 localA = owner.getFlangePosition();
            final Vec3 localB = partner.getFlangePosition();
            final Vector3d anchorA = new Vector3d(localA.x, localA.y, localA.z);
            final Vector3d anchorB = new Vector3d(localB.x, localB.y, localB.z).fma(1.0 - lerp, this.initialOffset);
            final Quaterniond orientation = this.initialOrientation.slerp(this.targetOrientation, rotationLerp, new Quaterniond());

            owner.removeConstraint();
            owner.lock = container.physicsSystem().getPipeline().addConstraint(subLevelA, subLevelB,
                    new FixedConstraintConfiguration(anchorA, anchorB, orientation));
        }
    }

    // * Eases fresh locks in every physics substep
    public static void physicsTick(final SubLevelPhysicsSystem physicsSystem) {
        if (SMOOTHING.isEmpty()) {
            return;
        }
        final double partial = physicsSystem.getPartialPhysicsTick();
        for (final MagneticAugerConnectorBlockEntity magnet : List.copyOf(SMOOTHING)) {
            final LockSmoother smoother = magnet.lockSmoother;
            if (smoother == null || magnet.isRemoved()) {
                SMOOTHING.remove(magnet);
                continue;
            }
            if (magnet.level == physicsSystem.getLevel()) {
                smoother.step(magnet, (smoother.ticks + partial) / LOCK_TICKS);
            }
        }
    }

    private void removeLock() {
        this.lockSmoother = null;
        SMOOTHING.remove(this);
        this.removeConstraint();
    }

    private void removeConstraint() {
        if (this.lock != null) {
            if (this.lock.isValid()) {
                this.lock.remove();
            }
            this.lock = null;
        }
    }

    // * Forgets a joint the physics engine has already dropped
    private void dropDeadLock() {
        if (this.lock != null && !this.lock.isValid()) {
            this.lock = null;
        }
    }
    //#endregion

    //#region // --- KINETICS --- //
    // * Coupled, the two connectors meet flange to flange and turn as one shaft
    @Override
    public List<BlockPos> addPropagationLocations(final IRotate block, final BlockState state, final List<BlockPos> neighbours) {
        super.addPropagationLocations(block, state, neighbours);
        if (this.coupledPos != null && this.level.isLoaded(this.coupledPos)) {
            neighbours.add(this.coupledPos);
        }
        return neighbours;
    }

    // * The same spin about the line through both shafts. Speeds count about each block's positive axis, and the two
    // * face opposite ways along it, hence the signs
    @Override
    public float propagateRotationTo(final KineticBlockEntity target, final BlockState stateFrom, final BlockState stateTo, final BlockPos diff,
                                     final boolean connectedViaAxes, final boolean connectedViaCogs) {
        if (target instanceof final MagneticAugerConnectorBlockEntity other && other.getBlockPos().equals(this.coupledPos)
                && this.worldPosition.equals(other.coupledPos)) {
            return -this.getFacing().getAxisDirection().getStep() * other.getFacing().getAxisDirection().getStep();
        }
        return super.propagateRotationTo(target, stateFrom, stateTo, diff, connectedViaAxes, connectedViaCogs);
    }
    //#endregion

    //#region // --- SIMULATED MAGNET --- //
    @Override
    public Quaternionfc getOrientation() {
        return this.getFlangeDirection().getRotation();
    }

    @Override
    public SubLevel getLatestSubLevel() {
        return Sable.HELPER.getContaining(this);
    }

    @Override
    public Vec3 getMagnetPosition() {
        final Direction flange = this.getFlangeDirection();
        return Vec3.atCenterOf(this.worldPosition).add(flange.getStepX() * MAGNET_OFFSET, flange.getStepY() * MAGNET_OFFSET, flange.getStepZ() * MAGNET_OFFSET);
    }

    @Override
    public Vector3d setMagneticMoment(final Vector3d v) {
        final Direction flange = this.getFlangeDirection();
        return v.set(flange.getStepX(), flange.getStepY(), flange.getStepZ()).mul(Math.sqrt(MagneticAugerPair.MAGNET_STRENGTH));
    }

    @Override
    public boolean magnetActive() {
        return !this.isRemoved() && this.isPowered() && !this.isLocked() && this.getDockPos() == null && !this.hasAttachment();
    }
    //#endregion

    @Override
    protected void write(final CompoundTag tag, final HolderLookup.Provider registries, final boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (this.coupledPos != null) {
            tag.put("MagnetCoupledTo", NbtUtils.writeBlockPos(this.coupledPos));
        }
        this.frequency.write(tag, registries);
    }

    @Override
    protected void read(final CompoundTag tag, final HolderLookup.Provider registries, final boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        this.coupledPos = tag.contains("MagnetCoupledTo") ? NbtUtils.readBlockPos(tag, "MagnetCoupledTo").orElse(null) : null;
        this.frequency.read(tag, registries);
    }

    // * Runs on break and on chunk unload
    @Override
    public void invalidate() {
        super.invalidate();
        this.removeLock();
        this.frequency.leave();
    }
}
