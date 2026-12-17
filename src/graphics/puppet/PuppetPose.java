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
 * @param turn giro completo del corpo in avanti; diverso da 0 solo per chi e' sbalzato, che non poggia a terra
 */
public record PuppetPose(
        double lean, double head,
        double nearArm, double nearElbow, double farArm, double farElbow,
        double nearThigh, double nearKnee, double farThigh, double farKnee,
        double breath, double turn, Face face) {

    /** Strada di un ciclo del passo (px) per una figura di 36 px: cosi' i piedi non pattinano. */
    public static final double WALK_CYCLE = 34.0;

    /** Piega del gomito in mira; il braccio sta altrettanto indietro, cosi' l'avambraccio e' parallelo alla mira. */
    private static final double AIM_ELBOW = 12.0;
    /** Tempo per alzare le braccia staccandosi da terra (s): nei gradini in discesa non fa in tempo a vedersi. */
    private static final double TAKEOFF_TIME = 0.15;
    /** Velocita' di caduta a cui le gambe sono distese per atterrare (px/s). */
    private static final double LANDING_SPEED = 300.0;
    /** Velocita' oltre cui chi e' sbalzato agita gli arti al massimo (px/s). */
    private static final double FLAIL_SPEED = 250.0;
    private static final double TURN_SPEED = 420.0;

    /**
     * Posa del personaggio in questo istante.
     * @param bActive e' il personaggio di turno: mira col braccio vicino
     * @param vx velocita' (px/s)
     * @param vy velocita' (px/s), positiva verso il basso
     * @param fTime tempo di gioco (s), per respiro e movimenti continui
     */
    public static PuppetPose of(CharacterComponent c, boolean bActive, double vx, double vy, double fTime) {
        if (c.state == State.BLOWN) return blown(Math.hypot(vx, vy), fTime, c.fStateTime);
        if (c.state == State.AIRBORNE) {
            double u = MathUtils.clamp(c.fStateTime / TAKEOFF_TIME, 0, 1);
            return idle(fTime).mix(jump(vy, fTime), u);
        }
        PuppetPose p = c.bCrouched ? crouch(fTime) : c.bWalking ? walk(c.fWalked) : idle(fTime);
        return bActive ? p.aiming(c.fAim, c.nFacing, c.bWalking ? Face.NORMAL : Face.AIMING) : p;
    }

    // ---- pose ----

    private static PuppetPose idle(double t) {
        double s = Math.sin(t * 2.4);
        return new PuppetPose(0, s * 1.5, 4 + s * 2, 14, 6 - s * 2, 14, -4, 3, 8, 5, 0.012 * s, 0, Face.NORMAL);
    }

    private static PuppetPose walk(double fWalked) {
        double p = 2 * Math.PI * fWalked / WALK_CYCLE;
        double a = Math.sin(p), b = Math.cos(p);
        return new PuppetPose(5, -a * 1.5, -26 * a, 24, 26 * a, 24,
                30 * a, 8 + 46 * Math.max(0, b), -30 * a, 8 + 46 * Math.max(0, -b), 0.01 * Math.sin(2 * p), 0, Face.NORMAL);
    }

    private static PuppetPose crouch(double t) {
        double s = Math.sin(t * 2.4);
        return new PuppetPose(16, 10, 30 + s, 60, 30, 60, 74, 118, 58, 112, 0, 0, Face.NORMAL);
    }

    /** Gambe raccolte salendo, distese scendendo. */
    private static PuppetPose jump(double vy, double t) {
        double s = Math.sin(t * 10) * 4;
        double u = MathUtils.clamp(vy / LANDING_SPEED, 0, 1);
        return new PuppetPose(8, 12, 140 + s, 20, 150 - s, 20,
                lerp(48, 20, u), lerp(70, 24, u), lerp(-12, -6, u), lerp(38, 14, u), 0, 0, Face.NORMAL);
    }

    /** Capriola con gli arti che si agitano sempre meno mentre il corpo rallenta. */
    private static PuppetPose blown(double fSpeed, double t, double fStateTime) {
        double k = MathUtils.clamp(fSpeed / FLAIL_SPEED, 0.15, 1);
        // Mai esattamente 0: vorrebbe dire coi piedi a terra.
        double fTurn = 0.01 + fStateTime * TURN_SPEED % 360;
        return new PuppetPose(-12, -18 + 10 * k * Math.sin(t * 9),
                150 + 35 * k * Math.sin(t * 11), 25 + 25 * k * Math.sin(t * 13), 110 + 40 * k * Math.sin(t * 9 + 1), 30,
                50 + 25 * k * Math.sin(t * 10), 35 + 25 * k * Math.sin(t * 12), -30 + 25 * k * Math.sin(t * 8 + 2), 45,
                0, fTurn, Face.SHOCKED);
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

    /** Posa intermedia: u = 0 questa, u = 1 l'altra (di cui prende la faccia). */
    private PuppetPose mix(PuppetPose o, double u) {
        return new PuppetPose(lerp(this.lean, o.lean, u), lerp(this.head, o.head, u),
                lerp(this.nearArm, o.nearArm, u), lerp(this.nearElbow, o.nearElbow, u),
                lerp(this.farArm, o.farArm, u), lerp(this.farElbow, o.farElbow, u),
                lerp(this.nearThigh, o.nearThigh, u), lerp(this.nearKnee, o.nearKnee, u),
                lerp(this.farThigh, o.farThigh, u), lerp(this.farKnee, o.farKnee, u),
                lerp(this.breath, o.breath, u), lerp(this.turn, o.turn, u), o.face);
    }

    private static double lerp(double a, double b, double u) {
        return a + (b - a) * u;
    }
}
