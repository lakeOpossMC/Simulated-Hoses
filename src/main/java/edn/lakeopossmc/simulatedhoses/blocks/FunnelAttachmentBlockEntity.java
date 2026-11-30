package edn.lakeopossmc.simulatedhoses.blocks;

import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.content.logistics.box.PackageEntity;
import com.simibubi.create.content.logistics.box.PackageItem;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour;
import com.simibubi.create.foundation.particle.AirParticleData;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.SubLevel;
import edn.lakeopossmc.simulatedhoses.HoseSoundEvents;
import edn.lakeopossmc.simulatedhoses.SimulatedHosesMod;
import edn.lakeopossmc.simulatedhoses.auger.FlingHits;
import edn.lakeopossmc.simulatedhoses.auger.FlungPackages;
import edn.lakeopossmc.simulatedhoses.auger.TossedItemEntity;
import edn.lakeopossmc.simulatedhoses.client.FunnelAirSound;
import edn.lakeopossmc.simulatedhoses.client.FunnelClogSound;
import net.createmod.catnip.math.VecHelper;
import net.createmod.catnip.platform.CatnipServices;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Clearable;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileItem;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.List;

// --- FUNNEL ATTACHMENT BLOCK ENTITY --- //
public class FunnelAttachmentBlockEntity extends SmartBlockEntity implements MenuProvider, FrequencyHolder, Clearable {
    private static final float MAX_RPM = 256.0F;
    private static final double MAX_FLING_SPEED = 1.12;
    private static final double INTERCEPT_DRAG = 0.7;
    private static final String FIRED_ITEM = SimulatedHosesMod.MOD_ID + ":fired_item";
    private static final double FLING_LIFT = 0.36;
    private static final int FLING_COOLDOWN = 8;
    private static final int MAX_BATCH = 16;
    private static final double MIN_REACH = 1.5;
    private static final double MAX_REACH = 6.0;
    private static final double MAX_PULL = 0.35;
    private static final double SWALLOW_DISTANCE = 0.75;
    private static final double CONE_TIP_RADIUS = 0.6;
    private static final double CONE_SPREAD = Math.tan(Math.toRadians(35.0));
    private static final double MIN_PUFFS = 0.25;
    private static final double MAX_PUFFS = 2.0;
    private static final int WHIRL_INTERVAL = 30;
    private static final double AIR_VOLUME = 0.12;
    private static final double MOUTH_OFFSET = 9.0 / 16.0 - 0.5;

    private final ItemStackHandler buffer = new ItemStackHandler(1) {
        @Override
        protected void onContentsChanged(final int slot) {
            FunnelAttachmentBlockEntity.this.setChanged();
        }
    };
    @Nullable
    private FilteringBehaviour filtering;
    private int cooldown;
    private int whirlCooldown;
    private final List<ItemStack> caught = new ArrayList<>();
    private final List<Float> caughtAngles = new ArrayList<>();
    private static final int MAX_CAUGHT = 1;
    private static final int STUCK_GULP_INTERVAL = 16;
    private static final int PACKAGE_STUCK_TICKS = 12;
    private static final String PULL_TICKS = SimulatedHosesMod.MOD_ID + ":pull_ticks";
    private static final int PACKAGE_TAKEOVER_TICKS = 5;
    private static final double PACKAGE_LIFT = 0.08;
    private int stuckGulpCooldown;
    private final LinkFrequency frequency = new LinkFrequency(this);
    private static final ResourceLocation FREQUENCY_TEXTURE = ResourceLocation.fromNamespaceAndPath(SimulatedHosesMod.MOD_ID, "textures/gui/link_frequency_gui.png");

