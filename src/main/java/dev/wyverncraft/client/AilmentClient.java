package dev.wyverncraft.client;

import dev.wyverncraft.ailment.Ailments;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

/** The stars above a stunned creature. The server puts a new one a little further each time, so each of them stays where it is and fades. */
final class AilmentClient {
    private AilmentClient() {}

    static void install(IEventBus modBus) {
        modBus.addListener((RegisterParticleProvidersEvent event) -> event.registerSpriteSet(Ailments.STAR.get(),
                sprites -> (type, level, x, y, z, xSpeed, ySpeed, zSpeed) -> new Star(level, x, y, z, sprites)));
    }

    private static final class Star extends TextureSheetParticle {
        private static final int LASTS = 5;
        private static final int BRIGHT = 0xF000F0;

        private Star(ClientLevel level, double x, double y, double z, SpriteSet sprites) {
            super(level, x, y, z);
            pickSprite(sprites);
            lifetime = LASTS;
            quadSize = 0.16f;
            hasPhysics = false;
        }

        @Override
        public void tick() {
            super.tick();
            quadSize *= 0.8f;
        }

        @Override
        protected int getLightColor(float partialTick) {
            return BRIGHT;
        }

        @Override
        public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_OPAQUE;
        }
    }
}
