package edn.lakeopossmc.simulatedhoses.port_a_vault.client;

import com.simibubi.create.foundation.utility.CreateLang;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultCompactingData;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultCompactingUpgradeItem;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultCraftingData;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultCraftingUpgradeItem;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultCuttingData;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultCuttingUpgradeItem;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultLogisticsData;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultLogisticsUpgradeItem;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultMute;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultProcessingData;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultProcessingUpgradeItem;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultSmithingData;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultSmithingUpgradeItem;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultUpgradeItem;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.ArrayList;
import java.util.List;

// --- UPGRADE ITEM TOOLTIPS --- //
public final class VaultUpgradeTooltips {
    private static final String GUI = "simulatedhoses.gui.port_a_vault.";
    private static final String TIP = "simulatedhoses.tooltip.port_a_vault_upgrade.";
    private static final ChatFormatting VALUE = ChatFormatting.AQUA;
    private static final int MIN_DOTS = 3;

    private VaultUpgradeTooltips() {
    }

    public static void onTooltip(final ItemTooltipEvent event) {
        final ItemStack stack = event.getItemStack();
        if (!(stack.getItem() instanceof VaultUpgradeItem)) {
            return;
        }
        final List<Component> settings = settings(stack);
        if (settings.isEmpty()) {
            return;
        }
        final String[] hold = Component.translatable(TIP + "hold_for_settings", "$").getString().split("\\$");
        if (hold.length != 2) {
            return;
        }
        final boolean ctrl = Screen.hasControlDown();
        final MutableComponent hint = Component.empty();
        hint.append(Component.literal(hold[0]).withStyle(ChatFormatting.DARK_GRAY));
        hint.append(CreateLang.translateDirect("tooltip.keyCtrl").plainCopy().withStyle(ctrl ? ChatFormatting.WHITE : ChatFormatting.GRAY));
        hint.append(Component.literal(hold[1]).withStyle(ChatFormatting.DARK_GRAY));
        final List<Component> tooltip = event.getToolTip();
        final List<Component> added = new ArrayList<>();
        added.add(hint);
        if (ctrl) {
            added.add(CommonComponents.EMPTY);
            added.addAll(settings);
        }
        tooltip.addAll(Math.min(1, tooltip.size()), added);
    }

    private record Row(MutableComponent label, Component value) {
    }

    private static List<Component> settings(final ItemStack stack) {
        final List<Row> rows = new ArrayList<>();
        ItemContainerContents held = ItemContainerContents.EMPTY;
        if (stack.getItem() instanceof VaultCraftingUpgradeItem) {
            final VaultCraftingData data = VaultCraftingUpgradeItem.data(stack);
            rows.add(row("crafting_target", target(data.shiftToVault())));
            rows.add(row("crafting_refill", onOff(data.refill())));
            held = data.grid();
        } else if (stack.getItem() instanceof VaultCuttingUpgradeItem) {
            final VaultCuttingData data = VaultCuttingUpgradeItem.data(stack);
            rows.add(row("crafting_target", target(data.shiftToVault())));
            rows.add(row("crafting_refill", onOff(data.refill())));
            held = data.input();
        } else if (stack.getItem() instanceof VaultCompactingUpgradeItem) {
            final VaultCompactingData data = VaultCompactingUpgradeItem.data(stack);
            rows.add(row("compacting_auto", auto(data.auto())));
            rows.add(row("compacting_two", onOff(data.twoByTwoOnly())));
            rows.add(row("compacting_reversible", onOff(data.onlyReversible())));
            rows.add(count("filters", data.filters()));
        } else if (stack.getItem() instanceof VaultProcessingUpgradeItem) {
            final VaultProcessingData data = VaultProcessingUpgradeItem.data(stack);
            rows.add(row("processing_auto", auto(data.automation())));
            rows.add(row("processing_fuel", onOff(data.refillFuel())));
            rows.add(row("processing_feed", onOff(data.autoFeed())));
            rows.add(count("filters", data.filters()));
            rows.add(count("feed_filters", data.feedFilters()));
            held = data.slots();
        } else if (stack.getItem() instanceof VaultSmithingUpgradeItem) {
            held = VaultSmithingUpgradeItem.data(stack).slots();
        } else if (stack.getItem() instanceof VaultLogisticsUpgradeItem) {
            final VaultLogisticsData data = VaultLogisticsUpgradeItem.data(stack);
            rows.add(new Row(Component.translatable(GUI + "logistics_own_address"), address(data.ownAddress())));
            rows.add(new Row(Component.translatable(TIP + "send_address"), address(data.address())));
            rows.add(row("logistics_receive", onOff(data.receive())));
            rows.add(row("logistics_auto_send", onOff(data.autoSend())));
            rows.add(row("logistics_listen", Component.translatable(GUI + "logistics_listen." + data.listen().getSerializedName())
                    .withStyle(data.listen() == VaultLogisticsData.Listen.OFF ? ChatFormatting.RED : ChatFormatting.GREEN)));
            rows.add(row("logistics_auto_unpack", onOff(data.autoUnpack())));
            rows.add(row("logistics_receive_worn", onOff(data.receiveWorn())));
            rows.add(row("logistics_worn_automation", onOff(data.wornAutomation())));
            rows.add(count("filters", data.filters()));
            if (!data.outbox().isEmpty()) {
                rows.add(new Row(Component.translatable(TIP + "outbox"), number(data.outbox().size())));
            }
            held = data.slots();
        }
        final String sound = stack.getItem() instanceof VaultCuttingUpgradeItem ? "cutting_sound"
                : stack.getItem() instanceof VaultCompactingUpgradeItem ? "compacting_sound"
                : stack.getItem() instanceof VaultProcessingUpgradeItem ? "processing_sound"
                : stack.getItem() instanceof VaultLogisticsUpgradeItem ? "logistics_sound" : null;
        if (sound != null) {
            rows.add(row(sound, onOff(!VaultMute.of(stack))));
        }
        final List<Component> lines = aligned(rows);
        items(lines, held);
        return lines;
    }

