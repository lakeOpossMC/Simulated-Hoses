package edn.lakeopossmc.simulatedhoses.port_a_vault.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.simibubi.create.foundation.gui.AllGuiTextures;
import com.simibubi.create.content.logistics.filter.FilterItemStack;
import com.simibubi.create.content.logistics.stockTicker.StockKeeperRequestScreen.SearchSyncMode;
import com.simibubi.create.content.trains.station.NoShadowFontWrapper;
import com.simibubi.create.foundation.gui.menu.AbstractSimiContainerScreen;
import com.simibubi.create.foundation.utility.CreateLang;
import edn.lakeopossmc.simulatedhoses.SimulatedHosesMod;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultUpgrades;
import edn.lakeopossmc.simulatedhoses.port_a_vault.PortAVaultMenu;
import edn.lakeopossmc.simulatedhoses.port_a_vault.PortAVaultPackets;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultContents;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultCraftingUpgradeItem;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultCutting;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultCuttingData;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultCuttingUpgradeItem;
import com.simibubi.create.content.processing.recipe.ProcessingOutput;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.saw.SawBlock;
import com.simibubi.create.foundation.gui.CustomLightingSettings;
import net.createmod.catnip.animation.AnimationTickHolder;
import net.createmod.catnip.gui.ILightingSettings;
import net.createmod.catnip.gui.element.GuiGameElement;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultSettings;
import com.mojang.blaze3d.platform.Window;
import net.createmod.catnip.gui.widget.AbstractSimiWidget;
import net.createmod.catnip.animation.LerpedFloat;
import net.createmod.catnip.animation.LerpedFloat.Chaser;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;
import java.util.List;
import java.util.Locale;
import java.util.function.UnaryOperator;

// --- PORT-A-VAULT SCREEN --- //
public class PortAVaultScreen extends AbstractSimiContainerScreen<PortAVaultMenu> {
    private static final ResourceLocation TEXTURE = SimulatedHosesMod.asResource("textures/gui/port_a_vault/port_a_vault.png");
    private static final AllGuiTextures NUMBERS = AllGuiTextures.NUMBERS;
    private static final int COLS = 9;
    private static final int CELL = PortAVaultMenu.ROW_HEIGHT;
    private static final int ITEMS_X = 24;
    private static final int ITEMS_Y = PortAVaultMenu.HEADER_HEIGHT;
    private static final int FOOTER_Y = PortAVaultMenu.HEADER_HEIGHT + PortAVaultMenu.VISIBLE_ROWS * PortAVaultMenu.ROW_HEIGHT;
    private static final int PANEL_X = 3;
    private static final int PANEL_WIDTH = 220;
    private static final int VAULT_RIGHT_EDGE = 215;
    private static final int PANEL_HEIGHT = 157;
    private static final int BAR_X = 48;
    private static final int BAR_Y = 11;
    private static final int BAR_WIDTH = 55;
    private static final int BAR_HEIGHT = 16;
    private static final int BAR_U = 0;
    private static final int BAR_YELLOW_PERCENT = 55;
    private static final int BAR_RED_PERCENT = 75;
    private static final int BAR_FADE_PERCENT = 16;
    private static final int[] BAR_V = {176, 193, 210};
    private static final int BOX_CENTER_X = 25;
    private static final int BOX_CENTER_Y = 20;
    private static final float BOX_ITEM_SCALE = 1.5F;
    private static final int[] LATCH_X = {119, 141, 163, 184};
    private static final int LATCH_Y = 128;
    private static final int LATCH_WIDTH = 4;
    private static final int LATCH_HEIGHT = 5;
    private static final int LATCH_ON_U = 73;
    private static final int LATCH_ON_V = 177;
    private static final int LATCH_OFF_V = 188;
    private static final int[] LIGHT_X = {120, 142, 164, 185};
    private static final int LIGHT_Y = 123;
    private static final int LIGHT_WIDTH = 18;
    private static final int LIGHT_HEIGHT = 6;
    private static final int LIGHT_U = 59;
    private static final int LIGHT_V = 195;
    private static final int LIGHT_EMPTY_V = 201;
    private static final int TAB_X = 215;
    private static final int TAB_TOP = 18;
    private static final int TAB_GAP = 3;
    private static final int TAB_WIDTH = 5;
    private static final int TAB_HEIGHT = 18;
    private static final int TAB_U = 59;
    private static final int TAB_V = 176;
    private static final int SETTINGS_TAB_U = 66;
    private static final int TAB_HOVER_V = 208;
    private static final int LEFT_TAB_X = 6;
    private static final ResourceLocation CATEGORIES_TEXTURE = SimulatedHosesMod.asResource("textures/gui/port_a_vault/port_a_vault_categories.png");
    private static final int CATEGORIES_TEXTURE_SIZE = 256;
    private static final int CATEGORY_HEADER_HEIGHT = 18;
    private static final int CATEGORY_SLICE_HEIGHT = 20;
    private static final int CATEGORY_FOOTER_HEIGHT = 18;
    private static final int CATEGORY_VISIBLE_ROWS = 4;
    private static final int CATEGORY_LIST_BODY = CATEGORY_VISIBLE_ROWS * CATEGORY_SLICE_HEIGHT;
    private static final int CATEGORY_ROWS_Y = CATEGORY_HEADER_HEIGHT + 1;
    private static final int CATEGORY_ROW_HEIGHT = 20;
    private static final int CATEGORY_TAG_X = 6;
    private static final int CATEGORY_TAG_WIDTH = 111;
    private static final int CATEGORY_NEW_WIDTH = 27;
    private static final int CATEGORY_DELETE_X = 104;
    private static final int CATEGORY_ARROW_X = 119;
    private static final int CATEGORY_NAME_X = 35;
    private static final int CATEGORY_NAME_WIDTH = 60;
    private static final int CATEGORY_EDITOR_BODY = 64;
    private static final int CATEGORY_BOX_X = 45;
    private static final int CATEGORY_BOX_Y = 23;
    private static final int CATEGORY_EDITOR_TAG_Y = 63;
    private static final int CATEGORY_CONFIRM_X = 102;
    private static final int CATEGORY_CONFIRM_WIDTH = 14;
    private static final int CATEGORY_EDITOR_NAME_X = 22;
    private static final int CATEGORY_EDITOR_NAME_WIDTH = CATEGORY_CONFIRM_X - 1 - CATEGORY_EDITOR_NAME_X;
    private static final int CATEGORY_NAME_COLOR = 0x656565;
    private static final int CATEGORY_TITLE_COLOR = 0x3D3C48;
    private static final int SETTINGS_PANEL_RIGHT = 11;
    private static final int SETTINGS_PANEL_Y = 20;
    private static final int SETTINGS_TEXT_X = 9;
    private static final int SETTINGS_ROW_TEXT_X = SETTINGS_TEXT_X + 13;
    private static final int SETTINGS_TEXT_MARGIN = 5;
    private static final ResourceLocation SETTINGS_TEXTURE = SimulatedHosesMod.asResource("textures/gui/port_a_vault/port_a_vault_settings.png");
    private static final int SETTINGS_TEXTURE_WIDTH = 136;
    private static final int SETTINGS_TEXTURE_HEIGHT = 127;
    private static final int SETTINGS_PAGE_STRIP = 40;
    private static final int SETTINGS_TITLE_Y = 5;
    private static final int SETTINGS_ROW_Y = 23;
    private static final int SETTINGS_ROW_HEIGHT = 12;
    private static final int SETTINGS_PANEL_HEIGHT = SETTINGS_ROW_Y + (VaultSettings.Entry.values().length - 1) * SETTINGS_ROW_HEIGHT + 9 + 14;
    private static final int SETTINGS_PAGE_BOTTOM = 20;
    private static final int CLIPBOARD_TEXT = 0x311A00;
    private static final int CLIPBOARD_CHECKED = 0x31B25D;
    private static final int CLIPBOARD_BOX = 0xFF8D7F6B;
    private static final int CLIPBOARD_BOX_CHECKED = 0x668D7F6B;
    private static final int ADDRESS_TEXT = 0x714A40;
    private static final int GAUGE_HOVER_X = 3;
    private static final int GAUGE_HOVER_Y = 5;
    private static final int GAUGE_HOVER_WIDTH = 101;
    private static final int GAUGE_HOVER_HEIGHT = 36;
    private static final int TEXT_DARK = 0x4A2D31;
    private static final UnaryOperator<Style> HEADER_STYLE = style -> style.withColor(AbstractSimiWidget.HEADER_RGB.getRGB());
    private static final int TEXT_LIGHT = 0xF8F8EC;

    private static final int SYNC_X = 25;
    private static final int SYNC_Y = 18;
    private static final int SYNC_SIZE = 15;
    private static final int LOCK_X = 186;

    private EditBox search;
    private final LerpedFloat scroll = LerpedFloat.linear().startWithValue(0);
    private final LerpedFloat settings = LerpedFloat.linear().startWithValue(0);
    private final LerpedFloat categoriesSlide = LerpedFloat.linear().startWithValue(0);
    private final LerpedFloat categoryScroll = LerpedFloat.linear().startWithValue(0);
    @Nullable
    private SideTab openLeftTab;
    private SideTab openRightTab;
    @Nullable
    private EditBox categoryName;
    private final Set<Integer> hiddenCategories = new HashSet<>();
    private List<ItemStack> filtersFor = List.of();
    private List<FilterItemStack> filters = List.of();
    private List<Object> linesKey = List.of();
    private List<Line> cachedLines = List.of();

    private enum SideTab {
        SETTINGS, CATEGORIES, CRAFTING, CUTTING
    }

    private static final SideTab[] LEFT_TABS = {SideTab.SETTINGS, SideTab.CATEGORIES};
    private final LerpedFloat craftingSlide = LerpedFloat.linear().startWithValue(0);
    private final LerpedFloat cuttingSlide = LerpedFloat.linear().startWithValue(0);
    private int seenCuts = -1;
    private static final ResourceLocation CUTTING_TEXTURE = SimulatedHosesMod.asResource("textures/gui/port_a_vault/port_a_vault_cutting.png");
    private static final int CUT_RECIPES_X = 33;
    private static final int CUT_RECIPES_Y = 20;
    private static final int CUT_COLS = 4;
    private static final int CUT_ROWS = 3;
    private static final int CUT_BUTTON_WIDTH = 16;
    private static final int CUT_BUTTON_HEIGHT = 18;
    private static final int CUT_BUTTON_V = 212;
    private static final int CUT_BUTTON_HOVER_U = 16;
    private static final int CUT_BUTTON_PRESSED_U = 32;
    private static final int CUT_BUTTON_CHOSEN_U = 48;
    private static final int CUT_SCROLL_X = 97;
    private static final int CUT_SCROLL_Y = 15;
    private static final int CUT_SCROLL_HEIGHT = 64;
    private static final int CUT_KNOB_WIDTH = 5;
    private static final int CUT_KNOB_HEIGHT = 20;
    private static final int CUT_KNOB_U = 66;
    private static final int CUT_KNOB_V = 211;
    private static final int CUT_CLIP_TOP = CUT_SCROLL_Y + 2;
    private static final int CUT_CLIP_BOTTOM = CUT_SCROLL_Y + CUT_SCROLL_HEIGHT - 2;
    private final LerpedFloat cutScroll = LerpedFloat.linear().startWithValue(0);
    private int pressedCut = -1;
    private boolean draggingCutScroll;
    private ItemStack optionsFor = ItemStack.EMPTY;
    private List<VaultCutting.Option> cutOptions = List.of();
    private static final float SLIDE_SNAP = 0.01F;
    private static final float JEI_RELEASE = 0.08F;
    private static final ResourceLocation CRAFTING_TEXTURE = SimulatedHosesMod.asResource("textures/gui/port_a_vault/port_a_vault_crafting.png");
    private static final int CRAFTING_HEIGHT = 109;
    private static final int CUTTING_TEXTURE_WIDTH = 139;
    private static final int CUT_BOX_BOTTOM_X = 102;
    private static final int CUT_BOX_BOTTOM_WIDTH = 29;
    private static final int CUT_BOX_BOTTOM_HEIGHT = 8;
    private static final int CUTTING_HEIGHT = CRAFTING_HEIGHT + CUT_BOX_BOTTOM_HEIGHT;
    private static final int MODEL_SCALE = 12;
    private static final float BOX_MODEL_X = 116.5F - 0.2706F * MODEL_SCALE;
    private static final float BOX_MODEL_Y = 95.5F + 0.6564F * MODEL_SCALE;
    private static final ILightingSettings SAW_LIGHTING = CustomLightingSettings.builder()
            .firstLightRotation(12.5f, -45.0f)
            .secondLightRotation(-20.0f, -50.0f)
            .build();
    private static final int[] CUTTING_BUTTON_X = {35, 53, 71};
    private static final int CRAFTING_BUTTON_Y = 85;
    private static final int CRAFTING_SETTINGS_X = 8;
    private static final int CRAFTING_SETTINGS_TOGGLE = -10;
    private static final int[] CRAFTING_BUTTON_X = {69, 87, 105};
    private static final int[] CRAFTING_BUTTONS = {PortAVaultMenu.CRAFTING_CLEAR_BUTTON, PortAVaultMenu.CRAFTING_TARGET_BUTTON,
            PortAVaultMenu.CRAFTING_REFILL_BUTTON};
    private static final int[] CUTTING_BUTTONS = {PortAVaultMenu.CUTTING_CLEAR_BUTTON, PortAVaultMenu.CUTTING_TARGET_BUTTON,
            PortAVaultMenu.CUTTING_REFILL_BUTTON};
    private static final int CRAFTING_BUTTON_SIZE = 18;
    private static final int TRASH_V = 112;
    private static final int GREY_BUTTON_V = 134;
    private enum ButtonState {
        NORMAL, HOVER, PRESSED, TOGGLED, DISABLED
    }
    private record Icon(ResourceLocation texture, int u, int v, int width, int height, int x, int y) {
    }
    private static final Icon SETTINGS_ICON = new Icon(CRAFTING_TEXTURE, 3, 162, 11, 11, 4, 3);
    private static final Icon TO_INVENTORY_ICON = new Icon(CRAFTING_TEXTURE, 17, 165, 13, 7, 2, 6);
    private static final Icon TO_VAULT_ICON = new Icon(CRAFTING_TEXTURE, 33, 164, 14, 8, 2, 5);
    private static final Icon REFILL_ICON = new Icon(CRAFTING_TEXTURE, 51, 163, 10, 10, 4, 4);
    private boolean craftingSettingsOpen;
    private int pressedCraftingButton = Integer.MIN_VALUE;
    private boolean clearArmed;
    private boolean draggingBar;
    private String lastViewerText = "";
    private int emptyTicks;

