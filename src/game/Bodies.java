package game;

import core.config.CharacterSettings;
import core.config.CharacterSheet;
import ecs.Entity;
import ecs.World;
import ecs.components.BounceComponent;
import ecs.components.CharacterComponent;
import ecs.components.CircleColliderComponent;
import ecs.components.DebrisComponent;
import ecs.components.GravityComponent;
import ecs.components.LifetimeComponent;
import ecs.components.MassComponent;
import ecs.components.RenderLayer;
import ecs.components.ShapeRenderComponent;
import ecs.components.SleepComponent;
import ecs.components.TransformComponent;
import ecs.components.VelocityComponent;
import ecs.components.WaterBodyComponent;
import ecs.components.WindAffectedComponent;
import math.Vector2D;
import math.shape.Circle;

/** Crea i corpi fisici della partita componendo le entity. */
public final class Bodies {

    /** Raggio (px) e massa relativa di un personaggio: riferimento per la massa delle sfere. */
    public static final double CHARACTER_RADIUS = 11.0;
    public static final double CHARACTER_MASS = 4.0;
    /** Rimbalzo di un personaggio sbalzato; negli altri stati non rimbalza. */
    public static final double BLOWN_BOUNCE = 0.35;
    private static final double DEBRIS_MASS = 0.3;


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

    /** Detrito: leggero, mosso dal vento, vivace nei rimbalzi, sparisce al quinto o a fine vita (secondi). */
    public static Entity debris(World w, double x, double y, double vx, double vy, double r, double fLifetime, int argb) {
        Entity e = body(w, x, y, vx, vy, r, DEBRIS_MASS, new BounceComponent(0.7, 0.5, 5));
        w.addComponent(e, new WindAffectedComponent(0.5));
        w.addComponent(e, new LifetimeComponent(fLifetime));
        w.addComponent(e, new DebrisComponent());
        return shape(w, e, r, argb, RenderLayer.DEBRIS);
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
