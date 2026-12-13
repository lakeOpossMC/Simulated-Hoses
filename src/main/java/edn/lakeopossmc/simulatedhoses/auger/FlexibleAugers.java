package edn.lakeopossmc.simulatedhoses.auger;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.api.physics.PhysicsPipeline;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import edn.lakeopossmc.simulatedhoses.HoseConfig;
import edn.lakeopossmc.simulatedhoses.HoseFeedback;
import edn.lakeopossmc.simulatedhoses.HoseItems;
import edn.lakeopossmc.simulatedhoses.SimulatedHosesMod;
import edn.lakeopossmc.simulatedhoses.blocks.KineticLinks;
import edn.lakeopossmc.simulatedhoses.hose.HoseHolderBehavior;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import edn.lakeopossmc.simulatedhoses.clamp.ClampPose;
import edn.lakeopossmc.simulatedhoses.clamp.ClampStrainPacket;
import edn.lakeopossmc.simulatedhoses.clamp.LargeClamp;
import edn.lakeopossmc.simulatedhoses.clamp.LargeClamps;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

// --- EVERY FLEXIBLE AUGER IN A DIMENSION --- //
public final class FlexibleAugers extends SavedData {
    private static final String NAME = SimulatedHosesMod.MOD_ID + "_flexible_augers";
    private static final double SYNC_RANGE = 160.0;
    private static final int RESYNC_INTERVAL = 20;
    private static final double MOVED_SQUARED = 1.0e-6;
    private static final double PICK_UP_SLACK = 1.5;
    private static final double RIP_STRETCH = 0.25;
    private static final ResourceLocation WRENCH_ROTATE = ResourceLocation.fromNamespaceAndPath("create", "wrench_rotate");

    private final Map<UUID, FlexibleAuger> augers = new LinkedHashMap<>();
    private final Map<UUID, double[]> sentPoses = new LinkedHashMap<>();
    private final Map<UUID, List<ItemStack>> sentContents = new LinkedHashMap<>();
    private int resyncTimer;

