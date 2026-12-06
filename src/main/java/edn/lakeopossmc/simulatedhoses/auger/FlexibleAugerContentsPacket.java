package edn.lakeopossmc.simulatedhoses.auger;

import edn.lakeopossmc.simulatedhoses.SimulatedHosesMod;
import edn.lakeopossmc.simulatedhoses.clamp.LargeClamp;
import edn.lakeopossmc.simulatedhoses.client.LargeClampRenderer;
import edn.lakeopossmc.simulatedhoses.client.FlexibleAugerRenderer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;
import java.util.UUID;

// --- CONTENTS PACKET --- //
public record FlexibleAugerContentsPacket(UUID id, List<ItemStack> items, byte[] cogs, CompoundTag clamps) implements CustomPacketPayload {

    public static final Type<FlexibleAugerContentsPacket> TYPE = new Type<>(SimulatedHosesMod.asResource("flexible_auger_contents"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FlexibleAugerContentsPacket> CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, FlexibleAugerContentsPacket::id,
            ItemStack.OPTIONAL_LIST_STREAM_CODEC, FlexibleAugerContentsPacket::items,
            ByteBufCodecs.BYTE_ARRAY, FlexibleAugerContentsPacket::cogs,
            ByteBufCodecs.COMPOUND_TAG, FlexibleAugerContentsPacket::clamps,
            FlexibleAugerContentsPacket::new);

    public static void register(final RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, CODEC, FlexibleAugerContentsPacket::handle);
    }

    private static void handle(final FlexibleAugerContentsPacket packet, final IPayloadContext context) {
        FlexibleAugerRenderer.receiveContents(packet.id(), packet.items(), packet.cogs());
        LargeClampRenderer.receive(packet.id(), LargeClamp.loadAll(packet.clamps().getList("Clamps", Tag.TAG_COMPOUND)));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
