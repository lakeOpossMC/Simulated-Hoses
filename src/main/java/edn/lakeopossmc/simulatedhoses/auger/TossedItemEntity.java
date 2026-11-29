package edn.lakeopossmc.simulatedhoses.auger;

import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.api.equipment.potatoCannon.PotatoCannonProjectileType;
import edn.lakeopossmc.simulatedhoses.HoseEntityTypes;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

// --- TOSSED ITEM --- //
public class TossedItemEntity extends ItemEntity {
    private static final float KNOCKBACK = 0.4F;
    private static final double REBOUND = -0.1;
    private static final double DEFLECTION = -0.5;
    private static final int DEFLECT_IGNORE_TICKS = 10;
    private static final int INTERCEPT_TICKS = 5;

    private boolean landed;
    private int interceptTicks = -1;
    private int deflectedBy = -1;
    private int deflectedUntil;
    private float speedShare;

    public TossedItemEntity(final EntityType<? extends TossedItemEntity> type, final Level level) {
        super(type, level);
    }

    public TossedItemEntity(final Level level, final double x, final double y, final double z, final ItemStack stack) {
        this(HoseEntityTypes.TOSSED_ITEM.get(), level);
        this.setPos(x, y, z);
        this.setItem(stack);
        this.setYRot(this.random.nextFloat() * 360.0F);
    }

    public void arm(final float speedShare) {
        this.speedShare = speedShare;
    }

    @Override
    public void tick() {
        final Vec3 from = this.position();
        super.tick();
        if (this.onGround() || this.isInWater() || this.isInLava()) {
            this.landed = true;
        }
        if (this.landed || this.isRemoved()) {
            if (this.speedShare > 0.0F && !this.isRemoved() && this.level() instanceof final ServerLevel level
                    && FlingHits.hatch(level, this.getItem(), this.position())) {
                this.discard();
            }
            this.speedShare = 0.0F;
        }
        if (this.speedShare > 0.0F && this.level() instanceof final ServerLevel level) {
            this.checkForHit(level, from);
        }
    }

    public float intercept() {
        this.speedShare = 0.0F;
        if (this.interceptTicks < 0 && this.landed) {
            return 1.0F;
        }
        if (this.interceptTicks < INTERCEPT_TICKS) {
            this.interceptTicks++;
        }
        if (this.interceptTicks >= INTERCEPT_TICKS) {
            this.landed = true;
            return 1.0F;
        }
        final float t = (float) this.interceptTicks / INTERCEPT_TICKS;
        return t * t * (3.0F - 2.0F * t);
    }

    public boolean isTumbling() {
        return !this.landed;
    }

    //#region // --- HITTING THINGS --- //
    private void checkForHit(final ServerLevel level, final Vec3 from) {
        final Vec3 to = this.position();
        final EntityHitResult hit = ProjectileUtil.getEntityHitResult(level, this, from, to,
                this.getBoundingBox().expandTowards(to.subtract(from)).inflate(0.3), this::canHit);
        if (hit != null && hit.getEntity() instanceof final LivingEntity target) {
            this.strike(level, target, hit);
        }
    }

    private boolean canHit(final Entity entity) {
        return entity instanceof final LivingEntity living && living.isAlive() && !living.isSpectator() && living.isPickable()
                && !(entity.getId() == this.deflectedBy && this.tickCount < this.deflectedUntil);
    }

    private void strike(final ServerLevel level, final LivingEntity target, final EntityHitResult hit) {
        final ItemStack stack = this.getItem();
        final Optional<Holder.Reference<PotatoCannonProjectileType>> holder = PotatoCannonProjectileType.getTypeForItem(level.registryAccess(), stack.getItem());
        final PotatoCannonProjectileType potato = holder != null && holder.isPresent() ? holder.get().value() : null;
        final DamageSource source = level.damageSources().thrown(this, null);
        if (target.isDamageSourceBlocked(source)) {
            this.deflect(level, target, source, FlingHits.damage(stack, this.speedShare, potato));
            return;
        }
        final float share = this.speedShare;
        this.speedShare = 0.0F;
        final Vec3 motion = this.getDeltaMovement();
        this.setDeltaMovement(motion.scale(REBOUND));
        this.hurtMarked = true;
        this.pop(level, stack);
        if (potato != null && potato.preEntityHit(stack, hit)) {
            return;
        }
        final float damage = FlingHits.damage(stack, share, potato);
        final boolean hurt = damage > 0.0F && target.hurt(source, damage);
        final float knockback = (potato != null ? potato.knockback() : KNOCKBACK) * share;
        final Vec3 push = new Vec3(motion.x, 0.0, motion.z);
        if (hurt && knockback > 0.0F && push.lengthSqr() > 1.0E-6) {
            final Vec3 along = push.normalize();
            target.knockback(knockback * 0.6, -along.x, -along.z);
        }
        final int used = FlingHits.applyEffects(stack, target);
        if (used > 0) {
            stack.shrink(used);
            if (stack.isEmpty()) {
                this.discard();
                return;
            }
            this.setItem(stack);
        }
        if (FlingHits.hatch(level, stack, this.position())) {
            this.discard();
            return;
        }
        if (potato != null && potato.onEntityHit(stack, hit)) {
            stack.shrink(1);
            if (stack.isEmpty()) {
                this.discard();
            } else {
                this.setItem(stack);
            }
        }
    }

    private void deflect(final ServerLevel level, final LivingEntity blocker, final DamageSource source, final float damage) {
        if (damage > 0.0F) {
            blocker.hurt(source, damage);
        } else {
            level.playSound(null, blocker.getX(), blocker.getY(), blocker.getZ(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1.0F,
                    0.8F + level.random.nextFloat() * 0.4F);
        }
        this.setDeltaMovement(this.getDeltaMovement().scale(DEFLECTION));
        this.hurtMarked = true;
        this.deflectedBy = blocker.getId();
        this.deflectedUntil = this.tickCount + DEFLECT_IGNORE_TICKS;
    }

    private void pop(final ServerLevel level, final ItemStack stack) {
        final Vec3 at = this.position();
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, stack.copyWithCount(1)), at.x, at.y, at.z, 8, 0.1, 0.1, 0.1, 0.1);
        AllSoundEvents.POTATO_HIT.play(level, null, at, 1.0F, 0.9F + level.random.nextFloat() * 0.2F);
    }
    //#endregion
}
