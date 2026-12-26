package edn.lakeopossmc.simulatedhoses.port_a_vault;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import com.simibubi.create.Create;
import com.simibubi.create.api.packager.InventoryIdentifier;
import com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorBlockEntity;
import com.simibubi.create.content.logistics.BigItemStack;
import com.simibubi.create.content.logistics.packagePort.PackagePortTarget.ChainConveyorFrogportTarget;
import com.simibubi.create.content.logistics.packagePort.frogport.FrogportBlockEntity;
import com.simibubi.create.content.logistics.packager.IdentifiedInventory;
import com.simibubi.create.content.logistics.packager.InventorySummary;
import com.simibubi.create.content.logistics.packager.PackagerBlockEntity;
import com.simibubi.create.content.logistics.packager.PackagingRequest;
import com.simibubi.create.content.logistics.packagerLink.LogisticallyLinkedBehaviour;
import com.simibubi.create.content.logistics.packagerLink.LogisticallyLinkedBehaviour.RequestType;
import com.simibubi.create.content.logistics.packagerLink.LogisticsManager;
import com.simibubi.create.content.logistics.packagerLink.PackagerLinkBlockEntity;
import com.simibubi.create.content.logistics.stockTicker.PackageOrder;
import com.simibubi.create.content.logistics.stockTicker.PackageOrderWithCrafts;
import net.createmod.catnip.data.Pair;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.apache.commons.lang3.mutable.MutableBoolean;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

// --- LOGISTICS UPGRADE REQUESTS --- //
public final class VaultRequests {
    public static final int MAX_ORDER = 5;
    public static final byte LOADING = -1;
    public static final byte OK = 0;
    public static final byte NO_ADDRESS = 1;
    public static final byte UNREACHABLE = 2;
    public static final byte NO_CHAIN = 3;
    public static final byte NOT_RECEIVING = 4;

    private static final Random RANDOM = new Random();

    private VaultRequests() {
    }

    public record Reach(byte status, List<LogisticallyLinkedBehaviour> links, List<VaultAccess> answerers) {
    }

    public static Reach reach(final Level level, final VaultAccess access, final Player player) {
        final VaultLogisticsData data = VaultLogistics.active(access);
        if (data == null || data.ownAddress().isBlank()) {
            return new Reach(NO_ADDRESS, List.of(), List.of());
        }
        if (!data.receive()) {
            return new Reach(NOT_RECEIVING, List.of(), List.of());
        }
        if (!VaultLogistics.onChain(access, level)) {
            return new Reach(NO_CHAIN, List.of(), List.of());
        }
        final List<LogisticallyLinkedBehaviour> links = new ArrayList<>();
        for (final UUID network : List.copyOf(Create.LOGISTICS.logisticsNetworks.keySet())) {
            if (!Create.LOGISTICS.mayInteract(network, player)) {
                continue;
            }
            for (final LogisticallyLinkedBehaviour link : LogisticallyLinkedBehaviour.getAllPresent(network, true)) {
                if (reaches(level, link, data.ownAddress())) {
                    links.add(link);
                }
            }
        }
        final List<VaultAccess> answerers = VaultListening.answerersFor(access, level, player, data.ownAddress());
        return new Reach(links.isEmpty() && answerers.isEmpty() ? UNREACHABLE : OK, links, answerers);
    }

    private static boolean reaches(final Level level, final LogisticallyLinkedBehaviour link, final String address) {
        if (link.blockEntity.getLevel() != level || !(link.blockEntity instanceof final PackagerLinkBlockEntity packagerLink)) {
            return false;
        }
        final PackagerBlockEntity packager = packagerLink.getPackager();
        return packager != null && level.getBlockEntity(packager.getBlockPos().above()) instanceof final FrogportBlockEntity port
                && port.target instanceof final ChainConveyorFrogportTarget target
                && target.be(level, port.getBlockPos()) instanceof final ChainConveyorBlockEntity chain
                && VaultLogistics.routable(level, chain, target.connection, address);
    }

    @Nullable
    private static InventoryIdentifier inventoryOf(final LogisticallyLinkedBehaviour link) {
        if (!(link.blockEntity instanceof final PackagerLinkBlockEntity packagerLink)) {
            return null;
        }
        final PackagerBlockEntity packager = packagerLink.getPackager();
        if (packager == null || !packager.targetInventory.hasInventory()) {
            return null;
        }
        final IdentifiedInventory inventory = packager.targetInventory.getIdentifiedInventory();
        return inventory == null ? null : inventory.identifier();
    }

    public static List<BigItemStack> stock(final Level level, final Reach reach) {
        final InventorySummary summary = new InventorySummary();
        final Set<InventoryIdentifier> counted = new HashSet<>();
        VaultListening.addStock(reach.answerers(), level, summary);
        for (final LogisticallyLinkedBehaviour link : reach.links()) {
            final InventoryIdentifier inventory = inventoryOf(link);
            if (inventory == null || counted.add(inventory)) {
                summary.add(link.getSummary(null));
            }
        }
        return summary.getStacksByCount();
    }

