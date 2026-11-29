package edn.lakeopossmc.simulatedhoses.blocks;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.physics.constraint.FixedConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.FixedConstraintHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import dev.simulated_team.simulated.index.SimSoundEvents;
import edn.lakeopossmc.simulatedhoses.hose.HoseGrabHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.joml.Vector3d;

import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

// --- DOCKING A CONNECTOR --- //
public final class ConnectorDocking {
    private static final double CAPTURE_RANGE = 0.5;
    private static final double CAPTURE_COS = Math.cos(Math.toRadians(40.0));
    private static final double BREAK_DISTANCE = 1.0;
    private static final double RELOCK_DISTANCE = 3.0;
    private static final int LOCK_TICKS = 6;
    private static final int POP_COOLDOWN = 10;
    // * How long a docked connector may be missing before it's let go
    public static final int PARTNER_GRACE = 100;

    public static final int EVENT_POP = 1;
    // * Sent while a connector is being pulled off
    public static final int EVENT_STRAIN = 2;
    private static final float MAX_PULL_STRETCH = 2.5F;
    private static final float CREAK_VOLUME = 0.8F;
    private static final float CREAK_PITCH = 1.4F;

    private static final Set<ConnectorDocking> SMOOTHING = Collections.newSetFromMap(new WeakHashMap<>());

    private final SmartBlockEntity owner;
    private final Supplier<Direction> facing;
    private final BooleanSupplier retracted;
    private final double portSurface;
    private final float extenderRetract;
    private final float portRetract;

    @Nullable
    private BlockPos coupledPos;
    @Nullable
    private FixedConstraintHandle lock;
    @Nullable
    private LockSmoother lockSmoother;
    private int cooldown;
    // * Ticks the coupled connector has been missing for
    private int missingTicks;
    // * The connector just popped off, ignored until it has been moved away
    @Nullable
    private BlockPos poppedPos;

    private int pullStrain;
    private long pullStrainTick;
    private boolean pullCreaked;

    private float extender;
    private float extenderPrevious;
    private float port;
    private float portPrevious;
    private float wobble;
    private float wobblePrevious;
    private float wobbleVelocity;
    private float stretch;
    private float stretchPrevious;
    private float stretchTarget;
    private boolean animationStarted;

    public ConnectorDocking(final SmartBlockEntity owner, final Supplier<Direction> facing, final BooleanSupplier retracted,
                            final double portSurface, final float extenderRetract, final float portRetract) {
        this.owner = owner;
        this.facing = facing;
        this.retracted = retracted;
        this.portSurface = portSurface;
        this.extenderRetract = extenderRetract;
        this.portRetract = portRetract;
    }

    private Level level() {
        return this.owner.getLevel();
    }

    private BlockPos pos() {
        return this.owner.getBlockPos();
    }

    //#region // --- TICKING --- //
    public void tick() {
        final Level level = this.level();
        if (level.isClientSide) {
            this.tickAnimation();
            return;
        }
        if (this.pullStrain > 0 && level.getGameTime() - this.pullStrainTick > 2) {
            this.setPullStrain(0, 1);
        }
        if (this.coupledPos != null) {
            this.validateCoupling();
        } else if (this.cooldown > 0) {
            this.cooldown--;
        } else if (!this.retracted.getAsBoolean() && (level.getGameTime() + this.pos().hashCode()) % 2 == 0) {
            this.searchForConnector();
        }
        if (this.lockSmoother != null && ++this.lockSmoother.ticks >= LOCK_TICKS) {
            this.lockSmoother.step(this, 1.0);
            this.lockSmoother = null;
            SMOOTHING.remove(this);
        }
    }
    //#endregion

