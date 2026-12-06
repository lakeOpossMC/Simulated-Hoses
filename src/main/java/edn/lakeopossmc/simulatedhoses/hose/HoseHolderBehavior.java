package edn.lakeopossmc.simulatedhoses.hose;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import dev.simulated_team.simulated.content.blocks.rope.RopeStrandHolderBehavior;
import dev.simulated_team.simulated.content.blocks.rope.strand.server.RopeAttachment;
import dev.simulated_team.simulated.content.blocks.rope.strand.server.RopeAttachmentPoint;
import dev.simulated_team.simulated.content.blocks.rope.strand.server.ServerRopeStrand;
import edn.lakeopossmc.simulatedhoses.HoseItems;
import edn.lakeopossmc.simulatedhoses.clamp.ClampedRope;
import edn.lakeopossmc.simulatedhoses.clamp.HoseClamp;
import edn.lakeopossmc.simulatedhoses.clamp.HoseClamps;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

// --- SIMULATED ROPE HOLDER THAT HOLDS HOSES --- //
public class HoseHolderBehavior extends RopeStrandHolderBehavior {

    private final List<HoseClamp> clamps = new ArrayList<>();
    @Nullable
    private UUID clampedStrand;

    public HoseHolderBehavior(final SmartBlockEntity be) {
        super(be);
    }

    //#region // --- CLAMPS --- //
    public List<HoseClamp> getClamps() {
        return this.clamps;
    }

    @Nullable
    public UUID getClampedStrand() {
        return this.clampedStrand;
    }

    public void addClamp(final HoseClamp clamp, final UUID strand) {
        if (!strand.equals(this.clampedStrand)) {
            this.clamps.clear();
            this.clampedStrand = strand;
        }
        this.clamps.add(clamp);
        this.clampsChanged();
        HoseClamps.rebuild(this);
    }

    @Nullable
    public HoseClamp removeClamp(final int id) {
        for (int i = 0; i < this.clamps.size(); i++) {
            if (this.clamps.get(i).id == id) {
                final HoseClamp removed = this.clamps.remove(i);
                this.clampsChanged();
                HoseClamps.rebuild(this);
                return removed;
            }
        }
        return null;
    }

    public void clampsChanged() {
        if (this.clamps.isEmpty()) {
            this.clampedStrand = null;
        }
        this.blockEntity.notifyUpdate();
    }

    private void lendClamps() {
        if (this.getOwnedStrand() instanceof final ClampedRope rope) {
            rope.simulatedhoses$setClampSource(HoseClamps.source(this));
        }
    }

    @Override
    public void tick() {
        if (this.blockEntity.getLevel() instanceof final ServerLevel serverLevel) {
            this.lendClamps();
            super.tick();
            if (!this.clamps.isEmpty()) {
                HoseClamps.track(this);
                HoseClamps.serverTick(serverLevel, this);
            }
            return;
        }
        super.tick();
    }

    @Override
    public void write(final CompoundTag nbt, final HolderLookup.Provider registries, final boolean clientPacket) {
        super.write(nbt, registries, clientPacket);
        if (this.clamps.isEmpty() || this.clampedStrand == null) {
            return;
        }
        final ListTag list = new ListTag();
        for (final HoseClamp clamp : this.clamps) {
            list.add(clamp.save(this.blockEntity.getBlockPos()));
        }
        nbt.put("HoseClamps", list);
        nbt.putUUID("HoseClampedStrand", this.clampedStrand);
    }

    @Override
    public void read(final CompoundTag nbt, final HolderLookup.Provider registries, final boolean clientPacket) {
        super.read(nbt, registries, clientPacket);
        this.clamps.clear();
        this.clampedStrand = nbt.hasUUID("HoseClampedStrand") ? nbt.getUUID("HoseClampedStrand") : null;
        for (final Tag tag : nbt.getList("HoseClamps", Tag.TAG_COMPOUND)) {
            final HoseClamp clamp = HoseClamp.load((CompoundTag) tag, this.blockEntity.getBlockPos());
            if (clamp != null) {
                this.clamps.add(clamp);
            }
        }
        if (this.clamps.isEmpty()) {
            this.clampedStrand = null;
        }
        if (!clientPacket) {
            this.lendClamps();
            if (!this.clamps.isEmpty() && !(this.blockEntity.getLevel() != null && this.blockEntity.getLevel().isClientSide)) {
                HoseClamps.track(this);
                HoseClamps.rebuild(this);
            }
        }
    }
    //#endregion

    @Nullable
    public static HoseHolderBehavior get(final Level level, final BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof final SmartBlockEntity smart
                && smart.getBehaviour(TYPE) instanceof final HoseHolderBehavior holder) {
            return holder;
        }
        return null;
    }

    @Override
    public void destroyRope(@Nullable final ServerPlayer player, @Nullable final Vec3 ropeDropPos, final boolean returnItem) {
        final ServerRopeStrand strand = this.getOwnedStrand();
        final Level level = this.blockEntity.getLevel();

        if (!this.ownsRope() || strand == null || level == null) {
            super.destroyRope(player, ropeDropPos, false);
            return;
        }

        final List<Vector3d> points = strand.getPoints();
        final Vector3d middle = new Vector3d(points.get(points.size() / 2));
        HoseClamps.dropAll(level, this, player);

        super.destroyRope(player, ropeDropPos, false);

        if (level instanceof final ServerLevel serverLevel) {
            final ItemParticleOption particle = new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(HoseItems.HOSE_COUPLER.get()));
            for (final Vector3d point : points) {
                serverLevel.sendParticles(particle, point.x, point.y, point.z, 4, 0.1, 0.1, 0.1, 0.05);
            }
            serverLevel.playSound(null, middle.x, middle.y, middle.z, SoundEvents.COPPER_BREAK, SoundSource.BLOCKS, 0.8F, 1.2F);
        }

        if (!returnItem) {
            return;
        }

        final ItemStack stack = new ItemStack(HoseItems.HOSE_COUPLER.get());
        if (player != null) {
            if (!player.hasInfiniteMaterials() || !player.getInventory().contains(stack)) {
                player.getInventory().placeItemBackInInventory(stack);
            }
        } else {
            if (ropeDropPos != null) {
                middle.set(ropeDropPos.x, ropeDropPos.y, ropeDropPos.z);
            }
            level.addFreshEntity(new ItemEntity(level, middle.x, middle.y, middle.z, stack));
        }
    }

    @Nullable
    public BlockEntity getPartner() {
        final Level level = this.blockEntity.getLevel();
        if (level == null || level.isClientSide) {
            return null;
        }

        final ServerRopeStrand strand = this.getAttachedStrand();
        if (strand == null) {
            return null;
        }

        final RopeAttachment attachment = strand.getAttachment(this.ownsRope() ? RopeAttachmentPoint.END : RopeAttachmentPoint.START);
        if (attachment == null || !level.isLoaded(attachment.blockAttachment())) {
            return null;
        }

        return level.getBlockEntity(attachment.blockAttachment());
    }

    public static double maxHoseLength() {
        try {
            return dev.simulated_team.simulated.service.SimConfigService.INSTANCE.server().blocks.maxRopeRange.get();
        } catch (final Throwable ignored) {
            // * Server settings not loaded yet (main menu), use Simulated's default
            return 40.0;
        }
    }

    public static double winchStretchAllowed() {
        try {
            return dev.simulated_team.simulated.service.SimConfigService.INSTANCE.server().blocks.maxRopeStretchAllowed.get();
        } catch (final Throwable ignored) {
            return 25.0;
        }
    }
}
