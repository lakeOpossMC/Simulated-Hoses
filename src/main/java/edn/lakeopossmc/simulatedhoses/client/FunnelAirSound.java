package edn.lakeopossmc.simulatedhoses.client;

import edn.lakeopossmc.simulatedhoses.blocks.FunnelAttachmentBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.WeakHashMap;

// --- FUNNEL ATTACHMENT AIR SOUND --- //
public final class FunnelAirSound extends AbstractTickableSoundInstance {
    private static final Map<FunnelAttachmentBlockEntity, FunnelAirSound> PLAYING = new WeakHashMap<>();
    private static final float FADE_STEP = 0.1F;
    private static final int LINGER = 2;
    private static final double HEARING = 10.0;

    private final FunnelAttachmentBlockEntity funnel;
    private Vec3 mouth = Vec3.ZERO;
    private Vec3 facing = new Vec3(0, 1, 0);
    private double reach;
    private double tipRadius;
    private double spread;
    private float loudness;
    private float fade;
    private int sinceRequested;

    private FunnelAirSound(final FunnelAttachmentBlockEntity funnel) {
        super(SoundEvents.ELYTRA_FLYING, SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
        this.funnel = funnel;
        this.looping = true;
        this.delay = 0;
        this.volume = 0.0F;
        this.relative = true;
        this.attenuation = Attenuation.NONE;
    }

    public static void keepPlaying(final FunnelAttachmentBlockEntity funnel, final Vec3 mouth, final Vec3 facing, final double reach,
                                   final double tipRadius, final double spread, final float loudness) {
        FunnelAirSound sound = PLAYING.get(funnel);
        if (sound == null || sound.isStopped()) {
            sound = new FunnelAirSound(funnel);
            PLAYING.put(funnel, sound);
            sound.place(mouth, facing, reach, tipRadius, spread);
            Minecraft.getInstance().getSoundManager().play(sound);
        }
        sound.place(mouth, facing, reach, tipRadius, spread);
        sound.loudness = loudness;
        sound.sinceRequested = 0;
    }

    private void place(final Vec3 mouth, final Vec3 facing, final double reach, final double tipRadius, final double spread) {
        this.mouth = mouth;
        this.facing = facing;
        this.reach = reach;
        this.tipRadius = tipRadius;
        this.spread = spread;
    }

    private double distanceOutside(final Vec3 listener) {
        final Vec3 offset = listener.subtract(this.mouth);
        final double along = Math.max(0.0, Math.min(this.reach, offset.dot(this.facing)));
        final double radial = offset.subtract(this.facing.scale(along)).length();
        return Math.max(0.0, radial - (this.tipRadius + along * this.spread));
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }

    @Override
    public void tick() {
        final boolean wanted = !this.funnel.isRemoved() && this.sinceRequested++ <= LINGER;
        this.fade = wanted ? Math.min(1.0F, this.fade + FADE_STEP) : Math.max(0.0F, this.fade - FADE_STEP);
        if (!wanted && this.fade <= 0.0F) {
            PLAYING.remove(this.funnel, this);
            this.stop();
            return;
        }
        final Vec3 listener = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        final double falloff = Math.max(0.0, 1.0 - this.distanceOutside(listener) / HEARING);
        this.volume = (float) (this.loudness * this.fade * falloff * falloff);
    }
}