    public PortAVaultScreen(final PortAVaultMenu menu, final Inventory inventory, final Component title) {
        super(menu, inventory, title);
    }

    @Override
    protected void init() {
        this.setWindowSize(PortAVaultMenu.WINDOW_WIDTH, PortAVaultMenu.INVENTORY_Y + AllGuiTextures.PLAYER_INVENTORY.getHeight());
        super.init();
        this.search = new EditBox(new NoShadowFontWrapper(this.font), this.leftPos + 71, this.topPos + 22, 100, 9, Component.translatable("simulatedhoses.gui.port_a_vault.search"));
        this.search.setBordered(false);
        this.search.setMaxLength(50);
        this.search.setTextColor(TEXT_DARK);
        this.search.setResponder(text -> {
            this.scroll.startWithValue(0);
            this.syncViewer(false);
        });
        this.addRenderableWidget(this.search);
        this.syncViewer(true);
    }

    //#region // --- RECIPE VIEWER SEARCH SYNC --- //
    @Override
    protected void containerTick() {
        super.containerTick();
        final List<Line> lines = this.lines();
        this.emptyTicks = lines.isEmpty() ? this.emptyTicks + 1 : 0;
        final int maxScroll = this.maxScroll(lines);
        if (this.scroll.getChaseTarget() > maxScroll) {
            this.scroll.startWithValue(maxScroll);
        }
        this.scroll.tickChaser();
        this.playCutSound();
        this.cutScroll.tickChaser();
        if (Math.abs(this.cutScroll.getValue() - this.cutScroll.getChaseTarget()) < 1 / 16f) {
            this.cutScroll.setValue(this.cutScroll.getChaseTarget());
        }
        for (final SideTab tab : SideTab.values()) {
            final LerpedFloat slide = this.slide(tab);
            slide.tickChaser();
            if (Math.abs(slide.getValue() - slide.getChaseTarget()) < SLIDE_SNAP) {
                slide.setValue(slide.getChaseTarget());
            }
        }
        if (this.openRightTab == SideTab.CRAFTING && !this.menu.craftingOn()) {
            this.craftingSlide.chase(0, 0.4, Chaser.EXP);
            this.openRightTab = null;
        }
        if (this.openRightTab == SideTab.CUTTING && !this.menu.cuttingOn()) {
            this.cuttingSlide.chase(0, 0.4, Chaser.EXP);
            this.openRightTab = null;
        }
        this.menu.setCraftingVisible(this.craftingShown());
        this.menu.setCuttingVisible(this.cuttingShown());
        this.categoryScroll.tickChaser();
        if (this.categoryName != null) {
            this.categoryName.setEditable(this.categoriesShown());
        }
        if (Math.abs(this.scroll.getValue() - this.scroll.getChaseTarget()) < 1 / 16f) {
            this.scroll.setValue(this.scroll.getChaseTarget());
        }
        if (RecipeViewerSearch.available() && RecipeViewerSearch.hasFocus() && !this.lastViewerText.equals(RecipeViewerSearch.filterText())) {
            this.syncViewer(true);
        }
    }

    private void syncViewer(final boolean fromViewer) {
        if (!RecipeViewerSearch.available()) {
            return;
        }
        final SearchSyncMode mode = RecipeViewerSearch.mode();
        if (mode == SearchSyncMode.NONE) {
            return;
        }
        if (fromViewer && mode.isBothOr(SearchSyncMode.SYNC_FROM_JEI)) {
            this.lastViewerText = RecipeViewerSearch.filterText();
            if (!this.search.getValue().equals(this.lastViewerText)) {
                this.search.setValue(this.lastViewerText);
            }
        } else if (!fromViewer && mode.isBothOr(SearchSyncMode.SYNC_FROM_STOCK_KEEPER)) {
            this.lastViewerText = this.search.getValue();
            RecipeViewerSearch.setFilterText(this.lastViewerText);
        }
    }

    private boolean overSyncButton(final double mouseX, final double mouseY) {
        return RecipeViewerSearch.available() && this.overButton(mouseX, mouseY, SYNC_X);
    }

    private boolean overLockButton(final double mouseX, final double mouseY) {
        return this.menu.isAdmin() && this.overButton(mouseX, mouseY, LOCK_X);
    }

    private boolean overButton(final double mouseX, final double mouseY, final int buttonX) {
        final double x = mouseX - (this.leftPos + buttonX);
        final double y = mouseY - (this.topPos + SYNC_Y);
        return x > 0 && x <= SYNC_SIZE && y > 0 && y <= SYNC_SIZE;
    }
    //#endregion

    //#region // --- GRID, GROUPED BY CATEGORIES --- //
    private record Line(int category, @Nullable List<VaultContents.Entry> items) {
        boolean isHeader() {
            return this.items == null;
        }
    }

    private List<VaultContents.Entry> shown() {
        final String query = this.search == null ? "" : this.search.getValue().trim().toLowerCase(Locale.ROOT);
        final List<VaultContents.Entry> shown = new ArrayList<>();
        for (final VaultContents.Entry entry : this.menu.contents().entries()) {
            if (query.isEmpty() || entry.item().getHoverName().getString().toLowerCase(Locale.ROOT).contains(query)) {
                shown.add(entry);
            }
        }
        switch (this.menu.settings().sort()) {
            case NEWEST -> Collections.reverse(shown);
            case NAME -> shown.sort(Comparator.comparing(entry -> entry.item().getHoverName().getString(), String.CASE_INSENSITIVE_ORDER));
            case COUNT -> shown.sort(Comparator.comparingInt(VaultContents.Entry::count).reversed());
            default -> {
            }
        }
        return shown;
    }

    private List<FilterItemStack> filters() {
        if (this.menu.categories() != this.filtersFor) {
            this.filtersFor = this.menu.categories();
            this.filters = this.filtersFor.stream().map(FilterItemStack::of).toList();
        }
        return this.filters;
    }

    // * Rebuilt only when something it depends on changes
    private List<Line> lines() {
        final List<Object> key = List.of(this.menu.contents(), this.menu.categories(), this.search == null ? "" : this.search.getValue(),
                this.menu.settings().sort(), Set.copyOf(this.hiddenCategories));
        if (!key.equals(this.linesKey)) {
            this.linesKey = key;
            this.cachedLines = this.buildLines();
        }
        return this.cachedLines;
    }

    private List<Line> buildLines() {
        final List<VaultContents.Entry> shown = this.shown();
        final List<FilterItemStack> filters = this.filters();
        final List<List<VaultContents.Entry>> groups = new ArrayList<>();
        for (int i = 0; i <= filters.size(); i++) {
            groups.add(new ArrayList<>());
        }
        boolean anyCategorised = false;
        for (final VaultContents.Entry entry : shown) {
            int group = filters.size();
            for (int i = 0; i < filters.size(); i++) {
                if (filters.get(i).test(this.minecraft.level, entry.item())) {
                    group = i;
                    anyCategorised = true;
                    break;
                }
            }
            groups.get(group).add(entry);
        }
        final List<Line> lines = new ArrayList<>();
        for (int i = 0; i < groups.size(); i++) {
            final List<VaultContents.Entry> group = groups.get(i);
            if (group.isEmpty()) {
                continue;
            }
            final int category = i == filters.size() ? -1 : i;
            if (anyCategorised) {
                lines.add(new Line(category, null));
                if (this.hiddenCategories.contains(category)) {
                    continue;
                }
            }
            for (int start = 0; start < group.size(); start += COLS) {
                lines.add(new Line(category, group.subList(start, Math.min(group.size(), start + COLS))));
            }
        }
        return lines;
    }

    private Component categoryName(final int category) {
        if (category < 0 || category >= this.menu.categories().size()) {
            return CreateLang.translate("gui.stock_keeper.unsorted_category").component();
        }
        return this.menu.categories().get(category).getHoverName();
    }

    private int maxScroll(final List<Line> lines) {
        return Math.max(0, lines.size() - PortAVaultMenu.VISIBLE_ROWS);
    }

    private boolean overGrid(final double mouseX, final double mouseY) {
        final double x = mouseX - (this.leftPos + ITEMS_X);
        final double y = mouseY - (this.topPos + ITEMS_Y);
        return x >= 0 && y >= 0 && x < COLS * CELL && y < PortAVaultMenu.VISIBLE_ROWS * CELL;
    }

    @Nullable
    private Line lineAt(final List<Line> lines, final double mouseY) {
        final int index = Mth.floor((mouseY - (this.topPos + ITEMS_Y)) / CELL + this.scroll.getValue());
        return index >= 0 && index < lines.size() ? lines.get(index) : null;
    }

    @Nullable
    private VaultContents.Entry entryAt(final List<Line> lines, final double mouseX, final double mouseY) {
        if (!this.overGrid(mouseX, mouseY)) {
            return null;
        }
        final Line line = this.lineAt(lines, mouseY);
        final int column = (int) (mouseX - (this.leftPos + ITEMS_X)) / CELL;
        return line == null || line.isHeader() || column >= line.items().size() ? null : line.items().get(column);
    }

    @Nullable
    public ItemStack hoveredIngredient(final double mouseX, final double mouseY) {
        final VaultContents.Entry entry = this.entryAt(this.lines(), mouseX, mouseY);
        return entry == null ? null : entry.item();
    }
    //#endregion

