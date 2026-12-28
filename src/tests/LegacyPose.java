package tests;

import ecs.components.CharacterComponent;
import ecs.components.CharacterComponent.State;
import game.character.Tumble;
import animation.Face;
import math.MathUtils;

/**********************************************************************************************
 * Copia delle pose scritte nel codice prima dei file (2026-12-28): PoseIdentityTest controlla che i file diano le stesse.
 * Posa di una marionetta che guarda a destra. Angoli in gradi: gli arti partono da 0 (appesi in giu') e
 * crescono in avanti; gomito e ginocchio sono la piega rispetto al pezzo sopra.
 * @param lean inclinazione del busto in avanti
 * @param head inclinazione della testa all'indietro
 * @param breath respiro: frazione di cui si alzano spalle e testa
 * @param turn inclinazione in avanti di tutto il corpo, gambe comprese; diversa da 0 solo per chi e' sbalzato
 * @param slope pendenza del terreno su cui e' disteso chi e' sbalzato, nello stesso verso di turn
 */
public record LegacyPose(
        double lean, double head,
        double nearArm, double nearElbow, double farArm, double farElbow,
        double nearThigh, double nearKnee, double farThigh, double farKnee,
        double breath, double turn, Face face, double slope, boolean mirrorHead) {

    private LegacyPose(double lean, double head, double nearArm, double nearElbow, double farArm, double farElbow,
                       double nearThigh, double nearKnee, double farThigh, double farKnee, double breath, double turn, Face face) {
        this(lean, head, nearArm, nearElbow, farArm, farElbow, nearThigh, nearKnee, farThigh, farKnee, breath, turn, face, 0, false);
    }

    /** Strada di un ciclo del passo rispetto all'altezza della figura: cosi' i piedi non pattinano. */
    public static final double WALK_CYCLE = 34.0 / 36.0;

    /** Quanto la testa gira rispetto al corpo per guardare un punto (gradi). */
    private static final double MAX_LOOK = 70.0;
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
    /** Velocita' oltre cui chi e' sbalzato agita gli arti al massimo (px/s). */
    private static final double SWIM_SPEED = 220.0;
    /** Inclinazione oltre cui la posa e' del tutto quella di chi vola (gradi). */
    private static final double FLIGHT_TILT = 50.0;
    /** Gli arti restano indietro quando il corpo gira: gradi per ogni grado al secondo, e limite. */
    private static final double LIMB_LAG = 0.06, MAX_LAG = 35.0;

    /**
     * Posa del personaggio in questo istante.
     * @param bActive e' il personaggio di turno: mira col braccio vicino
     * @param vx velocita' (px/s)
     * @param vy velocita' (px/s), positiva verso il basso
     * @param fTime tempo di gioco (s), per respiro e movimenti continui
     * @param fHeight altezza della figura (px): da' la lunghezza del passo
     */
    public static LegacyPose of(CharacterComponent c, boolean bActive, double vx, double vy, double fTime, double fHeight) {
        LegacyPose p = standing(c, bActive, vy, fTime, fHeight);
        if (c.bRising) return rising(c, p, fTime);
        if (c.fTilt == 0) return p;
        LegacyPose mFlight = flight(c, Math.hypot(vx, vy), fTime).withFace(c.state == State.BLOWN ? Face.SHOCKED : p.face);
        double fFromUpright = Math.abs(Math.IEEEremainder(c.fTilt, 360));
        return p.mix(mFlight, smooth(fFromUpright / FLIGHT_TILT)).turned(c.fTilt, c.bTouched ? c.fLieSlope : 0);
    }

    /**
     * Si rialza dopo un volo: dalla posa in cui si e' fermato raccoglie braccia e gambe restando disteso, si raddrizza
     * raccolto, poi da abbassato si alza nella posa normale p.
     */
    private static LegacyPose rising(CharacterComponent c, LegacyPose p, double fTime) {
        double fTuck = Tumble.tuck(c), fRoll = Tumble.roll(c), fStand = Tumble.stand(c);
        LegacyPose mBall = crouch(fTime);
        if (fStand > 0) return mBall.mix(p, fStand);
        LegacyPose mStart = idle(fTime).mix(flight(c, 0, fTime), smooth(Math.abs(c.fRiseFrom) / FLIGHT_TILT));
        return mStart.mix(mBall, fTuck).withFace(fRoll < 0.5 ? Face.SHOCKED : Face.NORMAL)
                .turned(c.fTilt, c.fRiseSlope * (1 - fRoll));
    }

    private static LegacyPose standing(CharacterComponent c, boolean bActive, double vy, double fTime, double fHeight) {
        if (c.state == State.BLOWN) return idle(fTime).withFace(Face.SHOCKED);
        if (c.state == State.AIRBORNE) {
            double u = MathUtils.clamp(c.fStateTime / (c.bJumped ? PUSH_TIME : TAKEOFF_TIME), 0, 1);
            return (c.bJumped ? GATHER : idle(fTime)).mix(jump(vy), u);
        }
        if (c.fWindup > 0) return idle(fTime).mix(GATHER, Math.sin(Math.min(1, c.fWindup) * Math.PI / 2));
        LegacyPose p = c.bCrouched ? crouch(fTime) : c.bWalking ? walk(c.fWalked / (WALK_CYCLE * fHeight)) : idle(fTime);
        if (c.bLanding && c.fStateTime < LANDING_TIME && !c.bCrouched) {
            p = p.mix(crouch(fTime), 0.7 * Math.sin(Math.PI * c.fStateTime / LANDING_TIME));
        }
        return bActive ? p.aiming(c.fAim, c.nFacing, c.bWalking ? Face.NORMAL : Face.AIMING) : p;
    }

    // ---- pose ----

    private static LegacyPose idle(double t) {
        double s = Math.sin(t * 2.4);
        return new LegacyPose(0, s * 1.5, 4 + s * 2, 14, 6 - s * 2, 14, -4, 3, 8, 5, 0.012 * s, 0, Face.NORMAL);
    }

    private static LegacyPose walk(double fCycles) {
        double p = 2 * Math.PI * fCycles;
        double a = Math.sin(p), b = Math.cos(p);
        return new LegacyPose(5, -a * 1.5, -26 * a, 24, 26 * a, 24,
                30 * a, 8 + 46 * Math.max(0, b), -30 * a, 8 + 46 * Math.max(0, -b), 0.01 * Math.sin(2 * p), 0, Face.NORMAL);
    }

    /**
     * Abbassato: raccolto come in un salto mortale, ginocchia alte e busto in avanti. Il piede e' fisso allo stinco,
     * quindi la piega del ginocchio e' uguale all'angolo della coscia: stinco verticale, suola piatta a terra.
     */
    private static LegacyPose crouch(double t) {
        double s = Math.sin(t * 2.4);
        return new LegacyPose(34, 22 + s, 64 + s, 74, 58, 82, 104, 104, 92, 92, 0.008 * s, 0, Face.NORMAL);
    }

    /** Caricamento del salto: accucciato, busto avanti, braccia indietro per lo slancio. */
    private static final LegacyPose GATHER = new LegacyPose(26, 18, -48, 18, -38, 18, 66, 104, 54, 100, 0, 0, Face.NORMAL);
    /** Stacco: corpo disteso, braccia lanciate in avanti. */
    private static final LegacyPose PUSH = new LegacyPose(10, 6, 88, 22, 102, 20, -8, 6, -20, 12, 0, 0, Face.NORMAL);
    /** Punto piu' alto: ginocchia raccolte. */
    private static final LegacyPose TUCK = new LegacyPose(14, 8, 58, 42, 72, 40, 58, 82, 40, 78, 0, 0, Face.NORMAL);
    /** Discesa: gambe distese verso terra, braccia aperte in basso per l'equilibrio. */
    private static final LegacyPose REACH = new LegacyPose(4, 2, -32, 22, 48, 24, 16, 12, -4, 10, 0, 0, Face.NORMAL);

    private static LegacyPose jump(double vy) {
        if (vy < 0) return TUCK.mix(PUSH, smooth(-vy / PUSH_SPEED));
        return TUCK.mix(REACH, smooth(vy / LANDING_SPEED));
    }

    /** Sbalzato: in aria braccia e gambe nuotano e restano indietro quando il corpo gira; sul suolo e' lungo disteso. */
    private static LegacyPose flight(CharacterComponent c, double fSpeed, double t) {
        double k = 0.25 + 0.75 * smooth(fSpeed / SWIM_SPEED);
        double a = k * Math.sin(t * 11), b = k * Math.cos(t * 11);
        double fLag = MathUtils.clamp(c.fTiltSpeed * LIMB_LAG, -MAX_LAG, MAX_LAG);
        LegacyPose mSwim = new LegacyPose(-8, -22 + 4 * b,
                76 + 38 * a + fLag, 24 + 16 * b, 112 - 48 * a + fLag, 28 - 18 * b,
                26 * b + fLag * 0.6, 22 + 16 * a, -26 * b + fLag * 0.6, 22 - 16 * a, 0, 0, Face.SHOCKED);
        return mSwim.mix(LYING, smooth(c.fLying));
    }

    /** Disteso che scivola: braccia avanti oltre la testa, gambe quasi tese. */
    private static final LegacyPose LYING = new LegacyPose(-2, -14, 142, 16, 166, 10, 6, 10, -8, 14, 0, 0, Face.SHOCKED);

    // ---- composizione ----

    /** Braccio vicino lungo la mira (radianti nel mondo), testa un po' girata verso il bersaglio. */
    private LegacyPose aiming(double fAim, int nFacing, Face mFace) {
        double fForward = Math.cos(fAim) * nFacing, fDown = Math.sin(fAim);
        double fArm = Math.toDegrees(Math.atan2(fForward, fDown));
        double fRise = -Math.toDegrees(Math.asin(MathUtils.clamp(fDown, -1, 1)));
        return new LegacyPose(this.lean, this.head + fRise * 0.25, fArm - AIM_ELBOW, AIM_ELBOW, this.farArm, this.farElbow,
                this.nearThigh, this.nearKnee, this.farThigh, this.farKnee, this.breath, this.turn, mFace, this.slope, this.mirrorHead);
    }

    /** Stessa posa con cosce e ginocchia piu' piegate (gradi). */
    LegacyPose bent(double fNearThigh, double fNearKnee, double fFarThigh, double fFarKnee) {
        return new LegacyPose(this.lean, this.head, this.nearArm, this.nearElbow, this.farArm, this.farElbow,
                this.nearThigh + fNearThigh, this.nearKnee + fNearKnee, this.farThigh + fFarThigh, this.farKnee + fFarKnee,
                this.breath, this.turn, this.face, this.slope, this.mirrorHead);
    }

    /** Posa intermedia: u = 0 questa, u = 1 l'altra (di cui prende la faccia). */
    private LegacyPose mix(LegacyPose o, double u) {
        return new LegacyPose(lerp(this.lean, o.lean, u), lerp(this.head, o.head, u),
                lerp(this.nearArm, o.nearArm, u), lerp(this.nearElbow, o.nearElbow, u),
                lerp(this.farArm, o.farArm, u), lerp(this.farElbow, o.farElbow, u),
                lerp(this.nearThigh, o.nearThigh, u), lerp(this.nearKnee, o.nearKnee, u),
                lerp(this.farThigh, o.farThigh, u), lerp(this.farKnee, o.farKnee, u),
                lerp(this.breath, o.breath, u), lerp(this.turn, o.turn, u), o.face, lerp(this.slope, o.slope, u), o.mirrorHead);
    }

    private LegacyPose turned(double fTurn, double fSlope) {
        return new LegacyPose(this.lean, this.head, this.nearArm, this.nearElbow, this.farArm, this.farElbow,
                this.nearThigh, this.nearKnee, this.farThigh, this.farKnee, this.breath, fTurn, this.face, fSlope, this.mirrorHead);
    }

    /**
     * Testa verso un punto, fino a MAX_LOOK rispetto al corpo: se e' dietro si specchia e gira dal lato opposto.
     * @param dx distanza del punto dalla testa (px nel mondo), con dy
     */
    public LegacyPose lookingAt(double dx, double dy, int nFacing) {
        boolean bBehind = dx * nFacing < 0;
        double fUp = Math.toDegrees(Math.atan2(-dy, Math.abs(dx)));
        // Il collo sta sul busto: si toglie la sua inclinazione.
        double fHead = MathUtils.clamp((bBehind ? -fUp : fUp) + this.lean, -MAX_LOOK, MAX_LOOK);
        return new LegacyPose(this.lean, fHead, this.nearArm, this.nearElbow, this.farArm, this.farElbow,
                this.nearThigh, this.nearKnee, this.farThigh, this.farKnee, this.breath, this.turn, this.face, this.slope, bBehind);
    }

    LegacyPose withFace(Face mFace) {
        return new LegacyPose(this.lean, this.head, this.nearArm, this.nearElbow, this.farArm, this.farElbow,
                this.nearThigh, this.nearKnee, this.farThigh, this.farKnee, this.breath, this.turn, mFace, this.slope, this.mirrorHead);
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
