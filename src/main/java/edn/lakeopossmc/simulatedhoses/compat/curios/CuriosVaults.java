package edn.lakeopossmc.simulatedhoses.compat.curios;

import com.google.common.collect.LinkedHashMultimap;
import com.google.common.collect.Multimap;
import edn.lakeopossmc.simulatedhoses.HoseItems;
import edn.lakeopossmc.simulatedhoses.port_a_vault.PortAVaultItem;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.SlotResult;
import top.theillusivec4.curios.api.type.capability.ICurio;
import top.theillusivec4.curios.api.type.capability.ICurioItem;

public final class CuriosVaults {
    private CuriosVaults() {
    }

    public static ItemStack find(final LivingEntity entity) {
        return CuriosApi.getCuriosInventory(entity)
                .flatMap(inventory -> inventory.findFirstCurio(stack -> stack.getItem() instanceof PortAVaultItem))
                .map(SlotResult::stack)
                .orElse(ItemStack.EMPTY);
    }

    public static void register() {
        CuriosApi.registerCurio(HoseItems.PORT_A_VAULT.get(), new ICurioItem() {
            @Override
            public Multimap<Holder<Attribute>, AttributeModifier> getAttributeModifiers(final SlotContext slotContext, final ResourceLocation id,
                                                                                       final ItemStack stack) {
                final Multimap<Holder<Attribute>, AttributeModifier> modifiers = LinkedHashMultimap.create();
                modifiers.put(Attributes.ARMOR, new AttributeModifier(id.withSuffix("_armor"), 6.0, AttributeModifier.Operation.ADD_VALUE));
                modifiers.put(Attributes.ARMOR_TOUGHNESS, new AttributeModifier(id.withSuffix("_toughness"), 2.0, AttributeModifier.Operation.ADD_VALUE));
                return modifiers;
            }

            @Override
            public ICurio.SoundInfo getEquipSound(final SlotContext slotContext, final ItemStack stack) {
                return new ICurio.SoundInfo(SoundEvents.ARMOR_EQUIP_IRON.value(), 1.0F, 1.0F);
            }
        });
    }
}
