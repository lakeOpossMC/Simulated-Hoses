package edn.lakeopossmc.simulatedhoses.auger;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

// --- STACKS CARRIED BY AUGERS --- //
public final class AugerSlot {
    private static final float MAX_AUGER_SPEED_TICKS = 8.0F;
    private static final float FULL_SPEED = 256.0F;
    private static final int CAPACITY = 64;

    private ItemStack stack = ItemStack.EMPTY;
    private float progress;

    public ItemStack getStack() {
        return this.stack;
    }

    public void setStack(final ItemStack stack) {
        this.stack = stack;
    }

    public boolean isEmpty() {
        return this.stack.isEmpty();
    }

    // * Progress made each tick at this speed [RPM]
    public static float itemSpeed(final float speed) {
        return Math.abs(speed) / FULL_SPEED / MAX_AUGER_SPEED_TICKS;
    }

    public ItemStack insert(final ItemStack incoming) {
        return this.insert(incoming, false);
    }

    public ItemStack insert(final ItemStack incoming, final boolean simulate) {
        if (incoming.isEmpty()) {
            return incoming;
        }
        if (!this.stack.isEmpty() && !ItemStack.isSameItemSameComponents(this.stack, incoming)) {
            return incoming;
        }
        final int limit = Math.min(CAPACITY, incoming.getMaxStackSize());
        final int fits = Math.min(incoming.getCount(), limit - this.stack.getCount());
        if (fits <= 0) {
            return incoming;
        }
        if (simulate) {
            return incoming.getCount() == fits ? ItemStack.EMPTY : incoming.copyWithCount(incoming.getCount() - fits);
        }
        if (this.stack.isEmpty()) {
            this.stack = incoming.copyWithCount(fits);
        } else {
            this.stack.grow(fits);
        }
        return incoming.getCount() == fits ? ItemStack.EMPTY : incoming.copyWithCount(incoming.getCount() - fits);
    }

    // * Moves the stack along by a tick at itemSpeed
    public boolean advance(final float itemSpeed) {
        if (itemSpeed <= 0.0F || this.stack.isEmpty()) {
            this.progress = 0.0F;
            return false;
        }
        this.progress = Math.min(1.0F, this.progress + itemSpeed);
        if (this.progress >= 1.0F) {
            this.progress = 0.0F;
            return true;
        }
        return false;
    }

    public void reset() {
        this.progress = 0.0F;
    }

    public CompoundTag save(final HolderLookup.Provider registries, final boolean withProgress) {
        final CompoundTag tag = new CompoundTag();
        if (!this.stack.isEmpty()) {
            tag.put("Item", this.stack.save(registries));
        }
        if (withProgress) {
            tag.putFloat("Progress", this.progress);
        }
        return tag;
    }

    public void load(final CompoundTag tag, final HolderLookup.Provider registries, final boolean withProgress) {
        this.stack = tag.contains("Item") ? ItemStack.parseOptional(registries, tag.getCompound("Item")) : ItemStack.EMPTY;
        if (withProgress) {
            this.progress = Mth.clamp(tag.getFloat("Progress"), 0.0F, 1.0F);
        }
    }
}
