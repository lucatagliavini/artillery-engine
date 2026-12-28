package graphics.puppet;

import ecs.Entity;
import ecs.World;
import ecs.components.CharacterComponent;
import ecs.components.CharacterComponent.State;
import ecs.components.ProjectileComponent;
import ecs.components.TransformComponent;
import ecs.components.VelocityComponent;
import game.Bodies;
import game.weapon.FigureHit;
import graphics.puppet.PuppetParts.Face;
import math.Vector2D;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**********************************************************************************************
 * Dove guardano i personaggi mentre un colpo e' in volo (design M4, sez. 2.7): tutti girano la testa verso quello piu'
 * vicino al suolo, chi ne ha uno entro 2 volte il raggio dell'esplosione si spaventa. Solo aspetto; vale per un frame.
 */
public final class Gaze {

    /** Distanza a cui ci si spaventa, in raggi dell'esplosione. */
    private static final double SCARE_RADII = 2.0;
    /** Altezza del centro della testa sopra i piedi, rispetto a quella della figura. */
    private static final double HEAD_HEIGHT = 0.86;

    private record Shot(Vector2D position, Vector2D velocity, double radius, Entity owner) {}

    private final World mWorld;
    private final double fHeight;
    private final List<Shot> mShots;


    private Gaze(World mWorld, double fHeight, List<Shot> mShots) {
        this.mWorld = mWorld;
        this.fHeight = fHeight;
        this.mShots = mShots;
    }

    /** @param fHeight altezza di un personaggio in piedi (px) */
    public static Gaze of(World w, double fHeight) {
        return new Gaze(w, fHeight, shots(w));
    }

    /** Colpo che tutti guardano: il piu' vicino al suolo tra quelli con watched=true. */
    public static Optional<Vector2D> watchedTarget(World w) {
        return Optional.ofNullable(lowest(shots(w))).map(Shot::position);
    }

    /** Posa p con la testa verso il colpo e la faccia spaventata se e' vicino; p stessa se non c'e' nulla da guardare. */
    public PuppetPose apply(Entity e, CharacterComponent c, Vector2D vPos, PuppetPose p) {
        Shot mTarget = lowest(this.mShots);
        // Chi e' sbalzato o si sta rialzando rotola con tutto il corpo.
        if (mTarget == null || c.state == State.BLOWN || c.bRising) return p;
        double fHeadY = vPos.getY() + Bodies.CHARACTER_RADIUS - HEAD_HEIGHT * this.fHeight;
        PuppetPose mLook = p.lookingAt(mTarget.position().getX() - vPos.getX(), mTarget.position().getY() - fHeadY, c.nFacing);
        for (Shot s : this.mShots) if (this.scares(s, e, vPos)) return mLook.withFace(Face.SHOCKED);
        return mLook;
    }

    private boolean scares(Shot s, Entity e, Vector2D vPos) {
        Vector2D q = s.position(), v = s.velocity();
        // Chi ha lanciato teme il proprio colpo solo se gli torna addosso.
        if (e.equals(s.owner()) && (vPos.getX() - q.getX()) * v.getX() + (vPos.getY() - q.getY()) * v.getY() <= 0) return false;
        return FigureHit.touches(this.mWorld, e, q.getX(), q.getY(), SCARE_RADII * s.radius(), this.fHeight);
    }

    private static Shot lowest(List<Shot> l) {
        Shot mBest = null;
        for (Shot s : l) if (mBest == null || s.position().getY() > mBest.position().getY()) mBest = s;
        return mBest;
    }

    private static List<Shot> shots(World w) {
        List<Shot> l = new ArrayList<>();
        w.view(ProjectileComponent.class, TransformComponent.class).forEach((e, p, t) -> {
            if (!p.mWeapon.watched()) return;
            l.add(new Shot(t.vPosition, w.getComponent(e, VelocityComponent.class).vVelocity, p.mWeapon.radius(), p.mOwner));
        });
        return l;
    }
}
