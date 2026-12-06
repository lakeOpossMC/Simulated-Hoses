package edn.lakeopossmc.simulatedhoses.clamp;

import edn.lakeopossmc.simulatedhoses.SimulatedHosesMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.UUID;

// --- CLAMP PLACE PACKET --- //
public record ClampPlacePacket(boolean auger, UUID strand, int segment, BlockPos support, Direction face, Vec3 point, float angle) implements CustomPacketPayload {

    public static final Type<ClampPlacePacket> TYPE = new Type<>(SimulatedHosesMod.asResource("place_clamp"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ClampPlacePacket> CODEC = StreamCodec.of(ClampPlacePacket::write, ClampPlacePacket::read);

    private static void write(final RegistryFriendlyByteBuf buf, final ClampPlacePacket packet) {
        buf.writeBoolean(packet.auger());
        buf.writeUUID(packet.strand());
        buf.writeVarInt(packet.segment());
        buf.writeBlockPos(packet.support());
        buf.writeEnum(packet.face());
        buf.writeDouble(packet.point().x);
        buf.writeDouble(packet.point().y);
        buf.writeDouble(packet.point().z);
        buf.writeFloat(packet.angle());
    }

    private static ClampPlacePacket read(final RegistryFriendlyByteBuf buf) {
        return new ClampPlacePacket(buf.readBoolean(), buf.readUUID(), buf.readVarInt(), buf.readBlockPos(), buf.readEnum(Direction.class),
                new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()), buf.readFloat());
    }

    public static void register(final RegisterPayloadHandlersEvent event) {
        event.registrar("1")
                .playToServer(TYPE, CODEC, ClampPlacePacket::handle)
                .playToServer(ClampBreakPacket.TYPE, ClampBreakPacket.CODEC, ClampBreakPacket::handle)
                .playToServer(ClampDyePacket.TYPE, ClampDyePacket.CODEC, ClampDyePacket::handle);
    }

    private static void handle(final ClampPlacePacket packet, final IPayloadContext context) {
        if (!(context.player() instanceof final ServerPlayer player)) {
            return;
        }
        if (packet.auger()) {
            LargeClamps.place(player, packet);
        } else {
            ClampPlacement.place(player, packet);
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
