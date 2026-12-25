package edn.lakeopossmc.simulatedhoses.compat.accessories;

import edn.lakeopossmc.simulatedhoses.HoseItems;
import edn.lakeopossmc.simulatedhoses.SimulatedHosesMod;
import edn.lakeopossmc.simulatedhoses.port_a_vault.PortAVaultItem;
import io.wispforest.accessories.api.AccessoriesAPI;
import io.wispforest.accessories.api.AccessoriesCapability;
import io.wispforest.accessories.api.Accessory;
import io.wispforest.accessories.api.attributes.AccessoryAttributeBuilder;
import io.wispforest.accessories.api.slot.SlotEntryReference;
import io.wispforest.accessories.api.slot.SlotReference;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;

public final class AccessoriesVaults {
    private AccessoriesVaults() {
    }

    public static ItemStack find(final LivingEntity entity) {
        final AccessoriesCapability capability = AccessoriesCapability.get(entity);
        if (capability == null) {
            return ItemStack.EMPTY;
        }
        final SlotEntryReference found = capability.getFirstEquipped(stack -> stack.getItem() instanceof PortAVaultItem);
        return found == null ? ItemStack.EMPTY : found.stack();
    }

    public static void register() {
        AccessoriesAPI.registerAccessory(HoseItems.PORT_A_VAULT.get(), new Accessory() {
            @Override
            public void getDynamicModifiers(final ItemStack stack, final SlotReference reference, final AccessoryAttributeBuilder builder) {
                builder.addExclusive(Attributes.ARMOR, SimulatedHosesMod.asResource("port_a_vault_back_armor"), 6.0, AttributeModifier.Operation.ADD_VALUE);
                builder.addExclusive(Attributes.ARMOR_TOUGHNESS, SimulatedHosesMod.asResource("port_a_vault_back_toughness"), 2.0,
                        AttributeModifier.Operation.ADD_VALUE);
            }
        });
    }
}
