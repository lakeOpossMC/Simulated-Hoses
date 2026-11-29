package edn.lakeopossmc.simulatedhoses.client;

import com.simibubi.create.foundation.gui.AllGuiTextures;
import com.simibubi.create.foundation.gui.menu.AbstractSimiContainerScreen;
import edn.lakeopossmc.simulatedhoses.blocks.FrequencyHolder;
import edn.lakeopossmc.simulatedhoses.blocks.LinkFrequencyMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

// --- REDSTONE LINK FREQUENCY SCREEN --- //
public class LinkFrequencyScreen extends AbstractSimiContainerScreen<LinkFrequencyMenu> {
    private static final int PANEL_WIDTH = 116;
    private static final int BUTTON_SIZE = 18;
    private static final int BUTTON_Y = 27;
    private static final int RESET_COLOR = 0xB54D4D;
    private static final int CONFIRM_COLOR = 0x587FBC;
    private static final int CONFIRM_CLICK_COLOR = 0xFF0000;

    private enum PanelButton {
        RESET(14, 0),
        CONFIRM(84, 36);

        private final int x;
        private final int hoverU;

        PanelButton(final int x, final int hoverU) {
            this.x = x;
            this.hoverU = hoverU;
        }
    }

    @Nullable
    private PanelButton held;
    private boolean confirmingReset;

    public LinkFrequencyScreen(final LinkFrequencyMenu menu, final Inventory inventory, final Component title) {
        super(menu, inventory, title);
    }

    @Override
    protected void init() {
        this.setWindowSize(AllGuiTextures.PLAYER_INVENTORY.getWidth(), LinkFrequencyMenu.INVENTORY_Y + AllGuiTextures.PLAYER_INVENTORY.getHeight());
        super.init();
    }

    @Override
    protected void renderBg(final GuiGraphics graphics, final float partialTicks, final int mouseX, final int mouseY) {
        this.renderPlayerInventory(graphics, this.getLeftOfCentered(AllGuiTextures.PLAYER_INVENTORY.getWidth()), this.topPos + LinkFrequencyMenu.INVENTORY_Y);

        final FrequencyHolder holder = this.menu.contentHolder;
        if (holder == null) {
            return;
        }
        final int x = this.leftPos + LinkFrequencyMenu.PANEL_X;
        graphics.blit(holder.getFrequencyTexture(), x, this.topPos, holder.getFrequencyPanelU(), holder.getFrequencyPanelV(), PANEL_WIDTH, LinkFrequencyMenu.PANEL_HEIGHT);

        final PanelButton hovered = this.buttonAt(mouseX, mouseY);
        for (final PanelButton button : PanelButton.values()) {
            final boolean pressed = this.held == button && hovered == button;
            if (pressed || (this.held == null && hovered == button)) {
                graphics.blit(holder.getFrequencyTexture(), x + button.x, this.topPos + BUTTON_Y, button.hoverU + (pressed ? BUTTON_SIZE : 0),
                        holder.getFrequencyButtonsV(), BUTTON_SIZE, BUTTON_SIZE);
            }
        }
    }

    @Override
    protected void renderForeground(final GuiGraphics graphics, final int mouseX, final int mouseY, final float partialTicks) {
        super.renderForeground(graphics, mouseX, mouseY, partialTicks);
        final PanelButton hovered = this.buttonAt(mouseX, mouseY);
        if (hovered == null || !this.menu.getCarried().isEmpty()) {
            return;
        }
        final Component text = switch (hovered) {
            case RESET -> this.confirmingReset
                    ? Component.translatable("gui.simulatedhoses.link_frequency.confirm_reset").withColor(CONFIRM_CLICK_COLOR)
                    : Component.translatable("gui.simulatedhoses.link_frequency.reset").withColor(RESET_COLOR);
            case CONFIRM -> Component.translatable("gui.simulatedhoses.link_frequency.confirm").withColor(CONFIRM_COLOR);
        };
        graphics.renderComponentTooltip(this.font, List.of(text), mouseX, mouseY);
    }

    @Override
    protected void renderTooltip(final GuiGraphics graphics, final int x, final int y) {
        if (!this.menu.getCarried().isEmpty() || this.hoveredSlot == null || this.hoveredSlot.container == this.menu.playerInventory) {
            super.renderTooltip(graphics, x, y);
            return;
        }
        final List<Component> lines = new ArrayList<>();
        if (this.hoveredSlot.hasItem()) {
            lines.addAll(getTooltipFromContainerItem(this.hoveredSlot.getItem()));
        }
        lines.add(Component.translatable(this.hoveredSlot.getSlotIndex() == 0 ? "create.logistics.firstFrequency" : "create.logistics.secondFrequency")
                .withStyle(ChatFormatting.GOLD));
        graphics.renderComponentTooltip(this.font, lines, x, y);
    }

    //#region // --- BUTTONS --- //
    @Nullable
    private PanelButton buttonAt(final double mouseX, final double mouseY) {
        final double localX = mouseX - this.leftPos - LinkFrequencyMenu.PANEL_X;
        final double localY = mouseY - this.topPos - BUTTON_Y;
        if (localY < 0 || localY >= BUTTON_SIZE) {
            return null;
        }
        for (final PanelButton button : PanelButton.values()) {
            if (localX >= button.x && localX < button.x + BUTTON_SIZE) {
                return button;
            }
        }
        return null;
    }

    @Override
    public boolean mouseClicked(final double mouseX, final double mouseY, final int button) {
        final PanelButton clicked = button == 0 ? this.buttonAt(mouseX, mouseY) : null;
        if (clicked != PanelButton.RESET) {
            this.confirmingReset = false;
        }
        if (clicked != null) {
            this.held = clicked;
            this.playUiSound(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F, 1.0F);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseReleased(final double mouseX, final double mouseY, final int button) {
        if (button == 0 && this.held != null) {
            final PanelButton released = this.held;
            this.held = null;
            if (this.buttonAt(mouseX, mouseY) == released) {
                this.press(released);
            }
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    private void press(final PanelButton button) {
        switch (button) {
            case RESET -> {
                if (this.confirmingReset) {
                    this.menu.clearContents();
                    this.menu.sendClearPacket();
                }
                this.confirmingReset = !this.confirmingReset;
            }
            case CONFIRM -> this.minecraft.player.closeContainer();
        }
    }
    //#endregion
}
