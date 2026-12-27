package edn.lakeopossmc.simulatedhoses.port_a_vault;

import com.simibubi.create.AllSoundEvents;
import edn.lakeopossmc.simulatedhoses.HoseDataComponents;
import edn.lakeopossmc.simulatedhoses.HoseItems;
import edn.lakeopossmc.simulatedhoses.HoseMenuTypes;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import com.simibubi.create.content.logistics.BigItemStack;
import com.simibubi.create.content.logistics.stockTicker.PackageOrderWithCrafts;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import com.simibubi.create.content.logistics.filter.FilterItem;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

// --- PORT-A-VAULT MENU --- //
public class PortAVaultMenu extends AbstractContainerMenu {
    public static final int WINDOW_WIDTH = 226;
    public static final int HEADER_HEIGHT = 36;
    public static final int ROW_HEIGHT = 20;
    public static final int VISIBLE_ROWS = 4;
    public static final int FOOTER_HEIGHT = 40;
    public static final int INVENTORY_Y = HEADER_HEIGHT + VISIBLE_ROWS * ROW_HEIGHT + FOOTER_HEIGHT + 4;
    private static final int INVENTORY_X = (WINDOW_WIDTH - 176) / 2 + 8;
    private static final int PLAYER_SLOTS = 36;
    public static final int[] UPGRADE_X = {121, 143, 165, 186};
    public static final int UPGRADE_Y = 130;

    private final Player player;
    @Nullable
    private final VaultAccess access;
    private VaultContents contents;
    private int capacity;
    private boolean locked;
    private final boolean admin;
    private final DataSlot upgradesOn;
    private final DataSlot settings;
    private final DataSlot appearance;
    private final DataSlot compactions;
    private final DataSlot cuts;
    private int cutCount;
    public static final int SETTINGS_BUTTON = VaultUpgrades.SLOTS;
    private static final int GLINT_BIT = 1 << 8;
    public static final int CATEGORIES_PANEL_RIGHT = 11;
    public static final int CATEGORIES_PANEL_Y = 20;
    public static final int CATEGORIES_WIDTH = 132;
    public static final int CATEGORY_SLOT_X = CATEGORIES_PANEL_RIGHT - CATEGORIES_WIDTH + 57;
    public static final int CATEGORY_SLOT_Y = CATEGORIES_PANEL_Y + 28;
    public static final int CATEGORY_SLOT = PLAYER_SLOTS + VaultUpgrades.SLOTS;
    public static final int MAX_CATEGORIES = 32;
    public static final int MAX_CATEGORY_NAME = 28;
    public static final int NOT_EDITING = -2;
    public static final int NEW_CATEGORY = -1;
    private List<ItemStack> categories;
    private int editingCategory = NOT_EDITING;
    private final SimpleContainer categoryEdit = new SimpleContainer(1);
    public static final int CRAFTING_PANEL_LEFT = 215;
    public static final int CRAFTING_PANEL_Y = 20;
    public static final int CRAFTING_WIDTH = 132;
    public static final int CRAFTING_GRID_X = CRAFTING_PANEL_LEFT + 8;
    public static final int CRAFTING_GRID_Y = CRAFTING_PANEL_Y + 21;
    public static final int CRAFTING_RESULT_X = CRAFTING_PANEL_LEFT + 102;
    public static final int CRAFTING_RESULT_Y = CRAFTING_PANEL_Y + 40;
    public static final int CRAFTING_GRID_SLOT = CATEGORY_SLOT + 1;
    public static final int CRAFTING_RESULT_SLOT = CRAFTING_GRID_SLOT + VaultCraftingGrid.SIZE * VaultCraftingGrid.SIZE;
    public static final int CRAFTING_CLEAR_BUTTON = 64;
    public static final int CRAFTING_TARGET_BUTTON = 65;
    public static final int CRAFTING_REFILL_BUTTON = 66;
    private final CraftingContainer craftGrid;
    private final ResultContainer craftResult = new ResultContainer();
    @Nullable
    private RecipeHolder<CraftingRecipe> lastRecipe;
    @Nullable
    private ItemContainerContents resultFor;
    private boolean resultWasOn;
    private boolean craftingVisible;
    public static final int CUTTING_PANEL_LEFT = CRAFTING_PANEL_LEFT;
    public static final int CUTTING_PANEL_Y = CRAFTING_PANEL_Y;
    public static final int CUTTING_WIDTH = CRAFTING_WIDTH;
    public static final int CUTTING_INPUT_X = CUTTING_PANEL_LEFT + 6;
    public static final int CUTTING_INPUT_Y = CUTTING_PANEL_Y + 38;
    public static final int CUTTING_RESULT_X = CUTTING_PANEL_LEFT + 108;
    public static final int CUTTING_RESULT_Y = CUTTING_PANEL_Y + 38;
    public static final int CUTTING_INPUT_SLOT = CRAFTING_RESULT_SLOT + 1;
    public static final int CUTTING_RESULT_SLOT = CUTTING_INPUT_SLOT + 1;
    public static final int CUTTING_CLEAR_BUTTON = 67;
    public static final int CUTTING_TARGET_BUTTON = 68;
    public static final int CUTTING_REFILL_BUTTON = 69;
    public static final int CUTTING_RECIPE_BUTTON = 100;
    private final Container cutInput;
    private final ResultContainer cutResult = new ResultContainer();
    @Nullable
    private ItemContainerContents cutResultFor;
    @Nullable
    private ResourceLocation cutRecipeFor;
    private boolean cutWasOn;
    private boolean cuttingVisible;
    private long lastCutTick;
    public static final int COMPACTING_TWO_BUTTON = 70;
    public static final int COMPACTING_REVERSIBLE_BUTTON = 72;
    public static final int COMPACTING_AUTO_BUTTON = 73;
    public static final int COMPACTING_NOW_BUTTON = 74;
    public static final int COMPACTING_AUTO_BACK_BUTTON = 75;
    public static final int COMPACTING_CONFIRM_BUTTON = 76;
    public static final int COMPACTING_CLEAR_BUTTON = 77;
    public static final int COMPACTING_BOX_BUTTON = 78;
    public static final int COMPACTING_REMOVE_BUTTON = 80;
    public static final int COMPACTING_MOVE_BUTTON = 1000;
    public static final int MOVE_UP = 0;
    public static final int MOVE_DOWN = 1;
    public static final int MOVE_TOP = 2;
    public static final int MOVE_BOTTOM = 3;
    public static final int COMPACTING_EDIT_BUTTON = 1040;
    public static final int COMPACTING_PENDING_SLOT = CUTTING_RESULT_SLOT + 1;
    private final SimpleContainer pendingFilter = new SimpleContainer(1);
    private int editingFilter = -1;
    private FilterTarget pendingTarget = FilterTarget.COMPACTING;
    private final DataSlot pendingTargetSlot;
    private boolean compactingVisible;
    public static final int PROCESSING_INPUT_X = CRAFTING_PANEL_LEFT + 78;
    public static final int PROCESSING_INPUT_Y = CRAFTING_PANEL_Y + 21;
    public static final int PROCESSING_FUEL_X = CRAFTING_PANEL_LEFT + 78;
    public static final int PROCESSING_FUEL_Y = CRAFTING_PANEL_Y + 57;
    public static final int PROCESSING_OUTPUT_X = CRAFTING_PANEL_LEFT + 109;
    public static final int PROCESSING_OUTPUT_Y = CRAFTING_PANEL_Y + 39;
    public static final int PROCESSING_INPUT_SLOT = COMPACTING_PENDING_SLOT + 1;
    public static final int PROCESSING_FUEL_SLOT = PROCESSING_INPUT_SLOT + 1;
    public static final int PROCESSING_OUTPUT_SLOT = PROCESSING_FUEL_SLOT + 1;
    public static final int PROCESSING_AUTO_BUTTON = 90;
    public static final int PROCESSING_FUEL_BUTTON = 91;
    public static final int PROCESSING_AUTO_BACK_BUTTON = 92;
    public static final int PROCESSING_FEED_BUTTON = 93;
    public static final int PROCESSING_FILTER_OFFSET = 2000;
    public static final int PROCESSING_CLEAR_BUTTON = PROCESSING_FILTER_OFFSET + COMPACTING_CLEAR_BUTTON;
    public static final int FEEDING_FILTER_OFFSET = 4000;
    public static final int FEEDING_CLEAR_BUTTON = FEEDING_FILTER_OFFSET + COMPACTING_CLEAR_BUTTON;
    private final Container processingSlots;
    private boolean processingVisible;
    public static final int ANVIL_LEFT_X = CRAFTING_PANEL_LEFT + 18;
    public static final int ANVIL_RIGHT_X = CRAFTING_PANEL_LEFT + 55;
    public static final int ANVIL_INPUT_Y = CRAFTING_PANEL_Y + 51;
    public static final int ANVIL_RESULT_X = CRAFTING_PANEL_LEFT + 96;
    public static final int ANVIL_RESULT_Y = CRAFTING_PANEL_Y + 51;
    public static final int SMITHING_TEMPLATE_X = CRAFTING_PANEL_LEFT + 15;
    public static final int SMITHING_BASE_X = CRAFTING_PANEL_LEFT + 33;
    public static final int SMITHING_ADDITION_X = CRAFTING_PANEL_LEFT + 51;
    public static final int SMITHING_INPUT_Y = CRAFTING_PANEL_Y + 23;
    public static final int SMITHING_RESULT_X = CRAFTING_PANEL_LEFT + 51;
    public static final int SMITHING_RESULT_Y = CRAFTING_PANEL_Y + 55;
    public static final int ANVIL_LEFT_SLOT = PROCESSING_OUTPUT_SLOT + 1;
    public static final int ANVIL_RIGHT_SLOT = ANVIL_LEFT_SLOT + 1;
    public static final int ANVIL_RESULT_SLOT = ANVIL_RIGHT_SLOT + 1;
    public static final int SMITHING_TEMPLATE_SLOT = ANVIL_RESULT_SLOT + 1;
    public static final int SMITHING_BASE_SLOT = SMITHING_TEMPLATE_SLOT + 1;
    public static final int SMITHING_ADDITION_SLOT = SMITHING_BASE_SLOT + 1;
    public static final int SMITHING_RESULT_SLOT = SMITHING_ADDITION_SLOT + 1;
    public static final int SMITHING_CLEAR_BUTTON = 95;
    private final Container smithingSlots;
    private final ResultContainer anvilResult = new ResultContainer();
    private final ResultContainer smithResult = new ResultContainer();
    @Nullable
    private VaultSmithing.Anvil anvil;
    @Nullable
    private VaultSmithing.Table table;
    private String itemName = "";
    private ItemStack nameFor = ItemStack.EMPTY;
    private int anvilCost;
    private final DataSlot anvilCostSlot;
    public static final int FROG_NO_TARGET = 0;
    public static final int FROG_TARGETED = 1;
    public static final int FROG_WORN = 2;
    private final DataSlot frogTargetSlot;
    public static final int LOGISTICS_SLOT_X = CRAFTING_PANEL_LEFT + 13;
    public static final int LOGISTICS_SLOT_Y = CRAFTING_PANEL_Y + 22;
    public static final int LOGISTICS_SLOT_PITCH = 15;
    public static final int LOGISTICS_COLUMNS = 3;
    public static final int LOGISTICS_PACK_SLOT = SMITHING_RESULT_SLOT + 1;
    public static final int LOGISTICS_SEND_BUTTON = 96;
    public static final int LOGISTICS_CLEAR_BUTTON = 97;
    public static final int LOGISTICS_RECEIVE_BUTTON = 89;
    public static final int LOGISTICS_AUTO_UNPACK_BUTTON = 62;
    public static final int LOGISTICS_RECEIVE_WORN_BUTTON = 63;
    public static final int LOGISTICS_WORN_AUTOMATION_BUTTON = 61;
    public static final int LOGISTICS_REQUEST_SHOW_BUTTON = 58;
    public static final int LOGISTICS_REQUEST_HIDE_BUTTON = 57;
    private static final int REQUEST_INTERVAL = 20;
    public static final int LOGISTICS_AUTO_SEND_BUTTON = 98;
    public static final int LOGISTICS_AUTO_PACK_BUTTON = 99;
    public static final int LOGISTICS_AUTO_PACK_BACK_BUTTON = 94;
    public static final int LOGISTICS_FILTER_OFFSET = 6000;
    public static final int MUTE_BUTTON = 8000;
    public static final int LOGISTICS_FILTER_CLEAR_BUTTON = LOGISTICS_FILTER_OFFSET + COMPACTING_CLEAR_BUTTON;
    private final Container packingSlots;
    private boolean logisticsVisible;
    private boolean requestVisible;
    private int requestTicks;
    private byte requestStatus = VaultRequests.LOADING;
    private List<BigItemStack> requestStock = List.of();
    @Nullable
    private ItemContainerContents smithingFor;
    private boolean smithingWasOn;
    private boolean smithingVisible;
    private boolean anvilPage = true;