    //#region // --- DRAWING --- //
    @Override
    protected void renderBg(final GuiGraphics graphics, final float partialTicks, final int mouseX, final int mouseY) {
        if (this.clearArmed && !isClearButton(this.footerButtonAt(mouseX, mouseY))) {
            this.clearArmed = false;
        }
        final int x = this.leftPos;
        final int y = this.topPos;
        this.renderSettings(graphics, partialTicks);
        this.renderCategories(graphics, partialTicks, mouseX, mouseY);
        this.renderCrafting(graphics, partialTicks, mouseX, mouseY);
        this.renderCutting(graphics, partialTicks, mouseX, mouseY);
        graphics.blit(TEXTURE, x + PANEL_X, y, 0, 0, PANEL_WIDTH, PANEL_HEIGHT, 256, 256);
        for (final SideTab tab : LEFT_TABS) {
            graphics.blit(TEXTURE, x + LEFT_TAB_X, y + this.leftTabY(tab), SETTINGS_TAB_U, this.overLeftTab(tab, mouseX, mouseY) ? TAB_HOVER_V : TAB_V,
                    TAB_WIDTH, TAB_HEIGHT, 256, 256);
        }
        this.renderUpgrades(graphics, x, y, mouseX, mouseY);
        graphics.drawString(this.font, this.title, x + PortAVaultMenu.WINDOW_WIDTH / 2 - this.font.width(this.title) / 2, y + 4, 0x714A40, false);
        if (RecipeViewerSearch.available()) {
            RecipeViewerSearch.mode().buttonTexture.render(graphics, x + SYNC_X, y + SYNC_Y);
        }
        (this.menu.isLocked() ? AllGuiTextures.STOCK_KEEPER_REQUEST_LOCKED : AllGuiTextures.STOCK_KEEPER_REQUEST_UNLOCKED)
                .render(graphics, x + LOCK_X, y + SYNC_Y);
        if (this.search.getValue().isEmpty() && !this.search.isFocused()) {
            final Component hint = this.search.getMessage();
            graphics.drawString(this.font, hint, x + PortAVaultMenu.WINDOW_WIDTH / 2 - this.font.width(hint) / 2, this.search.getY(), TEXT_DARK, false);
        }

        final List<Line> lines = this.lines();
        this.renderEmptyMessage(graphics, lines.isEmpty(), x, y, partialTicks);
        final float currentScroll = this.scroll.getValue(partialTicks);
        final VaultContents.Entry hovered = this.entryAt(lines, mouseX, mouseY);
        final int first = Mth.floor(currentScroll);
        graphics.enableScissor(x + ITEMS_X - 5, y + ITEMS_Y, x + ITEMS_X + COLS * CELL + 5, y + ITEMS_Y + PortAVaultMenu.VISIBLE_ROWS * CELL);
        for (int i = first; i < Math.min(lines.size(), first + PortAVaultMenu.VISIBLE_ROWS + 1); i++) {
            final Line line = lines.get(i);
            final int cy = y + ITEMS_Y + Mth.floor((i - currentScroll) * CELL);
            if (line.isHeader()) {
                this.renderHeader(graphics, line.category(), x + ITEMS_X, cy);
                continue;
            }
            for (int column = 0; column < line.items().size(); column++) {
                final VaultContents.Entry entry = line.items().get(column);
                this.renderEntry(graphics, entry, x + ITEMS_X + column * CELL, cy, entry == hovered);
            }
        }
        graphics.disableScissor();
        this.renderScrollBar(graphics, x, y, this.maxScroll(lines), currentScroll);

        this.renderGauge(graphics, x, y + FOOTER_Y);
        this.renderPlayerInventory(graphics, this.getLeftOfCentered(AllGuiTextures.PLAYER_INVENTORY.getWidth()), y + PortAVaultMenu.INVENTORY_Y);
    }

    private void renderScrollBar(final GuiGraphics graphics, final int x, final int y, final int maxScroll, final float currentScroll) {
        final int windowH = PortAVaultMenu.VISIBLE_ROWS * CELL + 24;
        final int totalH = maxScroll * CELL + windowH;
        final int barSize = Math.max(5, Mth.floor((float) windowH / totalH * (windowH - 2)));
        if (barSize >= windowH - 2) {
            return;
        }
        final int barX = x + ITEMS_X + COLS * CELL;
        final int barY = y + 15 + Mth.floor(currentScroll * CELL / totalH * (windowH - 2));
        final AllGuiTextures pad = AllGuiTextures.STOCK_KEEPER_REQUEST_SCROLL_PAD;
        graphics.blit(pad.location, barX, barY, pad.getWidth(), barSize, pad.getStartX(), pad.getStartY(),
                pad.getWidth(), pad.getHeight(), 256, 256);
        AllGuiTextures.STOCK_KEEPER_REQUEST_SCROLL_TOP.render(graphics, barX, barY);
        if (barSize > 16) {
            AllGuiTextures.STOCK_KEEPER_REQUEST_SCROLL_MID.render(graphics, barX, barY + barSize / 2 - 4);
        }
        AllGuiTextures.STOCK_KEEPER_REQUEST_SCROLL_BOT.render(graphics, barX, barY + barSize - 5);
    }

    private void renderEmptyMessage(final GuiGraphics graphics, final boolean empty, final int x, final int y, final float partialTicks) {
        if (!empty) {
            return;
        }
        final float alpha = Mth.clamp((this.emptyTicks + partialTicks - 10.0F) / 5.0F, 0.0F, 1.0F);
        if (alpha <= 0) {
            return;
        }
        final Component message = this.menu.contents().isEmpty()
                ? Component.translatable("simulatedhoses.gui.port_a_vault.empty")
                : CreateLang.translate("gui.stock_keeper.no_search_results").component();
        final int a = Math.max(4, (int) (alpha * 255)) << 24;
        final List<FormattedCharSequence> lines = this.font.split(message, 160);
        for (int i = 0; i < lines.size(); i++) {
            final int width = this.font.width(lines.get(i));
            final int lineX = x + PortAVaultMenu.WINDOW_WIDTH / 2 - width / 2;
            final int lineY = y + ITEMS_Y + 20 + i * (this.font.lineHeight + 1);
            graphics.drawString(this.font, lines.get(i), lineX + 1, lineY + 1, a | TEXT_DARK, false);
            graphics.drawString(this.font, lines.get(i), lineX, lineY, a | TEXT_LIGHT, false);
        }
    }

    private void renderHeader(final GuiGraphics graphics, final int category, final int x, final int y) {
        (this.hiddenCategories.contains(category) ? AllGuiTextures.STOCK_KEEPER_CATEGORY_HIDDEN : AllGuiTextures.STOCK_KEEPER_CATEGORY_SHOWN)
                .render(graphics, x, y + 6);
        final Component name = this.categoryName(category);
        graphics.drawString(this.font, name, x + 10, y + 8, TEXT_DARK, false);
        graphics.drawString(this.font, name, x + 9, y + 7, TEXT_LIGHT, false);
    }

    private void renderEntry(final GuiGraphics graphics, final VaultContents.Entry entry, final int x, final int y, final boolean hovered) {
        AllGuiTextures.STOCK_KEEPER_REQUEST_SLOT.render(graphics, x, y);
        graphics.renderItem(entry.item(), x + 1, y + 1);
        graphics.renderItemDecorations(this.font, entry.item(), x + 1, y + 1, "");
        if (hovered) {
            graphics.fill(x + 1, y + 1, x + 17, y + 17, 0x80FFFFFF);
        }
        if (entry.count() > 1) {
            graphics.pose().pushPose();
            graphics.pose().translate(x, y, 200);
            this.drawCount(graphics, entry.count());
            graphics.pose().popPose();
        }
    }

    private void drawCount(final GuiGraphics graphics, final int count) {
        final String text = count >= 1000000 ? (count / 1000000) + "m"
                : count >= 10000 ? (count / 1000) + "k"
                : count >= 1000 ? ((count * 10) / 1000) / 10f + "k" : count >= 100 ? count + "" : " " + count;
        int x = (int) Math.floor(-text.length() * 2.5);
        RenderSystem.enableBlend();
        for (final char c : text.toCharArray()) {
            int offset = (c - '0') * 6;
            int width = NUMBERS.getWidth();
            switch (c) {
                case ' ' -> {
                    x += 4;
                    continue;
                }
                case '.' -> {
                    width = 3;
                    offset = 60;
                }
                case 'k' -> offset = 64;
                case 'm' -> {
                    width = 7;
                    offset = 70;
                }
                default -> {
                }
            }
            graphics.blit(NUMBERS.location, 14 + x, 10, 0, NUMBERS.getStartX() + offset, NUMBERS.getStartY(), width, NUMBERS.getHeight(), 256, 256);
            x += width - 1;
        }
    }

    //#region // --- SETTINGS --- //
    private int settingsLeft(final float partialTicks) {
        return this.leftPos + SETTINGS_PANEL_RIGHT - Math.round(this.settingsWidth() * this.settings.getValue(partialTicks));
    }

    private int settingsWidth() {
        int widest = SETTINGS_TEXT_X + this.font.width(Component.translatable("simulatedhoses.gui.port_a_vault.settings"));
        final VaultSettings current = this.menu.settings();
        for (final VaultSettings.Entry entry : VaultSettings.Entry.values()) {
            final int value = entry.isToggle() ? 0 : this.font.width(entryValue(entry, current));
            widest = Math.max(widest, SETTINGS_ROW_TEXT_X + this.font.width(entryLabel(entry)) + value);
        }
        return widest + SETTINGS_TEXT_MARGIN;
    }

    private static Component entryLabel(final VaultSettings.Entry entry) {
        final Component label = Component.translatable("simulatedhoses.gui.port_a_vault.setting_" + entry.key());
        return entry.isToggle() ? label : Component.translatable("simulatedhoses.gui.port_a_vault.setting_value", label, "");
    }

    private static Component entryValue(final VaultSettings.Entry entry, final VaultSettings settings) {
        return Component.translatable("simulatedhoses.gui.port_a_vault.setting_" + entry.key() + "." + settings.valueKey(entry));
    }

    private boolean settingsShown() {
        return this.settings.getValue() > 0.99F;
    }

    private void renderSettings(final GuiGraphics graphics, final float partialTicks) {
        if (this.settings.getValue(partialTicks) <= 0.0F) {
            return;
        }
        final int left = this.settingsLeft(partialTicks);
        final int top = this.topPos + SETTINGS_PANEL_Y;
        this.renderPage(graphics, left, top, this.settingsWidth());
        graphics.drawString(this.font, Component.translatable("simulatedhoses.gui.port_a_vault.settings"), left + SETTINGS_TEXT_X, top + SETTINGS_TITLE_Y, ADDRESS_TEXT, false);

        final VaultSettings current = this.menu.settings();
        final int rowX = left + SETTINGS_TEXT_X;
        for (final VaultSettings.Entry entry : VaultSettings.Entry.values()) {
            final int rowY = top + SETTINGS_ROW_Y + entry.ordinal() * SETTINGS_ROW_HEIGHT;
            final boolean on = current.checked(entry);
            if (entry.isToggle()) {
                graphics.drawString(this.font, "\u25A1", rowX, rowY, on ? CLIPBOARD_BOX_CHECKED : CLIPBOARD_BOX, false);
                if (on) {
                    graphics.drawString(this.font, "\u2714", rowX, rowY - 1, CLIPBOARD_CHECKED, false);
                }
            } else {
                RenderSystem.enableBlend();
                AllGuiTextures.CLIPBOARD_ADDRESS.render(graphics, rowX - 1, rowY - 1);
            }
            final Component label = entryLabel(entry);
            graphics.drawString(this.font, label, left + SETTINGS_ROW_TEXT_X, rowY, on ? CLIPBOARD_CHECKED : CLIPBOARD_TEXT, false);
            if (!entry.isToggle()) {
                graphics.drawString(this.font, entryValue(entry, current), left + SETTINGS_ROW_TEXT_X + this.font.width(label), rowY,
                        ADDRESS_TEXT, false);
            }
        }
    }

    private void renderPage(final GuiGraphics graphics, final int left, final int top, final int width) {
        final int upper = SETTINGS_PANEL_HEIGHT - SETTINGS_PAGE_BOTTOM;
        this.renderPageRows(graphics, left, top, width, 0, upper);
        this.renderPageRows(graphics, left, top + upper, width, SETTINGS_TEXTURE_HEIGHT - 1 - SETTINGS_PAGE_BOTTOM, SETTINGS_PAGE_BOTTOM);
    }

    private void renderPageRows(final GuiGraphics graphics, final int left, final int top, final int width, final int v, final int height) {
        final int first = Math.min(width, SETTINGS_TEXTURE_WIDTH);
        graphics.blit(SETTINGS_TEXTURE, left, top, 0, v, first, height, SETTINGS_TEXTURE_WIDTH, SETTINGS_TEXTURE_HEIGHT);
        for (int x = first; x < width; x += SETTINGS_PAGE_STRIP) {
            graphics.blit(SETTINGS_TEXTURE, left + x, top, SETTINGS_TEXTURE_WIDTH - 1 - SETTINGS_PAGE_STRIP, v,
                    Math.min(SETTINGS_PAGE_STRIP, width - x), height, SETTINGS_TEXTURE_WIDTH, SETTINGS_TEXTURE_HEIGHT);
        }
    }

    //#region // --- TABS (ONE OPEN AT A TIME) --- //
    private int leftTabY(final SideTab tab) {
        return this.tabY(tab.ordinal());
    }

    private boolean overLeftTab(final SideTab tab, final double mouseX, final double mouseY) {
        final int left = this.leftPos + LEFT_TAB_X;
        final int top = this.topPos + this.leftTabY(tab);
        return mouseX >= left && mouseX < left + TAB_WIDTH && mouseY >= top && mouseY < top + TAB_HEIGHT;
    }

    @Nullable
    private SideTab leftTabAt(final double mouseX, final double mouseY) {
        for (final SideTab tab : LEFT_TABS) {
            if (this.overLeftTab(tab, mouseX, mouseY)) {
                return tab;
            }
        }
        return null;
    }

