package edn.lakeopossmc.simulatedhoses.blocks;

import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;

// --- ANYTHING A CONNECTOR CAN DOCK INTO --- //
public interface ConnectorDock {
    @Nullable
    BlockPos getCoupledConnectorPos();

    // * Lets the connector go
    void pop(boolean pulled);

    // * How hard someone is pulling the docked connector, out of max
    void setPullStrain(int strain, int max);
}