    public FunnelAttachmentBlockEntity(final BlockEntityType<?> type, final BlockPos pos, final BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(final List<BlockEntityBehaviour> behaviours) {
        if (this.getBlockState().getBlock() instanceof final FunnelAttachmentBlock block && block.isBrass()) {
            this.filtering = new CappedFiltering(this).showCount();
            this.filtering.count = MAX_BATCH;
            behaviours.add(this.filtering);
        }
    }

    public Direction getFacing() {
        return this.getBlockState().getValue(FunnelAttachmentBlock.FACING);
    }

    public boolean isLocked() {
        return this.getBlockState().getValue(FunnelAttachmentBlock.POWERED);
    }

    @Nullable
    public FlexibleAugerConnectorBlockEntity getConnector() {
        return this.level != null && this.level.getBlockEntity(this.worldPosition.relative(this.getFacing().getOpposite()))
                instanceof final FlexibleAugerConnectorBlockEntity connector ? connector : null;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level == null) {
            return;
        }
        if (this.level instanceof ServerLevel) {
            this.frequency.tick();
            this.updatePower();
        }
        final FlexibleAugerConnectorBlockEntity connector = this.getConnector();
        final boolean working = connector != null && !this.isLocked() && !connector.isHeld() && connector.getSpeed() != 0.0F;
        if (this.level instanceof final ServerLevel serverLevel) {
            this.showPushing(connector != null && !connector.isHeld() && connector.getSpeed() != 0.0F && !connector.flowsAway());
            if (!working || !connector.flowsAway()) {
                this.release(serverLevel);
            }
        }
        if (!working) {
            return;
        }
        final double speed = Math.min(Math.abs(connector.getSpeed()), MAX_RPM) / MAX_RPM;
        if (!(this.level instanceof final ServerLevel level)) {
            if (connector.flowsAway() && !this.caught.isEmpty()) {
                this.spawnCloggedAir(speed);
            } else if (connector.flowsAway()) {
                this.spawnSuctionPuffs(speed);
            } else {
                this.spawnMouthSwirl(speed);
            }
            final float airVolume = (float) Math.min(AIR_VOLUME, Math.max(0.01, Math.abs(connector.getSpeed()) / 128.0 * AIR_VOLUME));
            final Vec3 mouth = this.worldMouth();
            final Vec3 facing = this.worldFacing();
            final double reach = reach(speed);
            CatnipServices.PLATFORM.executeOnClientOnly(() -> () -> FunnelAirSound.keepPlaying(this, mouth, facing, reach, CONE_TIP_RADIUS, CONE_SPREAD, airVolume));
            if (!this.caught.isEmpty() && connector.flowsAway()) {
                CatnipServices.PLATFORM.executeOnClientOnly(() -> () -> FunnelClogSound.keepPlaying(this, mouth));
            }
            return;
        }
        this.playWhirlSound(level, speed);
        if (connector.flowsAway()) {
            this.suck(level, speed);
        } else {
            this.fling(level, speed);
        }
    }

    //#region // --- POWER AND FREQUENCY --- //
    public void updatePower() {
        final boolean powered = this.level.hasNeighborSignal(this.worldPosition) || this.frequency.isPowered();
        final BlockState state = this.getBlockState();
        if (state.getValue(FunnelAttachmentBlock.POWERED) != powered) {
            this.level.setBlock(this.worldPosition, state.setValue(FunnelAttachmentBlock.POWERED, powered), 2);
        }
    }

    @Override
    public LinkFrequency getLinkFrequency() {
        return this.frequency;
    }

    @Override
    public void setFrequencies(final ItemStack first, final ItemStack last) {
        if (this.frequency.set(first, last)) {
            this.setChanged();
            this.sendData();
            this.updatePower();
        }
    }

    @Override
    public ResourceLocation getFrequencyTexture() {
        return FREQUENCY_TEXTURE;
    }

