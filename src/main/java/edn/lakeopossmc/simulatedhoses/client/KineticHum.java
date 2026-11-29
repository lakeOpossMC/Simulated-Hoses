package edn.lakeopossmc.simulatedhoses.client;

import com.simibubi.create.foundation.sound.SoundScapes;
import com.simibubi.create.foundation.sound.SoundScapes.AmbienceGroup;
import dev.ryanhcode.sable.Sable;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

// --- KINETIC HUM --- //
public final class KineticHum {
    private KineticHum() {
    }

    public static void block(final Level level, final BlockPos pos, final float speed) {
        at(Sable.HELPER.projectOutOfSubLevel(level, Vec3.atCenterOf(pos)), speed);
    }

    public static void at(final Vec3 position, final float speed) {
        final float abs = Math.abs(speed);
        if (abs == 0.0F) {
            return;
        }
        final float pitch = Mth.clamp(abs / 256.0F + 0.45F, 0.85F, 1.0F);
        SoundScapes.play(AmbienceGroup.KINETIC, BlockPos.containing(position), pitch);
    }
}
