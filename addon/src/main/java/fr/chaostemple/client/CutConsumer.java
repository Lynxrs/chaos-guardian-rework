package fr.chaostemple.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.chaostemple.fx.SkyHole;
import net.minecraft.util.FastColor;

/** Reçoit les faces du Gardien, ne laisse passer que ce qu'on en voit par le trou du ciel. */
final class CutConsumer implements VertexConsumer {
    private final VertexConsumer out;
    private final SkyHole hole;
    /** Des sommets (vus de la caméra) au milieu du trou. */
    private final double x, y, z;
    private final double[][] face = new double[4][5];
    private int n, colour, overlay, light;
    private float nx, ny, nz;

    CutConsumer(VertexConsumer out, SkyHole hole, double x, double y, double z) {
        this.out = out;
        this.hole = hole;
        this.x = x;
        this.y = y;
        this.z = z;
    }

    @Override
    public void addVertex(float px, float py, float pz, int colour, float u, float v, int overlay, int light, float nx, float ny, float nz) {
        double[] c = new double[]{px + x, py + y, pz + z, u, v};
        face[n++] = c;
        if (n < 4) return;
        n = 0;
        this.colour = colour;
        this.overlay = overlay;
        this.light = light;
        this.nx = nx;
        this.ny = ny;
        this.nz = nz;
        hole.cut(face, 4, this::emit);
    }

    private void emit(double[][] c, int count) {
        for (int k = 1; k + 1 < count; k += 2) { // en éventail, deux triangles par face
            corner(c[0]);
            corner(c[k]);
            corner(c[k + 1]);
            corner(c[Math.min(k + 2, count - 1)]);
        }
    }

    private void corner(double[] c) {
        out.addVertex((float) (c[0] - x), (float) (c[1] - y), (float) (c[2] - z), colour, (float) c[3], (float) c[4], overlay, light, nx, ny, nz);
    }

    // Le modèle envoie toujours ses sommets d'un bloc (ci-dessus) ; le détail, sommet par sommet, ne sert qu'à d'autres mods.
    private double sx, sy, sz, su, sv;
    private int sc = -1, so, sl;

    @Override
    public VertexConsumer addVertex(float px, float py, float pz) {
        sx = px;
        sy = py;
        sz = pz;
        return this;
    }

    @Override
    public VertexConsumer setColor(int r, int g, int b, int a) {
        sc = FastColor.ARGB32.color(a, r, g, b);
        return this;
    }

    @Override
    public VertexConsumer setUv(float u, float v) {
        su = u;
        sv = v;
        return this;
    }

    @Override
    public VertexConsumer setUv1(int u, int v) {
        so = u | v << 16;
        return this;
    }

    @Override
    public VertexConsumer setUv2(int u, int v) {
        sl = u | v << 16;
        return this;
    }

    @Override
    public VertexConsumer setNormal(float a, float b, float c) {
        addVertex((float) sx, (float) sy, (float) sz, sc, (float) su, (float) sv, so, sl, a, b, c);
        return this;
    }
}
