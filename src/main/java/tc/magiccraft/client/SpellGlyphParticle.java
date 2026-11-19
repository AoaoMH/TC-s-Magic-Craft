package tc.magiccraft.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.RandomSource;

/**
 * Floating Standard Galactic Alphabet glyph spawned on a successful spell cast.
 * Drifts slowly outward with gentle lift, zero gravity, and linear alpha fade in the second half.
 */
public final class SpellGlyphParticle extends SingleQuadParticle {
    private static final float DRAG = 0.96F;
    private static final float FADE_START_PROGRESS = 0.5F;

    private SpellGlyphParticle(
            ClientLevel level,
            double x,
            double y,
            double z,
            ColorParticleOption options,
            TextureAtlasSprite sprite) {
        super(level, x, y, z, sprite);
        double theta = this.random.nextDouble() * Math.PI * 2.0;
        double phi = Math.acos(2.0 * this.random.nextDouble() - 1.0);
        double speed = 0.018 + this.random.nextDouble() * 0.024;
        this.xd = Math.sin(phi) * Math.cos(theta) * speed;
        this.yd = Math.cos(phi) * speed * 0.6 + 0.008;
        this.zd = Math.sin(phi) * Math.sin(theta) * speed;
        this.gravity = 0.0F;
        this.hasPhysics = false;
        this.lifetime = 20 + this.random.nextInt(21);
        this.quadSize = 0.08F + this.random.nextFloat() * 0.05F;
        this.rCol = options.getRed();
        this.gCol = options.getGreen();
        this.bCol = options.getBlue();
        this.alpha = 1.0F;
    }

    @Override
    public SingleQuadParticle.Layer getLayer() {
        return SingleQuadParticle.Layer.TRANSLUCENT;
    }

    @Override
    public int getLightCoords(float partialTick) {
        return LightCoordsUtil.withBlock(super.getLightCoords(partialTick), 15);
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
        this.move(this.xd, this.yd, this.zd);
        this.xd *= DRAG;
        this.yd *= DRAG;
        this.zd *= DRAG;
        float progress = (float) this.age / this.lifetime;
        this.alpha = progress <= FADE_START_PROGRESS
                ? 1.0F
                : Math.max(0.0F, 1.0F - (progress - FADE_START_PROGRESS) / (1.0F - FADE_START_PROGRESS));
    }

    public static final class Provider implements ParticleProvider<ColorParticleOption> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(
                ColorParticleOption options,
                ClientLevel level,
                double x,
                double y,
                double z,
                double xAux,
                double yAux,
                double zAux,
                RandomSource random) {
            return new SpellGlyphParticle(level, x, y, z, options, this.sprites.get(random));
        }
    }
}
