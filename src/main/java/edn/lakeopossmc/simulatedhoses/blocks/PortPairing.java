package edn.lakeopossmc.simulatedhoses.blocks;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.physics.constraint.FixedConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.FixedConstraintHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import dev.simulated_team.simulated.index.SimSoundEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.joml.Vector3d;

import java.lang.ref.WeakReference;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.WeakHashMap;

// --- TWO PORTS LOCKED FACE TO FACE --- //
public final class PortPairing {
    private static final double CAPTURE_RANGE = 0.5;
    private static final double CAPTURE_COS = Math.cos(Math.toRadians(40.0));
    private static final double BREAK_DISTANCE = 1.0;
    private static final double RELOCK_DISTANCE = 3.0;
    private static final int LOCK_TICKS = 6;
    private static final int POP_COOLDOWN = 10;
    private static final int PARTNER_GRACE = 100;

    private static final Map<Level, Set<PairablePort>> LOADED = new WeakHashMap<>();
    private static final Set<PortPairing> SMOOTHING = Collections.newSetFromMap(new WeakHashMap<>());

    private final PairablePort owner;
    @Nullable
    private BlockPos pairedPos;
    @Nullable
    private FixedConstraintHandle lock;
    @Nullable
    private LockSmoother lockSmoother;
    private int cooldown;
    private int missingTicks;
    // * The port it just let go of, ignored until moved away
    @Nullable
    private WeakReference<PairablePort> popped;

    public PortPairing(final PairablePort owner) {
        this.owner = owner;
    }

    private SmartBlockEntity be() {
        return this.owner.pairingOwner();
    }

    private Level level() {
        return this.be().getLevel();
    }

    private BlockPos pos() {
        return this.be().getBlockPos();
    }

    public boolean isPaired() {
        return this.pairedPos != null;
    }

    @Nullable
    public BlockPos getPairedPos() {
        return this.pairedPos;
    }

    @Nullable
    public PairablePort getPaired() {
        final Level level = this.level();
        if (this.pairedPos == null || level == null || !level.isLoaded(this.pairedPos)) {
            return null;
        }
        if (level.getBlockEntity(this.pairedPos) instanceof final PairablePort other && other.getClass() == this.owner.getClass()
                && this.pos().equals(other.getPairing().pairedPos)) {
            return other;
        }
        return null;
    }

    private boolean isLeader() {
        return this.pairedPos != null && this.pos().compareTo(this.pairedPos) < 0;
    }

    public Vector3d worldFacePosition() {
        final Vec3 local = this.owner.getPairFacePosition();
        return Sable.HELPER.projectOutOfSubLevel(this.level(), new Vector3d(local.x, local.y, local.z));
    }

    //#region // --- TICKING --- //
    // * Server only
    public void tick() {
        final Level level = this.level();
        LOADED.computeIfAbsent(level, $ -> Collections.newSetFromMap(new WeakHashMap<>())).add(this.owner);
        if (this.pairedPos != null) {
            this.validate();
        } else if (this.cooldown > 0) {
            this.cooldown--;
        } else if (!this.owner.isPortRetracted() && !this.owner.hasDockedConnector() && (level.getGameTime() + this.pos().hashCode()) % 2 == 0) {
            this.search();
        }
        if (this.lockSmoother != null && ++this.lockSmoother.ticks >= LOCK_TICKS) {
            this.lockSmoother.step(this, 1.0);
            this.lockSmoother = null;
            SMOOTHING.remove(this);
        }
    }

    private void search() {
        final Level level = this.level();
        final Object ownBody = Sable.HELPER.getContaining(this.be());
        final Vector3d face = this.worldFacePosition();
        final Vector3d facing = FluidQuickConnectBlockEntity.worldDirection(level, this.pos(), this.owner.getPortFacing());
        final Set<PairablePort> loaded = LOADED.get(level);
        if (loaded == null) {
            return;
        }
        PairablePort best = null;
        double closest = CAPTURE_RANGE;
        for (final PairablePort other : List.copyOf(loaded)) {
            final SmartBlockEntity otherBe = other.pairingOwner();
            if (other == this.owner || other.getClass() != this.owner.getClass() || otherBe.isRemoved() || otherBe.getLevel() != level
                    || other.getPairing().pairedPos != null || other.isPortRetracted() || other.hasDockedConnector()) {
                continue;
            }
            if (Sable.HELPER.getContaining(otherBe) == ownBody) {
                continue;
            }
            final double distance = other.getPairing().worldFacePosition().distance(face);
            if (this.popped != null && this.popped.get() == other) {
                if (distance > CAPTURE_RANGE * 2) {
                    this.popped = null;
                }
                continue;
            }
            if (distance >= closest) {
                continue;
            }
            final Vector3d otherFacing = FluidQuickConnectBlockEntity.worldDirection(level, otherBe.getBlockPos(), other.getPortFacing());
            if (otherFacing.dot(facing) > -CAPTURE_COS) {
                continue;
            }
            closest = distance;
            best = other;
        }
        if (best != null) {
            this.pair(best);
        }
    }

