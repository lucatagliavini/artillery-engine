package game;

import core.config.CharacterSettings;
import core.config.CharacterSheet;
import ecs.Entity;
import ecs.World;
import ecs.components.AircraftComponent;
import ecs.components.BounceComponent;
import ecs.components.CharacterComponent;
import ecs.components.CircleColliderComponent;
import ecs.components.DebrisComponent;
import ecs.components.GravityComponent;
import ecs.components.LifetimeComponent;
import ecs.components.MassComponent;
import ecs.components.ProjectileComponent;
import ecs.components.RenderLayer;
import ecs.components.ShapeRenderComponent;
import ecs.components.SleepComponent;
import ecs.components.TransformComponent;
import ecs.components.VelocityComponent;
import ecs.components.WaterBodyComponent;
import ecs.components.WindAffectedComponent;
import game.weapon.WeaponDef;
import math.Vector2D;
import math.shape.Circle;
import math.shape.Polygon;

import java.util.SplittableRandom;

/** Crea i corpi fisici della partita componendo le entity. */
public final class Bodies {

    /** Raggio (px) e massa relativa di un personaggio: riferimento per la massa delle sfere. */
    public static final double CHARACTER_RADIUS = 11.0;
    public static final double CHARACTER_MASS = 4.0;
    /** Raggio (px) di un proiettile e colore del disegno provvisorio. */
    public static final double PROJECTILE_RADIUS = 4.0;
    private static final int PROJECTILE_COLOR = 0xFF2B2B33;
    /** Mezza lunghezza (px) di un aereo e colore del disegno provvisorio. */
    public static final double AIRCRAFT_HALF = 60.0;
    private static final int AIRCRAFT_COLOR = 0xFF5A6472;
    /** Massa relativa di una scheggia. */
    private static final double DEBRIS_MASS = 0.3;
    /** Rotazione massima di una scheggia in aria, oltre a quella data dal moto (rad/s). */
    private static final double MAX_SPIN = 12.0;


    private Bodies() {
    }

    /** Sfera ferma che rimbalza, affonda e si addormenta; massa proporzionale all'area. */
    public static Entity sphere(World w, double x, double y, double r, int argb) {
        double fRatio = r / CHARACTER_RADIUS;
        Entity e = body(w, x, y, 0, 0, r, CHARACTER_MASS * fRatio * fRatio, new BounceComponent(0.35, 1.0, -1));
        return shape(w, e, r, argb, RenderLayer.PROJECTILE);
    }

    /** Personaggio in caduta; la stazza ne cambia la massa, quindi quanto lo spingono le esplosioni. */
    public static Entity character(World w, double x, double y, CharacterSheet mSheet, int nTeam, CharacterSettings mSettings) {
        Entity e = body(w, x, y, 0, 0, CHARACTER_RADIUS,
                CharacterSheet.scaled(CHARACTER_MASS, mSheet.bulk(), mSettings.statStep()), new BounceComponent(0.0, 1.0, -1));
        w.addComponent(e, new CharacterComponent(mSheet, nTeam));
        return e;
    }

    /** Manichino: fa le veci di un personaggio nelle prove di fisica. */
    public static Entity dummy(World w, double x, double y) {
        Entity e = body(w, x, y, 0, 0, CHARACTER_RADIUS, CHARACTER_MASS, new BounceComponent(0.35, 1.0, -1));
        return shape(w, e, CHARACTER_RADIUS, 0xFFFFFFFF, RenderLayer.DUMMY);
    }

    /** Detrito: scheggia irregolare, leggera, mossa dal vento, vivace nei rimbalzi; sparisce al quinto o a fine vita (secondi). */
    public static Entity debris(World w, double x, double y, double vx, double vy, double r, double fLifetime, int argb) {
        Entity e = body(w, x, y, vx, vy, r, DEBRIS_MASS, new BounceComponent(0.7, 0.5, 5));
        w.addComponent(e, new WindAffectedComponent(0.5));
        w.addComponent(e, new LifetimeComponent(fLifetime));
        // Aspetto ricavato dal moto: ogni scheggia e' diversa senza consumare la sequenza casuale della fisica.
        SplittableRandom mLook = new SplittableRandom(Double.doubleToLongBits(vx) * 31 + Double.doubleToLongBits(vy));
        w.addComponent(e, new DebrisComponent((mLook.nextDouble() - 0.5) * 2 * MAX_SPIN + vx / 60));
        int iColor = shade(argb, 0.8 + 0.45 * mLook.nextDouble());
        ShapeRenderComponent s = new ShapeRenderComponent(shard(mLook, r * (1.1 + 0.9 * mLook.nextDouble())), iColor, true, RenderLayer.DEBRIS);
        s.iOutline = shade(iColor, 0.55);
        w.addComponent(e, s);
        return e;
    }

