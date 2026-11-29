package edn.lakeopossmc.simulatedhoses.auger;

import edn.lakeopossmc.simulatedhoses.SimulatedHosesMod;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.UUID;

// --- BREAK PACKET --- //
public record FlexibleAugerBreakPacket(UUID id) implements CustomPacketPayload {

    public static final Type<FlexibleAugerBreakPacket> TYPE = new Type<>(SimulatedHosesMod.asResource("break_flexible_auger"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FlexibleAugerBreakPacket> CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, FlexibleAugerBreakPacket::id,
            FlexibleAugerBreakPacket::new);

    public static void register(final RegisterPayloadHandlersEvent event) {
        event.registrar("1")
                .playToServer(TYPE, CODEC, FlexibleAugerBreakPacket::handle);
    }

    private static void handle(final FlexibleAugerBreakPacket packet, final IPayloadContext context) {
        if (context.player() instanceof final ServerPlayer player && player.level() instanceof final ServerLevel level) {
            FlexibleAugers.get(level).pickUp(level, packet.id(), player);
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
