package edn.lakeopossmc.simulatedhoses.port_a_vault;

import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorBlockEntity;
import com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorBlockEntity.ConnectionStats;
import com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorPackage;
import com.simibubi.create.content.kinetics.chainConveyor.ChainConveyorRoutingTable;
import com.simibubi.create.content.logistics.BigItemStack;
import com.simibubi.create.content.logistics.box.PackageItem;
import com.simibubi.create.content.logistics.box.PackageStyles;
import com.simibubi.create.content.logistics.filter.FilterItemStack;
import com.simibubi.create.content.logistics.packagePort.PackagePortTarget;
import com.simibubi.create.content.logistics.packagePort.PackagePortTarget.ChainConveyorFrogportTarget;
import com.simibubi.create.content.logistics.stockTicker.PackageOrderWithCrafts;
import com.simibubi.create.infrastructure.config.AllConfigs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Containers;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

// --- LOGISTICS UPGRADE --- //
public final class VaultLogistics {
    public static final float SPIT_SPEED = 0.1F;
    public static final int SPIT_TICKS = 10;
    private static final int DEPOSIT_TICK = 5;
    private static final double WORN_BASE = 0.75;
    private static final int LOOP_STEPS = 36;

    public static final int AUTO_INTERVAL = 10;
    private static final int WORN_AUTO_COOLDOWN = 60;
    public static final int CATCH_INTERVAL = 2;
    private static final double INTERRUPT_DISTANCE = 8;
    private static final float LOOP_GAP = 30;
    private static final float TRAVEL_GAP = 1;

    public static final String CANNOT_SEND = "logistics_cannot_send";
    public static final String NO_ROUTE = "logistics_no_route";
    public static final String BUSY = "logistics_busy";
    public static final String WAITING = "logistics_waiting";

    private static final Map<UUID, Spit> WORN = new HashMap<>();
    private static final Map<UUID, Long> WORN_LAST_AUTO = new HashMap<>();
    private static final Map<UUID, Long> WORN_REQUESTS = new HashMap<>();
    private static final Map<Object, Long> ON_CHAIN = new WeakHashMap<>();
    private static final Map<Object, Route> ROUTES = new WeakHashMap<>();
    private static final int WORN_REQUEST_HOLD = 1200;
    private static final Map<Object, Awaiting> AWAITING = new WeakHashMap<>();
    private static final int AWAIT_LIMIT = 12000;
    public static final int PORT_INTERVAL = 10;
    private static final Map<Object, Boolean> QUEUED = new WeakHashMap<>();

    private VaultLogistics() {
    }

    private record Spit(ItemStack box, PackagePortTarget target, BlockPos conveyor, int ticks, boolean catching, ResourceKey<Level> dimension,
                        Vec3 origin) {
        Spit tick(final Vec3 now) {
            return new Spit(this.box, this.target, this.conveyor, this.ticks + 1, this.catching, this.dimension, now);
        }
    }

    private record Route(Level level, BlockPos conveyor, String address) {
    }

    public record Awaiting(int items, long since) {
    }

    public record ChainSpot(ChainConveyorFrogportTarget target, BlockPos conveyor, Vec3 position) {
    }

    public static double range() {
        return AllConfigs.server().logistics.packagePortRange.get();
    }

    //#region // --- SOUNDS --- //
    public static boolean muted(final VaultAccess access) {
        return VaultMute.in(access.upgrades(), VaultLogisticsUpgradeItem.class);
    }

    public static void frogOpenSound(final Level level, final Vec3 at, final boolean muted) {
        if (!muted) {
            AllSoundEvents.FROGPORT_OPEN.playAt(level, at, 0.5F, 1, false);
        }
    }

    public static void frogCloseSound(final Level level, final Vec3 at, final boolean muted) {
        if (!muted) {
            AllSoundEvents.FROGPORT_CLOSE.playAt(level, at, 1.0F, 1.25F + level.random.nextFloat() * 0.25F, false);
        }
    }

    public static void frogSpitSound(final Level level, final Vec3 at, final boolean muted) {
        if (!muted) {
            AllSoundEvents.FROGPORT_OPEN.playAt(level, at, 0.5F, 1, false);
            AllSoundEvents.FROGPORT_DEPOSIT.playAt(level, at, 1, 1, false);
        }
    }

    public static void frogCatchSound(final Level level, final Vec3 at, final boolean muted) {
        if (!muted) {
            AllSoundEvents.FROGPORT_OPEN.playAt(level, at, 0.5F, 1, false);
            AllSoundEvents.FROGPORT_CATCH.playAt(level, at, 1, 1, false);
        }
    }

    public static final int PACKAGE_SOUND = 0;
    public static final int LINK_SOUND = 1;
    public static final int REQUEST_SOUND = 2;
    private static final double SOUND_RANGE = 24;

