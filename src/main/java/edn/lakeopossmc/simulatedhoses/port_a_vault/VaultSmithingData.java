package edn.lakeopossmc.simulatedhoses.port_a_vault;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.component.ItemContainerContents;

import java.util.List;

// --- SMITHING UPGRADE DATA --- //
public record VaultSmithingData(ItemContainerContents slots, List<VaultSlotSource> sources) {
    public static final int LEFT = 0;
    public static final int RIGHT = 1;
    public static final int TEMPLATE = 2;
    public static final int BASE = 3;
    public static final int ADDITION = 4;
    public static final int SLOTS = 5;
    public static final VaultSmithingData DEFAULT = new VaultSmithingData(ItemContainerContents.EMPTY, List.of());

    public static final Codec<VaultSmithingData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ItemContainerContents.CODEC.optionalFieldOf("slots", ItemContainerContents.EMPTY).forGetter(VaultSmithingData::slots),
            VaultSlotSource.CODEC.listOf().optionalFieldOf("sources", List.of()).forGetter(VaultSmithingData::sources)
    ).apply(instance, VaultSmithingData::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, VaultSmithingData> STREAM_CODEC = StreamCodec.composite(
            ItemContainerContents.STREAM_CODEC, VaultSmithingData::slots,
            VaultSlotSource.STREAM_CODEC.apply(ByteBufCodecs.list()), VaultSmithingData::sources,
            VaultSmithingData::new);

    public VaultSmithingData {
        sources = List.copyOf(sources);
    }

    public VaultSmithingData withSlots(final ItemContainerContents slots, final List<VaultSlotSource> sources) {
        return new VaultSmithingData(slots, sources);
    }
}