    private static List<Component> aligned(final List<Row> rows) {
        final List<Component> lines = new ArrayList<>();
        final Font font = Minecraft.getInstance().font;
        final int dot = font.width(".");
        int widest = 0;
        for (final Row row : rows) {
            widest = Math.max(widest, font.width(row.label()));
        }
        final int target = widest + MIN_DOTS * dot;
        for (final Row row : rows) {
            final int dots = Math.max(MIN_DOTS, (target - font.width(row.label()) + dot - 1) / dot);
            lines.add(row.label().copy().append(".".repeat(dots)).withStyle(ChatFormatting.GRAY).append(row.value()));
        }
        return lines;
    }

    private static Row row(final String key, final Component value) {
        return new Row(Component.literal(Component.translatable(GUI + key, "").getString().strip()), value);
    }

    private static Component target(final boolean vault) {
        return vault ? Component.translatable(GUI + "target_vault").withStyle(ChatFormatting.GOLD)
                : Component.translatable(GUI + "target_inventory").withStyle(VALUE);
    }

    private static Component onOff(final boolean on) {
        return Component.translatable(GUI + (on ? "value_on" : "value_off")).withStyle(on ? ChatFormatting.GREEN : ChatFormatting.RED);
    }

    private static Component auto(final VaultCompactingData.Auto auto) {
        return Component.translatable(GUI + (auto == VaultCompactingData.Auto.OFF ? "value_off" : "compacting_auto." + auto.getSerializedName()))
                .withStyle(auto == VaultCompactingData.Auto.OFF ? ChatFormatting.RED : ChatFormatting.GREEN);
    }

    private static Component address(final String address) {
        return address.isBlank() ? Component.translatable(TIP + "none").withStyle(ChatFormatting.DARK_GRAY)
                : Component.literal(address).withStyle(VALUE);
    }

    private static Component number(final long value) {
        return Component.literal(Long.toString(value)).withStyle(VALUE);
    }

    private static Row count(final String key, final ItemContainerContents contents) {
        return new Row(Component.translatable(TIP + key), number(contents.nonEmptyStream().count()));
    }

    private static void items(final List<Component> lines, final ItemContainerContents contents) {
        final List<ItemStack> held = contents.nonEmptyStream().toList();
        if (held.isEmpty()) {
            return;
        }
        lines.add(Component.translatable(TIP + "items").withStyle(ChatFormatting.GRAY));
        for (final ItemStack item : held) {
            lines.add(Component.translatable(TIP + "item", item.getHoverName(), item.getCount()).withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