    //#region // --- FINDING AND LOCKING ON --- //
    private void searchForConnector() {
        final Level level = this.level();
        final SubLevel ownSubLevel = Sable.HELPER.getContaining(this.owner);
        final Vector3d port = this.worldPortPosition();
        final Vector3d facing = FluidQuickConnectBlockEntity.worldDirection(level, this.pos(), this.facing.get());

        FlexibleAugerConnectorBlockEntity best = null;
        double closest = CAPTURE_RANGE;
        for (final FlexibleAugerConnectorBlockEntity connector : FlexibleAugerConnectorBlockEntity.loaded(level)) {
            if (connector.isRemoved() || connector.isHeld() || connector.hasAttachment()) {
                continue;
            }
            if (Sable.HELPER.getContaining(connector) == ownSubLevel) {
                continue;
            }
            final double distance = connector.worldFlangePosition().distance(port);
            if (connector.getBlockPos().equals(this.poppedPos)) {
                if (distance > CAPTURE_RANGE * 2) {
                    this.poppedPos = null;
                }
                continue;
            }
            if (distance >= closest) {
                continue;
            }
            // * Flange square onto the port
            final Vector3d flange = FluidQuickConnectBlockEntity.worldDirection(level, connector.getBlockPos(), connector.getFlangeDirection());
            if (flange.dot(facing) > -CAPTURE_COS) {
                continue;
            }
            closest = distance;
            best = connector;
        }
        if (best != null) {
            this.couple(best);
        }
    }

    private void couple(final FlexibleAugerConnectorBlockEntity connector) {
        this.coupledPos = connector.getBlockPos();
        connector.setDockPos(this.pos());
        this.createLock(connector, false);
        this.owner.setChanged();
        this.owner.sendData();
        KineticLinks.relink(this.level(), this.pos(), connector.getBlockPos());

        final Level level = this.level();
        final Vector3d at = this.worldPortPosition();
        level.playSound(null, at.x, at.y, at.z, SimSoundEvents.DOCKING_CONNECTOR_DOCKS.event(), SoundSource.BLOCKS, 0.8F, 1.5F + level.random.nextFloat() * 0.15F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.5F, 1.7F);
    }

    public boolean isHolding() {
        this.dropDeadLock();
        return this.lock != null || this.lockSmoother != null;
    }

    private void validateCoupling() {
        final FlexibleAugerConnectorBlockEntity connector = this.getCoupledConnector();
        if (connector == null) {
            this.removeLock();
            if (!this.retracted.getAsBoolean() && (!this.level().isLoaded(this.coupledPos) || ++this.missingTicks < PARTNER_GRACE)) {
                return;
            }
            this.clearCoupling(null);
            return;
        }
        this.missingTicks = 0;
        if (this.retracted.getAsBoolean()) {
            this.pop(false);
            return;
        }
        this.dropDeadLock();
        // * Locks are not saved, so put it back after a reload
        if (this.lock == null && this.lockSmoother == null) {
            final double drift = connector.worldFlangePosition().distance(this.worldPortPosition());
            if (drift > RELOCK_DISTANCE) {
                this.pop(true);
                return;
            }
            this.createLock(connector, drift < 0.05);
            return;
        }
        if (this.lockSmoother == null && connector.worldFlangePosition().distance(this.worldPortPosition()) > BREAK_DISTANCE) {
            this.pop(true);
        }
    }

    public void pop(final boolean pulled) {
        this.pullStrain = 0;
        this.stopCreak();
        final FlexibleAugerConnectorBlockEntity connector = this.getCoupledConnector();
        this.clearCoupling(connector);
        this.cooldown = POP_COOLDOWN;
        this.poppedPos = connector != null ? connector.getBlockPos() : null;

        final Level level = this.level();
        final Vector3d at = this.worldPortPosition();
        level.playSound(null, at.x, at.y, at.z, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, SoundSource.BLOCKS, 1.0F, 0.6F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.7F, 0.5F);
        level.blockEvent(this.pos(), this.owner.getBlockState().getBlock(), EVENT_POP, pulled ? 1 : 0);
    }

    private void clearCoupling(@Nullable final FlexibleAugerConnectorBlockEntity connector) {
        final BlockPos was = this.coupledPos;
        this.missingTicks = 0;
        KineticLinks.beforeUnlink(this.level(), this.pos(), was);
        this.removeLock();
        this.coupledPos = null;
        if (connector != null && Objects.equals(connector.getDockPos(), this.pos())) {
            connector.setDockPos(null);
        }
        this.owner.setChanged();
        this.owner.sendData();
        KineticLinks.relink(this.level(), this.pos(), was);
    }