    public static FlexibleAugers get(final ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(FlexibleAugers::new, FlexibleAugers::load, null), NAME);
    }

    //#region // --- ADDING AND REMOVING --- //
    @Nullable
    public FlexibleAuger byId(final UUID id) {
        return this.augers.get(id);
    }

    @Nullable
    public FlexibleAuger at(final BlockPos pos) {
        for (final FlexibleAuger auger : this.augers.values()) {
            if (auger.uses(pos)) {
                return auger;
            }
        }
        return null;
    }

    @Nullable
    public String connect(final ServerLevel level, final BlockPos start, final BlockPos end) {
        if (start.equals(end)) {
            return "invalid";
        }
        if (this.at(start) != null || this.at(end) != null) {
            return "occupied";
        }
        final FlexibleAuger.Anchor a = FlexibleAuger.Anchor.of(level, start);
        final FlexibleAuger.Anchor b = FlexibleAuger.Anchor.of(level, end);
        if (a == null || b == null) {
            return "invalid";
        }
        final FlexibleAuger auger = FlexibleAuger.between(level, a, b, start, end);
        this.augers.put(auger.id, auger);
        auger.build(level);
        this.setDirty();
        KineticLinks.relink(level, start, end);
        return null;
    }

    public void pickUp(final ServerLevel level, final UUID id, final ServerPlayer player) {
        final FlexibleAuger auger = this.augers.get(id);
        if (auger == null || !inReach(auger, player)) {
            return;
        }
        this.remove(level, auger, false);
        final ItemStack stack = new ItemStack(HoseItems.FLEXIBLE_AUGER.get());
        if (!player.hasInfiniteMaterials() || !player.getInventory().contains(stack)) {
            player.getInventory().placeItemBackInInventory(stack);
        }
    }

    public void resize(final ServerLevel level, final UUID id, final boolean longer, final ServerPlayer player) {
        final FlexibleAuger auger = this.augers.get(id);
        if (auger == null || !inReach(auger, player)) {
            return;
        }
        final int segments = auger.segments + (longer ? 1 : -1);
        final String refusal = longer ? "cant_lengthen" : "cant_shorten";
        if (segments < 1 || longer && FlexibleAugerShape.length(segments) > HoseHolderBehavior.maxHoseLength()) {
            HoseFeedback.showInvalidOperationMessage(player, "item.simulatedhoses.flexible_auger." + refusal);
            return;
        }
        final FlexibleAuger.Anchor a = FlexibleAuger.Anchor.of(level, auger.start);
        final FlexibleAuger.Anchor b = FlexibleAuger.Anchor.of(level, auger.end);
        final ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        if (a == null || b == null || container == null) {
            return;
        }
        final FlexibleAuger.Carried startCarried = FlexibleAuger.carried(level, auger.start, a);
        final FlexibleAuger.Carried endCarried = FlexibleAuger.carried(level, auger.end, b);
        final boolean shared = startCarried != null && startCarried.shares(a.body(), b.body(), endCarried)
                || endCarried != null && endCarried.shares(b.body(), a.body(), startCarried);
        final boolean startFree = startCarried != null && !shared;
        final boolean endFree = endCarried != null && !shared;
        final FlexibleAugerShape.Obstruction obstruction = FlexibleAuger.obstruction(level);
        final FlexibleAuger.Spring spring;
        if (startFree || endFree) {
            spring = auger.spring(longer, startFree ? a : null, endFree ? b : null, obstruction);
        } else {
            final double[] poses = FlexibleAugerShape.fitExactly(a.world(), a.worldFacing(), b.world(), b.worldFacing(), segments, obstruction);
            spring = poses == null ? null : new FlexibleAuger.Spring(poses, 0, null, null);
        }
        if (spring == null) {
            HoseFeedback.showInvalidOperationMessage(player, "item.simulatedhoses.flexible_auger." + refusal);
            return;
        }

        KineticLinks.beforeUnlink(level, auger.start, auger.end);
        auger.unbuild();
        if (spring.startMove() != null) {
            FlexibleAuger.apply(container.physicsSystem(), spring.startMove().carrying(startCarried.partner()));
        }
        if (spring.endMove() != null) {
            FlexibleAuger.apply(container.physicsSystem(), spring.endMove().carrying(endCarried.partner()));
        }
        final FlexibleAuger resized = auger.resized(level, spring.poses(), spring.shift());
        this.augers.put(id, resized);
        this.sentPoses.remove(id);
        this.sentContents.remove(id);
        resized.build(level);
        KineticLinks.relink(level, auger.start, auger.end);
        this.setDirty();

        final Vec3 middle = resized.middle();
        level.playSound(null, middle.x, middle.y, middle.z, longer ? SoundEvents.CHAIN_PLACE : SoundEvents.CHAIN_HIT, SoundSource.BLOCKS, 0.8F, longer ? 0.9F : 1.1F);
    }

    public void toggleCog(final ServerLevel level, final UUID id, final int segment, final ServerPlayer player) {
        final FlexibleAuger auger = this.augers.get(id);
        if (auger == null || segment < 0 || segment >= auger.segments || !inReach(auger, player)) {
            return;
        }
        auger.cogs[segment] = !auger.cogs[segment];
        this.setDirty();
        this.sentContents.remove(auger.id);
        final Vector3d at = FlexibleAugerShape.position(auger.poses, segment, new Vector3d());
        final SoundEvent sound = BuiltInRegistries.SOUND_EVENT.get(WRENCH_ROTATE);
        if (sound != null) {
            level.playSound(null, at.x, at.y, at.z, sound, SoundSource.BLOCKS, 1.0F, level.random.nextFloat() + 0.5F);
        }
    }

    private static boolean inReach(final FlexibleAuger auger, final ServerPlayer player) {
        final double reach = player.blockInteractionRange() + PICK_UP_SLACK;
        final Vec3 eye = player.getEyePosition();
        final Vector3d point = new Vector3d();
        for (int i = 0; i < auger.segments; i++) {
            FlexibleAugerShape.position(auger.poses, i, point);
            if (point.distanceSquared(eye.x, eye.y, eye.z) <= reach * reach) {
                return true;
            }
        }
        return false;
    }

    public void relocate(final BlockPos from, final BlockPos to) {
        for (final FlexibleAuger auger : this.augers.values()) {
            if (auger.uses(from)) {
                auger.relocate(from, to);
                this.sentPoses.remove(auger.id);
                this.setDirty();
            }
        }
    }

    //#region // --- CLAMPS --- //
    public void addClamp(final FlexibleAuger auger, final LargeClamp clamp) {
        auger.clamps.add(clamp);
        this.clampsChanged(auger);
    }

    @Nullable
    public LargeClamp removeClamp(final FlexibleAuger auger, final int id) {
        for (int i = 0; i < auger.clamps.size(); i++) {
            if (auger.clamps.get(i).id == id) {
                final LargeClamp removed = auger.clamps.remove(i);
                this.clampsChanged(auger);
                return removed;
            }
        }
        return null;
    }

    public void moveClamps(final Predicate<BlockPos> moving, final UnaryOperator<LargeClamp> move) {
        for (final FlexibleAuger auger : this.augers.values()) {
            boolean changed = false;
            for (int i = 0; i < auger.clamps.size(); i++) {
                final LargeClamp clamp = auger.clamps.get(i);
                if (moving.test(clamp.support)) {
                    auger.clamps.set(i, move.apply(clamp));
                    changed = true;
                }
            }
            if (changed) {
                this.clampsChanged(auger);
            }
        }
    }

    public void clampRecoloured(final FlexibleAuger auger) {
        this.sentContents.remove(auger.id);
        this.setDirty();
    }

    private void clampsChanged(final FlexibleAuger auger) {
        auger.unbuild();
        this.sentContents.remove(auger.id);
        this.setDirty();
    }

    public void supportRemoved(final ServerLevel level, final SubLevel subLevel) {
        for (final FlexibleAuger auger : this.augers.values()) {
            boolean changed = false;
            for (final Iterator<LargeClamp> it = auger.clamps.iterator(); it.hasNext(); ) {
                final LargeClamp clamp = it.next();
                if (Sable.HELPER.getContaining(level, clamp.support) == subLevel) {
                    it.remove();
                    LargeClamps.popOff(level, clamp, null);
                    changed = true;
                }
            }
            if (changed) {
                this.clampsChanged(auger);
            }
        }
    }

    private boolean checkClamps(final ServerLevel level, final FlexibleAuger auger) {
        boolean changed = false;
        for (final Iterator<LargeClamp> it = auger.clamps.iterator(); it.hasNext(); ) {
            final LargeClamp clamp = it.next();
            boolean drop = clamp.segment < 0 || clamp.segment >= auger.segments;
            if (!drop && ClampPose.supportGone(level, clamp.support)) {
                it.remove();
                LargeClamps.popOff(level, clamp, auger.segmentCenter(clamp.segment, new Vector3d()), null);
                changed = true;
                continue;
            }
            if (!drop && level.isLoaded(clamp.support)) {
                drop = level.getBlockState(clamp.support).getCollisionShape(level, clamp.support).isEmpty();
            }
            if (drop) {
                it.remove();
                LargeClamps.popOff(level, clamp, null);
                changed = true;
            }
        }
        if (changed) {
            this.clampsChanged(auger);
        }
        return changed;
    }

    private boolean ripClamps(final ServerLevel level, final FlexibleAuger auger) {
        final double ripForce = HoseConfig.AUGER_SNAP_FORCE.get();
        final double instantRipForce = HoseConfig.AUGER_INSTANT_SNAP_FORCE.get();
        final int ripTicks = HoseConfig.AUGER_SNAP_DELAY.get();
        final boolean snaps = HoseConfig.CLAMPS_SNAP.get() && !auger.settling();
        LargeClamp worst = null;
        double worstStrain = 0.0;
        for (final LargeClamp clamp : auger.clamps) {
            if (clamp.segment < 0 || clamp.segment >= auger.segments) {
                continue;
            }
            final double force = auger.takeClampForce(clamp.segment);
            final double strain = Math.max(force, auger.overstretchAt(clamp.segment) > RIP_STRETCH ? ripForce * 1.01 : 0.0);
            clamp.strained = snaps && strain > ripForce ? clamp.strained + 1 : 0;
            showStrain(level, auger, clamp, snaps ? strain / ripForce : 0.0);
            if ((strain > instantRipForce && clamp.strained >= 2 || clamp.strained >= ripTicks) && strain > worstStrain) {
                worst = clamp;
                worstStrain = strain;
            }
        }
        if (worst == null) {
            return false;
        }
        showStrain(level, auger, worst, 0.0);
        auger.clamps.remove(worst);
        LargeClamps.rip(level, worst);
        this.clampsChanged(auger);
        return true;
    }

    private static void showStrain(final ServerLevel level, final FlexibleAuger auger, final LargeClamp clamp, final double load) {
        final int sent = ClampStrainPacket.quantize(load);
        if (sent == clamp.sentLoad) {
            return;
        }
        clamp.sentLoad = sent;
        final Vec3 middle = auger.middle();
        PacketDistributor.sendToPlayersNear(level, null, middle.x, middle.y, middle.z, SYNC_RANGE, new ClampStrainPacket(BlockPos.ZERO, auger.id, clamp.id, sent));
    }

    private void slipClamps(final ServerLevel level, final FlexibleAuger auger) {
        for (final LargeClamp clamp : auger.clamps) {
            showStrain(level, auger, clamp, 0.0);
            LargeClamps.rip(level, clamp);
        }
        auger.clamps.clear();
        this.clampsChanged(auger);
    }
    //#endregion

    public void removeAt(final ServerLevel level, final BlockPos pos) {
        final FlexibleAuger auger = this.at(pos);
        if (auger != null) {
            this.remove(level, auger, true);
        }
    }

    public void remove(final ServerLevel level, final FlexibleAuger auger, final boolean dropItem) {
        KineticLinks.beforeUnlink(level, auger.start, auger.end);
        auger.unbuild();
        for (final LargeClamp clamp : auger.clamps) {
            LargeClamps.popOff(level, clamp, null);
        }
        auger.clamps.clear();
        auger.dropContents(level);
        this.augers.remove(auger.id);
        KineticLinks.relink(level, auger.start, auger.end);
        this.sentPoses.remove(auger.id);
        this.sentContents.remove(auger.id);
        this.setDirty();

        final Vec3 middle = auger.middle();
        final ItemParticleOption particle = new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(HoseItems.FLEXIBLE_AUGER.get()));
        final Vector3d point = new Vector3d();
        for (int i = 0; i < auger.segments; i++) {
            FlexibleAugerShape.position(auger.poses, i, point);
            level.sendParticles(particle, point.x, point.y, point.z, 4, 0.15, 0.3, 0.15, 0.05);
        }
        level.playSound(null, middle.x, middle.y, middle.z, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 0.9F, 0.8F);
        if (dropItem) {
            level.addFreshEntity(new ItemEntity(level, middle.x, middle.y, middle.z, new ItemStack(HoseItems.FLEXIBLE_AUGER.get())));
        }
        PacketDistributor.sendToPlayersInDimension(level, FlexibleAugerPacket.removed(auger.id));
    }
    //#endregion

    //#region // --- TICKING --- //
    public static void onPhysicsTick(final SubLevelPhysicsSystem system, final double timeStep) {
        final FlexibleAugers augers = system.getLevel().getDataStorage().get(new SavedData.Factory<>(FlexibleAugers::new, FlexibleAugers::load, null), NAME);
        if (augers == null) {
            return;
        }
        final PhysicsPipeline pipeline = system.getPipeline();
        for (final FlexibleAuger auger : augers.augers.values()) {
            if (auger.isBuilt()) {
                auger.damp(pipeline, timeStep);
                auger.measureClampLoads(timeStep);
            }
        }
    }

    public static void onLevelTick(final LevelTickEvent.Post event) {
        if (event.getLevel() instanceof final ServerLevel level) {
            get(level).tick(level);
        }
    }

    private void tick(final ServerLevel level) {
        if (this.augers.isEmpty()) {
            return;
        }
        final boolean resync = --this.resyncTimer <= 0;
        if (resync) {
            this.resyncTimer = RESYNC_INTERVAL;
        }

        final List<FlexibleAuger> broken = new ArrayList<>();
        for (final FlexibleAuger auger : this.augers.values()) {
            final boolean startLoaded = level.isLoaded(auger.start);
            final boolean endLoaded = level.isLoaded(auger.end);
            if ((startLoaded && FlexibleAuger.Anchor.of(level, auger.start) == null)
                    || (endLoaded && FlexibleAuger.Anchor.of(level, auger.end) == null)) {
                broken.add(auger);
                continue;
            }
            if (!startLoaded || !endLoaded) {
                auger.unbuild();
                continue;
            }
            if (!auger.clamps.isEmpty()) {
                this.checkClamps(level, auger);
                if (auger.isBuilt() && auger.isMissingClamps() && level.getGameTime() % 20 == 0) {
                    auger.unbuild();
                }
            }
            if (!auger.isBuilt() && !auger.build(level)) {
                continue;
            }
            if (!auger.readBack(level)) {
                auger.unbuild();
                continue;
            }
            if (!auger.clamps.isEmpty() && this.ripClamps(level, auger)) {
                continue;
            }
            if (auger.tearsApart()) {
                if (!auger.clamps.isEmpty()) {
                    this.slipClamps(level, auger);
                    continue;
                }
                broken.add(auger);
                continue;
            }
            auger.moveItems(level);
            this.setDirty();
            this.sync(level, auger, resync);
        }
        for (final FlexibleAuger auger : broken) {
            this.remove(level, auger, true);
        }
    }

    private void sync(final ServerLevel level, final FlexibleAuger auger, final boolean resync) {
        final Vec3 middle = auger.middle();
        final double[] sent = this.sentPoses.get(auger.id);
        if (resync || sent == null || moved(sent, auger.poses)) {
            this.sentPoses.put(auger.id, auger.poses.clone());
            PacketDistributor.sendToPlayersNear(level, null, middle.x, middle.y, middle.z, SYNC_RANGE, FlexibleAugerPacket.of(auger, level.getGameTime()));
        }
        final List<ItemStack> contents = auger.contents();
        final List<ItemStack> sentItems = this.sentContents.get(auger.id);
        if (resync || sentItems == null || !ItemStack.listMatches(sentItems, contents)) {
            this.sentContents.put(auger.id, contents);
            PacketDistributor.sendToPlayersNear(level, null, middle.x, middle.y, middle.z, SYNC_RANGE,
                    new FlexibleAugerContentsPacket(auger.id, contents, auger.cogBytes(), clampTag(auger)));
        }
    }

    private static CompoundTag clampTag(final FlexibleAuger auger) {
        final CompoundTag tag = new CompoundTag();
        tag.put("Clamps", LargeClamp.saveAll(auger.clamps));
        return tag;
    }

    private static boolean moved(final double[] before, final double[] now) {
        if (before.length != now.length) {
            return true;
        }
        for (int i = 0; i < now.length; i++) {
            final double difference = now[i] - before[i];
            if (difference * difference > MOVED_SQUARED) {
                return true;
            }
        }
        return false;
    }
    //#endregion

    //#region // --- SAVING --- //
    private FlexibleAugers() {
    }

    private static FlexibleAugers load(final CompoundTag tag, final HolderLookup.Provider registries) {
        final FlexibleAugers augers = new FlexibleAugers();
        final ListTag list = tag.getList("Augers", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            final FlexibleAuger auger = FlexibleAuger.load(list.getCompound(i), registries);
            if (auger != null) {
                augers.augers.put(auger.id, auger);
            }
        }
        return augers;
    }

    @Override
    public CompoundTag save(final CompoundTag tag, final HolderLookup.Provider registries) {
        final ListTag list = new ListTag();
        for (final Iterator<FlexibleAuger> it = this.augers.values().iterator(); it.hasNext(); ) {
            list.add(it.next().save(registries));
        }
        tag.put("Augers", list);
        return tag;
    }
    //#endregion
}
