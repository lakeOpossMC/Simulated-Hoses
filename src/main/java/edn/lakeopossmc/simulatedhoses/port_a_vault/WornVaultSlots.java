package edn.lakeopossmc.simulatedhoses.port_a_vault;

import edn.lakeopossmc.simulatedhoses.compat.accessories.AccessoriesVaults;
import edn.lakeopossmc.simulatedhoses.compat.curios.CuriosVaults;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

// --- WHICH SLOT VAULT IS EQUIPPED IN --- //
public final class WornVaultSlots {
    public static final boolean CURIOS = ModList.get().isLoaded("curios");
    public static final boolean ACCESSORIES = ModList.get().isLoaded("accessories");

    private WornVaultSlots() {
    }

    public static ItemStack find(final LivingEntity entity) {
        final ItemStack chest = entity.getItemBySlot(EquipmentSlot.CHEST);
        if (chest.getItem() instanceof PortAVaultItem) {
            return chest;
        }
        if (CURIOS) {
            final ItemStack back = CuriosVaults.find(entity);
            if (!back.isEmpty()) {
                return back;
            }
        }
        if (ACCESSORIES) {
            return AccessoriesVaults.find(entity);
        }
        return ItemStack.EMPTY;
    }

    public static boolean isWearing(final LivingEntity entity) {
        return !find(entity).isEmpty();
    }

    public static void register() {
        if (CURIOS) {
            CuriosVaults.register();
        }
        if (ACCESSORIES) {
            AccessoriesVaults.register();
        }
    }
}
