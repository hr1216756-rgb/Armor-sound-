package com.exterleo.breathe;

import java.util.concurrent.ThreadLocalRandom;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Ombak sederhana: tiap tepi pantai (sel buih dari Fx) mendapat siklus ~8 detik:
 * gelombang mendekat dari laut -> pecah -> buih naik ke pasir (pasir basah) -> surut.
 * Memakai particle asli Bedrock (waves_swell_seg, waves_lip, waves_burst, waves_spray, waves_mist,
 * waves_wall_plume, waves_foam_line, waves_carpet). Bukan salinan surf.js, hanya pendekatannya.
 */
public final class Surf {
    private Surf() {}

    private static final int PERIOD = 160;
    private static final int SWELL = 44;
    private static final int RUN_END = 92;
    private static final int BACK_END = 140;
    private static final double OFFSHORE = 4.5;
    private static final double RUN_UP = 1.7;

    private static BreatheParticle.Extra extra(int life, float size, float alpha, float r, float g, float b) {
        BreatheParticle.Extra e = new BreatheParticle.Extra();
        e.life = life;
        e.size = size;
        e.alpha = alpha;
        e.r = r;
        e.g = g;
        e.b = b;
        return e;
    }

    public static void tick(ClientLevel level, LocalPlayer p, long t) {
        if (t % 2 != 0) return;
        double reach2 = 22.0 * 22.0;
        int[] budget = { 70 };
        for (Fx.FoamCell c : Fx.foamCells.values()) {
            if (budget[0] <= 0) return;
            for (Fx.FoamPiece pc : c.pieces) {
                if (pc.corner) continue;
                double ddx = pc.x - p.getX(), ddz = pc.z - p.getZ();
                if (ddx * ddx + ddz * ddz > reach2) continue;
                double dx = -Math.sin(pc.yaw), dz = -Math.cos(pc.yaw); // arah menuju daratan
                double along = pc.x * (-dz) + pc.z * dx;                // koordinat sepanjang garis pantai
                int ph = (int) Math.floorMod(t - Math.round(along * 2.0), (long) PERIOD);
                wave(level, pc, dx, dz, ph, budget);
            }
        }
    }

    private static boolean water(ClientLevel level, double x, double y, double z) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        m.set((int) Math.floor(x), (int) Math.floor(y - 0.2), (int) Math.floor(z));
        return level.getFluidState(m).is(FluidTags.WATER);
    }

    private static void wave(ClientLevel level, Fx.FoamPiece pc, double dx, double dz, int ph, int[] budget) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        double sx = -dz, sz = dx;                     // searah garis pantai
        double ex = pc.x + dx * 0.25, ez = pc.z + dz * 0.25; // garis air/darat
        double y = pc.y;

        if (ph < SWELL) {
            double k = ph / (double) SWELL;
            double d = OFFSHORE * (1.0 - k) + 0.15;
            double cx = ex - dx * d, cz = ez - dz * d;
            if (!water(level, cx, y, cz)) return;
            double h = 0.06 + 0.14 * Math.sin(Math.PI * Math.min(1.0, k * 1.1));
            for (int i = 0; i < 2; i++) {
                double o = r.nextDouble(-0.5, 0.5);
                Fx.spawn(level, "waves_swell_seg", cx + sx * o, y + h, cz + sz * o,
                    dx * 0.04, 0.0, dz * 0.04, extra(6, 0.15f, 0.85f, 0.9f, 0.97f, 1f));
                budget[0]--;
            }
            if (water(level, cx - dx * 0.4, y, cz - dz * 0.4)) {
                double o = r.nextDouble(-0.5, 0.5);
                Fx.spawn(level, "waves_lip", cx - dx * 0.35 + sx * o, y + h * 0.6, cz - dz * 0.35 + sz * o,
                    dx * 0.03, 0.0, dz * 0.03, extra(6, 0.12f, 0.7f, 1f, 1f, 1f));
                budget[0]--;
            }
        } else if (ph < SWELL + 6) {
            for (int i = 0; i < 2; i++) {
                double o = r.nextDouble(-0.5, 0.5);
                double px = ex + sx * o, pz = ez + sz * o;
                Fx.spawn(level, "waves_burst", px, y + 0.1, pz, dx * 0.05, r.nextDouble(0.10, 0.20), dz * 0.05,
                    extra(16, 0.14f, 0.9f, 1f, 1f, 1f));
                Fx.spawn(level, "waves_spray", px, y + 0.1, pz, dx * 0.06 + r.nextDouble(-0.02, 0.02),
                    r.nextDouble(0.12, 0.24), dz * 0.06 + r.nextDouble(-0.02, 0.02), extra(14, 0.10f, 0.85f, 1f, 1f, 1f));
                budget[0] -= 2;
            }
            if (ph == SWELL) {
                Fx.spawn(level, "waves_wall_plume", ex, y + 0.25, ez, dx * 0.02, 0.05, dz * 0.02, extra(26, 0.26f, 0.8f, 1f, 1f, 1f));
                Fx.spawn(level, "waves_mist", ex, y + 0.2, ez, dx * 0.03, 0.03, dz * 0.03, extra(30, 0.12f, 0.6f, 1f, 1f, 1f));
                budget[0] -= 2;
            }
        } else if (ph < BACK_END) {
            boolean up = ph < RUN_END;
            double k = up ? (ph - SWELL) / (double) (RUN_END - SWELL) : 1.0 - (ph - RUN_END) / (double) (BACK_END - RUN_END);
            double u = RUN_UP * Math.sin(Math.PI / 2.0 * k);
            double fx = ex + dx * u, fz = ez + dz * u;
            int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(fx), (int) Math.floor(fz));
            if (Math.abs(top - (y + 0.1)) > 1.3) return;
            double o = r.nextDouble(-0.5, 0.5);
            float a = up ? 0.85f : 0.55f;
            Fx.spawn(level, "waves_foam_line", fx + sx * o, top + 0.03, fz + sz * o, pc.yaw, 0.0, 0.0,
                extra(10, 0.30f, a, 1f, 1f, 1f));
            budget[0]--;
            if (up && ph % 8 == 0) {
                // pasir basah: bercak gelap di sepanjang jalur naik buih
                for (int i = 0; i < 2; i++) {
                    double uu = r.nextDouble(0.1, Math.max(0.2, u));
                    double oo = r.nextDouble(-0.5, 0.5);
                    double wx = ex + dx * uu + sx * oo, wz = ez + dz * uu + sz * oo;
                    int wt = level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(wx), (int) Math.floor(wz));
                    if (Math.abs(wt - (y + 0.1)) > 1.3) continue;
                    Fx.spawn(level, "waves_carpet", wx, wt + 0.015, wz, pc.yaw, 0.0, 0.0,
                        extra(200, 0.55f, 0.32f, 0.22f, 0.17f, 0.10f));
                    budget[0]--;
                }
            }
        }
    }
}
