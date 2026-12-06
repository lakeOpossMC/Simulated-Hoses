package edn.lakeopossmc.simulatedhoses.clamp;

import edn.lakeopossmc.simulatedhoses.HoseDataComponents;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;

// --- CLAMP CUSHION COLOURS --- //
public final class ClampColors {
    public static final DyeColor DEFAULT = DyeColor.YELLOW;
    // * Every colour there's a cushion texture for, in the order the item models list them
    public static final List<String> COLOURS = List.of(
            "white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan", "purple", "blue",
            "brown", "green", "red", "black", "amber", "aqua", "beige", "coral", "forest", "ginger", "indigo", "maroon", "mint",
            "navy", "olive", "rose", "slate", "tan", "teal", "verdant");

    private ClampColors() {
    }

    public static String textured(final DyeColor color) {
        final String name = color.getSerializedName();
        return COLOURS.contains(name) ? name : DEFAULT.getSerializedName();
    }

    public static DyeColor of(final ItemStack stack) {
        return stack.getOrDefault(HoseDataComponents.CLAMP_COLOR.get(), DEFAULT);
    }

    public static ItemStack stack(final Item item, final DyeColor color) {
        final ItemStack stack = new ItemStack(item);
        stack.set(HoseDataComponents.CLAMP_COLOR.get(), color);
        return stack;
    }

    public static float modelIndex(final DyeColor color) {
        return COLOURS.indexOf(textured(color)) / 100.0F;
    }

    public static DyeColor byName(final String name) {
        return DyeColor.byName(name, DEFAULT);
    }
}