    @Override
    public int getFrequencyPanelV() {
        return this.filtering != null ? 108 : 0;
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

    //#region // --- FILTER --- //
    private boolean passes(final ItemStack stack) {
        return this.filtering == null || this.filtering.test(stack);
    }

    private int batchSize() {
        if (this.filtering == null) {
            return 1;
        }
        return this.filtering.anyAmount() ? MAX_BATCH : Math.min(this.filtering.getAmount(), MAX_BATCH);
    }

    private static final class CappedFiltering extends FilteringBehaviour {
        private CappedFiltering(final FunnelAttachmentBlockEntity funnel) {
            super(funnel, new FilterSlot());
        }

        @Override
        public int getMaxStackSize(final ItemStack filter) {
            return Math.min(MAX_BATCH, super.getMaxStackSize(filter));
        }
    }

    private boolean wholeBatchesOnly() {
        return this.filtering != null && !this.filtering.anyAmount() && !this.filtering.upTo;
    }
    //#endregion

    //#region // --- WORLD SPACE --- //
    private Vec3 worldMouth() {
        final Direction facing = this.getFacing();
        final Vec3 local = Vec3.atCenterOf(this.worldPosition).add(facing.getStepX() * MOUTH_OFFSET, facing.getStepY() * MOUTH_OFFSET, facing.getStepZ() * MOUTH_OFFSET);
        return Sable.HELPER.projectOutOfSubLevel(this.level, local);
    }

    private Vec3 worldFacing() {
        final Direction facing = this.getFacing();
        final Vector3d direction = new Vector3d(facing.getStepX(), facing.getStepY(), facing.getStepZ());
        final SubLevel subLevel = Sable.HELPER.getContaining(this);
        if (subLevel != null) {
            subLevel.logicalPose().orientation().transform(direction);
        }
        return new Vec3(direction.x, direction.y, direction.z);
    }
    //#endregion

    //#region // --- SUCKING IN --- //
    private static double reach(final double speed) {
        return MIN_REACH + (MAX_REACH - MIN_REACH) * speed;
    }

    private static boolean inCone(final Vec3 point, final Vec3 mouth, final Vec3 facing, final double reach) {
        final Vec3 offset = point.subtract(mouth);
        final double along = offset.dot(facing);
        if (along < -0.25 || along > reach) {
            return false;
        }
        final double radial = offset.subtract(facing.scale(along)).length();
        return radial <= CONE_TIP_RADIUS + Math.max(along, 0.0) * CONE_SPREAD;
    }

    private static Vec3 pointInCone(final RandomSource random, final Vec3 mouth, final Vec3 facing, final double reach) {
        final Vec3 across = Math.abs(facing.y) < 0.9 ? facing.cross(new Vec3(0, 1, 0)).normalize() : facing.cross(new Vec3(1, 0, 0)).normalize();
        final Vec3 around = facing.cross(across);
        final double along = 0.5 + Math.max(0.0, reach - 0.5) * Math.sqrt(random.nextDouble());
        final double radius = (CONE_TIP_RADIUS + along * CONE_SPREAD) * Math.sqrt(random.nextDouble());
        final double angle = random.nextDouble() * Math.PI * 2.0;
        return mouth.add(facing.scale(along)).add(across.scale(Math.cos(angle) * radius)).add(around.scale(Math.sin(angle) * radius));
    }

    private void suck(final ServerLevel level, final double speed) {
        final Vec3 mouth = this.worldMouth();
        final Vec3 facing = this.worldFacing();

        if (!this.caught.isEmpty() && --this.stuckGulpCooldown <= 0) {
            final ItemStack first = this.caught.get(0);
            if (this.swallow(level, first, mouth, facing, true) > 0) {
                this.stuckGulpCooldown = STUCK_GULP_INTERVAL;
                if (first.isEmpty()) {
                    this.caught.remove(0);
                    this.caughtAngles.remove(0);
                }
                this.sendData();
            }
        }

        final double reach = reach(speed);
        final AABB area = new AABB(mouth, mouth.add(facing.scale(reach))).inflate(CONE_TIP_RADIUS + reach * CONE_SPREAD);

        for (final ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, area)) {
            if (!item.isAlive() || item.getItem().isEmpty() || !this.passes(item.getItem())
                    || !inCone(item.position(), mouth, facing, reach)) {
                continue;
            }
            final float takeover = item instanceof final TossedItemEntity tossed ? tossed.intercept() : 1.0F;
            final Vec3 toMouth = mouth.subtract(item.position());
            if (toMouth.length() < SWALLOW_DISTANCE && this.caught.size() < MAX_CAUGHT) {
                final ItemStack stack = item.getItem().copy();
                if (this.caught.isEmpty()) {
                    this.swallow(level, stack, mouth, facing, false);
                }
                if (!stack.isEmpty()) {
                    this.caught.add(stack);
                    this.caughtAngles.add(level.random.nextFloat() * 360.0F);
                    this.stuckGulpCooldown = STUCK_GULP_INTERVAL;
                }
                item.discard();
                this.sendData();
            } else {
                final Vec3 pull = toMouth.normalize().scale(MAX_PULL * Math.max(speed, 0.15));
                item.setDeltaMovement(takeover < 1.0F ? item.getDeltaMovement().scale(INTERCEPT_DRAG * (1.0F - takeover)).add(pull.scale(takeover))
                        : item.getDeltaMovement().scale(0.5).add(pull));
                item.hurtMarked = true;
            }
        }

        this.suckPackages(level, area, mouth, facing, reach, speed);

        for (final Projectile projectile : level.getEntitiesOfClass(Projectile.class, area)) {
            if (!projectile.isAlive() || !projectile.getPersistentData().contains(FIRED_ITEM)
                    || !inCone(projectile.position(), mouth, facing, reach)) {
                continue;
            }
            final ItemStack stack = ItemStack.parse(level.registryAccess(), projectile.getPersistentData().get(FIRED_ITEM)).orElse(ItemStack.EMPTY);
            if (stack.isEmpty() || !this.passes(stack)) {
                continue;
            }
            projectile.discard();
            final TossedItemEntity item = new TossedItemEntity(level, projectile.getX(), projectile.getY(), projectile.getZ(), stack);
            item.setDeltaMovement(projectile.getDeltaMovement());
            item.setDefaultPickUpDelay();
            level.addFreshEntity(item);
        }
    }

