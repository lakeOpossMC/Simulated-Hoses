package edn.lakeopossmc.simulatedhoses.blocks;

import com.simibubi.create.foundation.gui.menu.GhostItemMenu;
import dev.ryanhcode.sable.Sable;
import edn.lakeopossmc.simulatedhoses.HoseMenuTypes;
import net.minecraft.client.Minecraft;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

// --- REDSTONE LINK FREQUENCY MENU --- //
public class LinkFrequencyMenu extends GhostItemMenu<FrequencyHolder> {
    public static final int PANEL_X = 30;
    public static final int PANEL_HEIGHT = 72;
    public static final int INVENTORY_Y = PANEL_HEIGHT + 4;
    private static final int SLOT_Y = 28;
    private static final int FIRST_SLOT_X = PANEL_X + 41;
    private static final int LAST_SLOT_X = PANEL_X + 59;
    private static final double REACH = 8.0;

    public LinkFrequencyMenu(final int id, final Inventory inventory, final RegistryFriendlyByteBuf extraData) {
        super(HoseMenuTypes.LINK_FREQUENCY.get(), id, inventory, extraData);
    }

    public LinkFrequencyMenu(final int id, final Inventory inventory, final FrequencyHolder holder) {
        super(HoseMenuTypes.LINK_FREQUENCY.get(), id, inventory, holder);
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    protected FrequencyHolder createOnClient(final RegistryFriendlyByteBuf extraData) {
        final Minecraft minecraft = Minecraft.getInstance();
        return minecraft.level != null && minecraft.level.getBlockEntity(extraData.readBlockPos()) instanceof final FrequencyHolder holder
                ? holder : null;
    }

    @Override
    protected ItemStackHandler createGhostInventory() {
        final ItemStackHandler inventory = new ItemStackHandler(2);
        if (this.contentHolder != null) {
            inventory.setStackInSlot(0, this.contentHolder.getLinkFrequency().getItem(true).copy());
            inventory.setStackInSlot(1, this.contentHolder.getLinkFrequency().getItem(false).copy());
        }
        return inventory;
    }

    @Override
    protected void addSlots() {
        this.addPlayerSlots(8, INVENTORY_Y + 18);
        this.addSlot(new SlotItemHandler(this.ghostInventory, 0, FIRST_SLOT_X, SLOT_Y));
        this.addSlot(new SlotItemHandler(this.ghostInventory, 1, LAST_SLOT_X, SLOT_Y));
    }

    @Override
    protected void saveData(final FrequencyHolder holder) {
        if (holder != null && !this.player.level().isClientSide()) {
            holder.setFrequencies(this.ghostInventory.getStackInSlot(0), this.ghostInventory.getStackInSlot(1));
        }
    }

    @Override
    protected boolean allowRepeats() {
        return true;
    }

    @Override
    public boolean stillValid(final Player player) {
        final FrequencyHolder holder = this.contentHolder;
        if (holder == null || holder.isRemoved() || holder.getLevel() != player.level()) {
            return false;
        }
        return Sable.HELPER.distanceSquaredWithSubLevels(player.level(), player.getEyePosition(), Vec3.atCenterOf(holder.getBlockPos())) <= REACH * REACH;
    }
}
