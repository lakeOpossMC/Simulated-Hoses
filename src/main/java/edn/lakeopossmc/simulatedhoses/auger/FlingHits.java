package edn.lakeopossmc.simulatedhoses.auger;

import com.simibubi.create.api.equipment.potatoCannon.PotatoCannonProjectileType;
import com.simibubi.create.content.kinetics.fan.processing.AllFanProcessingTypes;
import dev.ryanhcode.sable.mixinterface.block_properties.BlockStateExtension;
import dev.ryanhcode.sable.physics.config.block_properties.PhysicsBlockPropertyTypes;
import edn.lakeopossmc.simulatedhoses.SimulatedHosesMod;
import edn.lakeopossmc.simulatedhoses.fluids.PlantFoodCoating;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Supplier;

// --- WHAT A FLUNG ITEM DOES TO WHAT IT HITS --- //
public final class FlingHits {
    public static final float HARMFUL_RPM = 72.0F;
    public static final float FULL_RPM = 256.0F;
    private static final float SLOWEST_SHARE = 0.5F;

    private static final float WEIGHTLESS_HEARTS = 1.0F;
    private static final float VERY_HEAVY_HEARTS = 3.5F;
    private static final float ABSURD_HEARTS = 5.0F;
    private static final double VERY_HEAVY_MASS = 4.0;
    private static final double ABSURD_MASS = 64.0;
    private static final float SHARP_HEARTS = 1.0F;
    private static final double BOUNCE = 0.9;
    private static final float THORNS_HEARTS = 1.0F;
    private static final int MATURE_FEEDINGS = 4;

    //#region // --- TAGS --- //
    public static final TagKey<Item> DISPENSER_FIRED = tag("dispenser_fired");
    public static final TagKey<Item> HARMLESS = tag("harmless");
    public static final TagKey<Item> SHARP = tag("sharp");

    public static final TagKey<Item> FREEZES_BRIEFLY = tag("freezes_briefly");
    public static final TagKey<Item> FREEZES = tag("freezes");
    public static final TagKey<Item> FREEZES_LONG = tag("freezes_long");
    public static final TagKey<Item> HAUNTS = tag("haunts");
    public static final TagKey<Item> DOUSES = tag("douses");
    public static final TagKey<Item> BOUNCES = tag("bounces");
    public static final TagKey<Item> TELEPORTS = tag("teleports");
    public static final TagKey<Item> CLEANSES = tag("cleanses");
    public static final TagKey<Item> DYES = tag("dyes");
    public static final TagKey<Item> HATS = tag("hats");
    public static final TagKey<Item> EQUIPS = tag("equips");
    public static final TagKey<Item> MATURES = tag("matures");
    public static final TagKey<Item> GOOPS = tag("goops");
    public static final TagKey<Item> NEVER_HATCHES = tag("never_hatches");
    public static final TagKey<Item> IGNITES_BRIEFLY = tag("ignites_briefly");
    public static final TagKey<Item> IGNITES = tag("ignites");
    public static final TagKey<Item> IGNITES_LONG = tag("ignites_long");

    private static final List<Effect> EFFECTS = List.of(
            new Effect(tag("slows"), MobEffects.MOVEMENT_SLOWDOWN, 40, 0),
            new Effect(tag("slows_strongly"), MobEffects.MOVEMENT_SLOWDOWN, 60, 1),
            new Effect(tag("slows_severely"), MobEffects.MOVEMENT_SLOWDOWN, 80, 3),
            new Effect(tag("withers"), MobEffects.WITHER, 100, 0),
            new Effect(tag("blinds"), MobEffects.BLINDNESS, 40, 0),
            new Effect(tag("glows"), MobEffects.GLOWING, 200, 0),
            new Effect(tag("poisons"), MobEffects.POISON, 60, 0),
            new Effect(tag("starves"), MobEffects.HUNGER, 100, 0),
            new Effect(tag("weakens"), MobEffects.WEAKNESS, 100, 0),
            new Effect(tag("nauseates"), MobEffects.CONFUSION, 100, 0),
            new Effect(tag("levitates"), MobEffects.LEVITATION, 40, 0),
            new Effect(tag("darkens"), MobEffects.DARKNESS, 100, 0));

    private record Effect(TagKey<Item> tag, Holder<MobEffect> effect, int ticks, int amplifier) {
    }

    private static TagKey<Item> tag(final String name) {
        return TagKey.create(Registries.ITEM, SimulatedHosesMod.asResource("flung/" + name));
    }
    //#endregion

    private FlingHits() {
    }

