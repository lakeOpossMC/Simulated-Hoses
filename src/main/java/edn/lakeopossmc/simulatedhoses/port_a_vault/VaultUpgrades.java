package edn.lakeopossmc.simulatedhoses.port_a_vault;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

// --- THE FOUR UPGRADE SLOTS --- //
public record VaultUpgrades(List<ItemStack> items, int enabled) {
    public static final int SLOTS = 4;
    public static final VaultUpgrades EMPTY = new VaultUpgrades(List.of(), 0);

    public static final Codec<VaultUpgrades> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ItemStack.OPTIONAL_CODEC.listOf().fieldOf("items").forGetter(VaultUpgrades::items),
            Codec.INT.optionalFieldOf("enabled", 0).forGetter(VaultUpgrades::enabled)
    ).apply(instance, VaultUpgrades::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, VaultUpgrades> STREAM_CODEC = StreamCodec.composite(
            ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list()), VaultUpgrades::items,
            ByteBufCodecs.VAR_INT, VaultUpgrades::enabled,
            VaultUpgrades::new);

    public VaultUpgrades {
        final List<ItemStack> copied = new ArrayList<>(SLOTS);
        for (int i = 0; i < SLOTS; i++) {
            copied.add(i < items.size() ? items.get(i).copyWithCount(Math.min(1, items.get(i).getCount())) : ItemStack.EMPTY);
        }
        items = Collections.unmodifiableList(copied);
        enabled &= (1 << SLOTS) - 1;
    }

    public ItemStack item(final int slot) {
        return this.items.get(slot).copy();
    }

    public boolean isOn(final int slot) {
        return (this.enabled & (1 << slot)) != 0;
    }

    public VaultUpgrades with(final int slot, final ItemStack stack) {
        final List<ItemStack> changed = new ArrayList<>(this.items);
        changed.set(slot, stack);
        return new VaultUpgrades(changed, this.enabled);
    }

    public VaultUpgrades toggled(final int slot) {
        return new VaultUpgrades(this.items, this.enabled ^ (1 << slot));
    }

    public boolean isEmpty() {
        return this.enabled == 0 && this.items.stream().allMatch(ItemStack::isEmpty);
    }

    public boolean showsTab(final int slot) {
        return this.isOn(slot) && this.items.get(slot).getItem() instanceof final VaultUpgradeItem upgrade && upgrade.hasTab();
    }

    @Override
    public boolean equals(final Object other) {
        if (!(other instanceof final VaultUpgrades that) || this.enabled != that.enabled) {
            return false;
        }
        for (int i = 0; i < SLOTS; i++) {
            if (!ItemStack.matches(this.items.get(i), that.items.get(i))) {
                return false;
            }
        }
        return true;
    }

    @Override
    public int hashCode() {
        int hash = this.enabled;
        for (final ItemStack stack : this.items) {
            hash = hash * 31 + ItemStack.hashItemAndComponents(stack);
        }
        return hash;
    }
}
