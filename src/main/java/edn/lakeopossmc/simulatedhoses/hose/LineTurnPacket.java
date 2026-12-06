package edn.lakeopossmc.simulatedhoses.hose;

import edn.lakeopossmc.simulatedhoses.SimulatedHosesMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

// --- LINE TURN PACKET --- //
public record LineTurnPacket(float yaw, float pitch) implements CustomPacketPayload {

    public static final Type<LineTurnPacket> TYPE = new Type<>(SimulatedHosesMod.asResource("turn_line"));
    public static final StreamCodec<RegistryFriendlyByteBuf, LineTurnPacket> CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, LineTurnPacket::yaw,
            ByteBufCodecs.FLOAT, LineTurnPacket::pitch,
            LineTurnPacket::new);

    public static void register(final RegisterPayloadHandlersEvent event) {
        event.registrar("1")
                .playToServer(TYPE, CODEC, LineTurnPacket::handle);
    }

    private static void handle(final LineTurnPacket packet, final IPayloadContext context) {
        if (context.player() instanceof final ServerPlayer player) {
            LineGrabHandler.turn(player, packet.yaw(), packet.pitch());
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
