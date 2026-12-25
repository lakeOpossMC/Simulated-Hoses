package edn.lakeopossmc.simulatedhoses.port_a_vault.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.simibubi.create.foundation.gui.AllGuiTextures;
import com.simibubi.create.content.logistics.filter.FilterItem;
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
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultCompactingData;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultCompactingUpgradeItem;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultProcessing;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultProcessingData;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultProcessingUpgradeItem;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultSmithingUpgradeItem;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.inventory.Slot;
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
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import net.minecraft.client.gui.screens.inventory.CyclingSlotBackground;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.SmithingTemplateItem;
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
        SETTINGS, CATEGORIES, CRAFTING, CUTTING, COMPACTING, PROCESSING, SMITHING
    }

    private static final SideTab[] LEFT_TABS = {SideTab.SETTINGS, SideTab.CATEGORIES};
    private final LerpedFloat craftingSlide = LerpedFloat.linear().startWithValue(0);
    private final LerpedFloat cuttingSlide = LerpedFloat.linear().startWithValue(0);
    private final LerpedFloat compactingSlide = LerpedFloat.linear().startWithValue(0);
    private final LerpedFloat processingSlide = LerpedFloat.linear().startWithValue(0);
    private final LerpedFloat smithingSlide = LerpedFloat.linear().startWithValue(0);
    private final LerpedFloat filterScroll = LerpedFloat.linear().startWithValue(0);
    private boolean draggingFilterScroll;
    private float pressStart = -PRESS_CYCLE;
    private float shaftAngle;
    private float lastPressPhase;
    private int seenCompactions = -1;
    private boolean strokeQueued;
    private int seenCuts = -1;
    @Nullable
    private VaultProcessingData seenProcessing;
    private long processingSeenAt;
    private ItemStack stationFor = ItemStack.EMPTY;
    private Block station = Blocks.FURNACE;
    private boolean addingFilter;
    private int editingFilter = -1;
    private boolean feedingPage;
    private boolean anvilPage = true;
    private EditBox anvilName;
    private ItemStack anvilNameFor = ItemStack.EMPTY;
    private String sentAnvilName = "";
    private static final ResourceLocation SMITHING_TEXTURE = SimulatedHosesMod.asResource("textures/gui/port_a_vault/port_a_vault_smithing.png");
    private static final int SMITHING_TABLE_V = 133;
    private static final int SMITHING_TRASH_V = 112;
    private static final int SMITHING_PAGE_U = 58;
    private static final int SMITHING_PAGE_V = 112;
    private static final int SMITHING_PAGE_HOVER_V = 120;
    private static final int ANVIL_PAGE_X = 118;
    private static final int SMITHING_PAGE_X = 70;
    private static final int SMITHING_PAGE_Y = 71;
    private static final int ANVIL_ARROW_X = 77;
    private static final int ANVIL_ARROW_Y = 54;
    private static final int ANVIL_ARROW_WIDTH = 13;
    private static final int ANVIL_ARROW_HEIGHT = 11;
    private static final int SMITHING_ARROW_X = 32;
    private static final int SMITHING_ARROW_Y = 58;
    private static final int SMITHING_ARROW_WIDTH = 13;
    private static final int SMITHING_ARROW_HEIGHT = 11;
    private static final int TAG_TEXT_COLOR = 0x714A40;
    private static final int ANVIL_NAME_X = 28;
    private static final int ANVIL_NAME_Y = 27;
    private static final int ANVIL_NAME_WIDTH = 83;
    private static final int ANVIL_COST_X = 18;
    private static final int ANVIL_COST_Y = 70;
    private static final int ANVIL_COST_WIDTH = 90;
    private static final float ANVIL_COST_SCALE = 0.75F;
    private static final List<ResourceLocation> EMPTY_TEMPLATE_ICONS = List.of(
            ResourceLocation.withDefaultNamespace("item/empty_slot_smithing_template_armor_trim"),
            ResourceLocation.withDefaultNamespace("item/empty_slot_smithing_template_netherite_upgrade"));
    private static final Component MISSING_TEMPLATE_TOOLTIP = Component.translatable("container.upgrade.missing_template_tooltip");
    private static final Component SMITHING_ERROR_TOOLTIP = Component.translatable("container.upgrade.error_tooltip");
    private static final int ERROR_U = 71;
    private static final int ERROR_V = 112;
    private static final int ERROR_WIDTH = 9;
    private static final int ERROR_HEIGHT = 10;
    private static final int ANVIL_ERROR_X = 79;
    private static final int ANVIL_ERROR_Y = 54;
    private static final int SMITHING_ERROR_X = 34;
    private static final int SMITHING_ERROR_Y = 58;
    private static final int SMITHING_TOOLTIP_WIDTH = 115;
    private static final Quaternionf ARMOR_STAND_ANGLE = new Quaternionf().rotationXYZ(0.43633232F, 0.0F, (float) Math.PI);
    private static final float ARMOR_STAND_X = 106.5F;
    private static final float ARMOR_STAND_Y = 73.0F;
    private static final float ARMOR_STAND_SCALE = 25.0F;
    private final CyclingSlotBackground templateIcon = new CyclingSlotBackground(PortAVaultMenu.SMITHING_TEMPLATE_SLOT);
    private final CyclingSlotBackground baseIcon = new CyclingSlotBackground(PortAVaultMenu.SMITHING_BASE_SLOT);
    private final CyclingSlotBackground additionIcon = new CyclingSlotBackground(PortAVaultMenu.SMITHING_ADDITION_SLOT);
    @Nullable
    private ArmorStand armorStand;
    private ItemStack armorStandFor = ItemStack.EMPTY;
    private static final int ANVIL_COST_COLOR = 0x80FF20;
    private static final int ANVIL_EXPENSIVE_COLOR = 0xFF6060;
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
    private static final float STATION_TURN = 112.5F;
    private static final int CRAFTING_BUTTON_Y = 85;
    private static final int CRAFTING_SETTINGS_X = 8;
    private static final int CRAFTING_SETTINGS_TOGGLE = -10;
    private static final int[] CRAFTING_BUTTON_X = {69, 87, 105};
    private static final int[] CRAFTING_BUTTONS = {PortAVaultMenu.CRAFTING_CLEAR_BUTTON, PortAVaultMenu.CRAFTING_TARGET_BUTTON,
            PortAVaultMenu.CRAFTING_REFILL_BUTTON};
    private static final int[] SMITHING_BUTTONS = {PortAVaultMenu.SMITHING_CLEAR_BUTTON};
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
    private static final ResourceLocation COMPACTING_TEXTURE = SimulatedHosesMod.asResource("textures/gui/port_a_vault/port_a_vault_compacting.png");
    private static final Icon TWO_ONLY_ICON = new Icon(COMPACTING_TEXTURE, 19, 163, 10, 10, 4, 4);
    private static final Icon REVERSIBLE_ICON = new Icon(COMPACTING_TEXTURE, 35, 165, 11, 9, 4, 6);
    private static final Icon NOW_ICON = new Icon(COMPACTING_TEXTURE, 52, 162, 8, 12, 5, 3);
    private static final Icon INSERT_ICON = new Icon(COMPACTING_TEXTURE, 67, 162, 9, 12, 4, 3);
    private static final Icon PERIODIC_ICON = new Icon(COMPACTING_TEXTURE, 84, 162, 11, 12, 5, 3);
    private static final Icon AUTO_OFF_ICON = new Icon(COMPACTING_TEXTURE, 100, 162, 10, 12, 5, 3);
    private static final int[] COMPACTING_BUTTONS = {PortAVaultMenu.COMPACTING_CLEAR_BUTTON, PortAVaultMenu.COMPACTING_TWO_BUTTON,
            PortAVaultMenu.COMPACTING_REVERSIBLE_BUTTON, PortAVaultMenu.COMPACTING_AUTO_BUTTON};
    private static final int[] COMPACTING_BUTTON_X = {51, 69, 87, 105};
    private static final ResourceLocation PROCESSING_TEXTURE = SimulatedHosesMod.asResource("textures/gui/port_a_vault/port_a_vault_processing.png");
    private static final Icon PROCESSING_INSERT_ICON = new Icon(PROCESSING_TEXTURE, 50, 162, 11, 12, 4, 3);
    private static final Icon PROCESSING_PERIODIC_ICON = new Icon(PROCESSING_TEXTURE, 66, 162, 13, 12, 3, 3);
    private static final Icon PROCESSING_OFF_ICON = new Icon(PROCESSING_TEXTURE, 82, 162, 13, 12, 3, 3);
    private static final Icon FUEL_ICON = new Icon(PROCESSING_TEXTURE, 99, 163, 10, 10, 4, 4);
    private static final int[] PROCESSING_BUTTONS = {PortAVaultMenu.PROCESSING_CLEAR_BUTTON, PortAVaultMenu.PROCESSING_AUTO_BUTTON, PortAVaultMenu.PROCESSING_FUEL_BUTTON};
    private static final int FLAME_X = 79;
    private static final int FLAME_Y = 41;
    private static final int FLAME_SIZE = 12;
    private static final int FLAME_U = 18;
    private static final int FLAME_V = 162;
    private static final int ARROW_X = 94;
    private static final int ARROW_Y = 42;
    private static final int ARROW_WIDTH = 10;
    private static final int ARROW_HEIGHT = 10;
    private static final int ARROW_U = 35;
    private static final int ARROW_V = 163;
    private static final int COMPACT_NOW_X = 93;
    private static final int COMPACT_NOW_Y = 55;
    private static final float PRESS_X = 101.8F - 0.6533F * MODEL_SCALE;
    private static final float PRESS_Y = 32.8F - 0.3855F * MODEL_SCALE;
    private static final int PRESS_SCALE = MODEL_SCALE;
    private static final int PRESS_CYCLE = 30;
    private static final float PRESS_LANDS = 10;
    private static final float PRESS_VOLUME = 0.2F;
    private static final float PRESS_PITCH = 0.78F;
    private static final int MUTE_X = 75;
    private static final int MUTE_Y = 17;
    private static final int MUTE_SIZE = 9;
    private static final int MUTE_V = 212;
    private static final int SAW_MUTE_X = 111;
    private static final int SAW_MUTE_Y = 66;
    private static final int FURNACE_MUTE_X = 118;
    private static final int FURNACE_MUTE_Y = 67;
    private static final int FEED_X = 117;
    private static final int FEED_Y = 17;
    private static final int FEED_SIZE = 11;
    private static final int FEED_ON_U = 114;
    private static final int FEED_OFF_U = 125;
    private static final int FEED_V = 162;
    private static final int PAGE_X = 61;
    private static final int PAGE_Y = 71;
    private static final int PAGE_WIDTH = 9;
    private static final int PAGE_HEIGHT = 7;
    private static final int PAGE_U = 127;
    private static final int PAGE_V = 145;
    private static final int PAGE_HOVER_V = 153;
    private static final int FILTER_TAG_X = 6;
    private static final int FILTER_TAG_U = 146;
    private static final int FILTER_TAG_V = 18;
    private static final int FILTER_TAG_WIDTH = 60;
    private static final int FILTER_CHECK_V = 38;
    private static final int FILTER_CHECK_WIDTH = 51;
    private static final int FILTER_NEW_V = 58;
    private static final int FILTER_NEW_WIDTH = 27;
    private static final int FILTER_ICON_X = 14;
    private static final int FILTER_DELETE_X = 36;
    private static final int FILTER_DELETE_WIDTH = 11;
    private static final int FILTER_ARROW_X = 52;
    private static final int FILTER_ARROW_WIDTH = 8;
    private static final int FILTER_ARROW_U = 198;
    private static final int FILTER_UP_V = 19;
    private static final int FILTER_DOWN_V = 28;
    private static final int FILTER_BODY_WIDTH = 51;
    private static final int FILTER_BOX_X = 14;
    private static final int FILTER_BOX_WIDTH = 14;
    private static final int FILTER_CONFIRM_X = 36;
    private static final int FILTER_CONFIRM_WIDTH = 11;
    private static final int FILTER_ROWS_Y = 18;
    private static final int FILTER_ROW_HEIGHT = 18;
    private static final int FILTER_ROW_PITCH = 20;
    private static final int FILTER_ROWS = 3;
    private static final int FILTER_SCROLL_X = 68;
    private static final int FILTER_BOARD_Y = 15;
    private static final int FILTER_BOARD_HEIGHT = 64;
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
        this.anvilName = new EditBox(new NoShadowFontWrapper(this.font), this.leftPos + PortAVaultMenu.CRAFTING_PANEL_LEFT + ANVIL_NAME_X,
                this.topPos + PortAVaultMenu.CRAFTING_PANEL_Y + ANVIL_NAME_Y, ANVIL_NAME_WIDTH, 10, Component.translatable("container.repair"));
        this.anvilName.setBordered(false);
        this.anvilName.setTextColor(TAG_TEXT_COLOR);
        this.anvilName.setTextColorUneditable(TAG_TEXT_COLOR);
        this.anvilName.setMaxLength(net.minecraft.world.inventory.AnvilMenu.MAX_NAME_LENGTH);
        this.anvilName.setValue(this.sentAnvilName);
        this.anvilName.setResponder(this::sendAnvilName);
        this.anvilName.visible = false;
        this.addRenderableWidget(this.anvilName);
        if (this.minecraft.level != null) {
            this.armorStand = new ArmorStand(this.minecraft.level, 0.0, 0.0, 0.0);
            this.armorStand.setNoBasePlate(true);
            this.armorStand.setShowArms(true);
            this.armorStand.yBodyRot = 210.0F;
            this.armorStand.setXRot(25.0F);
            this.armorStand.yHeadRot = this.armorStand.getYRot();
            this.armorStand.yHeadRotO = this.armorStand.getYRot();
            this.armorStandFor = ItemStack.EMPTY;
            this.dressArmorStand(this.menu.getSlot(PortAVaultMenu.SMITHING_RESULT_SLOT).getItem());
        }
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
        this.filterScroll.tickChaser();
        if (Math.abs(this.filterScroll.getValue() - this.filterScroll.getChaseTarget()) < 1 / 16f) {
            this.filterScroll.setValue(this.filterScroll.getChaseTarget());
        }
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
        if (this.openRightTab == SideTab.COMPACTING && !this.menu.compactingOn()) {
            this.compactingSlide.chase(0, 0.4, Chaser.EXP);
            this.openRightTab = null;
        }
        this.menu.setCompactingVisible(this.compactingShown());
        if (this.openRightTab == SideTab.PROCESSING && !this.menu.processingOn()) {
            this.processingSlide.chase(0, 0.4, Chaser.EXP);
            this.openRightTab = null;
        }
        this.menu.setProcessingVisible(this.processingShown());
        if (this.openRightTab == SideTab.SMITHING && !this.menu.smithingOn()) {
            this.smithingSlide.chase(0, 0.4, Chaser.EXP);
            this.openRightTab = null;
        }
        this.menu.setSmithingVisible(this.smithingShown(), this.anvilPage);
        this.tickAnvilName();
        this.tickSmithingTable();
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
        this.renderCompacting(graphics, partialTicks, mouseX, mouseY);
        this.renderProcessing(graphics, partialTicks, mouseX, mouseY);
        this.renderSmithing(graphics, partialTicks, mouseX, mouseY);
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
            case COMPACTING -> this.compactingSlide;
            case PROCESSING -> this.processingSlide;
            case SMITHING -> this.smithingSlide;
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
            this.addingFilter = false;
            this.editingFilter = -1;
            this.filterScroll.startWithValue(0);
            this.feedingPage = false;
            this.anvilPage = true;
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
        if (tab == SideTab.CUTTING || tab == SideTab.PROCESSING || tab == SideTab.SMITHING) {
            return new Rect2i(this.leftPos + PortAVaultMenu.CUTTING_PANEL_LEFT, this.topPos + PortAVaultMenu.CUTTING_PANEL_Y, CUTTING_TEXTURE_WIDTH, CUTTING_HEIGHT);
        }
        if (tab == SideTab.CRAFTING || tab == SideTab.COMPACTING) {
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
        return this.craftingShown() ? SideTab.CRAFTING : this.cuttingShown() ? SideTab.CUTTING : this.compactingShown() ? SideTab.COMPACTING
                : this.processingShown() ? SideTab.PROCESSING : this.smithingShown() ? SideTab.SMITHING : null;
    }

    private int[] footerButtons(final SideTab panel) {
        return panel == SideTab.CUTTING ? CUTTING_BUTTONS : panel == SideTab.COMPACTING ? COMPACTING_BUTTONS
                : panel == SideTab.PROCESSING ? PROCESSING_BUTTONS : panel == SideTab.SMITHING ? SMITHING_BUTTONS : CRAFTING_BUTTONS;
    }

    private static int[] footerButtonX(final SideTab panel) {
        return panel == SideTab.CUTTING || panel == SideTab.PROCESSING || panel == SideTab.SMITHING ? CUTTING_BUTTON_X : panel == SideTab.COMPACTING ? COMPACTING_BUTTON_X
                : CRAFTING_BUTTON_X;
    }

    private static boolean isClearButton(final int button) {
        return button == PortAVaultMenu.CRAFTING_CLEAR_BUTTON || button == PortAVaultMenu.CUTTING_CLEAR_BUTTON || button == PortAVaultMenu.COMPACTING_CLEAR_BUTTON
                || button == PortAVaultMenu.PROCESSING_CLEAR_BUTTON || button == PortAVaultMenu.SMITHING_CLEAR_BUTTON;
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
            case PortAVaultMenu.COMPACTING_TWO_BUTTON -> TWO_ONLY_ICON;
            case PortAVaultMenu.COMPACTING_REVERSIBLE_BUTTON -> REVERSIBLE_ICON;
            case PortAVaultMenu.PROCESSING_AUTO_BUTTON -> switch (this.menu.processingData().automation()) {
                case OFF -> PROCESSING_OFF_ICON;
                case INSERT -> PROCESSING_INSERT_ICON;
                case PERIODIC -> PROCESSING_PERIODIC_ICON;
            };
            case PortAVaultMenu.PROCESSING_FUEL_BUTTON -> FUEL_ICON;
            case PortAVaultMenu.COMPACTING_AUTO_BUTTON -> switch (this.menu.compactingData().auto()) {
                case OFF -> AUTO_OFF_ICON;
                case INSERT -> INSERT_ICON;
                case PERIODIC -> PERIODIC_ICON;
            };
            default -> REFILL_ICON;
        };
    }

    private boolean footerToggled(final SideTab panel, final int button) {
        final VaultCompactingData compacting = this.menu.compactingData();
        return switch (button) {
            case PortAVaultMenu.CRAFTING_REFILL_BUTTON, PortAVaultMenu.CUTTING_REFILL_BUTTON -> this.refills(panel);
            case PortAVaultMenu.COMPACTING_TWO_BUTTON -> compacting.twoByTwoOnly();
            case PortAVaultMenu.COMPACTING_REVERSIBLE_BUTTON -> compacting.onlyReversible();
            case PortAVaultMenu.PROCESSING_FUEL_BUTTON -> this.menu.processingData().refillFuel();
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
        if (panel == SideTab.SMITHING) {
            final ButtonState trash = this.buttonState(PortAVaultMenu.SMITHING_CLEAR_BUTTON, hovered, false);
            graphics.blit(SMITHING_TEXTURE, left + CRAFTING_SETTINGS_X, by, Math.min(trash.ordinal(), ButtonState.PRESSED.ordinal()) * CRAFTING_BUTTON_SIZE,
                    SMITHING_TRASH_V, CRAFTING_BUTTON_SIZE, CRAFTING_BUTTON_SIZE, 256, 256);
            return;
        }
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
            return panel == SideTab.SMITHING ? PortAVaultMenu.SMITHING_CLEAR_BUTTON : CRAFTING_SETTINGS_TOGGLE;
        }
        if (panel == SideTab.SMITHING) {
            return Integer.MIN_VALUE;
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
        final String own = key + (panel == SideTab.CUTTING ? "cutting_" : panel == SideTab.COMPACTING ? "compacting_" : panel == SideTab.PROCESSING ? "processing_"
                : panel == SideTab.SMITHING ? "smithing_" : "crafting_");
        final VaultCompactingData compacting = this.menu.compactingData();
        final List<Component> lines = new ArrayList<>();
        switch (button) {
            case CRAFTING_SETTINGS_TOGGLE -> {
                lines.add(Component.translatable(key + (craftingSettingsOpen ? "crafting_settings_hide" : "crafting_settings_show")).withStyle(HEADER_STYLE));
                lines.add(clickHint("click_to_toggle"));
            }
            case PortAVaultMenu.CRAFTING_CLEAR_BUTTON, PortAVaultMenu.CUTTING_CLEAR_BUTTON, PortAVaultMenu.COMPACTING_CLEAR_BUTTON, PortAVaultMenu.PROCESSING_CLEAR_BUTTON,
                 PortAVaultMenu.SMITHING_CLEAR_BUTTON -> {
                lines.add(Component.translatable(own + "clear").withStyle(HEADER_STYLE));
                final String confirm = panel == SideTab.COMPACTING || panel == SideTab.PROCESSING ? own + "clear_confirm" : key + "crafting_clear_confirm";
                final String tip = this.clearArmed ? confirm : own + "clear_tip";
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
            case PortAVaultMenu.COMPACTING_TWO_BUTTON -> lines.addAll(this.toggleTooltip("compacting_two", compacting.twoByTwoOnly()));
            case PortAVaultMenu.COMPACTING_REVERSIBLE_BUTTON -> lines.addAll(this.toggleTooltip("compacting_reversible", compacting.onlyReversible()));
            case PortAVaultMenu.PROCESSING_AUTO_BUTTON -> {
                final VaultCompactingData.Auto auto = this.menu.processingData().automation();
                lines.add(Component.translatable(key + "processing_auto", Component.translatable(key + (auto == VaultCompactingData.Auto.OFF ? "value_off" : "compacting_auto." + auto.getSerializedName()))
                        .withStyle(auto == VaultCompactingData.Auto.OFF ? ChatFormatting.RED : ChatFormatting.GREEN)).withStyle(HEADER_STYLE));
                for (final String line : Component.translatable(key + "processing_auto." + auto.getSerializedName() + "_tip").getString().split("\\n")) {
                    lines.add(Component.literal(line).withStyle(ChatFormatting.GRAY));
                }
                lines.add(clickHint("click_to_cycle"));
            }
            case PortAVaultMenu.PROCESSING_FUEL_BUTTON -> lines.addAll(this.toggleTooltip("processing_fuel", this.menu.processingData().refillFuel()));
            case PortAVaultMenu.COMPACTING_AUTO_BUTTON -> {
                final VaultCompactingData.Auto auto = compacting.auto();
                lines.add(Component.translatable(key + "compacting_auto", Component.translatable(key + (auto == VaultCompactingData.Auto.OFF ? "value_off" : "compacting_auto." + auto.getSerializedName()))
                        .withStyle(auto == VaultCompactingData.Auto.OFF ? ChatFormatting.RED : ChatFormatting.GREEN)).withStyle(HEADER_STYLE));
                for (final String line : Component.translatable(key + "compacting_auto." + auto.getSerializedName() + "_tip").getString().split("\\n")) {
                    lines.add(Component.literal(line).withStyle(ChatFormatting.GRAY));
                }
                lines.add(clickHint("click_to_cycle"));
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

    private List<Component> toggleTooltip(final String name, @Nullable final Boolean on) {
        final String key = "simulatedhoses.gui.port_a_vault." + name;
        final List<Component> lines = new ArrayList<>();
        lines.add((on == null ? Component.translatable(key) : Component.translatable(key, onOff(on))).withStyle(HEADER_STYLE));
        for (final String line : Component.translatable(key + "_tip").getString().split("\\n")) {
            lines.add(Component.literal(line).withStyle(ChatFormatting.GRAY));
        }
        if (on != null) {
            lines.add(clickHint("click_to_toggle"));
        }
        return lines;
    }

    //#region // --- COMPACTING PANEL --- //
    public boolean showsPress() {
        return this.compactingShown();
    }

    private boolean compactingShown() {
        return this.openRightTab == SideTab.COMPACTING && this.compactingSlide.getValue() > 0.99F && this.menu.compactingOn();
    }

    private void renderCompacting(final GuiGraphics graphics, final float partialTicks, final int mouseX, final int mouseY) {
        if (this.compactingSlide.getValue(partialTicks) <= 0.0F) {
            return;
        }
        final int left = this.rightPanelLeft(this.compactingSlide, partialTicks);
        final int top = this.topPos + PortAVaultMenu.CRAFTING_PANEL_Y;
        graphics.blit(COMPACTING_TEXTURE, left, top, 0, 0, PortAVaultMenu.CRAFTING_WIDTH, CRAFTING_HEIGHT, 256, 256);
        this.renderPanelTitle(graphics, "compacting", left, top);
        this.renderFilterBoard(graphics, PortAVaultMenu.FilterTarget.COMPACTING, COMPACTING_TEXTURE, partialTicks, left, top);
        renderMute(graphics, left + MUTE_X, top + MUTE_Y, PortAVaultUiState.pressMuted(), this.overMute(mouseX, mouseY));
        graphics.enableScissor(Math.max(left, this.leftPos + VAULT_RIGHT_EDGE), top, left + PortAVaultMenu.CRAFTING_WIDTH, top + CRAFTING_HEIGHT);
        this.renderPress(graphics, left, top);
        graphics.disableScissor();
        final boolean manual = this.menu.compactingData().auto() == VaultCompactingData.Auto.OFF;
        final int hovered = this.overCompactNow(mouseX, mouseY) ? PortAVaultMenu.COMPACTING_NOW_BUTTON : Integer.MIN_VALUE;
        this.renderGreyButton(graphics, left + COMPACT_NOW_X, top + COMPACT_NOW_Y,
                manual ? this.buttonState(PortAVaultMenu.COMPACTING_NOW_BUTTON, hovered, false) : ButtonState.DISABLED, NOW_ICON);
        this.renderFooter(graphics, SideTab.COMPACTING, left, top, mouseX, mouseY);
    }

    private void renderPress(final GuiGraphics graphics, final int left, final int top) {
        final PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(left + PRESS_X, top + PRESS_Y, 200);
        pose.mulPose(Axis.XP.rotationDegrees(-15.5f));
        pose.mulPose(Axis.YP.rotationDegrees(22.5f));
        final float now = AnimationTickHolder.getRenderTime();
        final int compactions = this.menu.compactions();
        if (this.seenCompactions >= 0 && compactions != this.seenCompactions) {
            this.strokeQueued = true;
        }
        this.seenCompactions = compactions;
        if (this.strokeQueued && now - this.pressStart >= PRESS_CYCLE) {
            this.strokeQueued = false;
            this.pressStart = now;
            this.lastPressPhase = 0;
        }
        final boolean stroking = now - this.pressStart < PRESS_CYCLE;
        if (stroking) {
            this.shaftAngle = (now * 4f) % 360;
        }
        final float time = stroking ? now - this.pressStart : 0;
        final float phase = time % PRESS_CYCLE;
        if (stroking && !PortAVaultUiState.pressMuted() && this.lastPressPhase < PRESS_LANDS && phase >= PRESS_LANDS
                && this.minecraft.player != null) {
            final Player player = this.minecraft.player;
            AllSoundEvents.MECHANICAL_PRESS_ACTIVATION.play(player.level(), player, player.getX(), player.getY(), player.getZ(), PRESS_VOLUME, PRESS_PITCH);
        }
        this.lastPressPhase = phase;
        GuiGameElement.of(AllBlocks.SHAFT.getDefaultState().setValue(BlockStateProperties.AXIS, Direction.Axis.Z))
                .lighting(SAW_LIGHTING)
                .rotateBlock(0, 0, this.shaftAngle)
                .scale(PRESS_SCALE)
                .render(graphics);
        GuiGameElement.of(AllBlocks.MECHANICAL_PRESS.getDefaultState())
                .lighting(SAW_LIGHTING)
                .scale(PRESS_SCALE)
                .render(graphics);
        GuiGameElement.of(AllPartialModels.MECHANICAL_PRESS_HEAD)
                .lighting(SAW_LIGHTING)
                .atLocal(0, -pressHeadOffset(time), 0)
                .scale(PRESS_SCALE)
                .render(graphics);
        GuiGameElement.of(AllBlocks.BASIN.getDefaultState())
                .lighting(SAW_LIGHTING)
                .atLocal(0, 1.65, 0)
                .scale(PRESS_SCALE)
                .render(graphics);
        pose.popPose();
    }

    private static float pressHeadOffset(final float time) {
        final float cycle = time % PRESS_CYCLE;
        if (cycle < 10) {
            final float progress = cycle / 10;
            return -(progress * progress * progress);
        }
        if (cycle < 15) {
            return -1;
        }
        if (cycle < 20) {
            return -1 + (1 - ((20 - cycle) / 5));
        }
        return 0;
    }

    private PortAVaultMenu.FilterTarget boardTarget() {
        return this.openRightTab == SideTab.PROCESSING ? this.processingPage() : PortAVaultMenu.FilterTarget.COMPACTING;
    }

    private PortAVaultMenu.FilterTarget processingPage() {
        return this.feedingPage ? PortAVaultMenu.FilterTarget.FEEDING : PortAVaultMenu.FilterTarget.PROCESSING;
    }

    @Nullable
    private PortAVaultMenu.FilterTarget shownBoard() {
        return this.compactingShown() ? PortAVaultMenu.FilterTarget.COMPACTING : this.processingShown() ? this.processingPage() : null;
    }

    private int checkRow(final PortAVaultMenu.FilterTarget target) {
        final int filters = this.menu.filters(target).size();
        if (target != this.boardTarget()) {
            return -1;
        }
        if (this.editingFilter >= 0) {
            return Math.min(this.editingFilter, filters);
        }
        return (this.addingFilter || !this.menu.pendingFilter(target).isEmpty()) && filters < VaultCompactingData.FILTERS ? filters : -1;
    }

    private int filterRows(final PortAVaultMenu.FilterTarget target) {
        final int filters = this.menu.filters(target).size();
        return filters + (this.checkRow(target) >= 0 || filters < VaultCompactingData.FILTERS ? 1 : 0);
    }

    private int filterIndex(final PortAVaultMenu.FilterTarget target, final int row) {
        final int check = this.checkRow(target);
        if (row == check) {
            return -1;
        }
        final int index = check >= 0 && row > check ? row - 1 : row;
        return index < this.menu.filters(target).size() ? index : -1;
    }

    private int maxFilterScroll(final PortAVaultMenu.FilterTarget target) {
        return Math.max(0, this.filterRows(target) - FILTER_ROWS);
    }

    private void renderFilterBoard(final GuiGraphics graphics, final PortAVaultMenu.FilterTarget target, final ResourceLocation texture, final float partialTicks,
                                   final int left, final int top) {
        final List<ItemStack> filters = this.menu.filters(target);
        final int maxScroll = this.maxFilterScroll(target);
        if (this.filterScroll.getChaseTarget() > maxScroll) {
            this.filterScroll.startWithValue(maxScroll);
        }
        final float scrolled = Mth.clamp(this.filterScroll.getValue(partialTicks), 0, maxScroll);
        if (maxScroll > 0) {
            final int knobY = top + FILTER_BOARD_Y + Math.round((FILTER_BOARD_HEIGHT - CUT_KNOB_HEIGHT) * scrolled / maxScroll);
            graphics.blit(CUTTING_TEXTURE, left + FILTER_SCROLL_X, knobY, CUT_KNOB_U, CUT_KNOB_V, CUT_KNOB_WIDTH, CUT_KNOB_HEIGHT, 256, 256);
        }
        graphics.enableScissor(Math.max(left, this.leftPos + VAULT_RIGHT_EDGE), top + FILTER_BOARD_Y + 2, left + FILTER_SCROLL_X,
                top + FILTER_BOARD_Y + FILTER_BOARD_HEIGHT - 2);
        final int rows = this.filterRows(target);
        final int check = this.checkRow(target);
        for (int row = Math.max(0, Mth.floor(scrolled) - 1); row < rows && row <= scrolled + FILTER_ROWS; row++) {
            final int x = left + FILTER_TAG_X;
            final int y = top + FILTER_ROWS_Y + Math.round((row - scrolled) * FILTER_ROW_PITCH);
            final int index = this.filterIndex(target, row);
            if (index >= 0) {
                graphics.blit(texture, x, y, FILTER_TAG_U, FILTER_TAG_V, FILTER_BODY_WIDTH, FILTER_ROW_HEIGHT, 256, 256);
                if (check < 0 && index > 0) {
                    graphics.blit(texture, x + FILTER_ARROW_X, y + 1, FILTER_ARROW_U, FILTER_UP_V, FILTER_ARROW_WIDTH, 8, 256, 256);
                }
                if (check < 0 && index < filters.size() - 1) {
                    graphics.blit(texture, x + FILTER_ARROW_X, y + 10, FILTER_ARROW_U, FILTER_DOWN_V, FILTER_ARROW_WIDTH, 8, 256, 256);
                }
                graphics.renderItem(filters.get(index), x + FILTER_ICON_X, y + 1);
            } else if (row == check) {
                graphics.blit(texture, x, y, FILTER_TAG_U, FILTER_CHECK_V, FILTER_CHECK_WIDTH, FILTER_ROW_HEIGHT, 256, 256);
                final ItemStack pending = this.menu.pendingFilter(target);
                if (!pending.isEmpty()) {
                    graphics.pose().pushPose();
                    graphics.pose().translate(x + FILTER_BOX_X + 1, y + 2.5F, 0);
                    graphics.pose().scale(0.75F, 0.75F, 1);
                    graphics.renderItem(pending, 0, 0);
                    graphics.pose().popPose();
                }
            } else {
                graphics.blit(texture, x, y, FILTER_TAG_U, FILTER_NEW_V, FILTER_NEW_WIDTH, FILTER_ROW_HEIGHT, 256, 256);
            }
        }
        graphics.disableScissor();
    }

    private enum FilterPart {
        TAG, DELETE, UP, DOWN, BOX, CONFIRM, NEW
    }

    private record FilterHit(PortAVaultMenu.FilterTarget target, int index, FilterPart part) {
    }

    @Nullable
    private FilterHit filterAt(final double mouseX, final double mouseY) {
        final PortAVaultMenu.FilterTarget target = this.shownBoard();
        if (target == null) {
            return null;
        }
        final int top = this.topPos + PortAVaultMenu.CRAFTING_PANEL_Y;
        final double x = mouseX - (this.leftPos + PortAVaultMenu.CRAFTING_PANEL_LEFT + FILTER_TAG_X);
        if (x < 0 || x >= FILTER_TAG_WIDTH || mouseY < top + FILTER_BOARD_Y + 2 || mouseY >= top + FILTER_BOARD_Y + FILTER_BOARD_HEIGHT - 2) {
            return null;
        }
        final double y = mouseY - (top + FILTER_ROWS_Y) + this.filterScroll.getValue() * FILTER_ROW_PITCH;
        final int row = Mth.floor(y / FILTER_ROW_PITCH);
        final double inRow = y - row * FILTER_ROW_PITCH;
        final int filters = this.menu.filters(target).size();
        if (y < 0 || row >= this.filterRows(target) || inRow >= FILTER_ROW_HEIGHT) {
            return null;
        }
        final int check = this.checkRow(target);
        if (row == check) {
            if (x >= FILTER_BOX_X && x < FILTER_BOX_X + FILTER_BOX_WIDTH) {
                return new FilterHit(target, -1, FilterPart.BOX);
            }
            if (x >= FILTER_CONFIRM_X && x < FILTER_CONFIRM_X + FILTER_CONFIRM_WIDTH) {
                return new FilterHit(target, -1, FilterPart.CONFIRM);
            }
            return null;
        }
        final int index = this.filterIndex(target, row);
        if (index < 0) {
            return x < FILTER_NEW_WIDTH ? new FilterHit(target, -1, FilterPart.NEW) : null;
        }
        if (check < 0 && x >= FILTER_ARROW_X && x < FILTER_ARROW_X + FILTER_ARROW_WIDTH) {
            if (inRow < 9 && index > 0) {
                return new FilterHit(target, index, FilterPart.UP);
            }
            if (inRow >= 9 && index < filters - 1) {
                return new FilterHit(target, index, FilterPart.DOWN);
            }
            return null;
        }
        if (x >= FILTER_DELETE_X && x < FILTER_DELETE_X + FILTER_DELETE_WIDTH) {
            return new FilterHit(target, index, FilterPart.DELETE);
        }
        return x < FILTER_BODY_WIDTH ? new FilterHit(target, index, FilterPart.TAG) : null;
    }

    private int filterClick(final FilterHit hit) {
        final boolean shift = hasShiftDown();
        final PortAVaultMenu.FilterTarget target = hit.target();
        final boolean open = this.checkRow(target) >= 0;
        final ItemStack carried = this.menu.getCarried();
        final ItemStack pending = this.menu.pendingFilter(target);
        return switch (hit.part()) {
            case NEW -> {
                this.addingFilter = true;
                yield Integer.MIN_VALUE;
            }
            case BOX -> carried.getItem() instanceof FilterItem && (pending.isEmpty() || carried.getCount() == 1)
                    || carried.isEmpty() && !pending.isEmpty() ? target.button(PortAVaultMenu.COMPACTING_BOX_BUTTON) : Integer.MIN_VALUE;
            case CONFIRM -> {
                final boolean sent = this.editingFilter >= 0 || !pending.isEmpty();
                this.addingFilter = false;
                this.editingFilter = -1;
                yield sent ? target.button(PortAVaultMenu.COMPACTING_CONFIRM_BUTTON) : Integer.MIN_VALUE;
            }
            case TAG -> {
                if (open) {
                    yield Integer.MIN_VALUE;
                }
                this.editingFilter = hit.index();
                yield target.button(PortAVaultMenu.COMPACTING_EDIT_BUTTON) + hit.index();
            }
            case DELETE -> open ? Integer.MIN_VALUE : target.button(PortAVaultMenu.COMPACTING_REMOVE_BUTTON) + hit.index();
            case UP -> target.button(PortAVaultMenu.COMPACTING_MOVE_BUTTON) + hit.index() * 4 + (shift ? PortAVaultMenu.MOVE_TOP : PortAVaultMenu.MOVE_UP);
            case DOWN -> target.button(PortAVaultMenu.COMPACTING_MOVE_BUTTON) + hit.index() * 4 + (shift ? PortAVaultMenu.MOVE_BOTTOM : PortAVaultMenu.MOVE_DOWN);
        };
    }

    private boolean overFilterScroll(final double mouseX, final double mouseY) {
        final int x = this.leftPos + PortAVaultMenu.CRAFTING_PANEL_LEFT + FILTER_SCROLL_X;
        final int y = this.topPos + PortAVaultMenu.CRAFTING_PANEL_Y + FILTER_BOARD_Y;
        return this.shownBoard() != null && mouseX >= x && mouseX < x + CUT_KNOB_WIDTH && mouseY >= y && mouseY < y + FILTER_BOARD_HEIGHT;
    }

    private boolean overFilterBoard(final double mouseX, final double mouseY) {
        final int x = this.leftPos + PortAVaultMenu.CRAFTING_PANEL_LEFT;
        final int y = this.topPos + PortAVaultMenu.CRAFTING_PANEL_Y + FILTER_BOARD_Y;
        return this.shownBoard() != null && mouseX >= x && mouseX < x + FILTER_SCROLL_X + CUT_KNOB_WIDTH && mouseY >= y && mouseY < y + FILTER_BOARD_HEIGHT;
    }

    private void dragFilterScroll(final double mouseY) {
        final int top = this.topPos + PortAVaultMenu.CRAFTING_PANEL_Y + FILTER_BOARD_Y;
        final int maxScroll = this.maxFilterScroll(this.boardTarget());
        final double along = (mouseY - top - CUT_KNOB_HEIGHT / 2.0) / (FILTER_BOARD_HEIGHT - CUT_KNOB_HEIGHT);
        this.filterScroll.chase(Mth.clamp(along * maxScroll, 0, maxScroll), 0.8, Chaser.EXP);
        if (this.minecraft.isWindowActive()) {
            final Window window = this.minecraft.getWindow();
            final double scaleX = window.getGuiScaledWidth() / (double) window.getScreenWidth();
            final double scaleY = window.getGuiScaledHeight() / (double) window.getScreenHeight();
            final int barX = this.leftPos + PortAVaultMenu.CRAFTING_PANEL_LEFT + FILTER_SCROLL_X + CUT_KNOB_WIDTH / 2;
            final double clampedY = Mth.clamp(mouseY, top + CUT_KNOB_HEIGHT / 2.0, top + FILTER_BOARD_HEIGHT - CUT_KNOB_HEIGHT / 2.0);
            GLFW.glfwSetCursorPos(window.getWindow(), barX / scaleX, clampedY / scaleY);
        }
    }

    private List<Component> filterTooltip(final FilterHit hit) {
        final String key = "simulatedhoses.gui.port_a_vault.";
        return switch (hit.part()) {
            case NEW -> List.of(Component.translatable(key + "compacting_new"));
            case BOX -> {
                final ItemStack pending = this.menu.pendingFilter(hit.target());
                final String own = key + switch (hit.target()) {
                    case COMPACTING -> "compacting_";
                    case PROCESSING -> "processing_";
                    case FEEDING -> "feeding_";
                };
                if (!pending.isEmpty()) {
                    yield getTooltipFromItem(this.minecraft, pending);
                }
                final List<Component> lines = new ArrayList<>();
                lines.add(Component.translatable(own + "filter").withStyle(HEADER_STYLE));
                for (final String line : Component.translatable(own + "filter_tip").getString().split("\\n")) {
                    lines.add(Component.literal(line).withStyle(ChatFormatting.GRAY));
                }
                yield lines;
            }
            case CONFIRM -> List.of(CreateLang.translate("action.confirm").component());
            case DELETE -> List.of(Component.translatable(key + "compacting_remove"));
            case UP -> List.of(CreateLang.translate("gui.schedule.move_up").component(),
                    CreateLang.translate("gui.stock_ticker.shift_moves_top").style(ChatFormatting.DARK_GRAY).style(ChatFormatting.ITALIC).component());
            case DOWN -> List.of(CreateLang.translate("gui.schedule.move_down").component(),
                    CreateLang.translate("gui.stock_ticker.shift_moves_bottom").style(ChatFormatting.DARK_GRAY).style(ChatFormatting.ITALIC).component());
            case TAG -> {
                final Component name = this.menu.filters(hit.target()).get(hit.index()).getHoverName().copy().withStyle(HEADER_STYLE);
                yield this.checkRow(hit.target()) >= 0 ? List.of(name)
                        : List.of(name, CreateLang.translate("gui.schedule.lmb_edit").style(ChatFormatting.DARK_GRAY).style(ChatFormatting.ITALIC).component());
            }
        };
    }

    private static Component upgradeTabName(final ItemStack upgrade) {
        final String key = "simulatedhoses.gui.port_a_vault.";
        if (upgrade.getItem() instanceof VaultCraftingUpgradeItem) {
            return Component.translatable(key + "crafting");
        }
        if (upgrade.getItem() instanceof VaultCuttingUpgradeItem) {
            return Component.translatable(key + "cutting");
        }
        if (upgrade.getItem() instanceof VaultCompactingUpgradeItem) {
            return Component.translatable(key + "compacting");
        }
        if (upgrade.getItem() instanceof VaultProcessingUpgradeItem) {
            return Component.translatable(key + "processing");
        }
        if (upgrade.getItem() instanceof VaultSmithingUpgradeItem) {
            return Component.translatable(key + "smithing");
        }
        return upgrade.getHoverName();
    }

    private boolean overMute(final double mouseX, final double mouseY) {
        final int x = this.leftPos + PortAVaultMenu.CRAFTING_PANEL_LEFT + MUTE_X;
        final int y = this.topPos + PortAVaultMenu.CRAFTING_PANEL_Y + MUTE_Y;
        return this.compactingShown() && mouseX >= x && mouseX < x + MUTE_SIZE && mouseY >= y && mouseY < y + MUTE_SIZE;
    }

    private boolean overSawMute(final double mouseX, final double mouseY) {
        final int x = this.leftPos + PortAVaultMenu.CRAFTING_PANEL_LEFT + SAW_MUTE_X;
        final int y = this.topPos + PortAVaultMenu.CUTTING_PANEL_Y + SAW_MUTE_Y;
        return this.cuttingShown() && mouseX >= x && mouseX < x + MUTE_SIZE && mouseY >= y && mouseY < y + MUTE_SIZE;
    }

    private boolean overFurnaceMute(final double mouseX, final double mouseY) {
        final int x = this.leftPos + PortAVaultMenu.CRAFTING_PANEL_LEFT + FURNACE_MUTE_X;
        final int y = this.topPos + PortAVaultMenu.CRAFTING_PANEL_Y + FURNACE_MUTE_Y;
        return this.processingShown() && mouseX >= x && mouseX < x + MUTE_SIZE && mouseY >= y && mouseY < y + MUTE_SIZE;
    }

    private boolean overPage(final double mouseX, final double mouseY) {
        final int x = this.leftPos + PortAVaultMenu.CRAFTING_PANEL_LEFT + PAGE_X;
        final int y = this.topPos + PortAVaultMenu.CRAFTING_PANEL_Y + PAGE_Y;
        return this.processingShown() && mouseX >= x && mouseX < x + PAGE_WIDTH && mouseY >= y && mouseY < y + PAGE_HEIGHT;
    }

    private List<Component> pageTooltip() {
        final String key = "simulatedhoses.gui.port_a_vault.processing_page";
        final String page = this.feedingPage ? ".feeding" : ".processing";
        final List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable(key, Component.translatable(key + page).withStyle(ChatFormatting.GOLD))
                .withStyle(HEADER_STYLE));
        for (final String line : Component.translatable(key + "_tip").getString().split("\\n")) {
            lines.add(Component.literal(line).withStyle(ChatFormatting.GRAY));
        }
        lines.add(clickHint("click_to_cycle"));
        return lines;
    }

    private boolean overFeed(final double mouseX, final double mouseY) {
        final int x = this.leftPos + PortAVaultMenu.CRAFTING_PANEL_LEFT + FEED_X;
        final int y = this.topPos + PortAVaultMenu.CRAFTING_PANEL_Y + FEED_Y;
        return this.processingShown() && mouseX >= x && mouseX < x + FEED_SIZE && mouseY >= y && mouseY < y + FEED_SIZE;
    }

    private static void renderMute(final GuiGraphics graphics, final int x, final int y, final boolean muted, final boolean hovered) {
        renderMute(graphics, COMPACTING_TEXTURE, x, y, muted, hovered);
    }

    private static void renderMute(final GuiGraphics graphics, final ResourceLocation texture, final int x, final int y, final boolean muted, final boolean hovered) {
        graphics.blit(texture, x, y, (muted ? 2 : 0) * MUTE_SIZE + (hovered ? MUTE_SIZE : 0), MUTE_V, MUTE_SIZE, MUTE_SIZE, 256, 256);
    }

    private void playCutSound() {
        final int cuts = this.menu.cuts();
        if (this.seenCuts >= 0 && cuts != this.seenCuts && !PortAVaultUiState.sawMuted()) {
            this.playUiSound(SoundEvents.UI_STONECUTTER_TAKE_RESULT, 1, 1);
        }
        this.seenCuts = cuts;
    }

    private boolean overCompactNow(final double mouseX, final double mouseY) {
        final int x = this.leftPos + PortAVaultMenu.CRAFTING_PANEL_LEFT + COMPACT_NOW_X;
        final int y = this.topPos + PortAVaultMenu.CRAFTING_PANEL_Y + COMPACT_NOW_Y;
        return this.compactingShown() && mouseX >= x && mouseX < x + CRAFTING_BUTTON_SIZE && mouseY >= y && mouseY < y + CRAFTING_BUTTON_SIZE;
    }
    //#endregion

    //#region // --- PROCESSING PANEL --- //
    private boolean processingShown() {
        return this.openRightTab == SideTab.PROCESSING && this.processingSlide.getValue() > 0.99F && this.menu.processingOn();
    }

    private void renderProcessing(final GuiGraphics graphics, final float partialTicks, final int mouseX, final int mouseY) {
        if (this.processingSlide.getValue(partialTicks) <= 0.0F) {
            return;
        }
        final int left = this.rightPanelLeft(this.processingSlide, partialTicks);
        final int top = this.topPos + PortAVaultMenu.CRAFTING_PANEL_Y;
        graphics.blit(PROCESSING_TEXTURE, left, top, 0, 0, CUTTING_TEXTURE_WIDTH, CRAFTING_HEIGHT, 256, 256);
        graphics.blit(PROCESSING_TEXTURE, left + CUT_BOX_BOTTOM_X, top + CRAFTING_HEIGHT, CUT_BOX_BOTTOM_X, CRAFTING_HEIGHT,
                CUT_BOX_BOTTOM_WIDTH, CUT_BOX_BOTTOM_HEIGHT, 256, 256);
        this.renderPanelTitle(graphics, "processing", left, top);
        this.renderFilterBoard(graphics, this.processingPage(), PROCESSING_TEXTURE, partialTicks, left, top);
        graphics.enableScissor(Math.max(left, this.leftPos + VAULT_RIGHT_EDGE), top, left + CUTTING_TEXTURE_WIDTH, top + CRAFTING_HEIGHT);
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 300);
        final boolean hovered = this.overPage(mouseX, mouseY);
        graphics.blit(PROCESSING_TEXTURE, left + PAGE_X, top + PAGE_Y, PAGE_U, hovered ? PAGE_HOVER_V : PAGE_V, PAGE_WIDTH, PAGE_HEIGHT, 256, 256);
        graphics.pose().popPose();
        graphics.disableScissor();
        final VaultProcessingData data = this.menu.processingData();
        if (!data.equals(this.seenProcessing)) {
            this.seenProcessing = data;
            this.processingSeenAt = this.minecraft.level == null ? 0 : this.minecraft.level.getGameTime();
        }
        final float since = this.minecraft.level == null ? 0 : Math.min(VaultProcessing.STEP, this.minecraft.level.getGameTime() - this.processingSeenAt + partialTicks);
        if (data.lit() && data.burnTotal() > 0) {
            final float burn = Math.max(0, data.burn() - since);
            final int flame = Mth.clamp(Mth.ceil(FLAME_SIZE * burn / data.burnTotal()), 1, FLAME_SIZE);
            graphics.blit(PROCESSING_TEXTURE, left + FLAME_X, top + FLAME_Y + FLAME_SIZE - flame, FLAME_U, FLAME_V + FLAME_SIZE - flame, FLAME_SIZE, flame, 256, 256);
        }
        if (data.cookTotal() > 0 && data.cook() > 0) {
            final float cook = data.lit() ? Math.min(data.cookTotal(), data.cook() + since) : data.cook();
            final int arrow = Mth.clamp(Mth.floor(ARROW_WIDTH * cook / data.cookTotal()), 0, ARROW_WIDTH);
            graphics.blit(PROCESSING_TEXTURE, left + ARROW_X, top + ARROW_Y, ARROW_U, ARROW_V, arrow, ARROW_HEIGHT, 256, 256);
        }
        this.renderStation(graphics, left, top, this.menu.getSlot(PortAVaultMenu.PROCESSING_INPUT_SLOT).getItem(), data.lit());
        renderMute(graphics, left + FURNACE_MUTE_X, top + FURNACE_MUTE_Y, PortAVaultUiState.furnaceMuted(), this.overFurnaceMute(mouseX, mouseY));
        graphics.blit(PROCESSING_TEXTURE, left + FEED_X, top + FEED_Y, data.autoFeed() ? FEED_ON_U : FEED_OFF_U, FEED_V, FEED_SIZE, FEED_SIZE, 256, 256);
        this.renderFooter(graphics, SideTab.PROCESSING, left, top, mouseX, mouseY);
    }

    private void renderStation(final GuiGraphics graphics, final int left, final int top, final ItemStack input, final boolean lit) {
        if (this.minecraft.level != null && !ItemStack.isSameItemSameComponents(input, this.stationFor)) {
            this.stationFor = input.copyWithCount(1);
            final RecipeType<?> type = VaultProcessing.station(this.minecraft.level, input);
            this.station = type == RecipeType.BLASTING ? Blocks.BLAST_FURNACE : type == RecipeType.SMOKING ? Blocks.SMOKER : Blocks.FURNACE;
        }
        this.renderBoxBlock(graphics, left, top,
                this.station.defaultBlockState().setValue(AbstractFurnaceBlock.FACING, Direction.NORTH).setValue(AbstractFurnaceBlock.LIT, lit));
    }

    private void renderBoxBlock(final GuiGraphics graphics, final int left, final int top, final BlockState state) {
        this.enableBoxScissor(graphics, left, top);
        final PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(left + BOX_MODEL_X, top + BOX_MODEL_Y, 200);
        pose.mulPose(Axis.XP.rotationDegrees(-15.5f));
        pose.mulPose(Axis.YP.rotationDegrees(22.5f + 90));
        GuiGameElement.of(state)
                .lighting(SAW_LIGHTING)
                .rotateBlock(0, STATION_TURN, 0)
                .scale(MODEL_SCALE)
                .render(graphics);
        pose.popPose();
        graphics.disableScissor();
    }

    private void enableBoxScissor(final GuiGraphics graphics, final int left, final int top) {
        graphics.enableScissor(Math.max(left, this.leftPos + VAULT_RIGHT_EDGE), top, left + CUTTING_TEXTURE_WIDTH, top + CRAFTING_HEIGHT + CUT_BOX_BOTTOM_HEIGHT);
    }
    //#endregion

    //#region // --- RECIPE VIEWER CLICK AREAS --- //
    public enum RecipeArea {
        CRAFTING, PROCESSING, ANVIL, SMITHING
    }

    public record RecipeClick(int x, int y, int width, int height, RecipeArea area) {
    }

    public List<RecipeClick> recipeClicks() {
        final int x = PortAVaultMenu.CRAFTING_PANEL_LEFT;
        final int y = PortAVaultMenu.CRAFTING_PANEL_Y;
        if (this.craftingShown()) {
            return List.of(new RecipeClick(x + 68, y + 40, 22, 15, RecipeArea.CRAFTING));
        }
        if (this.processingShown()) {
            return List.of(new RecipeClick(x + ARROW_X - 1, y + ARROW_Y - 1, ARROW_WIDTH + 2, ARROW_HEIGHT + 2, RecipeArea.PROCESSING));
        }
        if (this.smithingShown()) {
            return List.of(this.anvilPage ? new RecipeClick(x + ANVIL_ARROW_X, y + ANVIL_ARROW_Y, ANVIL_ARROW_WIDTH, ANVIL_ARROW_HEIGHT, RecipeArea.ANVIL)
                    : new RecipeClick(x + SMITHING_ARROW_X, y + SMITHING_ARROW_Y, SMITHING_ARROW_WIDTH, SMITHING_ARROW_HEIGHT, RecipeArea.SMITHING));
        }
        return List.of();
    }
    //#endregion

    //#region // --- SMITHING PANEL --- //
    private boolean smithingShown() {
        return this.openRightTab == SideTab.SMITHING && this.smithingSlide.getValue() > 0.99F && this.menu.smithingOn();
    }

    private void renderSmithing(final GuiGraphics graphics, final float partialTicks, final int mouseX, final int mouseY) {
        if (this.smithingSlide.getValue(partialTicks) <= 0.0F) {
            return;
        }
        final int left = this.rightPanelLeft(this.smithingSlide, partialTicks);
        final int top = this.topPos + PortAVaultMenu.CRAFTING_PANEL_Y;
        final int v = this.anvilPage ? 0 : SMITHING_TABLE_V;
        RenderSystem.enableBlend();
        graphics.blit(SMITHING_TEXTURE, left, top, 0, v, CUTTING_TEXTURE_WIDTH, CRAFTING_HEIGHT, 256, 256);
        graphics.blit(SMITHING_TEXTURE, left + CUT_BOX_BOTTOM_X, top + CRAFTING_HEIGHT, CUT_BOX_BOTTOM_X, v + CRAFTING_HEIGHT,
                CUT_BOX_BOTTOM_WIDTH, CUT_BOX_BOTTOM_HEIGHT, 256, 256);
        RenderSystem.disableBlend();
        this.renderPanelTitle(graphics, "smithing", left, top);
        if (this.anvilPage) {
            this.renderAnvilCost(graphics, left, top);
            if (this.anvilError()) {
                this.renderError(graphics, left + ANVIL_ERROR_X, top + ANVIL_ERROR_Y);
            }
            this.renderBoxBlock(graphics, left, top, Blocks.ANVIL.defaultBlockState());
        } else {
            if (this.smithingShown()) {
                this.templateIcon.render(this.menu, graphics, partialTicks, this.leftPos, this.topPos);
                this.baseIcon.render(this.menu, graphics, partialTicks, this.leftPos, this.topPos);
                this.additionIcon.render(this.menu, graphics, partialTicks, this.leftPos, this.topPos);
            }
            if (this.smithingError()) {
                this.renderError(graphics, left + SMITHING_ERROR_X, top + SMITHING_ERROR_Y);
            }
            if (this.armorStand != null) {
                this.enableBoxScissor(graphics, left, top);
                InventoryScreen.renderEntityInInventory(graphics, left + ARMOR_STAND_X, top + ARMOR_STAND_Y, ARMOR_STAND_SCALE, new Vector3f(),
                        ARMOR_STAND_ANGLE, null, this.armorStand);
                graphics.disableScissor();
            }
            this.renderBoxBlock(graphics, left, top, Blocks.SMITHING_TABLE.defaultBlockState());
        }
        graphics.blit(SMITHING_TEXTURE, left + this.smithingPageX(), top + SMITHING_PAGE_Y, SMITHING_PAGE_U,
                this.overSmithingPage(mouseX, mouseY) ? SMITHING_PAGE_HOVER_V : SMITHING_PAGE_V, PAGE_WIDTH, PAGE_HEIGHT, 256, 256);
        this.renderFooter(graphics, SideTab.SMITHING, left, top, mouseX, mouseY);
    }

    private void renderAnvilCost(final GuiGraphics graphics, final int left, final int top) {
        final int cost = this.menu.anvilCost();
        if (cost <= 0 || this.minecraft.player == null) {
            return;
        }
        final Slot result = this.menu.getSlot(PortAVaultMenu.ANVIL_RESULT_SLOT);
        final Component text;
        int color = ANVIL_COST_COLOR;
        if (!result.hasItem() && cost >= 40 && !this.minecraft.player.getAbilities().instabuild) {
            text = Component.translatable("container.repair.expensive");
            color = ANVIL_EXPENSIVE_COLOR;
        } else if (!result.hasItem()) {
            return;
        } else {
            text = Component.translatable("container.repair.cost", cost);
            if (!result.mayPickup(this.minecraft.player)) {
                color = ANVIL_EXPENSIVE_COLOR;
            }
        }
        final int width = this.font.width(text);
        final float scale = Math.min(ANVIL_COST_SCALE, (float) ANVIL_COST_WIDTH / width);
        final PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(left + ANVIL_COST_X, top + ANVIL_COST_Y, 0);
        pose.scale(scale, scale, 1.0F);
        graphics.fill(-1, -1, width + 1, 9, 0x4F000000);
        graphics.drawString(this.font, text, 0, 0, color);
        pose.popPose();
    }

    private int smithingPageX() {
        return this.anvilPage ? ANVIL_PAGE_X : SMITHING_PAGE_X;
    }

    private boolean overSmithingPage(final double mouseX, final double mouseY) {
        final int x = this.leftPos + PortAVaultMenu.CRAFTING_PANEL_LEFT + this.smithingPageX();
        final int y = this.topPos + PortAVaultMenu.CRAFTING_PANEL_Y + SMITHING_PAGE_Y;
        return this.smithingShown() && mouseX >= x && mouseX < x + PAGE_WIDTH && mouseY >= y && mouseY < y + PAGE_HEIGHT;
    }

    private List<Component> smithingPageTooltip() {
        final String key = "simulatedhoses.gui.port_a_vault.smithing_page";
        final List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable(key, Component.translatable(key + (this.anvilPage ? ".anvil" : ".smithing")).withStyle(ChatFormatting.GOLD))
                .withStyle(HEADER_STYLE));
        for (final String line : Component.translatable(key + "_tip").getString().split("\\n")) {
            lines.add(Component.literal(line).withStyle(ChatFormatting.GRAY));
        }
        lines.add(clickHint("click_to_cycle"));
        return lines;
    }

    private void tickAnvilName() {
        if (this.anvilName == null) {
            return;
        }
        final boolean shown = this.smithingShown() && this.anvilPage;
        this.anvilName.visible = shown;
        if (!shown && this.anvilName.isFocused()) {
            this.anvilName.setFocused(false);
            this.setFocused(null);
        }
        final ItemStack input = this.menu.anvilInput();
        if (!ItemStack.isSameItemSameComponents(input, this.anvilNameFor)) {
            this.anvilNameFor = input.copy();
            this.sentAnvilName = input.isEmpty() ? "" : input.getHoverName().getString();
            this.anvilName.setValue(this.sentAnvilName);
        }
        this.anvilName.setEditable(!input.isEmpty());
    }

    private void tickSmithingTable() {
        final ItemStack template = this.menu.getSlot(PortAVaultMenu.SMITHING_TEMPLATE_SLOT).getItem();
        final SmithingTemplateItem item = template.getItem() instanceof final SmithingTemplateItem smithing ? smithing : null;
        this.templateIcon.tick(EMPTY_TEMPLATE_ICONS);
        this.baseIcon.tick(item == null ? List.of() : item.getBaseSlotEmptyIcons());
        this.additionIcon.tick(item == null ? List.of() : item.getAdditionalSlotEmptyIcons());
        this.dressArmorStand(this.menu.getSlot(PortAVaultMenu.SMITHING_RESULT_SLOT).getItem());
    }

    private void dressArmorStand(final ItemStack result) {
        if (this.armorStand == null || ItemStack.matches(result, this.armorStandFor)) {
            return;
        }
        this.armorStandFor = result.copy();
        for (final EquipmentSlot slot : EquipmentSlot.values()) {
            this.armorStand.setItemSlot(slot, ItemStack.EMPTY);
        }
        if (!result.isEmpty()) {
            this.armorStand.setItemSlot(result.getItem() instanceof final ArmorItem armor ? armor.getEquipmentSlot() : EquipmentSlot.OFFHAND, result.copy());
        }
    }

    private void renderError(final GuiGraphics graphics, final int x, final int y) {
        graphics.blit(SMITHING_TEXTURE, x, y, ERROR_U, ERROR_V, ERROR_WIDTH, ERROR_HEIGHT, 256, 256);
    }

    private boolean anvilError() {
        return (this.menu.getSlot(PortAVaultMenu.ANVIL_LEFT_SLOT).hasItem() || this.menu.getSlot(PortAVaultMenu.ANVIL_RIGHT_SLOT).hasItem())
                && !this.menu.getSlot(PortAVaultMenu.ANVIL_RESULT_SLOT).hasItem();
    }

    private boolean smithingError() {
        return this.menu.getSlot(PortAVaultMenu.SMITHING_TEMPLATE_SLOT).hasItem() && this.menu.getSlot(PortAVaultMenu.SMITHING_BASE_SLOT).hasItem()
                && this.menu.getSlot(PortAVaultMenu.SMITHING_ADDITION_SLOT).hasItem() && !this.menu.getSlot(PortAVaultMenu.SMITHING_RESULT_SLOT).hasItem();
    }

    @Nullable
    private Component smithingTooltip(final double mouseX, final double mouseY) {
        if (!this.smithingShown() || this.anvilPage) {
            return null;
        }
        Component tip = null;
        final int x = this.leftPos + PortAVaultMenu.CRAFTING_PANEL_LEFT + SMITHING_ERROR_X;
        final int y = this.topPos + PortAVaultMenu.CRAFTING_PANEL_Y + SMITHING_ERROR_Y;
        if (this.smithingError() && mouseX >= x && mouseX < x + ERROR_WIDTH && mouseY >= y && mouseY < y + ERROR_HEIGHT) {
            tip = SMITHING_ERROR_TOOLTIP;
        }
        if (this.hoveredSlot != null) {
            final ItemStack template = this.menu.getSlot(PortAVaultMenu.SMITHING_TEMPLATE_SLOT).getItem();
            final int index = this.hoveredSlot.index;
            if (template.isEmpty()) {
                if (index == PortAVaultMenu.SMITHING_TEMPLATE_SLOT) {
                    tip = MISSING_TEMPLATE_TOOLTIP;
                }
            } else if (template.getItem() instanceof final SmithingTemplateItem item && !this.hoveredSlot.hasItem()) {
                if (index == PortAVaultMenu.SMITHING_BASE_SLOT) {
                    tip = item.getBaseSlotDescription();
                } else if (index == PortAVaultMenu.SMITHING_ADDITION_SLOT) {
                    tip = item.getAdditionSlotDescription();
                }
            }
        }
        return tip;
    }

    private void sendAnvilName(final String name) {
        if (!name.equals(this.sentAnvilName) && !this.menu.anvilInput().isEmpty()) {
            this.sentAnvilName = name;
            PacketDistributor.sendToServer(new PortAVaultPackets.RenameAnvil(this.menu.containerId, name));
        }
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
        renderMute(graphics, left + SAW_MUTE_X, top + SAW_MUTE_Y, PortAVaultUiState.sawMuted(), this.overSawMute(mouseX, mouseY));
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
        if (this.overMute(mouseX, mouseY)) {
            graphics.renderComponentTooltip(this.font, this.toggleTooltip("compacting_sound", !PortAVaultUiState.pressMuted()), mouseX, mouseY);
            return;
        }
        if (this.overSawMute(mouseX, mouseY)) {
            graphics.renderComponentTooltip(this.font, this.toggleTooltip("cutting_sound", !PortAVaultUiState.sawMuted()), mouseX, mouseY);
            return;
        }
        if (this.overPage(mouseX, mouseY)) {
            graphics.renderComponentTooltip(this.font, this.pageTooltip(), mouseX, mouseY);
            return;
        }
        if (this.overSmithingPage(mouseX, mouseY)) {
            graphics.renderComponentTooltip(this.font, this.smithingPageTooltip(), mouseX, mouseY);
            return;
        }
        final Component smithingTip = this.smithingTooltip(mouseX, mouseY);
        if (smithingTip != null) {
            graphics.renderTooltip(this.font, this.font.split(smithingTip, SMITHING_TOOLTIP_WIDTH), mouseX, mouseY);
            return;
        }
        if (this.overFeed(mouseX, mouseY)) {
            graphics.renderComponentTooltip(this.font, this.toggleTooltip("processing_feed", this.menu.processingData().autoFeed()), mouseX, mouseY);
            return;
        }
        if (this.overFurnaceMute(mouseX, mouseY)) {
            graphics.renderComponentTooltip(this.font, this.toggleTooltip("processing_sound", !PortAVaultUiState.furnaceMuted()), mouseX, mouseY);
            return;
        }
        if (this.overCompactNow(mouseX, mouseY)) {
            final List<Component> lines = this.menu.compactingData().auto() == VaultCompactingData.Auto.OFF ? this.toggleTooltip("compacting_now", null)
                    : List.of(Component.translatable("simulatedhoses.gui.port_a_vault.compacting_now_disabled").withStyle(ChatFormatting.RED));
            graphics.renderComponentTooltip(this.font, lines, mouseX, mouseY);
            return;
        }
        final FilterHit filterHit = this.filterAt(mouseX, mouseY);
        if (filterHit != null) {
            graphics.renderComponentTooltip(this.font, this.filterTooltip(filterHit), mouseX, mouseY);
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
        if (upgradeTab >= 0 && this.menu.upgrade(upgradeTab).getItem() instanceof VaultCompactingUpgradeItem) {
            this.toggleTab(SideTab.COMPACTING);
            return true;
        }
        if (upgradeTab >= 0 && this.menu.upgrade(upgradeTab).getItem() instanceof VaultProcessingUpgradeItem) {
            this.toggleTab(SideTab.PROCESSING);
            return true;
        }
        if (upgradeTab >= 0 && this.menu.upgrade(upgradeTab).getItem() instanceof VaultSmithingUpgradeItem) {
            this.toggleTab(SideTab.SMITHING);
            return true;
        }
        if ((button == 0 || button == 1) && this.overSmithingPage(mouseX, mouseY)) {
            this.anvilPage = !this.anvilPage;
            this.menu.setSmithingVisible(this.smithingShown(), this.anvilPage);
            this.tickAnvilName();
            this.playUiSound(SoundEvents.BOOK_PAGE_TURN, 1, 1);
            return true;
        }
        if (this.anvilName != null && this.anvilName.visible && this.anvilName.isMouseOver(mouseX, mouseY) && !this.anvilName.isFocused()) {
            this.setFocused(this.anvilName);
            this.anvilName.setFocused(true);
            return true;
        }
        if (button == 0 && this.overMute(mouseX, mouseY)) {
            this.playToggleSound(PortAVaultUiState.pressMuted());
            PortAVaultUiState.setPressMuted(!PortAVaultUiState.pressMuted());
            return true;
        }
        if (button == 0 && this.overSawMute(mouseX, mouseY)) {
            this.playToggleSound(PortAVaultUiState.sawMuted());
            PortAVaultUiState.setSawMuted(!PortAVaultUiState.sawMuted());
            return true;
        }
        if ((button == 0 || button == 1) && this.overPage(mouseX, mouseY)) {
            this.feedingPage = !this.feedingPage;
            this.addingFilter = false;
            this.editingFilter = -1;
            this.filterScroll.startWithValue(0);
            this.playUiSound(SoundEvents.BOOK_PAGE_TURN, 1, 1);
            return true;
        }
        if (button == 0 && this.overFeed(mouseX, mouseY) && this.minecraft.gameMode != null) {
            this.playToggleSound(!this.menu.processingData().autoFeed());
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, PortAVaultMenu.PROCESSING_FEED_BUTTON);
            return true;
        }
        if (button == 0 && this.overFurnaceMute(mouseX, mouseY)) {
            this.playToggleSound(PortAVaultUiState.furnaceMuted());
            PortAVaultUiState.setFurnaceMuted(!PortAVaultUiState.furnaceMuted());
            return true;
        }
        final FilterHit filterHit = button == 0 ? this.filterAt(mouseX, mouseY) : null;
        if (filterHit != null && this.minecraft.gameMode != null) {
            final int pressed = this.filterClick(filterHit);
            if (pressed != Integer.MIN_VALUE && filterHit.part() != FilterPart.BOX || filterHit.part() == FilterPart.NEW || filterHit.part() == FilterPart.CONFIRM) {
                this.playUiSound(SoundEvents.UI_BUTTON_CLICK.value(), 1, 1);
            }
            if (pressed != Integer.MIN_VALUE) {
                this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, pressed);
            }
            return true;
        }
        if (button == 0 && this.overFilterScroll(mouseX, mouseY) && this.maxFilterScroll(this.boardTarget()) > 0) {
            this.draggingFilterScroll = true;
            if (this.minecraft.isWindowActive()) {
                GLFW.glfwSetInputMode(this.minecraft.getWindow().getWindow(), GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_HIDDEN);
            }
            this.dragFilterScroll(mouseY);
            return true;
        }
        if (button == 0 && this.overCompactNow(mouseX, mouseY) && this.menu.compactingData().auto() != VaultCompactingData.Auto.OFF) {
            return true;
        }
        if (button == 0 && this.overCompactNow(mouseX, mouseY) && this.minecraft.gameMode != null) {
            this.pressedCraftingButton = PortAVaultMenu.COMPACTING_NOW_BUTTON;
            this.playUiSound(SoundEvents.UI_BUTTON_CLICK.value(), 1, 1);
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, PortAVaultMenu.COMPACTING_NOW_BUTTON);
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
        if (button == 1 && this.footerButtonAt(mouseX, mouseY) == PortAVaultMenu.COMPACTING_AUTO_BUTTON && this.minecraft.gameMode != null) {
            this.playUiSound(SoundEvents.UI_BUTTON_CLICK.value(), 1, 1);
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, PortAVaultMenu.COMPACTING_AUTO_BACK_BUTTON);
            return true;
        }
        if (button == 1 && this.footerButtonAt(mouseX, mouseY) == PortAVaultMenu.PROCESSING_AUTO_BUTTON && this.minecraft.gameMode != null) {
            this.playUiSound(SoundEvents.UI_BUTTON_CLICK.value(), 1, 1);
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, PortAVaultMenu.PROCESSING_AUTO_BACK_BUTTON);
            return true;
        }
        final int craftingButton = button == 0 ? this.footerButtonAt(mouseX, mouseY) : Integer.MIN_VALUE;
        if (craftingButton != Integer.MIN_VALUE) {
            this.pressedCraftingButton = craftingButton;
            final SideTab panel = this.footerPanel() == null ? SideTab.CRAFTING : this.footerPanel();
            switch (craftingButton) {
                case CRAFTING_SETTINGS_TOGGLE -> this.playToggleSound(!craftingSettingsOpen);
                case PortAVaultMenu.CRAFTING_TARGET_BUTTON, PortAVaultMenu.CUTTING_TARGET_BUTTON -> this.playToggleSound(!this.shiftsToVault(panel));
                case PortAVaultMenu.CRAFTING_REFILL_BUTTON, PortAVaultMenu.CUTTING_REFILL_BUTTON, PortAVaultMenu.COMPACTING_TWO_BUTTON,
                     PortAVaultMenu.COMPACTING_REVERSIBLE_BUTTON, PortAVaultMenu.PROCESSING_FUEL_BUTTON ->
                        this.playToggleSound(!this.footerToggled(panel, craftingButton));
                default -> this.playUiSound(SoundEvents.UI_BUTTON_CLICK.value(), 1, 1);
            }
            if (craftingButton == CRAFTING_SETTINGS_TOGGLE) {
                craftingSettingsOpen = !craftingSettingsOpen;
            } else if (isClearButton(craftingButton) && !this.clearArmed) {
                this.clearArmed = true;
            } else if (this.minecraft.gameMode != null) {
                this.clearArmed = false;
                if (craftingButton == PortAVaultMenu.COMPACTING_CLEAR_BUTTON || craftingButton == PortAVaultMenu.PROCESSING_CLEAR_BUTTON) {
                    this.addingFilter = false;
                    this.editingFilter = -1;
                }
                final int sent = craftingButton == PortAVaultMenu.PROCESSING_CLEAR_BUTTON && this.feedingPage ? PortAVaultMenu.FEEDING_CLEAR_BUTTON : craftingButton;
                this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, sent);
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
        if (this.overFilterBoard(mouseX, mouseY)) {
            final int direction = (int) (Math.ceil(Math.abs(scrollY)) * -Math.signum(scrollY));
            this.filterScroll.chase(Mth.clamp(Math.round(this.filterScroll.getChaseTarget() + direction), 0, this.maxFilterScroll(this.boardTarget())), 0.5, Chaser.EXP);
            return true;
        }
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
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && this.draggingFilterScroll) {
            this.dragFilterScroll(mouseY);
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
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && this.draggingFilterScroll) {
            this.draggingFilterScroll = false;
            if (this.minecraft.isWindowActive()) {
                GLFW.glfwSetInputMode(this.minecraft.getWindow().getWindow(), GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_NORMAL);
            }
            return true;
        }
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
