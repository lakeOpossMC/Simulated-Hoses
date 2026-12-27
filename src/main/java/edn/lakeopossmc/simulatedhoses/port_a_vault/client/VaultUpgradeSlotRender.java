package edn.lakeopossmc.simulatedhoses.port_a_vault.client;

// --- ANIMATED UPGRADES --- //
public final class VaultUpgradeSlotRender {
    private static boolean active;

    private VaultUpgradeSlotRender() {
    }

    public static boolean active() {
        return active;
    }

    static void setActive(final boolean on) {
        active = on;
    }
}
