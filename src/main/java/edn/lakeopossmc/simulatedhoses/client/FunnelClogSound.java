package edn.lakeopossmc.simulatedhoses.client;

import edn.lakeopossmc.simulatedhoses.HoseSoundEvents;
import edn.lakeopossmc.simulatedhoses.blocks.FunnelAttachmentBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.WeakHashMap;

// --- FUNNEL ATTACHMENT CLOG SOUND --- //
public final class FunnelClogSound extends AbstractTickableSoundInstance {
    private static final Map<FunnelAttachmentBlockEntity, FunnelClogSound> PLAYING = new WeakHashMap<>();
    private static final float VOLUME = 0.3F;
    private static final float FADE_STEP = 0.2F;
    private static final int LINGER = 2;

    private final FunnelAttachmentBlockEntity funnel;
    private float fade;
    private int sinceRequested;

    private FunnelClogSound(final FunnelAttachmentBlockEntity funnel) {
        super(HoseSoundEvents.FUNNEL_CLOG.get(), SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
        this.funnel = funnel;
        this.looping = true;
        this.delay = 0;
        this.volume = 0.0F;
        this.relative = false;
    }

    public static void keepPlaying(final FunnelAttachmentBlockEntity funnel, final Vec3 at) {
        FunnelClogSound sound = PLAYING.get(funnel);
        if (sound == null || sound.isStopped()) {
            sound = new FunnelClogSound(funnel);
            sound.moveTo(at);
            PLAYING.put(funnel, sound);
            Minecraft.getInstance().getSoundManager().play(sound);
        }
        sound.moveTo(at);
        sound.sinceRequested = 0;
    }

    private void moveTo(final Vec3 at) {
        this.x = at.x;
        this.y = at.y;
        this.z = at.z;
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
        this.volume = VOLUME * this.fade;
    }
}
