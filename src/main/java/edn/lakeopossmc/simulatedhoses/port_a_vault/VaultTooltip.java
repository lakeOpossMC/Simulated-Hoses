package edn.lakeopossmc.simulatedhoses.port_a_vault;

import net.minecraft.world.inventory.tooltip.TooltipComponent;

// --- ITEM SHOWS ON HOVER --- //
public record VaultTooltip(VaultContents contents, int selected, int capacityLevel) implements TooltipComponent {
}
