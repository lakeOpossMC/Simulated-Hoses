package edn.lakeopossmc.simulatedhoses.client;

import net.createmod.catnip.animation.AnimationTickHolder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;

// --- FLEXIBLE AUGER ROTATION INDICATOR --- //
// * Simulated's auger shaft indicator, for a flexible auger segment
public class AugerLineIndicatorParticle extends TextureSheetParticle {
    private static final ResourceLocation[] FRAMES = {
            ResourceLocation.withDefaultNamespace("glitter_7"), ResourceLocation.withDefaultNamespace("glitter_6"),
            ResourceLocation.withDefaultNamespace("glitter_5"), ResourceLocation.withDefaultNamespace("glitter_4"),
            ResourceLocation.withDefaultNamespace("glitter_3"), ResourceLocation.withDefaultNamespace("glitter_2"),
            ResourceLocation.withDefaultNamespace("glitter_1"), ResourceLocation.withDefaultNamespace("glitter_0"),
    };

    private final TextureAtlasSprite[] sprites;
    private final Vector3f origin;
    private final Vector3f axis;
    private final Vector3f side;
    private final float travel;
    private final float radius2;
    private final float angleOffset;
    private final float speed;
    private final float fadeR;
    private final float fadeG;
    private final float fadeB;
    private float radius;

    // * Starts at origin and travels travel blocks along axis
    public AugerLineIndicatorParticle(final ClientLevel level, final Vector3fc origin, final Vector3fc axis, final Vector3fc side, final float travel,
                                      final int color, final float speed, final float radius1, final float radius2, final float angleOffset,
                                      final int lifeSpan) {
        super(level, origin.x(), origin.y(), origin.z());
        this.sprites = sprites();
        this.origin = new Vector3f(origin);
        this.axis = new Vector3f(axis);
        this.side = new Vector3f(side);
        this.travel = travel;
        this.radius = radius1;
        this.radius2 = radius2;
        this.angleOffset = angleOffset;
        this.speed = speed;
        this.xd = 0.0;
        this.yd = 0.0;
        this.zd = 0.0;
        this.hasPhysics = false;
        this.quadSize *= 0.75F;
        this.lifetime = lifeSpan + this.random.nextInt(32);
        this.fadeR = ((color >> 16) & 0xFF) / 255.0F;
        this.fadeG = ((color >> 8) & 0xFF) / 255.0F;
        this.fadeB = (color & 0xFF) / 255.0F;
        this.setColor((this.fadeR + 1.0F) / 2.0F, (this.fadeG + 1.0F) / 2.0F, (this.fadeB + 1.0F) / 2.0F);
        this.setSprite(this.sprites[0]);
        this.place();
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;
    }

    private static TextureAtlasSprite[] sprites() {
        final AbstractTexture texture = Minecraft.getInstance().getTextureManager().getTexture(TextureAtlas.LOCATION_PARTICLES);
        final TextureAtlasSprite[] sprites = new TextureAtlasSprite[FRAMES.length];
        for (int i = 0; i < FRAMES.length; i++) {
            sprites[i] = ((TextureAtlas) texture).getSprite(FRAMES[i]);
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
        if (this.age > this.lifetime / 2) {
            this.setAlpha(1.0F - ((float) this.age - (float) (this.lifetime / 2)) / (float) this.lifetime);
            this.rCol += (this.fadeR - this.rCol) * 0.2F;
            this.gCol += (this.fadeG - this.gCol) * 0.2F;
            this.bCol += (this.fadeB - this.bCol) * 0.2F;
        }
        this.radius += (this.radius2 - this.radius) * 0.1F;
        this.place();
    }

    private void place() {
        final float time = AnimationTickHolder.getTicks(this.level);
        float angle = ((time * this.speed) % 360.0F) - (this.speed / 2.0F * this.age * ((float) this.age / this.lifetime));
        angle += this.angleOffset * 360.0F;
        final Vector3f offset = new Vector3f(this.side).mul(this.radius)
                .rotate(new Quaternionf().rotationAxis((float) Math.toRadians(angle), this.axis));
        final float along = this.travel * this.age / this.lifetime;
        this.x = this.origin.x + offset.x + this.axis.x * along;
        this.y = this.origin.y + offset.y + this.axis.y * along;
        this.z = this.origin.z + offset.z + this.axis.z * along;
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