    public static void logisticsSound(final VaultAccess access, final Level level, final Vec3 at, final int sound) {
        if (level instanceof final ServerLevel server && !muted(access)) {
            PacketDistributor.sendToPlayersNear(server, null, at.x, at.y, at.z, SOUND_RANGE, new PortAVaultPackets.LogisticsSound(sound, at.x, at.y, at.z));
        }
    }

    public static void playLogisticsSound(final Level level, final PortAVaultPackets.LogisticsSound packet) {
        final Vec3 at = new Vec3(packet.x(), packet.y(), packet.z());
        switch (packet.sound()) {
            case PACKAGE_SOUND -> AllSoundEvents.PACKAGER.playAt(level, at, 1, 1, true);
            case LINK_SOUND -> AllSoundEvents.STOCK_LINK.playAt(level, at, 1, 1, false);
            case REQUEST_SOUND -> AllSoundEvents.STOCK_TICKER_REQUEST.playAt(level, at, 1, 1, false);
            default -> {
            }
        }
    }

    public static void landSound(final Level level, final Vec3 at, final boolean muted) {
        if (!muted) {
            level.playLocalSound(at.x, at.y, at.z, SoundEvents.CHAIN_STEP, SoundSource.BLOCKS, 0.25F, 1.2F, false);
        }
    }
    //#endregion

    //#region // --- PACKING --- //
    public static boolean canPack(final ItemStack stack) {
        return VaultStorage.canStore(stack) && !PackageItem.isPackage(stack);
    }

    public static ItemStack pack(final List<ItemStack> items, final String address) {
        final ItemStack box = PackageItem.containing(items);
        if (!address.isBlank()) {
            PackageItem.addAddress(box, address);
        }
        return box;
    }

    @Nullable
    public static ServerPlayer wearer(final Level level, final ItemStack stack) {
        for (final Player player : level.players()) {
            if (player instanceof final ServerPlayer serverPlayer && WornVaultSlots.find(player) == stack) {
                return serverPlayer;
            }
        }
        return null;
    }

    public static void giveBack(@Nullable final VaultAccess access, final ItemStack box, final Level level, final Vec3 at) {
        if (access != null && access.vaultStorage().insert(box, box.getCount(), false) > 0) {
            access.vaultChanged();
            return;
        }
        Containers.dropItemStack(level, at.x, at.y, at.z, box);
    }

    @Nullable
    public static VaultLogisticsData active(final VaultAccess access) {
        final VaultUpgrades upgrades = access.upgrades();
        final int slot = VaultLogisticsUpgradeItem.slotIn(upgrades);
        return slot >= 0 && upgrades.isOn(slot) ? VaultLogisticsUpgradeItem.data(upgrades.items().get(slot)) : null;
    }

    public static void setData(final VaultAccess access, final VaultLogisticsData data) {
        final VaultUpgrades upgrades = access.upgrades();
        final int slot = VaultLogisticsUpgradeItem.slotIn(upgrades);
        if (slot >= 0) {
            access.setUpgrades(upgrades.with(slot, VaultLogisticsUpgradeItem.withData(upgrades.items().get(slot), data)));
            access.vaultChanged();
        }
    }
    //#endregion

    //#region // --- RECEIVING --- //
    public static boolean hasRoom(final VaultAccess access, final ItemStack box) {
        return access.vaultStorage().insert(box, 1, true) > 0;
    }

    public static void deliver(@Nullable final VaultAccess access, final ItemStack box, final Level level, final Vec3 at) {
        deliver(access, box, level, at, at);
    }

    private static void deliver(@Nullable final VaultAccess access, final ItemStack box, final Level level, final Vec3 at, final Vec3 chainBase) {
        if (access == null) {
            Containers.dropItemStack(level, at.x, at.y, at.z, box);
            return;
        }
        final VaultLogisticsData data = active(access);
        final VaultStorage storage = access.vaultStorage();
        if (data != null && !data.ownAddress().isBlank() && PackageItem.matchAddress(box, data.ownAddress())) {
            int items = 0;
            final ItemStackHandler contents = PackageItem.getContents(box);
            for (int i = 0; i < contents.getSlots(); i++) {
                items += contents.getStackInSlot(i).getCount();
            }
            arrived(access, items);
        }
        if (data != null && data.autoUnpack() && unboxable(access, data, box, level, chainBase)) {
            final ItemStackHandler contents = PackageItem.getContents(box);
            final List<ItemStack> items = new ArrayList<>();
            int weight = 0;
            boolean storable = true;
            for (int i = 0; i < contents.getSlots(); i++) {
                final ItemStack stack = contents.getStackInSlot(i);
                if (!stack.isEmpty()) {
                    items.add(stack.copy());
                    weight += VaultStorage.weight(stack) * stack.getCount();
                    storable &= VaultStorage.canStore(stack);
                }
            }
            if (storable && weight <= storage.free()) {
                for (final ItemStack stack : items) {
                    final int inserted = storage.insert(stack, stack.getCount(), false);
                    if (inserted < stack.getCount()) {
                        Containers.dropItemStack(level, at.x, at.y, at.z, stack.copyWithCount(stack.getCount() - inserted));
                    }
                }
                fillCraftingGrid(access, box);
                access.vaultChanged();
                return;
            }
        }
        if (storage.insert(box, 1, false) > 0) {
            access.vaultChanged();
            return;
        }
        Containers.dropItemStack(level, at.x, at.y, at.z, box);
    }
    //#endregion

