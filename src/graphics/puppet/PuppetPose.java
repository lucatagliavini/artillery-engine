package graphics.puppet;

import ecs.components.CharacterComponent;
import ecs.components.CharacterComponent.State;
import graphics.puppet.PuppetParts.Face;
import math.MathUtils;

/**********************************************************************************************
 * Posa di una marionetta che guarda a destra. Angoli in gradi: gli arti partono da 0 (appesi in giu') e
 * crescono in avanti; gomito e ginocchio sono la piega rispetto al pezzo sopra.
 * @param lean inclinazione del busto in avanti
 * @param head inclinazione della testa all'indietro
 * @param breath respiro: frazione di cui si alzano spalle e testa
 * @param turn inclinazione in avanti di tutto il corpo, gambe comprese; diversa da 0 solo per chi e' sbalzato
 */
public record PuppetPose(
        double lean, double head,
        double nearArm, double nearElbow, double farArm, double farElbow,
        double nearThigh, double nearKnee, double farThigh, double farKnee,
        double breath, double turn, Face face) {

    /** Strada di un ciclo del passo rispetto all'altezza della figura: cosi' i piedi non pattinano. */
    public static final double WALK_CYCLE = 34.0 / 36.0;

    /** Piega del gomito in mira; il braccio sta altrettanto indietro, cosi' l'avambraccio e' parallelo alla mira. */
    private static final double AIM_ELBOW = 12.0;
    /** Tempo per alzare le braccia staccandosi da terra (s): nei gradini in discesa non fa in tempo a vedersi. */
    private static final double TAKEOFF_TIME = 0.15;
    /** Stacco di un salto: passaggio da accucciato a disteso (s). */
    private static final double PUSH_TIME = 0.08;
    /** Velocita' verticali (px/s): salendo oltre PUSH_SPEED il corpo e' disteso, cadendo a LANDING_SPEED lo e' di nuovo. */
    private static final double PUSH_SPEED = 300.0, LANDING_SPEED = 260.0;
    /** Durata del colpo assorbito dalle gambe all'atterraggio (s). */
    private static final double LANDING_TIME = 0.24;
    /** Inclinazione in volo e quanto cambia tra salita e discesa (gradi). */
    private static final double SWIM_TILT = 62.0, SWIM_DIVE = 14.0;

    /**
     * Posa del personaggio in questo istante.
     * @param bActive e' il personaggio di turno: mira col braccio vicino
     * @param vx velocita' (px/s)
     * @param vy velocita' (px/s), positiva verso il basso
     * @param fTime tempo di gioco (s), per respiro e movimenti continui
     * @param fHeight altezza della figura (px): da' la lunghezza del passo
     */
    public static PuppetPose of(CharacterComponent c, boolean bActive, double vx, double vy, double fTime, double fHeight) {
        PuppetPose p = standing(c, bActive, vy, fTime, fHeight);
        // Anche appena atterrato: finisce di rimettersi in piedi.
        return c.fSwim > 0 ? p.mix(swim(vy, fTime, c.state == State.BLOWN ? Face.SHOCKED : p.face), smooth(c.fSwim)) : p;
    }

    private static PuppetPose standing(CharacterComponent c, boolean bActive, double vy, double fTime, double fHeight) {
        if (c.state == State.BLOWN) return idle(fTime).withFace(Face.SHOCKED);
        if (c.state == State.AIRBORNE) {
            double u = MathUtils.clamp(c.fStateTime / (c.bJumped ? PUSH_TIME : TAKEOFF_TIME), 0, 1);
            return (c.bJumped ? GATHER : idle(fTime)).mix(jump(vy), u);
        }
        if (c.fWindup > 0) return idle(fTime).mix(GATHER, Math.sin(Math.min(1, c.fWindup) * Math.PI / 2));
        PuppetPose p = c.bCrouched ? crouch(fTime) : c.bWalking ? walk(c.fWalked / (WALK_CYCLE * fHeight)) : idle(fTime);
        if (c.bLanding && c.fStateTime < LANDING_TIME && !c.bCrouched) {
            p = p.mix(crouch(fTime), 0.7 * Math.sin(Math.PI * c.fStateTime / LANDING_TIME));
        }
        return bActive ? p.aiming(c.fAim, c.nFacing, c.bWalking ? Face.NORMAL : Face.AIMING) : p;
    }

    // ---- pose ----

    private static PuppetPose idle(double t) {
        double s = Math.sin(t * 2.4);
        return new PuppetPose(0, s * 1.5, 4 + s * 2, 14, 6 - s * 2, 14, -4, 3, 8, 5, 0.012 * s, 0, Face.NORMAL);
    }

    private static PuppetPose walk(double fCycles) {
        double p = 2 * Math.PI * fCycles;
        double a = Math.sin(p), b = Math.cos(p);
        return new PuppetPose(5, -a * 1.5, -26 * a, 24, 26 * a, 24,
                30 * a, 8 + 46 * Math.max(0, b), -30 * a, 8 + 46 * Math.max(0, -b), 0.01 * Math.sin(2 * p), 0, Face.NORMAL);
    }

    private static PuppetPose crouch(double t) {
        double s = Math.sin(t * 2.4);
        return new PuppetPose(16, 10, 30 + s, 60, 30, 60, 74, 118, 58, 112, 0, 0, Face.NORMAL);
    }

    /** Caricamento del salto: accucciato, busto avanti, braccia indietro per lo slancio. */
    private static final PuppetPose GATHER = new PuppetPose(26, 18, -48, 18, -38, 18, 66, 104, 54, 100, 0, 0, Face.NORMAL);
    /** Stacco: corpo disteso, braccia lanciate in avanti. */
    private static final PuppetPose PUSH = new PuppetPose(10, 6, 88, 22, 102, 20, -8, 6, -20, 12, 0, 0, Face.NORMAL);
    /** Punto piu' alto: ginocchia raccolte. */
    private static final PuppetPose TUCK = new PuppetPose(14, 8, 58, 42, 72, 40, 58, 82, 40, 78, 0, 0, Face.NORMAL);
    /** Discesa: gambe distese verso terra, braccia aperte in basso per l'equilibrio. */
    private static final PuppetPose REACH = new PuppetPose(4, 2, -32, 22, 48, 24, 16, 12, -4, 10, 0, 0, Face.NORMAL);

    private static PuppetPose jump(double vy) {
        if (vy < 0) return TUCK.mix(PUSH, smooth(-vy / PUSH_SPEED));
        return TUCK.mix(REACH, smooth(vy / LANDING_SPEED));
    }

    /** Sbalzato: a pancia in giu', braccia e gambe che nuotano; rallentando si rimette in piedi. */
    private static PuppetPose swim(double vy, double t, Face mFace) {
        double a = Math.sin(t * 11), b = Math.cos(t * 11);
        return new PuppetPose(-8, -22 + 4 * b,
                76 + 38 * a, 24 + 16 * b, 112 - 48 * a, 28 - 18 * b,
                26 * b, 22 + 16 * a, -26 * b, 22 - 16 * a,
                0, SWIM_TILT + SWIM_DIVE * MathUtils.clamp(vy / 400, -1, 1), mFace);
    }

    // ---- composizione ----

    /** Braccio vicino lungo la mira (radianti nel mondo), testa un po' girata verso il bersaglio. */
    private PuppetPose aiming(double fAim, int nFacing, Face mFace) {
        double fForward = Math.cos(fAim) * nFacing, fDown = Math.sin(fAim);
        double fArm = Math.toDegrees(Math.atan2(fForward, fDown));
        double fRise = -Math.toDegrees(Math.asin(MathUtils.clamp(fDown, -1, 1)));
        return new PuppetPose(this.lean, this.head + fRise * 0.25, fArm - AIM_ELBOW, AIM_ELBOW, this.farArm, this.farElbow,
                this.nearThigh, this.nearKnee, this.farThigh, this.farKnee, this.breath, this.turn, mFace);
    }

    /** Stessa posa con cosce e ginocchia piu' piegate (gradi). */
    PuppetPose bent(double fNearThigh, double fNearKnee, double fFarThigh, double fFarKnee) {
        return new PuppetPose(this.lean, this.head, this.nearArm, this.nearElbow, this.farArm, this.farElbow,
                this.nearThigh + fNearThigh, this.nearKnee + fNearKnee, this.farThigh + fFarThigh, this.farKnee + fFarKnee,
                this.breath, this.turn, this.face);
    }

    /** Posa intermedia: u = 0 questa, u = 1 l'altra (di cui prende la faccia). */
    private PuppetPose mix(PuppetPose o, double u) {
        return new PuppetPose(lerp(this.lean, o.lean, u), lerp(this.head, o.head, u),
                lerp(this.nearArm, o.nearArm, u), lerp(this.nearElbow, o.nearElbow, u),
                lerp(this.farArm, o.farArm, u), lerp(this.farElbow, o.farElbow, u),
                lerp(this.nearThigh, o.nearThigh, u), lerp(this.nearKnee, o.nearKnee, u),
                lerp(this.farThigh, o.farThigh, u), lerp(this.farKnee, o.farKnee, u),
                lerp(this.breath, o.breath, u), lerp(this.turn, o.turn, u), o.face);
    }

    private PuppetPose withFace(Face mFace) {
        return new PuppetPose(this.lean, this.head, this.nearArm, this.nearElbow, this.farArm, this.farElbow,
                this.nearThigh, this.nearKnee, this.farThigh, this.farKnee, this.breath, this.turn, mFace);
    }

    /** Da 0 a 1 con partenza e arrivo morbidi. */
    private static double smooth(double u) {
        double c = MathUtils.clamp(u, 0, 1);
        return c * c * (3 - 2 * c);
    }

    private static double lerp(double a, double b, double u) {
        return a + (b - a) * u;
    }
}
