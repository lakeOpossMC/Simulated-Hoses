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

// --- WRENCH PACKET --- //
public record FlexibleAugerWrenchPacket(UUID id, int segment) implements CustomPacketPayload {

    public static final Type<FlexibleAugerWrenchPacket> TYPE = new Type<>(SimulatedHosesMod.asResource("wrench_flexible_auger"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FlexibleAugerWrenchPacket> CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, FlexibleAugerWrenchPacket::id,
            ByteBufCodecs.VAR_INT, FlexibleAugerWrenchPacket::segment,
            FlexibleAugerWrenchPacket::new);

    public static void register(final RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(TYPE, CODEC, FlexibleAugerWrenchPacket::handle);
    }

    private static void handle(final FlexibleAugerWrenchPacket packet, final IPayloadContext context) {
        if (context.player() instanceof final ServerPlayer player && player.level() instanceof final ServerLevel level) {
            FlexibleAugers.get(level).toggleCog(level, packet.id(), packet.segment(), player);
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
