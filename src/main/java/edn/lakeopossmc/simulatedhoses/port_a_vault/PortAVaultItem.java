package edn.lakeopossmc.simulatedhoses.port_a_vault;

import edn.lakeopossmc.simulatedhoses.HoseDataComponents;
import edn.lakeopossmc.simulatedhoses.SimulatedHosesMod;
import net.minecraft.core.component.DataComponents;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.BlockItem;
import com.simibubi.create.AllEnchantments;
import net.minecraft.core.Holder;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.Level;
import net.minecraft.stats.Stats;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;

import java.util.Optional;
import net.minecraft.world.level.block.Block;

// --- PORT-A-VAULT ITEM --- //
public class PortAVaultItem extends BlockItem {
    public static final int BAR_COLOR = 0xF2C14E;

    public PortAVaultItem(final Block block, final Properties properties) {
        super(block, properties);
    }

    @Override
    public EquipmentSlot getEquipmentSlot(final ItemStack stack) {
        return EquipmentSlot.CHEST;
    }

    public static void onEquipmentChange(final LivingEquipmentChangeEvent event) {
        final LivingEntity entity = event.getEntity();
        if (event.getSlot() != EquipmentSlot.CHEST || !(event.getTo().getItem() instanceof PortAVaultItem)
                || event.getFrom().getItem() instanceof PortAVaultItem || entity.tickCount <= 1
                || entity.level().isClientSide() || entity.isSilent() || entity.isSpectator()) {
            return;
        }
        entity.level().playSeededSound(null, entity.getX(), entity.getY(), entity.getZ(), SoundEvents.ARMOR_EQUIP_IRON,
                entity.getSoundSource(), 1.0F, 1.0F, entity.getRandom().nextLong());
    }

