package edn.lakeopossmc.simulatedhoses.clamp;

import edn.lakeopossmc.simulatedhoses.SimulatedHosesMod;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.UUID;

// --- CLAMP DYE PACKET --- //
public record ClampDyePacket(BlockPos owner, UUID auger, int clamp, InteractionHand hand) implements CustomPacketPayload {

    public static final Type<ClampDyePacket> TYPE = new Type<>(SimulatedHosesMod.asResource("dye_clamp"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ClampDyePacket> CODEC = StreamCodec.of(ClampDyePacket::write, ClampDyePacket::read);

    private static void write(final RegistryFriendlyByteBuf buf, final ClampDyePacket packet) {
        buf.writeBlockPos(packet.owner());
        buf.writeUUID(packet.auger());
        buf.writeVarInt(packet.clamp());
        buf.writeEnum(packet.hand());
    }

    private static ClampDyePacket read(final RegistryFriendlyByteBuf buf) {
        return new ClampDyePacket(buf.readBlockPos(), buf.readUUID(), buf.readVarInt(), buf.readEnum(InteractionHand.class));
    }

    static void handle(final ClampDyePacket packet, final IPayloadContext context) {
        if (!(context.player() instanceof final ServerPlayer player)) {
            return;
        }
        if (Util.NIL_UUID.equals(packet.auger())) {
            ClampPlacement.dye(player, packet);
        } else {
            LargeClamps.dye(player, packet);
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
