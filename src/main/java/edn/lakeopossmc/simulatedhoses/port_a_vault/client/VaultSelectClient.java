package edn.lakeopossmc.simulatedhoses.port_a_vault.client;

import edn.lakeopossmc.simulatedhoses.HoseDataComponents;
import edn.lakeopossmc.simulatedhoses.port_a_vault.PortAVaultItem;
import edn.lakeopossmc.simulatedhoses.port_a_vault.PortAVaultPackets;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultContents;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

// --- SCROLLING OVER STACKS IN MENU --- //
public final class VaultSelectClient {
    @Nullable
    private static Slot hovered;

    private VaultSelectClient() {
    }

    public static void onScroll(final ScreenEvent.MouseScrolled.Pre event) {
        if (!(event.getScreen() instanceof final AbstractContainerScreen<?> screen) || event.getScrollDeltaY() == 0) {
            return;
        }
        final Slot slot = screen.getSlotUnderMouse();
        if (slot == null || !screen.getMenu().getCarried().isEmpty()) {
            return;
        }
        final ItemStack stack = slot.getItem();
        if (!PortAVaultItem.takesClicks(stack)) {
            return;
        }
        final int size = stack.getOrDefault(HoseDataComponents.VAULT_CONTENTS.get(), VaultContents.EMPTY).entries().size();
        if (size == 0) {
            return;
        }
        final int current = PortAVaultItem.selected(stack);
        int next = current < 0 ? (event.getScrollDeltaY() > 0 ? size - 1 : 0) : current - (int) Math.signum(event.getScrollDeltaY());
        next = Math.floorMod(next, size);
        select(slot, next);
        hovered = slot;
        event.setCanceled(true);
    }

    public static void onRender(final ScreenEvent.Render.Post event) {
        final Slot now = event.getScreen() instanceof final AbstractContainerScreen<?> screen ? screen.getSlotUnderMouse() : null;
        if (hovered != null && now != hovered) {
            if (hovered.getItem().getItem() instanceof PortAVaultItem && PortAVaultItem.selected(hovered.getItem()) >= 0) {
                select(hovered, -1);
            }
            hovered = null;
        }
    }

    private static void select(final Slot slot, final int index) {
        PortAVaultItem.select(slot.getItem(), index);
        PacketDistributor.sendToServer(new PortAVaultPackets.Select(slot.index, index));
    }
}
