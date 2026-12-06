package edn.lakeopossmc.simulatedhoses.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

// --- CLAMP STRAIN --- //
public final class ClampStrain {
    private static final int STRESSED_RED = 0xEB3230;
    private static final float FLASH_START = 0.7F;
    private static final float FLASH_PEAK = 0.3F;
    private static final float TINT_BOOST = 2.0F;

    private static final Map<String, Float> LOADS = new HashMap<>();

    private ClampStrain() {
    }

    private static String key(final BlockPos owner, @Nullable final UUID auger, final int clamp) {
        return auger != null ? "a" + auger + ":" + clamp : "h" + owner.asLong() + ":" + clamp;
    }

    public static void receive(final BlockPos owner, @Nullable final UUID auger, final int clamp, final float load) {
        if (load <= 0.0F) {
            LOADS.remove(key(owner, auger, clamp));
        } else {
            LOADS.put(key(owner, auger, clamp), load);
        }
    }

    public static void clientReset() {
        LOADS.clear();
    }

    private static float intensity(final BlockPos owner, @Nullable final UUID auger, final int clamp) {
        final Float load = LOADS.get(key(owner, auger, clamp));
        return load == null ? 0.0F : Mth.clamp((load - FLASH_START) / (1.0F - FLASH_START), 0.0F, 1.0F);
    }

    public static int tint(final BlockPos owner, @Nullable final UUID auger, final int clamp, final float partialTick) {
        final float intensity = intensity(owner, auger, clamp);
        final Minecraft minecraft = Minecraft.getInstance();
        if (intensity <= 0.0F || minecraft.level == null) {
            return 0xFFFFFF;
        }
        final float time = minecraft.level.getGameTime() + partialTick;
        final float alpha = Mth.clamp(intensity * FLASH_PEAK * Mth.lerp(0.25F, Mth.sin(time / 3.0F) * 0.5F + 0.5F, 1.0F) * TINT_BOOST, 0.0F, 1.0F);
        final int r = (int) Mth.lerp(alpha, 255.0F, STRESSED_RED >> 16 & 0xFF);
        final int g = (int) Mth.lerp(alpha, 255.0F, STRESSED_RED >> 8 & 0xFF);
        final int b = (int) Mth.lerp(alpha, 255.0F, STRESSED_RED & 0xFF);
        return r << 16 | g << 8 | b;
    }

    public static void tick() {
        final Minecraft minecraft = Minecraft.getInstance();
        final ClientLevel level = minecraft.level;
        if (level == null || LOADS.isEmpty() || minecraft.isPaused()) {
            return;
        }
        final RandomSource random = level.random;
        final long now = level.getGameTime();
        for (final ClampRenderer.Seen seen : ClampRenderer.seen()) {
            if (now - seen.tick() > 2 || now < seen.tick()) {
                continue;
            }
            final float intensity = intensity(seen.owner(), seen.auger(), seen.id());
            if (intensity <= 0.0F) {
                continue;
            }
            final Vector3d at = seen.center();
            final double spread = seen.auger() != null ? 0.45 : 0.3;
            if (random.nextFloat() < 0.04F + 0.2F * intensity) {
                level.addParticle(ParticleTypes.CRIT,
                        at.x + (random.nextDouble() - 0.5) * spread, at.y + (random.nextDouble() - 0.5) * spread, at.z + (random.nextDouble() - 0.5) * spread,
                        (random.nextDouble() - 0.5) * 0.3, random.nextDouble() * 0.15, (random.nextDouble() - 0.5) * 0.3);
            }
            if (intensity > 0.85F && random.nextFloat() < 0.06F) {
                level.addParticle(ParticleTypes.SMOKE,
                        at.x + (random.nextDouble() - 0.5) * spread, at.y + (random.nextDouble() - 0.5) * spread, at.z + (random.nextDouble() - 0.5) * spread,
                        0.0, 0.02, 0.0);
            }
        }
    }
}