    public static final int UNPACK_INTERVAL = 20;

    // * Smart Unboxing keeps a package boxed only while Send Pre-Addressed can send it
    private static boolean unboxable(final VaultAccess access, final VaultLogisticsData data, final ItemStack box, final Level level, final Vec3 base) {
        final String address = PackageItem.getAddress(box);
        if (address.isBlank() || !data.ownAddress().isBlank() && PackageItem.matchAddress(box, data.ownAddress())) {
            return true;
        }
        if (!data.autoSend() || !(access instanceof PortAVaultBlockEntity) && !data.wornAutomation()) {
            return true;
        }
        final ChainSpot spot = nearestChain(level, base);
        return spot == null || !(spot.target().be(level, spot.conveyor()) instanceof final ChainConveyorBlockEntity chain)
                || !routable(level, chain, spot.target().connection, address);
    }

    public static void unpackStored(final VaultAccess access, final VaultLogisticsData data, final Level level, final Vec3 at, final Vec3 chainBase) {
        if (!data.autoUnpack()) {
            return;
        }
        final VaultStorage storage = access.vaultStorage();
        for (int i = 0; i < storage.rowCount(); i++) {
            final ItemStack row = storage.rowItem(i);
            if (!PackageItem.isPackage(row) || !unboxable(access, data, row, level, chainBase)) {
                continue;
            }
            final ItemStackHandler contents = PackageItem.getContents(row);
            int weight = 0;
            boolean storable = true;
            for (int slot = 0; slot < contents.getSlots(); slot++) {
                final ItemStack stack = contents.getStackInSlot(slot);
                weight += VaultStorage.weight(stack) * stack.getCount();
                storable &= stack.isEmpty() || VaultStorage.canStore(stack);
            }
            if (!storable || weight > storage.free() + VaultStorage.weight(row)) {
                continue;
            }
            final ItemStack box = storage.extract(row.copyWithCount(1), 1, false);
            if (!box.isEmpty()) {
                deliver(access, box, level, at, chainBase);
            }
            return;
        }
    }

    //#region // --- RECIPE ORDERS --- //
    private static final int REMEMBERED_ORDERS = 64;
    private static final Map<Integer, PackageOrderWithCrafts> CRAFT_ORDERS = new LinkedHashMap<>(16, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(final Map.Entry<Integer, PackageOrderWithCrafts> eldest) {
            return this.size() > REMEMBERED_ORDERS;
        }
    };