    @Nullable
    public FlexibleAugerConnectorBlockEntity getCoupledConnector() {
        final Level level = this.level();
        if (this.coupledPos == null || level == null || !level.isLoaded(this.coupledPos)) {
            return null;
        }
        if (level.getBlockEntity(this.coupledPos) instanceof final FlexibleAugerConnectorBlockEntity connector
                && Objects.equals(connector.getDockPos(), this.pos())) {
            return connector;
        }
        return null;
    }

    @Nullable
    public BlockPos getCoupledPos() {
        return this.coupledPos;
    }

    // * Centre of the port face the flange mates with
    public Vec3 getPortPosition() {
        final Direction facing = this.facing.get();
        final double surface = this.portSurface + this.pullStretch();
        return Vec3.atCenterOf(this.pos()).add(facing.getStepX() * surface, facing.getStepY() * surface, facing.getStepZ() * surface);
    }

    public Vector3d worldPortPosition() {
        final Vec3 local = this.getPortPosition();
        return Sable.HELPER.projectOutOfSubLevel(this.level(), new Vector3d(local.x, local.y, local.z));
    }
    //#endregion

    //#region // --- PULLING OFF --- //
    public void setPullStrain(final int strain, final int max) {
        final Level level = this.level();
        this.pullStrainTick = level.getGameTime();
        if (strain == this.pullStrain) {
            return;
        }
        final float fraction = max > 0 ? Mth.clamp((float) strain / max, 0.0F, 1.0F) : 0.0F;
        if (strain > 0 && this.pullStrain == 0 && !this.pullCreaked) {
            final Vector3d at = this.worldPortPosition();
            level.playSound(null, at.x, at.y, at.z, SimSoundEvents.ROPE_WINCH_STRETCH.event(), SoundSource.BLOCKS, CREAK_VOLUME, CREAK_PITCH + level.random.nextFloat() * 0.1F);
            this.pullCreaked = true;
        } else if (strain == 0) {
            this.stopCreak();
        }
        this.pullStrain = strain;
        level.blockEvent(this.pos(), this.owner.getBlockState().getBlock(), EVENT_STRAIN, Math.round(fraction * 100.0F));

        final FlexibleAugerConnectorBlockEntity connector = this.getCoupledConnector();
        if (connector != null && this.lock != null && this.lockSmoother == null) {
            this.createLock(connector, true);
        }
    }

    private void stopCreak() {
        if (!this.pullCreaked || !(this.level() instanceof final ServerLevel serverLevel)) {
            this.pullCreaked = false;
            return;
        }
        this.pullCreaked = false;
        final Vector3d at = this.worldPortPosition();
        final ClientboundStopSoundPacket packet = new ClientboundStopSoundPacket(SimSoundEvents.ROPE_WINCH_STRETCH.event().getLocation(), SoundSource.BLOCKS);
        for (final ServerPlayer player : serverLevel.players()) {
            if (player.distanceToSqr(at.x, at.y, at.z) < 32.0 * 32.0) {
                player.connection.send(packet);
            }
        }
    }

    private double pullStretch() {
        return this.pullStrain <= 0 ? 0.0 : Math.min(1.0, this.pullStrain / (double) HoseGrabHandler.QUICK_CONNECT_PULL_OFF_TICKS) * MAX_PULL_STRETCH / 16.0;
    }
    //#endregion

