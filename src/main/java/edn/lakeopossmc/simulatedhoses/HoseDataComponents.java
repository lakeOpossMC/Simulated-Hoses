package edn.lakeopossmc.simulatedhoses;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultProcessingData;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultSmithingData;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultLogisticsData;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultUpgrades;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultContents;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultCraftingData;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultCuttingData;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultCompactingData;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultSettings;
import java.util.UUID;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

// --- REGISTERS ITEM DATA COMPONENTS --- //
public final class HoseDataComponents {
    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, SimulatedHosesMod.MOD_ID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<BlockPos>> HOSE_FIRST_CONNECTION =
            COMPONENTS.registerComponentType(
                    "hose_first_connection",
                    builder -> builder.persistent(BlockPos.CODEC).networkSynchronized(BlockPos.STREAM_CODEC)
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<SimpleFluidContent>> BACKTANK_FLUID =
            COMPONENTS.registerComponentType(
                    "backtank_fluid",
                    builder -> builder.persistent(SimpleFluidContent.CODEC).networkSynchronized(SimpleFluidContent.STREAM_CODEC)
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<SimpleFluidContent>> BACKTANK_SECOND_FLUID =
            COMPONENTS.registerComponentType(
                    "backtank_second_fluid",
                    builder -> builder.persistent(SimpleFluidContent.CODEC).networkSynchronized(SimpleFluidContent.STREAM_CODEC)
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> BACKTANK_FEED =
            COMPONENTS.registerComponentType(
                    "backtank_feed",
                    builder -> builder.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT)
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<SimpleFluidContent>> SOAKER_FLUID =
            COMPONENTS.registerComponentType(
                    "soaker_fluid",
                    builder -> builder.persistent(SimpleFluidContent.CODEC).networkSynchronized(SimpleFluidContent.STREAM_CODEC)
            );

    // * The colour a Super Soaker is dyed, with Bits 'n' Dyes
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<DyeColor>> SOAKER_COLOR =
            COMPONENTS.registerComponentType(
                    "soaker_color",
                    builder -> builder.persistent(DyeColor.CODEC).networkSynchronized(DyeColor.STREAM_CODEC)
            );

    // * The colour a copper fluid backtank is dyed, with Bits 'n' Dyes
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<DyeColor>> BACKTANK_COLOR =
            COMPONENTS.registerComponentType(
                    "backtank_color",
                    builder -> builder.persistent(DyeColor.CODEC).networkSynchronized(DyeColor.STREAM_CODEC)
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<DyeColor>> CLAMP_COLOR =
            COMPONENTS.registerComponentType(
                    "clamp_color",
                    builder -> builder.persistent(DyeColor.CODEC).networkSynchronized(DyeColor.STREAM_CODEC)
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> VAULT_UPGRADE_MUTED =
            COMPONENTS.registerComponentType(
                    "vault_upgrade_muted",
                    builder -> builder.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL)
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> VAULT_CHARGE =
            COMPONENTS.registerComponentType(
                    "vault_charge",
                    builder -> builder.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT)
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<VaultContents>> VAULT_CONTENTS =
            COMPONENTS.registerComponentType(
                    "vault_contents",
                    builder -> builder.persistent(VaultContents.CODEC).networkSynchronized(VaultContents.STREAM_CODEC)
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<UUID>> VAULT_OWNER =
            COMPONENTS.registerComponentType(
                    "vault_owner",
                    builder -> builder.persistent(UUIDUtil.CODEC).networkSynchronized(UUIDUtil.STREAM_CODEC)
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> VAULT_LOCKED =
            COMPONENTS.registerComponentType(
                    "vault_locked",
                    builder -> builder.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL)
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<VaultUpgrades>> VAULT_UPGRADES =
            COMPONENTS.registerComponentType(
                    "vault_upgrades",
                    builder -> builder.persistent(VaultUpgrades.CODEC).networkSynchronized(VaultUpgrades.STREAM_CODEC)
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<VaultSettings>> VAULT_SETTINGS =
            COMPONENTS.registerComponentType(
                    "vault_settings",
                    builder -> builder.persistent(VaultSettings.CODEC).networkSynchronized(VaultSettings.STREAM_CODEC)
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<VaultCraftingData>> VAULT_CRAFTING =
            COMPONENTS.registerComponentType(
                    "vault_crafting",
                    builder -> builder.persistent(VaultCraftingData.CODEC).networkSynchronized(VaultCraftingData.STREAM_CODEC)
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<VaultCuttingData>> VAULT_CUTTING =
            COMPONENTS.registerComponentType(
                    "vault_cutting",
                    builder -> builder.persistent(VaultCuttingData.CODEC).networkSynchronized(VaultCuttingData.STREAM_CODEC)
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<VaultCompactingData>> VAULT_COMPACTING =
            COMPONENTS.registerComponentType(
                    "vault_compacting",
                    builder -> builder.persistent(VaultCompactingData.CODEC).networkSynchronized(VaultCompactingData.STREAM_CODEC)
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<VaultProcessingData>> VAULT_PROCESSING =
            COMPONENTS.registerComponentType(
                    "vault_processing",
                    builder -> builder.persistent(VaultProcessingData.CODEC).networkSynchronized(VaultProcessingData.STREAM_CODEC)
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<VaultSmithingData>> VAULT_SMITHING =
            COMPONENTS.registerComponentType(
                    "vault_smithing",
                    builder -> builder.persistent(VaultSmithingData.CODEC).networkSynchronized(VaultSmithingData.STREAM_CODEC)
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<VaultLogisticsData>> VAULT_LOGISTICS =
            COMPONENTS.registerComponentType(
                    "vault_logistics",
                    builder -> builder.persistent(VaultLogisticsData.CODEC).networkSynchronized(VaultLogisticsData.STREAM_CODEC)
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ItemContainerContents>> VAULT_CATEGORIES =
            COMPONENTS.registerComponentType(
                    "vault_categories",
                    builder -> builder.persistent(ItemContainerContents.CODEC).networkSynchronized(ItemContainerContents.STREAM_CODEC)
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> VAULT_SELECTED =
            COMPONENTS.registerComponentType(
                    "vault_selected",
                    builder -> builder.networkSynchronized(ByteBufCodecs.VAR_INT)
            );

    private HoseDataComponents() {
    }

    public static void register(final IEventBus modEventBus) {
        COMPONENTS.register(modEventBus);
    }
}
