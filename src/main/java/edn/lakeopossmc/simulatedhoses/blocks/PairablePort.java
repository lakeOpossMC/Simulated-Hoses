package edn.lakeopossmc.simulatedhoses.blocks;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

// --- A PORT THAT CAN LOCK FACE TO FACE WITH ANOTHER OF ITS KIND --- //
// * Fluid quick connects and flexible auger ports
public interface PairablePort {
    SmartBlockEntity pairingOwner();

    PortPairing getPairing();

    Direction getPortFacing();

    // * Centre of the port face, in the owner's block space
    Vec3 getPairFacePosition();

    boolean isPortRetracted();

    // * Has a connector of its own docked
    boolean hasDockedConnector();

    // * Called on both sides just before and just after a pair forms or breaks
    default void beforePairChange() {
    }

    default void afterPairChange() {
    }
}