    // * The upgrades that keep a list of filters
    public enum FilterTarget {
        COMPACTING(0), PROCESSING(PROCESSING_FILTER_OFFSET), FEEDING(FEEDING_FILTER_OFFSET), LOGISTICS(LOGISTICS_FILTER_OFFSET);

        private final int offset;

        FilterTarget(final int offset) {
            this.offset = offset;
        }

        public int button(final int compactingButton) {
            return compactingButton + this.offset;
        }
    }

    // * Client side, opened by the server
    public PortAVaultMenu(final int id, final Inventory inventory, final RegistryFriendlyByteBuf extraData) {
        this(id, inventory, null, VaultContents.STREAM_CODEC.decode(extraData), extraData.readVarInt(), extraData.readBoolean(), extraData.readBoolean(),
                ItemStack.OPTIONAL_LIST_STREAM_CODEC.decode(extraData));
    }

    // * Server side
    public PortAVaultMenu(final int id, final Inventory inventory, final VaultAccess access) {
        this(id, inventory, access, access.vaultStorage().toContents(), access.vaultStorage().capacity(), access.isLocked(), access.mayAdministrate(inventory.player),
                access.categories());
        if (!this.othersViewing()) {
            this.playSound(SoundEvents.IRON_TRAPDOOR_OPEN);
        }
        if (access instanceof VaultAccess.Worn) {
            WornVaults.guiOpened(this.player);
        }
    }

    @Override
    public void removed(final Player player) {
        this.finishEditing(null);
        if (this.access != null) {
            this.settlePendingFilter();
        }
        if (this.access instanceof final VaultAccess.Worn worn && !player.level().isClientSide()) {
            VaultAccess.Worn.closed(worn);
        }
        super.removed(player);
        if (this.access != null && !this.othersViewing()) {
            this.playSound(SoundEvents.IRON_TRAPDOOR_CLOSE);
        }
        if (this.access instanceof VaultAccess.Worn) {
            WornVaults.guiClosed(this.player);
        }
    }

    private boolean othersViewing() {
        if (this.player.getServer() == null) {
            return false;
        }
        for (final ServerPlayer other : this.player.getServer().getPlayerList().getPlayers()) {
            if (other.containerMenu != this && other.containerMenu instanceof final PortAVaultMenu menu && menu.isFor(this.access)) {
                return true;
            }
        }
        return false;
    }

    private void playSound(final SoundEvent trapdoor) {
        final Vec3 at = this.access instanceof final PortAVaultBlockEntity vault ? Vec3.atCenterOf(vault.getBlockPos()) : this.player.position();
        AllSoundEvents.PACKAGER.play(this.player.level(), null, at, 2.0F, 1.0F);
        this.player.level().playSound(null, at.x, at.y, at.z, trapdoor, SoundSource.BLOCKS, 0.6F, 0.75F);
    }

