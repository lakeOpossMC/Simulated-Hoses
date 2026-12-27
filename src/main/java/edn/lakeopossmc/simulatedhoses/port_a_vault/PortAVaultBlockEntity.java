package edn.lakeopossmc.simulatedhoses.port_a_vault;

import com.simibubi.create.AllSoundEvents;
import net.createmod.catnip.animation.LerpedFloat;
import net.createmod.catnip.animation.LerpedFloat.Chaser;
import com.simibubi.create.content.kinetics.KineticNetwork;
import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBehaviour.ValueSettings;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBoard;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsFormatter;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollOptionBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import com.simibubi.create.content.kinetics.base.IRotate;
import com.simibubi.create.foundation.utility.CreateLang;
import edn.lakeopossmc.simulatedhoses.HoseDataComponents;
import edn.lakeopossmc.simulatedhoses.SimulatedHosesMod;
import edn.lakeopossmc.simulatedhoses.client.GoggleRows;
import edn.lakeopossmc.simulatedhoses.port_a_vault.client.VaultChargeParticle;
import net.createmod.catnip.lang.LangBuilder;
import net.minecraft.ChatFormatting;
import net.createmod.catnip.math.VecHelper;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.world.phys.Vec3;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;

import java.util.List;
import java.util.UUID;
import org.jetbrains.annotations.Nullable;

// --- PORT-A-VAULT STRESS BATTERY --- //
public class PortAVaultBlockEntity extends GeneratingKineticBlockEntity implements MenuProvider, VaultAccess {
    public static final int CAPACITY = 1_228_800;
    private static final float CHARGE_IMPACT = 8.0F;
    private static final float EFFICIENCY = 1.5F;

    private int charge;
    private boolean discharging;
    private int syncedPercent = -1;
    private VaultStorage storage = new VaultStorage();
    private ItemEnchantments enchantments = ItemEnchantments.EMPTY;
    private final VaultItemHandler itemHandler = new VaultItemHandler(this);
    @Nullable
    private UUID owner;
    private boolean locked;
    private VaultUpgrades upgrades = VaultUpgrades.EMPTY;
    private boolean frogMuted;
    private VaultSettings settings = VaultSettings.DEFAULT;
    private List<ItemStack> categories = List.of();
    private ScrollOptionBehaviour<VaultLockSetting> lockWidget;
    private SpeedWidget speedWidget;
    private int hatchTicks;
    private final LerpedFloat spitProgress = LerpedFloat.linear();
    private ItemStack spitPackage = ItemStack.EMPTY;
    private boolean spitting;
    @Nullable
    private VaultLogistics.ChainSpot spitSpot;
    @Nullable
    private Vec3 spitTarget;
    private boolean catching;
    private boolean sendSpit;
    private final LerpedFloat frogOpen = LerpedFloat.linear().startWithValue(0).chase(0, 0.35, Chaser.LINEAR);
    private String frogName = "";
    private float frogYaw;
    private float frogPitch;

    public PortAVaultBlockEntity(final BlockEntityType<?> type, final BlockPos pos, final BlockState state) {
        super(type, pos, state);
    }

    //#region // --- WIDGETS --- //
    @Override
    public void addBehaviours(final List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        this.lockWidget = new ScrollOptionBehaviour<>(VaultLockSetting.class,
                Component.translatable("simulatedhoses.gui.port_a_vault.lock_setting"), this, new LockWidgetBox()) {
            @Override
            public void setValueSettings(final Player player, final ValueSettings settings, final boolean ctrlDown) {
                if (PortAVaultBlockEntity.this.mayChangeWidget(player)) {
                    super.setValueSettings(player, settings, ctrlDown);
                }
            }
        };
        this.lockWidget.value = VaultLockSetting.OPEN.ordinal();
        this.lockWidget.withCallback(value -> this.setLocked(value == VaultLockSetting.LOCKED.ordinal()));
        behaviours.add(this.lockWidget);
        this.speedWidget = new SpeedWidget();
        behaviours.add(this.speedWidget);
    }

    private boolean mayChangeWidget(final Player player) {
        if (!this.mayAdministrate(player)) {
            player.displayClientMessage(Component.translatable("simulatedhoses.gui.port_a_vault.locked_message"), true);
            return false;
        }
        if (this.owner == null) {
            this.setOwner(player.getUUID());
        }
        return true;
    }

