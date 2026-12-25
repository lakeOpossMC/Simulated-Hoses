package edn.lakeopossmc.simulatedhoses.port_a_vault;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.component.ItemContainerContents;

import java.util.List;

// --- CRAFTING UPGRADE DATA --- //
public record VaultCraftingData(ItemContainerContents grid, boolean shiftToVault, boolean refill, List<VaultSlotSource> sources) {
    public static final VaultCraftingData DEFAULT = new VaultCraftingData(ItemContainerContents.EMPTY, false, false, List.of());

    public static final Codec<VaultCraftingData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ItemContainerContents.CODEC.optionalFieldOf("grid", ItemContainerContents.EMPTY).forGetter(VaultCraftingData::grid),
            Codec.BOOL.optionalFieldOf("shift_to_vault", DEFAULT.shiftToVault).forGetter(VaultCraftingData::shiftToVault),
            Codec.BOOL.optionalFieldOf("refill", DEFAULT.refill).forGetter(VaultCraftingData::refill),
            VaultSlotSource.CODEC.listOf().optionalFieldOf("sources", List.of()).forGetter(VaultCraftingData::sources)
    ).apply(instance, VaultCraftingData::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, VaultCraftingData> STREAM_CODEC = StreamCodec.composite(
            ItemContainerContents.STREAM_CODEC, VaultCraftingData::grid,
            ByteBufCodecs.BOOL, VaultCraftingData::shiftToVault,
            ByteBufCodecs.BOOL, VaultCraftingData::refill,
            VaultSlotSource.STREAM_CODEC.apply(ByteBufCodecs.list()), VaultCraftingData::sources,
            VaultCraftingData::new);

    public VaultCraftingData {
        sources = List.copyOf(sources);
    }

    public VaultCraftingData withGrid(final ItemContainerContents grid, final List<VaultSlotSource> sources) {
        return new VaultCraftingData(grid, this.shiftToVault, this.refill, sources);
    }

    public VaultCraftingData toggledTarget() {
        return new VaultCraftingData(this.grid, !this.shiftToVault, this.refill, this.sources);
    }

    public VaultCraftingData toggledRefill() {
        return new VaultCraftingData(this.grid, this.shiftToVault, !this.refill, this.sources);
    }
}
