package edn.lakeopossmc.simulatedhoses.clamp;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

// --- HOSE CLAMP ITEM --- //
public class ClampItem extends Item {

    public ClampItem(final Properties properties) {
        super(properties);
    }

    @Nullable
    public static ItemStack placing;

    @Override
    public boolean isFoil(final ItemStack stack) {
        return stack == placing || super.isFoil(stack);
    }

    @Override
    public Component getName(final ItemStack stack) {
        final String color = ClampColors.of(stack).getName();
        return Component.translatable(this.getDescriptionId() + ".colored", Component.translatable("color.minecraft." + color));
    }
}
