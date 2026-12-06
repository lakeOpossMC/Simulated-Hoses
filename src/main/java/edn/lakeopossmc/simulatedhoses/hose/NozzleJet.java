package edn.lakeopossmc.simulatedhoses.hose;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.function.Consumer;

// --- THE PATH A PRESSURE NOZZLE'S JET TAKES --- //
public final class NozzleJet {
    public static final double GRAVITY = 0.04;
    public static final float DRAG = 0.98F;

    private static final double MIN_SPEED = 0.35;
    private static final double MAX_SPEED = 1.25;
    private static final int MIN_TICKS = 12;
    private static final int MAX_TICKS = 45;
    public static final int MAX_FLIGHT_TICKS = 200;
    private static final double ENTITY_MARGIN = 0.25;

    public static double speed(final double fraction) {
        return Mth.lerp(fraction, MIN_SPEED, MAX_SPEED);
    }

    public static int lifetime(final double fraction) {
        return Mth.floor(Mth.lerp(fraction, MIN_TICKS, MAX_TICKS));
    }

    //#region // --- AIM --- //
    public record Aim(Vec3 start, Vec3 direction, Vec3 side1, Vec3 side2) {
    }

    public static Aim aim(final Level level, final BlockPos pos, final Direction facing, final double faceOffset) {
        final Vector3d normal = new Vector3d(facing.getStepX(), facing.getStepY(), facing.getStepZ());
        final Vector3d start = new Vector3d(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5).fma(faceOffset, normal);
        final Vector3d side1 = new Vector3d(Math.abs(normal.y) > 0.5 ? 1 : 0, Math.abs(normal.y) > 0.5 ? 0 : 1, 0);
        final Vector3d side2 = normal.cross(side1, new Vector3d());
        final SubLevel subLevel = Sable.HELPER.getContaining(level, new ChunkPos(pos));
        if (subLevel != null) {
            subLevel.logicalPose().transformPosition(start);
            subLevel.logicalPose().orientation().transform(normal);
            subLevel.logicalPose().orientation().transform(side1);
            subLevel.logicalPose().orientation().transform(side2);
        }
        return new Aim(vec(start), vec(normal), vec(side1), vec(side2));
    }

    // * A jet from a point in any direction
    public static Aim aimAlong(final Vec3 start, final Vec3 direction) {
        final Vec3 normal = direction.normalize();
        final Vec3 up = Math.abs(normal.y) > 0.99 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0);
        final Vec3 side1 = normal.cross(up).normalize();
        final Vec3 side2 = normal.cross(side1);
        return new Aim(start, normal, side1, side2);
    }

    private static Vec3 vec(final Vector3d v) {
        return new Vec3(v.x, v.y, v.z);
    }
    //#endregion

    //#region // --- WHERE IT LANDS --- //
    public record Impact(Vec3 point, Vec3 velocity, @Nullable BlockHitResult block, @Nullable Entity entity) {
    }

    //#region // --- IN FLIGHT --- //
    private static final class Flight {
        private Vec3 pos;
        private Vec3 velocity;
        private int age;
        @Nullable
        private final Entity ignored;
        private final Consumer<Impact> onLanding;

        private Flight(final Vec3 pos, final Vec3 velocity, @Nullable final Entity ignored, final Consumer<Impact> onLanding) {
            this.pos = pos;
            this.velocity = velocity;
            this.ignored = ignored;
            this.onLanding = onLanding;
        }

        // * Gravity, move, then drag
        @Nullable
        private Impact step(final Level level) {
            this.velocity = this.velocity.subtract(0.0, GRAVITY, 0.0);
            final Vec3 next = this.pos.add(this.velocity);
            final BlockHitResult block = level.clip(new ClipContext(this.pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, CollisionContext.empty()));
            // * Ignore starting inside something
            final boolean hitBlock = block.getType() != HitResult.Type.MISS && !block.isInside();
            final Vec3 end = hitBlock ? block.getLocation() : next;

            final Impact entityHit = hitEntity(level, this.pos, end, this.velocity, this.ignored);
            if (entityHit != null) {
                return entityHit;
            }
            if (hitBlock) {
                return new Impact(block.getLocation(), this.velocity, block, null);
            }
            this.pos = next;
            this.velocity = this.velocity.scale(DRAG);
            this.age++;
            return null;
        }

        private boolean expired(final Level level) {
            return this.age >= MAX_FLIGHT_TICKS || this.pos.y < level.getMinBuildHeight() - 16;
        }
    }

    private static final Map<Level, List<Flight>> FLIGHTS = Collections.synchronizedMap(new WeakHashMap<>());

    public static void launch(final Level level, final Aim aim, final double fraction, @Nullable final Entity ignored, final Consumer<Impact> onLanding) {
        FLIGHTS.computeIfAbsent(level, l -> new ArrayList<>())
                .add(new Flight(aim.start(), aim.direction().scale(speed(fraction)), ignored, onLanding));
    }

    public static void tickFlights(final Level level) {
        final List<Flight> flights = FLIGHTS.get(level);
        if (flights == null || flights.isEmpty()) {
            return;
        }
        final List<Flight> flying = new ArrayList<>(flights);
        flights.clear();
        final List<Flight> kept = new ArrayList<>(flying.size());
        for (final Flight flight : flying) {
            final Impact impact = flight.step(level);
            if (impact != null) {
                flight.onLanding.accept(impact);
            } else if (!flight.expired(level)) {
                kept.add(flight);
            }
        }
        kept.addAll(flights);
        flights.clear();
        flights.addAll(kept);
    }
    //#endregion

    @Nullable
    public static Vec3 entityPoint(final Level level, final Vec3 from, final Vec3 to, @Nullable final Entity ignored) {
        final Impact hit = hitEntity(level, from, to, Vec3.ZERO, ignored);
        return hit == null ? null : hit.point();
    }

    @Nullable
    private static Impact hitEntity(final Level level, final Vec3 from, final Vec3 to, final Vec3 velocity, @Nullable final Entity ignored) {
        Impact closest = null;
        double closestDistance = Double.MAX_VALUE;
        for (final Entity entity : level.getEntities(ignored, new AABB(from, to).inflate(1.0), e -> !e.isSpectator() && e.isPickable())) {
            final Optional<Vec3> hit = entity.getBoundingBox().inflate(ENTITY_MARGIN).clip(from, to);
            if (hit.isEmpty()) {
                continue;
            }
            final double distance = from.distanceToSqr(hit.get());
            if (distance < closestDistance) {
                closestDistance = distance;
                closest = new Impact(hit.get(), velocity, null, entity);
            }
        }
        return closest;
    }
    //#endregion

    private NozzleJet() {
    }
}