    //#region // --- THE LOCK --- //
    // * Pins the connector's flange to the port with a fixed joint, eased in over a few ticks
    private void createLock(final FlexibleAugerConnectorBlockEntity connector, final boolean instant) {
        final Level level = this.level();
        if (!(level instanceof ServerLevel)) {
            return;
        }
        final ServerSubLevel connectorSubLevel = (ServerSubLevel) Sable.HELPER.getContaining(connector);
        final ServerSubLevel ownSubLevel = (ServerSubLevel) Sable.HELPER.getContaining(this.owner);
        if (connectorSubLevel == ownSubLevel) {
            return;
        }

        final boolean connectorFirst = connectorSubLevel != null;
        final ServerSubLevel subLevelA = connectorFirst ? connectorSubLevel : ownSubLevel;
        final ServerSubLevel subLevelB = connectorFirst ? ownSubLevel : null;
        final Vec3 localA = connectorFirst ? connector.getFlangePosition() : this.getPortPosition();
        final Vec3 localB = connectorFirst ? this.getPortPosition() : connector.getFlangePosition();
        final Direction matingA = connectorFirst ? connector.getFlangeDirection() : this.facing.get();
        final Direction matingB = connectorFirst ? this.facing.get() : connector.getFlangeDirection();

        final Quaterniond orientationA = new Quaterniond(subLevelA.logicalPose().orientation());
        final Quaterniond orientationB = subLevelB == null ? new Quaterniond() : new Quaterniond(subLevelB.logicalPose().orientation());

        final Vector3d worldA = Sable.HELPER.projectOutOfSubLevel(level, new Vector3d(localA.x, localA.y, localA.z));
        final Vector3d worldB = Sable.HELPER.projectOutOfSubLevel(level, new Vector3d(localB.x, localB.y, localB.z));
        final Vector3d offset = worldA.sub(worldB, new Vector3d());
        orientationB.transformInverse(offset);

        final Quaterniond relativeOrientation = new Quaterniond(orientationB).premul(orientationA.conjugate(new Quaterniond()));
        final Quaterniond targetOrientation = FluidQuickConnectBlockEntity.matingOrientation(relativeOrientation, matingA, matingB);

        this.removeLock();
        this.lockSmoother = new LockSmoother(connector.getBlockPos(), connectorFirst, offset, relativeOrientation, targetOrientation);
        this.lockSmoother.step(this, instant ? 1.0 : 0.0);
        if (instant) {
            this.lockSmoother = null;
        } else {
            SMOOTHING.add(this);
        }
    }

    private static final class LockSmoother {
        private final BlockPos connectorPos;
        private final boolean connectorFirst;
        private final Vector3d initialOffset;
        private final Quaterniond initialOrientation;
        private final Quaterniond targetOrientation;
        private int ticks;

        private LockSmoother(final BlockPos connectorPos, final boolean connectorFirst, final Vector3d initialOffset,
                             final Quaterniond initialOrientation, final Quaterniond targetOrientation) {
            this.connectorPos = connectorPos;
            this.connectorFirst = connectorFirst;
            this.initialOffset = initialOffset;
            this.initialOrientation = initialOrientation;
            this.targetOrientation = targetOrientation;
        }

        private void step(final ConnectorDocking docking, final double progress) {
            if (!(docking.level() instanceof final ServerLevel level)
                    || !(level.getBlockEntity(this.connectorPos) instanceof final FlexibleAugerConnectorBlockEntity connector)) {
                return;
            }
            final ServerSubLevel connectorSubLevel = (ServerSubLevel) Sable.HELPER.getContaining(connector);
            final ServerSubLevel ownSubLevel = (ServerSubLevel) Sable.HELPER.getContaining(docking.owner);
            final ServerSubLevel subLevelA = this.connectorFirst ? connectorSubLevel : ownSubLevel;
            final ServerSubLevel subLevelB = this.connectorFirst ? ownSubLevel : connectorSubLevel;
            final var container = SubLevelContainer.getContainer(level);
            if (subLevelA == null || subLevelA == subLevelB || container == null) {
                return;
            }

            final double lerp = Mth.clamp(progress * progress, 0.0, 1.0);
            final double rotationLerp = Mth.clamp(lerp * 2.0, 0.0, 1.0);

            final Vec3 localA = this.connectorFirst ? connector.getFlangePosition() : docking.getPortPosition();
            final Vec3 localB = this.connectorFirst ? docking.getPortPosition() : connector.getFlangePosition();
            final Vector3d anchorA = new Vector3d(localA.x, localA.y, localA.z);
            final Vector3d anchorB = new Vector3d(localB.x, localB.y, localB.z).fma(1.0 - lerp, this.initialOffset);
            final Quaterniond orientation = this.initialOrientation.slerp(this.targetOrientation, rotationLerp, new Quaterniond());

            docking.removeConstraint();
            docking.lock = container.physicsSystem().getPipeline().addConstraint(subLevelA, subLevelB,
                    new FixedConstraintConfiguration(anchorA, anchorB, orientation));
        }
    }

