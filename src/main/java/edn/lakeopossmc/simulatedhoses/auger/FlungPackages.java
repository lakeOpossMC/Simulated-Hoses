package edn.lakeopossmc.simulatedhoses.auger;

import com.simibubi.create.content.logistics.box.PackageEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

// --- PACKAGES FLUNG FROM FUNNEL ATTACHMENTS --- //
public final class FlungPackages {
    private static final double ITEM_GRAVITY = 0.04;
    private static final double ITEM_DRAG = 0.98;
    private static final double PACKAGE_GRAVITY = 0.08;
    private static final double PACKAGE_DRAG = 0.91;
    private static final double PACKAGE_VERTICAL_DRAG = 0.98;
    private static final int FLIGHT_TICKS = 120;
    private static final double DROP_ALLOWANCE = 1.0;
    private static final double MAX_BOOST = 6.0;

    private FlungPackages() {
    }

    public static void launch(final ServerLevel level, final Vec3 start, final Vec3 itemMotion, final ItemStack box) {
        final PackageEntity entity = PackageEntity.fromItemStack(level, start, box);
        entity.setDeltaMovement(packageMotion(itemMotion));
        entity.hurtMarked = true;
        level.addFreshEntity(entity);
    }

    public static Vec3 packageMotion(final Vec3 itemMotion) {
        if (itemMotion.lengthSqr() < 1.0E-8) {
            return itemMotion;
        }
        final Vec3 direction = itemMotion.normalize();
        final double target = reach(itemMotion, direction, false);
        double low = 1.0;
        double high = MAX_BOOST;
        for (int i = 0; i < 24; i++) {
            final double boost = (low + high) * 0.5;
            if (reach(itemMotion.scale(boost), direction, true) < target) {
                low = boost;
            } else {
                high = boost;
            }
        }
        return itemMotion.scale((low + high) * 0.5);
    }

    private static double reach(final Vec3 motion, final Vec3 direction, final boolean asPackage) {
        double x = 0.0;
        double y = 0.0;
        double z = 0.0;
        double vx = motion.x;
        double vy = motion.y;
        double vz = motion.z;
        double best = 0.0;
        for (int tick = 0; tick < FLIGHT_TICKS; tick++) {
            if (asPackage) {
                x += vx;
                y += vy;
                z += vz;
                vy = (vy - PACKAGE_GRAVITY) * PACKAGE_VERTICAL_DRAG;
                vx *= PACKAGE_DRAG;
                vz *= PACKAGE_DRAG;
            } else {
                vy -= ITEM_GRAVITY;
                x += vx;
                y += vy;
                z += vz;
                vx *= ITEM_DRAG;
                vy *= ITEM_DRAG;
                vz *= ITEM_DRAG;
            }
            if (y < -DROP_ALLOWANCE) {
                break;
            }
            best = Math.max(best, x * direction.x + y * direction.y + z * direction.z);
        }
        return best;
    }
}
