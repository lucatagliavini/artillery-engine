import java.nio.file.Path;
import java.util.Random;
/** Disegna resources/climates/foglie/foglie.png (3x3, bianco su nero). Uso: java -cp out/build docs/assets/DisegnaFoglie.java <file.png> */
public class DisegnaFoglie {
    public static void main(String[] a) throws Exception {
        int c = 128, n = 3 * c, ss = 4; int[] p = new int[n * n]; Random r = new Random(5);
        for (int k = 0; k < 9; k++) {
            double len = 50 + r.nextDouble() * 8, wid = 15 + r.nextDouble() * 11, bend = (r.nextDouble() - .5) * 26, tip = .85 + r.nextDouble() * .5, curl = k % 3 == 2 ? .55 : 1;
            for (int y = 0; y < c; y++) for (int x = 0; x < c; x++) {
                double sum = 0;
                for (int s = 0; s < ss * ss; s++) {
                    double u = (x + (s % ss + .5) / ss - c / 2.0) / len, v = y + (s / ss + .5) / ss - c / 2.0 - bend * (u * u - .4);
                    if (u < -1.12 || u > 1) continue;
                    if (u < -.85) { if (Math.abs(v) < 2.6) sum += .5; continue; }
                    double t = (u + .85) / 1.85, h = wid * Math.pow(Math.sin(Math.PI * Math.pow(t, tip)), .8);
                    double hv = v < 0 ? h * curl : h;
                    if (Math.abs(v) > hv) continue;
                    double shade = v < 0 ? 1 : .8;
                    if (Math.abs(v) < 2.2 * (1.2 - t)) shade = .5;
                    else if (Math.abs(((u * len - Math.abs(v) * .8) % 13 + 13) % 13) < 1.8) shade *= .72;
                    sum += shade;
                }
                int g = (int) Math.round(255 * sum / (ss * ss));
                p[(k / 3 * c + y) * n + k % 3 * c + x] = 0xFF000000 | g << 16 | g << 8 | g;
            }
        }
        core.debug.PngWriter.write(Path.of(a[0]), n, n, p);
    }
}
