package fr.chaostemple.fx;

import java.util.ArrayList;
import java.util.List;

/**
 * Le trou dans le ciel, tel qu'on le voit d'un endroit donné. Ce qui se trouve derrière le ciel n'apparaît que par ce trou :
 * chaque face est découpée au bord, sans rien demander à la carte graphique, donc pareil avec ou sans shaders.
 */
public final class SkyHole {
    /** Reçoit une face découpée : n sommets, chacun fait des mêmes nombres qu'à l'entrée (la place d'abord). */
    public interface Sink {
        void face(double[][] corners, int n);
    }

    /** Juste sous le ciel : ce qui est plus bas est devant, on le voit toujours. */
    private static final double SKIN = -0.1;

    private final double camX, camY, camZ;
    private final boolean above;
    /** Morceaux convexes du trou : pour chacun, ses bords vus de la caméra (a, b, c : ce qui est dedans est positif), et le cercle qui l'entoure. */
    private final List<double[]> pieces = new ArrayList<>();
    private double inner;
    /** La voûte n'est pas plate : de combien une projection sur le plan peut se tromper, vu d'ici. */
    private double slack;
    private double[][] in = new double[24][], out = new double[24][];

    /** Toutes les places sont relatives au milieu du trou ; la caméra aussi. */
    public SkyHole(double camX, double camY, double camZ, double age) {
        this.camX = camX;
        this.camY = camY;
        this.camZ = camZ;
        above = camY >= SKIN;
        if (above) return;
        double deep = 0.3 - Fx.skyY(0, age) - Math.min(0, Fx.skyY(Fx.skyR(3, 0), age));
        slack = deep * (Math.hypot(camX, camZ) + 26) / Math.max(4, -camY);
        int whole = 0;
        while (whole < Fx.RINGS && full(whole, age)) whole++;
        if (whole > 0) {
            inner = 1e9;
            for (int j = 0; j < Fx.SECTORS; j++) {
                double[] a = corner(whole, j, age), b = corner(whole, j + 1, age);
                double l = Math.hypot(b[0] - a[0], b[2] - a[2]);
                inner = Math.min(inner, Math.abs(a[0] * b[2] - a[2] * b[0]) / Math.max(1e-6, l));
                piece(new double[]{0, Fx.skyY(0, age), 0}, a, b);
            }
        }
        for (int i = whole; i < Fx.RINGS; i++) for (int j = 0; j < Fx.SECTORS; j++) {
            if (!Fx.skyOpen(i, j, age)) continue;
            if (i == 0) piece(new double[]{0, Fx.skyY(0, age), 0}, corner(1, j, age), corner(1, j + 1, age));
            else piece(corner(i, j, age), corner(i + 1, j, age), corner(i + 1, j + 1, age), corner(i, j + 1, age));
        }
    }

    private static boolean full(int i, double age) {
        for (int j = 0; j < Fx.SECTORS; j++) if (!Fx.skyOpen(i, j, age)) return false;
        return true;
    }

    private static double[] corner(int i, int j, double age) {
        double r = Fx.skyR(i, j), a = Fx.skyA(i, j);
        return new double[]{Math.cos(a) * r, Fx.skyY(r, age), Math.sin(a) * r};
    }

    private void piece(double[]... corners) {
        int n = corners.length;
        double mx = 0, my = 0, mz = 0, far = 0;
        for (double[] c : corners) {
            mx += c[0] / n;
            my += c[1] / n;
            mz += c[2] / n;
        }
        for (double[] c : corners) far = Math.max(far, Math.hypot(c[0] - mx, c[2] - mz));
        double[] p = new double[3 + n * 3];
        p[0] = mx;
        p[1] = mz;
        p[2] = far;
        for (int k = 0; k < n; k++) {
            double[] a = corners[k], b = corners[(k + 1) % n];
            double ax = a[0] - camX, ay = a[1] - camY, az = a[2] - camZ, bx = b[0] - camX, by = b[1] - camY, bz = b[2] - camZ;
            double nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
            double side = nx * (mx - camX) + ny * (my - camY) + nz * (mz - camZ), turn = side < 0 ? -1 : 1;
            p[3 + k * 3] = nx * turn;
            p[4 + k * 3] = ny * turn;
            p[5 + k * 3] = nz * turn;
        }
        pieces.add(p);
    }

    /** Vrai si rien n'est à découper entre ces deux hauteurs : tout est sous le ciel. */
    public static boolean under(double top) {
        return top < SKIN;
    }

    /** Découpe une face convexe. Les sommets peuvent porter d'autres nombres après leur place : ils sont partagés de la même façon. */
    public void cut(double[][] face, int n, Sink sink) {
        double low = 1e9, high = -1e9;
        for (int k = 0; k < n; k++) {
            low = Math.min(low, face[k][1]);
            high = Math.max(high, face[k][1]);
        }
        if (high <= SKIN) {
            sink.face(face, n);
            return;
        }
        if (low < SKIN) {
            int m = clip(face, n, 0, -1, 0, SKIN);
            if (m >= 3) sink.face(out, m);
        }
        if (above) return;
        double[][] over = face;
        int c = n;
        if (low < SKIN) {
            c = clip(face, n, 0, 1, 0, -SKIN);
            if (c < 3) return;
            over = new double[c][];
            for (int k = 0; k < c; k++) over[k] = out[k];
        }
        // Où la face se projette sur le ciel : la plupart sont en plein dans le trou, ou tout à fait dehors.
        double most = 0, x0 = 1e9, x1 = -1e9, z0 = 1e9, z1 = -1e9;
        for (int k = 0; k < c; k++) {
            double s = -camY / (over[k][1] - camY), x = camX + s * (over[k][0] - camX), z = camZ + s * (over[k][2] - camZ);
            most = Math.max(most, Math.hypot(x, z));
            x0 = Math.min(x0, x);
            x1 = Math.max(x1, x);
            z0 = Math.min(z0, z);
            z1 = Math.max(z1, z);
        }
        if (most < inner - 0.6 - slack) {
            sink.face(over, c);
            return;
        }
        for (double[] p : pieces) {
            double reach = p[2] + 1 + slack;
            if (p[0] + reach < x0 || p[0] - reach > x1 || p[1] + reach < z0 || p[1] - reach > z1) continue;
            double[][] now = over;
            int m = c;
            for (int k = 3; k < p.length && m >= 3; k += 3) {
                m = clip(now, m, p[k], p[k + 1], p[k + 2], -(p[k] * camX + p[k + 1] * camY + p[k + 2] * camZ));
                now = out;
            }
            if (m >= 3) sink.face(now, m);
        }
    }

    /** Garde ce qui est du bon côté du plan ; résultat dans out. */
    private int clip(double[][] face, int n, double a, double b, double c, double d) {
        int m = 0;
        double[][] to = face == out ? in : out;
        for (int k = 0; k < n; k++) {
            double[] p = face[k], q = face[(k + 1) % n];
            double u = a * p[0] + b * p[1] + c * p[2] + d, v = a * q[0] + b * q[1] + c * q[2] + d;
            if (u >= 0) to[m++] = p;
            if (u > 0 && v < 0 || u < 0 && v > 0) {
                double t = u / (u - v);
                double[] r = new double[p.length];
                for (int i = 0; i < r.length; i++) r[i] = p[i] + (q[i] - p[i]) * t;
                to[m++] = r;
            }
            if (m >= to.length - 2) break;
        }
        if (to != out) {
            in = out;
            out = to;
        }
        return m;
    }
}