    private static class LockWidgetBox extends ValueBoxTransform.Sided {
        private static final Vector3f FROG_SPOT = new Vector3f(8, 17.7F, 7).div(16);
        private static final Vector3f FROG_HEAD_PIVOT = new Vector3f(8, 15, 6.5F).div(16);

        @Override
        protected Vec3 getSouthLocation() {
            return VecHelper.voxelSpace(8, 8, 15.7);
        }

        @Override
        public Vec3 getLocalOffset(final LevelAccessor level, final BlockPos pos, final BlockState state) {
            if (!state.getValue(PortAVaultBlock.FROG)) {
                return super.getLocalOffset(level, pos, state);
            }
            final PortAVaultBlockEntity vault = level.getBlockEntity(pos) instanceof final PortAVaultBlockEntity be ? be : null;
            final Vector3f spot = new Vector3f(FROG_SPOT).sub(FROG_HEAD_PIVOT)
                    .rotateX((float) Math.toRadians(vault == null ? 0 : -vault.frogPitch)).add(FROG_HEAD_PIVOT)
                    .sub(0.5F, 0, 0.5F)
                    .rotateY((float) Math.toRadians(frogTurn(state, vault))).add(0.5F, 0, 0.5F);
            return new Vec3(spot.x, spot.y, spot.z);
        }

