package edn.lakeopossmc.simulatedhoses.client;

import edn.lakeopossmc.simulatedhoses.SimulatedHosesMod;
import net.createmod.catnip.lang.LangBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.ArrayList;
import java.util.List;

// --- GOGGLE ROWS WITH DOT LEADERS --- //
public final class GoggleRows {
    private static final int MIN_DOTS = 3;

    private final List<MutableComponent> labels = new ArrayList<>();
    private final List<MutableComponent> values = new ArrayList<>();

    public void add(final MutableComponent label, final MutableComponent value) {
        this.labels.add(label);
        this.values.add(value);
    }

    public void addTo(final List<Component> tooltip) {
        final Font font = Minecraft.getInstance().font;
        final int dot = font.width(".");
        int widest = 0;
        for (final MutableComponent label : this.labels) {
            widest = Math.max(widest, font.width(label));
        }
        final int target = widest + MIN_DOTS * dot;
        for (int i = 0; i < this.labels.size(); i++) {
            final MutableComponent label = this.labels.get(i);
            final int dots = Math.max(MIN_DOTS, (target - font.width(label) + dot - 1) / dot);
            new LangBuilder(SimulatedHosesMod.MOD_ID)
                    .add(label.append(".".repeat(dots)).withStyle(ChatFormatting.GRAY).append(this.values.get(i)))
                    .forGoggles(tooltip, 1);
        }
    }
}
