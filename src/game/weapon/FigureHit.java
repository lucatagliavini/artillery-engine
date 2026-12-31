package game.weapon;

import ecs.Entity;
import ecs.World;
import ecs.components.CharacterComponent;
import ecs.components.CharacterComponent.State;
import ecs.components.CircleColliderComponent;
import ecs.components.TransformComponent;
import math.Vector2D;

/**********************************************************************************************
 * Dove un colpo incontra la figura di un personaggio. Il cerchio di collisione sta ai piedi e copre solo il fondo della
 * figura: per i colpi vale una capsula dello stesso raggio, dai piedi alla testa. Solo calcolo.
 */
public final class FigureHit {

    /** Altezza da abbassato rispetto a quella in piedi. */
    private static final double CROUCHED = 0.6;

    /**
     * Personaggio colpito.
     * @param distance strada fatta dal colpo fino alla figura (px)
     */
    public record Target(Entity character, double distance) {
    }


    private FigureHit() {
    }

    /**
     * Primo personaggio lungo il segmento, escluso mSkip; null se nessuno.
     * @param dx direzione unitaria, con dy
     * @param fRadius raggio del colpo (0 = proiettile puntiforme)
     * @param fHeight altezza di un personaggio in piedi (px)
     */
    public static Target first(World w, Entity mSkip, double x, double y, double dx, double dy, double fMaxDist, double fRadius, double fHeight) {
        Target[] mBest = {null};
        w.view(CharacterComponent.class, TransformComponent.class).forEach((e, c, t) -> {
            if (e.equals(mSkip)) return;
            double d = distance(w, e, c, t.vPosition, x, y, dx, dy, fMaxDist, fRadius, fHeight);
            if (d <= fMaxDist && (mBest[0] == null || d < mBest[0].distance())) mBest[0] = new Target(e, d);
        });
        return mBest[0];
    }

    /** Vero se il cerchio di centro (x, y) tocca la figura; false se il personaggio non c'e' piu'. */
    public static boolean touches(World w, Entity e, double x, double y, double fRadius, double fHeight) {
        if (!w.isAlive(e)) return false;
        return distance(w, e, w.getComponent(e, CharacterComponent.class), w.getComponent(e, TransformComponent.class).vPosition,
                x, y, 0, 1, 0, fRadius, fHeight) == 0;
    }

    private static double distance(World w, Entity e, CharacterComponent c, Vector2D vPos, double x, double y, double dx, double dy,
                                   double fMaxDist, double fRadius, double fHeight) {
        double r = w.getComponent(e, CircleColliderComponent.class).fRadius;
        return distance(x, y, dx, dy, vPos.getX(), vPos.getY() + 2 * r - tall(c, r, fHeight), vPos.getY(), r + fRadius, fMaxDist);
    }

    /** Altezza attuale della figura (px). Chi e' sbalzato e' raggomitolato o disteso: resta il cerchio. */
    private static double tall(CharacterComponent c, double r, double fHeight) {
        return c.state == State.BLOWN ? 2 * r : Math.max(2 * r, c.bCrouched ? CROUCHED * fHeight : fHeight);
    }

    /** Altezza di un punto sulla figura, da 0 (piedi) a 1 (cima della testa); NaN se e' sbalzato, perche' li' non ci sono zone. */
    public static double heightAt(World w, Entity e, double y, double fHeight) {
        CharacterComponent c = w.getComponent(e, CharacterComponent.class);
        if (c.state == State.BLOWN) return Double.NaN;
        double r = w.getComponent(e, CircleColliderComponent.class).fRadius;
        double fFeet = w.getComponent(e, TransformComponent.class).vPosition.getY() + r;
        return Math.max(0, Math.min(1, (fFeet - y) / tall(c, r, fHeight)));
    }

    /** Distanza di un punto dal bordo della figura (px); 0 se e' dentro. */
    public static double gap(World w, Entity e, double x, double y, double fHeight) {
        Vector2D vPos = w.getComponent(e, TransformComponent.class).vPosition;
        double r = w.getComponent(e, CircleColliderComponent.class).fRadius;
        double fTop = vPos.getY() + 2 * r - tall(w.getComponent(e, CharacterComponent.class), r, fHeight);
        return Math.max(0, Math.hypot(x - vPos.getX(), y - Math.max(fTop, Math.min(vPos.getY(), y))) - r);
    }

    /**
     * Strada dal punto (x, y) alla capsula verticale di asse fX da fTop a fBottom e raggio r; 0 se il punto e' dentro,
     * POSITIVE_INFINITY se non la incontra entro fMaxDist.
     */
    public static double distance(double x, double y, double dx, double dy, double fX, double fTop, double fBottom, double r, double fMaxDist) {
        double fNearY = Math.max(fTop, Math.min(fBottom, y));
        if (Math.hypot(x - fX, y - fNearY) <= r) return 0.0;
        double fBest = Math.min(circle(x - fX, y - fTop, dx, dy, r), circle(x - fX, y - fBottom, dx, dy, r));
        if (dx != 0) {
            // Fianco da cui arriva il colpo.
            double t = (fX - Math.signum(dx) * r - x) / dx, fSideY = y + t * dy;
            if (t >= 0 && fSideY >= fTop && fSideY <= fBottom) fBest = Math.min(fBest, t);
        }
        return fBest <= fMaxDist ? fBest : Double.POSITIVE_INFINITY;
    }

    /** Ingresso nel cerchio centrato nell'origine, partendo da fuori. */
    private static double circle(double x, double y, double dx, double dy, double r) {
        double b = x * dx + y * dy, fDisc = b * b - (x * x + y * y - r * r);
        if (fDisc < 0 || b > 0) return Double.POSITIVE_INFINITY;
        return -b - Math.sqrt(fDisc);
    }
}
