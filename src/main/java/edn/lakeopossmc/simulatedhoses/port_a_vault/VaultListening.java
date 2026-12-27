package edn.lakeopossmc.simulatedhoses.port_a_vault;

import com.google.common.collect.MapMaker;
import com.google.common.collect.Multimap;
import com.simibubi.create.Create;
import com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorBlockEntity;
import com.simibubi.create.content.logistics.BigItemStack;
import com.simibubi.create.content.logistics.box.PackageItem;
import com.simibubi.create.content.logistics.packagePort.PackagePortTarget.ChainConveyorFrogportTarget;
import com.simibubi.create.content.logistics.packagePort.frogport.FrogportBlockEntity;
import com.simibubi.create.content.logistics.packager.InventorySummary;
import com.simibubi.create.content.logistics.packager.PackagerBlockEntity;
import com.simibubi.create.content.logistics.packager.PackagingRequest;
import com.simibubi.create.content.logistics.packagerLink.LogisticallyLinkedBehaviour;
import com.simibubi.create.content.logistics.packagerLink.LogisticsNetwork;
import com.simibubi.create.content.logistics.packagerLink.PackagerLinkBlockEntity;
import com.simibubi.create.content.logistics.stockTicker.PackageOrderWithCrafts;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

// --- THE LOGISTICS UPGRADE ANSWERING REQUESTS --- //
public final class VaultListening {
    private static final int STALE = 40;
    private static final int MAX_CONVEYORS = 1024;

    private static final Map<Object, Listener> LISTENERS = new WeakHashMap<>();
    private static final Map<Multimap<PackagerBlockEntity, PackagingRequest>, List<Shipment>> PENDING = new MapMaker().weakKeys().makeMap();

    private VaultListening() {
    }

    private record Listener(VaultAccess access, Level level, Vec3 base, @Nullable UUID owner, VaultLogisticsData.Listen mode, long seen, BlockPos conveyor,
                            Set<BlockPos> chains) {
    }

    private record Shipment(VaultAccess access, Level level, Vec3 base, @Nullable UUID owner, ItemStack item, int count, String address) {
    }

    //#region // --- KEEPING TRACK OF WHO'S LISTENING --- //
    public static void listen(final VaultAccess access, final Level level, final Vec3 base, @Nullable final UUID owner, final VaultLogisticsData.Listen mode) {
        final VaultLogistics.ChainSpot spot = mode == VaultLogisticsData.Listen.OFF ? null : VaultLogistics.nearestChain(level, base);
        if (spot == null) {
            LISTENERS.remove(access.vaultKey());
            return;
        }
        LISTENERS.put(access.vaultKey(), new Listener(access, level, base, owner, mode, level.getGameTime(), spot.conveyor(), connected(level, spot.conveyor())));
    }

