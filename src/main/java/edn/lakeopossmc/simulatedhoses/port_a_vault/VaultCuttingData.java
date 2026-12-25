package edn.lakeopossmc.simulatedhoses.port_a_vault;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.component.ItemContainerContents;

import java.util.List;
import java.util.Optional;

// --- CUTTING UPGRADE DATA --- //
public record VaultCuttingData(ItemContainerContents input, Optional<ResourceLocation> recipe, boolean shiftToVault, boolean refill,
                               List<VaultSlotSource> sources) {
    public static final VaultCuttingData DEFAULT = new VaultCuttingData(ItemContainerContents.EMPTY, Optional.empty(), false, false, List.of());

    public static final Codec<VaultCuttingData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ItemContainerContents.CODEC.optionalFieldOf("input", ItemContainerContents.EMPTY).forGetter(VaultCuttingData::input),
            ResourceLocation.CODEC.optionalFieldOf("recipe").forGetter(VaultCuttingData::recipe),
            Codec.BOOL.optionalFieldOf("shift_to_vault", DEFAULT.shiftToVault).forGetter(VaultCuttingData::shiftToVault),
            Codec.BOOL.optionalFieldOf("refill", DEFAULT.refill).forGetter(VaultCuttingData::refill),
            VaultSlotSource.CODEC.listOf().optionalFieldOf("sources", List.of()).forGetter(VaultCuttingData::sources)
    ).apply(instance, VaultCuttingData::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, VaultCuttingData> STREAM_CODEC = StreamCodec.composite(
            ItemContainerContents.STREAM_CODEC, VaultCuttingData::input,
            ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs::optional), VaultCuttingData::recipe,
            ByteBufCodecs.BOOL, VaultCuttingData::shiftToVault,
            ByteBufCodecs.BOOL, VaultCuttingData::refill,
            VaultSlotSource.STREAM_CODEC.apply(ByteBufCodecs.list()), VaultCuttingData::sources,
            VaultCuttingData::new);

    public VaultCuttingData {
        sources = List.copyOf(sources);
    }

    public VaultCuttingData withInput(final ItemContainerContents input, final List<VaultSlotSource> sources) {
        return new VaultCuttingData(input, this.recipe, this.shiftToVault, this.refill, sources);
    }

    public VaultCuttingData withRecipe(final ResourceLocation recipe) {
        return new VaultCuttingData(this.input, Optional.of(recipe), this.shiftToVault, this.refill, this.sources);
    }

    public VaultCuttingData toggledTarget() {
        return new VaultCuttingData(this.input, this.recipe, !this.shiftToVault, this.refill, this.sources);
    }

    public VaultCuttingData toggledRefill() {
        return new VaultCuttingData(this.input, this.recipe, this.shiftToVault, !this.refill, this.sources);
    }
}
