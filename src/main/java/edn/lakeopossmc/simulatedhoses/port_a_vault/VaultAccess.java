package edn.lakeopossmc.simulatedhoses.port_a_vault;

import edn.lakeopossmc.simulatedhoses.HoseDataComponents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import net.minecraft.world.item.component.ItemContainerContents;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface VaultAccess {
    VaultStorage vaultStorage();

    void vaultChanged();

    boolean canAccess(Player player);

    boolean isLocked();

    void setLocked(boolean locked);

    @Nullable
    UUID owner();

    void setOwner(UUID owner);

    VaultUpgrades upgrades();

    VaultSettings settings();

    List<ItemStack> categories();

    void setCategories(List<ItemStack> categories);

    static List<ItemStack> categories(final ItemStack stack) {
        return stack.getOrDefault(HoseDataComponents.VAULT_CATEGORIES.get(), ItemContainerContents.EMPTY).nonEmptyStream().map(ItemStack::copy).toList();
    }

    VaultDye color();

    boolean isEnchanted();

    void setSettings(VaultSettings settings);

    default boolean isHatchOpen() {
        return this.settings().hatch();
    }

    void setUpgrades(VaultUpgrades upgrades);

    default boolean mayAdministrate(final Player player) {
        final UUID owner = this.owner();
        return owner == null || owner.equals(player.getUUID());
    }

    default Object vaultKey() {
        return this;
    }

    default boolean mayOpen(final Player player) {
        return !this.isLocked() || this.mayAdministrate(player);
    }

    default boolean mayDeposit(final Player player) {
        return this.mayOpen(player) || this.settings().mailbox();
    }

    final class Worn implements VaultAccess {
        private static final Map<ItemStack, Worn> OPEN = Collections.synchronizedMap(new IdentityHashMap<>());
        private final ItemStack stack;
        private final VaultStorage storage;

        public static Worn of(final ItemStack stack) {
            final Worn open = OPEN.get(stack);
            return open != null ? open : new Worn(stack);
        }

        public static void opened(final Worn access) {
            OPEN.put(access.stack, access);
        }

        public static void closed(final Worn access) {
            OPEN.remove(access.stack, access);
        }

        public Worn(final ItemStack stack) {
            this.stack = stack;
            this.storage = VaultStorage.of(stack.getOrDefault(HoseDataComponents.VAULT_CONTENTS.get(), VaultContents.EMPTY))
                    .withLevel(VaultStorage.capacityLevel(stack))
                    .onInsert(this::compactInserted);
        }

        @Override
        public VaultStorage vaultStorage() {
            return this.storage;
        }

        @Override
        public Object vaultKey() {
            return this.stack;
        }

        private void compactInserted(final ItemStack variant) {
            final MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            if (server != null && server.isSameThread()) {
                VaultCompacting.onInsert(this, server.overworld(), variant);
                VaultProcessing.onInsert(this, server.overworld(), variant);
            }
        }

        @Override
        public void vaultChanged() {
            final VaultContents contents = this.storage.toContents();
            if (contents.isEmpty()) {
                this.stack.remove(HoseDataComponents.VAULT_CONTENTS.get());
            } else {
                this.stack.set(HoseDataComponents.VAULT_CONTENTS.get(), contents);
            }
        }

        @Override
        public boolean canAccess(final Player player) {
            return WornVaultSlots.find(player) == this.stack;
        }

        @Override
        public boolean isLocked() {
            return this.stack.getOrDefault(HoseDataComponents.VAULT_LOCKED.get(), false);
        }

        @Override
        public void setLocked(final boolean locked) {
            if (locked) {
                this.stack.set(HoseDataComponents.VAULT_LOCKED.get(), true);
            } else {
                this.stack.remove(HoseDataComponents.VAULT_LOCKED.get());
            }
        }

        @Override
        public @Nullable UUID owner() {
            return this.stack.get(HoseDataComponents.VAULT_OWNER.get());
        }

        @Override
        public void setOwner(final UUID owner) {
            this.stack.set(HoseDataComponents.VAULT_OWNER.get(), owner);
        }

        @Override
        public VaultSettings settings() {
            return VaultSettings.of(this.stack);
        }

        @Override
        public List<ItemStack> categories() {
            return VaultAccess.categories(this.stack);
        }

        @Override
        public void setCategories(final List<ItemStack> categories) {
            if (categories.isEmpty()) {
                this.stack.remove(HoseDataComponents.VAULT_CATEGORIES.get());
            } else {
                this.stack.set(HoseDataComponents.VAULT_CATEGORIES.get(), ItemContainerContents.fromItems(categories));
            }
        }

        @Override
        public VaultDye color() {
            return PortAVaultItem.color(this.stack);
        }

        @Override
        public boolean isEnchanted() {
            return this.stack.isEnchanted();
        }

        @Override
        public void setSettings(final VaultSettings settings) {
            VaultSettings.set(this.stack, settings);
        }

        @Override
        public VaultUpgrades upgrades() {
            return this.stack.getOrDefault(HoseDataComponents.VAULT_UPGRADES.get(), VaultUpgrades.EMPTY);
        }

        @Override
        public void setUpgrades(final VaultUpgrades upgrades) {
            if (upgrades.isEmpty()) {
                this.stack.remove(HoseDataComponents.VAULT_UPGRADES.get());
            } else {
                this.stack.set(HoseDataComponents.VAULT_UPGRADES.get(), upgrades);
            }
        }
    }
}
