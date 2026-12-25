package edn.lakeopossmc.simulatedhoses.port_a_vault;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

import java.util.List;
import java.util.Locale;

// --- LOGISTICS UPGRADE DATA --- //
public record VaultLogisticsData(String address, ItemContainerContents slots, List<VaultSlotSource> sources, String ownAddress, Listen listen,
                                 boolean autoSend, ItemContainerContents filters, boolean receive, boolean autoUnpack,
                                 boolean receiveWorn, boolean wornAutomation, List<ItemStack> outbox) {
    public enum Listen implements StringRepresentable {
        OFF, OWNED, ALL;

        public static final Codec<Listen> CODEC = StringRepresentable.fromEnum(Listen::values);
        public static final StreamCodec<io.netty.buffer.ByteBuf, Listen> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(i -> values()[Math.floorMod(i, values().length)],
                Listen::ordinal);

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }

        public Listen cycled(final boolean backwards) {
            return values()[Math.floorMod(this.ordinal() + (backwards ? -1 : 1), values().length)];
        }
    }

    public static final int MAX_ADDRESS = 50;
    public static final int SLOTS = 9;
    public static final VaultLogisticsData DEFAULT = new VaultLogisticsData("", ItemContainerContents.EMPTY, List.of(), "", Listen.OFF,
            false, ItemContainerContents.EMPTY, true, false, false, false, List.of());

    public static final Codec<VaultLogisticsData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.optionalFieldOf("address", "").forGetter(VaultLogisticsData::address),
            ItemContainerContents.CODEC.optionalFieldOf("slots", ItemContainerContents.EMPTY).forGetter(VaultLogisticsData::slots),
            VaultSlotSource.CODEC.listOf().optionalFieldOf("sources", List.of()).forGetter(VaultLogisticsData::sources),
            Codec.STRING.optionalFieldOf("own_address", "").forGetter(VaultLogisticsData::ownAddress),
            Listen.CODEC.optionalFieldOf("listen", Listen.OFF).forGetter(VaultLogisticsData::listen),
            Codec.BOOL.optionalFieldOf("auto_send", false).forGetter(VaultLogisticsData::autoSend),
            ItemContainerContents.CODEC.optionalFieldOf("filters", ItemContainerContents.EMPTY).forGetter(VaultLogisticsData::filters),
            Codec.BOOL.optionalFieldOf("receive", true).forGetter(VaultLogisticsData::receive),
            Codec.BOOL.optionalFieldOf("auto_unpack", false).forGetter(VaultLogisticsData::autoUnpack),
            Codec.BOOL.optionalFieldOf("receive_worn", false).forGetter(VaultLogisticsData::receiveWorn),
            Codec.BOOL.optionalFieldOf("worn_automation", false).forGetter(VaultLogisticsData::wornAutomation),
            ItemStack.CODEC.listOf().optionalFieldOf("outbox", List.of()).forGetter(VaultLogisticsData::outbox)
    ).apply(instance, VaultLogisticsData::new));

    private static final StreamCodec<io.netty.buffer.ByteBuf, String> ADDRESS = ByteBufCodecs.stringUtf8(MAX_ADDRESS * 4);

    public static final StreamCodec<RegistryFriendlyByteBuf, VaultLogisticsData> STREAM_CODEC = StreamCodec.of(
            (buffer, data) -> {
                ADDRESS.encode(buffer, data.address);
                ItemContainerContents.STREAM_CODEC.encode(buffer, data.slots);
                VaultSlotSource.STREAM_CODEC.apply(ByteBufCodecs.list()).encode(buffer, data.sources);
                ADDRESS.encode(buffer, data.ownAddress);
                Listen.STREAM_CODEC.encode(buffer, data.listen);
                buffer.writeBoolean(data.autoSend);
                ItemContainerContents.STREAM_CODEC.encode(buffer, data.filters);
                buffer.writeBoolean(data.receive);
                buffer.writeBoolean(data.autoUnpack);
                buffer.writeBoolean(data.receiveWorn);
                buffer.writeBoolean(data.wornAutomation);
                ItemStack.LIST_STREAM_CODEC.encode(buffer, data.outbox);
            },
            buffer -> new VaultLogisticsData(ADDRESS.decode(buffer), ItemContainerContents.STREAM_CODEC.decode(buffer),
                    VaultSlotSource.STREAM_CODEC.apply(ByteBufCodecs.list()).decode(buffer), ADDRESS.decode(buffer), Listen.STREAM_CODEC.decode(buffer),
                    buffer.readBoolean(), ItemContainerContents.STREAM_CODEC.decode(buffer), buffer.readBoolean(),
                    buffer.readBoolean(), buffer.readBoolean(), buffer.readBoolean(), ItemStack.LIST_STREAM_CODEC.decode(buffer)));

    public VaultLogisticsData {
        sources = List.copyOf(sources);
        outbox = List.copyOf(outbox);
    }

    public VaultLogisticsData withAddress(final String address) {
        return new VaultLogisticsData(address, this.slots, this.sources, this.ownAddress, this.listen, this.autoSend, this.filters, this.receive,
                this.autoUnpack, this.receiveWorn, this.wornAutomation, this.outbox);
    }

    public VaultLogisticsData withSlots(final ItemContainerContents slots, final List<VaultSlotSource> sources) {
        return new VaultLogisticsData(this.address, slots, sources, this.ownAddress, this.listen, this.autoSend, this.filters, this.receive,
                this.autoUnpack, this.receiveWorn, this.wornAutomation, this.outbox);
    }

    public VaultLogisticsData withOwnAddress(final String ownAddress) {
        return new VaultLogisticsData(this.address, this.slots, this.sources, ownAddress, this.listen, this.autoSend, this.filters, this.receive,
                this.autoUnpack, this.receiveWorn, this.wornAutomation, this.outbox);
    }

    public VaultLogisticsData cycledListen(final boolean backwards) {
        return new VaultLogisticsData(this.address, this.slots, this.sources, this.ownAddress, this.listen.cycled(backwards), this.autoSend, this.filters,
                this.receive, this.autoUnpack, this.receiveWorn, this.wornAutomation, this.outbox);
    }

    public VaultLogisticsData toggledAutoSend() {
        return new VaultLogisticsData(this.address, this.slots, this.sources, this.ownAddress, this.listen, !this.autoSend, this.filters,
                this.receive, this.autoUnpack, this.receiveWorn, this.wornAutomation, this.outbox);
    }

    public VaultLogisticsData toggledReceive() {
        return new VaultLogisticsData(this.address, this.slots, this.sources, this.ownAddress, this.listen, this.autoSend, this.filters, !this.receive,
                this.autoUnpack, this.receiveWorn, this.wornAutomation, this.outbox);
    }

    public VaultLogisticsData toggledAutoUnpack() {
        return new VaultLogisticsData(this.address, this.slots, this.sources, this.ownAddress, this.listen, this.autoSend, this.filters, this.receive,
                !this.autoUnpack, this.receiveWorn, this.wornAutomation, this.outbox);
    }

    public VaultLogisticsData toggledReceiveWorn() {
        return new VaultLogisticsData(this.address, this.slots, this.sources, this.ownAddress, this.listen, this.autoSend, this.filters, this.receive,
                this.autoUnpack, !this.receiveWorn, this.wornAutomation, this.outbox);
    }

    public VaultLogisticsData toggledWornAutomation() {
        return new VaultLogisticsData(this.address, this.slots, this.sources, this.ownAddress, this.listen, this.autoSend, this.filters, this.receive,
                this.autoUnpack, this.receiveWorn, !this.wornAutomation, this.outbox);
    }

    public VaultLogisticsData withFilters(final ItemContainerContents filters) {
        return new VaultLogisticsData(this.address, this.slots, this.sources, this.ownAddress, this.listen, this.autoSend, filters, this.receive,
                this.autoUnpack, this.receiveWorn, this.wornAutomation, this.outbox);
    }

    public VaultLogisticsData withOutbox(final List<ItemStack> outbox) {
        return new VaultLogisticsData(this.address, this.slots, this.sources, this.ownAddress, this.listen, this.autoSend, this.filters, this.receive,
                this.autoUnpack, this.receiveWorn, this.wornAutomation, outbox);
    }
}
