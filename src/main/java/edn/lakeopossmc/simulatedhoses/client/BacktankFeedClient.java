package edn.lakeopossmc.simulatedhoses.client;

import edn.lakeopossmc.simulatedhoses.backtank.BacktankFeed;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.network.PacketDistributor;

// --- CTRL + SCROLL TO SWAP THE FEEDING TANK --- //
public final class BacktankFeedClient {

    public static void onScroll(final InputEvent.MouseScrollingEvent event) {
        if (Minecraft.getInstance().screen == null && trySwap(event.getScrollDeltaY())) {
            event.setCanceled(true);
        }
    }

    // * Also works with the player's own inventory open
    public static void onScreenScroll(final ScreenEvent.MouseScrolled.Pre event) {
        if ((event.getScreen() instanceof InventoryScreen || event.getScreen() instanceof CreativeModeInventoryScreen)
                && trySwap(event.getScrollDeltaY())) {
            event.setCanceled(true);
        }
    }

    private static boolean trySwap(final double scroll) {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || scroll == 0.0 || !Screen.hasControlDown()
                || !BacktankFeed.canSwap(mc.player.getItemBySlot(EquipmentSlot.CHEST))) {
            return false;
        }
        PacketDistributor.sendToServer(new BacktankFeed.SwapPacket());
        return true;
    }

    private BacktankFeedClient() {
    }
}