    private LerpedFloat slide(final SideTab tab) {
        return switch (tab) {
            case SETTINGS -> this.settings;
            case CATEGORIES -> this.categoriesSlide;
            case CRAFTING -> this.craftingSlide;
            case CUTTING -> this.cuttingSlide;
        };
    }

    private static boolean isLeft(final SideTab tab) {
        return tab == SideTab.SETTINGS || tab == SideTab.CATEGORIES;
    }

    private void toggleTab(final SideTab tab) {
        final boolean left = isLeft(tab);
        final SideTab current = left ? this.openLeftTab : this.openRightTab;
        final SideTab next = current == tab ? null : tab;
        if (current == SideTab.CATEGORIES) {
            this.stopEditingCategory();
        }
        for (final SideTab other : SideTab.values()) {
            if (isLeft(other) == left) {
                this.slide(other).chase(other == next ? 1 : 0, 0.4, Chaser.EXP);
            }
        }
        if (left) {
            this.openLeftTab = next;
        } else {
            this.openRightTab = next;
        }
        this.playUiSound(SoundEvents.BOOK_PAGE_TURN, 1, 1);
    }
    //#endregion

    @Nullable
    private VaultSettings.Entry settingAt(final double mouseX, final double mouseY) {
        if (!this.settingsShown()) {
            return null;
        }
        final int left = this.settingsLeft(1.0F) + SETTINGS_TEXT_X - 2;
        final int top = this.topPos + SETTINGS_PANEL_Y + SETTINGS_ROW_Y - 2;
        if (mouseX < left || mouseX >= this.leftPos + SETTINGS_PANEL_RIGHT || mouseY < top) {
            return null;
        }
        final int row = (int) (mouseY - top) / SETTINGS_ROW_HEIGHT;
        return row < VaultSettings.Entry.values().length ? VaultSettings.Entry.values()[row] : null;
    }

    // * Keeps JEI clear of a panel
    @Override
    public List<Rect2i> getExtraAreas() {
        final List<Rect2i> areas = new ArrayList<>();
        for (final SideTab tab : SideTab.values()) {
            final LerpedFloat slide = this.slide(tab);
            if (slide.getChaseTarget() > 0.0F || slide.getValue() > JEI_RELEASE) {
                areas.add(this.panelArea(tab));
            }
        }
        return areas;
    }

    private Rect2i panelArea(final SideTab tab) {
        if (tab == SideTab.CUTTING) {
            return new Rect2i(this.leftPos + PortAVaultMenu.CUTTING_PANEL_LEFT, this.topPos + PortAVaultMenu.CUTTING_PANEL_Y, CUTTING_TEXTURE_WIDTH, CUTTING_HEIGHT);
        }
        if (tab == SideTab.CRAFTING) {
            return new Rect2i(this.leftPos + PortAVaultMenu.CRAFTING_PANEL_LEFT, this.topPos + PortAVaultMenu.CRAFTING_PANEL_Y, PortAVaultMenu.CRAFTING_WIDTH, CRAFTING_HEIGHT);
        }
        if (tab == SideTab.SETTINGS) {
            final int left = this.settingsLeft(1.0F);
            return new Rect2i(left, this.topPos + SETTINGS_PANEL_Y, this.leftPos + SETTINGS_PANEL_RIGHT - left, SETTINGS_PANEL_HEIGHT);
        }
        return new Rect2i(this.categoriesLeft(1.0F), this.topPos + PortAVaultMenu.CATEGORIES_PANEL_Y, PortAVaultMenu.CATEGORIES_WIDTH, this.categoriesHeight());
    }

    @Override
    protected boolean hasClickedOutside(final double mouseX, final double mouseY, final int left, final int top, final int button) {
        for (final SideTab tab : SideTab.values()) {
            if (this.slide(tab).getValue() > 0.0F && this.panelArea(tab).contains((int) mouseX, (int) mouseY)) {
                return false;
            }
        }
        return super.hasClickedOutside(mouseX, mouseY, left, top, button);
    }
    //#endregion

    //#region // --- CATEGORIES PANEL --- //
    private int categoriesLeft(final float partialTicks) {
        return this.leftPos + PortAVaultMenu.CATEGORIES_PANEL_RIGHT - Math.round(PortAVaultMenu.CATEGORIES_WIDTH * this.categoriesSlide.getValue(partialTicks));
    }

    private boolean categoriesShown() {
        return this.categoriesSlide.getValue() > 0.99F;
    }

    private int categoryRowsTop() {
        return this.topPos + PortAVaultMenu.CATEGORIES_PANEL_Y + CATEGORY_ROWS_Y;
    }

    private void blitCategories(final GuiGraphics graphics, final int x, final int y, final int u, final int v, final int width, final int height) {
        graphics.blit(CATEGORIES_TEXTURE, x, y, u, v, width, height, CATEGORIES_TEXTURE_SIZE, CATEGORIES_TEXTURE_SIZE);
    }

    private int categoriesHeight() {
        return CATEGORY_HEADER_HEIGHT + (this.menu.isEditingCategory() ? CATEGORY_EDITOR_BODY : CATEGORY_LIST_BODY) + CATEGORY_FOOTER_HEIGHT;
    }

    private void renderCategories(final GuiGraphics graphics, final float partialTicks, final int mouseX, final int mouseY) {
        if (this.categoriesSlide.getValue(partialTicks) <= 0.0F) {
            return;
        }
        final int left = this.categoriesLeft(partialTicks);
        final int top = this.topPos + PortAVaultMenu.CATEGORIES_PANEL_Y;
        final int width = PortAVaultMenu.CATEGORIES_WIDTH;
        final boolean editing = this.menu.isEditingCategory();
        final int body = editing ? CATEGORY_EDITOR_BODY : CATEGORY_LIST_BODY;
        this.blitCategories(graphics, left, top, 0, 0, width, CATEGORY_HEADER_HEIGHT);
        for (int y = 0; y < body; y += CATEGORY_SLICE_HEIGHT) {
            this.blitCategories(graphics, left, top + CATEGORY_HEADER_HEIGHT + y, 0, 19, width, Math.min(CATEGORY_SLICE_HEIGHT, body - y));
        }
        this.blitCategories(graphics, left, top + CATEGORY_HEADER_HEIGHT + body, 0, 40, width, CATEGORY_FOOTER_HEIGHT);
        final Component title = editing ? CreateLang.translate("gui.stock_ticker.category_editor").component()
                : Component.translatable("simulatedhoses.gui.port_a_vault.categories");
        graphics.drawString(this.font, title, left + width / 2 - this.font.width(title) / 2, top + 5, CATEGORY_TITLE_COLOR, false);
        if (editing) {
            this.blitCategories(graphics, left + CATEGORY_BOX_X, top + CATEGORY_BOX_Y, 6, 116, 40, 32);
            this.blitCategories(graphics, left + CATEGORY_TAG_X, top + CATEGORY_EDITOR_TAG_Y, 6, 97, CATEGORY_TAG_WIDTH, 18);
            return;
        }
        final int rowsTop = top + CATEGORY_ROWS_Y;
        final List<ItemStack> categories = this.menu.categories();
        final float scrolled = this.categoryScroll.getValue(partialTicks);
        graphics.enableScissor(left, rowsTop - 1, Math.min(left + width, this.leftPos + LEFT_TAB_X), top + CATEGORY_HEADER_HEIGHT + CATEGORY_LIST_BODY);
        for (int i = 0; i <= categories.size(); i++) {
            final int rowY = rowsTop + Math.round((i - scrolled) * CATEGORY_ROW_HEIGHT);
            if (i == categories.size()) {
                if (this.menu.isAdmin() && categories.size() < PortAVaultMenu.MAX_CATEGORIES) {
                    this.blitCategories(graphics, left + CATEGORY_TAG_X, rowY, 6, 59, CATEGORY_NEW_WIDTH, 18);
                }
                break;
            }
            this.blitCategories(graphics, left + CATEGORY_TAG_X, rowY, 6, 78, CATEGORY_TAG_WIDTH, 18);
            graphics.renderItem(categories.get(i), left + CATEGORY_TAG_X + 14, rowY + 1);
            graphics.drawString(this.font, this.tagText(this.categoryName(i).getString()),
                    left + CATEGORY_TAG_X + CATEGORY_NAME_X, rowY + 5, CATEGORY_NAME_COLOR, false);
            if (this.menu.isAdmin()) {
                if (i > 0) {
                    this.blitCategories(graphics, left + CATEGORY_ARROW_X, rowY + 1, 119, 79, 8, 8);
                }
                if (i < categories.size() - 1) {
                    this.blitCategories(graphics, left + CATEGORY_ARROW_X, rowY + 10, 119, 88, 8, 8);
                }
            }
        }
        graphics.disableScissor();
    }

    private enum RowPart {
        NAME, UP, DOWN, DELETE, NEW
    }

    private record RowHit(int index, RowPart part) {
    }

    @Nullable
    private RowHit categoryRowAt(final double mouseX, final double mouseY) {
        if (!this.categoriesShown() || this.menu.isEditingCategory()) {
            return null;
        }
        final int left = this.categoriesLeft(1.0F);
        final int rowsTop = this.categoryRowsTop();
        if (mouseY < rowsTop || mouseY >= this.topPos + PortAVaultMenu.CATEGORIES_PANEL_Y + CATEGORY_HEADER_HEIGHT + CATEGORY_LIST_BODY) {
            return null;
        }
        final double local = (mouseY - rowsTop) / CATEGORY_ROW_HEIGHT + this.categoryScroll.getValue();
        final int index = Mth.floor(local);
        final double inRow = (local - index) * CATEGORY_ROW_HEIGHT;
        final double x = mouseX - left;
        final int size = this.menu.categories().size();
        if (index < 0 || index > size || inRow >= 18) {
            return null;
        }
        if (index == size) {
            return this.menu.isAdmin() && size < PortAVaultMenu.MAX_CATEGORIES && x >= CATEGORY_TAG_X && x < CATEGORY_TAG_X + CATEGORY_NEW_WIDTH
                    ? new RowHit(index, RowPart.NEW) : null;
        }
        if (this.menu.isAdmin()) {
            if (x >= CATEGORY_ARROW_X && x < CATEGORY_ARROW_X + 8) {
                if (inRow < 9 && index > 0) {
                    return new RowHit(index, RowPart.UP);
                }
                if (inRow >= 9 && index < size - 1) {
                    return new RowHit(index, RowPart.DOWN);
                }
                return null;
            }
            if (x >= CATEGORY_DELETE_X && x < CATEGORY_DELETE_X + 9) {
                return new RowHit(index, RowPart.DELETE);
            }
        }
        return x >= CATEGORY_TAG_X + 6 && x < CATEGORY_DELETE_X ? new RowHit(index, RowPart.NAME) : null;
    }

    private String tagText(final String name) {
        if (this.font.width(name) <= CATEGORY_NAME_WIDTH) {
            return name;
        }
        return this.font.plainSubstrByWidth(name, CATEGORY_NAME_WIDTH - this.font.width("...")).stripTrailing() + "...";
    }

    private boolean overCategoryConfirm(final double mouseX, final double mouseY) {
        if (!this.categoriesShown() || !this.menu.isEditingCategory()) {
            return false;
        }
        final double x = mouseX - this.categoriesLeft(1.0F);
        final double y = mouseY - (this.topPos + PortAVaultMenu.CATEGORIES_PANEL_Y + CATEGORY_EDITOR_TAG_Y);
        return x >= CATEGORY_CONFIRM_X && x < CATEGORY_CONFIRM_X + CATEGORY_CONFIRM_WIDTH && y >= 0 && y < 18;
    }

    private void sendCategory(final PortAVaultMenu.CategoryAction action, final int index, final boolean toEnd, final String name) {
        this.menu.handleCategory(action, index, toEnd, name);
        PacketDistributor.sendToServer(new PortAVaultPackets.Category(this.menu.containerId, action.ordinal(), index, toEnd, name));
    }

    private void playToggleSound(final boolean turningOn) {
        this.playUiSound(turningOn ? SoundEvents.COPPER_BULB_TURN_ON : SoundEvents.COPPER_BULB_TURN_OFF, 1, 1);
    }

    private void startEditingCategory(final int index) {
        final String current = index >= 0 && this.menu.categories().get(index).has(DataComponents.CUSTOM_NAME)
                ? this.menu.categories().get(index).getHoverName().getString() : "";
        this.sendCategory(PortAVaultMenu.CategoryAction.EDIT, index, false, "");
        this.categoryName = new EditBox(new NoShadowFontWrapper(this.font), this.categoriesLeft(1.0F) + CATEGORY_EDITOR_NAME_X,
                this.topPos + PortAVaultMenu.CATEGORIES_PANEL_Y + CATEGORY_EDITOR_TAG_Y + 5,
                CATEGORY_EDITOR_NAME_WIDTH, 10, Component.empty());
        this.categoryName.setBordered(false);
        this.categoryName.setTextColor(CATEGORY_NAME_COLOR);
        this.categoryName.setMaxLength(PortAVaultMenu.MAX_CATEGORY_NAME);
        this.categoryName.setValue(current.isEmpty() ? CreateLang.translate("gui.stock_ticker.new_category").string() : current);
        this.addRenderableWidget(this.categoryName);
        this.playUiSound(SoundEvents.UI_BUTTON_CLICK.value(), 1, 1);
    }