    /**
     * Proiettile in volo, con disegno provvisorio. Non ha massa: le altre esplosioni non lo spostano. Non si addormenta:
     * esplode al primo impatto (ProjectileSystem).
     */
    public static Entity projectile(World w, double x, double y, double vx, double vy, WeaponDef d, Entity mOwner, boolean bWind) {
        Entity e = w.createEntity();
        w.addComponent(e, new TransformComponent(new Vector2D(x, y), 0, 1));
        w.addComponent(e, new VelocityComponent(vx, vy));
        w.addComponent(e, new CircleColliderComponent(PROJECTILE_RADIUS));
        w.addComponent(e, new GravityComponent(1));
        w.addComponent(e, new WaterBodyComponent());
        w.addComponent(e, new ProjectileComponent(d, mOwner, x, y));
        if (bWind) w.addComponent(e, new WindAffectedComponent(1));
        return shape(w, e, PROJECTILE_RADIUS, PROJECTILE_COLOR, RenderLayer.PROJECTILE);
    }

    /** Aereo di un'incursione, con disegno provvisorio: lo muove AircraftSystem, non la fisica. */
    public static Entity aircraft(World w, double x, double y, double fSpeed, double[] mDrops, WeaponDef d, Entity mOwner) {
        Entity e = w.createEntity();
        w.addComponent(e, new TransformComponent(new Vector2D(x, y), 0, 1));
        w.addComponent(e, new AircraftComponent(d, mOwner, fSpeed, mDrops));
        double l = Math.signum(fSpeed) * AIRCRAFT_HALF;
        Polygon mBody = new Polygon(new Vector2D[] {new Vector2D(l, 0), new Vector2D(0.4 * l, 10), new Vector2D(-l, 2),
                new Vector2D(-l, -16), new Vector2D(0.4 * l, -8)});
        w.addComponent(e, new ShapeRenderComponent(mBody, AIRCRAFT_COLOR, true, RenderLayer.PROJECTILE));
        return e;
    }

    /** Poligono convesso irregolare, allungato in una direzione a caso. */
    private static Polygon shard(SplittableRandom r, double fRadius) {
        int n = 4 + r.nextInt(3);
        double fStretch = 0.55 + 0.35 * r.nextDouble();
        Vector2D[] v = new Vector2D[n];
        for (int i = 0; i < n; i++) {
            // Vertici su un'ellisse ad angoli irregolari: spigoli diversi, mai rientranti.
            double a = 2 * Math.PI * (i + 0.7 * r.nextDouble()) / n;
            v[i] = new Vector2D(Math.cos(a) * fRadius, Math.sin(a) * fRadius * fStretch);
        }
        return new Polygon(v);
    }

    /** Colore piu' scuro (f < 1) o piu' chiaro (f > 1), stessa trasparenza. */
    private static int shade(int argb, double f) {
        int c = argb & 0xFF000000;
        for (int i = 0; i <= 16; i += 8) c |= (int) Math.min(255, (argb >>> i & 255) * f) << i;
        return c;
    }

    private static Entity body(World w, double x, double y, double vx, double vy, double r,
                               double fMass, BounceComponent mBounce) {
        Entity e = w.createEntity();
        w.addComponent(e, new TransformComponent(new Vector2D(x, y), 0, 1));
        w.addComponent(e, new VelocityComponent(vx, vy));
        w.addComponent(e, new CircleColliderComponent(r));
        w.addComponent(e, new GravityComponent(1));
        w.addComponent(e, mBounce);
        w.addComponent(e, new SleepComponent());
        w.addComponent(e, new MassComponent(fMass));
        w.addComponent(e, new WaterBodyComponent());
        return e;
    }

    /** Aggiunge il cerchio da disegnare; i personaggi non ce l'hanno, sono marionette. */
    private static Entity shape(World w, Entity e, double r, int argb, int iLayer) {
        w.addComponent(e, new ShapeRenderComponent(new Circle(new Vector2D(0, 0), r), argb, true, iLayer));
        return e;
    }
}
