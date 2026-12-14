package com.cmcy.offense_armer;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

/**
 * 马赫环粒子：环形贴图，随时间扩张并淡出。
 */
public class MachRingParticle extends TextureSheetParticle {
    private final Quaternionf front;
    private final Quaternionf back;
    private final Vec3 normal;

    protected MachRingParticle(ClientLevel level, double x, double y, double z, Vec3 axis, SpriteSet sprites) {
        super(level, x, y, z, 0, 0, 0);
        normal = axis.lengthSqr() < 1.0E-6 ? new Vec3(0, 0, 1) : axis.normalize();
        front = new Quaternionf().rotationTo(0, 0, 1, (float) normal.x, (float) normal.y, (float) normal.z);
        back = new Quaternionf(front).rotateY((float) Math.PI);
        lifetime = 11;
        setSpriteFromAge(sprites);
        quadSize = 1.9f;
        setColor(0.68f, 0.95f, 1f);
        alpha = 0.74f;
        hasPhysics = false;
        xd = yd = zd = 0;
    }

    @Override
    public void render(VertexConsumer consumer, Camera camera, float partialTick) {
        Vec3 eye = camera.getPosition();
        boolean facing = (eye.x - x) * normal.x + (eye.y - y) * normal.y + (eye.z - z) * normal.z >= 0;
        renderRotatedQuad(consumer, camera, facing ? front : back, partialTick);
    }

    @Override
    public float getQuadSize(float partialTick) {
        float remaining = Math.max(0, 1f - (age + partialTick) / lifetime);
        return quadSize - 1.36f * remaining * remaining;
    }

    @Override
    public void tick() {
        super.tick();
        float remaining = Math.max(0, 1f - (float) age / lifetime);
        alpha = 0.74f * remaining * remaining;
    }

    @Override
    protected int getLightColor(float partialTick) {
        return net.minecraft.client.renderer.LightTexture.FULL_BRIGHT;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level,
                                       double x, double y, double z,
                                       double xs, double ys, double zs) {
            return new MachRingParticle(level, x, y, z, new Vec3(xs, ys, zs), sprites);
        }
    }
}