    private void stopEditingCategory() {
        if (!this.menu.isEditingCategory()) {
            return;
        }
        final String name = this.categoryName == null ? "" : this.categoryName.getValue();
        this.sendCategory(PortAVaultMenu.CategoryAction.CONFIRM, 0, false,
                name.equals(CreateLang.translate("gui.stock_ticker.new_category").string()) ? "" : name);
        if (this.categoryName != null) {
            this.removeWidget(this.categoryName);
            this.categoryName = null;
        }
        this.playUiSound(SoundEvents.UI_BUTTON_CLICK.value(), 1, 1);
    }

    private int maxCategoryScroll() {
        return Math.max(0, this.menu.categories().size() + 1 - CATEGORY_VISIBLE_ROWS);
    }

    @Override
    public void removed() {
        this.stopEditingCategory();
        super.removed();
    }
    //#endregion

    //#region // --- UPGRADE PANELS --- //
    private int rightPanelLeft(final LerpedFloat slide, final float partialTicks) {
        return this.leftPos + PortAVaultMenu.CRAFTING_PANEL_LEFT - PortAVaultMenu.CRAFTING_WIDTH
                + Math.round(PortAVaultMenu.CRAFTING_WIDTH * slide.getValue(partialTicks));
    }

    private boolean craftingShown() {
        return this.openRightTab == SideTab.CRAFTING && this.craftingSlide.getValue() > 0.99F && this.menu.craftingOn();
    }

    private boolean cuttingShown() {
        return this.openRightTab == SideTab.CUTTING && this.cuttingSlide.getValue() > 0.99F && this.menu.cuttingOn();
    }

    public void openCraftingTab() {
        if (this.openRightTab != SideTab.CRAFTING && this.menu.craftingOn()) {
            this.toggleTab(SideTab.CRAFTING);
        }
    }

    public void openCuttingTab() {
        if (this.openRightTab != SideTab.CUTTING && this.menu.cuttingOn()) {
            this.toggleTab(SideTab.CUTTING);
        }
    }

    @Nullable
    private SideTab footerPanel() {
        return this.craftingShown() ? SideTab.CRAFTING : this.cuttingShown() ? SideTab.CUTTING : null;
    }

    private int[] footerButtons(final SideTab panel) {
        return panel == SideTab.CUTTING ? CUTTING_BUTTONS : CRAFTING_BUTTONS;
    }

    private static int[] footerButtonX(final SideTab panel) {
        return panel == SideTab.CUTTING ? CUTTING_BUTTON_X : CRAFTING_BUTTON_X;
    }

    private static boolean isClearButton(final int button) {
        return button == PortAVaultMenu.CRAFTING_CLEAR_BUTTON || button == PortAVaultMenu.CUTTING_CLEAR_BUTTON;
    }

    private boolean shiftsToVault(final SideTab panel) {
        return panel == SideTab.CUTTING ? this.menu.cuttingData().shiftToVault() : this.menu.craftingData().shiftToVault();
    }

    private boolean refills(final SideTab panel) {
        return panel == SideTab.CUTTING ? this.menu.cuttingData().refill() : this.menu.craftingData().refill();
    }

    private Icon footerIcon(final SideTab panel, final int button) {
        return switch (button) {
            case PortAVaultMenu.CRAFTING_TARGET_BUTTON, PortAVaultMenu.CUTTING_TARGET_BUTTON -> this.shiftsToVault(panel) ? TO_VAULT_ICON : TO_INVENTORY_ICON;
            default -> REFILL_ICON;
        };
    }

    private boolean footerToggled(final SideTab panel, final int button) {
        return switch (button) {
            case PortAVaultMenu.CRAFTING_REFILL_BUTTON, PortAVaultMenu.CUTTING_REFILL_BUTTON -> this.refills(panel);
            default -> false;
        };
    }

    private void renderCrafting(final GuiGraphics graphics, final float partialTicks, final int mouseX, final int mouseY) {
        if (this.craftingSlide.getValue(partialTicks) <= 0.0F) {
            return;
        }
        final int left = this.rightPanelLeft(this.craftingSlide, partialTicks);
        final int top = this.topPos + PortAVaultMenu.CRAFTING_PANEL_Y;
        graphics.blit(CRAFTING_TEXTURE, left, top, 0, 0, PortAVaultMenu.CRAFTING_WIDTH, CRAFTING_HEIGHT, 256, 256);
        this.renderPanelTitle(graphics, "crafting", left, top);
        this.renderFooter(graphics, SideTab.CRAFTING, left, top, mouseX, mouseY);
    }

    private void renderPanelTitle(final GuiGraphics graphics, final String key, final int left, final int top) {
        final Component title = Component.translatable("simulatedhoses.gui.port_a_vault." + key);
        graphics.drawString(this.font, title, left + PortAVaultMenu.CRAFTING_WIDTH / 2 - this.font.width(title) / 2, top + 4, CATEGORY_TITLE_COLOR, false);
    }

    private void renderFooter(final GuiGraphics graphics, final SideTab panel, final int left, final int top, final int mouseX, final int mouseY) {
        final int hovered = this.footerPanel() == panel ? this.footerButtonAt(mouseX, mouseY) : Integer.MIN_VALUE;
        final int by = top + CRAFTING_BUTTON_Y;
        this.renderGreyButton(graphics, left + CRAFTING_SETTINGS_X, by, this.buttonState(CRAFTING_SETTINGS_TOGGLE, hovered, craftingSettingsOpen), SETTINGS_ICON);
        if (!craftingSettingsOpen) {
            return;
        }
        final int[] buttons = footerButtons(panel);
        final int[] buttonX = footerButtonX(panel);
        for (int i = 0; i < buttons.length; i++) {
            final int button = buttons[i];
            if (isClearButton(button)) {
                final ButtonState trash = this.buttonState(button, hovered, false);
                graphics.blit(CRAFTING_TEXTURE, left + buttonX[i], by, Math.min(trash.ordinal(), ButtonState.PRESSED.ordinal()) * CRAFTING_BUTTON_SIZE, TRASH_V,
                        CRAFTING_BUTTON_SIZE, CRAFTING_BUTTON_SIZE, 256, 256);
            } else {
                this.renderGreyButton(graphics, left + buttonX[i], by, this.buttonState(button, hovered, this.footerToggled(panel, button)),
                        this.footerIcon(panel, button));
            }
        }
    }

    private ButtonState buttonState(final int button, final int hovered, final boolean toggled) {
        if (this.pressedCraftingButton == button && hovered == button) {
            return ButtonState.PRESSED;
        }
        if (hovered == button) {
            return ButtonState.HOVER;
        }
        return toggled ? ButtonState.TOGGLED : ButtonState.NORMAL;
    }

    private void renderGreyButton(final GuiGraphics graphics, final int x, final int y, final ButtonState state, final Icon icon) {
        graphics.blit(icon.texture(), x, y, state.ordinal() * CRAFTING_BUTTON_SIZE, GREY_BUTTON_V, CRAFTING_BUTTON_SIZE, CRAFTING_BUTTON_SIZE,
                256, 256);
        graphics.blit(icon.texture(), x + icon.x(), y + icon.y(), icon.u(), icon.v(), icon.width(), icon.height(), 256, 256);
    }

    private int footerButtonAt(final double mouseX, final double mouseY) {
        final SideTab panel = this.footerPanel();
        if (panel == null) {
            return Integer.MIN_VALUE;
        }
        final int left = this.leftPos + PortAVaultMenu.CRAFTING_PANEL_LEFT;
        final int top = this.topPos + PortAVaultMenu.CRAFTING_PANEL_Y + CRAFTING_BUTTON_Y;
        if (mouseY < top || mouseY >= top + CRAFTING_BUTTON_SIZE) {
            return Integer.MIN_VALUE;
        }
        if (mouseX >= left + CRAFTING_SETTINGS_X && mouseX < left + CRAFTING_SETTINGS_X + CRAFTING_BUTTON_SIZE) {
            return CRAFTING_SETTINGS_TOGGLE;
        }
        final int[] buttons = footerButtons(panel);
        for (int i = 0; i < buttons.length && craftingSettingsOpen; i++) {
            final int bx = left + footerButtonX(panel)[i];
            if (mouseX >= bx && mouseX < bx + CRAFTING_BUTTON_SIZE) {
                return buttons[i];
            }
        }
        return Integer.MIN_VALUE;
    }

    private List<Component> footerTooltip(final int button) {
        final SideTab panel = this.footerPanel() == null ? SideTab.CRAFTING : this.footerPanel();
        final String key = "simulatedhoses.gui.port_a_vault.";
        final String own = key + (panel == SideTab.CUTTING ? "cutting_" : "crafting_");
        final List<Component> lines = new ArrayList<>();
        switch (button) {
            case CRAFTING_SETTINGS_TOGGLE -> {
                lines.add(Component.translatable(key + (craftingSettingsOpen ? "crafting_settings_hide" : "crafting_settings_show")).withStyle(HEADER_STYLE));
                lines.add(clickHint("click_to_toggle"));
            }
            case PortAVaultMenu.CRAFTING_CLEAR_BUTTON, PortAVaultMenu.CUTTING_CLEAR_BUTTON -> {
                lines.add(Component.translatable(own + "clear").withStyle(HEADER_STYLE));
                final String tip = this.clearArmed ? key + "crafting_clear_confirm" : own + "clear_tip";
                for (final String line : Component.translatable(tip).getString().split("\\n")) {
                    lines.add(Component.literal(line).withStyle(this.clearArmed ? ChatFormatting.RED : ChatFormatting.GRAY));
                }
            }
            case PortAVaultMenu.CRAFTING_TARGET_BUTTON, PortAVaultMenu.CUTTING_TARGET_BUTTON -> {
                lines.add(Component.translatable(key + "crafting_target", this.shiftsToVault(panel)
                        ? Component.translatable(key + "target_vault").withStyle(ChatFormatting.GOLD)
                        : Component.translatable(key + "target_inventory").withStyle(ChatFormatting.GRAY)).withStyle(HEADER_STYLE));
                lines.add(clickHint("click_to_toggle"));
            }
            default -> {
                lines.add(Component.translatable(key + "crafting_refill", onOff(this.refills(panel))).withStyle(HEADER_STYLE));
                for (final String line : Component.translatable(own + "refill_tip").getString().split("\\n")) {
                    lines.add(Component.literal(line).withStyle(ChatFormatting.GRAY));
                }
                lines.add(clickHint("click_to_toggle"));
            }
        }
        return lines;
    }

    private static Component upgradeTabName(final ItemStack upgrade) {
        final String key = "simulatedhoses.gui.port_a_vault.";
        if (upgrade.getItem() instanceof VaultCraftingUpgradeItem) {
            return Component.translatable(key + "crafting");
        }
        if (upgrade.getItem() instanceof VaultCuttingUpgradeItem) {
            return Component.translatable(key + "cutting");
        }
        return upgrade.getHoverName();
    }

    private void playCutSound() {
        final int cuts = this.menu.cuts();
        if (this.seenCuts >= 0 && cuts != this.seenCuts) {
            this.playUiSound(SoundEvents.UI_STONECUTTER_TAKE_RESULT, 1, 1);
        }
        this.seenCuts = cuts;
    }

    //#region // --- RECIPE VIEWER CLICK AREAS --- //
    public enum RecipeArea {
        CRAFTING
    }

    public record RecipeClick(int x, int y, int width, int height, RecipeArea area) {
    }

    public List<RecipeClick> recipeClicks() {
        final int x = PortAVaultMenu.CRAFTING_PANEL_LEFT;
        final int y = PortAVaultMenu.CRAFTING_PANEL_Y;
        if (this.craftingShown()) {
            return List.of(new RecipeClick(x + 68, y + 40, 22, 15, RecipeArea.CRAFTING));
        }
        return List.of();
    }
    //#endregion

    //#region // --- CUTTING PANEL --- //
    private List<VaultCutting.Option> cuttingOptions() {
        final ItemStack input = this.menu.cuttingInput();
        if (!ItemStack.isSameItemSameComponents(input, this.optionsFor)) {
            this.optionsFor = input.copyWithCount(1);
            this.cutOptions = this.minecraft.level == null ? List.of() : VaultCutting.options(this.minecraft.level, input);
            this.cutScroll.startWithValue(0);
        }
        return this.cutOptions;
    }

