package edn.lakeopossmc.simulatedhoses.port_a_vault.client;

import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultSettings;
import edn.lakeopossmc.simulatedhoses.port_a_vault.WornVaultSlots;
import edn.lakeopossmc.simulatedhoses.port_a_vault.PortAVaultPackets;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultHatch;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;

// --- HATCH OF A VAULT SOMEONE ELSE IS WEARING --- //
public final class WornHatchClient {
    private WornHatchClient() {
    }

    public static void onClick(final InputEvent.InteractionKeyMappingTriggered event) {
        final Minecraft minecraft = Minecraft.getInstance();
        final LocalPlayer player = minecraft.player;
        if (!event.isUseItem() || event.getHand() != InteractionHand.MAIN_HAND || player == null || minecraft.level == null
                || player.getMainHandItem().isEmpty() && !player.isShiftKeyDown()) {
            return;
        }
        final float partialTick = minecraft.getTimer().getGameTimeDeltaPartialTick(true);
        final double reach = player.entityInteractionRange();
        final Vec3 eye = player.getEyePosition(partialTick);
        final Vec3 end = eye.add(player.getViewVector(partialTick).scale(reach));
        LivingEntity target = null;
        double best = reach;
        for (final LivingEntity wearer : minecraft.level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(reach + 2.0),
                entity -> entity != player && WornVaultSlots.isWearing(entity) && VaultSettings.of(WornVaultSlots.find(entity)).hatch())) {
            final double distance = VaultHatch.hitHatch(wearer, eye, end, partialTick);
            if (distance >= 0 && distance < best) {
                best = distance;
                target = wearer;
            }
        }
        if (target == null) {
            return;
        }
        final HitResult hit = minecraft.hitResult;
        if (hit != null && hit.getType() != HitResult.Type.MISS && !(hit instanceof final EntityHitResult entityHit && entityHit.getEntity() == target)
                && eye.distanceTo(hit.getLocation()) < best) {
            return;
        }
        event.setCanceled(true);
        event.setSwingHand(true);
        PacketDistributor.sendToServer(new PortAVaultPackets.WornHatch(target.getId()));
    }
}
