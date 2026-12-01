package edn.lakeopossmc.simulatedhoses.client;

import com.simibubi.create.AllKeys;
import edn.lakeopossmc.simulatedhoses.blocks.SelfAssemblyKeyPacket;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.network.PacketDistributor;

// --- SELF ASSEMBLY KEY, CLIENT SIDE --- //
public final class SelfAssemblyKeyClient {
    private static boolean sent;

    private SelfAssemblyKeyClient() {
    }

    public static void tick() {
        final Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.getConnection() == null) {
            sent = false;
            return;
        }
        // * Not while typing in a screen
        final boolean holding = minecraft.screen == null && AllKeys.ACTIVATE_TOOL.isPressed();
        if (holding != sent) {
            sent = holding;
            PacketDistributor.sendToServer(new SelfAssemblyKeyPacket(holding));
        }
    }

    // * A new connection starts with the key released
    public static void reset() {
        sent = false;
    }
}
