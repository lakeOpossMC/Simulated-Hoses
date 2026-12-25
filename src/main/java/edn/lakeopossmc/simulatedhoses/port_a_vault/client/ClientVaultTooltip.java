package edn.lakeopossmc.simulatedhoses.port_a_vault.client;

import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultContents;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultStorage;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultTooltip;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;

// --- PORT-A-VAULT BUNDLE TOOLTIP --- //
public class ClientVaultTooltip implements ClientTooltipComponent {
    private static final float SCALE = 0.75F;
    private static final int COLS = 9;
    private static final int MAX_SLOTS = 36;
    private static final int SLOT = 24;
    private static final int MIN_WIDTH = 96;
    private static final int BAR_HEIGHT = 13;
    private static final int MARGIN_Y = 4;
    private static final int BAR_BORDER = 0xFF373737;
    private static final int BAR_FILL = 0xFF5555FF;
    private static final int BAR_FULL = 0xFFFF5555;
    private static final int SLOT_BACK = 0xFF211A23;
    private static final int HIGHLIGHT_BACK = 0x60FFFFFF;
    private static final int HIGHLIGHT_FRONT = 0x20FFFFFF;
    private static final Component EMPTY = Component.translatable("simulatedhoses.gui.port_a_vault.bar_empty");
    private static final Component FULL = Component.translatable("simulatedhoses.gui.port_a_vault.bar_full");

    // * Oldest first
    private final List<VaultContents.Entry> entries;
    private final int selected;
    private final int used;
    private final int capacity;

    public ClientVaultTooltip(final VaultTooltip tooltip) {
        this.entries = tooltip.contents().entries();
        this.selected = tooltip.selected();
        this.used = VaultStorage.of(tooltip.contents()).used();
        int capacity;
        try {
            capacity = VaultStorage.capacityFor(tooltip.capacityLevel());
        } catch (final RuntimeException notLoaded) {
            capacity = 0;
        }
        this.capacity = capacity;
    }

    //#region // --- SIZE --- //
    @Override
    public int getHeight() {
        return Mth.ceil((this.rows() * SLOT + BAR_HEIGHT + MARGIN_Y * 2) * SCALE);
    }

    @Override
    public int getWidth(final Font font) {
        return Mth.ceil(this.width() * SCALE);
    }

    private int width() {
        return Math.max(MIN_WIDTH, Math.min(COLS, this.entries.size()) * SLOT);
    }

    private int shownCount() {
        return this.entries.size() > MAX_SLOTS ? MAX_SLOTS - 1 : this.entries.size();
    }

    private int rows() {
        return (Math.min(MAX_SLOTS, this.entries.size()) + COLS - 1) / COLS;
    }
    //#endregion