    // * Eases fresh locks in every physics substep
    public static void physicsTick(final SubLevelPhysicsSystem physicsSystem) {
        if (SMOOTHING.isEmpty()) {
            return;
        }
        final double partial = physicsSystem.getPartialPhysicsTick();
        for (final ConnectorDocking docking : List.copyOf(SMOOTHING)) {
            final LockSmoother smoother = docking.lockSmoother;
            if (smoother == null || docking.owner.isRemoved()) {
                SMOOTHING.remove(docking);
                continue;
            }
            if (docking.level() == physicsSystem.getLevel()) {
                smoother.step(docking, (smoother.ticks + partial) / LOCK_TICKS);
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

    //#region // --- CLIENT ANIMATION --- //
    private void tickAnimation() {
        final boolean retracted = this.retracted.getAsBoolean();
        final float extenderTarget = retracted ? -this.extenderRetract : 0.0F;
        final float portTarget = retracted ? -this.portRetract : 0.0F;
        if (!this.animationStarted) {
            this.extender = this.extenderPrevious = extenderTarget;
            this.port = this.portPrevious = portTarget;
            this.animationStarted = true;
        }
        this.extenderPrevious = this.extender;
        this.portPrevious = this.port;
        this.wobblePrevious = this.wobble;
        this.stretchPrevious = this.stretch;

        this.extender += (extenderTarget - this.extender) * 0.3F;
        this.stretch += (this.stretchTarget - this.stretch) * 0.4F;
        this.port += (portTarget - this.port) * 0.22F;

        this.wobbleVelocity += -0.35F * this.wobble - 0.25F * this.wobbleVelocity;
        this.wobble += this.wobbleVelocity;
        if (Math.abs(this.wobble) < 0.001F && Math.abs(this.wobbleVelocity) < 0.001F) {
            this.wobble = 0;
            this.wobbleVelocity = 0;
        }
    }

    public boolean handleEvent(final int id, final int param) {
        final Level level = this.level();
        if (id == EVENT_POP) {
            if (level != null && level.isClientSide) {
                // * Springs back from wherever the pull had stretched it
                final float from = Math.max(param == 1 ? 1.6F : 0.0F, this.stretch);
                this.stretch = this.stretchPrevious = this.stretchTarget = 0.0F;
                if (from > 0.0F) {
                    this.wobble = from;
                    this.wobblePrevious = from;
                    this.wobbleVelocity = 0.0F;
                }
            }
            return true;
        }
        if (id == EVENT_STRAIN) {
            if (level != null && level.isClientSide) {
                this.stretchTarget = param / 100.0F * MAX_PULL_STRETCH;
            }
            return true;
        }
        return false;
    }

    public float getExtenderOffset(final float partialTicks) {
        return Mth.lerp(partialTicks, this.extenderPrevious, this.extender) + Mth.lerp(partialTicks, this.wobblePrevious, this.wobble)
                + Mth.lerp(partialTicks, this.stretchPrevious, this.stretch);
    }

    public float getPortOffset(final float partialTicks) {
        return this.getExtenderOffset(partialTicks) + Mth.lerp(partialTicks, this.portPrevious, this.port)
                + 0.15F * Mth.lerp(partialTicks, this.wobblePrevious, this.wobble);
    }
    //#endregion

    //#region // --- SAVING AND REMOVAL --- //
    public void write(final CompoundTag tag) {
        if (this.coupledPos != null) {
            tag.put("CoupledTo", NbtUtils.writeBlockPos(this.coupledPos));
        }
    }

    public void read(final CompoundTag tag) {
        this.coupledPos = tag.contains("CoupledTo") ? NbtUtils.readBlockPos(tag, "CoupledTo").orElse(null) : null;
    }

    public void invalidate() {
        this.removeLock();
    }

    public void destroy() {
        final FlexibleAugerConnectorBlockEntity connector = this.getCoupledConnector();
        if (connector != null) {
            KineticLinks.beforeUnlink(this.level(), connector.getBlockPos());
            connector.setDockPos(null);
            KineticLinks.relink(this.level(), connector.getBlockPos());
        }
        this.removeLock();
        this.coupledPos = null;
    }
    //#endregion
}
