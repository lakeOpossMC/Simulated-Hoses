package edn.lakeopossmc.simulatedhoses.port_a_vault;

import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.DyeColor;
import org.jetbrains.annotations.Nullable;

// --- PORT-A-VAULT COLOURS --- //
public enum VaultDye implements StringRepresentable {
    NONE, WHITE, ORANGE, MAGENTA, LIGHT_BLUE, YELLOW, LIME, PINK, GRAY, LIGHT_GRAY, CYAN, PURPLE, BLUE, BROWN, GREEN, RED, BLACK,
    AMBER, AQUA, BEIGE, CORAL, FOREST, GINGER, INDIGO, MAROON, MINT, NAVY, OLIVE, ROSE, SLATE, TAN, TEAL, VERDANT;

    @Override
    public String getSerializedName() {
        return this.name().toLowerCase(java.util.Locale.ROOT);
    }

    @Nullable
    public static VaultDye of(final DyeColor color) {
        for (final VaultDye dye : values()) {
            if (dye != NONE && dye.getSerializedName().equals(color.getSerializedName())) {
                return dye;
            }
        }
        return null;
    }
}
