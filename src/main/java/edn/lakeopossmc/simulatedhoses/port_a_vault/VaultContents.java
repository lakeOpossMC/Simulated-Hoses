package edn.lakeopossmc.simulatedhoses.port_a_vault;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

// --- PORT-A-VAULT CONTENTS --- //
public record VaultContents(List<Entry> entries) {
    public static final VaultContents EMPTY = new VaultContents(List.of());

    public static final Codec<VaultContents> CODEC = Entry.CODEC.listOf().xmap(VaultContents::new, VaultContents::entries);
    public static final StreamCodec<RegistryFriendlyByteBuf, VaultContents> STREAM_CODEC =
            Entry.STREAM_CODEC.apply(ByteBufCodecs.collection(ArrayList::new)).map(VaultContents::new, contents -> new ArrayList<>(contents.entries()));

    public VaultContents {
        entries = List.copyOf(entries);
    }

    public boolean isEmpty() {
        return this.entries.isEmpty();
    }

    public record Entry(ItemStack item, int count, long source) {
        public static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ItemStack.SINGLE_ITEM_CODEC.fieldOf("item").forGetter(Entry::item),
                Codec.INT.fieldOf("count").forGetter(Entry::count),
                Codec.LONG.optionalFieldOf("source", 0L).forGetter(Entry::source)
        ).apply(instance, Entry::new));
        public static final StreamCodec<RegistryFriendlyByteBuf, Entry> STREAM_CODEC = StreamCodec.composite(
                ItemStack.STREAM_CODEC, Entry::item,
                ByteBufCodecs.VAR_INT, Entry::count,
                ByteBufCodecs.VAR_LONG, Entry::source,
                Entry::new);

        public Entry {
            item = item.copyWithCount(1);
        }

        public Entry(final ItemStack item, final int count) {
            this(item, count, 0L);
        }

        @Override
        public boolean equals(final Object other) {
            return other instanceof final Entry entry && this.count == entry.count && this.source == entry.source
                    && ItemStack.isSameItemSameComponents(this.item, entry.item);
        }

        @Override
        public int hashCode() {
            return (ItemStack.hashItemAndComponents(this.item) * 31 + this.count) * 31 + Long.hashCode(this.source);
        }
    }
}