    private void suckPackages(final ServerLevel level, final AABB area, final Vec3 mouth, final Vec3 facing, final double reach, final double speed) {
        for (final PackageEntity box : level.getEntitiesOfClass(PackageEntity.class, area)) {
            final Vec3 centre = box.getBoundingBox().getCenter();
            if (!box.isAlive() || box.getBox().isEmpty() || !this.passes(box.getBox()) || !inCone(centre, mouth, facing, reach)) {
                continue;
            }
            final Vec3 toMouth = mouth.subtract(centre);
            if (toMouth.length() < SWALLOW_DISTANCE + box.getBbWidth() * 0.5) {
                if (!this.caught.isEmpty()) {
                    box.setDeltaMovement(new Vec3(0.0, PACKAGE_LIFT, 0.0));
                    box.hurtMarked = true;
                    continue;
                }
                this.caught.add(box.getBox().copy());
                this.caughtAngles.add(level.random.nextFloat() * 360.0F);
                this.stuckGulpCooldown = PACKAGE_STUCK_TICKS;
                AllSoundEvents.FUNNEL_FLAP.play(level, null, mouth, 6.0F, 0.8F);
                box.discard();
                this.sendData();
                continue;
            }
            final float takeover = packageTakeover(box);
            final Vec3 pull = toMouth.normalize().scale(MAX_PULL * Math.max(speed, 0.15)).add(0.0, PACKAGE_LIFT, 0.0);
            box.setDeltaMovement(takeover < 1.0F ? box.getDeltaMovement().scale(INTERCEPT_DRAG * (1.0F - takeover)).add(pull.scale(takeover))
                    : box.getDeltaMovement().scale(0.5).add(pull));
            box.hurtMarked = true;
        }
    }

    private static float packageTakeover(final PackageEntity box) {
        if (box.onGround()) {
            return 1.0F;
        }
        final CompoundTag data = box.getPersistentData();
        final int ticks = Math.min(PACKAGE_TAKEOVER_TICKS, data.getInt(PULL_TICKS) + 1);
        data.putInt(PULL_TICKS, ticks);
        final float t = (float) ticks / PACKAGE_TAKEOVER_TICKS;
        return t * t * (3.0F - 2.0F * t);
    }

    //#region // --- STUCK IN THE MOUTH --- //
    public List<ItemStack> getCaught() {
        return this.caught;
    }

    public float getCaughtAngle(final int index) {
        return index < this.caughtAngles.size() ? this.caughtAngles.get(index) : 0.0F;
    }