    private static boolean fillCraftingGrid(final VaultAccess access, final ItemStack box) {
        if (!PackageItem.hasOrderData(box)) {
            return false;
        }
        final int orderId = PackageItem.getOrderId(box);
        final PackageOrderWithCrafts context = PackageItem.getOrderContext(box);
        if (context != null && !context.orderedCrafts().isEmpty()) {
            CRAFT_ORDERS.put(orderId, context);
        }
        final PackageOrderWithCrafts order = CRAFT_ORDERS.get(orderId);
        final VaultUpgrades upgrades = access.upgrades();
        final int upgrade = VaultCraftingUpgradeItem.slotIn(upgrades);
        if (order == null || upgrade < 0 || !upgrades.isOn(upgrade)) {
            return false;
        }
        final PackageOrderWithCrafts.CraftingEntry craft = order.orderedCrafts().get(0);
        final List<BigItemStack> pattern = craft.pattern().stacks();
        final VaultCraftingGrid grid = new VaultCraftingGrid(access, () -> {
        });
        final int slots = Math.min(pattern.size(), grid.getContainerSize());
        int sets = craft.count();
        boolean emptyGrid = true;
        for (int i = 0; i < grid.getContainerSize(); i++) {
            emptyGrid &= grid.getItem(i).isEmpty();
        }
        for (int i = 0; i < grid.getContainerSize(); i++) {
            final ItemStack wanted = i < slots ? pattern.get(i).stack : ItemStack.EMPTY;
            final ItemStack held = grid.getItem(i);
            if (!emptyGrid && (wanted.isEmpty() != held.isEmpty() || !held.isEmpty() && !ItemStack.isSameItemSameComponents(held, wanted))) {
                return false;
            }
            if (!wanted.isEmpty()) {
                sets = Math.min(sets, wanted.getMaxStackSize());
            }
        }
        final VaultStorage storage = access.vaultStorage();
        for (int i = 0; i < slots; i++) {
            final ItemStack wanted = pattern.get(i).stack;
            if (wanted.isEmpty()) {
                continue;
            }
            int uses = 0;
            int held = 0;
            for (int j = 0; j < slots; j++) {
                if (ItemStack.isSameItemSameComponents(pattern.get(j).stack, wanted)) {
                    uses++;
                    held += grid.getItem(j).getCount();
                }
            }
            sets = Math.min(sets, (VaultSources.count(storage, wanted) + held) / uses);
        }
        boolean placed = false;
        for (int i = 0; i < slots; i++) {
            final ItemStack wanted = pattern.get(i).stack;
            final int missing = sets - grid.getItem(i).getCount();
            if (wanted.isEmpty() || missing <= 0) {
                continue;
            }
            final List<VaultSources.Taken> from = new ArrayList<>();
            final ItemStack taken = VaultSources.take(storage, wanted, missing, from);
            if (!taken.isEmpty()) {
                grid.setItem(i, wanted.copyWithCount(grid.getItem(i).getCount() + taken.getCount()));
                grid.addSources(i, from);
                placed = true;
            }
        }
        return placed;
    }
    //#endregion

    //#region // --- BEFORE SPITTING --- //
    @Nullable
    public static String blocker(final Level level, final BlockPos portPos, final ChainConveyorFrogportTarget target, final String address) {
        if (!(target.be(level, portPos) instanceof final ChainConveyorBlockEntity chain)) {
            return CANNOT_SEND;
        }
        if (!routable(level, chain, target.connection, address)) {
            return NO_ROUTE;
        }
        if (!spotFree(chain, target) || !target.export(level, portPos, PackageStyles.getDefaultBox(), true)) {
            return BUSY;
        }
        return null;
    }

    public static boolean routable(final Level level, final ChainConveyorBlockEntity chain, @Nullable final BlockPos connection, final String address) {
        if (knows(chain.routingTable, address)) {
            return true;
        }
        return connection != null && level.getBlockEntity(chain.getBlockPos().offset(connection)) instanceof final ChainConveyorBlockEntity next
                && knows(next.routingTable, address);
    }

    private static boolean knows(final ChainConveyorRoutingTable table, final String address) {
        for (final ChainConveyorRoutingTable.RoutingTableEntry entry : table.entriesByDistance) {
            if (PackageItem.matchAddress(address, entry.port())) {
                return true;
            }
        }
        return false;
    }

    private static boolean spotFree(final ChainConveyorBlockEntity chain, final ChainConveyorFrogportTarget target) {
        if (target.connection == null) {
            for (final ChainConveyorPackage box : chain.getLoopingPackages()) {
                if (Math.abs(Mth.wrapDegrees(box.chainPosition - target.chainPos)) < LOOP_GAP) {
                    return false;
                }
            }
            return true;
        }
        final List<ChainConveyorPackage> travelling = chain.getTravellingPackages().get(target.connection);
        if (travelling != null) {
            for (final ChainConveyorPackage box : travelling) {
                if (Math.abs(box.chainPosition - target.chainPos) < TRAVEL_GAP) {
                    return false;
                }
            }
        }
        return true;
    }
    //#endregion

    //#region // --- SENDING BY HAND --- //
    private static List<ItemStack> packingSlots(final VaultAccess access) {
        final VaultLogisticsSlots slots = new VaultLogisticsSlots(access);
        final List<ItemStack> items = new ArrayList<>();
        for (int i = 0; i < slots.getContainerSize(); i++) {
            if (!slots.getItem(i).isEmpty()) {
                items.add(slots.getItem(i).copy());
            }
        }
        return items;
    }

    public static boolean queued(final VaultAccess access) {
        return QUEUED.containsKey(access.vaultKey());
    }

