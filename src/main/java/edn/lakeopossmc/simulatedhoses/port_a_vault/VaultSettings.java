package edn.lakeopossmc.simulatedhoses.port_a_vault;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import edn.lakeopossmc.simulatedhoses.HoseConfig;
import edn.lakeopossmc.simulatedhoses.HoseDataComponents;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;

// --- SETTINGS FOR ONE PORT-A-VAULT --- //
public record VaultSettings(boolean hatch, boolean mailbox, boolean ownerPickup, FunnelMode funnels, GeneratorSpeed speed,
                            GeneratorDirection direction, SortOrder sort, boolean bundleClicks) {
    public static final VaultSettings DEFAULT = new VaultSettings(true, false, false, FunnelMode.BOTH, GeneratorSpeed.FAST,
            GeneratorDirection.FORWARD, SortOrder.OLDEST, true);

    public static final Codec<VaultSettings> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.BOOL.optionalFieldOf("hatch", DEFAULT.hatch).forGetter(VaultSettings::hatch),
            Codec.BOOL.optionalFieldOf("mailbox", DEFAULT.mailbox).forGetter(VaultSettings::mailbox),
            Codec.BOOL.optionalFieldOf("owner_pickup", DEFAULT.ownerPickup).forGetter(VaultSettings::ownerPickup),
            FunnelMode.CODEC.optionalFieldOf("funnels", DEFAULT.funnels).forGetter(VaultSettings::funnels),
            GeneratorSpeed.CODEC.optionalFieldOf("generator_speed", DEFAULT.speed).forGetter(VaultSettings::speed),
            GeneratorDirection.CODEC.optionalFieldOf("generator_direction", DEFAULT.direction).forGetter(VaultSettings::direction),
            SortOrder.CODEC.optionalFieldOf("sort", DEFAULT.sort).forGetter(VaultSettings::sort),
            Codec.BOOL.optionalFieldOf("bundle_clicks", DEFAULT.bundleClicks).forGetter(VaultSettings::bundleClicks)
    ).apply(instance, VaultSettings::new));

    public static final StreamCodec<ByteBuf, VaultSettings> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(VaultSettings::unpack, VaultSettings::pack);

    public static VaultSettings of(final ItemStack stack) {
        return stack.getOrDefault(HoseDataComponents.VAULT_SETTINGS.get(), DEFAULT);
    }

    public static void set(final ItemStack stack, final VaultSettings settings) {
        if (settings.equals(DEFAULT)) {
            stack.remove(HoseDataComponents.VAULT_SETTINGS.get());
        } else {
            stack.set(HoseDataComponents.VAULT_SETTINGS.get(), settings);
        }
    }

    //#region // --- PACKED INTO ONE NUMBER --- //
    public int pack() {
        return (this.hatch ? 1 : 0)
                | (this.mailbox ? 1 : 0) << 1
                | (this.ownerPickup ? 1 : 0) << 2
                | (this.bundleClicks ? 1 : 0) << 3
                | this.funnels.ordinal() << 4
                | this.speed.ordinal() << 6
                | this.sort.ordinal() << 8
                | this.direction.ordinal() << 10;
    }

    public static VaultSettings unpack(final int bits) {
        return new VaultSettings((bits & 1) != 0, (bits & 2) != 0, (bits & 4) != 0,
                pick(FunnelMode.values(), bits >> 4), pick(GeneratorSpeed.values(), bits >> 6),
                pick(GeneratorDirection.values(), bits >> 10), pick(SortOrder.values(), bits >> 8), (bits & 8) != 0);
    }

    private static <T> T pick(final T[] values, final int bits) {
        return values[Math.min(bits & 3, values.length - 1)];
    }
    //#endregion

    //#region // --- ENTRIES --- //
    public enum Entry {
        HATCH, MAILBOX, OWNER_PICKUP, FUNNELS, GENERATOR_SPEED, GENERATOR_DIRECTION, SORT, BUNDLE_CLICKS;

        public String key() {
            return this.name().toLowerCase(Locale.ROOT);
        }

        public boolean isToggle() {
            return this == HATCH || this == MAILBOX || this == OWNER_PICKUP || this == BUNDLE_CLICKS;
        }
    }

    public VaultSettings withGenerator(final GeneratorSpeed speed, final GeneratorDirection direction) {
        return new VaultSettings(this.hatch, this.mailbox, this.ownerPickup, this.funnels, speed, direction, this.sort, this.bundleClicks);
    }

    public int generatorRpm() {
        return this.direction == GeneratorDirection.REVERSE ? -this.speed.rpm() : this.speed.rpm();
    }

    public boolean checked(final Entry entry) {
        return switch (entry) {
            case HATCH -> this.hatch;
            case MAILBOX -> this.mailbox;
            case OWNER_PICKUP -> this.ownerPickup;
            case BUNDLE_CLICKS -> this.bundleClicks;
            default -> false;
        };
    }

    public String valueKey(final Entry entry) {
        return switch (entry) {
            case FUNNELS -> this.funnels.getSerializedName();
            case GENERATOR_SPEED -> this.speed.getSerializedName();
            case GENERATOR_DIRECTION -> this.direction.getSerializedName();
            case SORT -> this.sort.getSerializedName();
            default -> "";
        };
    }

    public VaultSettings changed(final Entry entry, final boolean backwards) {
        return switch (entry) {
            case HATCH -> new VaultSettings(!this.hatch, this.mailbox, this.ownerPickup, this.funnels, this.speed, this.direction, this.sort, this.bundleClicks);
            case MAILBOX -> new VaultSettings(this.hatch, !this.mailbox, this.ownerPickup, this.funnels, this.speed, this.direction, this.sort, this.bundleClicks);
            case OWNER_PICKUP -> new VaultSettings(this.hatch, this.mailbox, !this.ownerPickup, this.funnels, this.speed, this.direction, this.sort, this.bundleClicks);
            case FUNNELS -> new VaultSettings(this.hatch, this.mailbox, this.ownerPickup, cycle(FunnelMode.values(), this.funnels, backwards), this.speed, this.direction, this.sort, this.bundleClicks);
            case GENERATOR_SPEED -> this.withGenerator(cycle(GeneratorSpeed.values(), this.speed, backwards), this.direction);
            case GENERATOR_DIRECTION -> this.withGenerator(this.speed, cycle(GeneratorDirection.values(), this.direction, backwards));
            case SORT -> new VaultSettings(this.hatch, this.mailbox, this.ownerPickup, this.funnels, this.speed, this.direction, cycle(SortOrder.values(), this.sort, backwards), this.bundleClicks);
            case BUNDLE_CLICKS -> new VaultSettings(this.hatch, this.mailbox, this.ownerPickup, this.funnels, this.speed, this.direction, this.sort, !this.bundleClicks);
        };
    }

    private static <T extends Enum<T>> T cycle(final T[] values, final T current, final boolean backwards) {
        return values[Math.floorMod(current.ordinal() + (backwards ? -1 : 1), values.length)];
    }
    //#endregion

    //#region // --- VALUES --- //
    public enum FunnelMode implements StringRepresentable {
        BOTH(true, true), INSERT(true, false), EXTRACT(false, true), NONE(false, false);

        public static final Codec<FunnelMode> CODEC = StringRepresentable.fromEnum(FunnelMode::values);
        private final boolean insert;
        private final boolean extract;

        FunnelMode(final boolean insert, final boolean extract) {
            this.insert = insert;
            this.extract = extract;
        }

        public boolean canInsert() {
            return this.insert;
        }

        public boolean canExtract() {
            return this.extract;
        }

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }
    }

    public enum GeneratorSpeed implements StringRepresentable {
        SLOW(8, 0), NORMAL(16, 1), FAST(32, 2);

        public static final Codec<GeneratorSpeed> CODEC = StringRepresentable.fromEnum(GeneratorSpeed::values);
        private static final int LAST_STEP = 6;
        private final int rpm;
        private final int step;

        GeneratorSpeed(final int rpm, final int step) {
            this.rpm = rpm;
            this.step = step;
        }

        public double stress() {
            return this.curve(HoseConfig.VAULT_MAX_STRESS.get(), HoseConfig.VAULT_MIN_STRESS.get());
        }

        private double curve(final int slowest, final int fastest) {
            return slowest * Math.pow(fastest / (double) slowest, this.step / (double) LAST_STEP);
        }

        public int rpm() {
            return this.rpm;
        }

        public double seconds() {
            return this.curve(HoseConfig.VAULT_MAX_DURATION.get(), HoseConfig.VAULT_MIN_DURATION.get());
        }

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }
    }

    public enum GeneratorDirection implements StringRepresentable {
        FORWARD, REVERSE;

        public static final Codec<GeneratorDirection> CODEC = StringRepresentable.fromEnum(GeneratorDirection::values);

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }
    }

    public enum SortOrder implements StringRepresentable {
        OLDEST, NEWEST, NAME, COUNT;

        public static final Codec<SortOrder> CODEC = StringRepresentable.fromEnum(SortOrder::values);

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }
    }
    //#endregion
}