    private void release(final ServerLevel level) {
        if (this.caught.isEmpty()) {
            return;
        }
        final Vec3 mouth = this.worldMouth();
        final Vec3 out = this.worldFacing().scale(0.1);
        for (final ItemStack stack : this.caught) {
            final ItemEntity item = new ItemEntity(level, mouth.x, mouth.y, mouth.z, stack);
            item.setDeltaMovement(out);
            level.addFreshEntity(item);
        }
        this.caught.clear();
        this.caughtAngles.clear();
        this.sendData();
    }
    //#endregion

    private void spawnSuctionPuffs(final double speed) {
        final RandomSource random = this.level.random;
        final double expected = MIN_PUFFS + (MAX_PUFFS - MIN_PUFFS) * speed;
        int puffs = (int) expected;
        if (random.nextDouble() < expected - puffs) {
            puffs++;
        }
        if (puffs == 0) {
            return;
        }
        final Vec3 mouth = this.worldMouth();
        final Vec3 facing = this.worldFacing();
        final double reach = reach(speed);

        for (int i = 0; i < puffs; i++) {
            final Vec3 start = pointInCone(random, mouth, facing, reach);
            final Vec3 toMouth = mouth.subtract(start);
            this.level.addParticle(new AirParticleData(2.0F, (float) (0.08 + 0.32 * speed)), start.x, start.y, start.z, toMouth.x, toMouth.y, toMouth.z);
        }
    }

    private void spawnCloggedAir(final double speed) {
        final RandomSource random = this.level.random;
        final double expected = 2.0 + 3.0 * speed;
        int wisps = (int) expected;
        if (random.nextDouble() < expected - wisps) {
            wisps++;
        }
        final Vec3 mouth = this.worldMouth();
        final Vec3 facing = this.worldFacing();
        final Vec3 across = Math.abs(facing.y) < 0.9 ? facing.cross(new Vec3(0, 1, 0)).normalize() : facing.cross(new Vec3(1, 0, 0)).normalize();
        final Vec3 around = facing.cross(across);

        for (int i = 0; i < wisps; i++) {
            final double out = 0.1 + random.nextDouble() * 0.5;
            final double from = random.nextDouble() * Math.PI * 2.0;
            final double spread = random.nextDouble() * (0.2 + out * 0.6);
            final Vec3 start = mouth.add(facing.scale(out)).add(across.scale(Math.cos(from) * spread)).add(around.scale(Math.sin(from) * spread));
            final double to = random.nextDouble() * Math.PI * 2.0;
            final double rim = 0.2 + random.nextDouble() * 0.2;
            final Vec3 end = mouth.add(facing.scale(0.05)).add(across.scale(Math.cos(to) * rim)).add(around.scale(Math.sin(to) * rim));
            final Vec3 travel = end.subtract(start);
            this.level.addParticle(new AirParticleData(1.5F, (float) (0.02 + 0.04 * speed)), start.x, start.y, start.z, travel.x, travel.y, travel.z);
        }
    }

    private void spawnMouthSwirl(final double speed) {
        final RandomSource random = this.level.random;
        final double expected = 0.4 + 1.1 * speed;
        int wisps = (int) expected;
        if (random.nextDouble() < expected - wisps) {
            wisps++;
        }
        if (wisps == 0) {
            return;
        }
        final Vec3 facing = this.worldFacing();
        final Vec3 centre = this.worldMouth().subtract(facing.scale(0.1));
        final Vec3 across = Math.abs(facing.y) < 0.9 ? facing.cross(new Vec3(0, 1, 0)).normalize() : facing.cross(new Vec3(1, 0, 0)).normalize();
        final Vec3 around = facing.cross(across);
        final double radius = 0.3;

        for (int i = 0; i < wisps; i++) {
            final double from = random.nextDouble() * Math.PI * 2.0;
            final double to = from + Math.PI / 2.0;
            final Vec3 start = centre.add(across.scale(Math.cos(from) * radius)).add(around.scale(Math.sin(from) * radius));
            final Vec3 end = centre.add(across.scale(Math.cos(to) * radius)).add(around.scale(Math.sin(to) * radius)).add(facing.scale(0.15));
            final Vec3 travel = end.subtract(start);
            this.level.addParticle(new AirParticleData(1.0F, (float) (0.03 + 0.07 * speed)), start.x, start.y, start.z, travel.x, travel.y, travel.z);
        }
    }