    @Nullable
    public static String sendByHand(final VaultAccess access, final Level level) {
        final VaultLogisticsData data = active(access);
        if (data == null || packingSlots(access).isEmpty()) {
            return CANNOT_SEND;
        }
        final String problem;
        final Consumer<ItemStack> spit;
        final Vec3 at;
        if (access instanceof final PortAVaultBlockEntity vault) {
            at = Vec3.atCenterOf(vault.getBlockPos());
            final ChainSpot spot = nearestChain(level, frogBase(vault.getBlockPos()));
            if (spot == null) {
                return CANNOT_SEND;
            }
            problem = vault.isSpitting() ? BUSY : blocker(level, spot.conveyor(), spot.target(), data.address());
            spit = box -> vault.spit(box, spot);
        } else {
            final ServerPlayer wearer = access.vaultKey() instanceof final ItemStack worn ? wearer(level, worn) : null;
            if (wearer == null) {
                return CANNOT_SEND;
            }
            at = wearer.position();
            final ChainSpot spot = nearestChain(wearer.level(), wearer.position().add(0, WORN_BASE, 0));
            if (spot == null) {
                return CANNOT_SEND;
            }
            problem = WORN.containsKey(wearer.getUUID()) ? BUSY : blocker(level, spot.conveyor(), spot.target(), data.address());
            spit = box -> spitWorn(wearer, spot, box);
        }
        if (NO_ROUTE.equals(problem) || CANNOT_SEND.equals(problem)) {
            return problem;
        }
        if (BUSY.equals(problem)) {
            QUEUED.put(access.vaultKey(), true);
            return WAITING;
        }
        sendSlots(access, data, level, at, spit);
        return null;
    }

    private static void sendSlots(final VaultAccess access, final VaultLogisticsData data, final Level level, final Vec3 at, final Consumer<ItemStack> spit) {
        final List<ItemStack> items = packingSlots(access);
        logisticsSound(access, level, at, PACKAGE_SOUND);
        new VaultLogisticsSlots(access).clearContent();
        QUEUED.remove(access.vaultKey());
        access.vaultChanged();
        spit.accept(pack(items, data.address()));
    }

    public static boolean tryQueued(final VaultAccess access, final Level level, final Vec3 at, final Function<String, String> blocker,
                                    final Consumer<ItemStack> spit) {
        if (!queued(access)) {
            return false;
        }
        final VaultLogisticsData data = active(access);
        if (data == null || packingSlots(access).isEmpty()) {
            QUEUED.remove(access.vaultKey());
            return false;
        }
        final String problem = blocker.apply(data.address());
        if (problem == null) {
            sendSlots(access, data, level, at, spit);
            return true;
        }
        if (!BUSY.equals(problem)) {
            QUEUED.remove(access.vaultKey());
            return false;
        }
        return true;
    }
    //#endregion

    //#region // --- SENDING BY ITSELF --- //
    public static boolean allowed(final Level level, final VaultLogisticsData data, final ItemStack stack) {
        if (!canPack(stack)) {
            return false;
        }
        final List<ItemStack> filters = data.filters().nonEmptyStream().toList();
        if (filters.isEmpty()) {
            return true;
        }
        for (final ItemStack filter : filters) {
            if (FilterItemStack.of(filter).test(level, stack)) {
                return true;
            }
        }
        return false;
    }

    public static ItemStack nextPackage(final VaultAccess access, final Level level, final Predicate<String> sendable) {
        final VaultLogisticsData data = active(access);
        if (data == null) {
            return ItemStack.EMPTY;
        }
        for (int i = 0; i < data.outbox().size(); i++) {
            final ItemStack box = data.outbox().get(i);
            if (sendable.test(PackageItem.getAddress(box))) {
                final List<ItemStack> outbox = new ArrayList<>(data.outbox());
                outbox.remove(i);
                setData(access, data.withOutbox(outbox));
                return box.copy();
            }
        }
        if (data.autoSend()) {
            final VaultStorage storage = access.vaultStorage();
            for (int i = 0; i < storage.rowCount(); i++) {
                final ItemStack row = storage.rowItem(i);
                if (PackageItem.isPackage(row) && !PackageItem.matchAddress(row, data.ownAddress()) && sendable.test(PackageItem.getAddress(row))) {
                    return storage.extract(row, 1, false);
                }
            }
        }
        return ItemStack.EMPTY;
    }
    //#endregion

    //#region // --- FINDING A CHAIN --- //
    @Nullable
    public static ChainSpot nearestChain(final Level level, final Vec3 base) {
        final double range = range();
        final ChainSpot[] best = {null};
        final double[] bestDistance = {Double.MAX_VALUE};
        forChainsNear(level, base, range, chain -> {
            final ChainSpot spot = nearestOn(chain, base, range);
            if (spot != null && spot.position().distanceToSqr(base) < bestDistance[0]) {
                best[0] = spot;
                bestDistance[0] = spot.position().distanceToSqr(base);
            }
        });
        return best[0];
    }