    private void pair(final PairablePort other) {
        this.owner.beforePairChange();
        other.beforePairChange();
        this.pairedPos = other.pairingOwner().getBlockPos();
        other.getPairing().pairedPos = this.pos();
        this.missingTicks = 0;
        other.getPairing().missingTicks = 0;
        this.changed();
        other.getPairing().changed();
        this.owner.afterPairChange();
        other.afterPairChange();
        (this.isLeader() ? this : other.getPairing()).createLock(false);

        final Level level = this.level();
        final Vector3d at = this.worldFacePosition();
        level.playSound(null, at.x, at.y, at.z, SimSoundEvents.DOCKING_CONNECTOR_DOCKS.event(), SoundSource.BLOCKS, 0.8F, 1.2F + level.random.nextFloat() * 0.15F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.5F, 1.5F);
    }

    private void validate() {
        final PairablePort other = this.getPaired();
        if (other == null) {
            this.removeLock();
            if (!this.level().isLoaded(this.pairedPos)) {
                return;
            }
            if (!(this.level().getBlockEntity(this.pairedPos) instanceof PairablePort) && ++this.missingTicks < PARTNER_GRACE) {
                return;
            }
            this.unpair(null);
            return;
        }
        this.missingTicks = 0;
        if (this.owner.isPortRetracted() || other.isPortRetracted()) {
            this.pop();
            return;
        }
        if (!this.isLeader()) {
            return;
        }
        final double drift = other.getPairing().worldFacePosition().distance(this.worldFacePosition());
        if (this.lock == null && this.lockSmoother == null) {
            if (drift > RELOCK_DISTANCE) {
                this.pop();
                return;
            }
            this.createLock(drift < 0.05);
            return;
        }
        if (this.lockSmoother == null && drift > BREAK_DISTANCE) {
            this.pop();
        }
    }

    public void pop() {
        final PairablePort other = this.getPaired();
        this.unpair(other);
        this.cooldown = POP_COOLDOWN;
        if (other != null) {
            this.popped = new WeakReference<>(other);
            other.getPairing().popped = new WeakReference<>(this.owner);
            other.getPairing().cooldown = POP_COOLDOWN;
        }
        final Level level = this.level();
        final Vector3d at = this.worldFacePosition();
        level.playSound(null, at.x, at.y, at.z, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, SoundSource.BLOCKS, 1.0F, 0.6F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.7F, 0.5F);
    }

    private void unpair(@Nullable final PairablePort other) {
        this.owner.beforePairChange();
        if (other != null) {
            other.beforePairChange();
            other.getPairing().removeLock();
            other.getPairing().pairedPos = null;
            other.getPairing().changed();
        }
        this.removeLock();
        this.pairedPos = null;
        this.missingTicks = 0;
        this.changed();
        this.owner.afterPairChange();
        if (other != null) {
            other.afterPairChange();
        }
    }

    private void changed() {
        this.be().setChanged();
        this.be().sendData();
    }
    //#endregion

    //#region // --- THE LOCK --- //
    private void createLock(final boolean instant) {
        final Level level = this.level();
        final PairablePort other = this.getPaired();
        if (!(level instanceof ServerLevel) || other == null) {
            return;
        }
        final ServerSubLevel ownBody = (ServerSubLevel) Sable.HELPER.getContaining(this.be());
        final ServerSubLevel otherBody = (ServerSubLevel) Sable.HELPER.getContaining(other.pairingOwner());
        if (ownBody == otherBody) {
            return;
        }
        final boolean ownFirst = ownBody != null;
        final PairablePort first = ownFirst ? this.owner : other;
        final PairablePort second = ownFirst ? other : this.owner;
        final ServerSubLevel bodyA = ownFirst ? ownBody : otherBody;
        final ServerSubLevel bodyB = ownFirst ? otherBody : null;

        final Vec3 localA = first.getPairFacePosition();
        final Vec3 localB = second.getPairFacePosition();
        final Quaterniond orientationA = new Quaterniond(bodyA.logicalPose().orientation());
        final Quaterniond orientationB = bodyB == null ? new Quaterniond() : new Quaterniond(bodyB.logicalPose().orientation());
        final Vector3d worldA = Sable.HELPER.projectOutOfSubLevel(level, new Vector3d(localA.x, localA.y, localA.z));
        final Vector3d worldB = Sable.HELPER.projectOutOfSubLevel(level, new Vector3d(localB.x, localB.y, localB.z));
        final Vector3d offset = worldA.sub(worldB, new Vector3d());
        orientationB.transformInverse(offset);
        final Quaterniond relative = new Quaterniond(orientationB).premul(orientationA.conjugate(new Quaterniond()));
        final Quaterniond target = FluidQuickConnectBlockEntity.matingOrientation(relative, first.getPortFacing(), second.getPortFacing());

        this.removeLock();
        this.lockSmoother = new LockSmoother(ownFirst, offset, relative, target);
        this.lockSmoother.step(this, instant ? 1.0 : 0.0);
        if (instant) {
            this.lockSmoother = null;
        } else {
            SMOOTHING.add(this);
        }
    }

