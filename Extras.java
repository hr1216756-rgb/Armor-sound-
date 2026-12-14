package com.exterleo.breathe;

import java.util.concurrent.ThreadLocalRandom;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.FluidState;

/** Efek tambahan: percikan perahu, air terjun, cahaya portal End, sinar matahari di bawah air. */
public final class Extras {
    private Extras() {}

    private static double boatX = Double.NaN, boatZ = Double.NaN;

    public static void tick(ClientLevel level, LocalPlayer p, long t) {
        boat(level, p);
        if (Env.underwater) {
            if (Env.bright) underwaterRays(level, p, t);
            return;
        }
        if (t % 4 == 0) falls(level, p);
        if (t % 6 == 0) endPortal(level, p);
    }

    // ---------- percikan & jejak air dari perahu ----------
    private static void boat(ClientLevel level, LocalPlayer p) {
        Entity v = p.getVehicle();
        if (v == null) { boatX = Double.NaN; return; }
        String path = BuiltInRegistries.ENTITY_TYPE.getKey(v.getType()).getPath();
        if (!(path.endsWith("boat") || path.endsWith("raft"))) { boatX = Double.NaN; return; }
        double x = v.getX(), z = v.getZ();
        if (Double.isNaN(boatX)) { boatX = x; boatZ = z; return; }
        double dx = x - boatX, dz = z - boatZ;
        boatX = x;
        boatZ = z;
        double sp = Math.sqrt(dx * dx + dz * dz);
        if (sp < 0.05 || sp > 3.0) return;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        m.set((int) Math.floor(x), (int) Math.floor(v.getY() + 0.1), (int) Math.floor(z));
        if (!level.getFluidState(m).is(FluidTags.WATER)) return;
        ThreadLocalRandom r = ThreadLocalRandom.current();
        double fx = dx / sp, fz = dz / sp;
        double sx = -fz, sz = fx;
        double y = v.getY() + 0.3;
        float yaw = (float) Math.atan2(-fx, -fz);
        // haluan: percikan ke samping dan ke atas
        for (int s = -1; s <= 1; s += 2) {
            Fx.spawn(level, "waves_splash", x + fx * 0.9 + sx * 0.5 * s, y, z + fz * 0.9 + sz * 0.5 * s,
                sx * 0.07 * s + fx * 0.04, r.nextDouble(0.08, 0.20), sz * 0.07 * s + fz * 0.04);
            Fx.spawn(level, "waves_wake_fleck", x + fx * 0.6 + sx * 0.6 * s, y - 0.1, z + fz * 0.6 + sz * 0.6 * s,
                sx * 0.05 * s, r.nextDouble(0.05, 0.12), sz * 0.05 * s);
        }
        // buritan: jejak buih datar + riak
        Fx.spawn(level, "waves_wake_puff", x - fx * 1.0 + r.nextDouble(-0.2, 0.2), y - 0.15, z - fz * 1.0 + r.nextDouble(-0.2, 0.2), 0.0, 0.01, 0.0);
        Fx.spawn(level, "waves_wake_strip_" + r.nextInt(4), x - fx * 1.2, y - 0.2, z - fz * 1.2, yaw, 0.0, 0.0);
    }

    // ---------- percikan air terjun ----------
    private static void falls(ClientLevel level, LocalPlayer p) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        BlockPos o = p.blockPosition();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos up = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos down = new BlockPos.MutableBlockPos();
        for (int i = 0; i < 60; i++) {
            m.set(o.getX() + r.nextInt(-16, 17), o.getY() + r.nextInt(-8, 9), o.getZ() + r.nextInt(-16, 17));
            FluidState f = level.getFluidState(m);
            if (!f.is(FluidTags.WATER) || f.isSource()) continue;
            if (!level.getFluidState(up.set(m.getX(), m.getY() + 1, m.getZ())).is(FluidTags.WATER)) continue;
            FluidState below = level.getFluidState(down.set(m.getX(), m.getY() - 1, m.getZ()));
            boolean landing = below.isEmpty() ? !level.getBlockState(down).isAir() : below.isSource();
            if (!landing) continue;
            double cx = m.getX() + 0.5, cz = m.getZ() + 0.5, y = m.getY() + 0.2;
            for (int k = 0; k < 3; k++) {
                Fx.spawn(level, "water_fall_spray", cx + r.nextDouble(-0.4, 0.4), y, cz + r.nextDouble(-0.4, 0.4),
                    r.nextDouble(-0.05, 0.05), r.nextDouble(0.08, 0.2), r.nextDouble(-0.05, 0.05));
            }
            Fx.spawn(level, "water_fall_puff", cx + r.nextDouble(-0.3, 0.3), y + 0.1, cz + r.nextDouble(-0.3, 0.3), 0.0, 0.03, 0.0);
            if (r.nextInt(3) == 0) Fx.spawn(level, "water_fall_foam", cx, y, cz, r.nextDouble(-0.02, 0.02), 0.02, r.nextDouble(-0.02, 0.02));
            return;
        }
    }

    // ---------- cahaya portal End ----------
    private static void endPortal(ClientLevel level, LocalPlayer p) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        BlockPos o = p.blockPosition();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int i = 0; i < 80; i++) {
            m.set(o.getX() + r.nextInt(-14, 15), o.getY() + r.nextInt(-6, 7), o.getZ() + r.nextInt(-14, 15));
            if (!level.getBlockState(m).is(Blocks.END_PORTAL)) continue;
            double cx = m.getX() + 0.5, cz = m.getZ() + 0.5, y = m.getY() + 1.1;
            Fx.spawn(level, "portals_end_light", cx, y, cz, 0.0, 0.0, 0.0);
            Fx.spawn(level, "portals_end_light", cx, y, cz, 1.5707964f, 0.0, 0.0);
            return;
        }
    }

    // ---------- sinar matahari di dalam air ----------
    private static void underwaterRays(ClientLevel level, LocalPlayer p, long t) {
        if (t % 3 != 0) return;
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (int i = 0; i < 2; i++) {
            Fx.spawn(level, "sounds_sun_ray", p.getX() + r.nextDouble(-9, 9), p.getY() + r.nextDouble(1.5, 6),
                p.getZ() + r.nextDouble(-9, 9), 0.006, -0.012, 0.0);
        }
        if (t % 6 == 0) Fx.spawn(level, "sounds_sun_glare", p.getX() + r.nextDouble(-6, 6), p.getY() + r.nextDouble(2, 5),
            p.getZ() + r.nextDouble(-6, 6), 0.0, 0.0, 0.0);
    }
}
