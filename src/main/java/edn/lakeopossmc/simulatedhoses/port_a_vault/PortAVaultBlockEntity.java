package edn.lakeopossmc.simulatedhoses.port_a_vault;

import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.content.kinetics.KineticNetwork;
import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBehaviour.ValueSettings;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBoard;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsFormatter;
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
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

// --- PORT-A-VAULT STRESS BATTERY --- //
public class PortAVaultBlockEntity extends GeneratingKineticBlockEntity {
    public static final int CAPACITY = 1_228_800;
    private static final float CHARGE_IMPACT = 8.0F;
    private static final float EFFICIENCY = 1.5F;

    private int charge;
    private boolean discharging;
    private int syncedPercent = -1;
    private VaultSettings settings = VaultSettings.DEFAULT;
    private SpeedWidget speedWidget;

    public PortAVaultBlockEntity(final BlockEntityType<?> type, final BlockPos pos, final BlockState state) {
        super(type, pos, state);
    }

    //#region // --- WIDGETS --- //
    @Override
    public void addBehaviours(final List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        this.speedWidget = new SpeedWidget();
        behaviours.add(this.speedWidget);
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
            if (settings.equals(this.getValueSettings())) {
                return;
            }
            final VaultSettings.GeneratorDirection[] directions = VaultSettings.GeneratorDirection.values();
            PortAVaultBlockEntity.this.setSettings(PortAVaultBlockEntity.this.settings.withGenerator(speed(settings.value()),
                    directions[Math.clamp(settings.row(), 0, directions.length - 1)]));
            this.playFeedbackSound(this);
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
            return;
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
        this.charge = clamped;
        this.setChanged();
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
        this.lastStressApplied = this.discharging ? 0 : CHARGE_IMPACT;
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

    //#region // --- GENERATOR SETTINGS --- //
    public VaultSettings settings() {
        return this.settings;
    }

    // * A new generator speed takes effect straight away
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
    //#endregion

    //#region // --- SAVING --- //
    @Override
    protected void write(final CompoundTag tag, final HolderLookup.Provider registries, final boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putInt("Charge", this.charge);
        tag.putBoolean("Discharging", this.discharging);
        if (!this.settings.equals(VaultSettings.DEFAULT)) {
            VaultSettings.CODEC.encodeStart(NbtOps.INSTANCE, this.settings).ifSuccess(settings -> tag.put("Settings", settings));
        }
    }

    @Override
    protected void read(final CompoundTag tag, final HolderLookup.Provider registries, final boolean clientPacket) {
        final int previous = this.charge;
        this.charge = Math.clamp(tag.getInt("Charge"), 0, CAPACITY);
        this.discharging = tag.getBoolean("Discharging");
        this.settings = tag.contains("Settings")
                ? VaultSettings.CODEC.parse(NbtOps.INSTANCE, tag.get("Settings")).result().orElse(VaultSettings.DEFAULT)
                : VaultSettings.DEFAULT;
        super.read(tag, registries, clientPacket);
        this.syncSpeedWidget();
        if (clientPacket && this.level != null && previous != 0 && previous != this.charge && this.charge == CAPACITY) {
            this.playFilledEffect();
        }
    }

    @Override
    protected void applyImplicitComponents(final DataComponentInput input) {
        super.applyImplicitComponents(input);
        this.charge = Math.clamp(input.getOrDefault(HoseDataComponents.VAULT_CHARGE.get(), 0), 0, CAPACITY);
        this.settings = input.getOrDefault(HoseDataComponents.VAULT_SETTINGS.get(), VaultSettings.DEFAULT);
        this.syncSpeedWidget();
    }

    @Override
    protected void collectImplicitComponents(final DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        components.set(HoseDataComponents.VAULT_CHARGE.get(), this.charge);
        if (!this.settings.equals(VaultSettings.DEFAULT)) {
            components.set(HoseDataComponents.VAULT_SETTINGS.get(), this.settings);
        }
    }

    @Override
    public void removeComponentsFromTag(final CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        tag.remove("Charge");
        tag.remove("Settings");
    }
    //#endregion
}
