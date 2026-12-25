package edn.lakeopossmc.simulatedhoses.port_a_vault.client;

import edn.lakeopossmc.simulatedhoses.port_a_vault.PortAVaultPackets;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

// --- BURNING SOUNDS --- //
public final class VaultFurnaceSound {
    private static final float VOLUME = 1.0F;

    private VaultFurnaceSound() {
    }

    public static void play(final PortAVaultPackets.FurnaceSound packet) {
        final Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || PortAVaultUiState.furnaceMuted()) {
            return;
        }
        minecraft.level.playLocalSound(packet.x(), packet.y(), packet.z(), switch (packet.station()) {
            case PortAVaultPackets.FurnaceSound.BLAST_FURNACE -> SoundEvents.BLASTFURNACE_FIRE_CRACKLE;
            case PortAVaultPackets.FurnaceSound.SMOKER -> SoundEvents.SMOKER_SMOKE;
            default -> SoundEvents.FURNACE_FIRE_CRACKLE;
        }, SoundSource.BLOCKS, VOLUME, 1.0F, false);
    }
}
