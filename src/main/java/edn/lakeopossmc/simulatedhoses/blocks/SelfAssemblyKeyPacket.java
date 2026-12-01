package edn.lakeopossmc.simulatedhoses.blocks;

import edn.lakeopossmc.simulatedhoses.SimulatedHosesMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

// --- SELF ASSEMBLY KEY PACKET --- //
public record SelfAssemblyKeyPacket(boolean holding) implements CustomPacketPayload {

    public static final Type<SelfAssemblyKeyPacket> TYPE = new Type<>(SimulatedHosesMod.asResource("self_assembly_key"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SelfAssemblyKeyPacket> CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, SelfAssemblyKeyPacket::holding,
            SelfAssemblyKeyPacket::new);

    public static void register(final RegisterPayloadHandlersEvent event) {
        event.registrar("1")
                .playToServer(TYPE, CODEC, SelfAssemblyKeyPacket::handle);
    }

    private static void handle(final SelfAssemblyKeyPacket packet, final IPayloadContext context) {
        ConnectorSelfAssembly.setHoldingKey(context.player(), packet.holding());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