    private static void forChainsNear(final Level level, final Vec3 base, final double range, final Consumer<ChainConveyorBlockEntity> action) {
        final int minX = SectionPos.blockToSectionCoord(base.x - range - 2);
        final int maxX = SectionPos.blockToSectionCoord(base.x + range + 2);
        final int minZ = SectionPos.blockToSectionCoord(base.z - range - 2);
        final int maxZ = SectionPos.blockToSectionCoord(base.z + range + 2);
        for (int cx = minX; cx <= maxX; cx++) {
            for (int cz = minZ; cz <= maxZ; cz++) {
                if (!level.hasChunk(cx, cz)) {
                    continue;
                }
                final LevelChunk chunk = level.getChunk(cx, cz);
                for (final BlockEntity be : List.copyOf(chunk.getBlockEntities().values())) {
                    if (be instanceof final ChainConveyorBlockEntity chain && chain.getSpeed() != 0
                            && Vec3.atCenterOf(chain.getBlockPos()).distanceToSqr(base) <= (range + 4) * (range + 4)) {
                        action.accept(chain);
                    }
                }
            }
        }
    }

    @Nullable
    private static ChainSpot nearestOn(final ChainConveyorBlockEntity chain, final Vec3 base, final double range) {
        final BlockPos pos = chain.getBlockPos();
        ChainSpot best = null;
        double bestDistance = Double.MAX_VALUE;
        for (int i = 0; i < LOOP_STEPS; i++) {
            final float angle = i * 360.0F / LOOP_STEPS;
            final Vec3 at = chain.getPackagePosition(angle, null);
            final double distance = at.distanceToSqr(base);
            if (distance < bestDistance && reachable(at, base, range)) {
                bestDistance = distance;
                best = new ChainSpot(new ChainConveyorFrogportTarget(BlockPos.ZERO, angle, (BlockPos) null, false), pos, at);
            }
        }
        chain.prepareStats();
        for (final BlockPos connection : chain.connections) {
            final ConnectionStats stats = chain.connectionStats == null ? null : chain.connectionStats.get(connection);
            if (stats == null) {
                continue;
            }
            final Vec3 along = stats.end().subtract(stats.start());
            final double length = along.length();
            if (length < 1.0E-4) {
                continue;
            }
            final Vec3 direction = along.scale(1 / length);
            final float position = (float) Mth.clamp(base.subtract(stats.start()).dot(direction), 0, length);
            final Vec3 at = chain.getPackagePosition(position, connection);
            final double distance = at.distanceToSqr(base);
            if (distance < bestDistance && reachable(at, base, range)) {
                bestDistance = distance;
                best = new ChainSpot(new ChainConveyorFrogportTarget(BlockPos.ZERO, position, connection, false), pos, at);
            }
        }
        if (best == null || !best.target().export(chain.getLevel(), pos, PackageStyles.getDefaultBox(), true)) {
            return null;
        }
        best.target().setup(null, chain.getLevel(), pos);
        return best;
    }

    private static boolean reachable(final Vec3 at, final Vec3 base, final double range) {
        final Vec3 diff = at.subtract(base);
        return diff.y >= -WORN_BASE && diff.length() <= range;
    }
    //#endregion

    //#region // --- PLACED --- //
    public static Vec3 frogBase(final BlockPos pos) {
        return Vec3.atBottomCenterOf(pos).add(0, WORN_BASE, 0);
    }

    private static final double LINK_RANGE = 32;
    private static final double LINK_ABOVE_BOTTOM = 0.75;

    public static Vec3 wornBase(final Player player) {
        return player.position().add(0, WORN_BASE, 0);
    }

    public static void linkEffect(final VaultAccess access, final Level level, final Vec3 base, @Nullable final Entity wearer) {
        if (!(level instanceof final ServerLevel server)) {
            return;
        }
        if (wearer != null) {
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(wearer, new PortAVaultPackets.WornLink(wearer.getId(), 0, 0, 0));
            logisticsSound(access, level, Vec3.atCenterOf(wearer.blockPosition()), LINK_SOUND);
            return;
        }
        PacketDistributor.sendToPlayersNear(server, null, base.x, base.y, base.z, LINK_RANGE,
                new PortAVaultPackets.WornLink(-1, base.x, base.y - WORN_BASE + LINK_ABOVE_BOTTOM, base.z));
        logisticsSound(access, level, Vec3.atCenterOf(BlockPos.containing(base)), LINK_SOUND);
    }
    //#endregion

