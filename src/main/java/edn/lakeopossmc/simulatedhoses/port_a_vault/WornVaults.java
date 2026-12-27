package edn.lakeopossmc.simulatedhoses.port_a_vault;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

// --- WHETHER A WORN VAULT IS OPEN --- //
public final class WornVaults {
    private static final int HATCH_TICKS = 10;
    private static final Map<LivingEntity, Integer> HATCH = new WeakHashMap<>();
    private static final Set<LivingEntity> VIEWING = Collections.newSetFromMap(new WeakHashMap<>());
    private static final Set<LivingEntity> OPEN = Collections.newSetFromMap(new WeakHashMap<>());
    private static final IntSet CLIENT_OPEN = new IntOpenHashSet();

    private WornVaults() {
    }

    //#region // --- SERVER --- //
    public static void hatchUsed(final LivingEntity wearer) {
        HATCH.put(wearer, HATCH_TICKS);
        update(wearer);
    }

    public static void guiOpened(final Player wearer) {
        VIEWING.add(wearer);
        update(wearer);
    }

    public static void guiClosed(final Player wearer) {
        VIEWING.remove(wearer);
        update(wearer);
    }

    public static void tick(final ServerTickEvent.Post event) {
        for (final ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            final ItemStack worn = WornVaultSlots.find(player);
            if (worn.getItem() instanceof PortAVaultItem && VaultCompacting.compactedSinceSound(worn)
                    && !VaultMute.in(worn, VaultCompactingUpgradeItem.class)) {
                PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new PortAVaultPackets.PressSound(player.getX(), player.getY() + 1, player.getZ()));
            }
            VaultLogistics.tickWorn(player, worn);
        }
        if (event.getServer().getTickCount() % VaultCompacting.PERIOD == 0) {
            for (final ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
                final ItemStack worn = WornVaultSlots.find(player);
                if (worn.getItem() instanceof PortAVaultItem) {
                    VaultCompacting.periodic(VaultAccess.Worn.of(worn), player.level());
                }
            }
        }
        if (event.getServer().getTickCount() % VaultProcessing.STEP == 0) {
            for (final ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
                final ItemStack worn = WornVaultSlots.find(player);
                if (worn.getItem() instanceof PortAVaultItem) {
                    final VaultAccess access = VaultAccess.Worn.of(worn);
                    VaultProcessing.tick(access, player.serverLevel(), player.position(),
                            payload -> PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, payload));
                    VaultProcessing.feed(player, access);
                }
            }
        }
        for (final LivingEntity wearer : new ArrayList<>(HATCH.keySet())) {
            final int left = HATCH.get(wearer) - 1;
            if (left > 0) {
                HATCH.put(wearer, left);
            } else {
                HATCH.remove(wearer);
                update(wearer);
            }
        }
    }

    public static void onStartTracking(final PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof final LivingEntity wearer && OPEN.contains(wearer) && event.getEntity() instanceof final ServerPlayer player) {
            PacketDistributor.sendToPlayer(player, new PortAVaultPackets.WornOpen(wearer.getId(), true));
        }
    }

    private static void update(final LivingEntity wearer) {
        final boolean open = HATCH.containsKey(wearer) || VIEWING.contains(wearer);
        if (open == OPEN.contains(wearer)) {
            return;
        }
        if (open) {
            OPEN.add(wearer);
        } else {
            OPEN.remove(wearer);
        }
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(wearer, new PortAVaultPackets.WornOpen(wearer.getId(), open));
    }
    //#endregion

    //#region // --- CLIENT --- //
    public static void receive(final PortAVaultPackets.WornOpen packet) {
        if (packet.open()) {
            CLIENT_OPEN.add(packet.entityId());
        } else {
            CLIENT_OPEN.remove(packet.entityId());
        }
    }

    public static boolean isOpen(final int entityId) {
        return CLIENT_OPEN.contains(entityId);
    }

    public static void clientReset() {
        CLIENT_OPEN.clear();
    }
    //#endregion
}