    private void playWhirlSound(final ServerLevel level, final double speed) {
        if (--this.whirlCooldown > 0) {
            return;
        }
        this.whirlCooldown = WHIRL_INTERVAL + level.random.nextInt(10);
        final Vec3 mouth = this.worldMouth();
        final Vec3 facing = this.worldFacing();
        final double reach = reach(speed);
        for (int i = 0; i < 2; i++) {
            final Vec3 at = pointInCone(level.random, mouth, facing, reach);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.BREEZE_WHIRL, SoundSource.BLOCKS, 1.0F, 1.0F);
        }
    }

    private void showPushing(final boolean pushing) {
        final BlockState state = this.getBlockState();
        if (state.getValue(FunnelAttachmentBlock.PUSHING) != pushing) {
            this.level.setBlock(this.worldPosition, state.setValue(FunnelAttachmentBlock.PUSHING, pushing), 2);
        }
    }

    private int swallow(final ServerLevel level, final ItemStack stack, final Vec3 mouth, final Vec3 facing, final boolean stuck) {
        final int limit = Math.min(stack.getCount(), this.filtering != null ? this.batchSize() : MAX_BATCH);
        final ItemStack left = this.buffer.insertItem(0, stack.copyWithCount(limit), false);
        final int taken = limit - left.getCount();
        if (taken > 0) {
            this.spawnSwallowEffects(level, stack.copyWithCount(1), mouth, facing, stuck);
            stack.shrink(taken);
        }
        return taken;
    }

    private void spawnSwallowEffects(final ServerLevel level, final ItemStack swallowed, final Vec3 mouth, final Vec3 facing,
                                     final boolean stuck) {
        final RandomSource random = level.random;
        AllSoundEvents.FUNNEL_FLAP.play(level, null, mouth, 6.0F, 1.0F);
        final SoundEvent gulp = (stuck ? HoseSoundEvents.FUNNEL_GULP_MUFFLED : HoseSoundEvents.FUNNEL_GULP).get();
        level.playSound(null, mouth.x, mouth.y, mouth.z, gulp, SoundSource.BLOCKS, 0.6F, 0.95F + random.nextFloat() * 0.1F);
        level.playSound(null, mouth.x, mouth.y, mouth.z, SoundEvents.BUNDLE_INSERT, SoundSource.BLOCKS, 0.35F, 0.5F);
        final ItemParticleOption crumbs = new ItemParticleOption(ParticleTypes.ITEM, swallowed);
        final Vec3 inwards = facing.scale(-0.08);
        for (int i = 0; i < 4; i++) {
            final Vec3 crumb = VecHelper.offsetRandomly(inwards, random, 0.06F);
            level.sendParticles(crumbs, mouth.x, mouth.y, mouth.z, 0, crumb.x, crumb.y, crumb.z, 1.0);
        }
    }
    //#endregion

    //#region // --- FLINGING OUT --- //
    private void fling(final ServerLevel level, final double speed) {
        if (this.cooldown > 0) {
            this.cooldown--;
            return;
        }
        final ItemStack held = this.buffer.getStackInSlot(0);
        if (held.isEmpty()) {
            return;
        }
        final int batch = this.batchSize();
        if (this.wholeBatchesOnly() && held.getCount() < batch) {
            return;
        }
        final ItemStack thrown = this.buffer.extractItem(0, batch, false);
        if (thrown.isEmpty()) {
            return;
        }

        final Vec3 facing = this.worldFacing();
        final Vec3 direction = Math.abs(facing.y) < 0.7 ? facing.add(0.0, FLING_LIFT, 0.0).normalize() : facing;
        final Vec3 start = this.worldMouth().add(facing.scale(0.25));
        final Vec3 motion = direction.scale(MAX_FLING_SPEED * Math.sqrt(speed));
        final float share = FlingHits.speedShare((float) (speed * MAX_RPM));
        if (PackageItem.isPackage(thrown)) {
            for (int i = 0; i < thrown.getCount(); i++) {
                FlungPackages.launch(level, start, motion, thrown.copyWithCount(1));
            }
        } else if (share > 0.0F && thrown.is(FlingHits.DISPENSER_FIRED) && thrown.getItem() instanceof final ProjectileItem projectileItem) {
            this.shoot(level, projectileItem, thrown, start, direction, speed);
        } else {
            final TossedItemEntity item = new TossedItemEntity(level, start.x, start.y, start.z, thrown);
            item.setDeltaMovement(motion);
            item.setDefaultPickUpDelay();
            item.arm(share);
            level.addFreshEntity(item);
        }
        this.spawnLaunchBurst(level, start, motion, thrown, speed);
        AllSoundEvents.FWOOMP.play(level, null, start, (float) (0.6 + 0.4 * speed), (float) (0.8 + 0.4 * speed + level.random.nextFloat() * 0.1F));
        this.cooldown = FLING_COOLDOWN;
    }

    private void shoot(final ServerLevel level, final ProjectileItem projectileItem, final ItemStack thrown, final Vec3 start, final Vec3 direction,
                       final double speed) {
        final ProjectileItem.DispenseConfig config = projectileItem.createDispenseConfig();
        final Direction nearest = Direction.getNearest(direction.x, direction.y, direction.z);
        final float power = config.power() * (float) (0.5 + speed);
        for (int i = 0; i < thrown.getCount(); i++) {
            final Projectile projectile = projectileItem.asProjectile(level, start, thrown.copyWithCount(1), nearest);
            projectileItem.shoot(projectile, direction.x, direction.y, direction.z, power, config.uncertainty());
            projectile.getPersistentData().put(FIRED_ITEM, thrown.copyWithCount(1).save(level.registryAccess()));
            level.addFreshEntity(projectile);
        }
    }

    private void spawnLaunchBurst(final ServerLevel level, final Vec3 at, final Vec3 motion, final ItemStack thrown, final double speed) {
        final RandomSource random = level.random;
        final int bursts = 1 + (int) Math.round(3.0 * speed);
        final ItemParticleOption crumbs = new ItemParticleOption(ParticleTypes.ITEM, thrown.copyWithCount(1));
        for (int i = 0; i < bursts; i++) {
            final Vec3 crumb = VecHelper.offsetRandomly(motion.scale(0.1F), random, 0.025F);
            level.sendParticles(crumbs, at.x, at.y, at.z, 0, crumb.x, crumb.y, crumb.z, 1.0);
            final Vec3 gust = VecHelper.offsetRandomly(motion.scale(2.0F), random, 0.5F);
            level.sendParticles(new AirParticleData(1.0F, 0.25F), at.x, at.y, at.z, 0, gust.x, gust.y, gust.z, 1.0);
        }
    }
    //#endregion

    //#region // --- TO THE CONNECTOR --- //
    @Nullable
    public IItemHandler getHandler(@Nullable final Direction side) {
        return side == null || side == this.getFacing().getOpposite() ? this.handler : null;
    }

    private final IItemHandler handler = new IItemHandler() {
        @Override
        public int getSlots() {
            return 1;
        }

        @Override
        public ItemStack getStackInSlot(final int slot) {
            return FunnelAttachmentBlockEntity.this.buffer.getStackInSlot(0);
        }

        @Override
        public ItemStack insertItem(final int slot, final ItemStack stack, final boolean simulate) {
            final FunnelAttachmentBlockEntity funnel = FunnelAttachmentBlockEntity.this;
            if (funnel.isLocked() || !funnel.passes(stack)) {
                return stack;
            }
            return funnel.buffer.insertItem(0, stack, simulate);
        }

        @Override
        public ItemStack extractItem(final int slot, final int amount, final boolean simulate) {
            final FunnelAttachmentBlockEntity funnel = FunnelAttachmentBlockEntity.this;
            return funnel.isLocked() ? ItemStack.EMPTY : funnel.buffer.extractItem(0, amount, simulate);
        }

        @Override
        public int getSlotLimit(final int slot) {
            return 64;
        }

        @Override
        public boolean isItemValid(final int slot, final ItemStack stack) {
            return FunnelAttachmentBlockEntity.this.passes(stack);
        }
    };
    //#endregion

    //#region // --- FILTER SLOT --- //
    private static final class FilterSlot extends ValueBoxTransform.Sided {
        private static final double BACK = 4.0 / 16.0;
        private static final double OUT = 6.55 / 16.0;

        @Override
        public Vec3 getLocalOffset(final LevelAccessor level, final BlockPos pos, final BlockState state) {
            final Direction facing = state.getValue(FunnelAttachmentBlock.FACING);
            final Direction side = this.getSide();
            return new Vec3(0.5, 0.5, 0.5)
                    .add(facing.getStepX() * -BACK, facing.getStepY() * -BACK, facing.getStepZ() * -BACK)
                    .add(side.getStepX() * OUT, side.getStepY() * OUT, side.getStepZ() * OUT);
        }

        @Override
        protected boolean isSideActive(final BlockState state, final Direction direction) {
            final Direction facing = state.getValue(FunnelAttachmentBlock.FACING);
            final boolean rolled = state.getValue(FunnelAttachmentBlock.ROLLED);
            final Direction.Axis axis = facing.getAxis().isVertical() ? (rolled ? Direction.Axis.X : Direction.Axis.Z)
                    : (rolled ? facing.getClockWise().getAxis() : Direction.Axis.Y);
            return direction.getAxis() == axis;
        }

        @Override
        protected Vec3 getSouthLocation() {
            return Vec3.ZERO;
        }

        @Override
        public float getScale() {
            return 4.0F / 16.0F * 2.0F;
        }
    }
    //#endregion

    @Override
    protected void write(final CompoundTag tag, final HolderLookup.Provider registries, final boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        this.frequency.write(tag, registries);
        final ListTag caughtTag = new ListTag();
        for (int i = 0; i < this.caught.size(); i++) {
            final CompoundTag entry = new CompoundTag();
            entry.put("Item", this.caught.get(i).save(registries));
            entry.putFloat("Angle", this.getCaughtAngle(i));
            caughtTag.add(entry);
        }
        tag.put("Caught", caughtTag);
        if (!clientPacket) {
            tag.put("Buffer", this.buffer.serializeNBT(registries));
            tag.putInt("Cooldown", this.cooldown);
        }
    }

    @Override
    protected void read(final CompoundTag tag, final HolderLookup.Provider registries, final boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        this.frequency.read(tag, registries);
        this.caught.clear();
        this.caughtAngles.clear();
        for (final Tag entry : tag.getList("Caught", Tag.TAG_COMPOUND)) {
            final CompoundTag compound = (CompoundTag) entry;
            ItemStack.parse(registries, compound.getCompound("Item")).ifPresent(stack -> {
                this.caught.add(stack);
                this.caughtAngles.add(compound.getFloat("Angle"));
            });
        }
        if (!clientPacket) {
            if (tag.contains("Buffer")) {
                this.buffer.deserializeNBT(registries, tag.getCompound("Buffer"));
            }
            this.cooldown = tag.getInt("Cooldown");
        }
    }

    @Override
    public void invalidate() {
        super.invalidate();
        this.frequency.leave();
    }

    @Override
    public void destroy() {
        super.destroy();
        if (this.level instanceof final ServerLevel level) {
            Containers.dropItemStack(level, this.worldPosition.getX(), this.worldPosition.getY(), this.worldPosition.getZ(), this.buffer.getStackInSlot(0));
            for (final ItemStack stack : this.caught) {
                Containers.dropItemStack(level, this.worldPosition.getX(), this.worldPosition.getY(), this.worldPosition.getZ(), stack);
            }
            this.caught.clear();
            this.caughtAngles.clear();
            this.buffer.setStackInSlot(0, ItemStack.EMPTY);
        }
    }

    @Override
    public void clearContent() {
        this.buffer.setStackInSlot(0, ItemStack.EMPTY);
        this.caught.clear();
        this.caughtAngles.clear();
    }
}