    private int maxCutScroll() {
        return Math.max(0, (this.cuttingOptions().size() + CUT_COLS - 1) / CUT_COLS - CUT_ROWS);
    }

    private int chosenCut() {
        final VaultCuttingData data = this.menu.cuttingData();
        final List<VaultCutting.Option> options = this.cuttingOptions();
        for (int i = 0; data.recipe().isPresent() && i < options.size(); i++) {
            if (options.get(i).id().equals(data.recipe().get())) {
                return i;
            }
        }
        return -1;
    }

    private void renderCutting(final GuiGraphics graphics, final float partialTicks, final int mouseX, final int mouseY) {
        if (this.cuttingSlide.getValue(partialTicks) <= 0.0F) {
            return;
        }
        final int left = this.rightPanelLeft(this.cuttingSlide, partialTicks);
        final int top = this.topPos + PortAVaultMenu.CUTTING_PANEL_Y;
        graphics.blit(CUTTING_TEXTURE, left, top, 0, 0, CUTTING_TEXTURE_WIDTH, CRAFTING_HEIGHT, 256, 256);
        graphics.blit(CUTTING_TEXTURE, left + CUT_BOX_BOTTOM_X, top + CRAFTING_HEIGHT, CUT_BOX_BOTTOM_X, CRAFTING_HEIGHT,
                CUT_BOX_BOTTOM_WIDTH, CUT_BOX_BOTTOM_HEIGHT, 256, 256);
        this.renderPanelTitle(graphics, "cutting", left, top);
        graphics.enableScissor(Math.max(left, this.leftPos + VAULT_RIGHT_EDGE), top, left + CUTTING_TEXTURE_WIDTH, top + CUTTING_HEIGHT);
        this.renderSaw(graphics, left, top);
        graphics.disableScissor();
        final List<VaultCutting.Option> options = this.cuttingOptions();
        final int maxScroll = this.maxCutScroll();
        if (this.cutScroll.getChaseTarget() > maxScroll) {
            this.cutScroll.startWithValue(maxScroll);
        }
        final float scrolled = Mth.clamp(this.cutScroll.getValue(partialTicks), 0, maxScroll);
        if (maxScroll > 0) {
            final int knobY = top + CUT_SCROLL_Y + Math.round((CUT_SCROLL_HEIGHT - CUT_KNOB_HEIGHT) * scrolled / maxScroll);
            graphics.blit(CUTTING_TEXTURE, left + CUT_SCROLL_X, knobY, CUT_KNOB_U, CUT_KNOB_V, CUT_KNOB_WIDTH, CUT_KNOB_HEIGHT, 256, 256);
        }
        final int chosen = this.chosenCut();
        final int hovered = this.cutRecipeAt(mouseX, mouseY);
        graphics.enableScissor(Math.max(left, this.leftPos + VAULT_RIGHT_EDGE), top + CUT_CLIP_TOP, left + CUT_SCROLL_X, top + CUT_CLIP_BOTTOM);
        final int firstRow = Math.max(0, Mth.floor(scrolled + (float) (CUT_CLIP_TOP - CUT_RECIPES_Y) / CUT_BUTTON_HEIGHT));
        for (int i = 0; i < CUT_COLS * (CUT_ROWS + 2); i++) {
            final int row = firstRow + i / CUT_COLS;
            final int index = row * CUT_COLS + i % CUT_COLS;
            if (index >= options.size()) {
                break;
            }
            final int x = left + CUT_RECIPES_X + (i % CUT_COLS) * CUT_BUTTON_WIDTH;
            final int y = top + CUT_RECIPES_Y + Math.round((row - scrolled) * CUT_BUTTON_HEIGHT);
            final int u = index == this.pressedCut && index == hovered ? CUT_BUTTON_PRESSED_U : index == chosen ? CUT_BUTTON_CHOSEN_U
                    : index == hovered ? CUT_BUTTON_HOVER_U : 0;
            graphics.blit(CUTTING_TEXTURE, x, y, u, CUT_BUTTON_V, CUT_BUTTON_WIDTH, CUT_BUTTON_HEIGHT, 256, 256);
            final ItemStack result = options.get(index).result();
            graphics.renderItem(result, x, y + 1);
            graphics.renderItemDecorations(this.font, result, x, y + 1);
        }
        graphics.disableScissor();
        this.renderFooter(graphics, SideTab.CUTTING, left, top, mouseX, mouseY);
    }

    private void renderSaw(final GuiGraphics graphics, final int left, final int top) {
        final PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(left + BOX_MODEL_X, top + BOX_MODEL_Y, 200);
        pose.mulPose(Axis.XP.rotationDegrees(-15.5f));
        pose.mulPose(Axis.YP.rotationDegrees(22.5f + 90));
        final float angle = (AnimationTickHolder.getRenderTime() * 4f) % 360;
        GuiGameElement.of(AllBlocks.SHAFT.getDefaultState().setValue(BlockStateProperties.AXIS, Direction.Axis.X))
                .lighting(SAW_LIGHTING)
                .rotateBlock(-angle, 0, 0)
                .scale(MODEL_SCALE)
                .render(graphics);
        GuiGameElement.of(AllBlocks.MECHANICAL_SAW.getDefaultState().setValue(SawBlock.FACING, Direction.UP))
                .lighting(SAW_LIGHTING)
                .rotateBlock(0, 0, 0)
                .scale(MODEL_SCALE)
                .render(graphics);
        GuiGameElement.of(AllPartialModels.SAW_BLADE_VERTICAL_ACTIVE)
                .lighting(SAW_LIGHTING)
                .rotateBlock(0, -90, -90)
                .scale(MODEL_SCALE)
                .render(graphics);
        pose.popPose();
    }

    private int cutRecipeAt(final double mouseX, final double mouseY) {
        if (!this.cuttingShown()) {
            return -1;
        }
        final int top = this.topPos + PortAVaultMenu.CUTTING_PANEL_Y;
        final double x = mouseX - (this.leftPos + PortAVaultMenu.CUTTING_PANEL_LEFT + CUT_RECIPES_X);
        if (x < 0 || x >= CUT_COLS * CUT_BUTTON_WIDTH || mouseY < top + CUT_CLIP_TOP || mouseY >= top + CUT_CLIP_BOTTOM) {
            return -1;
        }
        final double y = mouseY - (top + CUT_RECIPES_Y) + this.cutScroll.getValue() * CUT_BUTTON_HEIGHT;
        if (y < 0) {
            return -1;
        }
        final int index = Mth.floor(y / CUT_BUTTON_HEIGHT) * CUT_COLS + (int) x / CUT_BUTTON_WIDTH;
        return index < this.cuttingOptions().size() ? index : -1;
    }

    private boolean overCutScroll(final double mouseX, final double mouseY) {
        final int x = this.leftPos + PortAVaultMenu.CUTTING_PANEL_LEFT + CUT_SCROLL_X;
        final int y = this.topPos + PortAVaultMenu.CUTTING_PANEL_Y + CUT_SCROLL_Y;
        return this.cuttingShown() && mouseX >= x && mouseX < x + CUT_KNOB_WIDTH && mouseY >= y && mouseY < y + CUT_SCROLL_HEIGHT;
    }

    private boolean overCutList(final double mouseX, final double mouseY) {
        final int x = this.leftPos + PortAVaultMenu.CUTTING_PANEL_LEFT + CUT_RECIPES_X;
        final int y = this.topPos + PortAVaultMenu.CUTTING_PANEL_Y + CUT_SCROLL_Y;
        return this.cuttingShown() && mouseX >= x && mouseX < x + CUT_SCROLL_X - CUT_RECIPES_X + CUT_KNOB_WIDTH
                && mouseY >= y && mouseY < y + CUT_SCROLL_HEIGHT;
    }

    private void dragCutScroll(final double mouseY) {
        final int top = this.topPos + PortAVaultMenu.CUTTING_PANEL_Y + CUT_SCROLL_Y;
        final int maxScroll = this.maxCutScroll();
        final double along = (mouseY - top - CUT_KNOB_HEIGHT / 2.0) / (CUT_SCROLL_HEIGHT - CUT_KNOB_HEIGHT);
        this.cutScroll.chase(Mth.clamp(along * maxScroll, 0, maxScroll), 0.8, Chaser.EXP);
        if (this.minecraft.isWindowActive()) {
            final Window window = this.minecraft.getWindow();
            final double scaleX = window.getGuiScaledWidth() / (double) window.getScreenWidth();
            final double scaleY = window.getGuiScaledHeight() / (double) window.getScreenHeight();
            final int barX = this.leftPos + PortAVaultMenu.CUTTING_PANEL_LEFT + CUT_SCROLL_X + CUT_KNOB_WIDTH / 2;
            final double clampedY = Mth.clamp(mouseY, top + CUT_KNOB_HEIGHT / 2.0, top + CUT_SCROLL_HEIGHT - CUT_KNOB_HEIGHT / 2.0);
            GLFW.glfwSetCursorPos(window.getWindow(), barX / scaleX, clampedY / scaleY);
        }
    }

    private List<Component> cutTooltip(final VaultCutting.Option option) {
        final List<Component> lines = new ArrayList<>(getTooltipFromItem(this.minecraft, option.result()));
        for (final ProcessingOutput extra : option.extras()) {
            final ItemStack stack = extra.getStack();
            lines.add((extra.getChance() < 1.0F
                    ? Component.translatable("simulatedhoses.gui.port_a_vault.cutting_extra_chance", stack.getCount(), stack.getHoverName(), Math.round(extra.getChance() * 100))
                    : Component.translatable("simulatedhoses.gui.port_a_vault.cutting_extra", stack.getCount(), stack.getHoverName())).withStyle(ChatFormatting.GRAY));
        }
        return lines;
    }
    //#endregion

    private static Component onOff(final boolean on) {
        return Component.translatable("simulatedhoses.gui.port_a_vault." + (on ? "value_on" : "value_off"))
                .withStyle(on ? ChatFormatting.GREEN : ChatFormatting.RED);
    }

