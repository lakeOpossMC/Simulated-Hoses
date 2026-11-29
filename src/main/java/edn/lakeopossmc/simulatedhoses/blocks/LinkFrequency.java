package edn.lakeopossmc.simulatedhoses.blocks;

import com.simibubi.create.Create;
import com.simibubi.create.content.redstone.link.IRedstoneLinkable;
import com.simibubi.create.content.redstone.link.RedstoneLinkNetworkHandler;
import com.simibubi.create.content.redstone.link.RedstoneLinkNetworkHandler.Frequency;
import net.createmod.catnip.data.Couple;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

// --- REDSTONE LINK FREQUENCY --- //
public final class LinkFrequency implements IRedstoneLinkable {
    private final BlockEntity owner;
    private Frequency first = Frequency.EMPTY;
    private Frequency last = Frequency.EMPTY;
    private boolean linked;
    private int power;

    public LinkFrequency(final BlockEntity owner) {
        this.owner = owner;
    }

    public boolean hasFrequency() {
        return !this.first.getStack().isEmpty() || !this.last.getStack().isEmpty();
    }

    public ItemStack getItem(final boolean first) {
        return (first ? this.first : this.last).getStack();
    }

    public boolean isPowered() {
        return this.linked && this.power > 0;
    }

    public void tick() {
        if (!this.linked && this.hasFrequency()) {
            this.join();
        }
    }

    public boolean set(final ItemStack first, final ItemStack last) {
        final ItemStack newFirst = first.copyWithCount(1);
        final ItemStack newLast = last.copyWithCount(1);
        if (ItemStack.isSameItemSameComponents(newFirst, this.first.getStack())
                && ItemStack.isSameItemSameComponents(newLast, this.last.getStack())) {
            return false;
        }
        this.leave();
        this.first = Frequency.of(newFirst);
        this.last = Frequency.of(newLast);
        if (this.hasFrequency()) {
            this.join();
        }
        return true;
    }

    private void join() {
        if (this.owner.getLevel() == null || this.owner.getLevel().isClientSide || this.linked) {
            return;
        }
        this.linked = true;
        final RedstoneLinkNetworkHandler handler = Create.REDSTONE_LINK_NETWORK_HANDLER;
        handler.addToNetwork(this.owner.getLevel(), this);
        int strongest = 0;
        for (final IRedstoneLinkable other : handler.getNetworkOf(this.owner.getLevel(), this)) {
            if (other != this && other.isAlive() && RedstoneLinkNetworkHandler.withinRange(this, other)) {
                strongest = Math.max(strongest, other.getTransmittedStrength());
            }
        }
        this.power = strongest;
    }

    public void leave() {
        if (!this.linked) {
            return;
        }
        this.linked = false;
        this.power = 0;
        if (this.owner.getLevel() != null && !this.owner.getLevel().isClientSide) {
            Create.REDSTONE_LINK_NETWORK_HANDLER.removeFromNetwork(this.owner.getLevel(), this);
        }
    }

    public void write(final CompoundTag tag, final HolderLookup.Provider registries) {
        tag.put("FrequencyFirst", this.first.getStack().saveOptional(registries));
        tag.put("FrequencyLast", this.last.getStack().saveOptional(registries));
    }

    public void read(final CompoundTag tag, final HolderLookup.Provider registries) {
        final Frequency newFirst = Frequency.of(ItemStack.parseOptional(registries, tag.getCompound("FrequencyFirst")));
        final Frequency newLast = Frequency.of(ItemStack.parseOptional(registries, tag.getCompound("FrequencyLast")));
        if (newFirst.equals(this.first) && newLast.equals(this.last)) {
            return;
        }
        final boolean wasLinked = this.linked;
        this.leave();
        this.first = newFirst;
        this.last = newLast;
        if (wasLinked && this.hasFrequency()) {
            this.join();
        }
    }

    //#region // --- REDSTONE LINKABLE --- //
    @Override
    public int getTransmittedStrength() {
        return 0;
    }

    @Override
    public void setReceivedStrength(final int power) {
        this.power = power;
    }

    @Override
    public boolean isListening() {
        return true;
    }

    @Override
    public boolean isAlive() {
        return !this.owner.isRemoved() && this.owner.getLevel() != null && this.owner.getLevel().isLoaded(this.owner.getBlockPos())
                && this.owner.getLevel().getBlockEntity(this.owner.getBlockPos()) == this.owner;
    }

    @Override
    public Couple<Frequency> getNetworkKey() {
        return Couple.create(this.first, this.last);
    }

    @Override
    public BlockPos getLocation() {
        return this.owner.getBlockPos();
    }
    //#endregion
}