    //#region // --- DAMAGE --- //
    public static float speedShare(final float rpm) {
        final float abs = Math.abs(rpm);
        if (abs < HARMFUL_RPM) {
            return 0.0F;
        }
        final float over = Math.min(1.0F, (abs - HARMFUL_RPM) / (FULL_RPM - HARMFUL_RPM));
        return SLOWEST_SHARE + (1.0F - SLOWEST_SHARE) * over;
    }

    public static float damage(final ItemStack stack, final float speedShare, @Nullable final PotatoCannonProjectileType potato) {
        if (stack.is(HARMLESS)) {
            return 0.0F;
        }
        if (potato != null) {
            final float full = potato.damage();
            final float over = (speedShare - SLOWEST_SHARE) / (1.0F - SLOWEST_SHARE);
            return Mth.lerp(Mth.clamp(over, 0.0F, 1.0F), Math.min(2.0F, full), full);
        }
        float hearts = fullSpeedHearts(massOf(stack));
        if (stack.is(SHARP)) {
            hearts += SHARP_HEARTS;
        }
        hearts += thornsLevel(stack) * THORNS_HEARTS;
        return hearts * 2.0F * speedShare;
    }

    static float fullSpeedHearts(final double mass) {
        if (mass <= 0.0) {
            return WEIGHTLESS_HEARTS;
        }
        if (mass <= VERY_HEAVY_MASS) {
            return WEIGHTLESS_HEARTS + (VERY_HEAVY_HEARTS - WEIGHTLESS_HEARTS) * (float) (Math.log1p(mass) / Math.log1p(VERY_HEAVY_MASS));
        }
        final double beyond = Math.log(mass / VERY_HEAVY_MASS) / Math.log(ABSURD_MASS / VERY_HEAVY_MASS);
        return Mth.lerp((float) Math.min(1.0, beyond), VERY_HEAVY_HEARTS, ABSURD_HEARTS);
    }

    static double massOf(final ItemStack stack) {
        if (!(stack.getItem() instanceof final BlockItem blockItem)) {
            return 0.0;
        }
        try {
            final Supplier<?> type = (Supplier<?>) (Object) PhysicsBlockPropertyTypes.MASS;
            final Object mass = ((BlockStateExtension) blockItem.getBlock().defaultBlockState())
                    .sable$getProperty((PhysicsBlockPropertyTypes.PhysicsBlockPropertyType<?>) type.get());
            return mass instanceof final Double value ? value : 1.0;
        } catch (final Throwable ignored) {
            return 1.0;
        }
    }
    //#endregion

    //#region // --- SPECIAL EFFECTS --- //
    public static int applyEffects(final ItemStack stack, final LivingEntity target) {
        final ServerLevel level = (ServerLevel) target.level();
        int used = 0;

        if (stack.is(CLEANSES)) {
            target.removeAllEffects();
        }

        final int frozen = stack.is(FREEZES_LONG) ? 160 : stack.is(FREEZES) ? 80 : stack.is(FREEZES_BRIEFLY) ? 40 : 0;
        if (frozen > 0 && target.canFreeze()) {
            target.setTicksFrozen(Math.max(target.getTicksFrozen(), target.getTicksRequiredToFreeze() + frozen * 2));
        }

        final int fire = stack.is(IGNITES_LONG) ? 8 : stack.is(IGNITES) ? 4 : stack.is(IGNITES_BRIEFLY) ? 2 : 0;
        if (fire > 0) {
            target.igniteForSeconds(fire);
        }

        if (stack.is(HAUNTS)) {
            AllFanProcessingTypes.HAUNTING.affectEntity(target, level);
            level.sendParticles(ParticleTypes.SOUL, target.getX(), target.getY(0.5), target.getZ(), 6, 0.3, 0.4, 0.3, 0.02);
            level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.NEUTRAL, 1.0F,
                    0.8F + level.random.nextFloat() * 0.4F);
        }

        if (stack.is(GOOPS)) {
            PlantFoodCoating.coat(target);
        }

        if (stack.is(DOUSES) || isWaterBottle(stack)) {
            douse(level, target);
        }

