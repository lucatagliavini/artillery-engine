package game.weapon;

import ecs.Entity;
import ecs.GameSystem;
import ecs.Stage;
import ecs.World;
import ecs.components.AircraftComponent;
import ecs.components.TransformComponent;
import game.Bodies;
import math.Vector2D;
import terrain.TerrainMask;

import java.util.ArrayList;
import java.util.List;

/**********************************************************************************************
 * Muove gli aerei delle incursioni, sgancia le bombe e li toglie quando sono usciti. L'aereo vola sopra la mappa, dove
 * non esistono corpi fisici: le bombe nascono appena sotto il bordo alto e cadono dritte, cosi' arrivano sul punto scelto.
 */
public final class AircraftSystem implements GameSystem {

    private final TerrainMask mMask;
    private final List<Runnable> mDrops = new ArrayList<>();
    private final List<Entity> mGone = new ArrayList<>();


    public AircraftSystem(TerrainMask mMask) {
        this.mMask = mMask;
    }

    @Override
    public Stage getStage() {
        return Stage.UPDATE;
    }

    @Override
    public void update(World w, double fDeltaTime) {
        w.view(AircraftComponent.class, TransformComponent.class).forEach((e, a, t) -> {
            double x = t.vPosition.getX() + a.fSpeed * fDeltaTime, fDir = Math.signum(a.fSpeed);
            t.vPosition.set(x, t.vPosition.getY());
            for (; a.nNext < a.drops.length && (x - a.drops[a.nNext]) * fDir >= 0; a.nNext++) {
                double fDropX = a.drops[a.nNext];
                this.mDrops.add(() -> this.drop(w, a, fDropX));
            }
            if (fDir > 0 ? x > this.mMask.width() + Bodies.AIRCRAFT_HALF : x < -Bodies.AIRCRAFT_HALF) this.mGone.add(e);
        });
        // A visita finita: creare e togliere entity cambia le liste dei componenti.
        this.mDrops.forEach(Runnable::run);
        this.mDrops.clear();
        this.mGone.forEach(w::destroyEntity);
        this.mGone.clear();
    }

    private void drop(World w, AircraftComponent a, double x) {
        Vector2D v = this.dropPoint(x);
        Bodies.projectile(w, v.getX(), v.getY(), 0, 0, a.mWeapon, a.mOwner, false);
    }

    /** Punto libero sotto il bordo alto e dentro quelli laterali (che sono indistruttibili). */
    private Vector2D dropPoint(double x) {
        double fGap = Bodies.PROJECTILE_RADIUS + 1;
        int nWidth = this.mMask.width(), nTop = 0, nLeft = 0, nRight = nWidth;
        while (nTop < this.mMask.height() && this.mMask.get(nWidth / 2, nTop) == TerrainMask.BEDROCK) nTop++;
        while (nLeft < nWidth / 2 && this.mMask.get(nLeft, nTop) == TerrainMask.BEDROCK) nLeft++;
        while (nRight > nWidth / 2 && this.mMask.get(nRight - 1, nTop) == TerrainMask.BEDROCK) nRight--;
        return new Vector2D(Math.max(nLeft + fGap, Math.min(nRight - fGap, x)), nTop + fGap);
    }
}