    //#region // --- WORN --- //
    public static void tickWorn(final ServerPlayer player, final ItemStack worn) {
        final Spit spit = WORN.get(player.getUUID());
        final Level level = player.level();
        if (spit != null) {
            if (player.isDeadOrDying() || !level.dimension().equals(spit.dimension())
                    || player.position().distanceToSqr(spit.origin()) > INTERRUPT_DISTANCE * INTERRUPT_DISTANCE) {
                interrupt(player);
                return;
            }
            final Spit next = spit.tick(player.position());
            if (!next.catching() && next.ticks() == DEPOSIT_TICK && !next.target().export(level, next.conveyor(), next.box(), false)) {
                giveBack(worn.getItem() instanceof PortAVaultItem ? VaultAccess.Worn.of(worn) : null, next.box(), level, player.position());
            }
            if (next.ticks() >= SPIT_TICKS) {
                WORN.remove(player.getUUID());
                if (next.catching()) {
                    deliver(worn.getItem() instanceof PortAVaultItem ? VaultAccess.Worn.of(worn) : null, next.box(), level, player.position());
                }
            } else {
                WORN.put(player.getUUID(), next);
            }
            return;
        }
        if (!(worn.getItem() instanceof PortAVaultItem)) {
            return;
        }
        final VaultAccess access = VaultAccess.Worn.of(worn);
        final VaultLogisticsData data = active(access);
        if (data == null) {
            QUEUED.remove(access.vaultKey());
            return;
        }
        final Vec3 base = player.position().add(0, WORN_BASE, 0);
        final long now = level.getGameTime();
        if (now % UNPACK_INTERVAL == 0) {
            unpackStored(access, data, level, player.position(), player.position().add(0, WORN_BASE, 0));
        }
        final boolean requesting = WORN_REQUESTS.getOrDefault(player.getUUID(), Long.MIN_VALUE) > now || awaiting(access, level) > 0;
        final boolean receives = data.receive() && !data.ownAddress().isBlank();
        final boolean catches = receives && (requesting || data.receiveWorn() && data.wornAutomation());
        if (now % PORT_INTERVAL == 0) {
            joinNetwork(access, level, base, catches ? data.ownAddress() : null);
        }
        if (queued(access)) {
            final ChainSpot spot = nearestChain(level, base);
            if (spot == null) {
                return;
            }
            tryQueued(access, level, player.position(), address -> blocker(level, spot.conveyor(), spot.target(), address), box -> spitWorn(player, spot, box));
            return;
        }
        if (catches && now % CATCH_INTERVAL == 0) {
            final Caught caught = findCatch(level, access, data, base);
            if (caught != null) {
                WORN.put(player.getUUID(), new Spit(caught.box(), null, caught.conveyor(), 0, true, level.dimension(), player.position()));
                PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new PortAVaultPackets.FrogSpit(player.getId(), caught.box(), caught.at().x,
                        caught.at().y, caught.at().z, true));
                return;
            }
        }
        if (!data.wornAutomation()) {
            return;
        }
        if (now % PORT_INTERVAL == 0) {
            VaultListening.listen(access, level, base, player.getUUID(), data.listen());
        }
        if (now % AUTO_INTERVAL != 0 || now - WORN_LAST_AUTO.getOrDefault(player.getUUID(), Long.MIN_VALUE / 2) < WORN_AUTO_COOLDOWN) {
            return;
        }
        final ChainSpot spot = nearestChain(level, base);
        if (spot == null) {
            return;
        }
        final ItemStack box = nextPackage(access, level, address -> blocker(level, spot.conveyor(), spot.target(), address) == null);
        if (!box.isEmpty()) {
            access.vaultChanged();
            WORN_LAST_AUTO.put(player.getUUID(), now);
            spitWorn(player, spot, box);
        }
    }

    public static void expect(final VaultAccess access, final Level level, final int items) {
        if (items <= 0) {
            return;
        }
        final int before = awaiting(access, level);
        AWAITING.put(access.vaultKey(), new Awaiting(before + items, level.getGameTime()));
    }

    public static int awaiting(final VaultAccess access, final Level level) {
        final Awaiting awaiting = AWAITING.get(access.vaultKey());
        if (awaiting == null) {
            return 0;
        }
        if (awaiting.items() <= 0 || level.getGameTime() - awaiting.since() > AWAIT_LIMIT) {
            AWAITING.remove(access.vaultKey());
            return 0;
        }
        return awaiting.items();
    }

    private static void arrived(final VaultAccess access, final int items) {
        final Awaiting awaiting = AWAITING.get(access.vaultKey());
        if (awaiting != null) {
            AWAITING.put(access.vaultKey(), new Awaiting(awaiting.items() - items, awaiting.since()));
        }
    }

    public static void holdWornRequests(final ServerPlayer wearer) {
        WORN_REQUESTS.put(wearer.getUUID(), wearer.level().getGameTime() + WORN_REQUEST_HOLD);
    }

    @Nullable
    public static BlockPos routeConveyor(final VaultAccess access, final Level level) {
        final Route route = ROUTES.get(access.vaultKey());
        return route == null || route.level() != level || !onChain(access, level) ? null : route.conveyor();
    }

    public static void joinNetwork(final VaultAccess access, final Level level, final Vec3 base, @Nullable final String address) {
        final Route old = ROUTES.get(access.vaultKey());
        final ChainConveyorBlockEntity chain = address == null ? null : registerOnLoop(level, base, address);
        if (old != null && (chain == null || !old.address().equals(address) || old.level() != level)) {
            forget(old);
            ROUTES.remove(access.vaultKey());
        }
        if (chain != null) {
            ON_CHAIN.put(access.vaultKey(), level.getGameTime());
            ROUTES.put(access.vaultKey(), new Route(level, chain.getBlockPos(), address));
        }
    }

    private static void forget(final Route route) {
        for (final BlockPos pos : VaultListening.connected(route.level(), route.conveyor())) {
            if (route.level().isLoaded(pos) && route.level().getBlockEntity(pos) instanceof final ChainConveyorBlockEntity chain
                    && chain.routingTable.entriesByDistance.removeIf(entry -> entry.port().equals(route.address()))) {
                chain.routingTable.changed = true;
            }
        }
    }

    @Nullable
    private static ChainConveyorBlockEntity registerOnLoop(final Level level, final Vec3 base, final String address) {
        final double range = range();
        final ChainConveyorBlockEntity[] best = {null};
        final double[] bestDistance = {Double.MAX_VALUE};
        forChainsNear(level, base, range, chain -> {
            for (int i = 0; i < LOOP_STEPS; i++) {
                final Vec3 at = chain.getPackagePosition(i * 360.0F / LOOP_STEPS, null);
                if (reachable(at, base, range) && at.distanceToSqr(base) < bestDistance[0]) {
                    best[0] = chain;
                    bestDistance[0] = at.distanceToSqr(base);
                }
            }
        });
        if (best[0] == null) {
            return null;
        }
        best[0].routingTable.receivePortInfo(address, BlockPos.ZERO);
        return best[0];
    }

    public static boolean onChain(final VaultAccess access, final Level level) {
        return level.getGameTime() - ON_CHAIN.getOrDefault(access.vaultKey(), Long.MIN_VALUE / 2) <= PORT_INTERVAL * 2;
    }

    public record Caught(ItemStack box, BlockPos conveyor, Vec3 at) {
    }

    @Nullable
    public static Caught findCatch(final Level level, final VaultAccess access, final VaultLogisticsData data, final Vec3 base) {
        final double range = range();
        final Caught[] caught = {null};
        forChainsNear(level, base, range, chain -> {
            if (caught[0] == null) {
                caught[0] = take(access, data, base, range, chain, null, chain.getLoopingPackages());
            }
            for (final Map.Entry<BlockPos, List<ChainConveyorPackage>> travelling : chain.getTravellingPackages().entrySet()) {
                if (caught[0] == null) {
                    caught[0] = take(access, data, base, range, chain, travelling.getKey(), travelling.getValue());
                }
            }
        });
        return caught[0];
    }

    @Nullable
    private static Caught take(final VaultAccess access, final VaultLogisticsData data, final Vec3 base, final double range,
                               final ChainConveyorBlockEntity chain, @Nullable final BlockPos connection, final List<ChainConveyorPackage> packages) {
        for (final Iterator<ChainConveyorPackage> iterator = packages.iterator(); iterator.hasNext(); ) {
            final ChainConveyorPackage box = iterator.next();
            final Vec3 at = chain.getPackagePosition(box.chainPosition, connection);
            if (!reachable(at, base, range) || !PackageItem.matchAddress(box.item, data.ownAddress()) || !hasRoom(access, box.item)) {
                continue;
            }
            iterator.remove();
            chain.notifyUpdate();
            return new Caught(box.item.copy(), chain.getBlockPos(), at);
        }
        return null;
    }

    public static void spitWorn(final ServerPlayer player, final ChainSpot spot, final ItemStack box) {
        WORN.put(player.getUUID(), new Spit(box, spot.target(), spot.conveyor(), 0, false, player.level().dimension(), player.position()));
        final Vec3 at = spot.position();
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new PortAVaultPackets.FrogSpit(player.getId(), box, at.x, at.y, at.z, false));
    }

    public static void interrupt(final ServerPlayer player) {
        final Spit spit = WORN.remove(player.getUUID());
        if (spit == null) {
            return;
        }
        final ItemStack worn = WornVaultSlots.find(player);
        final VaultAccess access = worn.getItem() instanceof PortAVaultItem ? VaultAccess.Worn.of(worn) : null;
        if (spit.catching()) {
            deliver(access, spit.box(), player.level(), player.position());
        } else if (spit.ticks() < DEPOSIT_TICK) {
            giveBack(access, spit.box(), player.level(), player.position());
        }
    }

    public static void logout(final ServerPlayer player) {
        interrupt(player);
        WORN_LAST_AUTO.remove(player.getUUID());
        WORN_REQUESTS.remove(player.getUUID());
    }
    //#endregion
}
