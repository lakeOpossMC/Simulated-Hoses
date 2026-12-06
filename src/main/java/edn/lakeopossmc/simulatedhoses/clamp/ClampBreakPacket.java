package edn.lakeopossmc.simulatedhoses.clamp;

import edn.lakeopossmc.simulatedhoses.SimulatedHosesMod;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.UUID;

// --- CLAMP BREAK PACKET --- //
public record ClampBreakPacket(BlockPos owner, UUID auger, int clamp) implements CustomPacketPayload {

    public static final Type<ClampBreakPacket> TYPE = new Type<>(SimulatedHosesMod.asResource("break_clamp"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ClampBreakPacket> CODEC = StreamCodec.of(ClampBreakPacket::write, ClampBreakPacket::read);

    private static void write(final RegistryFriendlyByteBuf buf, final ClampBreakPacket packet) {
        buf.writeBlockPos(packet.owner());
        buf.writeUUID(packet.auger());
        buf.writeVarInt(packet.clamp());
    }

    private static ClampBreakPacket read(final RegistryFriendlyByteBuf buf) {
        return new ClampBreakPacket(buf.readBlockPos(), buf.readUUID(), buf.readVarInt());
    }

    static void handle(final ClampBreakPacket packet, final IPayloadContext context) {
        if (!(context.player() instanceof final ServerPlayer player)) {
            return;
        }
        if (Util.NIL_UUID.equals(packet.auger())) {
            ClampPlacement.breakClamp(player, packet);
        } else {
            LargeClamps.breakClamp(player, packet);
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
