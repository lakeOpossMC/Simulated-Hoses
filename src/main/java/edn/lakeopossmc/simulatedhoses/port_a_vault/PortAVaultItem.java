package edn.lakeopossmc.simulatedhoses.port_a_vault;

import edn.lakeopossmc.simulatedhoses.HoseDataComponents;
import edn.lakeopossmc.simulatedhoses.SimulatedHosesMod;
import net.minecraft.core.component.DataComponents;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.Level;
import net.minecraft.stats.Stats;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;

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