    @Nullable
    public static String order(final Level level, final VaultAccess access, final Player player, final PackageOrderWithCrafts order) {
        final Reach reach = reach(level, access, player);
        if (reach.status() != OK) {
            return statusKey(reach.status());
        }
        final List<BigItemStack> stacks = new ArrayList<>();
        for (final BigItemStack stack : order.stacks()) {
            if (!stack.stack.isEmpty() && stack.count > 0 && stacks.size() < MAX_ORDER) {
                stacks.add(new BigItemStack(stack.stack.copyWithCount(1), stack.count));
            }
        }
        if (stacks.isEmpty()) {
            return "logistics_request_empty";
        }
        final String address = VaultLogistics.active(access).ownAddress();
        final List<LogisticallyLinkedBehaviour> available = onePerInventory(reach.links());
        final Multimap<PackagerBlockEntity, PackagingRequest> requests = HashMultimap.create();
        final List<LogisticallyLinkedBehaviour> used = new ArrayList<>();
        MutableBoolean finalLink = new MutableBoolean(false);
        PackageOrderWithCrafts context = stacks.size() == order.stacks().size()
                ? new PackageOrderWithCrafts(new PackageOrder(stacks), order.orderedCrafts()) : PackageOrderWithCrafts.simple(stacks);
        final int orderId = RANDOM.nextInt();
        boolean missing = false;
        int fromVaults = 0;
        final List<BigItemStack> leftovers = new ArrayList<>();
        for (int i = 0; i < stacks.size(); i++) {
            final BigItemStack entry = stacks.get(i);
            int remaining = entry.count;
            final boolean finalEntry = i == stacks.size() - 1;
            for (final LogisticallyLinkedBehaviour link : available) {
                final int usedIndex = used.indexOf(link);
                final int linkIndex = usedIndex == -1 ? used.size() : usedIndex;
                MutableBoolean isFinal = new MutableBoolean(false);
                if (linkIndex == used.size() - 1) {
                    isFinal = finalLink;
                }
                final Pair<PackagerBlockEntity, PackagingRequest> request = link.processRequest(entry.stack, remaining, address, linkIndex, isFinal, orderId,
                        context, null);
                if (request == null) {
                    continue;
                }
                requests.put(request.getFirst(), request.getSecond());
                final int processed = request.getSecond().getCount();
                if (processed > 0 && usedIndex == -1) {
                    context = null;
                    used.add(link);
                    finalLink = isFinal;
                }
                remaining -= processed;
                if (remaining > 0) {
                    continue;
                }
                if (finalEntry) {
                    finalLink.setTrue();
                }
                break;
            }
            if (remaining > 0) {
                leftovers.add(new BigItemStack(entry.stack, remaining));
            }
        }
        for (final PackagerBlockEntity packager : requests.keySet()) {
            if (packager.isTooBusyFor(RequestType.PLAYER)) {
                return "logistics_request_busy";
            }
        }
        for (final BigItemStack leftover : leftovers) {
            final int answered = VaultListening.answer(reach.answerers(), level, leftover.stack, leftover.count, address);
            fromVaults += answered;
            missing |= answered < leftover.count;
        }
        if (requests.isEmpty() && fromVaults == 0) {
            return "logistics_request_none";
        }
        if (!requests.isEmpty()) {
            LogisticsManager.performPackageRequests(requests);
        }
        VaultLogistics.expect(access, level, requests.values().stream().mapToInt(PackagingRequest::getCount).sum() + fromVaults);
        return missing ? "logistics_request_partial" : null;
    }

    public static String statusKey(final byte status) {
        return switch (status) {
            case LOADING -> "logistics_request_loading";
            case NO_ADDRESS -> "logistics_request_no_address";
            case NO_CHAIN -> "logistics_request_no_chain";
            case NOT_RECEIVING -> "logistics_request_not_receiving";
            default -> "logistics_request_unreachable";
        };
    }

    private static List<LogisticallyLinkedBehaviour> onePerInventory(final List<LogisticallyLinkedBehaviour> links) {
        final Map<InventoryIdentifier, List<LogisticallyLinkedBehaviour>> byInventory = new LinkedHashMap<>();
        final List<LogisticallyLinkedBehaviour> picked = new ArrayList<>();
        for (final LogisticallyLinkedBehaviour link : links) {
            final InventoryIdentifier inventory = inventoryOf(link);
            if (inventory == null) {
                picked.add(link);
            } else {
                byInventory.computeIfAbsent(inventory, key -> new ArrayList<>()).add(link);
            }
        }
        for (final List<LogisticallyLinkedBehaviour> group : byInventory.values()) {
            picked.add(group.get(RANDOM.nextInt(group.size())));
        }
        return picked;
    }
}