    private static Component clickHint(final String hint) {
        return Component.translatable("simulatedhoses.gui.port_a_vault." + hint).withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC);
    }
    //#endregion

    //#region // --- UPGRADES --- //
    private void renderUpgrades(final GuiGraphics graphics, final int x, final int y, final int mouseX, final int mouseY) {
        for (int i = 0; i < VaultUpgrades.SLOTS; i++) {
            if (this.menu.isUpgradeOn(i)) {
                graphics.blit(TEXTURE, x + LIGHT_X[i], y + LIGHT_Y, LIGHT_U, this.menu.upgrade(i).isEmpty() ? LIGHT_EMPTY_V : LIGHT_V,
                        LIGHT_WIDTH, LIGHT_HEIGHT, 256, 256);
            }
        }
        int shown = 0;
        for (int i = 0; i < VaultUpgrades.SLOTS; i++) {
            if (this.menu.showsTab(i)) {
                final int tabY = y + this.tabY(shown++);
                final boolean hover = mouseX >= x + TAB_X && mouseX < x + TAB_X + TAB_WIDTH && mouseY >= tabY && mouseY < tabY + TAB_HEIGHT;
                graphics.blit(TEXTURE, x + TAB_X, tabY, TAB_U, hover ? TAB_HOVER_V : TAB_V, TAB_WIDTH, TAB_HEIGHT, 256, 256);
            }
        }
    }

    private void renderLatches(final GuiGraphics graphics) {
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, 320.0F);
        for (int i = 0; i < VaultUpgrades.SLOTS; i++) {
            graphics.blit(TEXTURE, this.leftPos + LATCH_X[i], this.topPos + LATCH_Y, LATCH_ON_U, this.menu.isUpgradeOn(i) ? LATCH_ON_V : LATCH_OFF_V,
                    LATCH_WIDTH, LATCH_HEIGHT, 256, 256);
        }
        graphics.pose().popPose();
    }

    private int latchAt(final double mouseX, final double mouseY) {
        for (int i = 0; i < VaultUpgrades.SLOTS; i++) {
            final int lx = this.leftPos + LATCH_X[i];
            final int ly = this.topPos + LATCH_Y;
            if (mouseX >= lx - 1 && mouseX < lx + LATCH_WIDTH + 1 && mouseY >= ly - 1 && mouseY < ly + LATCH_HEIGHT + 1) {
                return i;
            }
        }
        return -1;
    }

    private int tabY(final int index) {
        return TAB_TOP + TAB_GAP + index * (TAB_HEIGHT + TAB_GAP);
    }

    private int tabAt(final double mouseX, final double mouseY) {
        int shown = 0;
        for (int i = 0; i < VaultUpgrades.SLOTS; i++) {
            if (!this.menu.showsTab(i)) {
                continue;
            }
            final int tx = this.leftPos + TAB_X;
            final int ty = this.topPos + this.tabY(shown++);
            if (mouseX >= tx && mouseX < tx + TAB_WIDTH && mouseY >= ty && mouseY < ty + TAB_HEIGHT) {
                return i;
            }
        }
        return -1;
    }
    //#endregion

    private void renderGauge(final GuiGraphics graphics, final int x, final int y) {
        final int left = x + PANEL_X;
        graphics.pose().pushPose();
        graphics.pose().translate(left + BOX_CENTER_X - 8 * BOX_ITEM_SCALE, y + BOX_CENTER_Y - 8 * BOX_ITEM_SCALE, 0.0F);
        graphics.pose().scale(BOX_ITEM_SCALE, BOX_ITEM_SCALE, BOX_ITEM_SCALE);
        graphics.renderItem(this.menu.appearance(), 0, 0);
        graphics.pose().popPose();
        final int capacity = Math.max(1, this.menu.capacity());
        final int used = this.usedCapacity();
        final int fill = Math.min(BAR_WIDTH, BAR_WIDTH * used / capacity);
        final float percent = 100.0F * used / capacity;
        final float toYellow = fade(percent, BAR_YELLOW_PERCENT);
        final float toRed = fade(percent, BAR_RED_PERCENT);
        final int base = toRed >= 1.0F ? 2 : toYellow >= 1.0F ? 1 : 0;
        graphics.blit(TEXTURE, left + BAR_X, y + BAR_Y, BAR_U, BAR_V[base], fill, BAR_HEIGHT, 256, 256);
        final float over = base == 0 ? toYellow : base == 1 ? toRed : 0.0F;
        if (over > 0.0F) {
            RenderSystem.enableBlend();
            graphics.setColor(1.0F, 1.0F, 1.0F, over);
            graphics.blit(TEXTURE, left + BAR_X, y + BAR_Y, BAR_U, BAR_V[base + 1], fill, BAR_HEIGHT, 256, 256);
            graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
            RenderSystem.disableBlend();
        }
    }

    private static float fade(final float percent, final int threshold) {
        return Mth.clamp((percent - threshold + BAR_FADE_PERCENT / 2.0F) / BAR_FADE_PERCENT, 0.0F, 1.0F);
    }

    private int usedCapacity() {
        int used = 0;
        for (final VaultContents.Entry entry : this.menu.contents().entries()) {
            used += entry.count() * weight(entry.item());
        }
        return used;
    }

    private boolean overGauge(final double mouseX, final double mouseY) {
        final int left = this.leftPos + PANEL_X + GAUGE_HOVER_X;
        final int top = this.topPos + FOOTER_Y + GAUGE_HOVER_Y;
        return mouseX >= left && mouseX < left + GAUGE_HOVER_WIDTH && mouseY >= top && mouseY < top + GAUGE_HOVER_HEIGHT;
    }

    private static int weight(final ItemStack stack) {
        final int max = stack.getMaxStackSize();
        return max <= 1 ? 8 : Math.max(1, (64 + max - 1) / max);
    }

    @Override
    protected void renderForeground(final GuiGraphics graphics, final int mouseX, final int mouseY, final float partialTicks) {
        this.renderLatches(graphics);
        final int latch = this.latchAt(mouseX, mouseY);
        if (latch >= 0) {
            final List<Component> lines = new ArrayList<>();
            final ItemStack upgrade = this.menu.upgrade(latch);
            if (!upgrade.isEmpty()) {
                lines.add(upgrade.getHoverName());
            }
            lines.add(Component.translatable("simulatedhoses.gui.port_a_vault.upgrade_state", onOff(this.menu.isUpgradeOn(latch))).withStyle(HEADER_STYLE));
            lines.add(Component.translatable("simulatedhoses.gui.port_a_vault.click_to_toggle").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
            graphics.renderComponentTooltip(this.font, lines, mouseX, mouseY);
            return;
        }
        super.renderForeground(graphics, mouseX, mouseY, partialTicks);
        if (this.overSyncButton(mouseX, mouseY)) {
            final String key = "simulatedhoses.gui.port_a_vault.jei_sync." + RecipeViewerSearch.mode().getSerializedName();
            graphics.renderComponentTooltip(this.font, List.of(
                    Component.translatable(key),
                    Component.translatable(key + ".description").withStyle(ChatFormatting.GRAY),
                    CreateLang.translate("gui.stock_keeper.click_to_cycle").style(ChatFormatting.DARK_GRAY).style(ChatFormatting.ITALIC).component()
            ), mouseX, mouseY);
            return;
        }
        if (this.overLockButton(mouseX, mouseY)) {
            final List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable(this.menu.isLocked() ? "simulatedhoses.gui.port_a_vault.locked" : "simulatedhoses.gui.port_a_vault.open"));
            for (final String line : Component.translatable("simulatedhoses.gui.port_a_vault.locked_tip").getString().split("\\n")) {
                lines.add(Component.literal(line).withStyle(ChatFormatting.GRAY));
            }
            lines.add(Component.translatable("simulatedhoses.gui.port_a_vault.click_to_toggle").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
            graphics.renderComponentTooltip(this.font, lines, mouseX, mouseY);
            return;
        }
        final SideTab sideTab = this.leftTabAt(mouseX, mouseY);
        if (sideTab != null) {
            graphics.renderComponentTooltip(this.font, List.of(Component.translatable(sideTab == SideTab.SETTINGS
                    ? "simulatedhoses.gui.port_a_vault.settings" : "simulatedhoses.gui.port_a_vault.categories")), mouseX, mouseY);
            return;
        }
        if (this.renderCategoryTooltip(graphics, mouseX, mouseY)) {
            return;
        }
        final VaultSettings.Entry setting = this.settingAt(mouseX, mouseY);
        if (setting != null) {
            final String key = "simulatedhoses.gui.port_a_vault.setting_" + setting.key();
            final List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable(key).withStyle(HEADER_STYLE));
            for (final String line : Component.translatable(key + "_tip").getString().split("\\n")) {
                lines.add(Component.literal(line).withStyle(ChatFormatting.GRAY));
            }
            final String hint = !this.menu.isAdmin() ? "owner_only" : setting.isToggle() ? "click_to_toggle" : "click_to_cycle";
            lines.add(Component.translatable("simulatedhoses.gui.port_a_vault." + hint).withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
            graphics.renderComponentTooltip(this.font, lines, mouseX, mouseY);
            return;
        }
        final int cut = this.cutRecipeAt(mouseX, mouseY);
        if (cut >= 0) {
            graphics.renderComponentTooltip(this.font, this.cutTooltip(this.cuttingOptions().get(cut)), mouseX, mouseY);
            return;
        }
        final int footerButton = this.footerButtonAt(mouseX, mouseY);
        if (footerButton != Integer.MIN_VALUE) {
            final List<Component> lines = this.footerTooltip(footerButton);
            graphics.renderComponentTooltip(this.font, lines, mouseX, mouseY);
            return;
        }
        final int tab = this.tabAt(mouseX, mouseY);
        if (tab >= 0) {
            graphics.renderTooltip(this.font, upgradeTabName(this.menu.upgrade(tab)), mouseX, mouseY);
            return;
        }
        if (this.overGauge(mouseX, mouseY)) {
            graphics.renderComponentTooltip(this.font, List.of(
                    Component.translatable("simulatedhoses.gui.port_a_vault.remaining_capacity")
                            .withStyle(HEADER_STYLE),
                    Component.translatable("simulatedhoses.gui.port_a_vault.capacity_amount", this.usedCapacity(), this.menu.capacity())
                            .withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
            return;
        }
        final VaultContents.Entry entry = this.menu.getCarried().isEmpty() ? this.entryAt(this.lines(), mouseX, mouseY) : null;
        if (entry == null) {
            return;
        }
        graphics.renderTooltip(this.font, getTooltipFromItem(this.minecraft, entry.item()), entry.item().getTooltipImage(), mouseX, mouseY);
    }
    //#endregion

    private boolean renderCategoryTooltip(final GuiGraphics graphics, final int mouseX, final int mouseY) {
        if (this.menu.isEditingCategory()) {
            if (this.hoveredSlot != null && this.hoveredSlot.index == PortAVaultMenu.CATEGORY_SLOT && !this.hoveredSlot.hasItem()) {
                graphics.renderComponentTooltip(this.font, List.of(
                        CreateLang.translate("gui.stock_ticker.category_filter").component().withStyle(HEADER_STYLE),
                        CreateLang.translate("gui.stock_ticker.category_filter_tip").style(ChatFormatting.GRAY).component(),
                        CreateLang.translate("gui.stock_ticker.category_filter_tip_1").style(ChatFormatting.GRAY).component()), mouseX, mouseY);
                return true;
            }
            if (this.overCategoryConfirm(mouseX, mouseY)) {
                graphics.renderComponentTooltip(this.font, List.of(CreateLang.translate("action.confirm").component()), mouseX, mouseY);
                return true;
            }
            if (this.categoryName != null && this.categoryName.isHovered() && !this.categoryName.isFocused()) {
                graphics.renderComponentTooltip(this.font, List.of(CreateLang.translate("gui.stock_ticker.category_name").component().withStyle(HEADER_STYLE),
                        CreateLang.translate("gui.schedule.lmb_edit").style(ChatFormatting.DARK_GRAY).style(ChatFormatting.ITALIC).component()), mouseX, mouseY);
                return true;
            }
            return false;
        }
        final RowHit hit = this.categoryRowAt(mouseX, mouseY);
        if (hit == null) {
            return false;
        }
        final List<Component> lines = new ArrayList<>();
        switch (hit.part()) {
            case NAME -> {
                lines.add(this.categoryName(hit.index()).copy().withStyle(HEADER_STYLE));
                lines.add(this.menu.isAdmin() ? CreateLang.translate("gui.schedule.lmb_edit").style(ChatFormatting.DARK_GRAY).style(ChatFormatting.ITALIC).component()
                        : Component.translatable("simulatedhoses.gui.port_a_vault.owner_only").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
            }
            case UP -> {
                lines.add(CreateLang.translate("gui.schedule.move_up").component());
                lines.add(CreateLang.translate("gui.stock_ticker.shift_moves_top").style(ChatFormatting.DARK_GRAY).style(ChatFormatting.ITALIC).component());
            }
            case DOWN -> {
                lines.add(CreateLang.translate("gui.schedule.move_down").component());
                lines.add(CreateLang.translate("gui.stock_ticker.shift_moves_bottom").style(ChatFormatting.DARK_GRAY).style(ChatFormatting.ITALIC).component());
            }
            case DELETE -> lines.add(CreateLang.translate("gui.stock_ticker.delete_category").component());
            case NEW -> lines.add(CreateLang.translate("gui.stock_ticker.new_category").component());
        }
        graphics.renderComponentTooltip(this.font, lines, mouseX, mouseY);
        return true;
    }

    //#region // --- INPUT --- //
    @Override
    public boolean keyPressed(final int keyCode, final int scanCode, final int modifiers) {
        if (this.menu.isEditingCategory() && (keyCode == GLFW.GLFW_KEY_ESCAPE
                || this.getFocused() == this.categoryName && (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER))) {
            this.stopEditingCategory();
            return true;
        }
        if (!(this.getFocused() instanceof EditBox) && PortAVaultKeys.OPEN.matches(keyCode, scanCode)) {
            this.onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(final double mouseX, final double mouseY, final int button) {
        final SideTab sideTab = button == 0 ? this.leftTabAt(mouseX, mouseY) : null;
        if (sideTab != null) {
            this.toggleTab(sideTab);
            return true;
        }
        final int upgradeTab = button == 0 ? this.tabAt(mouseX, mouseY) : -1;
        if (upgradeTab >= 0 && this.menu.upgrade(upgradeTab).getItem() instanceof VaultCraftingUpgradeItem) {
            this.toggleTab(SideTab.CRAFTING);
            return true;
        }
        if (upgradeTab >= 0 && this.menu.upgrade(upgradeTab).getItem() instanceof VaultCuttingUpgradeItem) {
            this.toggleTab(SideTab.CUTTING);
            return true;
        }
        final int cut = button == 0 ? this.cutRecipeAt(mouseX, mouseY) : -1;
        if (cut >= 0 && this.minecraft.gameMode != null) {
            this.pressedCut = cut;
            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_STONECUTTER_SELECT_RECIPE, 1.0F));
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, PortAVaultMenu.CUTTING_RECIPE_BUTTON + cut);
            return true;
        }
        if (button == 0 && this.overCutScroll(mouseX, mouseY) && this.maxCutScroll() > 0) {
            this.draggingCutScroll = true;
            if (this.minecraft.isWindowActive()) {
                GLFW.glfwSetInputMode(this.minecraft.getWindow().getWindow(), GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_HIDDEN);
            }
            this.dragCutScroll(mouseY);
            return true;
        }
        final int craftingButton = button == 0 ? this.footerButtonAt(mouseX, mouseY) : Integer.MIN_VALUE;
        if (craftingButton != Integer.MIN_VALUE) {
            this.pressedCraftingButton = craftingButton;
            final SideTab panel = this.footerPanel() == null ? SideTab.CRAFTING : this.footerPanel();
            switch (craftingButton) {
                case CRAFTING_SETTINGS_TOGGLE -> this.playToggleSound(!craftingSettingsOpen);
                case PortAVaultMenu.CRAFTING_TARGET_BUTTON, PortAVaultMenu.CUTTING_TARGET_BUTTON -> this.playToggleSound(!this.shiftsToVault(panel));
                case PortAVaultMenu.CRAFTING_REFILL_BUTTON, PortAVaultMenu.CUTTING_REFILL_BUTTON ->
                        this.playToggleSound(!this.footerToggled(panel, craftingButton));
                default -> this.playUiSound(SoundEvents.UI_BUTTON_CLICK.value(), 1, 1);
            }
            if (craftingButton == CRAFTING_SETTINGS_TOGGLE) {
                craftingSettingsOpen = !craftingSettingsOpen;
            } else if (isClearButton(craftingButton) && !this.clearArmed) {
                this.clearArmed = true;
            } else if (this.minecraft.gameMode != null) {
                this.clearArmed = false;
                this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, craftingButton);
            }
            return true;
        }
        if (button == 0 && this.overCategoryConfirm(mouseX, mouseY)) {
            this.stopEditingCategory();
            return true;
        }
        final RowHit row = button == 0 ? this.categoryRowAt(mouseX, mouseY) : null;
        if (row != null) {
            if (this.menu.isAdmin()) {
                switch (row.part()) {
                    case NAME -> this.startEditingCategory(row.index());
                    case NEW -> this.startEditingCategory(PortAVaultMenu.NEW_CATEGORY);
                    case UP -> this.sendCategory(PortAVaultMenu.CategoryAction.MOVE_UP, row.index(), hasShiftDown(), "");
                    case DOWN -> this.sendCategory(PortAVaultMenu.CategoryAction.MOVE_DOWN, row.index(), hasShiftDown(), "");
                    case DELETE -> this.sendCategory(PortAVaultMenu.CategoryAction.DELETE, row.index(), false, "");
                }
                if (row.part() != RowPart.NAME && row.part() != RowPart.NEW) {
                    this.playUiSound(SoundEvents.UI_BUTTON_CLICK.value(), 1, 1);
                }
            }
            return true;
        }
        if (this.categoryName != null && this.categoryName.isMouseOver(mouseX, mouseY) && !this.categoryName.isFocused()) {
            this.setFocused(this.categoryName);
            this.categoryName.setFocused(true);
            this.categoryName.moveCursorToEnd(false);
            this.categoryName.setHighlightPos(0);
            return true;
        }
        final VaultSettings.Entry setting = button <= 1 ? this.settingAt(mouseX, mouseY) : null;
        if (setting != null) {
            if (this.menu.isAdmin() && this.minecraft.gameMode != null) {
                final boolean erase = setting.isToggle() && this.menu.settings().checked(setting);
                this.playUiSound((erase ? AllSoundEvents.CLIPBOARD_ERASE : AllSoundEvents.CLIPBOARD_CHECKMARK).getMainEvent(), 1, 1);
                this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, PortAVaultMenu.settingButton(setting, button == 1));
            }
            return true;
        }
        final int latch = this.latchAt(mouseX, mouseY);
        if (button == 0 && latch >= 0 && this.minecraft.gameMode != null) {
            this.playToggleSound(!this.menu.isUpgradeOn(latch));
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, latch);
            return true;
        }
        if (button == 0 && this.overSyncButton(mouseX, mouseY)) {
            SearchSyncMode.cycleConfig();
            this.syncViewer(false);
            this.playUiSound(SoundEvents.UI_BUTTON_CLICK.value(), 1, 1);
            return true;
        }
        if (button == 0 && this.overLockButton(mouseX, mouseY)) {
            this.send(ItemStack.EMPTY, PortAVaultMenu.Action.TOGGLE_LOCK);
            this.playUiSound(SoundEvents.UI_BUTTON_CLICK.value(), 1, 1);
            return true;
        }
        if (button == 1 && this.search.isMouseOver(mouseX, mouseY)) {
            this.search.setValue("");
            this.search.setFocused(true);
            this.setFocused(this.search);
            return true;
        }
        if (button == 0 && this.overScrollBar(mouseX, mouseY)) {
            this.draggingBar = true;
            if (this.minecraft.isWindowActive()) {
                GLFW.glfwSetInputMode(this.minecraft.getWindow().getWindow(), GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_HIDDEN);
            }
            return true;
        }
        if (this.overGrid(mouseX, mouseY) && (button == 0 || button == 1)) {
            final List<Line> lines = this.lines();
            final ItemStack carried = this.menu.getCarried();
            final Line line = this.lineAt(lines, mouseY);
            final VaultContents.Entry entry = this.entryAt(lines, mouseX, mouseY);
            if (!carried.isEmpty()) {
                this.send(ItemStack.EMPTY, button == 0 ? PortAVaultMenu.Action.INSERT_ALL : PortAVaultMenu.Action.INSERT_ONE);
                this.playUiSound(SoundEvents.WOOL_STEP, 0.75F, 1.8F);
                this.playUiSound(SoundEvents.BAMBOO_WOOD_STEP, 0.75F, 1.8F);
            } else if (line != null && line.isHeader() && button == 0) {
                final boolean showing = this.hiddenCategories.remove(line.category());
                if (!showing) {
                    this.hiddenCategories.add(line.category());
                }
                this.scroll.chase(Mth.clamp(this.scroll.getChaseTarget(), 0, this.maxScroll(this.lines())), 0.5, Chaser.EXP);
                this.playUiSound(SoundEvents.ITEM_FRAME_ROTATE_ITEM, 1, showing ? 0.675F : 1.5F);
            } else if (entry != null) {
                this.send(entry.item(), hasShiftDown() ? PortAVaultMenu.Action.TAKE_TO_INVENTORY
                        : button == 0 ? PortAVaultMenu.Action.TAKE : PortAVaultMenu.Action.TAKE_HALF);
                this.playUiSound(SoundEvents.WOOL_STEP, 0.75F, 1.2F);
                this.playUiSound(SoundEvents.BAMBOO_WOOD_STEP, 0.75F, 0.8F);
            }
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private void send(final ItemStack item, final PortAVaultMenu.Action action) {
        PacketDistributor.sendToServer(new PortAVaultPackets.Click(this.menu.containerId, item, action.ordinal()));
    }

    @Override
    public boolean mouseScrolled(final double mouseX, final double mouseY, final double scrollX, final double scrollY) {
        if (this.overCutList(mouseX, mouseY)) {
            final int direction = (int) (Math.ceil(Math.abs(scrollY)) * -Math.signum(scrollY));
            this.cutScroll.chase(Mth.clamp(Math.round(this.cutScroll.getChaseTarget() + direction), 0, this.maxCutScroll()), 0.5, Chaser.EXP);
            return true;
        }
        if (this.categoryRowAt(mouseX, mouseY) != null || this.categoriesShown() && !this.menu.isEditingCategory()
                && this.panelArea(SideTab.CATEGORIES).contains((int) mouseX, (int) mouseY)) {
            final int target = Mth.clamp(Math.round(this.categoryScroll.getChaseTarget() - (float) Math.signum(scrollY)), 0, this.maxCategoryScroll());
            this.categoryScroll.chase(target, 0.5, Chaser.EXP);
            return true;
        }
        final int maxScroll = this.maxScroll(this.lines());
        if (this.overGrid(mouseX, mouseY) && this.menu.getCarried().isEmpty() && (hasShiftDown() || maxScroll == 0)) {
            final VaultContents.Entry entry = this.entryAt(this.lines(), mouseX, mouseY);
            if (entry != null) {
                final boolean out = scrollY > 0;
                final boolean ten = hasControlDown();
                for (int i = 0; i < Mth.ceil(Math.abs(scrollY)); i++) {
                    this.send(entry.item(), out ? (ten ? PortAVaultMenu.Action.SCROLL_OUT_TEN : PortAVaultMenu.Action.SCROLL_OUT_ONE)
                            : ten ? PortAVaultMenu.Action.SCROLL_IN_TEN : PortAVaultMenu.Action.SCROLL_IN_ONE);
                }
                final Inventory inventory = this.minecraft.player.getInventory();
                final int held = inventory.countItem(entry.item().getItem());
                if (out ? inventory.getSlotWithRemainingSpace(entry.item()) >= 0 || inventory.getFreeSlot() >= 0 : held > 0) {
                    if (out && held == 0) {
                        this.playUiSound(SoundEvents.WOOL_STEP, 0.75F, 1.2F);
                        this.playUiSound(SoundEvents.BAMBOO_WOOD_STEP, 0.75F, 0.8F);
                    } else if (!out && held <= (ten ? 10 : 1) * Mth.ceil(Math.abs(scrollY))) {
                        this.playUiSound(SoundEvents.WOOL_STEP, 0.75F, 1.8F);
                        this.playUiSound(SoundEvents.BAMBOO_WOOD_STEP, 0.75F, 1.8F);
                    } else {
                        this.playUiSound(AllSoundEvents.SCROLL_VALUE.getMainEvent(), 0.25F, 1.2F);
                    }
                }
                return true;
            }
        }
        if (this.overGrid(mouseX, mouseY) && maxScroll > 0) {
            final int direction = (int) (Math.ceil(Math.abs(scrollY)) * -Math.signum(scrollY));
            this.scroll.chase(Mth.clamp(Math.round(this.scroll.getChaseTarget() + direction), 0, maxScroll), 0.5, Chaser.EXP);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    //#region // --- SCROLL BAR DRAGGING --- //
    private boolean overScrollBar(final double mouseX, final double mouseY) {
        final int barX = this.leftPos + ITEMS_X + COLS * CELL - 1;
        return this.maxScroll(this.lines()) > 0 && mouseX > barX && mouseX <= barX + 8
                && mouseY > this.topPos + 15 && mouseY < this.topPos + 15 + PortAVaultMenu.VISIBLE_ROWS * CELL + 24;
    }

    @Override
    public boolean mouseDragged(final double mouseX, final double mouseY, final int button, final double dragX, final double dragY) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && this.draggingCutScroll) {
            this.dragCutScroll(mouseY);
            return true;
        }
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT || !this.draggingBar) {
            return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        }
        final int maxScroll = this.maxScroll(this.lines());
        final int windowH = PortAVaultMenu.VISIBLE_ROWS * CELL + 24;
        final int totalH = maxScroll * CELL + windowH;
        final int barSize = Math.max(5, Mth.floor((float) windowH / totalH * (windowH - 2)));
        if (barSize >= windowH - 2) {
            return true;
        }
        final double target = (mouseY - this.topPos - 15 - barSize / 2.0) * totalH / (windowH - 2) / CELL;
        this.scroll.chase(Mth.clamp(target, 0, maxScroll), 0.8, Chaser.EXP);
        if (this.minecraft.isWindowActive()) {
            final Window window = this.minecraft.getWindow();
            final double scaleX = window.getGuiScaledWidth() / (double) window.getScreenWidth();
            final double scaleY = window.getGuiScaledHeight() / (double) window.getScreenHeight();
            final int minY = this.topPos + 15 + barSize / 2;
            final int maxY = this.topPos + 15 + windowH - barSize / 2;
            GLFW.glfwSetCursorPos(window.getWindow(), (this.leftPos + ITEMS_X + COLS * CELL + 2) / scaleX, Mth.clamp(mouseY, minY, maxY) / scaleY);
        }
        return true;
    }

    @Override
    public boolean mouseReleased(final double mouseX, final double mouseY, final int button) {
        this.pressedCraftingButton = Integer.MIN_VALUE;
        this.pressedCut = -1;
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && this.draggingCutScroll) {
            this.draggingCutScroll = false;
            if (this.minecraft.isWindowActive()) {
                GLFW.glfwSetInputMode(this.minecraft.getWindow().getWindow(), GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_NORMAL);
            }
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && this.draggingBar) {
            this.draggingBar = false;
            if (this.minecraft.isWindowActive()) {
                GLFW.glfwSetInputMode(this.minecraft.getWindow().getWindow(), GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_NORMAL);
            }
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }
    //#endregion
    //#endregion
}
