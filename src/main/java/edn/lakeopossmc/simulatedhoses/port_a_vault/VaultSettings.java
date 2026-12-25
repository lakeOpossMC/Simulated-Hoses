package edn.lakeopossmc.simulatedhoses.port_a_vault;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import edn.lakeopossmc.simulatedhoses.HoseConfig;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

// --- THE GENERATOR SETTINGS FOR ONE PORT-A-VAULT --- //
public record VaultSettings(GeneratorSpeed speed, GeneratorDirection direction) {
    public static final VaultSettings DEFAULT = new VaultSettings(GeneratorSpeed.FAST, GeneratorDirection.FORWARD);

    public static final Codec<VaultSettings> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            GeneratorSpeed.CODEC.optionalFieldOf("generator_speed", DEFAULT.speed).forGetter(VaultSettings::speed),
            GeneratorDirection.CODEC.optionalFieldOf("generator_direction", DEFAULT.direction).forGetter(VaultSettings::direction)
    ).apply(instance, VaultSettings::new));

    public static final StreamCodec<ByteBuf, VaultSettings> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.idMapper(index -> GeneratorSpeed.values()[index], GeneratorSpeed::ordinal), VaultSettings::speed,
            ByteBufCodecs.idMapper(index -> GeneratorDirection.values()[index], GeneratorDirection::ordinal), VaultSettings::direction,
            VaultSettings::new);

    public VaultSettings withGenerator(final GeneratorSpeed speed, final GeneratorDirection direction) {
        return new VaultSettings(speed, direction);
    }

    // * Signed, negative when reversed
    public int generatorRpm() {
        return this.direction == GeneratorDirection.REVERSE ? -this.speed.rpm() : this.speed.rpm();
    }

    //#region // --- VALUES --- //
    // * Like gears: slower gives more stress and lasts longer. Each speed is a step on the ladder 8, 16, 32, 64, 96, 128, 256 RPM,
    // * with stress and duration falling by an even ratio per step between the config's max (8 RPM) and min (256 RPM)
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

        // * Total SU output at this speed
        public double stress() {
            return this.curve(HoseConfig.VAULT_MAX_STRESS.get(), HoseConfig.VAULT_MIN_STRESS.get());
        }

        private double curve(final int slowest, final int fastest) {
            return slowest * Math.pow(fastest / (double) slowest, this.step / (double) LAST_STEP);
        }

        public int rpm() {
            return this.rpm;
        }

        // * How long a full vault runs at this speed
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
    //#endregion
}
