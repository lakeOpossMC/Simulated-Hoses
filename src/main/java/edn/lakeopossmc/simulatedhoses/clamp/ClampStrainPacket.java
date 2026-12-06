package edn.lakeopossmc.simulatedhoses.clamp;

import edn.lakeopossmc.simulatedhoses.SimulatedHosesMod;
import edn.lakeopossmc.simulatedhoses.client.ClampStrain;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.UUID;

// --- CLAMP STRAIN PACKET --- //
// * How close a clamp is to snapping, in hundredths of its snap threshold; sent only when it changes
public record ClampStrainPacket(BlockPos owner, UUID auger, int clamp, int load) implements CustomPacketPayload {
    public static final UUID NO_AUGER = new UUID(0L, 0L);

    public static final Type<ClampStrainPacket> TYPE = new Type<>(SimulatedHosesMod.asResource("clamp_strain"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ClampStrainPacket> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, ClampStrainPacket::owner,
            UUIDUtil.STREAM_CODEC, ClampStrainPacket::auger,
            ByteBufCodecs.VAR_INT, ClampStrainPacket::clamp,
            ByteBufCodecs.VAR_INT, ClampStrainPacket::load,
            ClampStrainPacket::new);

    public static void register(final RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, CODEC, ClampStrainPacket::handle);
    }

    // * Rounds a load (1 = at the snap threshold) to what gets sent
    public static int quantize(final double load) {
        return (int) Math.round(Math.clamp(load, 0.0, 2.0) * 100.0);
    }

    private static void handle(final ClampStrainPacket packet, final IPayloadContext context) {
        ClampStrain.receive(packet.owner(), NO_AUGER.equals(packet.auger()) ? null : packet.auger(), packet.clamp(), packet.load() / 100.0F);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
