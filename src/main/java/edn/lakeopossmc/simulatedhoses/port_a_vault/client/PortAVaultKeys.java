package edn.lakeopossmc.simulatedhoses.port_a_vault.client;

import com.mojang.blaze3d.platform.InputConstants;
import edn.lakeopossmc.simulatedhoses.port_a_vault.WornVaultSlots;
import edn.lakeopossmc.simulatedhoses.port_a_vault.PortAVaultPackets;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyModifier;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

// --- PORT-A-VAULT KEY --- //
public final class PortAVaultKeys {
    public static final KeyMapping OPEN = new KeyMapping("key.simulatedhoses.open_port_a_vault", KeyConflictContext.IN_GAME,
            KeyModifier.NONE, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, "key.categories.simulatedhoses");

    private PortAVaultKeys() {
    }

    public static void register(final RegisterKeyMappingsEvent event) {
        event.register(OPEN);
    }

    public static void tick() {
        final Minecraft minecraft = Minecraft.getInstance();
        while (OPEN.consumeClick()) {
            if (minecraft.player != null && minecraft.screen == null
                    && WornVaultSlots.isWearing(minecraft.player)) {
                PacketDistributor.sendToServer(new PortAVaultPackets.OpenWorn());
            }
        }
    }
}
