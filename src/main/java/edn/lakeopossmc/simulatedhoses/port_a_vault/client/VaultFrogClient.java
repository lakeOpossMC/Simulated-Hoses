package edn.lakeopossmc.simulatedhoses.port_a_vault.client;

import edn.lakeopossmc.simulatedhoses.HoseDataComponents;
import edn.lakeopossmc.simulatedhoses.port_a_vault.PortAVaultItem;
import edn.lakeopossmc.simulatedhoses.port_a_vault.PortAVaultPackets;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultLogisticsUpgradeItem;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultMute;
import net.minecraft.world.entity.LivingEntity;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultUpgrades;
import edn.lakeopossmc.simulatedhoses.port_a_vault.WornVaultSlots;
import edn.lakeopossmc.simulatedhoses.port_a_vault.WornVaults;
import net.createmod.catnip.animation.LerpedFloat;
import net.createmod.catnip.animation.LerpedFloat.Chaser;
import net.minecraft.world.entity.player.Player;
import edn.lakeopossmc.simulatedhoses.port_a_vault.VaultLogistics;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import com.simibubi.create.content.logistics.packagerLink.WiFiParticle;
import it.unimi.dsi.fastutil.ints.Int2LongMap;
import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import org.jetbrains.annotations.Nullable;

// --- VAULT FROG MODEL --- //
public final class VaultFrogClient {
    private static final Int2ObjectMap<Spit> SPITTING = new Int2ObjectOpenHashMap<>();
    private static final Int2ObjectMap<LerpedFloat> OPEN = new Int2ObjectOpenHashMap<>();

    private VaultFrogClient() {
    }

    public static final class Spit {
        private final ItemStack box;
        private final Vec3 target;
        private final long start;
        private final boolean catching;
        private boolean landed;

        Spit(final ItemStack box, final Vec3 target, final long start, final boolean catching) {
            this.box = box;
            this.target = target;
            this.start = start;
            this.catching = catching;
        }

        public boolean catching() {
            return this.catching;
        }

        public Vec3 target() {
            return this.target;
        }

        public float progress(final long time, final float partialTicks) {
            return Math.min(1, (time - this.start + partialTicks) / VaultLogistics.SPIT_TICKS);
        }

        public ItemStack box(final float progress) {
            return progress > 0.7F && !this.catching ? ItemStack.EMPTY : this.box;
        }
    }

    private static final Int2ObjectMap<Vec3> HEADS = new Int2ObjectOpenHashMap<>();
    private static final Int2LongMap HEADS_SEEN = new Int2LongOpenHashMap();
    private static final int HEAD_FRESH = 10;
    private static final double LINK_ABOVE_HEAD = 0.6;

    public static void noteHead(final int entityId, final Vec3 head, final long gameTime) {
        HEADS.put(entityId, head);
        HEADS_SEEN.put(entityId, gameTime);
    }

    public static void receive(final PortAVaultPackets.LogisticsSound packet) {
        if (Minecraft.getInstance().level != null) {
            VaultLogistics.playLogisticsSound(Minecraft.getInstance().level, packet);
        }
    }

    public static void receive(final PortAVaultPackets.WornLink packet) {
        final ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        if (packet.entityId() < 0) {
            level.addParticle(new WiFiParticle.Data(), packet.x(), packet.y(), packet.z(), 1, 1, 1);
            return;
        }
        final Vec3 head = HEADS.get(packet.entityId());
        if (head == null || level.getGameTime() - HEADS_SEEN.get(packet.entityId()) > HEAD_FRESH) {
            return;
        }
        level.addParticle(new WiFiParticle.Data(), head.x, head.y - 1 + LINK_ABOVE_HEAD, head.z, 1, 1, 1);
    }

    public static void receive(final PortAVaultPackets.FrogSpit packet) {
        final ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        SPITTING.put(packet.entityId(), new Spit(packet.box(), new Vec3(packet.x(), packet.y(), packet.z()), level.getGameTime(), packet.catching()));
        final Entity wearer = level.getEntity(packet.entityId());
        if (wearer != null) {
            final Vec3 at = wearer.position().add(0, 1.5, 0);
            if (packet.catching()) {
                VaultLogistics.frogCatchSound(level, at, muted(wearer));
            } else {
                VaultLogistics.frogSpitSound(level, at, muted(wearer));
            }
        }
    }

    private static boolean muted(@Nullable final Entity wearer) {
        return wearer instanceof final LivingEntity living && VaultMute.in(WornVaultSlots.find(living), VaultLogisticsUpgradeItem.class);
    }

    @Nullable
    public static Spit spitting(final int entityId) {
        return SPITTING.get(entityId);
    }

    public static float open(final int entityId, final float partialTicks) {
        final LerpedFloat open = OPEN.get(entityId);
        return open == null ? 0 : open.getValue(partialTicks);
    }

    private static void tickOpen(final ClientLevel level) {
        for (final Player player : level.players()) {
            final ItemStack worn = WornVaultSlots.find(player);
            final boolean frog = worn.getItem() instanceof PortAVaultItem
                    && VaultLogisticsUpgradeItem.installed(worn.getOrDefault(HoseDataComponents.VAULT_UPGRADES.get(), VaultUpgrades.EMPTY));
            final float target = frog && WornVaults.isOpen(player.getId()) ? 1 : 0;
            LerpedFloat open = OPEN.get(player.getId());
            if (open == null) {
                if (target == 0) {
                    continue;
                }
                open = LerpedFloat.linear().startWithValue(0).chase(0, 0.35, Chaser.LINEAR);
                OPEN.put(player.getId(), open);
            }
            final Vec3 at = player.position().add(0, 1.5, 0);
            if (target > 0 && open.getChaseTarget() == 0) {
                VaultLogistics.frogOpenSound(level, at, VaultMute.in(worn, VaultLogisticsUpgradeItem.class));
            }
            open.updateChaseTarget(target);
            final boolean wasOpen = open.getValue() > 0;
            open.tickChaser();
            if (wasOpen && open.getValue() == 0) {
                VaultLogistics.frogCloseSound(level, at, VaultMute.in(worn, VaultLogisticsUpgradeItem.class));
                OPEN.remove(player.getId());
            }
        }
        OPEN.keySet().removeIf(id -> level.getEntity(id) == null);
    }

    public static void tick() {
        final ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        tickOpen(level);
        if (SPITTING.isEmpty()) {
            return;
        }
        final long time = level.getGameTime();
        SPITTING.int2ObjectEntrySet().removeIf(entry -> {
            final Spit spit = entry.getValue();
            final float progress = spit.progress(time, 0);
            if (!spit.catching && !spit.landed && progress >= 0.2F) {
                spit.landed = true;
                VaultLogistics.landSound(level, spit.target, muted(level.getEntity(entry.getIntKey())));
            }
            return progress >= 1 || time < spit.start;
        });
    }

    public static void clientReset() {
        SPITTING.clear();
        OPEN.clear();
        HEADS.clear();
        HEADS_SEEN.clear();
    }
}