    @Override
    public void renderImage(final Font font, final int x, final int y, final GuiGraphics graphics) {
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0.0F);
        graphics.pose().scale(SCALE, SCALE, 1.0F);
        this.renderScaled(font, 0, 0, graphics);
        graphics.pose().popPose();
        this.renderSelectedName(font, x, y, graphics);
    }

    private void renderScaled(final Font font, final int x, final int y, final GuiGraphics graphics) {
        final int shown = this.shownCount();
        for (int i = 0; i < shown; i++) {
            this.renderSlot(i, x + (i % COLS) * SLOT, y + (i / COLS) * SLOT, font, graphics);
        }
        if (shown < this.entries.size()) {
            graphics.drawCenteredString(font, "+" + this.hiddenCount(shown), x + (shown % COLS) * SLOT + 12, y + (shown / COLS) * SLOT + 10, 0xFFFFFFFF);
        }
        final int bottom = y + this.rows() * SLOT;
        this.renderBar(font, x, bottom + MARGIN_Y, graphics);
    }

    //#region // --- SLOTS --- //
    private void renderSlot(final int index, final int x, final int y, final Font font, final GuiGraphics graphics) {
        final VaultContents.Entry entry = this.entries.get(index);
        final boolean picked = index == this.selected;
        roundedSlot(graphics, x, y, picked ? HIGHLIGHT_BACK : SLOT_BACK);
        graphics.renderItem(entry.item(), x + 4, y + 4, index);
        graphics.renderItemDecorations(font, entry.item(), x + 4, y + 4, entry.count() > 1 ? compact(entry.count()) : null);
        if (picked) {
            graphics.pose().pushPose();
            graphics.pose().translate(0.0F, 0.0F, 200.0F);
            roundedSlot(graphics, x, y, HIGHLIGHT_FRONT);
            graphics.pose().popPose();
        }
    }

    private static void roundedSlot(final GuiGraphics graphics, final int x, final int y, final int color) {
        graphics.fill(x + 4, y + 3, x + 20, y + 4, color);
        graphics.fill(x + 3, y + 4, x + 21, y + 20, color);
        graphics.fill(x + 4, y + 20, x + 20, y + 21, color);
    }

    private int hiddenCount(final int shown) {
        int count = 0;
        for (int i = shown; i < this.entries.size(); i++) {
            count += this.entries.get(i).count();
        }
        return count;
    }

    private void renderSelectedName(final Font font, final int x, final int y, final GuiGraphics graphics) {
        if (this.selected < 0 || this.selected >= this.entries.size()) {
            return;
        }
        final ItemStack item = this.entries.get(this.selected).item();
        final Component name = Component.empty().append(item.getHoverName()).withStyle(item.getRarity().getStyleModifier());
        final int center = x + Mth.floor((this.width() / 2 - 12) * SCALE);
        graphics.renderTooltip(font, name, center - font.width(name) / 2, y - 15);
    }
    //#endregion

    //#region // --- FULLNESS BAR --- //
    private void renderBar(final Font font, final int x, final int y, final GuiGraphics graphics) {
        final boolean full = this.capacity > 0 && this.used >= this.capacity;
        final int width = this.width();
        final int fillMax = width - 2;
        final int fill = this.capacity <= 0 ? 0 : Math.min(fillMax, Math.max(0, (int) ((long) this.used * fillMax / this.capacity)));
        roundedFill(graphics, x + 1, y, fill, BAR_HEIGHT, full ? BAR_FULL : BAR_FILL);
        roundedBorder(graphics, x, y, width, BAR_HEIGHT, BAR_BORDER);
        final Component label = this.label(full);
        if (label != null) {
            graphics.drawCenteredString(font, label, x + width / 2, y + 3, 0xFFFFFFFF);
        }
    }

    private @Nullable Component label(final boolean full) {
        return this.entries.isEmpty() ? EMPTY : full ? FULL : null;
    }

    private static void roundedFill(final GuiGraphics graphics, final int x, final int y, final int width, final int height, final int color) {
        if (width <= 0) {
            return;
        }
        if (width > 2) {
            graphics.fill(x + 1, y, x + width - 1, y + 1, color);
            graphics.fill(x + 1, y + height - 1, x + width - 1, y + height, color);
        }
        graphics.fill(x, y + 1, x + width, y + height - 1, color);
    }

    private static void roundedBorder(final GuiGraphics graphics, final int x, final int y, final int width, final int height, final int color) {
        graphics.fill(x + 1, y, x + width - 1, y + 1, color);
        graphics.fill(x + 1, y + height - 1, x + width - 1, y + height, color);
        graphics.fill(x, y + 1, x + 2, y + 2, color);
        graphics.fill(x + width - 2, y + 1, x + width, y + 2, color);
        graphics.fill(x, y + height - 2, x + 2, y + height - 1, color);
        graphics.fill(x + width - 2, y + height - 2, x + width, y + height - 1, color);
        graphics.fill(x, y + 2, x + 1, y + height - 2, color);
        graphics.fill(x + width - 1, y + 2, x + width, y + height - 2, color);
    }
    //#endregion

    private static String compact(final int count) {
        if (count >= 10000) {
            return count / 1000 + "k";
        }
        if (count >= 1000) {
            return (count / 100) / 10f + "k";
        }
        return String.valueOf(count);
    }
}
