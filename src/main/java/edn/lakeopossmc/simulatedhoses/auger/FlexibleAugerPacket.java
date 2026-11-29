package edn.lakeopossmc.simulatedhoses.auger;

import edn.lakeopossmc.simulatedhoses.SimulatedHosesMod;
import edn.lakeopossmc.simulatedhoses.client.FlexibleAugerRenderer;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.UUID;

// --- FLEXIBLE AUGER POSES --- //
public record FlexibleAugerPacket(UUID id, long tick, BlockPos start, BlockPos end, float[] data) implements CustomPacketPayload {
    public static final Type<FlexibleAugerPacket> TYPE = new Type<>(SimulatedHosesMod.asResource("flexible_auger"));
    public static final StreamCodec<ByteBuf, FlexibleAugerPacket> CODEC = StreamCodec.of(FlexibleAugerPacket::write, FlexibleAugerPacket::read);

    public static final int ANCHORS = 12;

    public static FlexibleAugerPacket of(final FlexibleAuger auger, final long tick) {
        final float[] data = new float[ANCHORS + auger.poses.length];
        data[0] = (float) auger.startAnchor.x;
        data[1] = (float) auger.startAnchor.y;
        data[2] = (float) auger.startAnchor.z;
        data[3] = (float) auger.endAnchor.x;
        data[4] = (float) auger.endAnchor.y;
        data[5] = (float) auger.endAnchor.z;
        data[6] = (float) auger.startFacing.x;
        data[7] = (float) auger.startFacing.y;
        data[8] = (float) auger.startFacing.z;
        data[9] = (float) auger.endFacing.x;
        data[10] = (float) auger.endFacing.y;
        data[11] = (float) auger.endFacing.z;
        for (int i = 0; i < auger.poses.length; i++) {
            data[ANCHORS + i] = (float) auger.poses[i];
        }
        return new FlexibleAugerPacket(auger.id, tick, auger.start, auger.end, data);
    }

    public static FlexibleAugerPacket removed(final UUID id) {
        return new FlexibleAugerPacket(id, 0L, BlockPos.ZERO, BlockPos.ZERO, new float[0]);
    }

    public boolean isRemoval() {
        return this.data.length <= ANCHORS;
    }

    public int segments() {
        return (this.data.length - ANCHORS) / 7;
    }

    private static void write(final ByteBuf buf, final FlexibleAugerPacket packet) {
        UUIDUtil.STREAM_CODEC.encode(buf, packet.id);
        buf.writeLong(packet.tick);
        buf.writeLong(packet.start.asLong());
        buf.writeLong(packet.end.asLong());
        buf.writeInt(packet.data.length);
        for (final float value : packet.data) {
            buf.writeFloat(value);
        }
    }

    private static FlexibleAugerPacket read(final ByteBuf buf) {
        final UUID id = UUIDUtil.STREAM_CODEC.decode(buf);
        final long tick = buf.readLong();
        final BlockPos start = BlockPos.of(buf.readLong());
        final BlockPos end = BlockPos.of(buf.readLong());
        final int length = buf.readInt();
        if (length < 0 || length > 7 * 4096 + ANCHORS) {
            throw new IllegalArgumentException("Flexible auger packet too big: " + length);
        }
        final float[] data = new float[length];
        for (int i = 0; i < length; i++) {
            data[i] = buf.readFloat();
        }
        return new FlexibleAugerPacket(id, tick, start, end, data);
    }

    public static void register(final RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, CODEC, FlexibleAugerPacket::handle);
        FlexibleAugerContentsPacket.register(event);
        FlexibleAugerWrenchPacket.register(event);
        FlexibleAugerResizePacket.register(event);
    }

    private static void handle(final FlexibleAugerPacket packet, final IPayloadContext context) {
        FlexibleAugerRenderer.receive(packet);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