    static Set<BlockPos> connected(final Level level, final BlockPos start) {
        final Set<BlockPos> found = new HashSet<>();
        final ArrayDeque<BlockPos> next = new ArrayDeque<>();
        found.add(start);
        next.add(start);
        while (!next.isEmpty() && found.size() < MAX_CONVEYORS) {
            final BlockPos pos = next.poll();
            if (!level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof final ChainConveyorBlockEntity chain)) {
                continue;
            }
            for (final BlockPos connection : chain.connections) {
                final BlockPos other = pos.offset(connection);
                if (found.add(other)) {
                    next.add(other);
                }
            }
        }
        return found;
    }

    private static List<Listener> listenersFor(final UUID network, @Nullable final String address) {
        final List<Listener> found = new ArrayList<>();
        if (LISTENERS.isEmpty()) {
            return found;
        }
        final LogisticsNetwork logistics = Create.LOGISTICS.logisticsNetworks.get(network);
        final UUID networkOwner = logistics == null ? null : logistics.owner;
        final List<Map.Entry<Level, BlockPos>> ports = new ArrayList<>();
        for (final LogisticallyLinkedBehaviour link : LogisticallyLinkedBehaviour.getAllPresent(network, false)) {
            final Level level = link.blockEntity.getLevel();
            if (level != null && link.blockEntity instanceof final PackagerLinkBlockEntity packagerLink) {
                final PackagerBlockEntity packager = packagerLink.getPackager();
                if (packager != null && level.getBlockEntity(packager.getBlockPos().above()) instanceof final FrogportBlockEntity port
                        && port.target instanceof final ChainConveyorFrogportTarget target
                        && target.be(level, port.getBlockPos()) instanceof final ChainConveyorBlockEntity chain) {
                    ports.add(Map.entry(level, chain.getBlockPos()));
                }
            }
        }
        for (final Listener listener : List.copyOf(LISTENERS.values())) {
            if (listener.level().getGameTime() - listener.seen() > STALE || listener.mode() == VaultLogisticsData.Listen.OFF
                    || listener.mode() == VaultLogisticsData.Listen.OWNED && (networkOwner == null || !networkOwner.equals(listener.owner()))) {
                continue;
            }
            final boolean nearby = ports.stream().anyMatch(port -> port.getKey() == listener.level() && listener.chains().contains(port.getValue()));
            final VaultLogisticsData data = VaultLogistics.active(listener.access());
            if (data == null || address != null && !data.ownAddress().isBlank() && PackageItem.matchAddress(address, data.ownAddress())) {
                continue;
            }
            if (!nearby || address != null && !(listener.level().getBlockEntity(listener.conveyor()) instanceof final ChainConveyorBlockEntity chain
                    && VaultLogistics.routable(listener.level(), chain, null, address))) {
                continue;
            }
            found.add(listener);
        }
        return found;
    }
    //#endregion

    //#region // --- OTHER VAULTS ANSWERING A VAULT --- //
    public static List<VaultAccess> answerersFor(final VaultAccess asking, final Level level, final Player player, final String address) {
        final List<VaultAccess> found = new ArrayList<>();
        final BlockPos conveyor = VaultLogistics.routeConveyor(asking, level);
        if (conveyor == null || LISTENERS.isEmpty()) {
            return found;
        }
        for (final Listener listener : List.copyOf(LISTENERS.values())) {
            if (listener.access().vaultKey() == asking.vaultKey() || listener.level() != level
                    || level.getGameTime() - listener.seen() > STALE || listener.mode() == VaultLogisticsData.Listen.OFF
                    || listener.mode() == VaultLogisticsData.Listen.OWNED && !player.getUUID().equals(listener.owner())
                    || !listener.chains().contains(conveyor)) {
                continue;
            }
            final VaultLogisticsData data = VaultLogistics.active(listener.access());
            if (data == null || !data.ownAddress().isBlank() && PackageItem.matchAddress(address, data.ownAddress())) {
                continue;
            }
            if (level.getBlockEntity(listener.conveyor()) instanceof final ChainConveyorBlockEntity chain && VaultLogistics.routable(level, chain, null, address)) {
                found.add(listener.access());
            }
        }
        return found;
    }

    public static void addStock(final List<VaultAccess> answerers, final Level level, final InventorySummary summary) {
        for (final VaultAccess access : answerers) {
            final VaultLogisticsData data = VaultLogistics.active(access);
            final VaultStorage storage = access.vaultStorage();
            for (int i = 0; i < storage.rowCount(); i++) {
                final ItemStack row = storage.rowItem(i);
                if (!row.isEmpty() && !PackageItem.isPackage(row) && data != null && VaultLogistics.allowed(level, data, row)) {
                    summary.add(row.copyWithCount(1), storage.countOf(row));
                }
            }
        }
    }

    public static int answer(final List<VaultAccess> answerers, final Level level, final ItemStack item, final int count, final String address) {
        if (PackageItem.isPackage(item)) {
            return 0;
        }
        final List<Shipment> shipments = new ArrayList<>();
        int missing = count;
        for (final VaultAccess access : answerers) {
            if (missing <= 0) {
                break;
            }
            final VaultLogisticsData data = VaultLogistics.active(access);
            final Listener listener = LISTENERS.get(access.vaultKey());
            if (data == null || listener == null || !VaultLogistics.allowed(level, data, item)) {
                continue;
            }
            final int sent = Math.min(missing, access.vaultStorage().countOf(item));
            if (sent > 0) {
                shipments.add(new Shipment(access, level, listener.base(), listener.owner(), item.copyWithCount(1), sent, address));
                missing -= sent;
            }
        }
        send(shipments);
        return count - missing;
    }
    //#endregion

    //#region // --- THE NETWORK'S STOCK --- //
    public static void addStock(final UUID network, final InventorySummary summary) {
        for (final Listener listener : listenersFor(network, null)) {
            final VaultStorage storage = listener.access().vaultStorage();
            final VaultLogisticsData data = VaultLogistics.active(listener.access());
            for (int i = 0; i < storage.rowCount(); i++) {
                final ItemStack row = storage.rowItem(i);
                if (!row.isEmpty() && !PackageItem.isPackage(row) && data != null && VaultLogistics.allowed(listener.level(), data, row)) {
                    summary.add(row.copyWithCount(1), storage.countOf(row));
                }
            }
        }
    }

    public static int stockOf(final UUID network, final ItemStack stack) {
        int count = 0;
        for (final Listener listener : listenersFor(network, null)) {
            final VaultLogisticsData data = VaultLogistics.active(listener.access());
            if (data != null && !PackageItem.isPackage(stack) && VaultLogistics.allowed(listener.level(), data, stack)) {
                count += listener.access().vaultStorage().countOf(stack);
            }
        }
        return count;
    }
    //#endregion

    //#region // --- ANSWERING ORDERS --- //
    public static void plan(final UUID network, final PackageOrderWithCrafts order, final String address,
                            final Multimap<PackagerBlockEntity, PackagingRequest> requests) {
        if (!order.orderedCrafts().isEmpty() || LISTENERS.isEmpty()) {
            return;
        }
        final List<Listener> listeners = listenersFor(network, address);
        if (listeners.isEmpty()) {
            return;
        }
        final List<Shipment> shipments = new ArrayList<>();
        for (final BigItemStack entry : order.stacks()) {
            if (entry.stack.isEmpty() || entry.count <= 0) {
                continue;
            }
            int missing = entry.count;
            for (final PackagingRequest request : requests.values()) {
                if (ItemStack.isSameItemSameComponents(request.item(), entry.stack)) {
                    missing -= request.getCount();
                }
            }
            for (final Listener listener : listeners) {
                if (missing <= 0) {
                    break;
                }
                final VaultLogisticsData data = VaultLogistics.active(listener.access());
                if (data == null || PackageItem.isPackage(entry.stack) || !VaultLogistics.allowed(listener.level(), data, entry.stack)) {
                    continue;
                }
                int taken = 0;
                for (final Shipment shipment : shipments) {
                    if (shipment.access() == listener.access() && ItemStack.isSameItemSameComponents(shipment.item(), entry.stack)) {
                        taken += shipment.count();
                    }
                }
                final int count = Math.min(missing, listener.access().vaultStorage().countOf(entry.stack) - taken);
                if (count > 0) {
                    shipments.add(new Shipment(listener.access(), listener.level(), listener.base(), listener.owner(), entry.stack.copyWithCount(1), count, address));
                    missing -= count;
                }
            }
        }
        if (!shipments.isEmpty()) {
            PENDING.put(requests, shipments);
        }
    }

    public static void ship(final Multimap<PackagerBlockEntity, PackagingRequest> requests) {
        final List<Shipment> shipments = PENDING.remove(requests);
        if (shipments != null) {
            send(shipments);
        }
    }

    private static void send(final List<Shipment> shipments) {
        final Map<VaultAccess, List<Shipment>> byVault = new java.util.IdentityHashMap<>();
        final List<VaultAccess> order = new ArrayList<>();
        for (final Shipment shipment : shipments) {
            byVault.computeIfAbsent(shipment.access(), access -> {
                order.add(access);
                return new ArrayList<>();
            }).add(shipment);
        }
        for (final VaultAccess access : order) {
            final List<Shipment> part = byVault.get(access);
            final VaultLogisticsData data = VaultLogistics.active(access);
            if (data == null) {
                continue;
            }
            final VaultStorage storage = access.vaultStorage();
            final List<ItemStack> outbox = new ArrayList<>(data.outbox());
            List<ItemStack> contents = new ArrayList<>();
            String address = part.getFirst().address();
            for (final Shipment shipment : part) {
                if (!shipment.address().equals(address) && !contents.isEmpty()) {
                    outbox.add(VaultLogistics.pack(contents, address));
                    contents = new ArrayList<>();
                }
                address = shipment.address();
                int left = shipment.count();
                while (left > 0) {
                    final ItemStack taken = storage.extract(shipment.item(), Math.min(left, shipment.item().getMaxStackSize()), false);
                    if (taken.isEmpty()) {
                        break;
                    }
                    left -= taken.getCount();
                    contents.add(taken);
                    if (contents.size() == VaultLogisticsData.SLOTS) {
                        outbox.add(VaultLogistics.pack(contents, address));
                        contents = new ArrayList<>();
                    }
                }
            }
            if (!contents.isEmpty()) {
                outbox.add(VaultLogistics.pack(contents, address));
            }
            VaultLogistics.setData(access, data.withOutbox(outbox));
            final Shipment first = part.getFirst();
            VaultLogistics.linkEffect(access, first.level(), first.base(), access instanceof VaultAccess.Worn && first.owner() != null
                    ? first.level().getPlayerByUUID(first.owner()) : null);
        }
    }
    //#endregion
}
