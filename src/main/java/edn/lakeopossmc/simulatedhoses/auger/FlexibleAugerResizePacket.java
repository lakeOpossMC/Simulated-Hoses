package edn.lakeopossmc.simulatedhoses.auger;

import edn.lakeopossmc.simulatedhoses.SimulatedHosesMod;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.UUID;

// --- RESIZE PACKET --- //
public record FlexibleAugerResizePacket(UUID id, boolean longer) implements CustomPacketPayload {

    public static final Type<FlexibleAugerResizePacket> TYPE = new Type<>(SimulatedHosesMod.asResource("resize_flexible_auger"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FlexibleAugerResizePacket> CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, FlexibleAugerResizePacket::id,
            ByteBufCodecs.BOOL, FlexibleAugerResizePacket::longer,
            FlexibleAugerResizePacket::new);

    public static void register(final RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(TYPE, CODEC, FlexibleAugerResizePacket::handle);
    }

    private static void handle(final FlexibleAugerResizePacket packet, final IPayloadContext context) {
        if (context.player() instanceof final ServerPlayer player && player.level() instanceof final ServerLevel level) {
            FlexibleAugers.get(level).resize(level, packet.id(), packet.longer(), player);
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
