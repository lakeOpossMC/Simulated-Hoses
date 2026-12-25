package edn.lakeopossmc.simulatedhoses.port_a_vault;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.component.ItemContainerContents;

import java.util.List;

// --- PROCESSING UPGRADE DATA --- //
public record VaultProcessingData(ItemContainerContents slots, ItemContainerContents filters, ItemContainerContents feedFilters, VaultCompactingData.Auto automation, boolean refillFuel, boolean autoFeed,
                                  int cook, int cookTotal, int burn, int burnTotal, float xp, List<VaultSlotSource> sources) {
    public static final int INPUT = 0;
    public static final int FUEL = 1;
    public static final int OUTPUT = 2;
    public static final int SLOTS = 3;
    public static final int FILTERS = VaultCompactingData.FILTERS;
    public static final VaultProcessingData DEFAULT = new VaultProcessingData(ItemContainerContents.EMPTY, ItemContainerContents.EMPTY, ItemContainerContents.EMPTY, VaultCompactingData.Auto.OFF, false, false,
            0, 0, 0, 0, 0, List.of());

    public static final Codec<VaultProcessingData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ItemContainerContents.CODEC.optionalFieldOf("slots", ItemContainerContents.EMPTY).forGetter(VaultProcessingData::slots),
            ItemContainerContents.CODEC.optionalFieldOf("filters", ItemContainerContents.EMPTY).forGetter(VaultProcessingData::filters),
            ItemContainerContents.CODEC.optionalFieldOf("feed_filters", ItemContainerContents.EMPTY).forGetter(VaultProcessingData::feedFilters),
            VaultCompactingData.Auto.CODEC.optionalFieldOf("automation", DEFAULT.automation).forGetter(VaultProcessingData::automation),
            Codec.BOOL.optionalFieldOf("refill_fuel", DEFAULT.refillFuel).forGetter(VaultProcessingData::refillFuel),
            Codec.BOOL.optionalFieldOf("auto_feed", DEFAULT.autoFeed).forGetter(VaultProcessingData::autoFeed),
            Codec.INT.optionalFieldOf("cook", 0).forGetter(VaultProcessingData::cook),
            Codec.INT.optionalFieldOf("cook_total", 0).forGetter(VaultProcessingData::cookTotal),
            Codec.INT.optionalFieldOf("burn", 0).forGetter(VaultProcessingData::burn),
            Codec.INT.optionalFieldOf("burn_total", 0).forGetter(VaultProcessingData::burnTotal),
            Codec.FLOAT.optionalFieldOf("xp", 0.0F).forGetter(VaultProcessingData::xp),
            VaultSlotSource.CODEC.listOf().optionalFieldOf("sources", List.of()).forGetter(VaultProcessingData::sources)
    ).apply(instance, VaultProcessingData::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, VaultProcessingData> STREAM_CODEC = ByteBufCodecs.fromCodecWithRegistries(CODEC);

    public VaultProcessingData {
        sources = List.copyOf(sources);
    }

    public VaultProcessingData withSlots(final ItemContainerContents slots, final List<VaultSlotSource> sources) {
        return new VaultProcessingData(slots, this.filters, this.feedFilters, this.automation, this.refillFuel, this.autoFeed, this.cook, this.cookTotal, this.burn, this.burnTotal, this.xp, sources);
    }

    public VaultProcessingData withFilters(final ItemContainerContents filters) {
        return new VaultProcessingData(this.slots, filters, this.feedFilters, this.automation, this.refillFuel, this.autoFeed, this.cook, this.cookTotal, this.burn, this.burnTotal, this.xp, this.sources);
    }

    public VaultProcessingData withFeedFilters(final ItemContainerContents feedFilters) {
        return new VaultProcessingData(this.slots, this.filters, feedFilters, this.automation, this.refillFuel, this.autoFeed, this.cook, this.cookTotal, this.burn, this.burnTotal, this.xp, this.sources);
    }

    public VaultProcessingData cycledAutomation(final boolean backwards) {
        return new VaultProcessingData(this.slots, this.filters, this.feedFilters, this.automation.cycled(backwards), this.refillFuel, this.autoFeed, this.cook, this.cookTotal, this.burn, this.burnTotal, this.xp, this.sources);
    }

    public VaultProcessingData toggledRefillFuel() {
        return new VaultProcessingData(this.slots, this.filters, this.feedFilters, this.automation, !this.refillFuel, this.autoFeed, this.cook, this.cookTotal, this.burn, this.burnTotal, this.xp, this.sources);
    }

    public VaultProcessingData toggledAutoFeed() {
        return new VaultProcessingData(this.slots, this.filters, this.feedFilters, this.automation, this.refillFuel, !this.autoFeed, this.cook, this.cookTotal, this.burn, this.burnTotal, this.xp, this.sources);
    }

    public VaultProcessingData withProgress(final int cook, final int cookTotal, final int burn, final int burnTotal, final float xp) {
        return new VaultProcessingData(this.slots, this.filters, this.feedFilters, this.automation, this.refillFuel, this.autoFeed, cook, cookTotal, burn, burnTotal, xp, this.sources);
    }

    public boolean lit() {
        return this.burn > 0;
    }
}