    public static ItemAttributeModifiers armor() {
        return ItemAttributeModifiers.builder()
                .add(Attributes.ARMOR, new AttributeModifier(SimulatedHosesMod.asResource("port_a_vault_armor"), 6.0, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.CHEST)
                .add(Attributes.ARMOR_TOUGHNESS, new AttributeModifier(SimulatedHosesMod.asResource("port_a_vault_toughness"), 2.0, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.CHEST)
                .build();
    }

    //#region // --- CHARGE --- //
    @Override
    public boolean isBarVisible(final ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(final ItemStack stack) {
        return Math.round(13.0F * Mth.clamp(stack.getOrDefault(HoseDataComponents.VAULT_CHARGE.get(), 0) / (float) PortAVaultBlockEntity.CAPACITY, 0, 1));
    }

    @Override
    public int getBarColor(final ItemStack stack) {
        return BAR_COLOR;
    }

    @Override
    public ItemStack getDefaultInstance() {
        final ItemStack stack = super.getDefaultInstance();
        stack.set(HoseDataComponents.VAULT_CHARGE.get(), PortAVaultBlockEntity.CAPACITY);
        return stack;
    }
    //#endregion

    //#region // --- COLOUR --- //
    public static VaultDye color(final ItemStack stack) {
        final VaultDye color = stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY).get(PortAVaultBlock.COLOR);
        return color == null ? VaultDye.NONE : color;
    }

    public static ItemStack withColor(final ItemStack stack, final VaultDye color) {
        if (color == VaultDye.NONE) {
            stack.remove(DataComponents.BLOCK_STATE);
        } else {
            stack.set(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(PortAVaultBlock.COLOR, color));
        }
        return stack;
    }
    //#endregion

    //#region // --- STORAGE --- //
    @Override
    public boolean canFitInsideContainerItems() {
        return false;
    }

    //#region // --- CAPACITY ENCHANTMENT --- //
    @Override
    public boolean supportsEnchantment(final ItemStack stack, final Holder<Enchantment> enchantment) {
        return enchantment.is(AllEnchantments.CAPACITY);
    }

    @Override
    public boolean isPrimaryItemFor(final ItemStack stack, final Holder<Enchantment> enchantment) {
        return enchantment.is(AllEnchantments.CAPACITY);
    }

    @Override
    public boolean isEnchantable(final ItemStack stack) {
        return true;
    }

    @Override
    public int getEnchantmentValue() {
        return 10;
    }
    //#endregion

    //#region // --- BUNDLE-STYLE INTERACTIONS --- //
    @Override
    public boolean overrideStackedOnOther(final ItemStack stack, final Slot slot, final ClickAction action, final Player player) {
        if (stack.getCount() != 1 || !takesClicks(stack)) {
            return false;
        }
        final ItemStack other = slot.getItem();
        final boolean insert = action == ClickAction.PRIMARY && !other.isEmpty();
        final boolean remove = action == ClickAction.SECONDARY && other.isEmpty();
        if (!insert && !remove) {
            return false;
        }
        final VaultAccess vault = new VaultAccess.Worn(stack);
        if (!vault.mayOpen(player)) {
            return false;
        }
        if (insert) {
            final int fits = vault.vaultStorage().insert(other, other.getCount(), true);
            if (fits > 0) {
                final ItemStack taken = slot.safeTake(other.getCount(), fits, player);
                vault.vaultStorage().insert(taken, taken.getCount(), false);
                vault.vaultChanged();
                playInsertSound(player);
            }
            return true;
        }
        final ItemStack removed = vault.vaultStorage().takeStack(selected(stack));
        if (!removed.isEmpty()) {
            final ItemStack left = slot.safeInsert(removed);
            if (!left.isEmpty()) {
                vault.vaultStorage().insert(left, left.getCount(), false);
            } else {
                playRemoveSound(player);
            }
            vault.vaultChanged();
            select(stack, -1);
        }
        return true;
    }

    @Override
    public boolean overrideOtherStackedOnMe(final ItemStack stack, final ItemStack other, final Slot slot, final ClickAction action,
                                            final Player player, final SlotAccess access) {
        if (!takesClicks(stack)) {
            return false;
        }
        if (action == ClickAction.PRIMARY && other.isEmpty()) {
            select(stack, -1);
            return false;
        }
        final boolean insert = action == ClickAction.PRIMARY;
        final boolean remove = action == ClickAction.SECONDARY && other.isEmpty();
        if (!insert && !remove || stack.getCount() != 1) {
            select(stack, -1);
            return false;
        }
        final VaultAccess vault = new VaultAccess.Worn(stack);
        if (!vault.mayOpen(player)) {
            return false;
        }
        if (insert) {
            final int inserted = slot.allowModification(player) ? vault.vaultStorage().insert(other, other.getCount(), false) : 0;
            if (inserted > 0) {
                other.shrink(inserted);
                vault.vaultChanged();
                playInsertSound(player);
            }
            return true;
        }
        if (slot.allowModification(player)) {
            final ItemStack removed = vault.vaultStorage().takeStack(selected(stack));
            if (!removed.isEmpty()) {
                access.set(removed);
                vault.vaultChanged();
                select(stack, -1);
                playRemoveSound(player);
            }
        }
        return true;
    }

    public static boolean takesClicks(final ItemStack stack) {
        return stack.getItem() instanceof PortAVaultItem && VaultSettings.of(stack).bundleClicks();
    }

    public static int selected(final ItemStack stack) {
        return stack.getOrDefault(HoseDataComponents.VAULT_SELECTED.get(), -1);
    }

    public static void select(final ItemStack stack, final int index) {
        if (index < 0) {
            stack.remove(HoseDataComponents.VAULT_SELECTED.get());
        } else {
            stack.set(HoseDataComponents.VAULT_SELECTED.get(), index);
        }
    }

    private static void playInsertSound(final Player player) {
        player.playSound(SoundEvents.BUNDLE_INSERT, 0.8F, 0.8F + player.level().getRandom().nextFloat() * 0.4F);
    }

    private static void playRemoveSound(final Player player) {
        player.playSound(SoundEvents.BUNDLE_REMOVE_ONE, 0.8F, 0.8F + player.level().getRandom().nextFloat() * 0.4F);
    }
    //#endregion

    @Override
    public Optional<TooltipComponent> getTooltipImage(final ItemStack stack) {
        final VaultContents contents = stack.getOrDefault(HoseDataComponents.VAULT_CONTENTS.get(), VaultContents.EMPTY);
        return Optional.of(new VaultTooltip(contents, takesClicks(stack) ? selected(stack) : -1, VaultStorage.capacityLevel(stack)));
    }

    // * Opened with the Port-a-Vault key while worn
    public static void openWorn(final Player player) {
        final ItemStack worn = WornVaultSlots.find(player);
        if (!(player instanceof final ServerPlayer serverPlayer) || worn.isEmpty()) {
            return;
        }
        final VaultAccess access = new VaultAccess.Worn(worn);
        if (!access.mayOpen(player)) {
            player.displayClientMessage(Component.translatable("simulatedhoses.gui.port_a_vault.locked_message"), true);
            return;
        }
        serverPlayer.openMenu(new SimpleMenuProvider((id, inventory, opener) -> new PortAVaultMenu(id, inventory, access), worn.getHoverName()),
                buffer -> PortAVaultMenu.writeOpening(buffer, access, player));
    }
    //#endregion

    @Override
    public InteractionResultHolder<ItemStack> use(final Level level, final Player player, final InteractionHand hand) {
        final ItemStack held = player.getItemInHand(hand);
        final ItemStack worn = player.getItemBySlot(EquipmentSlot.CHEST);
        if (EnchantmentHelper.has(worn, EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE) && !player.isCreative() || ItemStack.matches(held, worn)) {
            return InteractionResultHolder.fail(held);
        }
        if (!level.isClientSide()) {
            player.awardStat(Stats.ITEM_USED.get(this));
        }
        final ItemStack returned = worn.isEmpty() ? held : worn.copyAndClear();
        player.setItemSlot(EquipmentSlot.CHEST, player.isCreative() ? held.copy() : held.copyAndClear());
        return InteractionResultHolder.sidedSuccess(returned, level.isClientSide());
    }
}