    private PortAVaultMenu(final int id, final Inventory inventory, @Nullable final VaultAccess access, final VaultContents contents, final int capacity,
                           final boolean locked, final boolean admin, final List<ItemStack> categories) {
        super(HoseMenuTypes.PORT_A_VAULT.get(), id);
        this.player = inventory.player;
        this.access = access;
        if (access instanceof final VaultAccess.Worn worn && !inventory.player.level().isClientSide()) {
            VaultAccess.Worn.opened(worn);
        }
        this.contents = contents;
        this.capacity = capacity;
        this.locked = locked;
        this.admin = admin;
        this.categories = List.copyOf(categories);
        final int slotsY = INVENTORY_Y + 18;
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(inventory, col + row * 9 + 9, INVENTORY_X + col * 18, slotsY + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(inventory, col, INVENTORY_X + col * 18, slotsY + 58));
        }
        final Container upgrades = access != null ? new VaultUpgradeContainer(access) : new SimpleContainer(VaultUpgrades.SLOTS);
        for (int i = 0; i < VaultUpgrades.SLOTS; i++) {
            this.addSlot(new VaultUpgradeContainer.UpgradeSlot(upgrades, i, UPGRADE_X[i], UPGRADE_Y));
        }
        this.addSlot(new CategorySlot());
        this.craftGrid = access != null ? new VaultCraftingGrid(access, this::updateCraftingResult)
                : new TransientCraftingContainer(this, VaultCraftingGrid.SIZE, VaultCraftingGrid.SIZE);
        for (int i = 0; i < VaultCraftingGrid.SIZE * VaultCraftingGrid.SIZE; i++) {
            this.addSlot(new GridSlot(i));
        }
        this.addSlot(new CraftResultSlot());
        this.cutInput = access != null ? new VaultCuttingInput(access, this::updateCuttingResult) : new SimpleContainer(1);
        this.addSlot(new CutInputSlot());
        this.addSlot(new CutResultSlot());
        this.addSlot(new Slot(this.pendingFilter, 0, -10000, -10000) {
            @Override
            public boolean isActive() {
                return false;
            }

            @Override
            public boolean mayPlace(final ItemStack stack) {
                return false;
            }

            @Override
            public boolean mayPickup(final Player player) {
                return false;
            }
        });
        this.processingSlots = access != null ? new VaultProcessingSlots(access) : new SimpleContainer(VaultProcessingData.SLOTS);
        this.addSlot(new ProcessingSlot(VaultProcessingData.INPUT, PROCESSING_INPUT_X, PROCESSING_INPUT_Y));
        this.addSlot(new ProcessingSlot(VaultProcessingData.FUEL, PROCESSING_FUEL_X, PROCESSING_FUEL_Y));
        this.addSlot(new ProcessingSlot(VaultProcessingData.OUTPUT, PROCESSING_OUTPUT_X, PROCESSING_OUTPUT_Y));
        this.smithingSlots = access != null ? new VaultSmithingSlots(access, this::updateSmithingResults) : new SimpleContainer(VaultSmithingData.SLOTS);
        this.addSlot(new SmithingInputSlot(VaultSmithingData.LEFT, ANVIL_LEFT_X, ANVIL_INPUT_Y, true));
        this.addSlot(new SmithingInputSlot(VaultSmithingData.RIGHT, ANVIL_RIGHT_X, ANVIL_INPUT_Y, true));
        this.addSlot(new SmithingResultSlot(this.anvilResult, ANVIL_RESULT_X, ANVIL_RESULT_Y, true));
        this.addSlot(new SmithingInputSlot(VaultSmithingData.TEMPLATE, SMITHING_TEMPLATE_X, SMITHING_INPUT_Y, false));
        this.addSlot(new SmithingInputSlot(VaultSmithingData.BASE, SMITHING_BASE_X, SMITHING_INPUT_Y, false));
        this.addSlot(new SmithingInputSlot(VaultSmithingData.ADDITION, SMITHING_ADDITION_X, SMITHING_INPUT_Y, false));
        this.addSlot(new SmithingResultSlot(this.smithResult, SMITHING_RESULT_X, SMITHING_RESULT_Y, false));
        this.packingSlots = access != null ? new VaultLogisticsSlots(access) : new SimpleContainer(VaultLogisticsData.SLOTS);
        for (int i = 0; i < VaultLogisticsData.SLOTS; i++) {
            this.addSlot(new PackingSlot(i, LOGISTICS_SLOT_X + i % LOGISTICS_COLUMNS * LOGISTICS_SLOT_PITCH, LOGISTICS_SLOT_Y + i / LOGISTICS_COLUMNS * LOGISTICS_SLOT_PITCH));
        }
        this.settings = this.addDataSlot(new DataSlot() {
            private int value = VaultSettings.DEFAULT.pack();

            @Override
            public int get() {
                return access != null ? access.settings().pack() : this.value;
            }

            @Override
            public void set(final int value) {
                this.value = value;
            }
        });
        this.appearance = this.addDataSlot(new DataSlot() {
            private int value;

            @Override
            public int get() {
                return access != null ? access.color().ordinal() | (access.isEnchanted() ? GLINT_BIT : 0) : this.value;
            }

            @Override
            public void set(final int value) {
                this.value = value;
            }
        });
        this.cuts = this.addDataSlot(new DataSlot() {
            private int value;

            @Override
            public int get() {
                return access != null ? PortAVaultMenu.this.cutCount & 0xFFFF : this.value;
            }

            @Override
            public void set(final int value) {
                this.value = value;
            }
        });
        this.compactions = this.addDataSlot(new DataSlot() {
            private int value;

            @Override
            public int get() {
                return access != null ? VaultCompacting.compactions(access.vaultKey()) & 0xFFFF : this.value;
            }

            @Override
            public void set(final int value) {
                this.value = value;
            }
        });
        this.pendingTargetSlot = this.addDataSlot(new DataSlot() {
            private int value;

            @Override
            public int get() {
                return access != null ? PortAVaultMenu.this.pendingTarget.ordinal() : this.value;
            }

            @Override
            public void set(final int value) {
                this.value = value;
            }
        });
        this.upgradesOn = this.addDataSlot(new DataSlot() {
            private int value;

            @Override
            public int get() {
                return access != null ? access.upgrades().enabled() : this.value;
            }

            @Override
            public void set(final int value) {
                this.value = value;
            }
        });
        this.anvilCostSlot = this.addDataSlot(new DataSlot() {
            private int value;

            @Override
            public int get() {
                return access != null ? PortAVaultMenu.this.anvilCost : this.value;
            }

            @Override
            public void set(final int value) {
                this.value = value;
            }
        });
        this.frogTargetSlot = this.addDataSlot(new DataSlot() {
            private int value;

            @Override
            public int get() {
                if (access == null) {
                    return this.value;
                }
                return access instanceof PortAVaultBlockEntity ? FROG_TARGETED : FROG_WORN;
            }

            @Override
            public void set(final int value) {
                this.value = value;
            }
        });
    }

    //#region // --- UPGRADES --- //
    public ItemStack upgrade(final int slot) {
        return this.slots.get(PLAYER_SLOTS + slot).getItem();
    }

    public int upgradeSlot(final Class<? extends Item> type) {
        for (int i = 0; i < VaultUpgrades.SLOTS; i++) {
            if (type.isInstance(this.upgrade(i).getItem())) {
                return i;
            }
        }
        return -1;
    }

    public boolean muted(final Class<? extends Item> type) {
        final int slot = this.upgradeSlot(type);
        return slot >= 0 && VaultMute.of(this.upgrade(slot));
    }

    public boolean isUpgradeOn(final int slot) {
        return (this.upgradesOn.get() & (1 << slot)) != 0;
    }

    public boolean showsTab(final int slot) {
        return this.isUpgradeOn(slot) && this.upgrade(slot).getItem() instanceof VaultUpgradeItem;
    }

    public ItemStack appearance() {
        final int bits = this.appearance.get();
        final VaultDye[] colors = VaultDye.values();
        final ItemStack stack = PortAVaultItem.withColor(new ItemStack(HoseItems.PORT_A_VAULT.get()), colors[Math.min(bits & 0xFF, colors.length - 1)]);
        if ((bits & GLINT_BIT) != 0) {
            stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        }
        final int logistics = this.logisticsUpgradeSlot();
        if (logistics >= 0) {
            stack.set(HoseDataComponents.VAULT_UPGRADES.get(), new VaultUpgrades(List.of(this.upgrade(logistics)), 0));
        }
        return stack;
    }

    public VaultSettings settings() {
        return VaultSettings.unpack(this.settings.get());
    }

    public static int settingButton(final VaultSettings.Entry entry, final boolean backwards) {
        return SETTINGS_BUTTON + entry.ordinal() * 2 + (backwards ? 1 : 0);
    }

    @Override
    public boolean clickMenuButton(final Player player, final int id) {
        final int setting = (id - SETTINGS_BUTTON) / 2;
        if (this.access != null && id >= SETTINGS_BUTTON && setting < VaultSettings.Entry.values().length) {
            if (!this.access.mayAdministrate(player)) {
                return false;
            }
            this.access.setSettings(this.access.settings().changed(VaultSettings.Entry.values()[setting], (id - SETTINGS_BUTTON) % 2 == 1));
            this.access.vaultChanged();
            return true;
        }
        if (this.access != null && id >= CRAFTING_CLEAR_BUTTON && id <= CRAFTING_REFILL_BUTTON) {
            return this.craftingButton(id);
        }
        if (this.access != null && id >= CUTTING_CLEAR_BUTTON && id <= CUTTING_REFILL_BUTTON) {
            return this.cuttingButton(id);
        }
        if (this.access != null && (id >= COMPACTING_TWO_BUTTON && id < COMPACTING_REMOVE_BUTTON + VaultCompactingData.FILTERS
                || id >= COMPACTING_MOVE_BUTTON && id < COMPACTING_EDIT_BUTTON + VaultCompactingData.FILTERS)) {
            return this.compactingButton(id);
        }
        if (this.access != null && (id >= PROCESSING_AUTO_BUTTON && id <= PROCESSING_FEED_BUTTON || isFilterButton(id - PROCESSING_FILTER_OFFSET)
                || isFilterButton(id - FEEDING_FILTER_OFFSET))) {
            return this.processingButton(id);
        }
        if (this.access != null && id >= MUTE_BUTTON && id < MUTE_BUTTON + VaultUpgrades.SLOTS) {
            final VaultUpgrades upgrades = this.access.upgrades();
            final ItemStack upgrade = upgrades.items().get(id - MUTE_BUTTON);
            if (!(upgrade.getItem() instanceof VaultUpgradeItem)) {
                return false;
            }
            this.access.setUpgrades(upgrades.with(id - MUTE_BUTTON, VaultMute.toggled(upgrade)));
            return true;
        }
        if (this.access != null && id == LOGISTICS_SEND_BUTTON) {
            return this.sendPackage();
        }
        if (this.access != null && (id >= LOGISTICS_CLEAR_BUTTON && id <= LOGISTICS_AUTO_PACK_BUTTON || id == LOGISTICS_AUTO_PACK_BACK_BUTTON
                || id == LOGISTICS_RECEIVE_BUTTON || id == LOGISTICS_AUTO_UNPACK_BUTTON || id == LOGISTICS_RECEIVE_WORN_BUTTON
                || id == LOGISTICS_WORN_AUTOMATION_BUTTON || id == LOGISTICS_REQUEST_SHOW_BUTTON || id == LOGISTICS_REQUEST_HIDE_BUTTON
                || isFilterButton(id - LOGISTICS_FILTER_OFFSET))) {
            return this.logisticsButton(id);
        }
        if (this.access != null && id == SMITHING_CLEAR_BUTTON) {
            if (!this.smithingOn()) {
                return false;
            }
            this.clearUpgradeInventory(this.smithingSlots);
            return true;
        }
        if (this.access != null && id >= CUTTING_RECIPE_BUTTON && id < COMPACTING_MOVE_BUTTON) {
            return this.selectCuttingRecipe(id - CUTTING_RECIPE_BUTTON);
        }
        if (this.access == null || id < 0 || id >= VaultUpgrades.SLOTS) {
            return false;
        }
        this.access.setUpgrades(this.access.upgrades().toggled(id));
        this.access.vaultChanged();
        return true;
    }
    //#endregion

    //#region // --- CRAFTING UPGRADE --- //
    public boolean craftingOn() {
        if (this.access == null) {
            final int slot = this.craftingUpgradeSlot();
            return slot >= 0 && this.isUpgradeOn(slot);
        }
        final VaultUpgrades upgrades = this.access.upgrades();
        final int slot = VaultCraftingUpgradeItem.slotIn(upgrades);
        return slot >= 0 && upgrades.isOn(slot);
    }

    private boolean craftingUsable() {
        return this.access == null ? this.craftingVisible && this.craftingOn() : this.craftingOn();
    }

    public void setCraftingVisible(final boolean visible) {
        this.craftingVisible = visible;
    }

    public int craftingUpgradeSlot() {
        for (int i = 0; i < VaultUpgrades.SLOTS; i++) {
            if (this.upgrade(i).getItem() instanceof VaultCraftingUpgradeItem) {
                return i;
            }
        }
        return -1;
    }

    public VaultCraftingData craftingData() {
        final int slot = this.craftingUpgradeSlot();
        return slot < 0 ? VaultCraftingData.DEFAULT : VaultCraftingUpgradeItem.data(this.upgrade(slot));
    }

    private void setCraftingData(final VaultCraftingData data) {
        final VaultUpgrades upgrades = this.access.upgrades();
        final int slot = VaultCraftingUpgradeItem.slotIn(upgrades);
        if (slot >= 0) {
            this.access.setUpgrades(upgrades.with(slot, VaultCraftingUpgradeItem.withData(upgrades.items().get(slot), data)));
            this.access.vaultChanged();
        }
    }

    private void updateCraftingResult() {
        if (!(this.player instanceof final ServerPlayer serverPlayer) || !(this.craftGrid instanceof final VaultCraftingGrid grid)) {
            return;
        }
        this.resultFor = grid.stored();
        this.resultWasOn = this.craftingOn();
        ItemStack result = ItemStack.EMPTY;
        if (this.resultWasOn) {
            final Level level = serverPlayer.level();
            final CraftingInput input = grid.asCraftInput();
            final Optional<RecipeHolder<CraftingRecipe>> found = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level, this.lastRecipe);
            if (found.isPresent()) {
                final RecipeHolder<CraftingRecipe> recipe = found.get();
                this.lastRecipe = recipe;
                if (this.craftResult.setRecipeUsed(level, serverPlayer, recipe)) {
                    final ItemStack assembled = recipe.value().assemble(input, level.registryAccess());
                    if (assembled.isItemEnabled(level.enabledFeatures())) {
                        result = assembled;
                    }
                }
            }
        }
        this.craftResult.setItem(0, result);
    }

    private void refillGrid(final List<ItemStack> before) {
        if (this.access == null || !this.craftingData().refill()) {
            return;
        }
        final VaultStorage storage = this.access.vaultStorage();
        for (int i = 0; i < before.size(); i++) {
            if (!before.get(i).isEmpty() && this.craftGrid.getItem(i).isEmpty()) {
                final List<VaultSources.Taken> from = new ArrayList<>();
                final ItemStack refill = VaultSources.take(storage, before.get(i), 1, from);
                if (!refill.isEmpty()) {
                    this.craftGrid.setItem(i, refill);
                    this.noteSources(this.craftGrid, i, from);
                }
            }
        }
    }

    private void noteSources(final Container container, final int slot, final List<VaultSources.Taken> from) {
        if (container instanceof final VaultUpgradeInventory inventory) {
            inventory.addSources(slot, from);
        }
    }

    private void clearCraftingGrid() {
        this.clearUpgradeInventory(this.craftGrid);
    }

    private void clearUpgradeInventory(final Container container) {
        final VaultStorage storage = this.access.vaultStorage();
        for (int i = 0; i < container.getContainerSize(); i++) {
            final ItemStack stack = container.getItem(i).copy();
            if (stack.isEmpty()) {
                continue;
            }
            if (container instanceof final VaultUpgradeInventory inventory) {
                for (final VaultSlotSource source : inventory.sources(i)) {
                    stack.shrink(VaultSources.putBack(storage, source.source(), stack.copyWithCount(Math.min(source.count(), stack.getCount()))));
                }
            }
            final ItemStack left = stack.copyWithCount(stack.getCount() - storage.insert(stack, stack.getCount(), false));
            container.setItem(i, ItemStack.EMPTY);
            if (!left.isEmpty()) {
                this.player.getInventory().placeItemBackInInventory(left);
            }
        }
        this.access.vaultChanged();
    }

    private boolean craftingButton(final int id) {
        if (!this.craftingOn()) {
            return false;
        }
        switch (id) {
            case CRAFTING_CLEAR_BUTTON -> this.clearCraftingGrid();
            case CRAFTING_TARGET_BUTTON -> this.setCraftingData(this.craftingData().toggledTarget());
            case CRAFTING_REFILL_BUTTON -> this.setCraftingData(this.craftingData().toggledRefill());
            default -> {
                return false;
            }
        }
        return true;
    }

    public void fillCraftingGrid(final List<Ingredient> ingredients, final boolean max) {
        if (this.access == null || !this.craftingOn() || ingredients.size() > this.craftGrid.getContainerSize()) {
            return;
        }
        this.clearCraftingGrid();
        final VaultStorage storage = this.access.vaultStorage();
        final ItemStack[] variants = new ItemStack[ingredients.size()];
        for (int i = 0; i < ingredients.size(); i++) {
            final Ingredient ingredient = ingredients.get(i);
            if (ingredient.isEmpty()) {
                continue;
            }
            ItemStack found = ItemStack.EMPTY;
            for (final ItemStack stack : this.player.getInventory().items) {
                if (!stack.isEmpty() && ingredient.test(stack)) {
                    found = stack.copyWithCount(1);
                    break;
                }
            }
            if (found.isEmpty()) {
                found = VaultSources.find(storage, ingredient);
            }
            if (found.isEmpty()) {
                return;
            }
            variants[i] = found;
        }
        int sets = max ? Integer.MAX_VALUE : 1;
        for (final ItemStack variant : variants) {
            if (variant == null) {
                continue;
            }
            int uses = 0;
            for (final ItemStack other : variants) {
                if (other != null && ItemStack.isSameItemSameComponents(other, variant)) {
                    uses++;
                }
            }
            final int available = this.inventoryCount(variant) + VaultSources.count(storage, variant);
            sets = Math.min(sets, Math.min(variant.getMaxStackSize(), available / uses));
        }
        if (sets <= 0) {
            return;
        }
        for (int i = 0; i < variants.length; i++) {
            if (variants[i] == null) {
                continue;
            }
            int got = this.takeFromInventory(variants[i], sets);
            final List<VaultSources.Taken> from = new ArrayList<>();
            if (got < sets) {
                got += VaultSources.take(storage, variants[i], sets - got, from).getCount();
            }
            if (got > 0) {
                this.craftGrid.setItem(i, variants[i].copyWithCount(got));
                this.noteSources(this.craftGrid, i, from);
            }
        }
        this.access.vaultChanged();
    }

    private int inventoryCount(final ItemStack variant) {
        int count = 0;
        for (final ItemStack stack : this.player.getInventory().items) {
            if (ItemStack.isSameItemSameComponents(stack, variant)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    private int takeFromInventory(final ItemStack variant, final int amount) {
        int taken = 0;
        for (final ItemStack stack : this.player.getInventory().items) {
            if (taken >= amount) {
                break;
            }
            if (ItemStack.isSameItemSameComponents(stack, variant)) {
                final int take = Math.min(amount - taken, stack.getCount());
                stack.shrink(take);
                taken += take;
            }
        }
        return taken;
    }

    private ItemStack quickCraft(final Player player, final Slot slot) {
        if (!slot.mayPickup(player)) {
            return ItemStack.EMPTY;
        }
        final ItemStack stack = slot.getItem();
        if (stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        final ItemStack copy = stack.copy();
        stack.getItem().onCraftedBy(stack, player.level(), player);
        if (this.craftingData().shiftToVault()) {
            final VaultStorage storage = this.access.vaultStorage();
            if (storage.insert(stack, stack.getCount(), true) < stack.getCount()) {
                return ItemStack.EMPTY;
            }
            storage.insert(stack, stack.getCount(), false);
            stack.setCount(0);
            this.access.vaultChanged();
        } else if (!this.moveItemStackTo(stack, 0, PLAYER_SLOTS, true)) {
            return ItemStack.EMPTY;
        }
        slot.onQuickCraft(stack, copy);
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        if (stack.getCount() == copy.getCount()) {
            return ItemStack.EMPTY;
        }
        slot.onTake(player, stack);
        if (!stack.isEmpty()) {
            player.drop(stack, false);
        }
        return copy;
    }

    private class GridSlot extends Slot {
        GridSlot(final int index) {
            super(PortAVaultMenu.this.craftGrid, index, CRAFTING_GRID_X + (index % VaultCraftingGrid.SIZE) * 18,
                    CRAFTING_GRID_Y + (index / VaultCraftingGrid.SIZE) * 18);
        }

        @Override
        public boolean isActive() {
            return PortAVaultMenu.this.craftingUsable();
        }

        @Override
        public boolean mayPlace(final ItemStack stack) {
            return PortAVaultMenu.this.craftingUsable() && VaultStorage.canStore(stack);
        }

        @Override
        public boolean mayPickup(final Player player) {
            return PortAVaultMenu.this.craftingUsable();
        }
    }

    private class CraftResultSlot extends ResultSlot {
        CraftResultSlot() {
            super(PortAVaultMenu.this.player, PortAVaultMenu.this.craftGrid, PortAVaultMenu.this.craftResult, 0, CRAFTING_RESULT_X, CRAFTING_RESULT_Y);
        }

        @Override
        public boolean isActive() {
            return PortAVaultMenu.this.craftingUsable();
        }

        @Override
        public boolean mayPickup(final Player player) {
            return PortAVaultMenu.this.craftingUsable() && super.mayPickup(player);
        }

        @Override
        public void onTake(final Player player, final ItemStack stack) {
            final List<ItemStack> before = new ArrayList<>();
            for (int i = 0; i < PortAVaultMenu.this.craftGrid.getContainerSize(); i++) {
                before.add(PortAVaultMenu.this.craftGrid.getItem(i).copy());
            }
            super.onTake(player, stack);
            PortAVaultMenu.this.refillGrid(before);
        }
    }
    //#endregion

    //#region // --- CUTTING UPGRADE --- //
    public boolean cuttingOn() {
        if (this.access == null) {
            final int slot = this.cuttingUpgradeSlot();
            return slot >= 0 && this.isUpgradeOn(slot);
        }
        final VaultUpgrades upgrades = this.access.upgrades();
        final int slot = VaultCuttingUpgradeItem.slotIn(upgrades);
        return slot >= 0 && upgrades.isOn(slot);
    }

    private boolean cuttingUsable() {
        return this.access == null ? this.cuttingVisible && this.cuttingOn() : this.cuttingOn();
    }

    public void setCuttingVisible(final boolean visible) {
        this.cuttingVisible = visible;
    }

    public int cuttingUpgradeSlot() {
        for (int i = 0; i < VaultUpgrades.SLOTS; i++) {
            if (this.upgrade(i).getItem() instanceof VaultCuttingUpgradeItem) {
                return i;
            }
        }
        return -1;
    }

    public VaultCuttingData cuttingData() {
        final int slot = this.cuttingUpgradeSlot();
        return slot < 0 ? VaultCuttingData.DEFAULT : VaultCuttingUpgradeItem.data(this.upgrade(slot));
    }

    public ItemStack cuttingInput() {
        return this.cutInput.getItem(0);
    }

    private void setCuttingData(final VaultCuttingData data) {
        final VaultUpgrades upgrades = this.access.upgrades();
        final int slot = VaultCuttingUpgradeItem.slotIn(upgrades);
        if (slot >= 0) {
            this.access.setUpgrades(upgrades.with(slot, VaultCuttingUpgradeItem.withData(upgrades.items().get(slot), data)));
            this.access.vaultChanged();
        }
    }

    @Nullable
    private VaultCutting.Option selectedCut() {
        final Optional<ResourceLocation> recipe = this.cuttingData().recipe();
        return recipe.isEmpty() ? null : VaultCutting.find(this.player.level(), this.cutInput.getItem(0), recipe.get());
    }

    private void updateCuttingResult() {
        if (!(this.player instanceof ServerPlayer) || !(this.cutInput instanceof final VaultCuttingInput input)) {
            return;
        }
        this.cutResultFor = input.stored();
        this.cutRecipeFor = this.cuttingData().recipe().orElse(null);
        this.cutWasOn = this.cuttingOn();
        final VaultCutting.Option option = this.cutWasOn ? this.selectedCut() : null;
        this.cutResult.setItem(0, option == null ? ItemStack.EMPTY : option.result().copy());
    }

    private boolean selectCuttingRecipe(final int index) {
        if (!this.cuttingOn()) {
            return false;
        }
        final List<VaultCutting.Option> options = VaultCutting.options(this.player.level(), this.cutInput.getItem(0));
        if (index < 0 || index >= options.size()) {
            return false;
        }
        this.setCuttingData(this.cuttingData().withRecipe(options.get(index).id()));
        this.updateCuttingResult();
        return true;
    }

    private boolean cuttingButton(final int id) {
        if (!this.cuttingOn()) {
            return false;
        }
        switch (id) {
            case CUTTING_CLEAR_BUTTON -> this.clearUpgradeInventory(this.cutInput);
            case CUTTING_TARGET_BUTTON -> this.setCuttingData(this.cuttingData().toggledTarget());
            case CUTTING_REFILL_BUTTON -> this.setCuttingData(this.cuttingData().toggledRefill());
            default -> {
                return false;
            }
        }
        return true;
    }

    private void finishCut(final Player player, final boolean extrasToVault) {
        if (this.access == null) {
            return;
        }
        final VaultCutting.Option option = this.selectedCut();
        final ItemStack before = this.cutInput.getItem(0).copyWithCount(1);
        this.cutInput.removeItem(0, 1);
        final VaultStorage storage = this.access.vaultStorage();
        if (option != null) {
            for (final ItemStack extra : VaultCutting.rollExtras(option, player.getRandom())) {
                final ItemStack left = extrasToVault ? extra.copyWithCount(extra.getCount() - storage.insert(extra, extra.getCount(), false)) : extra;
                if (!left.isEmpty()) {
                    player.getInventory().placeItemBackInInventory(left);
                }
            }
        }
        if (this.cutInput.getItem(0).isEmpty() && !before.isEmpty() && this.cuttingData().refill()) {
            final List<VaultSources.Taken> from = new ArrayList<>();
            final ItemStack refill = VaultSources.take(storage, before, before.getMaxStackSize(), from);
            if (!refill.isEmpty()) {
                this.cutInput.setItem(0, refill);
                this.noteSources(this.cutInput, 0, from);
            }
        }
        this.access.vaultChanged();
        this.updateCuttingResult();
        final long now = player.level().getGameTime();
        if (now != this.lastCutTick) {
            this.lastCutTick = now;
            this.cutCount++;
        }
    }

    private ItemStack quickCut(final Player player, final Slot slot) {
        if (!slot.mayPickup(player)) {
            return ItemStack.EMPTY;
        }
        final ItemStack stack = slot.getItem();
        if (stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        final ItemStack copy = stack.copy();
        final boolean toVault = this.cuttingData().shiftToVault();
        if (toVault) {
            final VaultStorage storage = this.access.vaultStorage();
            if (storage.insert(stack, stack.getCount(), true) < stack.getCount()) {
                return ItemStack.EMPTY;
            }
            storage.insert(stack, stack.getCount(), false);
            stack.setCount(0);
        } else if (!this.moveItemStackTo(stack, 0, PLAYER_SLOTS, true)) {
            return ItemStack.EMPTY;
        }
        copy.onCraftedBy(player.level(), player, copy.getCount());
        if (!stack.isEmpty()) {
            player.drop(stack.copy(), false);
        }
        slot.set(ItemStack.EMPTY);
        this.finishCut(player, toVault);
        return copy;
    }

    public void fillCutting(final ResourceLocation id, final boolean max) {
        if (this.access == null || !this.cuttingOn()) {
            return;
        }
        final Optional<RecipeHolder<?>> holder = this.player.level().getRecipeManager().byKey(id);
        if (holder.isEmpty() || holder.get().value().getIngredients().isEmpty()) {
            return;
        }
        final Ingredient ingredient = holder.get().value().getIngredients().get(0);
        this.clearUpgradeInventory(this.cutInput);
        final VaultStorage storage = this.access.vaultStorage();
        ItemStack variant = ItemStack.EMPTY;
        for (final ItemStack stack : this.player.getInventory().items) {
            if (!stack.isEmpty() && ingredient.test(stack)) {
                variant = stack.copyWithCount(1);
                break;
            }
        }
        if (variant.isEmpty()) {
            variant = VaultSources.find(storage, ingredient);
        }
        if (variant.isEmpty()) {
            return;
        }
        final int wanted = max ? variant.getMaxStackSize() : 1;
        int got = this.takeFromInventory(variant, wanted);
        final List<VaultSources.Taken> from = new ArrayList<>();
        if (got < wanted) {
            got += VaultSources.take(storage, variant, wanted - got, from).getCount();
        }
        if (got > 0) {
            this.cutInput.setItem(0, variant.copyWithCount(got));
            this.noteSources(this.cutInput, 0, from);
        }
        this.setCuttingData(this.cuttingData().withRecipe(id));
        this.access.vaultChanged();
        this.updateCuttingResult();
    }

    //#region // --- COMPACTING UPGRADE --- //
    public boolean compactingOn() {
        if (this.access == null) {
            final int slot = this.compactingUpgradeSlot();
            return slot >= 0 && this.isUpgradeOn(slot);
        }
        final VaultUpgrades upgrades = this.access.upgrades();
        final int slot = VaultCompactingUpgradeItem.slotIn(upgrades);
        return slot >= 0 && upgrades.isOn(slot);
    }

    public void setCompactingVisible(final boolean visible) {
        this.compactingVisible = visible;
    }

    public int compactingUpgradeSlot() {
        for (int i = 0; i < VaultUpgrades.SLOTS; i++) {
            if (this.upgrade(i).getItem() instanceof VaultCompactingUpgradeItem) {
                return i;
            }
        }
        return -1;
    }

    public VaultCompactingData compactingData() {
        final int slot = this.compactingUpgradeSlot();
        return slot < 0 ? VaultCompactingData.DEFAULT : VaultCompactingUpgradeItem.data(this.upgrade(slot));
    }

    private void setCompactingData(final VaultCompactingData data) {
        final VaultUpgrades upgrades = this.access.upgrades();
        final int slot = VaultCompactingUpgradeItem.slotIn(upgrades);
        if (slot >= 0) {
            this.access.setUpgrades(upgrades.with(slot, VaultCompactingUpgradeItem.withData(upgrades.items().get(slot), data)));
            this.access.vaultChanged();
        }
    }

    private boolean compactingButton(final int id) {
        if (!this.compactingOn()) {
            return false;
        }
        final VaultCompactingData data = this.compactingData();
        if (isFilterButton(id)) {
            return this.filterButton(FilterTarget.COMPACTING, id);
        }
        switch (id) {
            case COMPACTING_TWO_BUTTON -> this.setCompactingData(data.toggledTwoByTwoOnly());
            case COMPACTING_REVERSIBLE_BUTTON -> this.setCompactingData(data.toggledOnlyReversible());
            case COMPACTING_AUTO_BUTTON -> this.setCompactingData(data.cycledAuto(false));
            case COMPACTING_AUTO_BACK_BUTTON -> this.setCompactingData(data.cycledAuto(true));
            case COMPACTING_NOW_BUTTON -> {
                if (data.auto() != VaultCompactingData.Auto.OFF) {
                    return false;
                }
                VaultCompacting.compactAll(this.access, this.player.level());
                this.access.vaultChanged();
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    public int compactions() {
        return this.compactions.get();
    }

    public int cuts() {
        return this.cuts.get();
    }
    //#endregion

    //#region // --- FILTER LISTS --- //
    private static boolean isFilterButton(final int id) {
        return id >= COMPACTING_CONFIRM_BUTTON && id <= COMPACTING_BOX_BUTTON
                || id >= COMPACTING_REMOVE_BUTTON && id < COMPACTING_REMOVE_BUTTON + VaultCompactingData.FILTERS
                || id >= COMPACTING_MOVE_BUTTON && id < COMPACTING_EDIT_BUTTON + VaultCompactingData.FILTERS;
    }

    public List<ItemStack> filters(final FilterTarget target) {
        final ItemContainerContents filters = switch (target) {
            case COMPACTING -> this.compactingData().filters();
            case PROCESSING -> this.processingData().filters();
            case FEEDING -> this.processingData().feedFilters();
            case LOGISTICS -> this.logisticsData().filters();
        };
        return filters.nonEmptyStream().map(ItemStack::copy).toList();
    }

    private void setFilters(final FilterTarget target, final List<ItemStack> filters) {
        final ItemContainerContents contents = ItemContainerContents.fromItems(filters);
        switch (target) {
            case COMPACTING -> this.setCompactingData(this.compactingData().withFilters(contents));
            case PROCESSING -> this.setProcessingData(this.processingData().withFilters(contents));
            case FEEDING -> this.setProcessingData(this.processingData().withFeedFilters(contents));
            case LOGISTICS -> this.setLogisticsData(this.logisticsData().withFilters(contents));
        }
    }

    private boolean filterButton(final FilterTarget target, final int id) {
        if (target != this.pendingTarget) {
            this.settlePendingFilter();
            this.pendingTarget = target;
        }
        if (id >= COMPACTING_EDIT_BUTTON) {
            return this.editFilter(target, id - COMPACTING_EDIT_BUTTON);
        }
        if (id >= COMPACTING_MOVE_BUTTON) {
            return this.moveFilter(target, (id - COMPACTING_MOVE_BUTTON) / 4, (id - COMPACTING_MOVE_BUTTON) % 4);
        }
        if (id >= COMPACTING_REMOVE_BUTTON) {
            return this.removeFilter(target, id - COMPACTING_REMOVE_BUTTON);
        }
        return switch (id) {
            case COMPACTING_CONFIRM_BUTTON -> this.confirmFilter(target);
            case COMPACTING_BOX_BUTTON -> this.swapPendingFilter();
            case COMPACTING_CLEAR_BUTTON -> {
                for (final ItemStack filter : this.filters(target)) {
                    this.player.getInventory().placeItemBackInInventory(filter);
                }
                if (!this.pendingFilter.getItem(0).isEmpty()) {
                    this.player.getInventory().placeItemBackInInventory(this.pendingFilter.removeItemNoUpdate(0));
                }
                this.editingFilter = -1;
                this.setFilters(target, List.of());
                yield true;
            }
            default -> false;
        };
    }

    private void settlePendingFilter() {
        if (this.pendingFilter.getItem(0).isEmpty()) {
            this.editingFilter = -1;
        } else if (this.editingFilter >= 0) {
            this.confirmFilter(this.pendingTarget);
        } else {
            this.player.getInventory().placeItemBackInInventory(this.pendingFilter.removeItemNoUpdate(0));
        }
    }

    public ItemStack pendingFilter() {
        return this.pendingFilter.getItem(0);
    }

    public ItemStack pendingFilter(final FilterTarget target) {
        final FilterTarget[] targets = FilterTarget.values();
        return targets[Math.floorMod(this.pendingTargetSlot.get(), targets.length)] == target ? this.pendingFilter.getItem(0) : ItemStack.EMPTY;
    }

    private boolean swapPendingFilter() {
        final ItemStack carried = this.getCarried();
        final ItemStack pending = this.pendingFilter.getItem(0);
        if (carried.isEmpty() && !pending.isEmpty()) {
            this.setCarried(this.pendingFilter.removeItemNoUpdate(0));
            return true;
        }
        if (!(carried.getItem() instanceof FilterItem)) {
            return false;
        }
        if (pending.isEmpty()) {
            this.pendingFilter.setItem(0, carried.split(1));
            this.setCarried(carried);
            return true;
        }
        if (carried.getCount() != 1) {
            return false;
        }
        this.pendingFilter.setItem(0, carried);
        this.setCarried(pending);
        return true;
    }

    private boolean editFilter(final FilterTarget target, final int index) {
        final List<ItemStack> filters = new ArrayList<>(this.filters(target));
        if (index < 0 || index >= filters.size() || !this.pendingFilter.getItem(0).isEmpty()) {
            return false;
        }
        this.pendingFilter.setItem(0, filters.remove(index));
        this.editingFilter = index;
        this.setFilters(target, filters);
        return true;
    }

    private boolean confirmFilter(final FilterTarget target) {
        final List<ItemStack> filters = new ArrayList<>(this.filters(target));
        final int at = this.editingFilter;
        this.editingFilter = -1;
        if (this.pendingFilter.getItem(0).isEmpty() || filters.size() >= VaultCompactingData.FILTERS) {
            return true;
        }
        filters.add(at < 0 ? filters.size() : Math.min(at, filters.size()), this.pendingFilter.removeItemNoUpdate(0));
        this.setFilters(target, filters);
        return true;
    }

    private boolean moveFilter(final FilterTarget target, final int index, final int move) {
        final List<ItemStack> filters = new ArrayList<>(this.filters(target));
        if (index < 0 || index >= filters.size()) {
            return false;
        }
        final ItemStack filter = filters.remove(index);
        final int to = switch (move) {
            case MOVE_UP -> Math.max(0, index - 1);
            case MOVE_DOWN -> Math.min(filters.size(), index + 1);
            case MOVE_TOP -> 0;
            default -> filters.size();
        };
        filters.add(to, filter);
        this.setFilters(target, filters);
        return true;
    }

    private boolean removeFilter(final FilterTarget target, final int index) {
        final List<ItemStack> filters = new ArrayList<>(this.filters(target));
        if (index < 0 || index >= filters.size()) {
            return false;
        }
        this.player.getInventory().placeItemBackInInventory(filters.remove(index));
        this.setFilters(target, filters);
        return true;
    }
    //#endregion

    //#region // --- PROCESSING UPGRADE --- //
    public boolean processingOn() {
        if (this.access == null) {
            final int slot = this.processingUpgradeSlot();
            return slot >= 0 && this.isUpgradeOn(slot);
        }
        final VaultUpgrades upgrades = this.access.upgrades();
        final int slot = VaultProcessingUpgradeItem.slotIn(upgrades);
        return slot >= 0 && upgrades.isOn(slot);
    }

    private boolean processingUsable() {
        return this.access == null ? this.processingVisible && this.processingOn() : this.processingOn();
    }

    public void setProcessingVisible(final boolean visible) {
        this.processingVisible = visible;
    }

    public int processingUpgradeSlot() {
        for (int i = 0; i < VaultUpgrades.SLOTS; i++) {
            if (this.upgrade(i).getItem() instanceof VaultProcessingUpgradeItem) {
                return i;
            }
        }
        return -1;
    }

    public VaultProcessingData processingData() {
        final int slot = this.processingUpgradeSlot();
        return slot < 0 ? VaultProcessingData.DEFAULT : VaultProcessingUpgradeItem.data(this.upgrade(slot));
    }

    private void setProcessingData(final VaultProcessingData data) {
        final VaultUpgrades upgrades = this.access.upgrades();
        final int slot = VaultProcessingUpgradeItem.slotIn(upgrades);
        if (slot >= 0) {
            this.access.setUpgrades(upgrades.with(slot, VaultProcessingUpgradeItem.withData(upgrades.items().get(slot), data)));
            this.access.vaultChanged();
        }
    }

    private boolean processingButton(final int id) {
        if (!this.processingOn()) {
            return false;
        }
        switch (id) {
            case PROCESSING_AUTO_BUTTON -> this.setProcessingData(this.processingData().cycledAutomation(false));
            case PROCESSING_AUTO_BACK_BUTTON -> this.setProcessingData(this.processingData().cycledAutomation(true));
            case PROCESSING_FEED_BUTTON -> this.setProcessingData(this.processingData().toggledAutoFeed());
            case PROCESSING_FUEL_BUTTON -> this.setProcessingData(this.processingData().toggledRefillFuel());
            default -> {
                return id >= FEEDING_FILTER_OFFSET ? this.filterButton(FilterTarget.FEEDING, id - FEEDING_FILTER_OFFSET)
                        : this.filterButton(FilterTarget.PROCESSING, id - PROCESSING_FILTER_OFFSET);
            }
        }
        return true;
    }

    private void payOutExperience(final Player player) {
        final VaultProcessingData data = this.processingData();
        if (this.access == null || data.xp() <= 0 || !(player.level() instanceof final ServerLevel level)) {
            return;
        }
        VaultProcessing.award(level, player.position(), data.xp());
        this.setProcessingData(data.withProgress(data.cook(), data.cookTotal(), data.burn(), data.burnTotal(), 0));
    }

    private class ProcessingSlot extends Slot {
        private final int index;

        ProcessingSlot(final int index, final int x, final int y) {
            super(PortAVaultMenu.this.processingSlots, index, x, y);
            this.index = index;
        }

        @Override
        public boolean isActive() {
            return PortAVaultMenu.this.processingUsable();
        }

        @Override
        public boolean mayPlace(final ItemStack stack) {
            if (!PortAVaultMenu.this.processingUsable() || !VaultStorage.canStore(stack)) {
                return false;
            }
            return switch (this.index) {
                case VaultProcessingData.INPUT -> VaultProcessing.find(PortAVaultMenu.this.player.level(), stack.copyWithCount(1)) != null;
                case VaultProcessingData.FUEL -> VaultProcessing.isFuel(stack) || stack.is(net.minecraft.world.item.Items.BUCKET);
                default -> false;
            };
        }

        @Override
        public boolean mayPickup(final Player player) {
            return PortAVaultMenu.this.processingUsable();
        }

        @Override
        public void onTake(final Player player, final ItemStack stack) {
            if (this.index == VaultProcessingData.OUTPUT) {
                stack.onCraftedBy(player.level(), player, stack.getCount());
                PortAVaultMenu.this.payOutExperience(player);
            }
            super.onTake(player, stack);
        }
    }
    //#endregion

    //#region // --- LOGISTICS UPGRADE --- //
    public boolean logisticsOn() {
        if (this.access == null) {
            final int slot = this.logisticsUpgradeSlot();
            return slot >= 0 && this.isUpgradeOn(slot);
        }
        return VaultLogisticsUpgradeItem.active(this.access.upgrades());
    }

    public int logisticsUpgradeSlot() {
        for (int i = 0; i < VaultUpgrades.SLOTS; i++) {
            if (this.upgrade(i).getItem() instanceof VaultLogisticsUpgradeItem) {
                return i;
            }
        }
        return -1;
    }

    public String logisticsAddress() {
        return this.logisticsData().address();
    }

    public VaultLogisticsData logisticsData() {
        final int slot = this.logisticsUpgradeSlot();
        return slot < 0 ? VaultLogisticsData.DEFAULT : VaultLogisticsUpgradeItem.data(this.upgrade(slot));
    }

    private void setLogisticsData(final VaultLogisticsData data) {
        final VaultUpgrades upgrades = this.access.upgrades();
        final int slot = VaultLogisticsUpgradeItem.slotIn(upgrades);
        if (slot >= 0) {
            this.access.setUpgrades(upgrades.with(slot, VaultLogisticsUpgradeItem.withData(upgrades.items().get(slot), data)));
            this.access.vaultChanged();
        }
    }

    private boolean logisticsButton(final int id) {
        if (!this.logisticsOn() || isAutomationButton(id) && this.wornAutomationBlocked()) {
            return false;
        }
        switch (id) {
            case LOGISTICS_REQUEST_SHOW_BUTTON -> {
                this.requestVisible = true;
                this.requestTicks = this.access instanceof PortAVaultBlockEntity ? 0 : REQUEST_INTERVAL;
                if (this.player instanceof final ServerPlayer serverPlayer) {
                    this.holdWornRequests(serverPlayer);
                }
            }
            case LOGISTICS_REQUEST_HIDE_BUTTON -> this.requestVisible = false;
            case LOGISTICS_WORN_AUTOMATION_BUTTON -> this.setLogisticsData(this.logisticsData().toggledWornAutomation());
            case LOGISTICS_CLEAR_BUTTON -> this.clearUpgradeInventory(this.packingSlots);
            case LOGISTICS_RECEIVE_BUTTON -> this.setLogisticsData(this.logisticsData().toggledReceive());
            case LOGISTICS_AUTO_UNPACK_BUTTON -> this.setLogisticsData(this.logisticsData().toggledAutoUnpack());
            case LOGISTICS_RECEIVE_WORN_BUTTON -> this.setLogisticsData(this.logisticsData().toggledReceiveWorn());
            case LOGISTICS_AUTO_SEND_BUTTON -> this.setLogisticsData(this.logisticsData().toggledAutoSend());
            case LOGISTICS_AUTO_PACK_BUTTON -> this.setLogisticsData(this.logisticsData().cycledListen(false));
            case LOGISTICS_AUTO_PACK_BACK_BUTTON -> this.setLogisticsData(this.logisticsData().cycledListen(true));
            default -> {
                return this.filterButton(FilterTarget.LOGISTICS, id - LOGISTICS_FILTER_OFFSET);
            }
        }
        return true;
    }

    public int frogTarget() {
        return this.frogTargetSlot.get();
    }

    public static boolean isAutomationButton(final int id) {
        return id == LOGISTICS_RECEIVE_BUTTON || id == LOGISTICS_AUTO_SEND_BUTTON || id == LOGISTICS_AUTO_PACK_BUTTON || id == LOGISTICS_AUTO_PACK_BACK_BUTTON
                || id == LOGISTICS_RECEIVE_WORN_BUTTON;
    }

    public boolean wornAutomationBlocked() {
        return this.frogTarget() == FROG_WORN && !this.logisticsData().wornAutomation();
    }

    @Nullable
    private Object clientScreen;

    public void setClientScreen(final Object screen) {
        this.clientScreen = screen;
    }

    @Nullable
    public Object clientScreen() {
        return this.clientScreen;
    }

    // * On the client, only while the panel is showing
    private boolean logisticsUsable() {
        return this.access == null ? this.logisticsVisible && this.logisticsOn() : this.logisticsOn();
    }

    public void setLogisticsVisible(final boolean visible) {
        this.logisticsVisible = visible;
    }

    // * Packs whatever is in the packing slots and hands it to the frog
    private boolean sendPackage() {
        if (!this.logisticsOn() || !(this.player instanceof final ServerPlayer serverPlayer)) {
            return false;
        }
        if (this.packingSlots.isEmpty()) {
            return false;
        }
        // * Refused with nowhere on the network to go
        final String problem = VaultLogistics.sendByHand(this.access, serverPlayer.level());
        PacketDistributor.sendToPlayer(serverPlayer, new PortAVaultPackets.SendResult(this.containerId, problem == null ? "" : problem));
        return problem == null || VaultLogistics.WAITING.equals(problem);
    }

    public boolean packingEmpty() {
        return this.packingSlots.isEmpty();
    }

    private void refuse(final ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new PortAVaultPackets.Refused(this.containerId));
    }

    public void setFrogAddress(final String address, final boolean own) {
        if (this.access == null || address.length() > VaultLogisticsData.MAX_ADDRESS) {
            return;
        }
        final VaultUpgrades upgrades = this.access.upgrades();
        final int slot = VaultLogisticsUpgradeItem.slotIn(upgrades);
        if (slot < 0 || !upgrades.isOn(slot)) {
            return;
        }
        final ItemStack upgrade = upgrades.items().get(slot);
        final VaultLogisticsData data = VaultLogisticsUpgradeItem.data(upgrade);
        this.access.setUpgrades(upgrades.with(slot, VaultLogisticsUpgradeItem.withData(upgrade, own ? data.withOwnAddress(address) : data.withAddress(address))));
    }
    //#endregion

    //#region // --- SMITHING UPGRADE --- //
    public boolean smithingOn() {
        if (this.access == null) {
            final int slot = this.smithingUpgradeSlot();
            return slot >= 0 && this.isUpgradeOn(slot);
        }
        final VaultUpgrades upgrades = this.access.upgrades();
        final int slot = VaultSmithingUpgradeItem.slotIn(upgrades);
        return slot >= 0 && upgrades.isOn(slot);
    }

    private boolean smithingUsable(final boolean anvilPage) {
        return this.access == null ? this.smithingVisible && this.anvilPage == anvilPage && this.smithingOn() : this.smithingOn();
    }

    public void setSmithingVisible(final boolean visible, final boolean anvilPage) {
        this.smithingVisible = visible;
        this.anvilPage = anvilPage;
    }

    public int smithingUpgradeSlot() {
        for (int i = 0; i < VaultUpgrades.SLOTS; i++) {
            if (this.upgrade(i).getItem() instanceof VaultSmithingUpgradeItem) {
                return i;
            }
        }
        return -1;
    }

    public int anvilCost() {
        return this.anvilCostSlot.get();
    }

    public ItemStack anvilInput() {
        return this.smithingSlots.getItem(VaultSmithingData.LEFT);
    }

    private VaultSmithing.Anvil anvil() {
        if (this.anvil == null) {
            this.anvil = new VaultSmithing.Anvil(this.player.getInventory());
        }
        return this.anvil;
    }

    private VaultSmithing.Table table() {
        if (this.table == null) {
            this.table = new VaultSmithing.Table(this.player.getInventory());
        }
        return this.table;
    }

    private void updateSmithingResults() {
        if (!(this.player instanceof ServerPlayer) || !(this.smithingSlots instanceof final VaultSmithingSlots slots)) {
            return;
        }
        this.smithingFor = slots.stored();
        this.smithingWasOn = this.smithingOn();
        if (!this.smithingWasOn) {
            this.anvilResult.setItem(0, ItemStack.EMPTY);
            this.smithResult.setItem(0, ItemStack.EMPTY);
            this.anvilCost = 0;
            return;
        }
        final ItemStack left = slots.getItem(VaultSmithingData.LEFT);
        if (!ItemStack.isSameItemSameComponents(left, this.nameFor)) {
            this.nameFor = left.copy();
            this.itemName = left.isEmpty() ? "" : left.getHoverName().getString();
        }
        final VaultSmithing.Anvil anvil = this.anvil();
        anvil.setItemName(this.itemName);
        anvil.getSlot(AnvilMenu.INPUT_SLOT).set(left.copy());
        anvil.getSlot(AnvilMenu.ADDITIONAL_SLOT).set(slots.getItem(VaultSmithingData.RIGHT).copy());
        this.anvilResult.setItem(0, anvil.getSlot(AnvilMenu.RESULT_SLOT).getItem().copy());
        this.anvilCost = anvil.getCost();
        final VaultSmithing.Table table = this.table();
        table.getSlot(SmithingMenu.TEMPLATE_SLOT).set(slots.getItem(VaultSmithingData.TEMPLATE).copy());
        table.getSlot(SmithingMenu.BASE_SLOT).set(slots.getItem(VaultSmithingData.BASE).copy());
        table.getSlot(SmithingMenu.ADDITIONAL_SLOT).set(slots.getItem(VaultSmithingData.ADDITION).copy());
        this.smithResult.setItem(0, table.getSlot(SmithingMenu.RESULT_SLOT).getItem().copy());
    }

    public void renameAnvil(final String name) {
        if (this.access == null || !this.smithingOn() || name.length() > AnvilMenu.MAX_NAME_LENGTH) {
            return;
        }
        this.itemName = name;
        this.updateSmithingResults();
    }

    private boolean smithingMayPickup(final Player player, final boolean anvilPage, final boolean hasItem) {
        if (!hasItem || !this.smithingUsable(anvilPage)) {
            return false;
        }
        if (this.access == null) {
            final int cost = this.anvilCost();
            return !anvilPage || (player.getAbilities().instabuild || player.experienceLevel >= cost) && cost > 0;
        }
        this.updateSmithingResults();
        return anvilPage ? this.anvil().getSlot(AnvilMenu.RESULT_SLOT).mayPickup(player) : this.table().getSlot(SmithingMenu.RESULT_SLOT).mayPickup(player);
    }

    private void finishSmithing(final Player player, final ItemStack taken, final boolean anvilPage) {
        if (this.access == null) {
            return;
        }
        this.updateSmithingResults();
        if (anvilPage) {
            final VaultSmithing.Anvil anvil = this.anvil();
            anvil.getSlot(AnvilMenu.RESULT_SLOT).onTake(player, taken);
            final ItemStack left = anvil.getSlot(AnvilMenu.INPUT_SLOT).getItem().copy();
            final ItemStack right = anvil.getSlot(AnvilMenu.ADDITIONAL_SLOT).getItem().copy();
            this.smithingSlots.setItem(VaultSmithingData.LEFT, left);
            this.smithingSlots.setItem(VaultSmithingData.RIGHT, right);
            this.playAtVault(SoundEvents.ANVIL_USE);
        } else {
            final VaultSmithing.Table table = this.table();
            table.getSlot(SmithingMenu.RESULT_SLOT).onTake(player, taken);
            final ItemStack template = table.getSlot(SmithingMenu.TEMPLATE_SLOT).getItem().copy();
            final ItemStack base = table.getSlot(SmithingMenu.BASE_SLOT).getItem().copy();
            final ItemStack addition = table.getSlot(SmithingMenu.ADDITIONAL_SLOT).getItem().copy();
            this.smithingSlots.setItem(VaultSmithingData.TEMPLATE, template);
            this.smithingSlots.setItem(VaultSmithingData.BASE, base);
            this.smithingSlots.setItem(VaultSmithingData.ADDITION, addition);
            this.playAtVault(SoundEvents.SMITHING_TABLE_USE);
        }
        this.access.vaultChanged();
        this.updateSmithingResults();
    }

    private void playAtVault(final SoundEvent sound) {
        final Vec3 at = this.access instanceof final PortAVaultBlockEntity vault ? Vec3.atCenterOf(vault.getBlockPos()) : this.player.position();
        this.player.level().playSound(null, at.x, at.y, at.z, sound, SoundSource.BLOCKS, 1.0F, this.player.level().random.nextFloat() * 0.1F + 0.9F);
    }

    private ItemStack quickSmith(final Player player, final SmithingResultSlot slot) {
        if (!slot.mayPickup(player)) {
            return ItemStack.EMPTY;
        }
        final ItemStack stack = slot.getItem();
        final ItemStack copy = stack.copy();
        if (!this.moveItemStackTo(stack, 0, PLAYER_SLOTS, true)) {
            return ItemStack.EMPTY;
        }
        if (!stack.isEmpty()) {
            player.drop(stack.copy(), false);
        }
        slot.set(ItemStack.EMPTY);
        this.finishSmithing(player, copy, slot.anvilPage);
        return copy;
    }

    private class PackingSlot extends Slot {
        PackingSlot(final int index, final int x, final int y) {
            super(PortAVaultMenu.this.packingSlots, index, x, y);
        }

        @Override
        public boolean isActive() {
            return PortAVaultMenu.this.logisticsUsable();
        }

        @Override
        public boolean mayPlace(final ItemStack stack) {
            return PortAVaultMenu.this.logisticsUsable() && VaultLogistics.canPack(stack);
        }

        @Override
        public boolean mayPickup(final Player player) {
            return PortAVaultMenu.this.logisticsUsable();
        }
    }

    private class SmithingInputSlot extends Slot {
        private final int input;
        private final boolean anvilPage;

        SmithingInputSlot(final int index, final int x, final int y, final boolean anvilPage) {
            super(PortAVaultMenu.this.smithingSlots, index, x, y);
            this.input = index;
            this.anvilPage = anvilPage;
        }

        @Override
        public boolean isActive() {
            return PortAVaultMenu.this.smithingUsable(this.anvilPage);
        }

        @Override
        public boolean mayPlace(final ItemStack stack) {
            return PortAVaultMenu.this.smithingUsable(this.anvilPage) && VaultStorage.canStore(stack)
                    && (this.anvilPage || PortAVaultMenu.this.table().getSlot(this.input - VaultSmithingData.TEMPLATE).mayPlace(stack));
        }

        @Override
        public boolean mayPickup(final Player player) {
            return PortAVaultMenu.this.smithingUsable(this.anvilPage);
        }
    }

    private class SmithingResultSlot extends Slot {
        private final boolean anvilPage;

        SmithingResultSlot(final ResultContainer result, final int x, final int y, final boolean anvilPage) {
            super(result, 0, x, y);
            this.anvilPage = anvilPage;
        }

        @Override
        public boolean isActive() {
            return PortAVaultMenu.this.smithingUsable(this.anvilPage);
        }

        @Override
        public boolean mayPlace(final ItemStack stack) {
            return false;
        }

        @Override
        public boolean mayPickup(final Player player) {
            return PortAVaultMenu.this.smithingMayPickup(player, this.anvilPage, this.hasItem());
        }

        @Override
        public void onTake(final Player player, final ItemStack stack) {
            PortAVaultMenu.this.finishSmithing(player, stack, this.anvilPage);
            super.onTake(player, stack);
        }
    }
    //#endregion

    private class CutInputSlot extends Slot {
        CutInputSlot() {
            super(PortAVaultMenu.this.cutInput, 0, CUTTING_INPUT_X, CUTTING_INPUT_Y);
        }

        @Override
        public boolean isActive() {
            return PortAVaultMenu.this.cuttingUsable();
        }

        @Override
        public boolean mayPlace(final ItemStack stack) {
            return PortAVaultMenu.this.cuttingUsable() && VaultStorage.canStore(stack);
        }

        @Override
        public boolean mayPickup(final Player player) {
            return PortAVaultMenu.this.cuttingUsable();
        }
    }

    private class CutResultSlot extends Slot {
        CutResultSlot() {
            super(PortAVaultMenu.this.cutResult, 0, CUTTING_RESULT_X, CUTTING_RESULT_Y);
        }

        @Override
        public boolean isActive() {
            return PortAVaultMenu.this.cuttingUsable();
        }

        @Override
        public boolean mayPlace(final ItemStack stack) {
            return false;
        }

        @Override
        public boolean mayPickup(final Player player) {
            return PortAVaultMenu.this.cuttingUsable() && this.hasItem();
        }

        @Override
        public void onTake(final Player player, final ItemStack stack) {
            stack.onCraftedBy(player.level(), player, stack.getCount());
            PortAVaultMenu.this.finishCut(player, false);
            super.onTake(player, stack);
        }
    }
    //#endregion

    public static void writeOpening(final RegistryFriendlyByteBuf buffer, final VaultAccess access, final Player player) {
        VaultContents.STREAM_CODEC.encode(buffer, access.vaultStorage().toContents());
        buffer.writeVarInt(access.vaultStorage().capacity());
        buffer.writeBoolean(access.isLocked());
        buffer.writeBoolean(access.mayAdministrate(player));
        ItemStack.OPTIONAL_LIST_STREAM_CODEC.encode(buffer, access.categories());
    }

    public VaultContents contents() {
        return this.contents;
    }

    public int capacity() {
        return this.capacity;
    }

    public boolean isLocked() {
        return this.locked;
    }

    public boolean isAdmin() {
        return this.admin;
    }

    public void receive(final VaultContents contents, final int capacity, final boolean locked, final List<ItemStack> categories) {
        this.contents = contents;
        this.capacity = capacity;
        this.locked = locked;
        this.categories = List.copyOf(categories);
    }

    //#region // --- CATEGORIES, EDITED LIKE THE STOCK KEEPER'S --- //
    public List<ItemStack> categories() {
        return this.categories;
    }

    public int editingCategory() {
        return this.editingCategory;
    }

    public boolean isEditingCategory() {
        return this.editingCategory != NOT_EDITING;
    }

    public enum CategoryAction {
        EDIT, CONFIRM, DELETE, MOVE_UP, MOVE_DOWN
    }

    public void handleCategory(final CategoryAction action, final int index, final boolean toEnd, final String name) {
        if (!this.admin) {
            return;
        }
        final List<ItemStack> list = new ArrayList<>(this.access != null ? this.access.categories() : this.categories);
        final boolean valid = index >= 0 && index < list.size();
        switch (action) {
            case EDIT -> {
                if (this.isEditingCategory() || index != NEW_CATEGORY && !valid || index == NEW_CATEGORY && list.size() >= MAX_CATEGORIES) {
                    return;
                }
                this.editingCategory = index;
                if (valid) {
                    this.categoryEdit.setItem(0, list.remove(index));
                }
            }
            case CONFIRM -> {
                this.finishEditing(name);
                return;
            }
            case DELETE -> {
                if (this.isEditingCategory() || !valid) {
                    return;
                }
                final ItemStack filter = list.remove(index);
                if (this.access != null) {
                    this.player.getInventory().placeItemBackInInventory(filter);
                }
            }
            case MOVE_UP, MOVE_DOWN -> {
                if (this.isEditingCategory() || !valid) {
                    return;
                }
                final ItemStack moved = list.remove(index);
                final int target = action == CategoryAction.MOVE_UP ? (toEnd ? 0 : Math.max(0, index - 1))
                        : (toEnd ? list.size() : Math.min(list.size(), index + 1));
                list.add(target, moved);
            }
        }
        this.storeCategories(list);
    }

    private void finishEditing(@Nullable final String name) {
        if (!this.isEditingCategory()) {
            return;
        }
        final ItemStack filter = this.categoryEdit.removeItemNoUpdate(0);
        if (this.access != null && !this.access.canAccess(this.player)) {
            this.editingCategory = NOT_EDITING;
            if (!filter.isEmpty()) {
                this.player.getInventory().placeItemBackInInventory(filter);
            }
            return;
        }
        final List<ItemStack> list = new ArrayList<>(this.access != null ? this.access.categories() : this.categories);
        if (!filter.isEmpty()) {
            if (name != null) {
                final String trimmed = name.strip();
                if (trimmed.isEmpty()) {
                    filter.remove(DataComponents.CUSTOM_NAME);
                } else {
                    filter.set(DataComponents.CUSTOM_NAME, Component.literal(trimmed.substring(0, Math.min(trimmed.length(), MAX_CATEGORY_NAME))));
                }
            }
            list.add(this.editingCategory == NEW_CATEGORY ? list.size() : Math.min(this.editingCategory, list.size()), filter);
        }
        this.editingCategory = NOT_EDITING;
        this.storeCategories(list);
    }

    private void storeCategories(final List<ItemStack> list) {
        if (this.access != null) {
            this.access.setCategories(list);
            this.access.vaultChanged();
        } else {
            this.categories = List.copyOf(list);
        }
    }

    private class CategorySlot extends Slot {
        CategorySlot() {
            super(PortAVaultMenu.this.categoryEdit, 0, CATEGORY_SLOT_X, CATEGORY_SLOT_Y);
        }

        @Override
        public boolean isActive() {
            return PortAVaultMenu.this.isEditingCategory();
        }

        @Override
        public boolean mayPlace(final ItemStack stack) {
            return PortAVaultMenu.this.isEditingCategory() && stack.getItem() instanceof FilterItem;
        }

        @Override
        public boolean mayPickup(final Player player) {
            return PortAVaultMenu.this.isEditingCategory();
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }
    }
    //#endregion

    //#region // --- CLICKS FROM THE SCREEN --- //
    public enum Action {
        TAKE, TAKE_HALF, TAKE_TO_INVENTORY, INSERT_ALL, INSERT_ONE, TOGGLE_LOCK, SCROLL_OUT_ONE, SCROLL_OUT_TEN, SCROLL_IN_ONE, SCROLL_IN_TEN
    }

    public void handle(final ItemStack item, final Action action) {
        if (this.access == null) {
            return;
        }
        final VaultStorage storage = this.access.vaultStorage();
        final ItemStack carried = this.getCarried();
        switch (action) {
            case TAKE, TAKE_HALF -> {
                if (!carried.isEmpty() && !ItemStack.isSameItemSameComponents(carried, item)) {
                    this.insertCarried(storage, action == Action.TAKE ? carried.getCount() : 1);
                    break;
                }
                final int max = item.getMaxStackSize();
                final int available = Math.min(max, storage.countOf(item));
                final int wanted = action == Action.TAKE ? available : (available + 1) / 2;
                final int room = max - carried.getCount();
                final ItemStack taken = storage.extract(item, Math.min(wanted, room), false);
                if (!taken.isEmpty()) {
                    this.setCarried(carried.isEmpty() ? taken : carried.copyWithCount(carried.getCount() + taken.getCount()));
                }
            }
            case TAKE_TO_INVENTORY -> {
                final ItemStack taken = storage.extract(item, Math.min(item.getMaxStackSize(), storage.countOf(item)), false);
                if (!taken.isEmpty()) {
                    this.player.getInventory().add(taken);
                    if (!taken.isEmpty()) {
                        storage.insert(taken, taken.getCount(), false);
                    }
                }
            }
            case SCROLL_OUT_ONE, SCROLL_OUT_TEN -> {
                final ItemStack taken = storage.extract(item, Math.min(action == Action.SCROLL_OUT_TEN ? 10 : 1, storage.countOf(item)), false);
                if (!taken.isEmpty()) {
                    this.player.getInventory().add(taken);
                    if (!taken.isEmpty()) {
                        storage.insert(taken, taken.getCount(), false);
                    }
                }
            }
            case SCROLL_IN_ONE, SCROLL_IN_TEN -> {
                int left = action == Action.SCROLL_IN_TEN ? 10 : 1;
                final Inventory inventory = this.player.getInventory();
                for (int slot = Inventory.INVENTORY_SIZE - 1; slot >= 0 && left > 0; slot--) {
                    final ItemStack stack = inventory.getItem(slot);
                    if (stack.isEmpty() || !ItemStack.isSameItemSameComponents(stack, item)) {
                        continue;
                    }
                    final int inserted = storage.insert(stack, Math.min(left, stack.getCount()), false);
                    if (inserted <= 0) {
                        break;
                    }
                    stack.shrink(inserted);
                    left -= inserted;
                }
            }
            case INSERT_ALL -> this.insertCarried(storage, carried.getCount());
            case INSERT_ONE -> this.insertCarried(storage, 1);
            case TOGGLE_LOCK -> {
                if (this.access.mayAdministrate(this.player)) {
                    if (this.access.owner() == null) {
                        this.access.setOwner(this.player.getUUID());
                    }
                    this.access.setLocked(!this.access.isLocked());
                }
            }
        }
        this.access.vaultChanged();
        this.broadcastChanges();
    }

    private void insertCarried(final VaultStorage storage, final int amount) {
        final ItemStack carried = this.getCarried();
        final int inserted = storage.insert(carried, Math.min(amount, carried.getCount()), false);
        if (inserted > 0) {
            this.setCarried(carried.copyWithCount(carried.getCount() - inserted));
        }
    }
    //#endregion

    @Override
    public ItemStack quickMoveStack(final Player player, final int index) {
        if (this.access == null || index < 0 || index >= this.slots.size()) {
            return ItemStack.EMPTY;
        }
        final Slot slot = this.slots.get(index);
        final ItemStack stack = slot.getItem();
        if (index == CATEGORY_SLOT && !this.isEditingCategory()) {
            return ItemStack.EMPTY;
        }
        if (index == CRAFTING_RESULT_SLOT) {
            return this.quickCraft(player, slot);
        }
        if (index == CUTTING_RESULT_SLOT) {
            return this.quickCut(player, slot);
        }
        if (slot instanceof final SmithingResultSlot result) {
            return this.quickSmith(player, result);
        }
        if (index >= CRAFTING_GRID_SLOT && index < CRAFTING_RESULT_SLOT && !this.craftingUsable() || index == CUTTING_INPUT_SLOT && !this.cuttingUsable()
                || index >= PROCESSING_INPUT_SLOT && index <= PROCESSING_OUTPUT_SLOT && !this.processingUsable()
                || index >= ANVIL_LEFT_SLOT && index <= SMITHING_ADDITION_SLOT && !this.smithingOn()
                || index >= LOGISTICS_PACK_SLOT && index < LOGISTICS_PACK_SLOT + VaultLogisticsData.SLOTS && !this.logisticsOn()) {
            return ItemStack.EMPTY;
        }
        if (index == PROCESSING_OUTPUT_SLOT) {
            final ItemStack before = stack.copy();
            if (this.moveItemStackTo(stack, 0, PLAYER_SLOTS, true)) {
                slot.set(stack);
                slot.onTake(player, before.copyWithCount(before.getCount() - stack.getCount()));
            }
            return ItemStack.EMPTY;
        }
        if (index >= PLAYER_SLOTS) {
            if (this.moveItemStackTo(stack, 0, PLAYER_SLOTS, true)) {
                slot.set(stack);
            }
            return ItemStack.EMPTY;
        }
        if (this.isEditingCategory() && stack.getItem() instanceof FilterItem && this.moveItemStackTo(stack, CATEGORY_SLOT, CATEGORY_SLOT + 1, false)) {
            slot.setChanged();
            return ItemStack.EMPTY;
        }
        if (stack.getItem() instanceof VaultUpgradeItem && this.moveItemStackTo(stack, PLAYER_SLOTS, PLAYER_SLOTS + VaultUpgrades.SLOTS, false)) {
            slot.setChanged();
            return ItemStack.EMPTY;
        }
        final int inserted = this.access.vaultStorage().insert(stack, stack.getCount(), false);
        if (inserted > 0) {
            slot.set(stack.copyWithCount(stack.getCount() - inserted));
            this.access.vaultChanged();
        }
        return ItemStack.EMPTY;
    }

    @Override
    public void broadcastChanges() {
        if (this.craftGrid instanceof final VaultCraftingGrid grid
                && (!grid.stored().equals(this.resultFor) || this.craftingOn() != this.resultWasOn)) {
            this.updateCraftingResult();
        }
        if (this.cutInput instanceof final VaultCuttingInput input && (!input.stored().equals(this.cutResultFor)
                || !Objects.equals(this.cuttingData().recipe().orElse(null), this.cutRecipeFor) || this.cuttingOn() != this.cutWasOn)) {
            this.updateCuttingResult();
        }
        if (this.smithingSlots instanceof final VaultSmithingSlots slots && (!slots.stored().equals(this.smithingFor) || this.smithingOn() != this.smithingWasOn)) {
            this.updateSmithingResults();
        }
        super.broadcastChanges();
        if (this.access != null && this.player instanceof final ServerPlayer serverPlayer) {
            final VaultContents current = this.access.vaultStorage().toContents();
            final int capacity = this.access.vaultStorage().capacity();
            final boolean locked = this.access.isLocked();
            final List<ItemStack> categories = this.access.categories();
            if (!current.equals(this.contents) || capacity != this.capacity || locked != this.locked || !ItemStack.listMatches(categories, this.categories)) {
                this.contents = current;
                this.capacity = capacity;
                this.locked = locked;
                this.categories = List.copyOf(categories);
                PacketDistributor.sendToPlayer(serverPlayer, new PortAVaultPackets.Contents(this.containerId, current, capacity, locked, this.categories));
            }
            if (this.requestVisible && this.logisticsOn() && this.requestTicks-- <= 0) {
                this.requestTicks = REQUEST_INTERVAL;
                this.holdWornRequests(serverPlayer);
                final VaultRequests.Reach reach = VaultRequests.reach(serverPlayer.level(), this.access, serverPlayer);
                PacketDistributor.sendToPlayer(serverPlayer, new PortAVaultPackets.RequestStock(this.containerId, reach.status(),
                        VaultRequests.stock(serverPlayer.level(), reach)));
            }
        }
    }

    // --- REQUESTS --- //
    public void receiveRequestStock(final byte status, final List<BigItemStack> stock) {
        this.requestStatus = status;
        this.requestStock = List.copyOf(stock);
    }

    private void holdWornRequests(final ServerPlayer player) {
        if (!(this.access instanceof PortAVaultBlockEntity) && this.access.vaultKey() instanceof final ItemStack worn) {
            final ServerPlayer wearer = VaultLogistics.wearer(player.level(), worn);
            if (wearer != null) {
                VaultLogistics.holdWornRequests(wearer);
            }
        }
    }

    public byte requestStatus() {
        return this.requestStatus;
    }

    public List<BigItemStack> requestStock() {
        return this.requestStock;
    }

    public void requestPackages(final PackageOrderWithCrafts order) {
        if (this.access == null || !this.logisticsOn() || !(this.player instanceof final ServerPlayer serverPlayer)) {
            return;
        }
        this.holdWornRequests(serverPlayer);
        final String problem = VaultRequests.order(serverPlayer.level(), this.access, serverPlayer, order);
        if (problem == null || problem.equals("logistics_request_partial")) {
            VaultLogistics.logisticsSound(this.access, serverPlayer.level(), Vec3.atCenterOf(this.access instanceof final PortAVaultBlockEntity vault
                    ? vault.getBlockPos() : serverPlayer.blockPosition()), VaultLogistics.REQUEST_SOUND);
            if (this.access instanceof final PortAVaultBlockEntity vault) {
                VaultLogistics.linkEffect(this.access, serverPlayer.level(), VaultLogistics.frogBase(vault.getBlockPos()), null);
            } else {
                VaultLogistics.linkEffect(this.access, serverPlayer.level(), VaultLogistics.wornBase(serverPlayer), serverPlayer);
            }
        }
        if (problem != null && !problem.equals("logistics_request_partial")) {
            this.refuse(serverPlayer);
        }
        this.requestTicks = 0;
    }

    @Nullable
    public VaultAccess access() {
        return this.access;
    }

    public boolean isFor(@Nullable final VaultAccess access) {
        return this.access != null && access != null && this.access.vaultKey() == access.vaultKey();
    }

    @Override
    public boolean stillValid(final Player player) {
        return this.access == null || this.access.canAccess(player);
    }
}
