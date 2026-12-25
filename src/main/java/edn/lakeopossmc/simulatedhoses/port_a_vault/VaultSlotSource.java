package edn.lakeopossmc.simulatedhoses.port_a_vault;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public record VaultSlotSource(int slot, long source, int count) {
    public static final Codec<VaultSlotSource> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("slot").forGetter(VaultSlotSource::slot),
            Codec.LONG.fieldOf("source").forGetter(VaultSlotSource::source),
            Codec.INT.fieldOf("count").forGetter(VaultSlotSource::count)
    ).apply(instance, VaultSlotSource::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, VaultSlotSource> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, VaultSlotSource::slot,
            ByteBufCodecs.VAR_LONG, VaultSlotSource::source,
            ByteBufCodecs.VAR_INT, VaultSlotSource::count,
            VaultSlotSource::new);
}