        if (stack.is(BOUNCES)) {
            target.setDeltaMovement(target.getDeltaMovement().add(0.0, BOUNCE, 0.0));
            target.hurtMarked = true;
            level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.SLIME_JUMP, SoundSource.NEUTRAL, 1.0F, 1.0F);
        }

        if (stack.is(TELEPORTS)) {
            teleport(level, target);
        }

        if (stack.is(DYES) && target instanceof final Sheep sheep && !sheep.isSheared()) {
            final DyeColor colour = DyeColor.getColor(stack);
            if (colour != null && sheep.getColor() != colour) {
                sheep.setColor(colour);
                level.playSound(null, sheep.getX(), sheep.getY(), sheep.getZ(), SoundEvents.DYE_USE, SoundSource.NEUTRAL, 1.0F, 1.0F);
            }
        }

        if ((stack.is(HATS) || stack.is(EQUIPS)) && thornsLevel(stack) == 0 && showsArmour(target)) {
            final EquipmentSlot slot = stack.is(HATS) ? EquipmentSlot.HEAD : target.getEquipmentSlotForItem(stack);
            if (slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR && target.getItemBySlot(slot).isEmpty()) {
                target.setItemSlot(slot, stack.copyWithCount(1));
                // * A mob drops it again when it dies, like anything it picked up
                if (target instanceof final Mob mob) {
                    mob.setDropChance(slot, 2.0F);
                }
                used++;
            }
        }

        if (stack.is(MATURES) && target instanceof final AgeableMob baby && baby.isBaby()) {
            baby.ageUp(AgeableMob.getSpeedUpSecondsWhenFeeding(-baby.getAge()) * MATURE_FEEDINGS, true);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, baby.getX(), baby.getY(0.5), baby.getZ(), 8, 0.4, 0.4, 0.4, 0.0);
            used = Math.max(used, 1);
        }

        for (final Effect effect : EFFECTS) {
            if (stack.is(effect.tag())) {
                target.addEffect(new MobEffectInstance(effect.effect(), effect.ticks(), effect.amplifier()));
            }
        }
        return used;
    }

    private static boolean showsArmour(final LivingEntity target) {
        return target instanceof Player || target instanceof ArmorStand || target instanceof Zombie || target instanceof AbstractSkeleton
                || target instanceof AbstractPiglin;
    }

    private static int thornsLevel(final ItemStack stack) {
        final ItemEnchantments enchantments = stack.getEnchantments();
        for (final Holder<Enchantment> enchantment : enchantments.keySet()) {
            if (enchantment.is(Enchantments.THORNS)) {
                return enchantments.getLevel(enchantment);
            }
        }
        return 0;
    }

    private static boolean isWaterBottle(final ItemStack stack) {
        final PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
        return stack.is(Items.POTION) && contents != null && contents.is(Potions.WATER);
    }

    private static void douse(final ServerLevel level, final LivingEntity target) {
        target.clearFire();
        if (target.isSensitiveToWater()) {
            target.hurt(level.damageSources().drown(), 2.0F);
        }
        level.sendParticles(ParticleTypes.SPLASH, target.getX(), target.getY(0.6), target.getZ(), 20, 0.3, 0.3, 0.3, 0.1);
        level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.GENERIC_SPLASH, SoundSource.NEUTRAL, 0.8F, 1.0F);
    }

    private static void teleport(final ServerLevel level, final LivingEntity target) {
        final double fromX = target.getX();
        final double fromY = target.getY();
        final double fromZ = target.getZ();
        for (int attempt = 0; attempt < 16; attempt++) {
            final double x = fromX + (level.random.nextDouble() - 0.5) * 16.0;
            final double y = Mth.clamp(fromY + (level.random.nextInt(16) - 8), level.getMinBuildHeight(), level.getMinBuildHeight() + level.getLogicalHeight() - 1);
            final double z = fromZ + (level.random.nextDouble() - 0.5) * 16.0;
            if (target.isPassenger()) {
                target.stopRiding();
            }
            if (target.randomTeleport(x, y, z, true)) {
                level.playSound(null, fromX, fromY, fromZ, SoundEvents.CHORUS_FRUIT_TELEPORT, SoundSource.NEUTRAL, 1.0F, 1.0F);
                level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.CHORUS_FRUIT_TELEPORT, SoundSource.NEUTRAL, 1.0F, 1.0F);
                return;
            }
        }
    }
    //#endregion

    //#region // --- HATCHING --- //
    public static boolean hatch(final ServerLevel level, final ItemStack stack, final Vec3 at) {
        if (!(stack.getItem() instanceof final SpawnEggItem egg) || stack.is(NEVER_HATCHES)) {
            return false;
        }
        final EntityType<?> type = egg.getType(stack);
        final BlockPos pos = BlockPos.containing(at);
        boolean hatched = false;
        for (int i = 0; i < stack.getCount(); i++) {
            hatched |= type.spawn(level, stack, null, pos, MobSpawnType.DISPENSER, true, false) != null;
        }
        if (hatched) {
            level.gameEvent(null, GameEvent.ENTITY_PLACE, pos);
        }
        return hatched;
    }
    //#endregion
}
