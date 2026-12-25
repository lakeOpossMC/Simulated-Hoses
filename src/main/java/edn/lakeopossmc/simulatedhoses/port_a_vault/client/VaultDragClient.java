package edn.lakeopossmc.simulatedhoses.port_a_vault.client;

import edn.lakeopossmc.simulatedhoses.port_a_vault.PortAVaultItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Method;

// --- BUNDLE CLICK+DRAG --- //
public final class VaultDragClient {
    private static boolean dragging;
    private static boolean pending;
    private static boolean fromPickup;
    private static int button;
    @Nullable
    private static Slot last;

    private VaultDragClient() {
    }

    public static void onPress(final ScreenEvent.MouseButtonPressed.Pre event) {
        dragging = false;
        pending = false;
        fromPickup = false;
        last = null;
        if (!(event.getScreen() instanceof final AbstractContainerScreen<?> screen) || event.getButton() > 1 || Screen.hasShiftDown()) {
            return;
        }
        final Slot slot = screen.getSlotUnderMouse();
        if (!usable(screen, slot)) {
            return;
        }
        button = event.getButton();
        last = slot;
        if (PortAVaultItem.takesClicks(screen.getMenu().getCarried())) {
            dragging = true;
            click(screen, slot);
            event.setCanceled(true);
        } else if (button == 0 && screen.getMenu().getCarried().isEmpty() && PortAVaultItem.takesClicks(slot.getItem())) {
            pending = true;
        }
    }

    public static void onDrag(final ScreenEvent.MouseDragged.Pre event) {
        if (!dragging && !pending) {
            return;
        }
        final AbstractContainerScreen<?> screen = vaultScreen(event.getScreen());
        if (screen == null) {
            if (dragging) {
                dragging = false;
            }
            return;
        }
        if (pending) {
            fromPickup = true;
        }
        dragging = true;
        pending = false;
        event.setCanceled(true);
        final Slot slot = screen.getSlotUnderMouse();
        if (!usable(screen, slot) || slot == last) {
            return;
        }
        last = slot;
        if (button == 0 ? slot.hasItem() : !slot.hasItem()) {
            click(screen, slot);
        }
    }

    public static void onRelease(final ScreenEvent.MouseButtonReleased.Pre event) {
        pending = false;
        if (dragging) {
            dragging = false;
            last = null;
            if (!fromPickup) {
                event.setCanceled(true);
            }
        }
        fromPickup = false;
    }

    private static @Nullable AbstractContainerScreen<?> vaultScreen(final Screen screen) {
        if (!(screen instanceof final AbstractContainerScreen<?> container) || !PortAVaultItem.takesClicks(container.getMenu().getCarried())) {
            return null;
        }
        return container;
    }

    private static boolean usable(final AbstractContainerScreen<?> screen, @Nullable final Slot slot) {
        final Minecraft minecraft = Minecraft.getInstance();
        return slot != null && (!(screen instanceof CreativeModeInventoryScreen)
                || minecraft.player != null && slot.container == minecraft.player.getInventory());
    }

    private static void click(final AbstractContainerScreen<?> screen, final Slot slot) {
        try {
            SLOT_CLICKED.invoke(screen, slot, slot.index, button, ClickType.PICKUP);
        } catch (final ReflectiveOperationException e) {
            throw new IllegalStateException("Couldn't click a slot for the Port-a-Vault drag", e);
        }
    }

    private static final Method SLOT_CLICKED;

    static {
        try {
            SLOT_CLICKED = AbstractContainerScreen.class.getDeclaredMethod("slotClicked", Slot.class, int.class, int.class, ClickType.class);
            SLOT_CLICKED.setAccessible(true);
        } catch (final NoSuchMethodException e) {
            throw new ExceptionInInitializerError(e);
        }
    }
}