    private static final class LockSmoother {
        private final boolean ownFirst;
        private final Vector3d initialOffset;
        private final Quaterniond initialOrientation;
        private final Quaterniond targetOrientation;
        private int ticks;

        private LockSmoother(final boolean ownFirst, final Vector3d initialOffset, final Quaterniond initialOrientation, final Quaterniond targetOrientation) {
            this.ownFirst = ownFirst;
            this.initialOffset = initialOffset;
            this.initialOrientation = initialOrientation;
            this.targetOrientation = targetOrientation;
        }

        private void step(final PortPairing pairing, final double progress) {
            final PairablePort other = pairing.getPaired();
            if (!(pairing.level() instanceof final ServerLevel level) || other == null) {
                return;
            }
            final PairablePort first = this.ownFirst ? pairing.owner : other;
            final PairablePort second = this.ownFirst ? other : pairing.owner;
            final ServerSubLevel bodyA = (ServerSubLevel) Sable.HELPER.getContaining(first.pairingOwner());
            final ServerSubLevel bodyB = (ServerSubLevel) Sable.HELPER.getContaining(second.pairingOwner());
            final var container = SubLevelContainer.getContainer(level);
            if (bodyA == null || bodyA == bodyB || container == null) {
                return;
            }
            final double lerp = Mth.clamp(progress * progress, 0.0, 1.0);
            final double rotationLerp = Mth.clamp(lerp * 2.0, 0.0, 1.0);
            final Vec3 localA = first.getPairFacePosition();
            final Vec3 localB = second.getPairFacePosition();
            final Vector3d anchorA = new Vector3d(localA.x, localA.y, localA.z);
            final Vector3d anchorB = new Vector3d(localB.x, localB.y, localB.z).fma(1.0 - lerp, this.initialOffset);
            final Quaterniond orientation = this.initialOrientation.slerp(this.targetOrientation, rotationLerp, new Quaterniond());

            pairing.removeConstraint();
            pairing.lock = container.physicsSystem().getPipeline().addConstraint(bodyA, bodyB, new FixedConstraintConfiguration(anchorA, anchorB, orientation));
        }
    }

    public static void physicsTick(final SubLevelPhysicsSystem physicsSystem) {
        if (SMOOTHING.isEmpty()) {
            return;
        }
        final double partial = physicsSystem.getPartialPhysicsTick();
        for (final PortPairing pairing : List.copyOf(SMOOTHING)) {
            final LockSmoother smoother = pairing.lockSmoother;
            if (smoother == null || pairing.be().isRemoved()) {
                SMOOTHING.remove(pairing);
                continue;
            }
            if (pairing.level() == physicsSystem.getLevel()) {
                smoother.step(pairing, (smoother.ticks + partial) / LOCK_TICKS);
            }
        }
    }

    public void removeLock() {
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
    //#endregion

    //#region // --- SAVING AND REMOVAL --- //
    public void write(final CompoundTag tag) {
        if (this.pairedPos != null) {
            tag.put("PairedWith", NbtUtils.writeBlockPos(this.pairedPos));
        }
    }

    public void read(final CompoundTag tag) {
        this.pairedPos = tag.contains("PairedWith") ? NbtUtils.readBlockPos(tag, "PairedWith").orElse(null) : null;
    }

    public void invalidate() {
        this.removeLock();
        final Set<PairablePort> loaded = this.level() != null ? LOADED.get(this.level()) : null;
        if (loaded != null) {
            loaded.remove(this.owner);
        }
    }

    public void destroy() {
        final PairablePort other = this.getPaired();
        if (other != null) {
            other.beforePairChange();
            other.getPairing().removeLock();
            other.getPairing().pairedPos = null;
            other.getPairing().changed();
            other.afterPairChange();
        }
        this.removeLock();
        this.pairedPos = null;
    }

    public void remap(final BlockPos from, final BlockPos to) {
        final PairablePort other = this.getPairedLoose();
        if (other != null && Objects.equals(other.getPairing().pairedPos, from)) {
            other.getPairing().removeLock();
            other.getPairing().pairedPos = to.immutable();
            other.getPairing().be().setChanged();
        }
        this.removeLock();
    }

    @Nullable
    private PairablePort getPairedLoose() {
        final Level level = this.level();
        if (this.pairedPos == null || level == null || !level.isLoaded(this.pairedPos)) {
            return null;
        }
        return level.getBlockEntity(this.pairedPos) instanceof final PairablePort other ? other : null;
    }
    //#endregion
}
