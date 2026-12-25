package edn.lakeopossmc.simulatedhoses.port_a_vault.client;

import com.simibubi.create.content.kinetics.base.IRotate;
import net.createmod.catnip.math.VecHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

// --- PORT-A-VAULT CHARGE PARTICLE --- //
public class VaultChargeParticle extends TextureSheetParticle {
    private static final ResourceLocation[] FRAMES = {
            ResourceLocation.withDefaultNamespace("glitter_7"), ResourceLocation.withDefaultNamespace("glitter_6"),
            ResourceLocation.withDefaultNamespace("glitter_5"), ResourceLocation.withDefaultNamespace("glitter_4"),
            ResourceLocation.withDefaultNamespace("glitter_3"), ResourceLocation.withDefaultNamespace("glitter_2"),
            ResourceLocation.withDefaultNamespace("glitter_1"), ResourceLocation.withDefaultNamespace("glitter_0"),
    };
    private static final float CHARGING_ALPHA = 0.25F;

    private final TextureAtlasSprite[] sprites;
    private final Vec3 from;
    private final Vec3 to;
    private final float startAlpha;
    private final float fadeR;
    private final float fadeG;
    private final float fadeB;

    private VaultChargeParticle(final ClientLevel level, final Vec3 from, final Vec3 to, final int color, final float alpha, final int lifetime) {
        super(level, from.x, from.y, from.z);
        this.sprites = sprites();
        this.from = from;
        this.to = to;
        this.xd = 0.0;
        this.yd = 0.0;
        this.zd = 0.0;
        this.hasPhysics = false;
        this.quadSize *= 0.75F;
        this.lifetime = lifetime;
        this.startAlpha = alpha;
        this.setAlpha(alpha);
        this.fadeR = ((color >> 16) & 0xFF) / 255.0F;
        this.fadeG = ((color >> 8) & 0xFF) / 255.0F;
        this.fadeB = (color & 0xFF) / 255.0F;
        this.setColor((this.fadeR + 1.0F) / 2.0F, (this.fadeG + 1.0F) / 2.0F, (this.fadeB + 1.0F) / 2.0F);
        this.setSprite(this.sprites[0]);
    }

    public static void charging(final Level level, final BlockPos pos, final float speed) {
        final Vec3 center = VecHelper.getCenterOf(pos);
        final Vec3 from = VecHelper.offsetRandomly(center, level.random, 0.65F);
        add(new VaultChargeParticle((ClientLevel) level, from, center, color(speed), CHARGING_ALPHA, 12 + level.random.nextInt(8)));
    }

    public static void burst(final Level level, final BlockPos pos, final float speed) {
        final Vec3 center = VecHelper.getCenterOf(pos);
        final Vec3 baseMotion = new Vec3(0.25, 0.1, 0);
        final int color = color(speed);
        for (int angle = 0; angle < 360; angle += 10) {
            final Vec3 motion = VecHelper.rotate(baseMotion, angle, Direction.Axis.Y);
            final Vec3 from = center.add(motion.normalize().scale(0.25F));
            add(new VaultChargeParticle((ClientLevel) level, from, from.add(motion.scale(3.0)), color, 1.0F, 12 + level.random.nextInt(4)));
        }
    }

    private static int color(final float speed) {
        final IRotate.SpeedLevel level = IRotate.SpeedLevel.of(speed);
        return (level == IRotate.SpeedLevel.NONE ? IRotate.SpeedLevel.SLOW : level).getColor();
    }

    private static void add(final VaultChargeParticle particle) {
        Minecraft.getInstance().particleEngine.add(particle);
    }

    private static TextureAtlasSprite[] sprites() {
        final TextureAtlas atlas = (TextureAtlas) Minecraft.getInstance().getTextureManager().getTexture(TextureAtlas.LOCATION_PARTICLES);
        final TextureAtlasSprite[] sprites = new TextureAtlasSprite[FRAMES.length];
        for (int i = 0; i < FRAMES.length; i++) {
            sprites[i] = atlas.getSprite(FRAMES[i]);
        }
        return sprites;
    }

    @Override
    public void tick() {
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;
        if (this.age++ >= this.lifetime) {
            this.remove();
            return;
        }
        this.setSprite(this.sprites[Math.min(this.sprites.length - 1, this.age * (this.sprites.length - 1) / this.lifetime)]);
        final float progress = (float) this.age / this.lifetime;
        this.x = Mth.lerp(progress, this.from.x, this.to.x);
        this.y = Mth.lerp(progress, this.from.y, this.to.y);
        this.z = Mth.lerp(progress, this.from.z, this.to.z);
        if (this.age > this.lifetime / 2) {
            this.setAlpha(this.startAlpha * (1.0F - (progress - 0.5F) * 2.0F));
            this.rCol += (this.fadeR - this.rCol) * 0.2F;
            this.gCol += (this.fadeG - this.gCol) * 0.2F;
            this.bCol += (this.fadeB - this.bCol) * 0.2F;
        }
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    @Override
    public int getLightColor(final float partialTick) {
        return 15728880;
    }
}
