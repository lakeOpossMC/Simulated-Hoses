package edn.lakeopossmc.simulatedhoses.blocks;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

// --- FREQUENCY HOLDER --- //
public interface FrequencyHolder {
    LinkFrequency getLinkFrequency();

    // * Saves the screen's slots, once it closes. Server only
    void setFrequencies(ItemStack first, ItemStack last);

    ResourceLocation getFrequencyTexture();

    default int getFrequencyPanelU() {
        return 0;
    }

    int getFrequencyPanelV();

    default int getFrequencyButtonsV() {
        return 72;
    }

    // * From BlockEntity
    BlockPos getBlockPos();

    Level getLevel();

    boolean isRemoved();
}
