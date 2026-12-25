package edn.lakeopossmc.simulatedhoses.port_a_vault;

import com.simibubi.create.AllSoundEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import org.joml.Matrix4f;
import org.joml.Vector3f;

// --- THE ITEM HATCH --- //
public final class VaultHatch {
    private VaultHatch() {
    }

    public enum Result {
        PASS, DENIED, NOTHING, DEPOSITED
    }

    public static Result deposit(final Player player, final ItemStack held, final VaultAccess vault) {
        final boolean depositItemInHand = !player.isShiftKeyDown();
        if (!depositItemInHand && held.is(Tags.Items.TOOLS_WRENCH)) {
            return Result.PASS;
        }
        if (!vault.mayDeposit(player)) {
            player.displayClientMessage(Component.translatable("simulatedhoses.gui.port_a_vault.locked_message"), true);
            return Result.DENIED;
        }
        final Inventory inventory = player.getInventory();
        final VaultStorage storage = vault.vaultStorage();
        boolean anyInserted = false;
        for (int i = 0; i < inventory.items.size(); i++) {
            if (Inventory.isHotbarSlot(i) != depositItemInHand || depositItemInHand && i != inventory.selected) {
                continue;
            }
            final ItemStack item = inventory.getItem(i);
            if (item.isEmpty() || !item.getItem().canFitInsideContainerItems()) {
                continue;
            }
            final int inserted = storage.insert(item, item.getCount(), false);
            if (inserted > 0) {
                inventory.removeItem(i, inserted);
                anyInserted = true;
            }
        }
        if (!anyInserted) {
            return Result.NOTHING;
        }
        vault.vaultChanged();
        player.displayClientMessage(Component.translatable(depositItemInHand ? "create.item_hatch.deposit_item" : "create.item_hatch.deposit_inventory"), true);
        return Result.DEPOSITED;
    }

    //#region // --- WORN HATCH --- //
    private static final AABB HATCH = new AABB(-1 / 16.0, 3 / 16.0, 4.5 / 16.0, 3.5 / 16.0, 11 / 16.0, 11.5 / 16.0);

    public static Matrix4f wornTransform(final LivingEntity wearer, final float partialTick) {
        final Vec3 pos = wearer.getPosition(partialTick);
        final boolean crouching = wearer.isCrouching();
        final Matrix4f matrix = new Matrix4f().translate((float) pos.x, (float) pos.y, (float) pos.z);
        if (crouching && wearer instanceof Player) {
            matrix.translate(0.0F, -0.125F, 0.0F);
        }
        matrix.scale(wearer.getScale())
                .rotateY((float) Math.toRadians(180.0F - Mth.rotLerp(partialTick, wearer.yBodyRotO, wearer.yBodyRot)))
                .scale(-1.0F, -1.0F, 1.0F);
        if (wearer instanceof Player) {
            matrix.scale(0.9375F);
        }
        matrix.translate(0.0F, -1.501F, 0.0F);
        if (crouching) {
            matrix.translate(0.0F, 3.2F / 16.0F, 0.0F).rotateX(0.5F);
        }
        return matrix.translate(0.5F, 13.0F / 16.0F, 0.0F).scale(-1.0F, -1.0F, 1.0F);
    }

    public static double hitHatch(final LivingEntity wearer, final Vec3 from, final Vec3 to, final float partialTick) {
        final Matrix4f transform = wornTransform(wearer, partialTick);
        final Matrix4f inverse = new Matrix4f(transform).invert();
        final Vector3f a = inverse.transformPosition(new Vector3f((float) from.x, (float) from.y, (float) from.z));
        final Vector3f b = inverse.transformPosition(new Vector3f((float) to.x, (float) to.y, (float) to.z));
        return HATCH.clip(new Vec3(a), new Vec3(b))
                .map(hit -> from.distanceTo(new Vec3(transform.transformPosition(new Vector3f((float) hit.x, (float) hit.y, (float) hit.z)))))
                .orElse(-1.0);
    }

    public static Vec3 hatchCenter(final LivingEntity wearer) {
        final Vec3 center = HATCH.getCenter();
        return new Vec3(wornTransform(wearer, 1.0F).transformPosition(new Vector3f((float) center.x, (float) center.y, (float) center.z)));
    }

    public static void depositWorn(final ServerPlayer player, final int entityId) {
        if (!(player.level().getEntity(entityId) instanceof final LivingEntity wearer) || wearer == player
                || !WornVaultSlots.isWearing(wearer)) {
            return;
        }
        if (!VaultSettings.of(WornVaultSlots.find(wearer)).hatch()) {
            return;
        }
        final Vec3 hatch = hatchCenter(wearer);
        if (player.getEyePosition().distanceTo(hatch) > player.entityInteractionRange() + 1.5) {
            return;
        }
        final ItemStack held = player.getMainHandItem();
        if (held.isEmpty() && !player.isShiftKeyDown()) {
            return;
        }
        VaultAccess access = new VaultAccess.Worn(WornVaultSlots.find(wearer));
        if (wearer instanceof final Player other && other.containerMenu instanceof final PortAVaultMenu menu && menu.isFor(access)) {
            access = menu.access();
        }
        if (deposit(player, held, access) == Result.DEPOSITED) {
            AllSoundEvents.ITEM_HATCH.play(player.level(), null, hatch, 1.0F, 1.0F);
            WornVaults.hatchUsed(wearer);
        }
    }
    //#endregion
}
