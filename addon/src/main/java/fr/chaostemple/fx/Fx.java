package fr.chaostemple.fx;

/**
 * Le dessin des attaques, en quadrilatères unis : rien d'autre que des nombres, pour rester identique avec ou sans shaders. Tout dépend
 * seulement de l'âge de l'effet (en ticks), jamais d'une image précédente. L'appelant fournit la caméra, le sol et la sortie.
 */
public abstract class Fx {
    protected static final int WHITE = 0xFFFFFF, INK = 0x140822;
    /** Décollement du sol, pour ne pas scintiller dans les blocs. */
    protected static final double LIFT = 0.08;
    /** Position de la caméra. */
    protected double cx, cy, cz;

    protected abstract void quad(double x0, double y0, double z0, double x1, double y1, double z1, double x2, double y2, double z2, double x3, double y3, double z3, int rgb, double a);

    /** Hauteur du sol ; none au-dessus du vide. */
    protected abstract double ground(double x, double z, double none);

    /** Hauteur du sol si elle est à moins de climb de base, sinon base. */
    protected abstract double near(double x, double z, double base, double climb);

    // ---- outils
    static double hash(double n) {
        double x = Math.sin(n * 127.1 + 11.7) * 43758.5453;
        return x - Math.floor(x);
    }

    static double frac(double x) {
        return x - Math.floor(x);
    }

    static double clamp(double x, double a, double b) {
        return Math.min(b, Math.max(a, x));
    }

    static double smooth(double x) {
        double k = clamp(x, 0, 1);
        return k * k * (3 - 2 * k);
    }