        @Override
        public void rotate(final LevelAccessor level, final BlockPos pos, final BlockState state, final PoseStack ms) {
            if (state.getValue(PortAVaultBlock.FROG)) {
                final PortAVaultBlockEntity vault = level.getBlockEntity(pos) instanceof final PortAVaultBlockEntity be ? be : null;
                ms.mulPose(com.mojang.math.Axis.YP.rotationDegrees(frogTurn(state, vault)));
                ms.mulPose(com.mojang.math.Axis.XP.rotationDegrees(vault == null ? 0 : -vault.frogPitch));
                ms.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180));
                ms.mulPose(com.mojang.math.Axis.XP.rotationDegrees(90));
                return;
            }
            ms.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-state.getValue(PortAVaultBlock.FACING).toYRot()));
            ms.mulPose(com.mojang.math.Axis.XP.rotationDegrees(90));
        }

        private static float frogTurn(final BlockState state, @Nullable final PortAVaultBlockEntity vault) {
            return 180 - state.getValue(PortAVaultBlock.FACING).toYRot() + (vault == null ? 0 : vault.frogYaw);
        }

        @Override
        protected boolean isSideActive(final BlockState state, final Direction direction) {
            return direction == Direction.UP;
        }

        @Override
        public float getScale() {
            return 1 / 3F;
        }
    }

    private static class SpeedWidgetBox extends ValueBoxTransform.Sided {
        @Override
        protected Vec3 getSouthLocation() {
            return VecHelper.voxelSpace(8, 8, 13.1);
        }

        @Override
        protected boolean isSideActive(final BlockState state, final Direction direction) {
            return direction == state.getValue(PortAVaultBlock.FACING).getOpposite();
        }

        @Override
        public float getScale() {
            return 1 / 3F;
        }
    }

    private class SpeedWidget extends ScrollValueBehaviour {
        private static final BehaviourType<SpeedWidget> TYPE = new BehaviourType<>();

        SpeedWidget() {
            super(Component.translatable("simulatedhoses.gui.port_a_vault.speed_setting"), PortAVaultBlockEntity.this, new SpeedWidgetBox());
            this.between(0, VaultSettings.GeneratorSpeed.values().length - 1);
            this.withFormatter(value -> String.valueOf(speed(value).rpm()));
            this.value = VaultSettings.DEFAULT.speed().ordinal();
        }

        static VaultSettings.GeneratorSpeed speed(final int value) {
            final VaultSettings.GeneratorSpeed[] speeds = VaultSettings.GeneratorSpeed.values();
            return speeds[Math.clamp(value, 0, speeds.length - 1)];
        }

        @Override
        public BehaviourType<?> getType() {
            return TYPE;
        }

        @Override
        public int netId() {
            return 1;
        }

        @Override
        public String getClipboardKey() {
            return "GeneratorSpeed";
        }

        @Override
        public void write(final CompoundTag nbt, final HolderLookup.Provider registries, final boolean clientPacket) {
        }

        @Override
        public void read(final CompoundTag nbt, final HolderLookup.Provider registries, final boolean clientPacket) {
        }

        @Override
        public ValueSettingsBoard createBoard(final Player player, final BlockHitResult hitResult) {
            return new ValueSettingsBoard(this.label, this.max, 1,
                    List.of(Component.literal(arrow(0)).withStyle(ChatFormatting.BOLD), Component.literal(arrow(1)).withStyle(ChatFormatting.BOLD)),
                    new ValueSettingsFormatter(settings -> CreateLang.number(speed(settings.value()).rpm())
                            .add(CreateLang.text(arrow(settings.row())).style(ChatFormatting.BOLD)).component()));
        }

        private static String arrow(final int row) {
            return row == 0 ? "\u27f3" : "\u27f2";
        }

        @Override
        public ValueSettings getValueSettings() {
            final VaultSettings settings = PortAVaultBlockEntity.this.settings;
            return new ValueSettings(settings.direction().ordinal(), settings.speed().ordinal());
        }

        @Override
        public void setValueSettings(final Player player, final ValueSettings settings, final boolean ctrlDown) {
            if (settings.equals(this.getValueSettings()) || !PortAVaultBlockEntity.this.mayChangeWidget(player)) {
                return;
            }
            final VaultSettings.GeneratorDirection[] directions = VaultSettings.GeneratorDirection.values();
            PortAVaultBlockEntity.this.setSettings(PortAVaultBlockEntity.this.settings.withGenerator(speed(settings.value()),
                    directions[Math.clamp(settings.row(), 0, directions.length - 1)]));
            this.playFeedbackSound(this);
        }
    }

    private void syncLockWidget() {
        if (this.lockWidget != null) {
            this.lockWidget.value = VaultLockSetting.of(this.locked).ordinal();
        }
    }

    private void syncSpeedWidget() {
        if (this.speedWidget != null) {
            this.speedWidget.value = this.settings.speed().ordinal();
        }
    }
    //#endregion

    @Override
    public void tick() {
        super.tick();
        if (this.level == null) {
            return;
        }
        if (this.level.isClientSide) {
            this.tickParticles();
            this.tickSpitClient();
            return;
        }
        this.tickOpen();
        this.tickFrog();
        if (VaultCompacting.compactedSinceSound(this) && !VaultMute.in(this.upgrades, VaultCompactingUpgradeItem.class)
                && this.level instanceof final ServerLevel serverLevel) {
            final Vec3 at = Vec3.atCenterOf(this.worldPosition);
            PacketDistributor.sendToPlayersTrackingChunk(serverLevel, new ChunkPos(this.worldPosition), new PortAVaultPackets.PressSound(at.x, at.y, at.z));
        }
        if (this.level.getGameTime() % VaultCompacting.PERIOD == 0) {
            VaultCompacting.periodic(this, this.level);
        }
        if (this.level.getGameTime() % VaultProcessing.STEP == 0 && this.level instanceof final ServerLevel serverLevel) {
            VaultProcessing.tick(this, serverLevel, Vec3.atCenterOf(this.worldPosition).add(0, 0.5, 0),
                    payload -> PacketDistributor.sendToPlayersTrackingChunk(serverLevel, new ChunkPos(this.worldPosition), payload));
        }
        final boolean powered = this.getBlockState().getValue(PortAVaultBlock.POWERED);
        if (this.discharging) {
            if (!powered || this.charge <= 0 || this.turnedByOther()) {
                this.setDischarging(false);
            } else if (!this.isOverStressed()) {
                this.setCharge(this.charge - this.drainPerTick());
            }
            return;
        }
        final float speed = Math.abs(this.getSpeed());
        if (speed > 0) {
            this.setCharge(this.charge + Math.round(CHARGE_IMPACT * speed * EFFICIENCY));
        } else if (powered && this.charge > 0 && this.getTheoreticalSpeed() == 0 && !this.hasSource()) {
            this.setDischarging(true);
        }
    }

    //#region // --- OPEN MODEL --- //
    public void hatchUsed() {
        this.hatchTicks = 10;
        this.tickOpen();
    }

    private void tickOpen() {
        if (this.hatchTicks > 0) {
            this.hatchTicks--;
        }
        final boolean viewed = !this.level.getEntitiesOfClass(Player.class, new AABB(this.worldPosition).inflate(8),
                player -> player.containerMenu instanceof final PortAVaultMenu menu && menu.isFor(this)).isEmpty();
        final boolean open = viewed || this.hatchTicks > 0;
        final BlockState state = this.getBlockState();
        if (state.getValue(PortAVaultBlock.OPEN) != open) {
            this.level.setBlock(this.worldPosition, state.setValue(PortAVaultBlock.OPEN, open), Block.UPDATE_CLIENTS);
        }
    }
    //#endregion

    //#region // --- LOGISTICS --- //
    @Nullable
    public Vec3 frogTargetLocation() {
        return this.spitting ? this.spitTarget : null;
    }

    public boolean isSpitting() {
        return this.spitting;
    }

    public float spitProgress(final float partialTicks) {
        return this.spitProgress.getValue(partialTicks);
    }

    public ItemStack spitPackage() {
        return this.spitPackage;
    }

    private void tickFrog() {
        final BlockState state = this.getBlockState();
        final boolean frog = VaultLogisticsUpgradeItem.installed(this.upgrades);
        if (state.getValue(PortAVaultBlock.FROG) != frog) {
            this.level.setBlock(this.worldPosition, state.setValue(PortAVaultBlock.FROG, frog), Block.UPDATE_CLIENTS);
        }
        final Vec3 at = Vec3.atCenterOf(this.worldPosition).add(0, 0.75, 0);
        if (this.spitting) {
            this.spitProgress.tickChaser();
            if (!this.catching && this.spitProgress.getValue() >= 0.5F && !this.spitPackage.isEmpty()) {
                if (this.spitSpot == null || !this.spitSpot.target().export(this.level, this.spitSpot.conveyor(), this.spitPackage, false)) {
                    VaultLogistics.giveBack(this, this.spitPackage, this.level, at);
                }
                this.spitPackage = ItemStack.EMPTY;
            }
            if (this.spitProgress.getValue() >= 1.0F) {
                // * As a frogport's: a caught package is put away once the tongue's back
                if (this.catching && !this.spitPackage.isEmpty()) {
                    VaultLogistics.deliver(this, this.spitPackage, this.level, at);
                }
                this.spitPackage = ItemStack.EMPTY;
                this.spitting = false;
                this.catching = false;
                this.spitSpot = null;
                this.spitProgress.startWithValue(0);
            }
            return;
        }
        final VaultLogisticsData data = VaultLogistics.active(this);
        if (data == null) {
            return;
        }
        final long now = this.level.getGameTime();
        final Vec3 base = VaultLogistics.frogBase(this.worldPosition);
        if (now % VaultLogistics.UNPACK_INTERVAL == 0) {
            VaultLogistics.unpackStored(this, data, this.level, Vec3.atCenterOf(this.worldPosition), base);
        }
        final boolean receives = data.receive() && !data.ownAddress().isBlank();
        if (now % VaultLogistics.PORT_INTERVAL == 0) {
            VaultLogistics.joinNetwork(this, this.level, base, receives ? data.ownAddress() : null);
            VaultListening.listen(this, this.level, base, this.owner, data.listen());
        }
        if (VaultLogistics.queued(this)) {
            final VaultLogistics.ChainSpot spot = VaultLogistics.nearestChain(this.level, base);
            if (spot != null && VaultLogistics.tryQueued(this, this.level, Vec3.atCenterOf(this.worldPosition), address -> VaultLogistics.blocker(this.level, spot.conveyor(), spot.target(), address),
                    box -> this.spit(box, spot))) {
                return;
            }
        }
        if (receives && now % VaultLogistics.CATCH_INTERVAL == 0) {
            final VaultLogistics.Caught caught = VaultLogistics.findCatch(this.level, this, data, base);
            if (caught != null) {
                this.spitPackage = caught.box();
                this.spitTarget = caught.at();
                this.catching = true;
                this.startSpit();
                this.sendSpit = true;
                this.sendData();
                return;
            }
        }
        if (now % VaultLogistics.AUTO_INTERVAL == 0) {
            final VaultLogistics.ChainSpot spot = VaultLogistics.nearestChain(this.level, base);
            if (spot == null) {
                return;
            }
            final ItemStack box = VaultLogistics.nextPackage(this, this.level,
                    address -> VaultLogistics.blocker(this.level, spot.conveyor(), spot.target(), address) == null);
            if (!box.isEmpty()) {
                this.vaultChanged();
                this.spit(box, spot);
            }
        }
    }

    public void spit(final ItemStack box, final VaultLogistics.ChainSpot spot) {
        this.spitPackage = box;
        this.spitSpot = spot;
        this.spitTarget = spot.position();
        this.catching = false;
        this.startSpit();
        this.sendSpit = true;
        this.sendData();
    }

    public boolean isCatching() {
        return this.catching;
    }

    private void startSpit() {
        this.spitting = true;
        this.spitProgress.startWithValue(0);
        this.spitProgress.chase(1, VaultLogistics.SPIT_SPEED, Chaser.LINEAR);
    }

    public void setFrogPose(final float yaw, final float pitch) {
        this.frogYaw = yaw;
        this.frogPitch = pitch;
    }

    public float frogOpen(final float partialTicks) {
        return this.frogOpen.getValue(partialTicks);
    }

    private void tickFrogOpen() {
        final BlockState state = this.getBlockState();
        final float target = state.getValue(PortAVaultBlock.FROG) && state.getValue(PortAVaultBlock.OPEN) ? 1 : 0;
        if (target > 0 && this.frogOpen.getChaseTarget() == 0) {
            VaultLogistics.frogOpenSound(this.level, Vec3.atCenterOf(this.worldPosition), this.frogMuted);
        }
        this.frogOpen.updateChaseTarget(target);
        final boolean wasOpen = this.frogOpen.getValue() > 0;
        this.frogOpen.tickChaser();
        if (wasOpen && this.frogOpen.getValue() == 0) {
            VaultLogistics.frogCloseSound(this.level, Vec3.atCenterOf(this.worldPosition), this.frogMuted);
        }
    }

    private void tickSpitClient() {
        this.tickFrogOpen();
        if (!this.spitting) {
            return;
        }
        final float before = this.spitProgress.getValue();
        this.spitProgress.tickChaser();
        final float now = this.spitProgress.getValue();
        if (now > 0.7F && !this.catching) {
            this.spitPackage = ItemStack.EMPTY;
        }
        final Vec3 target = this.frogTargetLocation();
        if (!this.catching && before < 0.2F && now >= 0.2F && target != null) {
            VaultLogistics.landSound(this.level, target, this.frogMuted);
        }
        if (now >= 1.0F) {
            this.spitting = false;
            this.catching = false;
            this.spitPackage = ItemStack.EMPTY;
            this.spitProgress.startWithValue(0);
        }
    }

    @Override
    protected AABB createRenderBoundingBox() {
        final AABB box = super.createRenderBoundingBox().expandTowards(0, 1, 0);
        final Vec3 target = this.frogTargetLocation();
        return target == null ? box : box.minmax(new AABB(target, target).inflate(1.5));
    }
    //#endregion

    //#region // --- EFFECTS --- //
    private void tickParticles() {
        if (this.discharging || this.getSpeed() == 0 || this.charge >= CAPACITY || this.level.random.nextInt(3) != 0) {
            return;
        }
        VaultChargeParticle.charging(this.level, this.worldPosition, this.getSpeed());
    }

    private void playFilledEffect() {
        AllSoundEvents.CONFIRM.playAt(this.level, this.worldPosition, 0.4F, 1, true);
        VaultChargeParticle.burst(this.level, this.worldPosition, this.getSpeed());
    }
    //#endregion

    private boolean turnedByOther() {
        if (this.hasSource()) {
            return true;
        }
        if (!this.hasNetwork()) {
            return false;
        }
        final KineticNetwork network = this.getOrCreateNetwork();
        return network.sources.keySet().stream().anyMatch(source -> source != this);
    }

    private void setDischarging(final boolean discharging) {
        this.discharging = discharging;
        this.updateGeneratedRotation();
    }

    private void setCharge(final int charge) {
        final int clamped = Math.clamp(charge, 0, CAPACITY);
        if (clamped == this.charge) {
            return;
        }
        final boolean wasFull = this.charge >= CAPACITY;
        this.charge = clamped;
        this.setChanged();
        if (wasFull != (clamped >= CAPACITY) && this.hasNetwork()) {
            this.getOrCreateNetwork().updateStressFor(this, this.calculateStressApplied());
        }
        final int percent = this.chargePercent();
        if (percent != this.syncedPercent) {
            this.syncedPercent = percent;
            this.sendData();
        }
    }

    private int chargePercent() {
        return (int) ((long) this.charge * 100 / CAPACITY);
    }

    //#region // --- KINETICS --- //
    @Override
    public float getGeneratedSpeed() {
        return this.discharging ? this.settings.generatorRpm() : 0;
    }

    private float dischargeSpeed() {
        return this.settings.speed().rpm();
    }

    private int drainPerTick() {
        return (int) Math.max(1, Math.round(CAPACITY / (this.settings.speed().seconds() * 20)));
    }

    @Override
    public float calculateAddedStressCapacity() {
        this.lastCapacityProvided = this.discharging ? (float) (this.settings.speed().stress() / this.dischargeSpeed()) : 0;
        return this.lastCapacityProvided;
    }

    @Override
    public float calculateStressApplied() {
        this.lastStressApplied = this.discharging || this.charge >= CAPACITY ? 0 : CHARGE_IMPACT;
        return this.lastStressApplied;
    }

    @Override
    public boolean addToGoggleTooltip(final List<Component> tooltip, final boolean isPlayerSneaking) {
        if (super.addToGoggleTooltip(tooltip, isPlayerSneaking)) {
            tooltip.add(CommonComponents.EMPTY);
        }
        lang().translate("goggles.stored_stress_stats").forGoggles(tooltip);
        final int percent = this.chargePercent();
        final GoggleRows rows = new GoggleRows();
        if (this.discharging) {
            final float speed = this.dischargeSpeed();
            rows.add(label("goggles.stress_output"),
                    CreateLang.number(Math.round(this.settings.speed().stress())).translate("generic.unit.stress").style(ChatFormatting.AQUA).component());
            rows.add(label("goggles.speed_output"),
                    CreateLang.number(speed).space().translate("generic.unit.rpm").style(IRotate.SpeedLevel.of(speed).getTextColor()).component());
            final int ticks = (int) Math.ceil(this.charge / (float) this.drainPerTick());
            rows.add(label("goggles.remaining"), Component.literal(percent + "%").withStyle(chargeColor(percent))
                    .append(Component.literal(" (" + clock(ticks) + ")").withStyle(ChatFormatting.GRAY)));
        } else {
            final float speed = Math.abs(this.getSpeed());
            final String remaining = speed == 0 ? "--:--"
                    : clock((int) Math.ceil((CAPACITY - this.charge) / (CHARGE_IMPACT * speed * EFFICIENCY)));
            rows.add(label("goggles.charge_progress"), Component.literal(percent + "%").withStyle(chargeColor(percent))
                    .append(Component.literal(" (" + remaining + ")").withStyle(ChatFormatting.GRAY)));
        }
        rows.addTo(tooltip);
        return true;
    }

    private static MutableComponent label(final String key) {
        return Component.translatable(SimulatedHosesMod.MOD_ID + "." + key);
    }

    private static ChatFormatting chargeColor(final int percent) {
        return percent >= 75 ? ChatFormatting.GREEN : percent >= 25 ? ChatFormatting.YELLOW : ChatFormatting.RED;
    }

    private static String clock(final int ticks) {
        final int seconds = Math.max(0, ticks) / 20;
        return String.format("%02d:%02d", seconds / 60, seconds % 60);
    }

    private static LangBuilder lang() {
        return new LangBuilder(SimulatedHosesMod.MOD_ID);
    }
    //#endregion

    //#region // --- STORAGE --- //
    @Override
    public VaultStorage vaultStorage() {
        return this.storage.onInsert(this::compactInserted);
    }

    private void compactInserted(final ItemStack variant) {
        if (this.level != null && !this.level.isClientSide) {
            VaultCompacting.onInsert(this, this.level, variant);
            VaultProcessing.onInsert(this, this.level, variant);
        }
    }

    @Override
    public void vaultChanged() {
        this.storageChanged();
    }

    public void storageChanged() {
        this.setChanged();
    }

    @Override
    public boolean isLocked() {
        return this.locked;
    }

    @Override
    public void setLocked(final boolean locked) {
        if (this.locked == locked) {
            return;
        }
        this.locked = locked;
        this.syncLockWidget();
        this.setChanged();
        this.sendData();
    }

    @Override
    public @Nullable UUID owner() {
        return this.owner;
    }

    @Override
    public void setOwner(final UUID owner) {
        this.owner = owner;
        this.setChanged();
    }

    @Override
    public VaultSettings settings() {
        return this.settings;
    }

    @Override
    public List<ItemStack> categories() {
        return this.categories;
    }

    @Override
    public void setCategories(final List<ItemStack> categories) {
        this.categories = List.copyOf(categories);
        this.setChanged();
    }

    @Override
    public VaultDye color() {
        return this.getBlockState().getValue(PortAVaultBlock.COLOR);
    }

    @Override
    public boolean isEnchanted() {
        return !this.enchantments.isEmpty();
    }

    // * A new generator speed takes effect straight away
    @Override
    public void setSettings(final VaultSettings settings) {
        final boolean speedChanged = settings.generatorRpm() != this.settings.generatorRpm();
        this.settings = settings;
        this.syncSpeedWidget();
        this.setChanged();
        this.sendData();
        if (speedChanged && this.discharging) {
            this.updateGeneratedRotation();
        }
    }

    @Override
    public VaultUpgrades upgrades() {
        return this.upgrades;
    }

    @Override
    public void setUpgrades(final VaultUpgrades upgrades) {
        final String name = frogName(this.upgrades);
        final boolean muted = VaultLogistics.muted(this);
        this.upgrades = upgrades;
        this.setChanged();
        // * Upgrades stay server side
        if (this.level != null && !this.level.isClientSide() && (!name.equals(frogName(upgrades)) || muted != VaultLogistics.muted(this))) {
            this.sendData();
        }
    }

    private static String frogName(final VaultUpgrades upgrades) {
        final int slot = VaultLogisticsUpgradeItem.slotIn(upgrades);
        return slot < 0 ? "" : VaultLogisticsUpgradeItem.data(upgrades.items().get(slot)).ownAddress();
    }

    public String frogName() {
        return this.frogName;
    }

    public VaultItemHandler itemHandler() {
        return this.itemHandler;
    }

    @Override
    public boolean canAccess(final Player player) {
        return !this.isRemoved() && this.level == player.level()
                && player.distanceToSqr(Vec3.atCenterOf(this.worldPosition)) <= 64.0;
    }

    @Override
    public Component getDisplayName() {
        return this.getBlockState().getBlock().getName();
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(final int id, final Inventory inventory, final Player player) {
        return new PortAVaultMenu(id, inventory, this);
    }
    //#endregion

    //#region // --- SAVING --- //
    @Override
    protected void write(final CompoundTag tag, final HolderLookup.Provider registries, final boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putInt("Charge", this.charge);
        tag.putBoolean("Discharging", this.discharging);
        if (clientPacket && !frogName(this.upgrades).isBlank()) {
            tag.putString("FrogName", frogName(this.upgrades));
        }
        if (clientPacket && VaultLogistics.muted(this)) {
            tag.putBoolean("FrogMuted", true);
        }
        if (clientPacket && this.sendSpit) {
            this.sendSpit = false;
            tag.put("Spit", this.spitPackage.saveOptional(registries));
            tag.putBoolean("Catch", this.catching);
            if (this.spitTarget != null) {
                tag.putDouble("SpitX", this.spitTarget.x);
                tag.putDouble("SpitY", this.spitTarget.y);
                tag.putDouble("SpitZ", this.spitTarget.z);
            }
        }
        if (!this.settings.equals(VaultSettings.DEFAULT)) {
            VaultSettings.CODEC.encodeStart(NbtOps.INSTANCE, this.settings).ifSuccess(settings -> tag.put("Settings", settings));
        }
        if (!clientPacket) {
            if (this.owner != null) {
                tag.putUUID("Owner", this.owner);
            }
            tag.putBoolean("Locked", this.locked);
            VaultContents.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), this.storage.toContents())
                    .ifSuccess(contents -> tag.put("Contents", contents));
            if (!this.upgrades.isEmpty()) {
                VaultUpgrades.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), this.upgrades)
                        .ifSuccess(upgrades -> tag.put("Upgrades", upgrades));
            }
            if (!this.categories.isEmpty()) {
                ItemContainerContents.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), ItemContainerContents.fromItems(this.categories))
                        .ifSuccess(categories -> tag.put("Categories", categories));
            }
            if (!this.enchantments.isEmpty()) {
                ItemEnchantments.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), this.enchantments)
                        .ifSuccess(enchantments -> tag.put("Enchantments", enchantments));
            }
        }
    }

    @Override
    protected void read(final CompoundTag tag, final HolderLookup.Provider registries, final boolean clientPacket) {
        final int previous = this.charge;
        this.charge = Math.clamp(tag.getInt("Charge"), 0, CAPACITY);
        this.discharging = tag.getBoolean("Discharging");
        if (clientPacket) {
            this.invalidateRenderBoundingBox();
            this.frogName = tag.getString("FrogName");
            this.frogMuted = tag.getBoolean("FrogMuted");
        }
        if (clientPacket && tag.contains("Spit") && this.level != null) {
            this.spitPackage = ItemStack.parseOptional(registries, tag.getCompound("Spit"));
            this.catching = tag.getBoolean("Catch");
            this.spitTarget = tag.contains("SpitX") ? new Vec3(tag.getDouble("SpitX"), tag.getDouble("SpitY"), tag.getDouble("SpitZ")) : null;
            this.startSpit();
            if (this.catching) {
                VaultLogistics.frogCatchSound(this.level, Vec3.atCenterOf(this.worldPosition), this.frogMuted);
            } else {
                VaultLogistics.frogSpitSound(this.level, Vec3.atCenterOf(this.worldPosition), this.frogMuted);
            }
        }
        this.settings = tag.contains("Settings")
                ? VaultSettings.CODEC.parse(NbtOps.INSTANCE, tag.get("Settings")).result().orElse(VaultSettings.DEFAULT)
                : VaultSettings.DEFAULT;
        if (!clientPacket) {
            this.owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
            this.locked = tag.getBoolean("Locked");
            this.storage = tag.contains("Contents")
                    ? VaultStorage.of(VaultContents.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), tag.get("Contents"))
                    .result().orElse(VaultContents.EMPTY))
                    : new VaultStorage();
            this.enchantments = tag.contains("Enchantments")
                    ? ItemEnchantments.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), tag.get("Enchantments")).result().orElse(ItemEnchantments.EMPTY)
                    : ItemEnchantments.EMPTY;
            this.storage.withLevel(VaultStorage.capacityLevel(this.enchantments));
            this.categories = tag.contains("Categories")
                    ? ItemContainerContents.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), tag.get("Categories")).result()
                    .map(contents -> contents.nonEmptyStream().toList()).orElse(List.of())
                    : List.of();
            this.upgrades = tag.contains("Upgrades")
                    ? VaultUpgrades.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), tag.get("Upgrades")).result().orElse(VaultUpgrades.EMPTY)
                    : VaultUpgrades.EMPTY;
        }
        super.read(tag, registries, clientPacket);
        this.syncSpeedWidget();
        if (!clientPacket) {
            this.syncLockWidget();
        }
        if (clientPacket && this.level != null && previous != 0 && previous != this.charge && this.charge == CAPACITY) {
            this.playFilledEffect();
        }
    }

    @Override
    protected void applyImplicitComponents(final DataComponentInput input) {
        super.applyImplicitComponents(input);
        this.charge = Math.clamp(input.getOrDefault(HoseDataComponents.VAULT_CHARGE.get(), 0), 0, CAPACITY);
        this.enchantments = input.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        this.upgrades = input.getOrDefault(HoseDataComponents.VAULT_UPGRADES.get(), VaultUpgrades.EMPTY);
        this.categories = input.getOrDefault(HoseDataComponents.VAULT_CATEGORIES.get(), ItemContainerContents.EMPTY).nonEmptyStream().map(ItemStack::copy).toList();
        this.settings = input.getOrDefault(HoseDataComponents.VAULT_SETTINGS.get(), VaultSettings.DEFAULT);
        this.storage = VaultStorage.of(input.getOrDefault(HoseDataComponents.VAULT_CONTENTS.get(), VaultContents.EMPTY))
                .withLevel(VaultStorage.capacityLevel(this.enchantments));
        this.owner = input.get(HoseDataComponents.VAULT_OWNER.get());
        this.locked = input.getOrDefault(HoseDataComponents.VAULT_LOCKED.get(), false);
        this.syncLockWidget();
        this.syncSpeedWidget();
    }

    @Override
    protected void collectImplicitComponents(final DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        components.set(HoseDataComponents.VAULT_CHARGE.get(), this.charge);
        components.set(HoseDataComponents.VAULT_CONTENTS.get(), this.storage.toContents());
        if (this.owner != null) {
            components.set(HoseDataComponents.VAULT_OWNER.get(), this.owner);
        }
        components.set(HoseDataComponents.VAULT_LOCKED.get(), this.locked);
        components.set(DataComponents.ENCHANTMENTS, this.enchantments);
        components.set(HoseDataComponents.VAULT_UPGRADES.get(), this.upgrades);
        components.set(HoseDataComponents.VAULT_CATEGORIES.get(), ItemContainerContents.fromItems(this.categories));
        components.set(HoseDataComponents.VAULT_SETTINGS.get(), this.settings);
    }

    @Override
    public void removeComponentsFromTag(final CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        tag.remove("Charge");
        tag.remove("Contents");
        tag.remove("Owner");
        tag.remove("Locked");
        tag.remove("Enchantments");
        tag.remove("Upgrades");
        tag.remove("Categories");
        tag.remove("Settings");
    }
    //#endregion
}
