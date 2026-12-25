package edn.lakeopossmc.simulatedhoses.port_a_vault;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.component.ItemContainerContents;

import java.util.Locale;

// --- COMPACTING UPGRADE DATA --- //
public record VaultCompactingData(ItemContainerContents filters, boolean twoByTwoOnly, boolean onlyReversible, Auto auto) {
    public static final int FILTERS = 8;
    public static final VaultCompactingData DEFAULT = new VaultCompactingData(ItemContainerContents.EMPTY, false, true, Auto.OFF);

    public enum Auto implements StringRepresentable {
        OFF, INSERT, PERIODIC;

        public static final Codec<Auto> CODEC = StringRepresentable.fromEnum(Auto::values);
        public static final StreamCodec<io.netty.buffer.ByteBuf, Auto> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(i -> values()[Math.floorMod(i, values().length)], Auto::ordinal);

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }

        public Auto cycled(final boolean backwards) {
            return values()[Math.floorMod(this.ordinal() + (backwards ? -1 : 1), values().length)];
        }
    }

    public static final Codec<VaultCompactingData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ItemContainerContents.CODEC.optionalFieldOf("filters", ItemContainerContents.EMPTY).forGetter(VaultCompactingData::filters),
            Codec.BOOL.optionalFieldOf("two_by_two_only", DEFAULT.twoByTwoOnly).forGetter(VaultCompactingData::twoByTwoOnly),
            Codec.BOOL.optionalFieldOf("only_reversible", DEFAULT.onlyReversible).forGetter(VaultCompactingData::onlyReversible),
            Auto.CODEC.optionalFieldOf("auto", DEFAULT.auto).forGetter(VaultCompactingData::auto)
    ).apply(instance, VaultCompactingData::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, VaultCompactingData> STREAM_CODEC = StreamCodec.composite(
            ItemContainerContents.STREAM_CODEC, VaultCompactingData::filters,
            ByteBufCodecs.BOOL, VaultCompactingData::twoByTwoOnly,
            ByteBufCodecs.BOOL, VaultCompactingData::onlyReversible,
            Auto.STREAM_CODEC, VaultCompactingData::auto,
            VaultCompactingData::new);

    public VaultCompactingData withFilters(final ItemContainerContents filters) {
        return new VaultCompactingData(filters, this.twoByTwoOnly, this.onlyReversible, this.auto);
    }

    public VaultCompactingData toggledTwoByTwoOnly() {
        return new VaultCompactingData(this.filters, !this.twoByTwoOnly, this.onlyReversible, this.auto);
    }

    public VaultCompactingData toggledOnlyReversible() {
        return new VaultCompactingData(this.filters, this.twoByTwoOnly, !this.onlyReversible, this.auto);
    }

    public VaultCompactingData cycledAuto(final boolean backwards) {
        return new VaultCompactingData(this.filters, this.twoByTwoOnly, this.onlyReversible, this.auto.cycled(backwards));
    }
}
