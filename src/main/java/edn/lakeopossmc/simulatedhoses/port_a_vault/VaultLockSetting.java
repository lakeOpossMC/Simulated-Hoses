package edn.lakeopossmc.simulatedhoses.port_a_vault;

import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.gui.AllIcons;

// --- THE LOCK WIDGET STATES --- //
public enum VaultLockSetting implements INamedIconOptions {
    LOCKED(AllIcons.I_CONFIG_LOCKED, "vault_locked"),
    OPEN(AllIcons.I_CONFIG_UNLOCKED, "vault_open");

    private final AllIcons icon;
    private final String translationKey;

    VaultLockSetting(final AllIcons icon, final String name) {
        this.icon = icon;
        this.translationKey = "simulatedhoses.generic." + name;
    }

    public static VaultLockSetting of(final boolean locked) {
        return locked ? LOCKED : OPEN;
    }

    @Override
    public AllIcons getIcon() {
        return this.icon;
    }

    @Override
    public String getTranslationKey() {
        return this.translationKey;
    }
}
