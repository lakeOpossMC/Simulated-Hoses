package edn.lakeopossmc.simulatedhoses.port_a_vault.client;

import com.simibubi.create.AllSoundEvents;
import edn.lakeopossmc.simulatedhoses.port_a_vault.PortAVaultPackets;
import net.minecraft.client.Minecraft;

// --- COMPACTING SOUNDS --- //
public final class VaultPressSound {
    private static final float VOLUME = 0.3F;
    private static final float PITCH = 0.78F;

    private VaultPressSound() {
    }

    public static void play(final PortAVaultPackets.PressSound packet) {
        final Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null || PortAVaultUiState.pressMuted()
                || minecraft.screen instanceof final PortAVaultScreen screen && screen.showsPress()) {
            return;
        }
        AllSoundEvents.MECHANICAL_PRESS_ACTIVATION.play(minecraft.level, minecraft.player, packet.x(), packet.y(), packet.z(), VOLUME, PITCH);
    }
}
