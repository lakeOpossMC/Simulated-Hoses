package edn.lakeopossmc.simulatedhoses.hose;

import edn.lakeopossmc.simulatedhoses.SimulatedHosesMod;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.UUID;

// --- LINE GRAB PACKET --- //
public record LineGrabPacket(boolean auger, UUID line, int index, float fraction, float distance, boolean release) implements CustomPacketPayload {

    public static final Type<LineGrabPacket> TYPE = new Type<>(SimulatedHosesMod.asResource("grab_line"));
    public static final StreamCodec<RegistryFriendlyByteBuf, LineGrabPacket> CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, LineGrabPacket::auger,
            UUIDUtil.STREAM_CODEC, LineGrabPacket::line,
            ByteBufCodecs.VAR_INT, LineGrabPacket::index,
            ByteBufCodecs.FLOAT, LineGrabPacket::fraction,
            ByteBufCodecs.FLOAT, LineGrabPacket::distance,
            ByteBufCodecs.BOOL, LineGrabPacket::release,
            LineGrabPacket::new);

    public static void register(final RegisterPayloadHandlersEvent event) {
        event.registrar("2")
                .playToServer(TYPE, CODEC, LineGrabPacket::handle);
    }

    private static void handle(final LineGrabPacket packet, final IPayloadContext context) {
        if (!(context.player() instanceof final ServerPlayer player)) {
            return;
        }
        if (packet.release()) {
            LineGrabHandler.release(player);
        } else {
            LineGrabHandler.hold(player, packet.auger() ? LineGrabHandler.Kind.AUGER : LineGrabHandler.Kind.HOSE,
                    packet.line(), packet.index(), packet.fraction(), packet.distance());
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
