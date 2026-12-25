package edn.lakeopossmc.simulatedhoses.port_a_vault.client;

import edn.lakeopossmc.simulatedhoses.port_a_vault.PortAVaultBlock;
import edn.lakeopossmc.simulatedhoses.port_a_vault.PortAVaultPackets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;

// --- SNEAK-CLICK TO EQUIP --- //
public final class VaultEquipClient {
    private VaultEquipClient() {
    }

    public static void onClick(final InputEvent.InteractionKeyMappingTriggered event) {
        final Minecraft minecraft = Minecraft.getInstance();
        final LocalPlayer player = minecraft.player;
        if (!event.isUseItem() || event.getHand() != InteractionHand.MAIN_HAND || player == null || minecraft.level == null
                || !player.isShiftKeyDown() || !player.getMainHandItem().isEmpty() || !player.getItemBySlot(EquipmentSlot.CHEST).isEmpty()
                || !(minecraft.hitResult instanceof final BlockHitResult hit)
                || !(minecraft.level.getBlockState(hit.getBlockPos()).getBlock() instanceof PortAVaultBlock)) {
            return;
        }
        event.setCanceled(true);
        event.setSwingHand(true);
        PacketDistributor.sendToServer(new PortAVaultPackets.Equip(hit.getBlockPos()));
    }
}