    static int mix(int a, int b, double k) {
        int r = (int) Math.round((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * k);
        int g = (int) Math.round((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * k);
        int c = (int) Math.round((a & 255) + ((b & 255) - (a & 255)) * k);
        return r << 16 | g << 8 | c;
    }

    /** Carré tourné vers la caméra : le « pixel » de tous les effets. */
    void dot(double x, double y, double z, double s, int rgb, double a) {
        double vx = x - cx, vy = y - cy, vz = z - cz;
        double l = Math.max(1e-6, Math.sqrt(vx * vx + vy * vy + vz * vz)), h = Math.max(1e-6, Math.sqrt(vx * vx + vz * vz));
        double w = Math.max(s, l * 0.0022) / 2;
        double rx = -vz / h * w, rz = vx / h * w, ux = -vx * vy / (l * h) * w, uy = h / l * w, uz = -vz * vy / (l * h) * w;
        quad(x - rx - ux, y - uy, z - rz - uz, x + rx - ux, y - uy, z + rz - uz, x + rx + ux, y + uy, z + rz + uz, x - rx + ux, y + uy, z - rz + uz, rgb, a);
    }

    /** Cube qui tourne sur lui-même : six faces et leurs arêtes. h : demi-côté. */
    void cube(double x, double y, double z, double h, double turn, double tilt, int rgb, double a) {
        if (h < 0.01 || a < 0.01) return;
        double c = Math.cos(turn), s = Math.sin(turn), d = Math.cos(tilt), e = Math.sin(tilt);
        double ux = c * h, uy = s * e * h, uz = s * d * h, vx = 0, vy = d * h, vz = -e * h, wx = -s * h, wy = c * e * h, wz = c * d * h;
        int edge = mix(rgb, WHITE, 0.5);
        for (int k = -1; k <= 1; k += 2) {
            quad(x + k * ux - vx - wx, y + k * uy - vy - wy, z + k * uz - vz - wz, x + k * ux + vx - wx, y + k * uy + vy - wy, z + k * uz + vz - wz, x + k * ux + vx + wx, y + k * uy + vy + wy, z + k * uz + vz + wz, x + k * ux - vx + wx, y + k * uy - vy + wy, z + k * uz - vz + wz, rgb, a * 0.8);
            quad(x + k * vx - ux - wx, y + k * vy - uy - wy, z + k * vz - uz - wz, x + k * vx + ux - wx, y + k * vy + uy - wy, z + k * vz + uz - wz, x + k * vx + ux + wx, y + k * vy + uy + wy, z + k * vz + uz + wz, x + k * vx - ux + wx, y + k * vy - uy + wy, z + k * vz - uz + wz, rgb, a);
            quad(x + k * wx - ux - vx, y + k * wy - uy - vy, z + k * wz - uz - vz, x + k * wx + ux - vx, y + k * wy + uy - vy, z + k * wz + uz - vz, x + k * wx + ux + vx, y + k * wy + uy + vy, z + k * wz + uz + vz, x + k * wx - ux + vx, y + k * wy - uy + vy, z + k * wz - uz + vz, rgb, a * 0.65);
            for (int m = -1; m <= 1; m += 2) {
                line(x + k * ux + m * vx - wx, y + k * uy + m * vy - wy, z + k * uz + m * vz - wz, x + k * ux + m * vx + wx, y + k * uy + m * vy + wy, z + k * uz + m * vz + wz, h * 0.1, h * 0.1, edge, a);
                line(x + k * ux + m * wx - vx, y + k * uy + m * wy - vy, z + k * uz + m * wz - vz, x + k * ux + m * wx + vx, y + k * uy + m * wy + vy, z + k * uz + m * wz + vz, h * 0.1, h * 0.1, edge, a);
                line(x + k * vx + m * wx - ux, y + k * vy + m * wy - uy, z + k * vz + m * wz - uz, x + k * vx + m * wx + ux, y + k * vy + m * wy + uy, z + k * vz + m * wz + uz, h * 0.1, h * 0.1, edge, a);
            }
        }
    }

    /** Trait tourné vers la caméra, de largeur w0 puis w1. */
    void line(double x0, double y0, double z0, double x1, double y1, double z1, double w0, double w1, int rgb, double a) {
        double dx = x1 - x0, dy = y1 - y0, dz = z1 - z0;
        double k = clamp(((cx - x0) * dx + (cy - y0) * dy + (cz - z0) * dz) / Math.max(1e-6, dx * dx + dy * dy + dz * dz), 0, 1);
        double vx = cx - x0 - dx * k, vy = cy - y0 - dy * k, vz = cz - z0 - dz * k;
        double sx = dy * vz - dz * vy, sy = dz * vx - dx * vz, sz = dx * vy - dy * vx, l = Math.sqrt(sx * sx + sy * sy + sz * sz);
        if (l < 1e-6) return;
        double far = Math.sqrt(vx * vx + vy * vy + vz * vz) * 0.0022;
        double p = (w0 <= 0 ? 0 : Math.max(w0, far)) / 2 / l, q = (w1 <= 0 ? 0 : Math.max(w1, far)) / 2 / l;
        quad(x0 - sx * p, y0 - sy * p, z0 - sz * p, x0 + sx * p, y0 + sy * p, z0 + sz * p, x1 + sx * q, y1 + sy * q, z1 + sz * q, x1 - sx * q, y1 - sy * q, z1 - sz * q, rgb, a);
    }

    /** Éclat de cristal : corps coloré, pointe claire. */
    void shard(double x, double y, double z, double tx, double ty, double tz, double w, int rgb, double a) {
        double mx = x + (tx - x) * 0.55, my = y + (ty - y) * 0.55, mz = z + (tz - z) * 0.55;
        line(x, y, z, mx, my, mz, w, w * 0.8, rgb, a);
        line(mx, my, mz, tx, ty, tz, w * 0.8, 0, mix(rgb, WHITE, 0.55), a);
        line(x, y, z, mx, my, mz, w * 0.3, w * 0.2, mix(rgb, WHITE, 0.7), a);
    }

    /** Bande posée au sol entre deux rayons, de l'angle a0 à a1. */
    void band(double x, double y, double z, double r0, double r1, double a0, double a1, double climb, int rgb, double a) {
        double c0 = Math.cos(a0), s0 = Math.sin(a0), c1 = Math.cos(a1), s1 = Math.sin(a1);
        double m = (r0 + r1) / 2, y0 = near(x + c0 * m, z + s0 * m, y, climb) + LIFT, y1 = near(x + c1 * m, z + s1 * m, y, climb) + LIFT;
        if (Math.abs(y1 - y0) > 2.2) return; // pas de trait vertical le long d'un mur
        quad(x + c0 * r0, y0, z + s0 * r0, x + c0 * r1, y0, z + s0 * r1, x + c1 * r1, y1, z + s1 * r1, x + c1 * r0, y1, z + s1 * r0, rgb, a);
    }

    // ---- zone de danger au sol : dalles qui s'allument du centre au bord, couronne de crocs, étoile du temple qui tourne
    public void zone(double x, double y, double z, double r, double dir, double half, double fill, double climb, int rgb, double age, double a) {
        boolean full = half >= Math.PI - 0.001;
        int n = (int) Math.ceil(r);
        double bx = Math.floor(x), bz = Math.floor(z);
        int hot = mix(rgb, WHITE, 0.6);
        for (int i = -n; i <= n; i++) {
            for (int j = -n; j <= n; j++) {
                double qx = bx + i, qz = bz + j, ox = qx + 0.5 - x, oz = qz + 0.5 - z, d = Math.sqrt(ox * ox + oz * oz);
                if (d > r) continue;
                if (!full && Math.abs(Math.IEEEremainder(Math.atan2(oz, ox) - dir, Math.PI * 2)) > half) continue;
                double gy = near(qx + 0.5, qz + 0.5, y, climb) + LIFT;
                boolean lit = d <= r * fill;
                double wave = Math.max(0, 1 - Math.abs(frac(age * 0.045 - d / 9) - 0.5) * 5);
                double glow = (lit ? 0.5 : 0.13) + wave * (lit ? 0.18 : 0.12), inset = lit ? 0.03 : 0.12;
                quad(qx + inset, gy, qz + inset, qx + inset, gy, qz + 1 - inset, qx + 1 - inset, gy, qz + 1 - inset, qx + 1 - inset, gy, qz + inset, rgb, glow * a);
                if (lit && d > r * fill - 1.1 && fill < 0.995) quad(qx + 0.25, gy + 0.02, qz + 0.25, qx + 0.25, gy + 0.02, qz + 0.75, qx + 0.75, gy + 0.02, qz + 0.75, qx + 0.75, gy + 0.02, qz + 0.25, hot, 0.8 * a);
            }
        }
        int seg = (int) clamp(Math.floor(r * half * 2 / 0.9), 10, 160);
        for (int i = 0; i < seg; i++) {
            double a0 = dir - half + 2 * half * i / seg, a1 = dir - half + 2 * half * (i + 1) / seg, mid = (a0 + a1) / 2;
            band(x, y, z, Math.max(0, r - 0.32), r, a0, a1, climb, hot, 0.95 * a);
            double run = full ? frac(i / 6.0 - age * 0.06) : frac(i / 6.0);
            if (run > 0.34) continue;
            double px = x + Math.cos(mid) * r, pz = z + Math.sin(mid) * r, py = near(px, pz, y, climb);
            double tall = 0.9 + 0.7 * fill + 0.25 * Math.sin(age * 0.35 + i);
            shard(px, py, pz, px - Math.cos(mid) * 0.35, py + tall, pz - Math.sin(mid) * 0.35, 0.34, rgb, 0.85 * a);
        }
        if (!full) {
            for (int s = -1; s <= 1; s += 2) {
                double e = dir + half * s, steps = Math.ceil(r);
                for (int i = 0; i < steps; i++) {
                    double r0 = r * i / steps, r1 = r * (i + 0.8) / steps, xa = x + Math.cos(e) * r0, za = z + Math.sin(e) * r0, xb = x + Math.cos(e) * r1, zb = z + Math.sin(e) * r1;
                    line(xa, near(xa, za, y, climb) + 0.15, za, xb, near(xb, zb, y, climb) + 0.15, zb, 0.28, 0.28, hot, 0.9 * a);
                }
            }
            return;
        }
        if (r < 2.2) return;
        for (int s = 0; s < 2; s++) {
            for (int i = 0; i < 4; i++) {
                double t0 = age * (s == 0 ? 0.03 : -0.03) + Math.PI / 2 * i, t1 = t0 + Math.PI / 2, rr = r * 0.86;
                double xa = x + Math.cos(t0) * rr, za = z + Math.sin(t0) * rr, xb = x + Math.cos(t1) * rr, zb = z + Math.sin(t1) * rr;
                for (int k = 0; k < 4; k++) {
                    double x0 = xa + (xb - xa) * k / 4, z0 = za + (zb - za) * k / 4, x1 = xa + (xb - xa) * (k + 1) / 4, z1 = za + (zb - za) * (k + 1) / 4;
                    double y0 = near(x0, z0, y, climb), y1 = near(x1, z1, y, climb);
                    if (Math.abs(y0 - y1) < 5) line(x0, y0 + 0.14, z0, x1, y1 + 0.14, z1, 0.14, 0.14, hot, 0.6 * a);
                }
            }
        }
    }

    // ---- onde de choc : une vague de cristaux qui jaillissent du sol et retombent derrière elle
    public void wave(double x, double y, double z, double r, double speed, int rgb, double age, double a) {
        int hot = mix(rgb, WHITE, 0.65), dark = mix(rgb, INK, 0.45);
        for (int row = 0; row < 3; row++) {
            double rr = r - row * 1.3;
            if (rr < 0.6) continue;
            int n = (int) clamp(Math.floor(rr * 6.283 / (0.95 + row * 0.35)), 10, 210);
            for (int i = 0; i < n; i++) {
                double h = hash(i * 7.3 + row * 31), f = Math.PI * 2 * (i + h * 0.6) / n, c = Math.cos(f), s = Math.sin(f);
                double px = x + c * rr, pz = z + s * rr, py = ground(px, pz, y);
                double tall = (row == 0 ? 1.5 + 1.1 * h : row == 1 ? 1 + 0.6 * h : 0.4 + 0.3 * h) * (0.85 + 0.15 * Math.sin(age * 1.7 + i));
                double lean = row == 0 ? 0.75 : row == 1 ? 0.25 : -0.2;
                shard(px, py - 0.1, pz, px + c * lean, py + tall, pz + s * lean, 0.55 - row * 0.1, row == 2 ? dark : rgb, (0.95 - row * 0.25) * a);
            }
        }
        int seg = (int) clamp(Math.floor(r * 6.283 / 1.2), 12, 200);
        for (int i = 0; i < seg; i++) {
            double a0 = Math.PI * 2 * i / seg, a1 = Math.PI * 2 * (i + 1) / seg;
            band(x, y, z, Math.max(0, r - 0.45), r + 0.1, a0, a1, 999, hot, 0.95 * a);
            band(x, y, z, Math.max(0, r - 2.2), Math.max(0, r - 0.45), a0, a1, 999, rgb, 0.4 * a);
            band(x, y, z, Math.max(0, r - 4.4), Math.max(0, r - 2.2), a0, a1, 999, dark, 0.25 * a);
            double h = hash(i * 3.1), up = frac(age * 0.07 + h), px = x + Math.cos(a0) * (r - up * 3), pz = z + Math.sin(a0) * (r - up * 3);
            if (h < 0.55) dot(px, ground(px, pz, y) + 0.4 + 5 * up * (1.1 - up), pz, 0.34 * (1 - up) + 0.08, hot, (1 - up) * a);
        }
    }

    /** Annonce d'une onde : des chevrons qui rentrent vers le centre, sur un cercle qui se resserre. */
    public void gather(double x, double y, double z, double r, double max, int rgb, double age, double a) {
        int hot = mix(rgb, WHITE, 0.6), seg = (int) clamp(Math.floor(r * 6.283 / 1.1), 12, 180);
        for (int i = 0; i < seg; i++) {
            double a0 = Math.PI * 2 * i / seg, a1 = Math.PI * 2 * (i + 1) / seg;
            band(x, y, z, Math.max(0, r - 0.3), r + 0.1, a0, a1, 999, hot, (i % 3 == 0 ? 0.35 : 0.95) * a);
        }
        for (int i = 0; i < 16; i++) {
            double f = Math.PI * 2 * i / 16 + age * 0.012, c = Math.cos(f), s = Math.sin(f);
            for (int k = 0; k < 4; k++) {
                double t = frac(k / 4.0 - age * 0.035), rr = r + (max - r) * t, w = 0.8 + rr * 0.03;
                if (rr < 1.5) continue;
                double tx = x + c * (rr - 0.9), tz = z + s * (rr - 0.9), ty = ground(tx, tz, y) + 0.16;
                double lx = x + c * rr - s * w, lz = z + s * rr + c * w, qx = x + c * rr + s * w, qz = z + s * rr - c * w;
                double fade = Math.min(1, 4 * t) * Math.min(1, 4 * (1 - t)) * a, ly = ground(lx, lz, y) + 0.16, qy = ground(qx, qz, y) + 0.16;
                if (Math.abs(ly - ty) < 2) line(tx, ty, tz, lx, ly, lz, 0.42, 0.14, rgb, 0.95 * fade);
                if (Math.abs(qy - ty) < 2) line(tx, ty, tz, qx, qy, qz, 0.42, 0.14, rgb, 0.95 * fade);
            }
        }
    }

    // ---- colonne : un coeur clair, deux rubans qui s'enroulent, des anneaux qui montent
    public void column(double x, double y, double z, double w, double height, int rgb, double age, double a) {
        double steps = clamp(Math.ceil(height / 1.5), 8, 60), dy = height / steps, thin = Math.min(0.9, 0.12 + w * 0.09);
        int hot = mix(rgb, WHITE, 0.75);
        for (int i = 0; i < steps; i++) {
            double k = i / steps, fade = (1 - k) * a, y0 = y + dy * i;
            line(x, y0, z, x, y0 + dy, z, w * 0.5, w * 0.5, rgb, 0.24 * fade);
            line(x, y0, z, x, y0 + dy, z, Math.min(1.6, w * 0.16), Math.min(1.6, w * 0.16), hot, 0.95 * fade);
            for (int s = 0; s < 3; s++) {
                double f0 = i * 0.42 - age * 0.14 + Math.PI * 2 / 3 * s, f1 = f0 + 0.42, r = w * 0.6;
                line(x + Math.cos(f0) * r, y0, z + Math.sin(f0) * r, x + Math.cos(f1) * r, y0 + dy, z + Math.sin(f1) * r, thin, thin, s == 0 ? hot : rgb, 0.9 * fade);
            }
        }
        for (int k = 0; k < 4; k++) {
            double t = frac(k / 4.0 + age * 0.018), yy = y + height * t * 0.8, r = w * (0.95 - 0.35 * t);
            for (int i = 0; i < 8; i++) {
                double f0 = Math.PI / 4 * i + age * 0.05, f1 = f0 + Math.PI / 4;
                line(x + Math.cos(f0) * r, yy, z + Math.sin(f0) * r, x + Math.cos(f1) * r, yy, z + Math.sin(f1) * r, 0.16, 0.16, hot, (1 - t) * 0.9 * a);
            }
        }
        for (int i = 0; i < 14; i++) {
            double t = frac(hash(i) + age * (0.012 + 0.01 * hash(i + 40))), f = hash(i + 9) * 6.283 + age * 0.04, r = w * (0.5 + 0.6 * hash(i + 70));
            dot(x + Math.cos(f) * r, y + height * 0.7 * t, z + Math.sin(f) * r, 0.3, hot, (1 - t) * a);
        }
    }

    // ---- rayon de visée : pointillés qui filent vers la cible
    public void sight(double x0, double y0, double z0, double x1, double y1, double z1, double w, int rgb, double age, double a) {
        double dx = x1 - x0, dy = y1 - y0, dz = z1 - z0, l = Math.max(0.01, Math.sqrt(dx * dx + dy * dy + dz * dz)), n = clamp(Math.ceil(l / 2.2), 4, 60);
        int hot = mix(rgb, WHITE, 0.6);
        line(x0, y0, z0, x1, y1, z1, w * 0.5, w * 0.35, rgb, 0.45 * a);
        for (int i = 0; i < n; i++) {
            double t = (i + frac(age * 0.22)) / n, u = Math.min(1, t + 0.42 / n);
            if (t >= 1) continue;
            line(x0 + dx * t, y0 + dy * t, z0 + dz * t, x0 + dx * u, y0 + dy * u, z0 + dz * u, w * 1.6, w * 0.7, hot, 0.95 * a);
        }
        double s = 0.9 + 0.15 * Math.sin(age * 0.6);
        for (int i = 0; i < 4; i++) {
            double f = Math.PI / 2 * i + age * 0.09, g = f + 0.9;
            line(x1 + Math.cos(f) * s, y1 + Math.sin(age * 0.05) * 0.2, z1 + Math.sin(f) * s, x1 + Math.cos(g) * s, y1 + Math.sin(age * 0.05) * 0.2, z1 + Math.sin(g) * s, 0.16, 0.16, hot, 0.95 * a);
        }
    }

    // ---- grand rayon : coeur blanc, deux hélices, anneaux de choc qui descendent, étoile à l'impact
    public void beam(double x0, double y0, double z0, double x1, double y1, double z1, double w, int rgb, double age, double a) {
        double dx = x1 - x0, dy = y1 - y0, dz = z1 - z0, l = Math.max(0.01, Math.sqrt(dx * dx + dy * dy + dz * dz));
        double ex = dx / l, ey = dy / l, ez = dz / l, h = Math.sqrt(ex * ex + ez * ez);
        double ux = h < 1e-3 ? 1 : -ez / h, uz = h < 1e-3 ? 0 : ex / h, vx = -uz * ey, vy = uz * ex - ux * ez, vz = ux * ey;
        int hot = mix(rgb, WHITE, 0.65);
        line(x0, y0, z0, x1, y1, z1, w * 1.7, w * 1.7, rgb, 0.22 * a);
        line(x0, y0, z0, x1, y1, z1, w, w, rgb, 0.6 * a);
        line(x0, y0, z0, x1, y1, z1, w * 0.42, w * 0.42, WHITE, 0.98 * a);
        double n = clamp(Math.ceil(l / 1.6), 6, 70), r = w * 0.85;
        for (int s = 0; s < 2; s++) {
            for (int i = 0; i < n; i++) {
                double t = i / n, u = (i + 1) / n, f = i * 0.8 - age * 0.7 + Math.PI * s, g = f + 0.8;
                double p = Math.cos(f) * r, q = Math.sin(f) * r, p2 = Math.cos(g) * r, q2 = Math.sin(g) * r;
                line(x0 + dx * t + ux * p + vx * q, y0 + dy * t + vy * q, z0 + dz * t + uz * p + vz * q, x0 + dx * u + ux * p2 + vx * q2, y0 + dy * u + vy * q2, z0 + dz * u + uz * p2 + vz * q2, w * 0.2 + 0.06, w * 0.2 + 0.06, s == 0 ? hot : rgb, 0.9 * a);
            }
        }
        for (int k = 0; k < 5; k++) {
            double t = frac(k / 5.0 + age * 0.06), rr = w * (1 + 0.5 * Math.sin(t * Math.PI));
            for (int i = 0; i < 8; i++) {
                double f = Math.PI / 4 * i, g = f + Math.PI / 4;
                double p = Math.cos(f) * rr, q = Math.sin(f) * rr, p2 = Math.cos(g) * rr, q2 = Math.sin(g) * rr;
                line(x0 + dx * t + ux * p + vx * q, y0 + dy * t + vy * q, z0 + dz * t + uz * p + vz * q, x0 + dx * t + ux * p2 + vx * q2, y0 + dy * t + vy * q2, z0 + dz * t + uz * p2 + vz * q2, 0.18, 0.18, hot, 0.85 * a);
            }
        }
        burst(x1, y1, z1, w * 2.2, 12, rgb, age, a);
        burst(x0, y0, z0, w * 1.4, 8, rgb, age + 50, a);
    }

    /** Étoile d'éclats qui scintille. */
    void burst(double x, double y, double z, double r, double n, int rgb, double age, double a) {
        for (int i = 0; i < n; i++) {
            double u = hash(i + Math.floor(age / 2) * 13) * 2 - 1, f = hash(i * 3 + Math.floor(age / 2) * 7) * 6.283, h = Math.sqrt(1 - u * u), l = r * (0.6 + 0.8 * hash(i + Math.floor(age / 2)));
            shard(x, y, z, x + Math.cos(f) * h * l, y + u * l, z + Math.sin(f) * h * l, r * 0.16, rgb, 0.9 * a);
        }
        dot(x, y, z, r * 0.7, WHITE, 0.95 * a);
    }

    // ---- faux : l'arc où le rayon va passer, avec des chevrons dans le sens de la coupe
    public void track(double x, double y, double z, double r, double from, double sweep, double k, int rgb, double age, double a) {
        int hot = mix(rgb, WHITE, 0.6);
        double way = sweep < 0 ? -1 : 1, seg = clamp(Math.ceil(Math.abs(sweep) * r / 1.3), 12, 130);
        for (int i = 0; i < seg; i++) {
            double t0 = i / seg, t1 = (i + 0.86) / seg, a0 = from + sweep * t0, a1 = from + sweep * t1;
            double wave = Math.max(0, 1 - Math.abs(frac(t0 * 3 - age * 0.05) - 0.5) * 5);
            band(x, y, z, r - 2, r + 2, a0, a1, 1.6, rgb, ((t0 <= k ? 0.42 : 0.12) + 0.2 * wave) * a);
            band(x, y, z, r - 2.25, r - 2, a0, a1, 1.6, hot, 0.9 * a);
            band(x, y, z, r + 2, r + 2.25, a0, a1, 1.6, hot, 0.9 * a);
        }
        double marks = Math.max(3, Math.floor(Math.abs(sweep) * r / 6));
        for (int i = 0; i < marks; i++) {
            double u = frac(i / marks + age * 0.012), f = from + sweep * u, g = f - way * 1.5 / r, fade = Math.min(1, 8 * u) * Math.min(1, 8 * (1 - u)) * a;
            double tx = x + Math.cos(f) * r, tz = z + Math.sin(f) * r, ty = near(tx, tz, y, 1.6) + 0.18;
            for (int s = -1; s <= 1; s += 2) {
                double qx = x + Math.cos(g) * (r + s * 1.6), qz = z + Math.sin(g) * (r + s * 1.6), qy = near(qx, qz, y, 1.6) + 0.18;
                if (Math.abs(qy - ty) < 2) line(tx, ty, tz, qx, qy, qz, 0.5, 0.18, hot, fade);
            }
        }
    }

    /** La coupe : le rayon part de la gueule (m), laisse une cicatrice qui rougeoie, et le sol éclate derrière lui après delay ticks. */
    public void scythe(double mx, double my, double mz, double x, double y, double z, double r, double from, double turn, double since, double total, double delay, int rgb, double age, double a) {
        int hot = mix(rgb, 0xFFF0C0, 0.7), cold = mix(rgb, INK, 0.65);
        double live = Math.min(since, total), length = Math.abs(turn) * live * r, seg = clamp(Math.ceil(length / 1.1), 1, 150);
        for (int i = 0; i < seg; i++) {
            double t0 = live * i / seg, t1 = live * (i + 1) / seg, old = since - t0, a0 = from + turn * t0, a1 = from + turn * t1;
            double heat = clamp(old / delay, 0, 1), cool = clamp((old - delay - 4) / 20, 0, 1), px = x + Math.cos(a0) * r, pz = z + Math.sin(a0) * r, py = near(px, pz, y, 1.6);
            band(x, y, z, r - 0.8, r + 0.8, a0, a1, 1.6, cold, 0.85 * (1 - cool) * a);
            band(x, y, z, r - 0.4, r + 0.4, a0, a1, 1.6, mix(rgb, hot, heat), (1 - cool) * a);
            if (old < delay) {
                if (hash(i * 3.3 + Math.floor(age / 2)) < 0.3) dot(px + (hash(i) - 0.5) * 2, py + 0.3 + heat * 0.8, pz + (hash(i + 9) - 0.5) * 2, 0.3, hot, a);
                continue;
            }
            double u = clamp((old - delay) / 13, 0, 1), up = 4 * u * (1 - u), out = (hash(i * 5.7) - 0.5) * 2.4;
            if (u >= 1) continue;
            double tall = up * (2.4 + 2.8 * hash(i * 2.1)), c = Math.cos(a0), s = Math.sin(a0);
            shard(px, py - 0.2, pz, px + c * out * (0.4 + u), py + tall, pz + s * out * (0.4 + u), 0.85, i % 3 == 0 ? hot : rgb, (1 - u * u) * a);
            if (i % 2 == 0) shard(px + c * 0.9, py - 0.2, pz + s * 0.9, px + c * (1.4 + u), py + tall * 0.6, pz + s * (1.4 + u), 0.55, cold, (1 - u * u) * a);
        }
        if (since >= total) return;
        double f = from + turn * since, tx = x + Math.cos(f) * r, tz = z + Math.sin(f) * r, ty = near(tx, tz, y, 1.6);
        beam(mx, my, mz, tx, ty + 0.2, tz, 1.5, rgb, age, a);
        for (int i = 0; i < 14; i++) { // gerbe soulevée par l'impact, rejetée derrière la coupe
            double h = hash(i * 7.7 + Math.floor(age) * 3.1), g = f - (turn < 0 ? -1 : 1) * (Math.PI / 2) + (h - 0.5) * 1.6, l = 1.5 + 3 * hash(i + Math.floor(age) * 5);
            shard(tx, ty, tz, tx + Math.cos(g) * l, ty + 0.8 + 3 * h, tz + Math.sin(g) * l, 0.4, i % 2 == 0 ? hot : rgb, 0.9 * a);
        }
    }

    // ---- tempête : un disque de nuées qui tourne au-dessus de la cour, déchiré d'éclairs
    public void storm(double x, double y, double z, double r, double k, int rgb, double age, double a) {
        int hot = mix(rgb, WHITE, 0.6), dark = 0x150A20, deep = 0x34184A;
        double grow = smooth(k), flash = hash(Math.floor(age / 3) * 1.7) > 0.8 ? 1 : 0;
        for (int i = 0; i < 420; i++) {
            double h = hash(i * 1.3), d = r * grow * (0.12 + 0.88 * Math.sqrt(h)), f = i * 2.39996 + age * (0.05 - 0.032 * h), arm = Math.sin(f * 3 - d * 0.18 + age * 0.03);
            double yy = y + (hash(i * 3.7) - 0.5) * 5 * (1 - 0.5 * h) + 3.5 * h * h, s = (2 + 2.6 * hash(i * 5.3)) * (0.75 + 0.35 * arm);
            dot(x + Math.cos(f) * d, yy, z + Math.sin(f) * d, s, arm > 0.9 ? mix(rgb, INK, 0.55) : arm > 0.2 ? deep : dark, (0.62 + 0.2 * arm) * grow * a);
        }
        for (int s = 0; s < 3; s++) {
            for (int i = 0; i < 26; i++) { // trois bras de lumière qui s'enroulent vers l'oeil
                double t0 = i / 26.0, t1 = (i + 1) / 26.0, d0 = r * grow * (0.1 + 0.85 * t0), d1 = r * grow * (0.1 + 0.85 * t1), f0 = Math.PI * 2 / 3 * s + age * 0.045 - t0 * 2.6, f1 = Math.PI * 2 / 3 * s + age * 0.045 - t1 * 2.6;
                line(x + Math.cos(f0) * d0, y - 1.6, z + Math.sin(f0) * d0, x + Math.cos(f1) * d1, y - 1.6, z + Math.sin(f1) * d1, 0.9 * (1 - t0) + 0.15, 0.9 * (1 - t1) + 0.1, i % 4 == 0 ? hot : rgb, (0.75 - 0.6 * t0) * grow * a);
            }
        }
        for (int i = 0; i < 5; i++) { // éclairs dans la nuée
            double e = Math.floor(age / 4 + i * 0.7), f = hash(e * 3.1 + i) * 6.283, d = r * grow * hash(e * 1.9 + i * 7), px = x + Math.cos(f) * d, py = y - 1, pz = z + Math.sin(f) * d;
            if (hash(e + i * 11) > 0.55) continue;
            for (int j = 0; j < 5; j++) {
                double qx = px + (hash(e * 5 + j * 3 + i) - 0.5) * 7, qy = y - 1 - 2.5 * hash(e * 7 + j + i), qz = pz + (hash(e * 11 + j * 2 + i) - 0.5) * 7;
                line(px, py, pz, qx, qy, qz, 0.35, 0.2, WHITE, 0.9 * a);
                line(px, py, pz, qx, qy, qz, 1.1, 0.7, rgb, 0.35 * a);
                px = qx;
                py = qy;
                pz = qz;
            }
        }
        for (int i = 0; i < 18; i++) { // l'oeil de la tempête
            double f = Math.PI / 9 * i - age * 0.09, g = f + 0.3, d = 3.4 * grow;
            line(x + Math.cos(f) * d, y - 2, z + Math.sin(f) * d, x + Math.cos(g) * d, y - 2, z + Math.sin(g) * d, 0.5, 0.5, flash > 0 || i % 3 == 0 ? WHITE : hot, 0.9 * grow * a);
            if (i % 3 == 0) shard(x + Math.cos(f) * d, y - 2, z + Math.sin(f) * d, x + Math.cos(f) * d * 0.5, y - 6 - 2 * hash(i), z + Math.sin(f) * d * 0.5, 0.6, rgb, 0.8 * grow * a);
        }
    }

    // ---- réseau du chaos : un mur de fils qui coupe l'arène, du sol jusqu'au-dessus des tours
    /** Bas de la toile à cette distance : le sol moyen sur trente blocs, sans les griffes, les tours ni les ruines ; aucune marche. */
    double bed(double x, double z, double ux, double uz, double court) {
        double sum = 0;
        for (int k = -5; k <= 5; k++) {
            double g = ground(x + ux * 3 * k, z + uz * 3 * k, court - 10);
            sum += g > court + 3 ? court : Math.max(court - 14, g);
        }
        return sum / 11;
    }

    /** top : sommet des tours ; height : de combien le mur les dépasse. Ses fils restent à hauteur fixe et traversent le décor : rien ne monte ni ne descend. */
    public void curtain(double xa, double za, double xb, double zb, double top, double height, double power, double grow, int rgb, double age, double a) {
        double dx = xb - xa, dz = zb - za, l = Math.max(0.01, Math.sqrt(dx * dx + dz * dz)), ux = dx / l, uz = dz / l, step = 4, n = Math.ceil(l / step);
        double court = top - 26, low = court - 15, high = top + height, rows = 7, tall = (high - court) / rows;
        boolean live = power > 0.6;
        int hot = mix(rgb, WHITE, 0.6), dark = mix(rgb, INK, 0.45);
        double flash = live ? Math.exp(-age * 0.12) : 0, front = grow * (l + 24);
        for (int i = 0; i < n; i++) {
            double d0 = i * step, d1 = Math.min(l, d0 + step);
            if (d0 > front) break;
            double x0 = xa + ux * d0, z0 = za + uz * d0, x1 = xa + ux * d1, z1 = za + uz * d1;
            double r0 = grow < 1 ? smooth((front - d0) / 24) : 1, r1 = grow < 1 ? smooth((front - d1) / 24) : 1; // le mur se lève derrière le premier fil
            double e0 = Math.sin(Math.PI * d0 / l), e1 = Math.sin(Math.PI * d1 / l);
            for (int b = -1; b < rows; b++) {
                double h0 = b < 0 ? low : court + tall * b, h1 = court + tall * (b + 1), y00 = low + (h0 - low) * r0, y01 = low + (h1 - low) * r0, y10 = low + (h0 - low) * r1, y11 = low + (h1 - low) * r1;
                // Toute la toile ondule d'un bloc, comme un drap tendu.
                double o00 = 0.7 * e0 * Math.sin(age * 0.07 + d0 * 0.09 + h0 * 0.13), o01 = 0.7 * e0 * Math.sin(age * 0.07 + d0 * 0.09 + h1 * 0.13), o10 = 0.7 * e1 * Math.sin(age * 0.07 + d1 * 0.09 + h0 * 0.13), o11 = 0.7 * e1 * Math.sin(age * 0.07 + d1 * 0.09 + h1 * 0.13);
                double ax = x0 - uz * o00, az = z0 + ux * o00, bx = x0 - uz * o01, bz = z0 + ux * o01, ex = x1 - uz * o10, ez = z1 + ux * o10, fx = x1 - uz * o11, fz = z1 + ux * o11;
                double up = Math.max(0, b) / rows, pulse = 0.5 + 0.5 * Math.sin(age * 0.16 - d0 * 0.11 + b * 0.9);
                double veil = live ? (0.3 - 0.17 * up + 0.07 * pulse + 0.25 * flash) : 0.09;
                quad(ax, y00, az, ex, y10, ez, fx, y11, fz, bx, y01, bz, b % 2 == 0 ? rgb : dark, veil * a);
                if (b < 0) continue;
                double w = live ? 0.26 : 0.14, run = frac(d0 / 48 - age * 0.022 + b * 0.31);
                line(ax, y00, az, ex, y10, ez, w, w, run < 0.1 ? WHITE : b % 2 == 0 ? hot : rgb, (live ? 0.9 : 0.55) * a);
                boolean rise = (i + b) % 2 == 0; // les fils se croisent en losanges
                if (rise) line(ax, y00, az, fx, y11, fz, w * 0.6, w * 0.6, hot, (live ? 0.75 : 0.4) * a);
                else line(bx, y01, bz, ex, y10, ez, w * 0.6, w * 0.6, hot, (live ? 0.75 : 0.4) * a);
            }
            double y0 = low + (high - low) * r0, y1 = low + (high - low) * r1, s0 = 0.7 * e0 * Math.sin(age * 0.07 + d0 * 0.09 + high * 0.13), s1 = 0.7 * e1 * Math.sin(age * 0.07 + d1 * 0.09 + high * 0.13);
            line(x0 - uz * s0, y0, z0 + ux * s0, x1 - uz * s1, y1, z1 + ux * s1, live ? 0.7 : 0.3, live ? 0.7 : 0.3, hot, a);
            // Un mât de cristal tous les seize blocs ; sa pointe dépasse.
            if (i % 4 == 0 && i > 0) {
                shard(x0, low, z0, x0, y0 + 5 * r0, z0, live ? 1.1 : 0.6, live ? rgb : dark, (live ? 1 : 0.8) * a);
                for (int k = -1; k <= 1; k += 2) shard(x0, y0 - 5, z0, x0 + ux * 2.6 * k, y0 + 1.6 * r0, z0 + uz * 2.6 * k, live ? 0.55 : 0.3, rgb, 0.9 * r0 * a);
            }
            // Là où il touche le sol : une lame de lumière qui suit la pente en douceur.
            double g0 = bed(x0, z0, ux, uz, court) + 0.35, g1 = bed(x1, z1, ux, uz, court) + 0.35;
            line(x0, g0, z0, x1, g1, z1, live ? 1.5 : 0.7, live ? 1.5 : 0.7, live ? rgb : dark, 0.6 * r0 * a);
            line(x0, g0, z0, x1, g1, z1, 0.4, 0.4, hot, r0 * a);
            if (live && hash(i + Math.floor(age / 4) * 7) > 0.82) { // un éclair court dans la toile
                double px = x0, py = g0, pz = z0;
                for (int b = 1; b <= 6; b++) {
                    double u = hash(i * 9 + b + Math.floor(age / 4) * 5) * 2 - 0.5, qx = x0 + (x1 - x0) * u, qy = g0 + tall * 0.55 * b, qz = z0 + (z1 - z0) * u;
                    line(px, py, pz, qx, qy, qz, 0.2, 0.2, WHITE, 0.95 * a);
                    px = qx;
                    py = qy;
                    pz = qz;
                }
            }
        }
        if (!live && grow < 1 && front < l) burst(xa + ux * front, court + 6, za + uz * front, 3, 9, rgb, age, a); // la navette qui tisse
    }

    // ---- le ciel se brise : une voûte de verre au-dessus de l'arène, que les cristaux fêlent, qu'on cogne de l'autre côté, et qui se répare
    /** Moments clés (ticks) : les trois coups, le premier trou, la rupture, puis la réparation. */
    public static final double KNOCK1 = 216, KNOCK2 = 240, KNOCK3 = 260, PEEP = 274, SHATTER = 470, MEND = 538;
    static final int SECTORS = 16, RINGS = 7;

    /** Tick où le rayon du cristal k (0 à 13) touche le ciel : les premiers prennent leur temps, les derniers se bousculent. */
    public static double skyHit(double k) {
        return 26 + 160 * (1 - Math.pow(1 - k / 13, 1.4));
    }

    /** Point touché, autour du centre : une spirale qui se resserre. */
    public static double skyHitR(double k) {
        return 3 + 33 * Math.pow(1 - k / 14, 0.8);
    }

    static double skyR(int i, int j) {
        if (i <= 0) return 0;
        if (i == 2) return 8.7 + (hash(i * 11.1 + (j % SECTORS) * 5.7) - 0.5) * 1.5; // le bord du trou : presque rond, à portée de griffes
        return 4.2 * i + 0.42 * i * i + (hash(i * 11.1 + (j % SECTORS) * 5.7) - 0.5) * (2 + 0.4 * i);
    }

    static double skyA(int i, int j) {
        double turn = Math.floor(j / 16.0 + 0.0001);
        return ((j % SECTORS) + (hash(i * 7.3 + (j % SECTORS) * 3.1) - 0.5) * 0.6 + (i % 2) * 0.5 + 16 * turn) / SECTORS * Math.PI * 2;
    }

    /** De combien la voûte descend loin du centre, et se bombe quand on cogne derrière. */
    static double skyY(double r, double age) {
        double push = 0;
        for (int n = 0; n < 3; n++) {
            double k = age - (n == 0 ? KNOCK1 : n == 1 ? KNOCK2 : KNOCK3);
            if (k > 0) push += (0.35 + 0.25 * n) * smooth(k / 2) + (1.3 + 0.8 * n) * Math.exp(-k * 0.2) * Math.cos(k * 0.9) * smooth(k / 2);
        }
        return -r * r / 220 - push * (1 - smooth((age - MEND) / 30)) * Math.exp(-r * r / 260);
    }

    /** Tick où cette plaque se détache ; très grand si elle tient bon. */
    static double skyBreak(int i, int j) {
        double h = hash(i * 17.3 + (j % SECTORS) * 9.1);
        if (i == 0) return PEEP + h * 5;
        if (i == 1) return PEEP + 3 + h * 7;
        if (i == 2) return SHATTER + h * 3;
        if (i == 3 && h < 0.55) return SHATTER + 2 + h * 8;
        return 99999;
    }

    /** Tick où cette plaque est revenue à sa place. */
    static double skyBack(int i, int j) {
        return MEND + 12 + (3 - i) * 9 + hash(i * 3.7 + (j % SECTORS) * 2.3) * 9;
    }

    static boolean skyOpen(int i, int j, double age) {
        return age >= skyBreak(i, j) && age < skyBack(i, j);
    }

    /** Tick où la fêlure arrive à cet endroit. */
    static double skyCrack(double px, double pz) {
        double best = 178 + Math.sqrt(px * px + pz * pz) * 0.7;
        for (int k = 0; k < 14; k++) {
            double r = skyHitR(k), f = k * 2.39996, d = Math.sqrt((px - Math.cos(f) * r) * (px - Math.cos(f) * r) + (pz - Math.sin(f) * r) * (pz - Math.sin(f) * r));
            if (d < 13) best = Math.min(best, skyHit(k) + d * 1.5);
        }
        return best;
    }

    /** Une fêlure entre deux coins de plaques : elle avance, brille, et tremble de lumière. */
    void skyEdge(double x, double y, double z, double r0, double a0, double r1, double a1, double age, double seed, boolean torn, int rgb, double a) {
        double x0 = Math.cos(a0) * r0, z0 = Math.sin(a0) * r0, x1 = Math.cos(a1) * r1, z1 = Math.sin(a1) * r1, mx = (x0 + x1) / 2, mz = (z0 + z1) / 2, far = Math.sqrt(mx * mx + mz * mz);
        double since = age - skyCrack(mx, mz), heal = age - (MEND + 6 + Math.max(0, 50 - far) * 0.95);
        if (since < 0 || heal > 8) return;
        double grow = clamp(since / 7, 0, 1), press = smooth((age - 178) / 84), fresh = Math.exp(-since * 0.06), flick = 0.75 + 0.25 * Math.sin(age * 0.5 + seed * 9), knock = Math.max(Math.exp(-Math.abs(age - KNOCK1 - 1) * 0.25), Math.max(Math.exp(-Math.abs(age - KNOCK2 - 1) * 0.25), Math.exp(-Math.abs(age - KNOCK3 - 1) * 0.25)));
        double fade = heal > 0 ? 1 - heal / 8 : 1, weld = heal > -10 ? smooth((heal + 10) / 8) : 0, w = (0.12 + 0.12 * press + 0.3 * fresh + 0.3 * knock + (torn ? 0.22 : 0)) * (1 + weld);
        int hot = mix(rgb, WHITE, 0.55 + 0.45 * Math.max(fresh, Math.max(knock, weld)));
        double px = x0, pz = z0;
        for (int s = 1; s <= 4; s++) {
            double k = Math.min(grow, s / 4.0), off = s < 4 ? (hash(seed * 5.3 + s) - 0.5) * 1.1 : 0, nx = x0 + (x1 - x0) * k - (z1 - z0) * 0.12 * off, nz = z0 + (z1 - z0) * k + (x1 - x0) * 0.12 * off;
            double py = y + skyY(Math.sqrt(px * px + pz * pz), age), ny = y + skyY(Math.sqrt(nx * nx + nz * nz), age);
            line(x + px, py + 0.05, z + pz, x + nx, ny + 0.05, z + nz, w * 3.6, w * 3.6, rgb, 0.28 * flick * fade * a);
            line(x + px, py, z + pz, x + nx, ny, z + nz, w, w, hot, fade * a);
            // La lumière de l'autre monde coule par les fentes.
            double pour = (0.03 + 0.05 * press + 0.2 * knock) * fade * smooth((age - 146) / 60);
            if (pour > 0.02 && far < 30 && hash(seed * 3.1 + s) > 0.55) {
                double long0 = 9 + 16 * hash(seed + s * 2.7) + 18 * knock, sx = nx - px, sz = nz - pz;
                quad(x + px, py, z + pz, x + nx, ny, z + nz, x + nx + sx * 0.12, ny - long0 * 0.4, z + nz + sz * 0.12, x + px - sx * 0.12, py - long0 * 0.4, z + pz - sz * 0.12, hot, pour * a);
                quad(x + px - sx * 0.12, py - long0 * 0.4, z + pz - sz * 0.12, x + nx + sx * 0.12, ny - long0 * 0.4, z + nz + sz * 0.12, x + nx + sx * 0.3, ny - long0, z + nz + sz * 0.3, x + px - sx * 0.3, py - long0, z + pz - sz * 0.3, rgb, pour * 0.45 * a);
            }
            px = nx;
            pz = nz;
            if (k >= grow) break;
        }
    }

    /** Un morceau de verre qui tombe en tournant, reste au sol, puis remonte à sa place. Les quatre coins sont donnés dans la voûte. */
    void skyShard(double x, double y, double z, double floor, double x0, double z0, double x1, double z1, double x2, double z2, double x3, double z3, double from, double back, double seed, double age, int rgb, double a) {
        double mx = (x0 + x1 + x2 + x3) / 4, mz = (z0 + z1 + z2 + z3) / 4, r = Math.sqrt(mx * mx + mz * mz), top = y + skyY(r, from), t = age - from, out = 0.1 + 0.42 * hash(seed * 1.9), fall = 0.25 + 0.75 * hash(seed * 2.3);
        double drop = fall * t + 0.026 * t * t, low = floor + 0.25 + 0.5 * hash(seed), hit = top - low, land = (-fall + Math.sqrt(fall * fall + 4 * 0.026 * hit)) / 0.052;
        double fly = Math.min(t, land), dx = (r < 0.01 ? 1 : mx / r) * out * fly, dz = (r < 0.01 ? 0 : mz / r) * out * fly, py = Math.max(low, top - drop);
        double spin = (hash(seed * 4.1) - 0.5) * 0.5 * fly, tilt = (hash(seed * 6.7) - 0.5) * 0.55 * fly, size = 1;
        double rise = smooth((age - back + 34) / 34); // le retour : tout se rejoue à l'envers, en accélérant
        if (rise > 0) {
            dx *= 1 - rise;
            dz *= 1 - rise;
            py = py + (y + skyY(r, age) - py) * rise;
            spin *= 1 - rise;
            tilt *= 1 - rise;
        } else if (t > land) size = 1 - 0.35 * smooth((t - land) / 4);
        double c = Math.cos(spin), s = Math.sin(spin), d = Math.cos(tilt), e = Math.sin(tilt), face = Math.abs(Math.sin(spin * 1.7 + tilt * 2.3 + seed)), glint = Math.pow(face, 9);
        double ox = x + mx + dx, oz = z + mz + dz;
        double ax = (x0 - mx) * size, az = (z0 - mz) * size, bx = (x1 - mx) * size, bz = (z1 - mz) * size, ex = (x2 - mx) * size, ez = (z2 - mz) * size, fx = (x3 - mx) * size, fz = (z3 - mz) * size;
        double axx = c * ax - s * az * d, ayy = az * e, azz = s * ax + c * az * d, bxx = c * bx - s * bz * d, byy = bz * e, bzz = s * bx + c * bz * d, exx = c * ex - s * ez * d, eyy = ez * e, ezz = s * ex + c * ez * d, fxx = c * fx - s * fz * d, fyy = fz * e, fzz = s * fx + c * fz * d;
        int glass = mix(rgb, WHITE, 0.35 + 0.65 * glint), rim = mix(rgb, WHITE, 0.75);
        quad(ox + axx, py + ayy, oz + azz, ox + bxx, py + byy, oz + bzz, ox + exx, py + eyy, oz + ezz, ox + fxx, py + fyy, oz + fzz, glass, (0.3 + 0.65 * glint) * a);
        line(ox + axx, py + ayy, oz + azz, ox + bxx, py + byy, oz + bzz, 0.12, 0.12, rim, 0.85 * a);
        line(ox + exx, py + eyy, oz + ezz, ox + fxx, py + fyy, oz + fzz, 0.12, 0.12, rim, 0.85 * a);
        double thud = t - land;
        if (thud >= 0 && thud < 7 && rise <= 0) burst(ox, low, oz, 1.6, 6, rim, age, (1 - thud / 7) * a);
        if (rise <= 0 && t < land && hash(seed * 8.8) > 0.6) line(ox, py, oz, ox - dx / Math.max(1, fly) * 5, py + (fall + 0.052 * t) * 4, oz - dz / Math.max(1, fly) * 5, 0.22, 0, rim, 0.45 * a); // sa traînée
    }

    /** Distance du centre au bord du trou dans cette direction (radians), tant qu'il n'a pas éclaté : là où des griffes peuvent s'accrocher. */
    public static double skyRim(double angle) {
        double full = Math.PI * 2, turn = angle - Math.floor(angle / full) * full;
        for (int j = -1; j < SECTORS + 1; j++) {
            double a0 = skyA(2, j + SECTORS) - full, a1 = skyA(2, j + 1 + SECTORS) - full;
            if (turn < a0 || turn > a1) continue;
            double r0 = skyR(2, j + SECTORS), r1 = skyR(2, j + 1 + SECTORS);
            return r0 * r1 * Math.sin(a1 - a0) / (r0 * Math.sin(turn - a0) + r1 * Math.sin(a1 - turn));
        }
        return 9;
    }

    /** Éclat du gouffre : il s'assombrit quand le Gardien recule, puis s'embrase quand il revient. */
    static double skyFire(double age) {
        double dark = smooth((age - 424) / 12) * (1 - smooth((age - 454) / 12)), back = smooth((age - 454) / 15) * (1 - smooth((age - SHATTER - 10) / 30));
        return 1 - 0.72 * dark + 0.9 * back;
    }

    /**
     * L'autre côté du ciel : un gouffre qui s'enfonce en tournant derrière le trou. Tout ce qui dépasse du trou est caché par skyMask.
     *
     * @param lx, lz de combien le gouffre penche par bloc de profondeur
     */
    public void skyVoid(double x, double y, double z, double lx, double lz, int rgb, int beyond, double age, double a) {
        double show = smooth((age - PEEP) / 6) * a, fire = skyFire(age), flow = age * 0.03 + 0.9 * smooth((age - 452) / 18) * 6;
        for (int k = 13; k >= 0; k--) for (int i = 0; i < 24; i++) {
            double h0 = 0.4 + 70 * Math.pow(k / 14.0, 1.5), h1 = 0.4 + 70 * Math.pow((k + 1) / 14.0, 1.5), r0 = voidR(h0), r1 = voidR(h1), t0 = Math.PI * 2 * i / 24, t1 = Math.PI * 2 * (i + 1) / 24, w0 = h0 * 0.045 + age * 0.006, w1 = h1 * 0.045 + age * 0.006, deep = k / 13.0;
            double swirl = 0.5 + 0.5 * Math.sin(i * Math.PI * 2 / 24 * 4 + k * 0.85 - age * 0.09), pale = Math.pow(0.5 + 0.5 * Math.sin(i * Math.PI * 2 / 24 * 3 - k * 0.6 + age * 0.05), 4);
            int shade = mix(mix(0x14031E, beyond, clamp((0.1 + 0.5 * swirl * (1 - 0.5 * deep)) * fire, 0, 1)), rgb, clamp(0.45 * pale * fire, 0, 1));
            quad(x + lx * h0 + Math.cos(t0 + w0) * r0, y + h0, z + lz * h0 + Math.sin(t0 + w0) * r0, x + lx * h1 + Math.cos(t0 + w1) * r1, y + h1, z + lz * h1 + Math.sin(t0 + w1) * r1, x + lx * h1 + Math.cos(t1 + w1) * r1, y + h1, z + lz * h1 + Math.sin(t1 + w1) * r1, x + lx * h0 + Math.cos(t1 + w0) * r0, y + h0, z + lz * h0 + Math.sin(t1 + w0) * r0, shade, show);
        }
        double end = 70.4, er = voidR(end) * 1.2, ex = x + lx * end, ez = z + lz * end; // tout au fond : un trou noir cerclé de feu
        for (int q = 0; q < 5; q++) for (int i = 0; i < 20; i++) {
            double t0 = Math.PI * 2 * i / 20, t1 = Math.PI * 2 * (i + 1) / 20, r0 = er * q / 5, r1 = er * (q + 1) / 5, lit = q == 2 ? 0.55 : q == 3 ? 1 : q == 4 ? 0.5 : 0, wave = 0.7 + 0.3 * Math.sin(i * Math.PI * 2 / 20 * 3 - age * 0.3 + q);
            quad(ex + Math.cos(t0) * r0, y + end, ez + Math.sin(t0) * r0, ex + Math.cos(t0) * r1, y + end, ez + Math.sin(t0) * r1, ex + Math.cos(t1) * r1, y + end, ez + Math.sin(t1) * r1, ex + Math.cos(t1) * r0, y + end, ez + Math.sin(t1) * r0, mix(mix(0x08000F, beyond, clamp(lit * wave * (0.35 + 0.65 * fire), 0, 1)), WHITE, clamp(0.75 * (fire - 1) + (q == 3 ? 0.12 * fire : 0), 0, 0.6)), show);
        }
        double glare = smooth((age - 438) / 3) * (1 - smooth((age - 458) / 4)); // dans le noir, deux yeux s'allument
        if (glare > 0.01) for (int side = -1; side <= 1; side += 2) {
            double h = 60 - 22 * smooth((age - 444) / 16), gx = x + lx * h, gz = z + lz * h, l = Math.max(0.01, Math.sqrt(lx * lx + lz * lz)), ux = lz / l, uz = -lx / l, blink = glare * (1 - Math.exp(-(age - 446) * (age - 446) * 0.8));
            double ax = gx + ux * side * 1.2, az = gz + uz * side * 1.2, bx = gx + ux * side * 5.2, bz = gz + uz * side * 5.2, mx = (ax + bx) / 2, mz = (az + bz) / 2, tall = 1.25 * blink;
            quad(ax + (ax - mx) * 0.35, y + h - 0.7, az + (az - mz) * 0.35, mx, y + h + 0.5 + tall * 1.9, mz, bx + (bx - mx) * 0.35, y + h + 2, bz + (bz - mz) * 0.35, mx, y + h + 0.5 - tall * 1.9, mz, beyond, 0.4 * show * blink);
            quad(ax, y + h - 0.3, az, mx, y + h + 0.5 + tall, mz, bx, y + h + 1.5, bz, mx, y + h + 0.5 - tall, mz, 0xFF3A6A, show);
            quad(ax + (mx - ax) * 0.3, y + h - 0.05, az + (mz - az) * 0.3, mx, y + h + 0.5 + tall * 0.55, mz, bx + (mx - bx) * 0.3, y + h + 1.2, bz + (mz - bz) * 0.3, mx, y + h + 0.5 - tall * 0.55, mz, 0xFFF0D0, show);
        }
        for (int m = 0; m < 5; m++) for (int s = 0; s < 22; s++) { // les bras de lumière, en vrille le long des parois
            double k0 = s / 22.0, k1 = (s + 1) / 22.0, h0 = 0.5 + 66 * Math.pow(k0, 1.4), h1 = 0.5 + 66 * Math.pow(k1, 1.4), t0 = m * Math.PI * 2 / 5 + k0 * 5.2 - age * 0.045, t1 = m * Math.PI * 2 / 5 + k1 * 5.2 - age * 0.045, r0 = voidR(h0) * 0.95, r1 = voidR(h1) * 0.95, w = 0.1 + 0.06 * (m % 3);
            quad(x + lx * h0 + Math.cos(t0) * r0, y + h0, z + lz * h0 + Math.sin(t0) * r0, x + lx * h1 + Math.cos(t1) * r1, y + h1, z + lz * h1 + Math.sin(t1) * r1, x + lx * h1 + Math.cos(t1 + w) * r1, y + h1, z + lz * h1 + Math.sin(t1 + w) * r1, x + lx * h0 + Math.cos(t0 + w) * r0, y + h0, z + lz * h0 + Math.sin(t0 + w) * r0, m % 2 == 0 ? mix(beyond, WHITE, 0.25) : mix(rgb, WHITE, 0.2), clamp((0.3 + 0.3 * (1 - k0)) * fire, 0, 0.9) * show);
        }
        for (int m = 0; m < 70; m++) { // des étoiles arrachées qui filent vers le trou
            double k = 1 - frac(flow * (0.25 + 0.25 * hash(m * 1.7)) + hash(m * 4.3)), h = 1 + 62 * k * k, q = voidR(h) * (0.35 + 0.55 * hash(m * 2.9)), t = m * 2.39996 - age * 0.02;
            dot(x + lx * h + Math.cos(t) * q, y + h, z + lz * h + Math.sin(t) * q, 0.14 + 0.3 * hash(m * 5.3), m % 4 == 0 ? 0xFFC7E0 : WHITE, clamp(0.35 + 0.6 * fire, 0, 1) * Math.min(1, 6 * (1 - k)) * show);
        }
        if (hash(Math.floor(age / 5) * 3.3) > 0.45 - 0.35 * smooth((age - 452) / 10) && fire > 0.6) { // un éclair court dans le gouffre
            double t = hash(Math.floor(age / 5) * 7.1) * Math.PI * 2, px = 0, py = 0, pz = 0;
            for (int s = 0; s <= 7; s++) {
                double h = 6 + s * 6, r = voidR(h) * 0.85, g = t + s * 0.35 + 0.5 * hash(s * 3.1 + Math.floor(age / 5)), nx = x + lx * h + Math.cos(g) * r, ny = y + h, nz = z + lz * h + Math.sin(g) * r;
                if (s > 0) line(px, py, pz, nx, ny, nz, 0.7, 0.5, 0xFFD0F0, 0.9 * show);
                px = nx;
                py = ny;
                pz = nz;
            }
        }
    }

    /** Rayon du gouffre à cette profondeur : large derrière le ciel, étroit tout au fond. */
    static double voidR(double h) {
        return 21 + 5 * smooth(h / 10) - 19 * smooth(h / 74);
    }

    /** Le ciel encore entier, vu du dessous : rien de ce qui est derrière ne doit se voir. Ces faces n'écrivent que la profondeur. */
    public void skyMask(double x, double y, double z, double age) {
        double up = 0.22;
        for (int j = 0; j < SECTORS; j++) {
            for (int i = 0; i < RINGS; i++) {
                if (skyOpen(i, j, age)) continue;
                double r0 = skyR(i, j), r1 = skyR(i + 1, j), r2 = skyR(i + 1, j + 1), r3 = skyR(i, j + 1), a0 = skyA(i, j), a1 = skyA(i + 1, j), a2 = skyA(i + 1, j + 1), a3 = skyA(i, j + 1);
                quad(x + Math.cos(a0) * r0, y + up + skyY(r0, age), z + Math.sin(a0) * r0, x + Math.cos(a1) * r1, y + up + skyY(r1, age), z + Math.sin(a1) * r1, x + Math.cos(a2) * r2, y + up + skyY(r2, age), z + Math.sin(a2) * r2, x + Math.cos(a3) * r3, y + up + skyY(r3, age), z + Math.sin(a3) * r3, WHITE, 1);
            }
            double r0 = skyR(RINGS, j), r1 = skyR(RINGS, j + 1), a0 = skyA(RINGS, j), a1 = skyA(RINGS, j + 1), h0 = y + up + skyY(r0, age), h1 = y + up + skyY(r1, age);
            quad(x + Math.cos(a0) * r0, h0, z + Math.sin(a0) * r0, x + Math.cos(a0) * 420, h0, z + Math.sin(a0) * 420, x + Math.cos(a1) * 420, h1, z + Math.sin(a1) * 420, x + Math.cos(a1) * r1, h1, z + Math.sin(a1) * r1, WHITE, 1);
        }
    }

    /**
     * Toute la scène du ciel, selon son seul âge.
     *
     * @param y sommet de la voûte ; floor : sol de la cour ; lx, lz : de combien le gouffre penche
     */
    public void sky(double x, double y, double z, double floor, double lx, double lz, int rgb, int beyond, double age, double a) {
        if (age > PEEP && age < MEND + 50 && cy < y) skyVoid(x, y, z, lx, lz, rgb, beyond, age, a);
        double press = smooth((age - 178) / 84);
        for (int i = 0; i < RINGS; i++) {
            for (int j = 0; j < SECTORS; j++) {
                double r0 = skyR(i, j), r1 = skyR(i + 1, j), r2 = skyR(i + 1, j + 1), r3 = skyR(i, j + 1), a0 = skyA(i, j), a1 = skyA(i + 1, j), a2 = skyA(i + 1, j + 1), a3 = skyA(i, j + 1), seed = i * 16 + j + 1;
                double from = skyBreak(i, j), back = skyBack(i, j);
                if (skyOpen(i, j, age)) {
                    double x0 = Math.cos(a0) * r0, z0 = Math.sin(a0) * r0, x1 = Math.cos(a1) * r1, z1 = Math.sin(a1) * r1, x2 = Math.cos(a2) * r2, z2 = Math.sin(a2) * r2, x3 = Math.cos(a3) * r3, z3 = Math.sin(a3) * r3;
                    double mx = (x0 + x1 + x2 + x3) / 4 + (hash(seed) - 0.5), mz = (z0 + z1 + z2 + z3) / 4 + (hash(seed + 50) - 0.5);
                    skyShard(x, y, z, floor, x0, z0, (x0 + x1) / 2, (z0 + z1) / 2, mx, mz, (x0 + x3) / 2, (z0 + z3) / 2, from, back, seed * 4 + 1, age, rgb, a);
                    skyShard(x, y, z, floor, (x0 + x1) / 2, (z0 + z1) / 2, x1, z1, (x1 + x2) / 2, (z1 + z2) / 2, mx, mz, from, back, seed * 4 + 2, age, rgb, a);
                    skyShard(x, y, z, floor, mx, mz, (x1 + x2) / 2, (z1 + z2) / 2, x2, z2, (x2 + x3) / 2, (z2 + z3) / 2, from, back, seed * 4 + 3, age, rgb, a);
                    skyShard(x, y, z, floor, (x0 + x3) / 2, (z0 + z3) / 2, mx, mz, (x2 + x3) / 2, (z2 + z3) / 2, x3, z3, from, back, seed * 4 + 4, age, rgb, a);
                } else {
                    // Le verre, presque invisible, prend la lumière à mesure qu'il se fend.
                    double m = (r1 + r2) / 2, since = age - skyCrack(Math.cos(a1) * m, Math.sin(a1) * m), left = 1 - smooth((age - MEND - 10 - (50 - Math.min(50, m)) * 0.9) / 12), sheen = Math.pow(Math.abs(Math.sin(age * 0.035 + seed * 1.7)), 12);
                    double g = since < 0 ? 0 : (0.03 + 0.03 * press + 0.3 * Math.exp(-since * 0.12) + 0.14 * sheen + (age >= back ? 0.6 * Math.exp(-(age - back) * 0.2) : 0)) * left;
                    if (g > 0.01) quad(x + Math.cos(a0) * r0, y + skyY(r0, age), z + Math.sin(a0) * r0, x + Math.cos(a1) * r1, y + skyY(r1, age), z + Math.sin(a1) * r1, x + Math.cos(a2) * r2, y + skyY(r2, age), z + Math.sin(a2) * r2, x + Math.cos(a3) * r3, y + skyY(r3, age), z + Math.sin(a3) * r3, mix(rgb, WHITE, 0.4), g * a);
                }
            }
        }
        for (int i = 1; i <= RINGS; i++) {
            for (int j = 0; j < SECTORS; j++) {
                boolean mine = skyOpen(i - 1, j, age), before = skyOpen(i - 1, (j + 15) % 16, age), over = i < RINGS && skyOpen(i, j, age);
                if (!mine || !before) skyEdge(x, y, z, skyR(i - 1, j), skyA(i - 1, j), skyR(i, j), skyA(i, j), age, i * 40 + j, mine || before, rgb, a);
                if (i < RINGS && (!mine || !over)) skyEdge(x, y, z, skyR(i, j), skyA(i, j), skyR(i, j + 1), skyA(i, j + 1), age, i * 40 + j + 500, mine || over, rgb, a);
            }
        }
        // Chaque impact : une étoile de fines rayures autour du point touché.
        for (int k = 0; k < 14; k++) {
            double t = age - skyHit(k), r = skyHitR(k), f = k * 2.39996, hx = Math.cos(f) * r, hz = Math.sin(f) * r, hy = y + skyY(r, age), end = 1 - smooth((age - SHATTER + 10) / 14);
            if (t < 0 || end <= 0) continue;
            for (int m = 0; m < 9; m++) {
                double g = m * 0.698 + hash(k * 9 + m) * 0.6, lng = (3 + 6 * hash(k * 5 + m * 3)) * smooth(t / 9), px = 0, pz = 0;
                for (int s = 1; s <= 3; s++) {
                    double q = g + (hash(k * 31 + m * 7 + s) - 0.5) * 0.7, nx = px + Math.cos(q) * lng / 3, nz = pz + Math.sin(q) * lng / 3;
                    line(x + hx + px, hy, z + hz + pz, x + hx + nx, hy, z + hz + nz, 0.16 / s + 0.3 * Math.exp(-t * 0.15), 0.1 / s, mix(rgb, WHITE, 0.6), (0.45 + 0.5 * Math.exp(-t * 0.08)) * end * a);
                    px = nx;
                    pz = nz;
                }
            }
            if (t < 16) for (int m = 0; m < 14; m++) { // la poussière de verre qui saute à l'impact
                double g = m * 2.4 + k, v = 0.12 + 0.25 * hash(k * 3 + m);
                dot(x + hx + Math.cos(g) * v * t, hy - 0.1 * t - 0.035 * t * t, z + hz + Math.sin(g) * v * t, 0.35 * (1 - t / 18), m % 2 == 0 ? WHITE : rgb, (1 - t / 16) * a);
            }
        }
        // Les coups : poussière qui tombe de toute la voûte, onde qui court dans le verre.
        for (int n = 0; n < 4; n++) {
            double t = age - (n == 0 ? KNOCK1 : n == 1 ? KNOCK2 : n == 2 ? KNOCK3 : SHATTER);
            if (t < 0 || t > 46) continue;
            for (int m = 0; m < 40 + 20 * n; m++) {
                double r = 26 * Math.sqrt(hash(m * 1.3 + n * 7)), f = m * 2.39996 + n, v = 0.05 + 0.2 * hash(m * 3.7 + n), py = y + skyY(r, age) - v * t - 0.018 * t * t;
                if (py > floor) dot(x + Math.cos(f) * r, py, z + Math.sin(f) * r, 0.2 + 0.25 * hash(m + n * 3), m % 3 == 0 ? WHITE : rgb, (1 - t / 46) * 0.9 * a);
            }
            if (t < 20) for (int m = 0; m < 40; m++) {
                double f = Math.PI * 2 * m / 40, g = Math.PI * 2 * (m + 1) / 40, r = 3 + t * 2.3;
                line(x + Math.cos(f) * r, y + skyY(r, age) - 0.1, z + Math.sin(f) * r, x + Math.cos(g) * r, y + skyY(r, age) - 0.1, z + Math.sin(g) * r, 0.5 * (1 - t / 20) + 0.05, 0.5 * (1 - t / 20) + 0.05, WHITE, (1 - t / 20) * 0.8 * a);
            }
        }
        // La lumière qui jaillit du trou.
        double hole = age < SHATTER ? smooth((age - PEEP) / 8) * 0.4 : 1, dim = hole * (1 - smooth((age - MEND) / 26)), blast = age < SHATTER ? 0 : Math.exp(-(age - SHATTER) * 0.06), wide = age < SHATTER ? 5 : 15;
        if (dim > 0.02) for (int m = 0; m < 18; m++) {
            double f = m * 2.39996 + Math.sin(age * 0.013 + m) * 0.3, r = wide * (0.25 + 0.7 * hash(m * 5.1)), g = f + 0.16 + 0.1 * hash(m), lng = (26 + 34 * hash(m * 2.9)) * (0.6 + 0.6 * blast + 0.2 * Math.sin(age * 0.09 + m * 2)), lean = 1.35 + 0.5 * hash(m * 7.7), glow = (0.07 + 0.16 * blast) * dim * a;
            quad(x + Math.cos(f) * r, y, z + Math.sin(f) * r, x + Math.cos(g) * r, y, z + Math.sin(g) * r, x + Math.cos(g) * r * lean, y - lng * 0.5, z + Math.sin(g) * r * lean, x + Math.cos(f) * r * lean, y - lng * 0.5, z + Math.sin(f) * r * lean, mix(beyond, WHITE, 0.6), glow);
            quad(x + Math.cos(f) * r * lean, y - lng * 0.5, z + Math.sin(f) * r * lean, x + Math.cos(g) * r * lean, y - lng * 0.5, z + Math.sin(g) * r * lean, x + Math.cos(g) * r * lean * 1.4, y - lng, z + Math.sin(g) * r * lean * 1.4, x + Math.cos(f) * r * lean * 1.4, y - lng, z + Math.sin(f) * r * lean * 1.4, beyond, glow * 0.45);
        }
    }

    /**
     * L'oeil géant qui regarde par un trou, tourné vers le bas.
     *
     * @param open paupières, de 0 à 1 ; lx, lz : vers où il regarde (de -1 à 1) ; slit : pupille, de 0 (fente) à 1 (ronde)
     */
    public void gaze(double x, double y, double z, double r, double open, double lx, double lz, double slit, int iris, double age, double a) {
        if (open <= 0.01) return;
        double ir = r * 0.66, ix = x + lx * r * 0.26, iz = z + lz * r * 0.26, c = Math.cos(0.35), s = Math.sin(0.35);
        for (int i = 0; i < 40; i++) {
            double f = Math.PI * 2 * i / 40, g = Math.PI * 2 * (i + 1) / 40, cf = Math.cos(f), sf = Math.sin(f), cg = Math.cos(g), sg = Math.sin(g);
            // Le blanc de l'oeil, sombre, avec ses veines.
            quad(x, y, z, x + cf * r * 1.04, y, z + sf * r * 1.04, x + cg * r * 1.04, y, z + sg * r * 1.04, x, y, z, i % 2 == 0 ? 0x3A0B1C : 0x320818, a);
            if (i % 3 == 0) {
                double vx = x + Math.cos(f + 0.12) * r * 0.86, vz = z + Math.sin(f + 0.12) * r * 0.86;
                line(x + cf * r, y - 0.04, z + sf * r, vx, y - 0.04, vz, 0.24, 0.14, 0xD0304A, 0.8 * a);
                line(vx, y - 0.04, vz, ix + Math.cos(f - 0.05) * ir, y - 0.04, iz + Math.sin(f - 0.05) * ir, 0.14, 0.05, 0xD0304A, 0.7 * a);
            }
        }
        for (int i = 0; i < 40; i++) {
            double f = Math.PI * 2 * i / 40, g = Math.PI * 2 * (i + 1) / 40, cf = Math.cos(f), sf = Math.sin(f), cg = Math.cos(g), sg = Math.sin(g);
            quad(ix + cf * ir, y - 0.08, iz + sf * ir, ix + cg * ir, y - 0.08, iz + sg * ir, ix + cg * ir * 1.1, y - 0.08, iz + sg * ir * 1.1, ix + cf * ir * 1.1, y - 0.08, iz + sf * ir * 1.1, 0x120208, a);
            for (int q = 0; q < 5; q++) { // l'iris : cinq couronnes de fibres, claires près de la pupille
                double r0 = ir * q / 5, r1 = ir * (q + 1) / 5, lit = 0.35 * hash(i * 3.3 + q * 7.1) + 0.14 * Math.sin(age * 0.17 + i * 0.7 + q);
                quad(ix + cf * r0, y - 0.1, iz + sf * r0, ix + cf * r1, y - 0.1, iz + sf * r1, ix + cg * r1, y - 0.1, iz + sg * r1, ix + cg * r0, y - 0.1, iz + sg * r0, mix(mix(0xFFE58A, iris, Math.min(1, q / 2.0)), 0xB02A12, clamp((q - 2) / 2.6 + lit - 0.15, 0, 0.9)), a);
            }
        }
        for (int i = 0; i < 40; i++) {
            double f = Math.PI * 2 * i / 40, g = Math.PI * 2 * (i + 1) / 40, cf = Math.cos(f), sf = Math.sin(f), cg = Math.cos(g), sg = Math.sin(g);
            // La pupille, une fente qui s'arrondit quand il fait sombre.
            double pw = ir * (0.1 + 0.32 * slit), ph = ir * 0.84, u0 = cf * pw, v0 = sf * ph, u1 = cg * pw, v1 = sg * ph;
            quad(ix, y - 0.16, iz, ix + c * u0 - s * v0, y - 0.16, iz + s * u0 + c * v0, ix + c * u1 - s * v1, y - 0.16, iz + s * u1 + c * v1, ix, y - 0.16, iz, 0x050008, a);
        }
        dot(ix - ir * 0.42, y - 0.4, iz - ir * 0.34, ir * 0.22, WHITE, 0.95 * a);
        dot(ix + ir * 0.4, y - 0.4, iz + ir * 0.42, ir * 0.1, 0xFFE9C0, 0.8 * a);
        // Deux paupières d'écailles : elles se rejoignent dans le sens de la fente.
        for (int side = -1; side <= 1; side += 2) for (int i = 0; i < 16; i++) {
            double v0 = -1.08 + i * 0.135, v1 = v0 + 0.135, e0 = Math.sqrt(Math.max(0, 1.18 - v0 * v0)), e1 = Math.sqrt(Math.max(0, 1.18 - v1 * v1)), k0 = Math.sqrt(Math.max(0, 1 - v0 * v0)) * open * 0.92, k1 = Math.sqrt(Math.max(0, 1 - v1 * v1)) * open * 0.92;
            for (int q = 0; q < 3; q++) { // trois rangs d'écailles
                double m0 = q / 3.0, m1 = (q + 1) / 3.0, p0 = side * (k0 + (e0 - k0) * m0) * r, p1 = side * (k1 + (e1 - k1) * m0) * r, q0 = side * (k0 + (e0 - k0) * m1) * r, q1 = side * (k1 + (e1 - k1) * m1) * r, h = y - 0.5 + 0.1 * q;
                quad(x + c * p0 - s * v0 * r, h, z + s * p0 + c * v0 * r, x + c * p1 - s * v1 * r, h, z + s * p1 + c * v1 * r, x + c * q1 - s * v1 * r, h, z + s * q1 + c * v1 * r, x + c * q0 - s * v0 * r, h, z + s * q0 + c * v0 * r, (i + q) % 2 == 0 ? 0x3B1C52 : 0x261036, a);
            }
            line(x + c * side * k0 * r - s * v0 * r, y - 0.6, z + s * side * k0 * r + c * v0 * r, x + c * side * k1 * r - s * v1 * r, y - 0.6, z + s * side * k1 * r + c * v1 * r, 0.3, 0.3, mix(iris, WHITE, 0.25), a);
        }
    }

    // ---- le portail au fond de l'oeil : un tourbillon opaque, de la lumière qui monte le long du trou
    public void abyss(double x, double y, double z, double r, double power, int rgb, int hot, double age, double a) {
        for (int q = 0; q < 6; q++) for (int i = 0; i < 40; i++) {
            double r0 = r * q / 6, r1 = r * (q + 1) / 6, f = Math.PI * 2 * i / 40, g = Math.PI * 2 * (i + 1) / 40, deep = q / 5.0, wave = 0.5 + 0.5 * Math.sin(i * Math.PI * 6 / 40 + q * 0.9 - age * 0.16);
            quad(x + Math.cos(f) * r0, y, z + Math.sin(f) * r0, x + Math.cos(f) * r1, y, z + Math.sin(f) * r1, x + Math.cos(g) * r1, y, z + Math.sin(g) * r1, x + Math.cos(g) * r0, y, z + Math.sin(g) * r0, mix(0x060010, rgb, (0.1 + 0.42 * deep) * (0.55 + 0.45 * wave)), a);
        }
        for (int layer = 0; layer < 2; layer++) for (int m = 0; m < 6; m++) { // les bras du tourbillon, sur deux profondeurs
            double turn = -age * (layer == 0 ? 0.045 : 0.075), h = y + 0.05 + 0.1 * layer;
            for (int s = 0; s < 18; s++) {
                double k0 = s / 18.0, k1 = (s + 1) / 18.0, r0 = r * Math.pow(1 - k0, 1.25), r1 = r * Math.pow(1 - k1, 1.25), f0 = m * Math.PI / 3 + layer * 0.5 + k0 * 4.6 + turn * (1 + k0), f1 = m * Math.PI / 3 + layer * 0.5 + k1 * 4.6 + turn * (1 + k1), w = (layer == 0 ? 0.3 : 0.1) * (1 - k0 * 0.5);
                quad(x + Math.cos(f0) * r0, h, z + Math.sin(f0) * r0, x + Math.cos(f1) * r1, h, z + Math.sin(f1) * r1, x + Math.cos(f1 + w) * r1, h, z + Math.sin(f1 + w) * r1, x + Math.cos(f0 + w) * r0, h, z + Math.sin(f0 + w) * r0, layer == 0 ? rgb : mix(hot, WHITE, k0 * 0.7), (layer == 0 ? 0.5 : 0.8) * a);
            }
        }
        for (int i = 0; i < 34; i++) { // des éclats aspirés
            double k = frac(age * 0.02 + hash(i * 3.1)), rr = r * Math.pow(1 - k, 1.2), f = i * 2.39996 + k * 5 - age * 0.05;
            dot(x + Math.cos(f) * rr, y + 0.3, z + Math.sin(f) * rr, 0.12 + 0.25 * (1 - k), i % 3 == 0 ? WHITE : hot, (1 - k * 0.5) * a);
        }
        for (int i = 0; i < 40; i++) { // la lueur monte le long des dalles
            double f = Math.PI * 2 * i / 40, g = Math.PI * 2 * (i + 1) / 40, c0 = Math.cos(f) * r * 0.985, s0 = Math.sin(f) * r * 0.985, c1 = Math.cos(g) * r * 0.985, s1 = Math.sin(g) * r * 0.985, tall = (2.2 + 2.6 * hash(i + Math.floor(age / 5) * 3) + 6 * power) * (0.4 + 0.6 * power);
            quad(x + c0, y, z + s0, x + c1, y, z + s1, x + c1, y + tall * 0.45, z + s1, x + c0, y + tall * 0.45, z + s0, hot, 0.26 * power * a);
            quad(x + c0, y + tall * 0.45, z + s0, x + c1, y + tall * 0.45, z + s1, x + c1, y + tall, z + s1, x + c0, y + tall, z + s0, rgb, 0.1 * power * a);
        }
    }

    /** Une dalle de l'oeil qui se soulève, bascule et tombe dans le portail ; away : ticks depuis qu'elle a lâché. La même remonte quand l'oeil se referme. */
    public void slab(double x, double y, double z, double ox, double oz, double away, double seed, int rgb, double a) {
        double up = 0.9 * Math.sin(Math.min(1, away / 5) * Math.PI), fall = away < 5 ? 0 : 0.05 * (away - 5) * (away - 5), pull = away < 5 ? 0 : (away - 5) * 0.035;
        if (away < 0 || fall > 5) return;
        cube(x + ox * (1 - pull), y + up - fall, z + oz * (1 - pull), 0.47, away * 0.09 * (hash(seed) - 0.5) * 4, away * 0.12 * (hash(seed + 9) - 0.5) * 4, rgb, a);
    }

    // ---- explosion : éclats projetés, coque qui se déchire, cercle au sol
    public void blast(double x, double y, double z, double r, double p, int rgb, double age, double a) {
        int hot = mix(rgb, WHITE, 0.7), dark = mix(rgb, INK, 0.55);
        double out = 1 - (1 - p) * (1 - p), fade = (1 - p * p) * a;
        for (int i = 0; i < 46; i++) {
            double u = hash(i * 1.7) * 1.5 - 0.5, f = i * 2.39996, h = Math.sqrt(Math.max(0, 1 - u * u)), k = 0.7 + 0.5 * hash(i * 5.1), r1 = r * out * k, r0 = r1 * (0.25 + 0.6 * p);
            shard(x + Math.cos(f) * h * r0, y + u * r0, z + Math.sin(f) * h * r0, x + Math.cos(f) * h * r1, y + u * r1, z + Math.sin(f) * h * r1, r * 0.13 * (1 - p * 0.6), i % 3 == 0 ? dark : rgb, fade);
        }
        for (int i = 0; i < 40; i++) {
            double u = hash(i * 9.7) * 1.4 - 0.4, f = i * 2.39996 + 1, h = Math.sqrt(Math.max(0, 1 - u * u)), rr = r * out * (0.8 + 0.5 * hash(i * 3.3));
            dot(x + Math.cos(f) * h * rr, y + u * rr - 2.5 * p * p, z + Math.sin(f) * h * rr, r * 0.1 * (1 - p) + 0.12, i % 2 == 0 ? hot : rgb, fade);
        }
        for (int i = 0; i < 24; i++) {
            double f = Math.PI * 2 * i / 24, g = Math.PI * 2 * (i + 1) / 24, rr = r * out;
            quad(x + Math.cos(f) * rr * 0.82, y + 0.1, z + Math.sin(f) * rr * 0.82, x + Math.cos(f) * rr, y + 0.1, z + Math.sin(f) * rr, x + Math.cos(g) * rr, y + 0.1, z + Math.sin(g) * rr, x + Math.cos(g) * rr * 0.82, y + 0.1, z + Math.sin(g) * rr * 0.82, hot, 0.8 * fade);
        }
        double flash = Math.max(0, 1 - p * 2.5);
        cube(x, y, z, r * (0.42 + 0.5 * p), 0.6 + p * 1.4, 0.5 + p, rgb, 0.45 * flash * a);
        cube(x, y, z, r * (0.3 + 0.3 * p), 1.9 - p * 2, 0.9 - p, hot, 0.7 * flash * a);
        cube(x, y, z, r * 0.2, p * 3, 0.4, WHITE, flash * a);
    }

    // ---- faille : trou noir, disque qui tourne, lambeaux aspirés
    public void rift(double x, double y, double z, double r, double reach, double p, int rgb, double age, double a) {
        int hot = mix(rgb, WHITE, 0.6), dark = mix(rgb, INK, 0.5);
        double beat = r * (1 + 0.08 * Math.sin(age * (0.4 + p)));
        for (int i = 0; i < 5; i++) dot(x, y, z, beat * (3.6 - 0.35 * i), i % 2 == 0 ? rgb : dark, 0.3 * a);
        dot(x, y, z, beat * 2.1, hot, 0.9 * a);
        dot(x, y, z, beat * 1.9, 0x05020A, a);
        for (int k = 0; k < 3; k++) {
            double tilt = 0.35 + 0.5 * k, yaw = age * (0.02 + 0.012 * k) + k * 2, rr = beat * (1.35 + 0.4 * k);
            for (int i = 0; i < 26; i++) {
                double f = Math.PI * 2 * i / 26 + age * (0.22 - 0.05 * k), g = f + 0.17, w = 0.12 + 0.14 * frac(i / 13.0);
                double ax = Math.cos(f) * rr, az = Math.sin(f) * rr, bx = Math.cos(g) * rr, bz = Math.sin(g) * rr;
                double ay = az * Math.sin(tilt), by = bz * Math.sin(tilt), aw = az * Math.cos(tilt), bw = bz * Math.cos(tilt);
                line(x + ax * Math.cos(yaw) - aw * Math.sin(yaw), y + ay, z + ax * Math.sin(yaw) + aw * Math.cos(yaw), x + bx * Math.cos(yaw) - bw * Math.sin(yaw), y + by, z + bx * Math.sin(yaw) + bw * Math.cos(yaw), w, w, k == 1 ? hot : rgb, 0.95 * a);
            }
        }
        for (int i = 0; i < 34; i++) {
            double t = frac(hash(i * 2.7) + age * 0.022), d = reach * (1 - t) * (1 - t) + beat * 0.6, f = hash(i * 8.1) * 6.283 + t * 3.4, lift = (hash(i * 4.9) - 0.35) * 3.5 * (1 - t);
            double u = Math.min(1, t + 0.05), d2 = reach * (1 - u) * (1 - u) + beat * 0.6, g = hash(i * 8.1) * 6.283 + u * 3.4, lift2 = (hash(i * 4.9) - 0.35) * 3.5 * (1 - u);
            line(x + Math.cos(f) * d, y + lift, z + Math.sin(f) * d, x + Math.cos(g) * d2, y + lift2, z + Math.sin(g) * d2, 0.1, 0.32, i % 3 == 0 ? hot : rgb, Math.min(1, t * 5) * a);
        }
        if (p > 0.75) burst(x, y, z, beat * 2.2 * (p - 0.6), 9, hot, age, a);
    }

    // ---- énergie qui s'amasse dans la gueule
    public void orb(double x, double y, double z, double r, double p, int rgb, double age, double a) {
        int hot = mix(rgb, WHITE, 0.7);
        double s = r * (0.9 + 0.12 * Math.sin(age * 1.3));
        cube(x, y, z, s * 1.05, age * 0.05, age * 0.035, rgb, 0.3 * a);
        cube(x, y, z, s * 0.75, -age * 0.08, 0.6 + age * 0.05, hot, 0.55 * a);
        cube(x, y, z, s * 0.45, age * 0.12, 0.3 - age * 0.09, WHITE, a);
        for (int i = 0; i < 22; i++) {
            double t = frac(hash(i * 3.7) + age * 0.055), d = (1.6 + r * 3.2) * (1 - t) + s * 0.6, u = hash(i * 6.1 + Math.floor(hash(i * 3.7) + age * 0.055)) * 2 - 1, f = hash(i * 1.3) * 6.283 + age * 0.05, h = Math.sqrt(1 - u * u);
            double e = d + 0.7 * (1 - t);
            line(x + Math.cos(f) * h * e, y + u * e, z + Math.sin(f) * h * e, x + Math.cos(f) * h * d, y + u * d, z + Math.sin(f) * h * d, 0.05, 0.2, i % 2 == 0 ? hot : rgb, Math.min(1, t * 3) * a);
        }
        for (int i = 0; i < 12; i++) {
            double f = Math.PI / 6 * i + age * 0.13, g = f + 0.36, rr = s * 1.7;
            line(x + Math.cos(f) * rr, y + Math.sin(f * 2) * rr * 0.25, z + Math.sin(f) * rr, x + Math.cos(g) * rr, y + Math.sin(g * 2) * rr * 0.25, z + Math.sin(g) * rr, 0.14, 0.14, hot, 0.9 * a);
        }
    }

    // ---- souffle : des langues de feu du Chaos qui roulent dans le cône
    public void breath(double x, double y, double z, double mx, double my, double mz, double dir, double half, double range, double sway, int rgb, double age, double a) {
        int hot = mix(rgb, WHITE, 0.75), dark = mix(rgb, INK, 0.6);
        for (int i = 0; i < 420; i++) {
            double h = hash(i * 1.9), t = frac(h + age * 0.07), born = age - t / 0.07;
            if (born < 0) continue;
            double lean = Math.sin(born * 0.16) * sway, f = dir + lean + (hash(i * 5.3 + Math.floor(h + age * 0.07)) - 0.5) * 2 * (half - Math.abs(sway)) * (0.35 + 0.65 * t), d = range * t;
            double join = smooth(t * 2.4), px = mx + (x + Math.cos(f) * d - mx) * join, pz = mz + (z + Math.sin(f) * d - mz) * join, drop = ground(px, pz, y - 6) + 0.6, py = my + (drop - my) * smooth(t * 1.7) + (hash(i * 7.7) - 0.25) * (0.6 + 4.2 * t);
            double s = 0.6 + 3.4 * t * (1.2 - t) * (0.6 + 0.8 * hash(i * 3.9)), heat = t + 0.35 * hash(i * 2.3);
            int rgbt = heat < 0.3 ? WHITE : heat < 0.5 ? hot : heat < 0.85 ? rgb : dark;
            dot(px, py, pz, s, rgbt, Math.min(1, (1 - t) * 3) * (heat < 0.85 ? 0.82 : 0.6) * a);
        }
        for (int k = 0; k < 5; k++) {
            double t = frac(k / 5.0 + age * 0.07), lean = Math.sin((age - t / 0.07) * 0.16) * sway, d = range * t;
            for (int i = 0; i < 8; i++) {
                double f = dir + lean + (half - Math.abs(sway)) * (i / 4.0 - 1), g = dir + lean + (half - Math.abs(sway)) * ((i + 1) / 4.0 - 1);
                double xa = x + Math.cos(f) * d, za = z + Math.sin(f) * d, xb = x + Math.cos(g) * d, zb = z + Math.sin(g) * d;
                line(xa, ground(xa, za, y - 6) + 0.25, za, xb, ground(xb, zb, y - 6) + 0.25, zb, 0.4, 0.4, hot, (1 - t) * 0.8 * a);
            }
        }
        burst(mx, my, mz, 1.5, 9, rgb, age, a);
    }

    // ---- coup de queue : un croissant tranchant qui traverse le demi-cercle, et sa traînée
    public void slash(double x, double y, double z, double back, double range, double side, int rgb, double age, double a) {
        int hot = mix(rgb, WHITE, 0.75);
        double head = clamp(age / 7, 0, 1), fade = clamp((16 - age) / 9, 0, 1) * a;
        for (int i = 0; i < 34; i++) {
            double t = i / 34.0, u = (i + 1) / 34.0;
            if (t > head) break;
            double fresh = clamp(1 - (head - t) * 1.1, 0.12, 1) * fade, f = back + side * (Math.PI / 2 - Math.PI * t), g = back + side * (Math.PI / 2 - Math.PI * u);
            for (int k = 0; k < 4; k++) {
                double low = range * (k == 0 ? 0.55 : k == 1 ? 0.8 : k == 2 ? 0.9 : 0.97), end = range * (k == 0 ? 0.8 : k == 1 ? 0.9 : k == 2 ? 0.97 : 1.04), up = 0.7 + k * 0.28;
                double c0 = Math.cos(f), s0 = Math.sin(f), c1 = Math.cos(g), s1 = Math.sin(g);
                quad(x + c0 * low, y + up, z + s0 * low, x + c0 * end, y + up + 0.28, z + s0 * end, x + c1 * end, y + up + 0.28, z + s1 * end, x + c1 * low, y + up, z + s1 * low, k == 3 ? WHITE : k == 2 ? hot : rgb, (k == 0 ? 0.25 : k == 1 ? 0.5 : 0.9) * fresh);
            }
            if (i % 2 == 0) {
                double h = hash(i * 4.3), fly = Math.max(0, age - t * 7), d = range * (0.95 + fly * 0.02 * (1 + h));
                dot(x + Math.cos(f) * d, y + 0.6 + fly * (0.35 * h + 0.1) - fly * fly * 0.025, z + Math.sin(f) * d, 0.5 * fade + 0.08, h > 0.5 ? hot : rgb, fade);
            }
        }
        double f = back + side * (Math.PI / 2 - Math.PI * head);
        if (head < 1) shard(x + Math.cos(f) * range * 0.4, y + 1.2, z + Math.sin(f) * range * 0.4, x + Math.cos(f) * range * 1.12, y + 1.6, z + Math.sin(f) * range * 1.12, 1.6, rgb, fade);
    }

    // ---- météore : un bloc d'obsidienne en feu et sa queue
    public void meteor(double x0, double y0, double z0, double x1, double y1, double z1, double p, double size, int rgb, double age, double a) {
        double k = p * p * 0.35 + p * 0.65, x = x0 + (x1 - x0) * k, y = y0 + (y1 - y0) * k, z = z0 + (z1 - z0) * k;
        int hot = mix(rgb, 0xFFF0A0, 0.6), dark = mix(rgb, INK, 0.75);
        double lx = x0 - x1, ly = y0 - y1, lz = z0 - z1, l = Math.max(0.01, Math.sqrt(lx * lx + ly * ly + lz * lz));
        for (int i = 0; i < 26; i++) {
            double t = i / 26.0, s = size * (1.5 - 1.3 * t), d = Math.min(l * k, size * 9 * t), wob = size * 0.5 * t;
            dot(x + lx / l * d + (hash(i + Math.floor(age) * 3) - 0.5) * wob * 2, y + ly / l * d, z + lz / l * d + (hash(i + 50 + Math.floor(age) * 3) - 0.5) * wob * 2, s, t < 0.25 ? hot : t < 0.65 ? rgb : dark, (0.95 - 0.8 * t) * a);
        }
        line(x, y, z, x + lx / l * Math.min(l * k, size * 14), y + ly / l * Math.min(l * k, size * 14), z + lz / l * Math.min(l * k, size * 14), size * 0.8, 0, hot, 0.7 * a);
        box(x, y, z, size * 0.62, age * 0.3, INK, dark, a);
        for (int i = 0; i < 5; i++) dot(x + (hash(i * 2.2) - 0.5) * size, y + (hash(i * 3.2) - 0.7) * size, z + (hash(i * 4.2) - 0.5) * size, size * 0.3, i % 2 == 0 ? hot : rgb, a);
    }

    /** Petit bloc qui tourne. */
    void box(double x, double y, double z, double s, double turn, int rgb, int edge, double a) {
        double c = Math.cos(turn) * s, d = Math.sin(turn) * s;
        for (int i = 0; i < 4; i++) {
            double ax = i == 0 || i == 3 ? 1 : -1, az = i < 2 ? 1 : -1, bx = i == 0 ? -1 : i == 1 ? -1 : 1, bz = i == 0 ? 1 : i == 1 ? -1 : i == 2 ? -1 : 1;
            double xa = x + ax * c - az * d, za = z + ax * d + az * c, xb = x + bx * c - bz * d, zb = z + bx * d + bz * c;
            quad(xa, y - s, za, xb, y - s, zb, xb, y + s, zb, xa, y + s, za, i % 2 == 0 ? rgb : edge, a);
            line(xa, y + s, za, xb, y + s, zb, s * 0.14, s * 0.14, edge, a);
        }
        quad(x + c - d, y + s, z + d + c, x - c - d, y + s, z - d + c, x - c + d, y + s, z - d - c, x + c + d, y + s, z + d - c, edge, a);
        quad(x + c - d, y - s, z + d + c, x - c - d, y - s, z - d + c, x - c + d, y - s, z - d - c, x + c + d, y - s, z + d - c, edge, a);
    }

    /** Un maillon, à plat ou de chant ; roll : sa rotation autour de la chaîne. */
    void ringlet(double ax, double ay, double az, double bx, double by, double bz, double w, double roll, int tone, double a) {
        double dx = bx - ax, dy = by - ay, dz = bz - az, l = Math.max(1e-6, Math.sqrt(dx * dx + dy * dy + dz * dz)), h = Math.max(1e-6, Math.sqrt(dx * dx + dz * dz));
        double sx = -dz / h, sz = dx / h, ux = -dx * dy / (l * h), uy = h / l, uz = -dz * dy / (l * h), c = Math.cos(roll) * w * 0.55, s = Math.sin(roll) * w * 0.55;
        double ox = sx * c + ux * s, oy = uy * s, oz = sz * c + uz * s;
        line(ax + ox, ay + oy, az + oz, bx + ox, by + oy, bz + oz, w * 0.42, w * 0.42, tone, a);
        line(ax - ox, ay - oy, az - oz, bx - ox, by - oy, bz - oz, w * 0.42, w * 0.42, tone, a);
        line(ax + ox, ay + oy, az + oz, ax - ox, ay - oy, az - oz, w * 0.42, w * 0.42, tone, a);
        line(bx + ox, by + oy, bz + oz, bx - ox, by - oy, bz - oz, w * 0.42, w * 0.42, tone, a);
    }

    // ---- chaîne : elle jaillit de l'ancre comme un harpon, se referme sur lui, pend, puis se tend quand il tire ; grow : partie déjà lancée
    public void chain(double x0, double y0, double z0, double x1, double y1, double z1, double w, double sag, double grow, int rgb, double age, double a) {
        double dx = x1 - x0, dy = y1 - y0, dz = z1 - z0, l = Math.max(0.01, Math.sqrt(dx * dx + dy * dy + dz * dz)), n = clamp(Math.floor(l / (w * 1.9)), 4, 70);
        int hot = mix(rgb, WHITE, 0.6), dark = mix(rgb, INK, 0.45);
        double taut = 1 - clamp(sag / 2.5, 0, 1), hum = (0.05 + 0.16 * taut) * Math.sin(age * 2.1), loose = sag + (1 - grow) * 5;
        anchor(x0, y0, z0, clamp(age / 8, 0, 1), rgb, age, a);
        y0 += 1.9;
        dy = y1 - y0;
        for (int i = 0; i < n; i++) {
            double t = i / n, u = (i + 1.22) / n;
            if (t > grow) break;
            double wave = (1 - grow) * 1.6 * Math.sin(t * 16 - age * 1.4), s0 = loose * 4 * t * (1 - t) * 0.5 - hum * Math.sin(t * 11 + age), s1 = loose * 4 * u * (1 - u) * 0.5 - hum * Math.sin(u * 11 + age);
            double ax = x0 + dx * t, ay = y0 + dy * t - s0 + wave * t, az = z0 + dz * t, bx = x0 + dx * u, by = y0 + dy * u - s1 + wave * u, bz = z0 + dz * u, run = frac(t * 3 - age * 0.05);
            ringlet(ax, ay, az, bx, by, bz, w, i % 2 == 0 ? 0.3 : 1.87, run < 0.1 ? WHITE : i % 2 == 0 ? rgb : dark, a);
            if (taut > 0.5 && hash(i + Math.floor(age / 3) * 3) > 0.93) burst(ax, ay, az, w * 0.9, 5, hot, age + i, a);
        }
        if (grow < 1) { // la pointe du harpon
            double tx = x0 + dx * grow, ty = y0 + dy * grow, tz = z0 + dz * grow;
            shard(tx, ty, tz, tx + dx / l * 2.6, ty + dy / l * 2.6, tz + dz / l * 2.6, 1.1, hot, a);
            return;
        }
        double shut = clamp((age - 9) / 4, 0, 1), rr = 2.6 - 1.25 * shut;
        for (int i = 0; i < 10; i++) { // le fer : deux cercles et des pointes tournées vers lui
            double f = Math.PI / 5 * i + age * 0.02, g = f + Math.PI / 5, px = x1 + Math.cos(f) * rr, pz = z1 + Math.sin(f) * rr, qx = x1 + Math.cos(g) * rr, qz = z1 + Math.sin(g) * rr;
            for (int s = -1; s <= 1; s += 2) line(px, y1 + 0.3 * s, pz, qx, y1 + 0.3 * s, qz, 0.34, 0.34, i % 2 == 0 ? rgb : dark, a);
            if (i % 2 == 0) shard(px, y1, pz, x1 + Math.cos(f) * rr * 0.45, y1, z1 + Math.sin(f) * rr * 0.45, 0.3, hot, a);
            if (i % 2 == 0) shard(px, y1, pz, x1 + Math.cos(f) * (rr + 0.8), y1 + 0.35, z1 + Math.sin(f) * (rr + 0.8), 0.3, rgb, a);
        }
    }

    /** L'ancre : un éperon de cristal qui sort du sol, cerclé d'un anneau qui tourne. */
    void anchor(double x, double y, double z, double k, int rgb, double age, double a) {
        int hot = mix(rgb, WHITE, 0.6), dark = mix(rgb, INK, 0.5);
        double up = 1 - (1 - k) * (1 - k);
        shard(x, y - 0.6, z, x, y + 4.2 * up, z, 1.5, rgb, a);
        for (int i = 0; i < 6; i++) {
            double f = Math.PI / 3 * i + 0.4, c = Math.cos(f), s = Math.sin(f), h = 1.2 + 1.3 * hash(i * 4.1);
            shard(x + c * 0.5, y - 0.4, z + s * 0.5, x + c * 1.7, y + h * up, z + s * 1.7, 0.7, i % 2 == 0 ? dark : rgb, a);
        }
        for (int i = 0; i < 12; i++) {
            double f = Math.PI / 6 * i + age * 0.06, g = f + 0.42, rr = 1.7 * up, yy = y + 1.9 * up;
            line(x + Math.cos(f) * rr, yy + 0.18 * Math.sin(f * 2 + age * 0.1), z + Math.sin(f) * rr, x + Math.cos(g) * rr, yy + 0.18 * Math.sin(g * 2 + age * 0.1), z + Math.sin(g) * rr, 0.26, 0.26, i % 3 == 0 ? hot : rgb, a);
        }
    }

    /** Chaîne rompue : chaque moitié fouette vers son bout, les maillons se dispersent et retombent. */
    public void snap(double x0, double y0, double z0, double x1, double y1, double z1, double w, double p, int rgb, double age, double a) {
        double dx = x1 - x0, dy = y1 - y0 - 1.9, dz = z1 - z0, l = Math.max(0.01, Math.sqrt(dx * dx + dy * dy + dz * dz)), n = clamp(Math.floor(l / (w * 1.9)), 4, 70), fade = (1 - p * p) * a;
        int hot = mix(rgb, WHITE, 0.6), dark = mix(rgb, INK, 0.45);
        for (int i = 0; i < n; i++) {
            double t = (i + 0.5) / n, cut = 0.62, side = t < cut ? -1 : 1, far = 1 - Math.abs(t - cut), f = hash(i * 3.9) * 6.283, fly = age * (0.1 + 0.32 * hash(i * 2.3)) * far, back = side * age * 0.35 * far * far;
            double px = x0 + dx * t + dx / l * back + Math.cos(f) * fly, pz = z0 + dz * t + dz / l * back + Math.sin(f) * fly, py = y0 + 1.9 + dy * t + dy / l * back + age * 0.3 * far - 0.022 * age * age, floor = ground(px, pz, y0) + 0.2, spin = age * 0.4 * (hash(i * 7) - 0.5) + i;
            if (py < floor) py = floor;
            double c = Math.cos(spin) * w, s = Math.sin(spin) * w;
            ringlet(px - c, py - s * 0.4, pz - s, px + c, py + s * 0.4, pz + s, w, spin, i % 2 == 0 ? rgb : dark, fade);
        }
        double flash = Math.max(0, 1 - age / 7);
        if (flash > 0) burst(x0 + dx * 0.62, y0 + 1.9 + dy * 0.62, z0 + dz * 0.62, 3.5 * flash + 0.5, 14, hot, age, a);
        anchor(x0, y0, z0, 1 - p, rgb, age, fade);
    }

    // ---- sol fendu après un impact : fissures en zigzag qui refroidissent
    public void cracks(double x, double y, double z, double r, double p, int rgb, double age, double a) {
        int hot = mix(rgb, 0xFFE9B0, 0.7), cold = mix(rgb, INK, 0.6);
        double grow = smooth(age / 5), n = 11;
        int tone = p < 0.35 ? hot : p < 0.7 ? rgb : cold;
        double fade = clamp((1 - p) * 3, 0, 1) * a;
        for (int i = 0; i < n; i++) {
            double f = Math.PI * 2 * (i + 0.6 * hash(i * 2.9)) / n, len = r * (0.65 + 0.5 * hash(i * 5.9)) * grow, px = x, pz = z;
            for (int k = 1; k <= 6; k++) {
                double d = len * k / 6, g = f + (hash(i * 13 + k * 3.7) - 0.5) * 0.5, qx = x + Math.cos(g) * d, qz = z + Math.sin(g) * d, w = 0.75 * (1 - k / 7.0) * Math.max(0.6, r / 7);
                double y0 = near(px, pz, y, 2.5) + 0.12, y1 = near(qx, qz, y, 2.5) + 0.12, vx = -Math.sin(g) * w / 2, vz = Math.cos(g) * w / 2;
                quad(px - vx, y0, pz - vz, px + vx, y0, pz + vz, qx + vx * 0.7, y1, qz + vz * 0.7, qx - vx * 0.7, y1, qz - vz * 0.7, cold, 0.8 * fade);
                quad(px - vx * 0.4, y0 + 0.03, pz - vz * 0.4, px + vx * 0.4, y0 + 0.03, pz + vz * 0.4, qx + vx * 0.3, y1 + 0.03, qz + vz * 0.3, qx - vx * 0.3, y1 + 0.03, qz - vz * 0.3, tone, fade);
                if (k == 3) {
                    double e = g + (hash(i * 7) > 0.5 ? 0.7 : -0.7), bx = qx + Math.cos(e) * len * 0.28, bz = qz + Math.sin(e) * len * 0.28;
                    line(qx, y1 + 0.04, qz, bx, near(bx, bz, y, 2.5) + 0.16, bz, w * 0.5, 0, tone, fade);
                }
                px = qx;
                pz = qz;
            }
            double up = frac(hash(i * 11) + age * 0.03);
            dot(x + Math.cos(f) * len * 0.6, near(x + Math.cos(f) * len * 0.6, z + Math.sin(f) * len * 0.6, y, 2.5) + 0.3 + up * 2.6, z + Math.sin(f) * len * 0.6, 0.3 * (1 - up) + 0.05, tone, (1 - up) * fade);
        }
    }

    // ---- couloir de charge : une bande qui se remplit, des chevrons qui filent dans le sens de la course
    public void lane(double x, double y, double z, double dir, double length, double width, double fill, int rgb, double age, double a) {
        double c = Math.cos(dir), s = Math.sin(dir), h = width / 2, n = Math.ceil(length);
        int hot = mix(rgb, WHITE, 0.6);
        for (int i = 0; i < n; i++) {
            double r0 = i, r1 = Math.min(length, i + 1), wave = Math.max(0, 1 - Math.abs(frac(i / 9.0 - age * 0.09) - 0.5) * 5);
            for (int k = 0; k < 6; k++) {
                double w0 = -h + width * k / 6, w1 = -h + width * (k + 1) / 6 - 0.12;
                double xa = x + c * (r0 + 0.06) - s * w0, za = z + s * (r0 + 0.06) + c * w0, xb = x + c * (r1 - 0.06) - s * w1, zb = z + s * (r1 - 0.06) + c * w1, gy = near((xa + xb) / 2, (za + zb) / 2, y, 1.5) + LIFT;
                quad(xa, gy, za, x + c * (r1 - 0.06) - s * w0, gy, z + s * (r1 - 0.06) + c * w0, xb, gy, zb, x + c * (r0 + 0.06) - s * w1, gy, z + s * (r0 + 0.06) + c * w1, rgb, ((r0 <= length * fill ? 0.5 : 0.14) + 0.2 * wave) * a);
            }
            for (int e = -1; e <= 1; e += 2) {
                double xa = x + c * r0 - s * h * e, za = z + s * r0 + c * h * e, xb = x + c * (r0 + 0.8) - s * h * e, zb = z + s * (r0 + 0.8) + c * h * e;
                line(xa, near(xa, za, y, 1.5) + 0.14, za, xb, near(xb, zb, y, 1.5) + 0.14, zb, 0.24, 0.24, hot, 0.95 * a);
            }
        }
        for (int k = 0; k < Math.floor(length / 4); k++) {
            double r = frac(k / Math.floor(length / 4) + age * 0.03) * length, tx = x + c * r, tz = z + s * r, ty = near(tx, tz, y, 1.5) + 0.18, w = h * 0.7;
            line(tx, ty, tz, tx - c * w * 0.8 - s * w, ty, tz - s * w * 0.8 + c * w, 0.5, 0.18, hot, 0.95 * a);
            line(tx, ty, tz, tx - c * w * 0.8 + s * w, ty, tz - s * w * 0.8 - c * w, 0.5, 0.18, hot, 0.95 * a);
        }
    }

    // ---- dérapage : quatre sillons brûlants, une gerbe d'éclats du côté où il chasse, la poussière qui roule
    public void skid(double x, double y, double z, double dir, double length, double turn, double p, int rgb, double age, double a) {
        int hot = mix(rgb, 0xFFE9B0, 0.7), cold = mix(rgb, INK, 0.65);
        double n = 22, done = length * (1 - Math.pow(0.9, age)), c = Math.cos(dir), s = Math.sin(dir);
        double fade = clamp((1 - p) * 2.5, 0, 1) * a;
        for (int paw = 0; paw < 4; paw++) {
            double ahead = paw < 2 ? 2.2 : -3.4, wide = paw % 2 == 0 ? 2 : -2, px = 0, pz = 0;
            for (int i = 0; i <= n; i++) {
                double d = length * i / n;
                // Les pattes tournent avec le corps pendant qu'il glisse.
                double when = Math.log(Math.max(0.02, 1 - d / length)) / Math.log(0.9), f = dir + turn * smooth(when / 16), qx = x + c * d + Math.cos(f) * ahead - Math.sin(f) * wide, qz = z + s * d + Math.sin(f) * ahead + Math.cos(f) * wide;
                if (i > 0 && d <= done + 0.01) {
                    double heat = clamp((age - when) / 26, 0, 1), y0 = near(px, pz, y, 1.5) + 0.12, y1 = near(qx, qz, y, 1.5) + 0.12;
                    for (int k = -1; k <= 1; k++) {
                        double ox = -Math.sin(f) * 0.42 * k, oz = Math.cos(f) * 0.42 * k;
                        line(px + ox, y0, pz + oz, qx + ox, y1, qz + oz, 0.34, 0.34, cold, 0.8 * fade);
                        line(px + ox, y0 + 0.03, pz + oz, qx + ox, y1 + 0.03, qz + oz, 0.18, 0.18, heat < 0.4 ? hot : heat < 0.75 ? rgb : cold, fade);
                    }
                }
                px = qx;
                pz = qz;
            }
        }
        for (int i = 0; i < 90; i++) {
            double born = hash(i * 1.7) * 22, t = (age - born) / (14 + 10 * hash(i * 2.9));
            if (t < 0 || t > 1) continue;
            double d = length * (1 - Math.pow(0.9, born)), f = dir + (hash(i * 5.1) - 0.5) * 1.9, fly = (3 + 9 * hash(i * 3.3)) * t, side = (hash(i * 7.9) - 0.5) * 6;
            double qx = x + c * d - s * side + Math.cos(f) * fly, qz = z + s * d + c * side + Math.sin(f) * fly, gy = near(qx, qz, y, 1.5);
            if (i % 3 == 0) dot(qx, gy + 0.5 + 1.8 * t, qz, 1 + 2.4 * t, i % 2 == 0 ? 0xCDBFE0 : 0x8C78A8, 0.5 * (1 - t) * a);
            else shard(qx, gy + 0.2 + 7 * t * (1 - t) * (0.4 + hash(i * 4.7)), qz, qx + Math.cos(f) * 0.9, gy + 0.5 + 7 * t * (1 - t) * (0.4 + hash(i * 4.7)), qz + Math.sin(f) * 0.9, 0.3, i % 2 == 0 ? rgb : hot, (1 - t) * a);
        }
    }

    // ---- l'ouverture finale : des lames de lumière sortent de son coeur, des coquilles d'énergie s'élargissent
    public void flare(double x, double y, double z, double r, double p, int rgb, double age, double a) {
        int hot = mix(rgb, WHITE, 0.75);
        double open = smooth(age / 5), grow = r * open * (0.75 + 0.45 * p);
        for (int i = 0; i < 26; i++) {
            double u = hash(i * 3.1) * 2 - 1, f = i * 2.39996 + age * (i % 2 == 0 ? 0.035 : -0.028), h = Math.sqrt(1 - u * u), l = grow * (0.55 + 0.6 * hash(i * 1.3)) * (0.9 + 0.1 * Math.sin(age * 1.5 + i));
            double tx = x + Math.cos(f) * h * l, ty = y + u * l, tz = z + Math.sin(f) * h * l;
            line(x, y, z, tx, ty, tz, 0.3, 1.2 + 2.6 * p, rgb, 0.24 * a);
            line(x, y, z, tx, ty, tz, 0.25, 0.4 + 0.7 * p, hot, 0.65 * a);
        }
        for (int k = 0; k < 3; k++) {
            double t = frac(age * 0.055 + k / 3.0), rr = r * 0.95 * t * open, tilt = 0.5 * k + age * 0.01;
            for (int i = 0; i < 28; i++) {
                double f = Math.PI * 2 * i / 28, g = Math.PI * 2 * (i + 1) / 28;
                line(x + Math.cos(f) * rr, y + Math.sin(f) * Math.sin(tilt) * rr, z + Math.sin(f) * Math.cos(tilt) * rr, x + Math.cos(g) * rr, y + Math.sin(g) * Math.sin(tilt) * rr, z + Math.sin(g) * Math.cos(tilt) * rr, 0.45, 0.45, k == 1 ? hot : rgb, (1 - t) * 0.95 * a);
            }
        }
        cube(x, y, z, (1.8 + 2.2 * p) * open * (0.95 + 0.08 * Math.sin(age * 2.1)), age * 0.09, age * 0.06, rgb, 0.35 * a);
        cube(x, y, z, (1.3 + 1.7 * p) * open, -age * 0.12, age * 0.08, hot, 0.6 * a);
        cube(x, y, z, (0.8 + 1.1 * p) * open, age * 0.15, 0.5 - age * 0.1, WHITE, a);
        for (int i = 0; i < 40; i++) {
            double t = frac(hash(i * 2.2) + age * 0.06), u = hash(i * 6.6) * 2 - 1, f = hash(i * 9.1) * 6.283, h = Math.sqrt(1 - u * u), d = r * 0.9 * t;
            dot(x + Math.cos(f) * h * d, y + u * d, z + Math.sin(f) * h * d, 0.5 * (1 - t) + 0.12, i % 2 == 0 ? hot : rgb, (1 - t) * open * a);
        }
    }

    // ---- grand laser : une colonne d'énergie qui bat, prise dans des éclairs, une couronne de lames à la gueule, le sol qui fond à l'autre bout
    /** power : 0 à 1, il enfle ; over : 0 à 1, la surcharge qui le fait passer au blanc et au rose ; hit : touche un mur ou le sol. */
    public void torrent(double x0, double y0, double z0, double x1, double y1, double z1, double power, double over, boolean hit, int rgb, int second, double age, double a) {
        double dx = x1 - x0, dy = y1 - y0, dz = z1 - z0, l = Math.max(0.01, Math.sqrt(dx * dx + dy * dy + dz * dz));
        double ex = dx / l, ey = dy / l, ez = dz / l, h = Math.sqrt(ex * ex + ez * ez);
        double ux = h < 1e-3 ? 1 : -ez / h, uz = h < 1e-3 ? 0 : ex / h, vx = -uz * ey, vy = uz * ex - ux * ez, vz = ux * ey;
        int tone = mix(rgb, second, over * 0.55), hot = mix(tone, WHITE, 0.6);
        double w = (0.5 + 1.5 * power + 0.9 * over) * (1 + 0.07 * Math.sin(age * 2.3) + 0.05 * Math.sin(age * 5.1));
        line(x0, y0, z0, x1, y1, z1, w * 2.6, w * 3.1, tone, 0.16 * a);
        // La gaine : des tronçons qui filent vers la cible, plus larges là où passe chaque pulsation.
        double n = clamp(Math.ceil(l / 1.7), 8, 60);
        for (int i = 0; i < n; i++) {
            double t = i / n, u = (i + 1) / n, p0 = frac(t * l / 13 - age * 0.16), p1 = frac(u * l / 13 - age * 0.16);
            double k0 = 1 + 0.55 * Math.max(0, 1 - Math.abs(p0 - 0.5) * 6), k1 = 1 + 0.55 * Math.max(0, 1 - Math.abs(p1 - 0.5) * 6), end = Math.min(1, (t * l + 0.5) / 3);
            line(x0 + dx * t, y0 + dy * t, z0 + dz * t, x0 + dx * u, y0 + dy * u, z0 + dz * u, w * 1.25 * k0 * end, w * 1.25 * k1, tone, 0.55 * a);
            line(x0 + dx * t, y0 + dy * t, z0 + dz * t, x0 + dx * u, y0 + dy * u, z0 + dz * u, w * 0.75 * k0 * end, w * 0.75 * k1, hot, 0.7 * a);
        }
        line(x0, y0, z0, x1, y1, z1, w * 0.4, w * 0.42, WHITE, a);
        // Trois rubans tressés autour de lui, qui s'écartent en arrivant.
        for (int s = 0; s < 3; s++) {
            for (int i = 0; i < n; i++) {
                double t = i / n, u = (i + 1) / n, f = i * 0.55 - age * 0.62 + Math.PI * 2 / 3 * s, g = f + 0.55, r0 = w * (0.95 + 0.35 * t), r1 = w * (0.95 + 0.35 * u);
                double p = Math.cos(f) * r0, q = Math.sin(f) * r0, p2 = Math.cos(g) * r1, q2 = Math.sin(g) * r1;
                line(x0 + dx * t + ux * p + vx * q, y0 + dy * t + vy * q, z0 + dz * t + uz * p + vz * q, x0 + dx * u + ux * p2 + vx * q2, y0 + dy * u + vy * q2, z0 + dz * u + uz * p2 + vz * q2, w * 0.13 + 0.05, w * 0.13 + 0.05, s == 0 ? hot : s == 1 ? tone : second, 0.9 * a);
            }
        }
        // Anneaux de choc : des étoiles à huit branches, comme celle de la cour.
        for (int k = 0; k < 4; k++) {
            double t = frac(k / 4.0 + age * 0.05), rr = w * (1.35 + 0.7 * Math.sin(t * Math.PI)), turn = age * 0.08 + k;
            for (int i = 0; i < 8; i++) {
                double f = Math.PI / 4 * i + turn, g = f + Math.PI * 0.75, p = Math.cos(f) * rr, q = Math.sin(f) * rr, p2 = Math.cos(g) * rr, q2 = Math.sin(g) * rr;
                line(x0 + dx * t + ux * p + vx * q, y0 + dy * t + vy * q, z0 + dz * t + uz * p + vz * q, x0 + dx * t + ux * p2 + vx * q2, y0 + dy * t + vy * q2, z0 + dz * t + uz * p2 + vz * q2, 0.12, 0.12, hot, 0.55 * a);
            }
        }
        // Éclairs qui rampent dessus.
        for (int b = 0; b < 2 + (int) Math.round(1.6 * power + over); b++) {
            double e = Math.floor(age / 2 + b * 0.37), from = hash(e * 3.1 + b * 7) * 0.8, px = 0, py = 0, pz = 0;
            for (int j = 0; j <= 6; j++) {
                double t = Math.min(1, from + j * 2.2 / l), f = hash(e * 5 + b * 11 + j) * 6.283, r = w * (j % 6 == 0 ? 0.6 : 1.2 + 1.3 * hash(e + j * 3 + b));
                double qx = x0 + dx * t + (ux * Math.cos(f) + vx * Math.sin(f)) * r, qy = y0 + dy * t + vy * Math.sin(f) * r, qz = z0 + dz * t + (uz * Math.cos(f) + vz * Math.sin(f)) * r;
                if (j > 0) {
                    line(px, py, pz, qx, qy, qz, 0.16, 0.12, WHITE, 0.95 * a);
                    line(px, py, pz, qx, qy, qz, 0.55, 0.45, second, 0.35 * a);
                }
                px = qx;
                py = qy;
                pz = qz;
            }
        }
        // À la gueule : une couronne de lames ouvertes vers l'avant.
        for (int i = 0; i < 12; i++) {
            double f = Math.PI / 6 * i - age * 0.11, c = Math.cos(f), s = Math.sin(f), r = w * 0.7, long1 = w * (i % 2 == 0 ? 2.3 : 1.5) * (0.85 + 0.15 * Math.sin(age * 1.3 + i * 2)), ahead = w * 1.1;
            double bx = x0 + (ux * c + vx * s) * r, by = y0 + vy * s * r, bz = z0 + (uz * c + vz * s) * r;
            shard(bx, by, bz, bx + (ux * c + vx * s) * long1 + ex * ahead, by + vy * s * long1 + ey * ahead, bz + (uz * c + vz * s) * long1 + ez * ahead, w * 0.32, i % 2 == 0 ? tone : second, 0.9 * a);
        }
        cube(x0, y0, z0, w * 0.6, age * 0.2, age * 0.13, hot, 0.5 * a);
        cube(x0, y0, z0, w * 0.38, -age * 0.25, 0.4, WHITE, a);
        // L'impact : gerbe rejetée vers l'arrière, braises qui retombent.
        for (int i = 0; i < 14; i++) {
            double e = Math.floor(age / 2), u = hash(i + e * 13) * 2 - 1, f = hash(i * 3 + e * 7) * 6.283, q = Math.sqrt(1 - u * u), far = w * (1.1 + 1.3 * hash(i + e));
            shard(x1, y1, z1, x1 + Math.cos(f) * q * far - ex * far * 0.5, y1 + u * far - ey * far * 0.5, z1 + Math.sin(f) * q * far - ez * far * 0.5, w * 0.24, i % 2 == 0 ? tone : hot, 0.85 * a);
        }
        for (int i = 0; i < 26; i++) {
            double h1 = hash(i * 3.7), t = frac(h1 + age * (0.05 + 0.03 * hash(i * 1.9))), f = i * 2.39996 + Math.floor(h1 + age * 0.05), out = (2 + 5 * hash(i * 5.3)) * w * 0.7 * t, up = (3 + 5 * hash(i * 7.1)) * w * 0.45 * 4 * t * (1 - t);
            double gx = x1 + Math.cos(f) * out - ex * out * 0.4, gz = z1 + Math.sin(f) * out - ez * out * 0.4;
            dot(gx, y1 + up, gz, (0.5 + 0.25 * w) * (1 - t) + 0.08, i % 3 == 0 ? WHITE : i % 3 == 1 ? hot : second, (1 - t) * a);
        }
        if (!hit) return;
        double gy = near(x1, z1, y1, 3);
        for (int i = 0; i < 9; i++) { // le sol éclate en étoile, et fume de lumière
            double f = Math.PI * 2 / 9 * i + 0.3 * hash(i + Math.floor(age / 5)), c = Math.cos(f), s = Math.sin(f), r = w * (1.6 + 1.2 * hash(i * 2.7 + Math.floor(age / 3)));
            shard(x1 + c * w * 0.6, gy - 0.1, z1 + s * w * 0.6, x1 + c * r, gy + w * (0.8 + 1.4 * hash(i * 4.1 + Math.floor(age / 3))), z1 + s * r, w * 0.36, i % 2 == 0 ? tone : hot, 0.95 * a);
        }
        for (int k = 0; k < 3; k++) {
            double t = frac(k / 3.0 + age * 0.06), rr = w * (1 + 3.6 * t);
            for (int i = 0; i < 20; i++) band(x1, y1, z1, Math.max(0, rr - 0.45), rr, Math.PI / 10 * i, Math.PI / 10 * (i + 0.8), 3, k == 1 ? second : hot, (1 - t) * 0.85 * a);
        }
    }

    // ---- boule de feu : une comète du Chaos, coeur blanc dans une cage d'éclats qui tourne, deux rubans et une longue queue de flammes
    /** (dx, dy, dz) : d'où elle vient, par rapport à elle, longueur 1. */
    public void comet(double x, double y, double z, double dx, double dy, double dz, double size, int rgb, int second, double age, double a) {
        int hot = mix(rgb, 0xFFF0A0, 0.65), dark = mix(rgb, INK, 0.7);
        double h = Math.max(1e-6, Math.sqrt(dx * dx + dz * dz)), ux = -dz / h, uz = dx / h, vx = -uz * dy, vy = uz * dx - ux * dz, vz = ux * dy, tail = size * 7 * clamp(age / 5, 0.1, 1), full = clamp(age / 3, 0.3, 1);
        for (int i = 0; i < 16; i++) { // la queue
            double t = (i + frac(age * 0.9)) / 16, wob = size * 0.55 * t, s = size * (1.35 - 1.15 * t), e = Math.floor(age * 0.9) - i;
            dot(x + dx * tail * t + (hash(e * 3.3) - 0.5) * wob * 2, y + dy * tail * t + (hash(e * 5.1 + 7) - 0.5) * wob * 2, z + dz * tail * t + (hash(e * 7.7 + 3) - 0.5) * wob * 2, s, t < 0.2 ? hot : t < 0.55 ? rgb : t < 0.8 ? second : dark, 0.8 * (1 - t) * a);
        }
        line(x, y, z, x + dx * tail * 1.25, y + dy * tail * 1.25, z + dz * tail * 1.25, size * 1.05, 0, rgb, 0.4 * a);
        line(x, y, z, x + dx * tail * 0.8, y + dy * tail * 0.8, z + dz * tail * 0.8, size * 0.5, 0, WHITE, 0.75 * a);
        for (int s = 0; s < 2; s++) { // deux rubans qui s'enroulent derrière elle
            for (int i = 0; i < 9; i++) {
                double t = i / 9.0, u = (i + 1) / 9.0, f = -i * 0.62 + age * 0.75 + Math.PI * s, g = f - 0.62, r0 = size * (1.05 - 0.55 * t), r1 = size * (1.05 - 0.55 * u), d0 = tail * 0.85 * t, d1 = tail * 0.85 * u;
                line(x + dx * d0 + (ux * Math.cos(f) + vx * Math.sin(f)) * r0, y + dy * d0 + vy * Math.sin(f) * r0, z + dz * d0 + (uz * Math.cos(f) + vz * Math.sin(f)) * r0, x + dx * d1 + (ux * Math.cos(g) + vx * Math.sin(g)) * r1, y + dy * d1 + vy * Math.sin(g) * r1, z + dz * d1 + (uz * Math.cos(g) + vz * Math.sin(g)) * r1, size * 0.2 * (1 - t), size * 0.2 * (1 - u), s == 0 ? hot : second, 0.95 * (1 - t) * a);
            }
        }
        cube(x, y, z, size * 0.62 * full, age * 0.31, age * 0.22, rgb, 0.75 * a);
        cube(x, y, z, size * 0.4 * full, -age * 0.4, 0.5 + age * 0.17, WHITE, a);
        for (int i = 0; i < 6; i++) { // la cage : des éclats d'obsidienne pointés vers l'avant
            double f = Math.PI / 3 * i + age * 0.24, c = Math.cos(f), s = Math.sin(f), r = size * 0.95 * full;
            double bx = x + (ux * c + vx * s) * r + dx * size * 0.7, by = y + vy * s * r + dy * size * 0.7, bz = z + (uz * c + vz * s) * r + dz * size * 0.7;
            shard(bx, by, bz, x + (ux * c + vx * s) * r * 0.45 - dx * size * 1.05, y + vy * s * r * 0.45 - dy * size * 1.05, z + (uz * c + vz * s) * r * 0.45 - dz * size * 1.05, size * 0.34, i % 2 == 0 ? dark : second, 0.95 * a);
        }
    }

    // ---- dernière explosion : le coeur aspire l'énergie de toute la cour, puis tout ressort d'un coup

    /** Jusqu'où est allée la déferlante, de 0 (le centre) à 1 (le bord), t ticks après l'explosion : les dégâts suivent la même règle. */
    public static double front(double t) {
        double k = 1 - clamp(t / 22, 0, 1);
        return 1 - k * k;
    }

    /** L'énergie quitte le sol et monte en spirale vers son coeur (x, y, z) ; gy : hauteur de la cour, p : avancée. */
    public void siphon(double x, double y, double z, double gy, double r, double p, int rgb, double age, double a) {
        int hot = mix(rgb, WHITE, 0.6), dark = mix(rgb, INK, 0.4);
        double rush = 0.014 + 0.012 * p, strong = 0.55 + 0.45 * p;
        for (int i = 0; i < 150; i++) {
            double h = hash(i * 2.9), t = frac(h + age * rush), far = r * (0.25 + 0.75 * Math.sqrt(hash(i * 6.7))), f = i * 2.39996;
            double fade = Math.min(1, t * 6) * Math.min(1, (1 - t) * 6) * strong * a, px = 0, py = 0, pz = 0;
            for (int k = 0; k < 5; k++) {
                double u = clamp(t - k * 0.045, 0, 1), d = far * (1 - u) * (1 - 0.35 * u), g = f + u * 2.6, up = Math.pow(u, 1.3);
                double qx = x + Math.cos(g) * d, qz = z + Math.sin(g) * d, qy = gy + 0.4 + (y - gy) * up;
                if (k > 0) line(px, py, pz, qx, qy, qz, 1.15 - k * 0.2, 0.95 - k * 0.2, k == 1 ? hot : i % 3 == 0 ? dark : rgb, fade * (1.1 - k * 0.2));
                px = qx;
                py = qy;
                pz = qz;
            }
        }
        for (int k = 0; k < 4; k++) { // cercles qui se resserrent sous lui
            double t = frac(k / 4.0 + age * rush * 1.3), rr = r * (1 - t) * (1 - t);
            if (rr < 1.5) continue;
            for (int i = 0; i < 48; i++) band(x, gy, z, Math.max(0, rr - 0.5 - 0.5 * p), rr, Math.PI * 2 * i / 48, Math.PI * 2 * (i + 0.8) / 48, 1.5, k % 2 == 0 ? hot : rgb, Math.min(1, t * 4) * strong * 0.8 * a);
        }
    }

    /** Une couche ronde de la boule : pâle de face, lumineuse sur les bords, avec des plaques qui s'allument. */
    void shell(double x, double y, double z, double r, double turn, double age, int rgb, int hot, double face, double rim, double a) {
        int around = 32, up = 18;
        double vx = cx - x, vy = cy - y, vz = cz - z, l = Math.max(1e-6, Math.sqrt(vx * vx + vy * vy + vz * vz));
        for (int j = 0; j < up; j++) {
            double v0 = Math.PI * j / up - Math.PI / 2, v1 = Math.PI * (j + 1) / up - Math.PI / 2, c0 = Math.cos(v0) * r, c1 = Math.cos(v1) * r, y0 = y + Math.sin(v0) * r, y1 = y + Math.sin(v1) * r, vm = (v0 + v1) / 2;
            for (int i = 0; i < around; i++) {
                double f = Math.PI * 2 * i / around + turn, g = f + Math.PI * 2 / around, m = (f + g) / 2;
                double look = Math.abs(Math.cos(vm) * Math.cos(m) * vx + Math.sin(vm) * vy + Math.cos(vm) * Math.sin(m) * vz) / l, edge = (1 - look) * (1 - look);
                double live = 0.5 + 0.5 * Math.sin(i * 0.79 + Math.sin(j * 0.9 + age * 0.06) * 2.2 + j * 0.7 - age * 0.16);
                quad(x + Math.cos(f) * c0, y0, z + Math.sin(f) * c0, x + Math.cos(g) * c0, y0, z + Math.sin(g) * c0, x + Math.cos(g) * c1, y1, z + Math.sin(g) * c1, x + Math.cos(f) * c1, y1, z + Math.sin(f) * c1, mix(rgb, hot, live * live * live), (face + (rim - face) * edge + 0.16 * live * live) * a);
            }
        }
    }

    /** Hauteur de la boule par rapport à lui, t ticks après le début de l'agonie : il se referme autour d'elle, puis la porte contre son coeur. */
    public static double cradle(double t, double bloom) {
        return 2.3 - 7.6 * smooth(t / 30) + 10.2 * smooth((t - bloom + 2) / 20);
    }

    /** La boule d'énergie : elle grossit sans s'arrêter autour de son coeur, de r0 à r1, jusqu'à l'explosion. */
    public void ball(double x, double y, double z, double r0, double r1, double p, int rgb, int end, double age, double a) {
        int tone = mix(rgb, end, p), hot = mix(tone, 0xFFE9A8, 0.6);
        double r = (r0 + (r1 - r0) * Math.pow(p, 0.72)) * (1 + (0.015 + 0.02 * p) * Math.sin(age * (0.5 + 0.5 * p)));
        shell(x, y, z, r * 0.42, age * 0.09, age * 1.7, mix(hot, WHITE, 0.6), WHITE, 0.95, 0.95, a);
        shell(x, y, z, r * 0.7, -age * 0.05, age * 1.3, hot, WHITE, 0.3, 0.65, a);
        shell(x, y, z, r, age * 0.03, age, tone, hot, 0.36 + 0.24 * p, 0.92, a);
        for (int k = 0; k < 4; k++) { // rubans qui courent à sa surface
            double tilt = 0.5 + 0.7 * k, yaw = age * (k % 2 == 0 ? 0.035 : -0.028) + k * 1.4, rr = r * 1.03, w = 0.12 + r * 0.035;
            for (int i = 0; i < 26; i++) {
                double f = i * 0.12 + age * (0.14 + 0.02 * k), g = f + 0.12, ax = Math.cos(f) * rr, az = Math.sin(f) * rr, bx = Math.cos(g) * rr, bz = Math.sin(g) * rr;
                double ay = az * Math.sin(tilt), by = bz * Math.sin(tilt), aw = az * Math.cos(tilt), bw = bz * Math.cos(tilt), thin = i / 26.0;
                line(x + ax * Math.cos(yaw) - aw * Math.sin(yaw), y + ay, z + ax * Math.sin(yaw) + aw * Math.cos(yaw), x + bx * Math.cos(yaw) - bw * Math.sin(yaw), y + by, z + bx * Math.sin(yaw) + bw * Math.cos(yaw), w * thin, w * (i + 1) / 26.0, i > 21 ? WHITE : hot, (0.25 + 0.7 * thin) * a);
            }
        }
        for (int i = 0; i < 40; i++) { // poussières de lumière avalées
            double h = hash(i * 3.7), t = frac(h + age * 0.04), u = hash(i * 6.1) * 2 - 1, f = hash(i * 1.3) * 6.283 + t * 1.4, s = Math.sqrt(1 - u * u), d = r * (1 + 0.9 * (1 - t));
            dot(x + Math.cos(f) * s * d, y + u * d, z + Math.sin(f) * s * d, 0.2 + r * 0.03, i % 2 == 0 ? hot : tone, Math.min(1, t * 3) * a);
        }
    }

    /**
     * La déferlante : l'éclair, des lances de lumière qui frappent la cour, une coupole d'énergie qui enfle jusqu'au bord, un mur qui roule au sol,
     * puis des geysers et des braises partout où elle est passée.
     */
    public void nova(double x, double y, double z, double gy, double r, double t, int rgb, int second, double a) {
        int hot = mix(rgb, WHITE, 0.65), pale = mix(second, WHITE, 0.55), dark = mix(rgb, INK, 0.5);
        double k = front(t), rr = r * k, high = y - gy;
        // L'éclair au coeur.
        double flash = clamp(1 - t / 12, 0, 1), core = 4 + 11 * smooth(t / 6);
        if (flash > 0) {
            cube(x, y, z, core, 0.6 + t * 0.09, 0.5 + t * 0.05, rgb, 0.5 * flash * a);
            cube(x, y, z, core * 0.68, 1.9 - t * 0.12, 0.9, hot, 0.75 * flash * a);
            cube(x, y, z, core * 0.4, t * 0.2, 0.4, WHITE, Math.min(1, flash * 1.6) * a);
            for (int i = 0; i < 54; i++) { // éclats projetés dans toutes les directions
                double u = hash(i * 1.7) * 2 - 1, f = i * 2.39996, h = Math.sqrt(1 - u * u), l1 = r * 0.85 * k * (0.6 + 0.5 * hash(i * 5.1)), l0 = l1 * 0.45, ey = Math.max(gy + 0.3, y + u * l1);
                shard(x + Math.cos(f) * h * l0, y + u * l0 < gy ? gy + 0.3 : y + u * l0, z + Math.sin(f) * h * l0, x + Math.cos(f) * h * l1, ey, z + Math.sin(f) * h * l1, 1.9 * flash + 0.3, i % 3 == 0 ? pale : i % 3 == 1 ? hot : rgb, flash * a);
            }
        }
        // Les lances : du coeur jusqu'au front, elles balaient la cour vers l'extérieur.
        double lance = clamp((26 - t) / 14, 0, 1);
        if (lance > 0) {
            for (int i = 0; i < 28; i++) {
                double f = Math.PI * 2 * (i + 0.5 * hash(i * 3.3)) / 28 + t * 0.012 * (i % 2 == 0 ? 1 : -1), d = Math.max(1.5, rr * (i % 2 == 0 ? 1 : 0.62)), px = x + Math.cos(f) * d, pz = z + Math.sin(f) * d, py = near(px, pz, gy, 6);
                double w = (i % 2 == 0 ? 1.5 : 1) * (0.4 + 0.6 * lance);
                line(x, y, z, px, py, pz, w * 1.5, w * 2.4, i % 2 == 0 ? rgb : second, 0.28 * lance * a);
                line(x, y, z, px, py, pz, w * 0.5, w * 0.8, i % 2 == 0 ? hot : pale, 0.9 * lance * a);
                if (t < 22) burst(px, py + 0.4, pz, 2.6, 5, i % 2 == 0 ? rgb : second, t + i * 5, 0.9 * lance * a);
            }
        }
        // La coupole : des plaques d'énergie, d'abord autour de lui, puis posée sur toute la cour.
        double shell = clamp((36 - t) / 22, 0, 1), sink = y - high * smooth(k * 1.05), tall = Math.max(core * 0.9, r * 0.72 * k);
        if (shell > 0 && t > 1) {
            int across = 40, up = 9;
            for (int j = 0; j < up; j++) {
                double v0 = Math.PI / 2 * j / up, v1 = Math.PI / 2 * (j + 1) / up, c0 = Math.cos(v0) * rr, c1 = Math.cos(v1) * rr, y0 = sink + Math.sin(v0) * tall, y1 = sink + Math.sin(v1) * tall;
                for (int i = 0; i < across; i++) {
                    double f = Math.PI * 2 * (i + (j % 2) * 0.5) / across + t * 0.01, g = f + Math.PI * 2 / across, h = hash(i * 7.1 + j * 31), live = h + 0.35 * Math.sin(t * 0.7 + i * 1.3 + j * 2.1);
                    double glow = (live > 0.95 ? 0.62 : live > 0.55 ? 0.34 : 0.16) * shell * (1 - 0.45 * j / up) * a;
                    int tone = live > 0.95 ? pale : live > 0.55 ? rgb : (i + j) % 2 == 0 ? second : rgb;
                    double x00 = x + Math.cos(f) * c0, z00 = z + Math.sin(f) * c0, x10 = x + Math.cos(g) * c0, z10 = z + Math.sin(g) * c0, x01 = x + Math.cos(f) * c1, z01 = z + Math.sin(f) * c1, x11 = x + Math.cos(g) * c1, z11 = z + Math.sin(g) * c1;
                    quad(x00, y0, z00, x10, y0, z10, x11, y1, z11, x01, y1, z01, tone, glow);
                    if (live > 0.7) line(x00, y0, z00, x01, y1, z01, 0.35, 0.25, hot, 0.85 * shell * a);
                    if (j % 3 == 0) line(x00, y0, z00, x10, y0, z10, 0.4, 0.4, j == 0 ? WHITE : hot, 0.8 * shell * a);
                }
            }
        }
        // Le mur qui roule : trois vagues l'une derrière l'autre, la première jusqu'au bord, puis elle meurt un peu plus loin.
        for (int w = 0; w < 3; w++) {
            double s = t - w * 8, q = front(s);
            if (s < 0 || s > 34) continue;
            double d = r * q + Math.max(0, s - 22) * 0.9, power = (w == 0 ? 1 : w == 1 ? 0.7 : 0.45) * clamp((34 - s) / 12, 0, 1), wall = (w == 0 ? 11 : w == 1 ? 6.5 : 4) * (1 - 0.45 * q) * power;
            int n = (int) clamp(Math.floor(d * 6.283 / 1.7), 16, 150);
            for (int i = 0; i < n; i++) {
                double f = Math.PI * 2 * i / n, g = Math.PI * 2 * (i + 1) / n, h = hash(i * 4.7 + w * 19), jag = 0.7 + 0.6 * hash(i * 2.3 + Math.floor(t / 2) * 7 + w);
                double ax = x + Math.cos(f) * d, az = z + Math.sin(f) * d, bx = x + Math.cos(g) * d, bz = z + Math.sin(g) * d, ay = near(ax, az, gy, 8), by = near(bx, bz, gy, 8);
                if (Math.abs(ay - by) > 4) continue;
                for (int b = 0; b < 3; b++) { // plus il monte, plus il s'efface
                    double h0 = wall * jag * b / 3, h1 = wall * jag * (b + 1) / 3, lean = 1 - 0.035 * (b + 1);
                    quad(ax, ay + h0, az, bx, by + h0, bz, x + (bx - x) * lean, by + h1, z + (bz - z) * lean, x + (ax - x) * lean, ay + h1, z + (az - z) * lean, b == 0 ? hot : w == 1 ? second : rgb, (b == 0 ? 0.75 : b == 1 ? 0.45 : 0.2) * power * a);
                }
                if (i % 2 == 0) shard(ax, ay - 0.3, az, ax + Math.cos(f) * (1.6 + h), ay + wall * (0.5 + 0.9 * h), az + Math.sin(f) * (1.6 + h), 1.1 * power + 0.2, h > 0.5 ? hot : rgb, power * a);
                band(x, gy, z, Math.max(0, d - 1.1), d + 0.2, f, g, 8, WHITE, 0.9 * power * a);
                band(x, gy, z, Math.max(0, d - 5), Math.max(0, d - 1.1), f, g, 8, w == 1 ? second : rgb, 0.5 * power * a);
            }
        }
        // Le sol brûle là où elle est passée, et refroidit du centre au bord.
        for (int i = 0; i < 12; i++) {
            double r0 = r * i / 12, r1 = r * (i + 1) / 12, since = t - 22 * (1 - Math.sqrt(1 - Math.min(1, r1 / r)));
            if (since < 0) continue;
            double heat = clamp(1 - since / (34 + 14.0 * i / 12), 0, 1);
            if (heat <= 0) continue;
            int n = 14 + i * 7;
            for (int j = 0; j < n; j++) {
                double h = hash(i * 13.7 + j * 3.1), f = Math.PI * 2 * j / n + i * 0.37, on = heat * (0.55 + 0.45 * Math.sin(t * 0.5 + h * 20));
                if (h > 0.78) continue;
                band(x, gy, z, r0 + 0.15, r1 - 0.15, f, f + Math.PI * 2 / n * 0.92, 2.5, heat > 0.7 ? hot : heat > 0.35 ? (h > 0.5 ? second : rgb) : dark, 0.6 * on * a);
            }
        }
        // Des geysers d'éclats jaillissent derrière le front.
        for (int i = 0; i < 70; i++) {
            double d = r * Math.sqrt(hash(i * 8.3)) * 0.97, f = i * 2.39996 + 0.5, born = 22 * (1 - Math.sqrt(1 - Math.min(1, d / r))) + 1 + 12 * hash(i * 1.9), u = (t - born) / 16;
            if (u <= 0 || u >= 1) continue;
            double px = x + Math.cos(f) * d, pz = z + Math.sin(f) * d, py = near(px, pz, gy, 6), top = (5 + 8 * hash(i * 4.4)) * 4 * u * (1 - u);
            for (int s = 0; s < 4; s++) {
                double g = f + s * 1.571 + i, out = 0.8 + 1.6 * u;
                shard(px, py - 0.3, pz, px + Math.cos(g) * out, py + top * (1 - 0.18 * s), pz + Math.sin(g) * out, 0.9, s == 0 ? hot : i % 2 == 0 ? rgb : second, (1 - u * u) * a);
            }
        }
        // Les braises retombent longtemps après.
        for (int i = 0; i < 190; i++) {
            double h = hash(i * 3.9), d = r * 1.05 * Math.sqrt(hash(i * 7.7)), born = 6 + 22 * hash(i * 2.1), s = t - born, life = 34 + 34 * h;
            if (s < 0 || s > life) continue;
            double f = i * 2.39996 + s * 0.012, u = s / life;
            dot(x + Math.cos(f) * d, gy + 1 + (16 + 10 * h) * Math.sin(Math.PI * Math.min(1, 0.25 + u * 0.75)) * (0.4 + 0.6 * h), z + Math.sin(f) * d, 0.55 * (1 - u) + 0.12, i % 3 == 0 ? pale : i % 3 == 1 ? hot : rgb, (1 - u) * a);
        }
    }
}
